package org.nexus.app.ui.chats

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.text.format.Formatter
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

/** Decrypted copies for other apps. Emptied whenever Nexus starts. */
val Context.openedFiles get() = File(cacheDir, "open")

/** Deletes the decrypted copy, if the file was ever opened. */
suspend fun Context.forgetOpened(messageId: String) = withContext(Dispatchers.IO) { File(openedFiles, messageId).deleteRecursively() }

private const val MAX_PHOTO_EDGE = 1280
private const val PHOTO_QUALITY = 75

/** Name and content, ready to send. Photos are made smaller; everything else goes as it is. */
fun Context.readAttachment(uri: Uri, limit: Int): Pair<String, ByteArray> {
    val (name, size) = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
        ?.use { if (it.moveToFirst()) it.getString(0).orEmpty() to it.getLong(1) else null } ?: ("" to 0L)
    val photo = compressPhoto(uri)
    if (photo != null && photo.second.size <= limit && (size <= 0 || photo.second.size < size)) {
        return "${name.substringBeforeLast('.').ifEmpty { "photo" }}.${photo.first}" to photo.second
    }
    return name to readFile(uri, limit, size)
}

/** Extension and content, or null if this is not a photo that Android can read. Location and camera data are left out. */
private fun Context.compressPhoto(uri: Uri): Pair<String, ByteArray>? {
    val type = contentResolver.getType(uri).orEmpty()
    if (!type.startsWith("image/") || type == "image/gif") return null // a GIF would stop moving
    val photo = try {
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val (width, height) = photoSize(info.size.width, info.size.height)
                decoder.setTargetSize(width, height)
            }
        } else decodeOnAndroid8(uri)
    } catch (_: IOException) {
        null
    } ?: return null
    val out = ByteArrayOutputStream()
    // JPEG has no transparency.
    @Suppress("DEPRECATION")
    val format = if (photo.hasAlpha()) Bitmap.CompressFormat.WEBP else Bitmap.CompressFormat.JPEG
    photo.compress(format, PHOTO_QUALITY, out)
    photo.recycle()
    return (if (format == Bitmap.CompressFormat.JPEG) "jpg" else "webp") to out.toByteArray()
}

/** Without ImageDecoder, turning the photo upright is up to us. */
private fun Context.decodeOnAndroid8(uri: Uri): Bitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    if (options.outWidth <= 0) return null
    val (width, _) = photoSize(options.outWidth, options.outHeight)
    val full = BitmapFactory.Options().apply { inSampleSize = (options.outWidth / width).coerceAtLeast(1).takeHighestOneBit() }
    val photo = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, full) } ?: return null
    @Suppress("ExifInterface") // The library is only better on versions older than ours.
    val turn = when (contentResolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 0) }) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    val scale = width.toFloat() / photo.width
    return Bitmap.createBitmap(photo, 0, 0, photo.width, photo.height, Matrix().apply { setScale(scale, scale); postRotate(turn) }, true)
}

/** Same shape, and no edge longer than [MAX_PHOTO_EDGE]. */
fun photoSize(width: Int, height: Int): Pair<Int, Int> {
    val longest = maxOf(width, height)
    if (longest <= MAX_PHOTO_EDGE) return width to height
    fun scaled(edge: Int) = (edge.toLong() * MAX_PHOTO_EDGE / longest).toInt().coerceAtLeast(1)
    return scaled(width) to scaled(height)
}

/** Never reads much more than the limit, whatever [size] the other app claims. */
private fun Context.readFile(uri: Uri, limit: Int, size: Long): ByteArray {
    fun tooLarge(): Nothing {
        val (most, own) = listOf(limit.toLong(), size).map { Formatter.formatShortFileSize(this, it) }
        throw IOException("this phone can send up to $most at the moment" + (if (size > limit) ", and this file has $own" else "") + ". Trim a video or lower its quality first.")
    }
    if (size > limit) tooLarge()
    val out = ByteArrayOutputStream()
    val input = contentResolver.openInputStream(uri) ?: throw IOException("this file cannot be read")
    input.use {
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = it.read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
            if (out.size() > limit) tooLarge()
        }
    }
    return out.toByteArray()
}

/** Shows the file in an app for its type, or offers to pass it on if there is none. */
suspend fun Context.openFile(messageId: String, name: String, content: ByteArray) {
    // One folder per message: two files may have the same name.
    val file = File(File(openedFiles, messageId), name)
    withContext(Dispatchers.IO) {
        file.parentFile?.mkdirs()
        file.writeBytes(content)
    }
    val uri = FileProvider.getUriForFile(this, "$packageName.files", file)
    val type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"
    try {
        startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    } catch (_: ActivityNotFoundException) {
        val send = Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(send, null))
    }
}

/** Opens the SMS app with the text filled in. The user picks the number and sends. False if there is no such app. */
fun Context.composeSms(text: String) = try {
    startActivity(Intent(Intent.ACTION_SENDTO, "smsto:".toUri()).putExtra("sms_body", text))
    true
} catch (_: ActivityNotFoundException) {
    false
}
