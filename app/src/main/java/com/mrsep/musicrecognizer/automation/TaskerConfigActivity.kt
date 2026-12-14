package com.mrsep.musicrecognizer.automation

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.mrsep.musicrecognizer.core.strings.R as StringsR

/** Discovered by Tasker and other Locale-compatible hosts. */
class TaskerConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        if (intent.action != TaskerProtocol.EDIT || callingPackage == null) {
            finish()
            return
        }
        if (AutomationAccess.token(this) == null) {
            AlertDialog.Builder(this)
                .setTitle(StringsR.string.automation_tasker_title)
                .setMessage(StringsR.string.automation_tasker_invalid)
                .setPositiveButton(android.R.string.ok) { _, _ -> finish() }
                .setOnCancelListener { finish() }
                .show()
            return
        }
        val operations = TaskerOperation.entries
        val previous = TaskerProtocol.previousOperation(intent)
        var selected = operations.indexOfFirst { it == previous }.coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle(StringsR.string.automation_tasker_choose)
            .setSingleChoiceItems(operations.map { getString(it.title) }.toTypedArray(), selected) { _, which ->
                selected = which
            }
            .setPositiveButton(android.R.string.ok) { _, _ -> confirm(operations[selected]) }
            .setNegativeButton(android.R.string.cancel) { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }

    private fun confirm(operation: TaskerOperation) {
        AlertDialog.Builder(this)
            .setTitle(getString(operation.title))
            .setMessage(StringsR.string.automation_tasker_consent)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val bundle = TaskerProtocol.configuration(this, operation)
                if (bundle == null) {
                    Toast.makeText(this, StringsR.string.automation_tasker_invalid, Toast.LENGTH_SHORT).show()
                } else {
                    setResult(RESULT_OK, Intent().apply {
                        putExtra(TaskerProtocol.BUNDLE, bundle)
                        putExtra(TaskerProtocol.BLURB, getString(operation.title))
                        putExtra(TaskerProtocol.TIMEOUT, 10_000)
                    })
                }
                finish()
            }
            .setNegativeButton(android.R.string.cancel) { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }
}
