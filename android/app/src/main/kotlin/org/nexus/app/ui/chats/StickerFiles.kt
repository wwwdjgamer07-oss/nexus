@file:Suppress("DEPRECATION") // Movie is the only part of Android that hands out the frames of a GIF.

package org.nexus.app.ui.chats

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Movie
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import org.nexus.app.core.ffi.isSafeSticker
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer

const val STICKER_EDGE = 512
private const val STICKER_BYTES = 40_000
private const val GIF_BYTES = 250_000
private const val GIF_MS = 6_000

/** Lossy WebP, which keeps transparency. */
fun Bitmap.webp(quality: Int): ByteArray {
    val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
    return ByteArrayOutputStream().also { compress(format, quality, it) }.toByteArray()
}

/** The best quality that stays below [limit]. */
fun Bitmap.webpUnder(limit: Int): ByteArray {
    for (quality in listOf(85, 70, 55, 40, 25, 10)) webp(quality).let { if (it.size <= limit) return it }
    return Bitmap.createScaledBitmap(this, width / 2, height / 2, true).webpUnder(limit)
}

fun Bitmap.toSticker() = webpUnder(STICKER_BYTES)

// ---- Drawing ----

/** White with a dark edge, so it can be read on everything. Shrinks until it fits. */
fun Canvas.drawCaption(text: String, edge: Float) {
    if (text.isBlank()) return
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        textSize = edge * 0.16f
        strokeJoin = Paint.Join.ROUND
    }
    paint.textSize *= (edge * 0.9f / paint.measureText(text)).coerceAtMost(1f)
    val y = edge * 0.95f - paint.descent()
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = paint.textSize * 0.22f
    paint.color = 0xff0f172a.toInt()
    drawText(text, edge / 2, y, paint)
    paint.style = Paint.Style.FILL
    paint.color = Color.WHITE
    drawText(text, edge / 2, y, paint)
}

/** Part of the photo that the user chose: [scale] 1 fills the square, offsets are parts of its edge. */
data class Crop(val scale: Float = 1f, val x: Float = 0f, val y: Float = 0f)

fun Canvas.drawCropped(photo: Bitmap, crop: Crop, edge: Float) {
    val scale = edge / minOf(photo.width, photo.height) * crop.scale
    val matrix = Matrix().apply {
        setTranslate(-photo.width / 2f, -photo.height / 2f)
        postScale(scale, scale)
        postTranslate(edge / 2 + crop.x * edge, edge / 2 + crop.y * edge)
    }
    drawBitmap(photo, matrix, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
}

fun square(edge: Int, draw: Canvas.() -> Unit): Bitmap = Bitmap.createBitmap(edge, edge, Bitmap.Config.ARGB_8888).also { Canvas(it).draw() }

/** Drawn on the phone from its own emoji, so the pack adds nothing to the app. */
val STARTER_PACK = listOf(
    "👋" to "Hello!", "👍" to "On it", "😂" to "LOL", "❤️" to "Love it", "🎉" to "Yay!", "🙏" to "Thank you",
    "🏃" to "On my way", "📍" to "I'm here", "✅" to "I'm safe", "🆘" to "Need help", "🔋" to "Low battery", "😴" to "Good night",
)

fun starterSticker(emoji: String, caption: String, edge: Int = STICKER_EDGE) = square(edge) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = edge * 0.62f
        textAlign = Paint.Align.CENTER
    }
    drawText(emoji, edge / 2f, edge * 0.64f, paint)
    drawCaption(caption, edge.toFloat())
}

// ---- Showing ----

/** Null if it is not safe to decode or damaged. Moves from Android 9 on. */
fun decodeSticker(content: ByteArray): Drawable? {
    if (!isSafeSticker(content)) return null
    return try {
        if (Build.VERSION.SDK_INT >= 28) ImageDecoder.decodeDrawable(ImageDecoder.createSource(ByteBuffer.wrap(content)))
        else BitmapFactory.decodeByteArray(content, 0, content.size)?.let { BitmapDrawable(null, it) }
    } catch (_: IOException) {
        null
    }
}

