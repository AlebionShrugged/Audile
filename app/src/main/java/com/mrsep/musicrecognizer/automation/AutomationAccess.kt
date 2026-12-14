package com.mrsep.musicrecognizer.automation

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * A revocable bearer capability. Stored outside backups; never logged or broadcast.
 * No token means no external commands. All entry points share this gate.
 */
internal object AutomationAccess {
    const val PREFIX = "com.mrsep.musicrecognizer.automation."
    const val EXTRA_TOKEN = "token"

    private fun file(context: Context) =
        AtomicFile(File(context.noBackupFilesDir, "automation-token"))

    @Synchronized
    fun token(context: Context): String? = try {
        file(context).readFully().decodeToString().takeIf { it.length == 64 }
    } catch (_: IOException) {
        null
    }

    @Synchronized
    fun rotate(context: Context): String {
        val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val value = bytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }
        val storage = file(context)
        val stream = storage.startWrite()
        try {
            stream.write(value.encodeToByteArray())
            storage.finishWrite(stream)
        } catch (e: IOException) {
            storage.failWrite(stream)
            throw e
        }
        return value
    }

    @Synchronized
    fun disable(context: Context) = file(context).delete()

    fun authorized(context: Context, presented: String?): Boolean {
        if (presented == null || presented.length != 64) return false
        val stored = token(context) ?: return false
        return MessageDigest.isEqual(stored.encodeToByteArray(), presented.encodeToByteArray())
    }
}
