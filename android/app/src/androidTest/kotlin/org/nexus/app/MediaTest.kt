package org.nexus.app

import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.ExifInterface
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.nexus.app.ui.chats.VoiceNote
import org.nexus.app.ui.chats.VoicePlayer
import org.nexus.app.ui.chats.VoiceRecorder
import org.nexus.app.ui.chats.openedFiles
import org.nexus.app.ui.chats.readAttachment
import java.io.File
import java.io.IOException

/** Needs a phone or emulator: `./gradlew connectedDebugAndroidTest`. */
@RunWith(AndroidJUnit4::class)
class MediaTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    private fun file(name: String) = File(context.openedFiles, name).apply { parentFile!!.mkdirs() }
    private fun uri(file: File) = FileProvider.getUriForFile(context, "${context.packageName}.files", file)

    @Test
    fun photoGetsSmallerUprightAndLosesItsLocation() {
        val photo = Bitmap.createBitmap(4000, 3000, Bitmap.Config.ARGB_8888)
        for (x in 0 until 4000 step 4) for (y in 0 until 3000 step 4) photo.setPixel(x, y, Color.rgb(x % 256, y % 256, (x * y) % 256))
        val file = file("camera.jpeg")
        photo.setHasAlpha(false)
        file.outputStream().use { photo.compress(Bitmap.CompressFormat.JPEG, 100, it) }
        ExifInterface(file.path).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, "${ExifInterface.ORIENTATION_ROTATE_90}")
            setAttribute(ExifInterface.TAG_GPS_LATITUDE, "28/1,36/1,0/1")
            setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, "N")
            saveAttributes()
        }
        // The original may be over the limit.
        val (name, content) = context.readAttachment(uri(file), limit = 1_000_000)
        assertEquals("camera.jpg", name)
        assertTrue("${content.size} of ${file.length()}", content.size < file.length() / 3)
        val small = BitmapFactory.decodeByteArray(content, 0, content.size)
        assertEquals(960 to 1280, small.width to small.height)
        assertNull(ExifInterface(content.inputStream()).getAttribute(ExifInterface.TAG_GPS_LATITUDE))
        file.delete()
    }

    @Test
    fun otherFilesStayAsTheyAreAndLargeOnesAreRefused() {
        val file = file("clip.mp4").apply { writeBytes(ByteArray(50_000) { it.toByte() }) }
        assertTrue(file.readBytes().contentEquals(context.readAttachment(uri(file), 50_000).second))
        val reason = assertThrows(IOException::class.java) { context.readAttachment(uri(file), 49_999) }.message!!
        assertTrue(reason, "Trim a video" in reason)
        // Not a photo, whatever its name says.
        val fake = file("fake.jpg").apply { writeText("hello") }
        assertEquals("hello", context.readAttachment(uri(fake), 100).second.decodeToString())
        listOf(file, fake).forEach { it.delete() }
    }

    private fun until(check: () -> Boolean) {
        repeat(300) {
            var done = false
            instrumentation.runOnMainSync { done = check() }
            if (done) return
            Thread.sleep(100)
        }
        throw AssertionError("timed out")
    }

    @Test
    fun voiceIsRecordedSmallAndPlaysFromMemory() {
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.RECORD_AUDIO)
        // Android gives the microphone only to an app on the screen.
        instrumentation.startActivitySync(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        lateinit var recorder: VoiceRecorder
        lateinit var player: VoicePlayer
        var note: VoiceNote? = null
        instrumentation.runOnMainSync {
            recorder = VoiceRecorder(context)
            player = VoicePlayer(context)
            assertTrue(recorder.start {})
        }
        Thread.sleep(4_000)
        instrumentation.runOnMainSync { note = recorder.finish() }
        assertNotNull(note)
        val (length, size) = note!!.durationMs to note!!.content.size
        // Up to 4 bytes per ms is 32 kbps, or 240 kB per minute.
        assertTrue("$size bytes, $length ms", length >= 3_500 && size in 1_000..length * 4 + 4_000)
        assertFalse(File(context.openedFiles, "recording.m4a").exists())

        instrumentation.runOnMainSync { player.play("1", note!!.content) }
        until { player.playing && player.positionMs > 300 }
        instrumentation.runOnMainSync {
            player.pause()
            assertFalse(player.playing)
            player.resume()
        }
        until { !player.playing } // at the end
        instrumentation.runOnMainSync {
            assertThrows(IOException::class.java) { player.play("2", ByteArray(500)) }
            player.stop()
            assertTrue(recorder.start {})
            assertNull("too short", recorder.finish())
        }
    }
}
