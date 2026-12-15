package com.mrsep.musicrecognizer.automation

import android.content.Context
import android.content.Intent
import android.os.Bundle
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import com.mrsep.musicrecognizer.core.strings.R as StringsR

internal enum class TaskerOperation(val title: Int) {
    RECOGNIZE(StringsR.string.automation_tasker_recognize),
    RECOGNIZE_MIC(StringsR.string.automation_tasker_mic),
    RECOGNIZE_DEVICE(StringsR.string.automation_tasker_device),
    FLOATING_ON(StringsR.string.automation_tasker_floating_on),
    FLOATING_OFF(StringsR.string.automation_tasker_floating_off),
    AUTO_ON(StringsR.string.automation_tasker_auto_on),
    AUTO_OFF(StringsR.string.automation_tasker_auto_off),
    NOTIFICATION_ON(StringsR.string.automation_tasker_notification_on),
    NOTIFICATION_OFF(StringsR.string.automation_tasker_notification_off),
    CANCEL(StringsR.string.automation_tasker_cancel),
    GET_STATUS(StringsR.string.automation_tasker_status),
}

/** Minimal Locale action protocol and Tasker synchronous response extension. */
internal object TaskerProtocol {
    const val EDIT = "com.twofortyfouram.locale.intent.action.EDIT_SETTING"
    const val FIRE = "com.twofortyfouram.locale.intent.action.FIRE_SETTING"
    const val BUNDLE = "com.twofortyfouram.locale.intent.extra.BUNDLE"
    const val BLURB = "com.twofortyfouram.locale.intent.extra.BLURB"
    private const val OPERATION = "operation"
    private const val PROOF = "authorization"
    private const val VARIABLES = "net.dinglisch.android.tasker.extras.VARIABLES"
    const val TIMEOUT = "net.dinglisch.android.tasker.extras.REQUESTED_TIMEOUT"
    const val FAILED = 2

    fun sign(context: Context, operation: TaskerOperation): String? {
        val key = AutomationAccess.token(context) ?: return null
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key.encodeToByteArray(), "HmacSHA256"))
        return mac.doFinal(("audile-locale-v1:" + operation.name).encodeToByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    fun verify(context: Context, operation: TaskerOperation, proof: String?): Boolean {
        if (proof == null || proof.length != 64) return false
        val expected = sign(context, operation) ?: return false
        return MessageDigest.isEqual(expected.encodeToByteArray(), proof.encodeToByteArray())
    }

    fun previousOperation(intent: Intent): TaskerOperation? = runCatching {
        val name = intent.getBundleExtra(BUNDLE)?.getString(OPERATION) ?: return null
        TaskerOperation.valueOf(name)
    }.getOrNull()

    fun validatedOperation(context: Context, intent: Intent): TaskerOperation? = runCatching {
        val operation = previousOperation(intent) ?: return null
        val proof = intent.getBundleExtra(BUNDLE)?.getString(PROOF)
        operation.takeIf { verify(context, it, proof) }
    }.getOrNull()

    fun configuration(context: Context, operation: TaskerOperation): Bundle? {
        val proof = sign(context, operation) ?: return null
        return Bundle().apply {
            putString(OPERATION, operation.name)
            putString(PROOF, proof)
        }
    }

    fun outputs(extras: Bundle): Bundle = Bundle().apply {
        val variables = Bundle()
        if (extras.containsKey("floating_enabled")) {
            variables.putString("%audile_floating", extras.getBoolean("floating_enabled").toString())
            variables.putString("%audile_notification", extras.getBoolean("notification_enabled").toString())
            variables.putString("%audile_auto", extras.getBoolean("auto_running").toString())
        }
        putBundle(VARIABLES, variables)
    }

    fun error(message: String): Bundle = Bundle().apply {
        putBundle(VARIABLES, Bundle().apply { putString("%errmsg", message) })
    }
}
