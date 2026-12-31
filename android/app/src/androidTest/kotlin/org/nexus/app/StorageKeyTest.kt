package org.nexus.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.nexus.app.core.ffi.Core
import org.nexus.app.core.ffi.PowerMode
import org.nexus.app.core.ffi.deviceProfile
import org.nexus.app.core.storageKey
import java.io.File

/** Needs a phone or emulator: `./gradlew connectedDebugAndroidTest`. */
@RunWith(AndroidJUnit4::class)
class StorageKeyTest {
    private val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "key-test").apply {
        deleteRecursively()
        mkdirs()
    }

    @After
    fun clean() {
        dir.deleteRecursively()
    }

    @Test
    fun keyIsStableWrappedAndOpensTheRustCore() {
        val key = storageKey(dir)
        assertEquals(32, key.size)
        assertArrayEquals(key, storageKey(dir))
        val stored = File(dir, "storage.key").readBytes()
        assertFalse("stored in the clear", stored.asList().windowed(32).contains(key.asList()))

        val profile = deviceProfile(8_000u, 10_000u, 8u, false, false, PowerMode.BALANCED)
        val code = Core.open(dir.path, key, profile, 0).use { it.contactCode() }
        Core.open(dir.path, storageKey(dir), profile, 0).use { assertEquals(code, it.contactCode()) }
    }

    @Test
    fun missingOrDamagedKeyIsNeverReplaced() {
        storageKey(dir)
        val file = File(dir, "storage.key")
        val damaged = file.readBytes().also { it[20] = (it[20] + 1).toByte() }
        file.writeBytes(damaged)
        assertThrows(Exception::class.java) { storageKey(dir) }
        assertArrayEquals(damaged, file.readBytes())

        file.delete()
        File(dir, "private.db").writeText("x")
        assertThrows(IllegalStateException::class.java) { storageKey(dir) }
        assertFalse(file.exists())
    }
}
