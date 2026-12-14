package com.mrsep.musicrecognizer.automation

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.os.PersistableBundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import java.io.IOException
import com.mrsep.musicrecognizer.core.strings.R as StringsR

/** Private, user-facing opt-in and token revocation screen. */
class AutomationSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        showSettings()
    }

    private fun showSettings() {
        val token = AutomationAccess.token(this)
        val dialog = AlertDialog.Builder(this)
            .setTitle(StringsR.string.automation_title)
            .setMessage(if (token == null) StringsR.string.automation_disabled else StringsR.string.automation_enabled)
            .setNegativeButton(android.R.string.cancel) { _, _ -> finish() }

        if (token == null) {
            dialog.setPositiveButton(StringsR.string.automation_enable) { _, _ ->
                update { copyToken(AutomationAccess.rotate(this)) }
            }
        } else {
            dialog.setPositiveButton(StringsR.string.automation_copy) { _, _ ->
                copyToken(token)
                finish()
            }
            dialog.setNeutralButton(StringsR.string.automation_disable) { _, _ ->
                update { AutomationAccess.disable(this) }
            }
            // A disable/enable cycle also rotates the credential.
        }
        dialog.setOnCancelListener { finish() }.show()
    }

    private fun update(block: () -> Unit) {
        try {
            block()
        } catch (_: IOException) {
            Toast.makeText(this, StringsR.string.automation_storage_error, Toast.LENGTH_SHORT).show()
        }
        showSettings()
    }

    private fun copyToken(token: String) {
        val clip = ClipData.newPlainText("Audile automation token", token)
        clip.description.extras = PersistableBundle().apply {
            putBoolean("android.content.extra.IS_SENSITIVE", true)
        }
        (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
        Toast.makeText(this, StringsR.string.automation_token_copied, Toast.LENGTH_SHORT).show()
    }
}
