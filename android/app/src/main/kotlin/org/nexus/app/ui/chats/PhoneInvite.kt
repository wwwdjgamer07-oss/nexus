package org.nexus.app.ui.chats

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import java.io.File
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.nexus.app.NEXUS_ADD_URL
import org.nexus.app.core.ffi.isContactCode
import org.nexus.app.ui.qrSquares

class PhoneContact(val name: String, val number: String)

/** Android's own contact list. It hands over only the number that the user taps, so no permission is needed. */
class PickPhoneNumber : ActivityResultContract<Unit, Uri?>() {
    override fun createIntent(context: Context, input: Unit) = Intent(Intent.ACTION_PICK).setType(Phone.CONTENT_TYPE)
    override fun parseResult(resultCode: Int, intent: Intent?) = intent?.data
}

/** Null if the contacts app returned nothing usable. */
fun Context.readPhoneContact(uri: Uri): PhoneContact? =
    contentResolver.query(uri, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER), null, null, null)?.use {
        if (!it.moveToFirst()) return null
        val number = it.getString(1)?.ifBlank { null } ?: return null
        PhoneContact(it.getString(0) ?: number, number)
    }

/** Works in the phone's camera, in any browser and in the scanner of Nexus. */
fun inviteLink(code: String, name: String = "") =
    "$NEXUS_ADD_URL#$code" + if (name.isEmpty()) "" else "&name=${URLEncoder.encode(name, "UTF-8").replace("+", "%20")}"

fun invitation(link: String) =
    "Add me on NEXUS — chat offline with no internet! Scan this QR code or tap the link to get the app & add me as a friend:\n$link"

/** 128 bytes in hex. */
private val CODE = Regex("(?<![0-9a-fA-F])[0-9a-fA-F]{256}(?![0-9a-fA-F])")

/** The contact code in a link, a message or by itself. Null if there is none, or a damaged one. */
// In a link, the colon may be written as %3A, which ends in a hex digit.
fun contactCodeIn(text: String) = CODE.find(text.replace("%3A", ":", ignoreCase = true))?.let { "nexus:${it.value.lowercase()}" }?.takeIf(::isContactCode)

private val NAME = Regex("[?&]name=([^&#\\s]*)")

/** Names longer than this are cut. */
const val MAX_NAME = 32

fun String.short() = if (codePointCount(0, length) <= MAX_NAME) this else substring(0, offsetByCodePoints(0, MAX_NAME))

/** What a link or QR code says: the code, and the name if there is one. Anyone can change the name on the way. */
fun inviteIn(text: String): ContactDraft? {
    val code = contactCodeIn(text) ?: return null
    val name = try {
        URLDecoder.decode(NAME.find(text)?.groupValues?.get(1).orEmpty(), "UTF-8")
    } catch (_: IllegalArgumentException) {
        ""
    }
    // Nothing that could hide or reorder the text around it.
    return ContactDraft(name.filterNot { it.isISOControl() || it.category == CharCategory.FORMAT }.trim().short(), code)
}

/** One picture of the user's public code, for the app it is shared with. Emptied whenever Nexus starts. */
val Context.sharedQr get() = File(cacheDir, "shared_qr")

private const val QR_CELL = 12

/** The user's invitation link as a picture that explains itself, with [text]. */
suspend fun Context.inviteWithQr(link: String, text: String): Intent = withContext(Dispatchers.IO) {
    val squares = qrSquares(link)
    val size = squares.width * QR_CELL
    val pixels = IntArray(size * size) { if (squares[it % size / QR_CELL, it / size / QR_CELL]) Color.BLACK else Color.WHITE }
    // Always the same name, so old pictures never pile up.
    val file = File(sharedQr.apply { mkdirs() }, "nexus-qr.png")
    val caption = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
        textSize = size / 16f
    }
    // Below the border of the code, so that it stays easy to scan.
    val picture = Bitmap.createBitmap(size, size + size / 10, Bitmap.Config.ARGB_8888)
    picture.eraseColor(Color.WHITE)
    picture.setPixels(pixels, 0, size, 0, 0, size, size)
    Canvas(picture).drawText("Scan to add me on NEXUS", size / 2f, size + size / 40f, caption)
    file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    Intent(Intent.ACTION_SEND)
        .setType("image/png")
        .putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(this@inviteWithQr, "$packageName.files", file))
        .putExtra(Intent.EXTRA_TEXT, text)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}

/** WhatsApp asks which chat. */
fun whatsAppLink(text: String) = "https://wa.me/?text=${URLEncoder.encode(text, "UTF-8").replace("+", "%20")}"

/** False if WhatsApp is not installed. */
private fun Context.openWhatsApp(intent: Intent): Boolean {
    for (app in listOf("com.whatsapp", "com.whatsapp.w4b")) try {
        startActivity(intent.setPackage(app))
        return true
    } catch (_: ActivityNotFoundException) {
    }
    return false
}

/** Opens the SMS app with the text filled in; the user sends it. False if there is no such app. */
private fun Context.composeSms(number: String, text: String) = try {
    // Not every SMS app understands an encoded plus sign. And a single long dash more than doubles the number of SMS.
    startActivity(Intent(Intent.ACTION_SENDTO, "smsto:${number.filter { it.isDigit() || it == '+' }}".toUri()).putExtra("sms_body", text.replace('—', '-')))
    true
} catch (_: ActivityNotFoundException) {
    false
}

/**
 * Ways to reach somebody outside Nexus. Without a [contact], the other app asks who it is for.
 * With a [qrLink], WhatsApp gets it as a picture too.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneSheet(title: String, contact: PhoneContact?, initial: String, onShare: (() -> Unit)?, qrLink: String? = null, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var text by rememberSaveable { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.verticalScroll(rememberScrollState()).imePadding().padding(bottom = 16.dp), Arrangement.spacedBy(8.dp)) {
            Column(Modifier.padding(horizontal = 24.dp), Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (contact != null) Text(contact.number, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text("Message") }, maxLines = 5)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            Choice("Send via SMS", "SMS is not encrypted: your mobile operator can read it.", text.isNotBlank()) {
                if (context.composeSms(contact?.number.orEmpty(), text)) onClose() else error = "This phone has no app that can send SMS."
            }
            Choice("Send via WhatsApp", if (qrLink == null) "Needs internet. You choose the chat there." else "With your QR code as a picture. Needs internet. You choose the chat there.", text.isNotBlank()) {
                scope.launch {
                    try {
                        val message = if (qrLink == null) Intent(Intent.ACTION_VIEW, whatsAppLink(text).toUri()) else context.inviteWithQr(qrLink, text)
                        if (context.openWhatsApp(message)) onClose() else error = "WhatsApp is not installed on this phone. Use SMS instead."
                    } catch (_: IOException) {
                        error = "No space left for the picture."
                    }
                }
            }
            if (onShare != null) Choice("Share Nexus offline", "For somebody next to you: a QR code to chat and get the app.") {
                onClose()
                onShare()
            }
        }
    }
}

@Composable
private fun Choice(title: String, details: String, enabled: Boolean = true, onClick: () -> Unit) =
    Column(Modifier.fillMaxWidth().clickable(enabled, role = Role.Button, onClick = onClick).padding(24.dp, 12.dp)) {
        Text(title, color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleSmall)
        Text(details, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