// ---- Moving pictures ----

/** Turns a GIF into a small animated WebP, or a GIF with one picture into a still one. Throws if that is not possible. */
fun gifToWebp(gif: ByteArray): ByteArray {
    fun size(at: Int) = (gif[at].toInt() and 0xff) or (gif[at + 1].toInt() and 0xff shl 8)
    // A tiny file can claim to be 65535 pixels wide.
    if (gif.size < 13 || gif.copyOf(4).decodeToString() != "GIF8" || size(6) * size(8).toLong() !in 1..4_000_000) throw IOException("this GIF cannot be used")
    val movie = Movie.decodeByteArray(gif, 0, gif.size)?.takeIf { it.width() > 0 && it.height() > 0 } ?: throw IOException("this GIF cannot be read")
    val length = movie.duration().coerceAtMost(GIF_MS)
    for ((edge, perSecond, quality) in listOf(
        Triple(320, 12, 60), Triple(320, 10, 40), Triple(256, 8, 40), Triple(256, 8, 25), Triple(200, 6, 20), Triple(160, 5, 10),
    )) {
        val scale = (edge.toFloat() / maxOf(movie.width(), movie.height())).coerceAtMost(1f)
        val picture = Bitmap.createBitmap((movie.width() * scale).toInt().coerceAtLeast(1), (movie.height() * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture).apply { scale(scale, scale) }
        val step = 1_000 / perSecond
        val frames = mutableListOf<Pair<ByteArray, Int>>()
        for (at in 0 until length.coerceAtLeast(1) step step) {
            movie.setTime(at)
            canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            movie.draw(canvas, 0f, 0f)
            val frame = picture.webp(quality)
            // Frames that do not change cost nothing.
            if (frames.lastOrNull()?.first.contentEquals(frame)) frames += frames.removeAt(frames.size - 1).let { it.first to it.second + step }
            else frames += frame to step
            if (frames.sumOf { it.first.size } > GIF_BYTES) break
        }
        if (frames.size == 1) return picture.webpUnder(STICKER_BYTES)
        val file = animatedWebp(frames, picture.width, picture.height)
        if (file.size <= GIF_BYTES) return file
    }
    throw IOException("this GIF is too large to travel over the mesh, even at the lowest quality")
}

/**
 * Android can play animated WebP but not write it. The container is simple, though: each frame is the
 * inside of a still WebP. Every frame is complete and is shown for its time in ms.
 */
internal fun animatedWebp(frames: List<Pair<ByteArray, Int>>, width: Int, height: Int): ByteArray {
    fun number(value: Int, bytes: Int) = ByteArray(bytes) { (value shr (8 * it)).toByte() }
    fun chunk(name: String, data: ByteArray) = name.encodeToByteArray() + number(data.size, 4) + data + ByteArray(data.size % 2)
    val size = number(width - 1, 3) + number(height - 1, 3)
    val body = ByteArrayOutputStream()
    body.write("WEBP".encodeToByteArray())
    body.write(chunk("VP8X", byteArrayOf(0x12, 0, 0, 0) + size)) // animation and transparency
    body.write(chunk("ANIM", ByteArray(6))) // clear background, endless
    for ((still, ms) in frames) {
        val picture = ByteArrayOutputStream()
        var at = 12
        while (at + 8 <= still.size) {
            val name = String(still, at, 4, Charsets.ISO_8859_1)
            val length = (0..3).sumOf { (still[at + 4 + it].toInt() and 0xff) shl (8 * it) }
            val end = at + 8 + length + length % 2
            if (length < 0 || end > still.size + 1) throw IOException("damaged frame")
            if (name == "ALPH" || name == "VP8 " || name == "VP8L") picture.write(still, at, minOf(end, still.size) - at)
            at = end
        }
        // Position 0, replacing the frame before.
        body.write(chunk("ANMF", ByteArray(6) + size + number(ms, 3) + byteArrayOf(2) + picture.toByteArray()))
    }
    return "RIFF".encodeToByteArray() + number(body.size(), 4) + body.toByteArray()
}
