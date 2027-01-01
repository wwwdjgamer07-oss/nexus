package org.nexus.app.ui.chats

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import java.net.URLEncoder
import java.util.Locale

/** [international] is like +919876543210, or null if the country is not known. */
class PhoneContact(val name: String, val number: String, val international: String?)

/** Android's own contact list. It hands over only the number that the user taps, so no permission is needed. */
class PickPhoneNumber : ActivityResultContract<Unit, Uri?>() {
    override fun createIntent(context: Context, input: Unit) = Intent(Intent.ACTION_PICK).setType(Phone.CONTENT_TYPE)
    override fun parseResult(resultCode: Int, intent: Intent?) = intent?.data
}

/** Null if the contacts app returned nothing usable. */
fun Context.readPhoneContact(uri: Uri): PhoneContact? =
    contentResolver.query(uri, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER, Phone.NORMALIZED_NUMBER), null, null, null)?.use {
        if (!it.moveToFirst()) return null
        val number = it.getString(1)?.ifBlank { null } ?: return null
        val phone = getSystemService(TelephonyManager::class.java)
        val country = listOf(phone?.simCountryIso, phone?.networkCountryIso, Locale.getDefault().country).firstOrNull { iso -> !iso.isNullOrEmpty() }
        val international = it.getString(2)?.ifBlank { null } ?: number.takeIf { it.trim().startsWith('+') } ?: country?.let { iso -> PhoneNumberUtils.formatNumberToE164(number, iso.uppercase(Locale.ROOT)) }
        PhoneContact(it.getString(0) ?: number, number, international)
    }

/** Without a number, WhatsApp asks for the chat. */
fun whatsAppLink(international: String?, text: String) =
    "https://wa.me/${international.orEmpty().filter { it in '0'..'9' }}?text=${URLEncoder.encode(text, "UTF-8").replace("+", "%20")}"

/** Opens WhatsApp with the text filled in. False if it is not installed. */
private fun Context.composeWhatsApp(international: String?, text: String): Boolean {
    val intent = Intent(Intent.ACTION_VIEW, whatsAppLink(international, text).toUri())
    for (app in listOf("com.whatsapp", "com.whatsapp.w4b")) try {
        startActivity(intent.setPackage(app))
        return true
    } catch (_: ActivityNotFoundException) {
    }
    return false
}

/** Opens the SMS app with the text filled in; the user sends it. False if there is no such app. */
private fun Context.composeSms(number: String, text: String) = try {
    // Not every SMS app understands an encoded plus sign.
    startActivity(Intent(Intent.ACTION_SENDTO, "smsto:${number.filter { it.isDigit() || it == '+' }}".toUri()).putExtra("sms_body", text))
    true
} catch (_: ActivityNotFoundException) {
    false
}

/** Ways to reach somebody outside Nexus. Without a [contact], the other app asks who it is for. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneSheet(title: String, contact: PhoneContact?, initial: String, onShare: (() -> Unit)?, onClose: () -> Unit) {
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
            val who = if (contact != null && contact.international == null) " You choose the chat there." else ""
            Choice("Send via WhatsApp", "Needs internet.$who", text.isNotBlank()) {
                if (context.composeWhatsApp(contact?.international, text)) onClose() else error = "WhatsApp is not installed on this phone. Use SMS instead."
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
