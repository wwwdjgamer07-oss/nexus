package org.nexus.app.ui.chats

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.nexus.app.core.ffi.fileLimits
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

/** Decrypted copies for other apps. Emptied whenever Nexus starts. */
val Context.openedFiles get() = File(cacheDir, "open")

/** Deletes the decrypted copy, if the file was ever opened. */
suspend fun Context.forgetOpened(messageId: String) = withContext(Dispatchers.IO) { File(openedFiles, messageId).deleteRecursively() }

/** Name and content. Never reads much more than the limit, whatever size the other app claims. */
fun Context.readFile(uri: Uri): Pair<String, ByteArray> {
    val limit = fileLimits().maxBytes.toInt()
    val name = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { if (it.moveToFirst()) it.getString(0) else null }
    val out = ByteArrayOutputStream()
    val input = contentResolver.openInputStream(uri) ?: throw IOException("this file cannot be read")
    input.use {
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = it.read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
            if (out.size() > limit) throw IOException("files can have up to ${limit / 1024 / 1024} MB")
        }
    }
    return name.orEmpty() to out.toByteArray()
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
