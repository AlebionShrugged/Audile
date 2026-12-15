package com.mrsep.musicrecognizer.automation

import android.content.Context
import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AutomationAccessTest {
    private lateinit var directory: File
    private lateinit var context: Context

    @Before
    fun setUp() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        directory = File(target.cacheDir, UUID.randomUUID().toString()).apply { mkdirs() }
        context = object : ContextWrapper(target) {
            override fun getNoBackupFilesDir(): File = directory
        }
    }

    @After
    fun tearDown() {
        directory.deleteRecursively()
    }

    @Test
    fun disabledByDefaultAndRejectsMissingCredentials() {
        assertNull(AutomationAccess.token(context))
        assertFalse(AutomationAccess.authorized(context, null))
        assertFalse(AutomationAccess.authorized(context, "a".repeat(64)))
    }

    @Test
    fun pluginAuthorizationIsActionScopedAndRevocable() {
        AutomationAccess.rotate(context)
        val proof = TaskerProtocol.sign(context, TaskerOperation.FLOATING_ON)
        assertNotNull(proof)
        assertTrue(TaskerProtocol.verify(context, TaskerOperation.FLOATING_ON, proof))
        assertFalse(TaskerProtocol.verify(context, TaskerOperation.AUTO_ON, proof))
        AutomationAccess.rotate(context)
        assertFalse(TaskerProtocol.verify(context, TaskerOperation.FLOATING_ON, proof))
    }

    @Test
    fun authorizationRequiresExactCurrentToken() {
        val first = AutomationAccess.rotate(context)
        assertEquals(64, first.length)
        assertTrue(AutomationAccess.authorized(context, first))
        assertFalse(AutomationAccess.authorized(context, first.dropLast(1)))
        val second = AutomationAccess.rotate(context)
        assertNotEquals(first, second)
        assertFalse(AutomationAccess.authorized(context, first))
        assertTrue(AutomationAccess.authorized(context, second))
        AutomationAccess.disable(context)
        assertFalse(AutomationAccess.authorized(context, second))
    }
}
