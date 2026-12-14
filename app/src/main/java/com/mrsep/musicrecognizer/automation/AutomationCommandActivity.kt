package com.mrsep.musicrecognizer.automation

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import com.mrsep.musicrecognizer.core.domain.preferences.AudioCaptureMode
import com.mrsep.musicrecognizer.core.domain.recognition.AutoRecognitionInteractor
import com.mrsep.musicrecognizer.feature.recognition.service.RecognitionControlActivity
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Thin foreground trampoline. Only known commands are accepted; the credential
 * and untrusted extras are never forwarded to the private permission activity.
 */
@AndroidEntryPoint
class AutomationCommandActivity : ComponentActivity() {
    @Inject lateinit var autoRecognitionInteractor: AutoRecognitionInteractor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            finish()
            return
        }
        val presented = runCatching { intent.getStringExtra(AutomationAccess.EXTRA_TOKEN) }.getOrNull()
        if (!AutomationAccess.authorized(this, presented)) {
            finish()
            return
        }
        val target: Intent? = when (intent.action) {
            AutomationAccess.PREFIX + "RECOGNIZE" ->
                RecognitionControlActivity.startRecognitionWithPermissionRequestIntent(this)
            AutomationAccess.PREFIX + "RECOGNIZE_MIC" ->
                RecognitionControlActivity.startRecognitionWithPermissionRequestIntent(this, AudioCaptureMode.Microphone)
            AutomationAccess.PREFIX + "RECOGNIZE_DEVICE" ->
                RecognitionControlActivity.startRecognitionWithPermissionRequestIntent(this, AudioCaptureMode.Device)
            AutomationAccess.PREFIX + "NOTIFICATION_ON" ->
                RecognitionControlActivity.enableNotificationIntent(this)
            AutomationAccess.PREFIX + "FLOATING_ON" ->
                RecognitionControlActivity.showFloatingButtonIntent(this)
            AutomationAccess.PREFIX + "AUTO_ON" ->
                if (autoRecognitionInteractor.state.value.running) null
                else RecognitionControlActivity.startAutoRecognitionIntent(this)
            else -> null
        }
        try {
            if (target != null) startActivity(target)
        } catch (_: SecurityException) {
            Log.w("AutomationCommand", "Android denied activity launch")
        } finally {
            finish()
        }
    }
}
