package com.mrsep.musicrecognizer.automation

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.mrsep.musicrecognizer.core.domain.preferences.AudioCaptureMode
import com.mrsep.musicrecognizer.feature.recognition.service.RecognitionControlActivity
import com.mrsep.musicrecognizer.core.domain.preferences.PreferencesRepository
import com.mrsep.musicrecognizer.core.domain.recognition.AutoRecognitionInteractor
import com.mrsep.musicrecognizer.feature.recognition.service.AutoRecognitionLauncher
import com.mrsep.musicrecognizer.feature.recognition.service.RecognitionControlService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import javax.inject.Inject

/**
 * Authenticated external commands and Locale-compatible plugin actions.
 * Start commands delegate to Audile's private permission activity; they do not
 * start microphone capture directly from a background receiver.
 */
@AndroidEntryPoint
class AutomationCommandReceiver : BroadcastReceiver() {
    @Inject lateinit var preferencesRepository: PreferencesRepository
    @Inject lateinit var autoRecognitionInteractor: AutoRecognitionInteractor

    override fun onReceive(context: Context, intent: Intent) {
        val ordered = isOrderedBroadcast
        val plugin = intent.action == TaskerProtocol.FIRE
        val action = if (plugin) {
            val operation = TaskerProtocol.validatedOperation(context, intent)
            operation?.let { AutomationAccess.PREFIX + it.name }
        } else {
            val presented = runCatching { intent.getStringExtra(AutomationAccess.EXTRA_TOKEN) }.getOrNull()
            intent.action.takeIf { AutomationAccess.authorized(context, presented) }
        }
        val failure = if (plugin) TaskerProtocol.FAILED else Activity.RESULT_CANCELED
        if (action == null) {
            if (ordered) {
                resultCode = failure
                if (plugin) setResultExtras(TaskerProtocol.error(context.getString(
                    com.mrsep.musicrecognizer.core.strings.R.string.automation_tasker_invalid
                )))
            }
            return
        }
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val extras = withTimeout(7_000) {
                    when (action) {
                        AutomationAccess.PREFIX + "RECOGNIZE",
                        AutomationAccess.PREFIX + "RECOGNIZE_MIC",
                        AutomationAccess.PREFIX + "RECOGNIZE_DEVICE",
                        AutomationAccess.PREFIX + "FLOATING_ON",
                        AutomationAccess.PREFIX + "NOTIFICATION_ON",
                        AutomationAccess.PREFIX + "AUTO_ON" -> {
                            // The plain intent API keeps its existing activity-only start contract.
                            if (!plugin) null else {
                                val operation = TaskerOperation.valueOf(action.removePrefix(AutomationAccess.PREFIX))
                                val target = when (operation) {
                                    TaskerOperation.RECOGNIZE ->
                                        RecognitionControlActivity.startRecognitionWithPermissionRequestIntent(context)
                                    TaskerOperation.RECOGNIZE_MIC ->
                                        RecognitionControlActivity.startRecognitionWithPermissionRequestIntent(context, AudioCaptureMode.Microphone)
                                    TaskerOperation.RECOGNIZE_DEVICE ->
                                        RecognitionControlActivity.startRecognitionWithPermissionRequestIntent(context, AudioCaptureMode.Device)
                                    TaskerOperation.FLOATING_ON -> RecognitionControlActivity.showFloatingButtonIntent(context)
                                    TaskerOperation.NOTIFICATION_ON -> RecognitionControlActivity.enableNotificationIntent(context)
                                    TaskerOperation.AUTO_ON -> if (autoRecognitionInteractor.state.value.running) null
                                        else RecognitionControlActivity.startAutoRecognitionIntent(context)
                                    else -> null
                                }
                                target?.let { context.startActivity(it) }
                                Bundle()
                            }
                        }
                        AutomationAccess.PREFIX + "NOTIFICATION_OFF" -> {
                            preferencesRepository.setFloatingButtonEnabled(false)
                            preferencesRepository.setNotificationServiceEnabled(false)
                            RecognitionControlService.stopHoldMode(context)
                            Bundle()
                        }
                        AutomationAccess.PREFIX + "FLOATING_OFF" -> {
                            preferencesRepository.setFloatingButtonEnabled(false)
                            Bundle()
                        }
                        AutomationAccess.PREFIX + "AUTO_OFF" -> {
                            AutoRecognitionLauncher.stop(context)
                            Bundle()
                        }
                        AutomationAccess.PREFIX + "CANCEL" -> {
                            RecognitionControlService.cancelRecognition(context)
                            Bundle()
                        }
                        AutomationAccess.PREFIX + "GET_STATUS" -> {
                            val prefs = preferencesRepository.userPreferencesFlow.first()
                            Bundle().apply {
                                putBoolean("floating_enabled", prefs.floatingButtonEnabled)
                                putBoolean("notification_enabled", prefs.notificationServiceEnabled)
                                putBoolean("auto_running", autoRecognitionInteractor.state.value.running)
                            }
                        }
                        else -> null
                    }
                }
                if (ordered) {
                    pending.resultCode = if (extras != null) Activity.RESULT_OK else failure
                    pending.setResultExtras(if (plugin && extras != null) TaskerProtocol.outputs(extras) else extras)
                }
            } catch (_: Exception) {
                if (ordered) {
                    pending.resultCode = failure
                    if (plugin) pending.setResultExtras(TaskerProtocol.error(context.getString(
                        com.mrsep.musicrecognizer.core.strings.R.string.automation_tasker_failed
                    )))
                }
            } finally {
                pending.finish()
            }
        }
    }
}
