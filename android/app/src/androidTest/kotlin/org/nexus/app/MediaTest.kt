package org.nexus.app

import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.AnimatedImageDrawable
import android.media.ExifInterface
import android.util.Base64
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.nexus.app.core.ffi.isSafeSticker
import org.nexus.app.ui.chats.Crop
import org.nexus.app.ui.chats.STARTER_PACK
import org.nexus.app.ui.chats.STICKER_EDGE
import org.nexus.app.ui.chats.VoiceNote
import org.nexus.app.ui.chats.VoicePlayer
import org.nexus.app.ui.chats.VoiceRecorder
import org.nexus.app.ui.chats.decodeSticker
import org.nexus.app.ui.chats.drawCaption
import org.nexus.app.ui.chats.drawCropped
import org.nexus.app.ui.chats.gifToWebp
import org.nexus.app.ui.chats.openedFiles
import org.nexus.app.ui.chats.readAttachment
import org.nexus.app.ui.chats.square
import org.nexus.app.ui.chats.starterSticker
import org.nexus.app.ui.chats.toSticker

/** Needs a phone or emulator: `./gradlew connectedDebugAndroidTest`. */
@RunWith(AndroidJUnit4::class)
class MediaTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    private fun file(name: String) = File(context.openedFiles, name).apply { parentFile!!.mkdirs() }
    private fun uri(file: File) = FileProvider.getUriForFile(context, "${context.packageName}.files", file)

    /** 40 x 20, red, blue and green for 0.3 to 0.6 seconds. */
    private val gif = Base64.decode("R0lGODlhKAAUAIEAAP8AAAAAAAAAAAAAACH/C05FVFNDQVBFMi4wAwEAAAAh+QQAHgAAACwAAAAAKAAUAAAIMAABCBxIsKDBgwgTKlzIsKHDhxAjSpxIsaLFixgzatzIsaPHjyBDihxJsqTJkxQDAgAh+QQBPAABACwAAAAAKAAUAIEAAP8AAAAAAAAAAAAIMAABCBxIsKDBgwgTKlzIsKHDhxAjSpxIsaLFixgzatzIsaPHjyBDihxJsqTJkxQDAgAh+QQBHgABACwAAAAAKAAUAIEA/wAAAAAAAAAAAAAIMAABCBxIsKDBgwgTKlzIsKHDhxAjSpxIsaLFixgzatzIsaPHjyBDihxJsqTJkxQDAgA7", Base64.DEFAULT)

    @Test
    fun gifsBecomeSmallAnimatedWebp() {
        val webp = gifToWebp(gif)
        assertTrue("${webp.size}", webp.size < 250_000)
        val moving = decodeSticker(webp) as AnimatedImageDrawable
        assertEquals(40 to 20, moving.intrinsicWidth to moving.intrinsicHeight)
        fun color(): Int = square(40) { moving.setBounds(0, 0, 40, 20); moving.draw(this) }.getPixel(20, 10)
        val first = color()
        assertTrue("red first", Color.red(first) > 200 && Color.blue(first) < 60)
        val seen = mutableSetOf<Int>()
        instrumentation.runOnMainSync { moving.start() }
        repeat(30) {
            Thread.sleep(50)
            instrumentation.runOnMainSync { color().let { c -> seen += if (Color.red(c) > 200) 1 else if (Color.blue(c) > 200) 2 else 3 } }
        }
        assertEquals("it moves", setOf(1, 2, 3), seen)
        assertThrows(IOException::class.java) { gifToWebp("GIF89a\u00ff\u00ff".toByteArray() + ByteArray(20)) }
    }

    @Test
    fun stickersStaySmallAndClear() {
        val noise = Bitmap.createBitmap(900, 600, Bitmap.Config.ARGB_8888)
        val random = java.util.Random(1)
        for (x in 0 until 900) for (y in 0 until 600) noise.setPixel(x, y, 0xff000000.toInt() or random.nextInt(0xffffff))
        for (crop in listOf(Crop(), Crop(0.5f))) {
            val sticker = square(STICKER_EDGE) { drawCropped(noise, crop, 512f); drawCaption("A caption that is long", 512f) }.toSticker()
            assertTrue("${sticker.size}", sticker.size <= 40_000 && isSafeSticker(sticker))
            val shown = BitmapFactory.decodeByteArray(sticker, 0, sticker.size)
            assertEquals("clear edge", crop.scale < 1, Color.alpha(shown.getPixel(shown.width / 2, 2)) < 50)
        }
        for ((emoji, caption) in STARTER_PACK) assertTrue(starterSticker(emoji, caption).toSticker().size <= 40_000)
        assertNull(decodeSticker(ByteArray(100)))
    }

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
