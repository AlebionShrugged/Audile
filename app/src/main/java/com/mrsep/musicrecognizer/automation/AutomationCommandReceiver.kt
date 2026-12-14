package com.mrsep.musicrecognizer.automation

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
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
 * Background-safe stop and status operations. Never starts a microphone service.
 * Status is returned only to the sender of an authenticated ordered broadcast.
 */
@AndroidEntryPoint
class AutomationCommandReceiver : BroadcastReceiver() {
    @Inject lateinit var preferencesRepository: PreferencesRepository
    @Inject lateinit var autoRecognitionInteractor: AutoRecognitionInteractor

    override fun onReceive(context: Context, intent: Intent) {
        val ordered = isOrderedBroadcast
        val presented = runCatching { intent.getStringExtra(AutomationAccess.EXTRA_TOKEN) }.getOrNull()
        if (!AutomationAccess.authorized(context, presented)) {
            if (ordered) resultCode = Activity.RESULT_CANCELED
            return
        }
        val action = intent.action
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val extras = withTimeout(7_000) {
                    when (action) {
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
                    pending.resultCode = if (extras != null) Activity.RESULT_OK else Activity.RESULT_CANCELED
                    pending.setResultExtras(extras)
                }
            } catch (_: Exception) {
                if (ordered) pending.resultCode = Activity.RESULT_CANCELED
            } finally {
                pending.finish()
            }
        }
    }
}
