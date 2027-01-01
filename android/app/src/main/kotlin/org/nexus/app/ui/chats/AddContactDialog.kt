package org.nexus.app.ui.chats

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.io.IOException
import java.io.Serializable
import kotlinx.coroutines.launch
import org.nexus.app.core.ChatsViewModel
import org.nexus.app.ui.QrCode

/** What has been filled in so far. Survives the trip to the scanner. */
data class ContactDraft(val name: String = "", val code: String = "") : Serializable

/** Two people swap public codes, by camera or by any app they already trust, before they can write. */
@Composable
fun AddContactDialog(vm: ChatsViewModel, draft: ContactDraft, onDraft: (ContactDraft?) -> Unit, onScan: () -> Unit, onMyCode: () -> Unit) {
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { onDraft(null) },
        title = { Text("Add contact") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
                Text("Scan your friend's code. When your phones meet, they get a request and accept it. Or they scan your code too.")
                Button(onScan, Modifier.fillMaxWidth()) { Text("Scan QR code") }
                OutlinedButton(onMyCode, Modifier.fillMaxWidth()) { Text("Show my code") }
                OutlinedTextField(draft.name, { onDraft(draft.copy(name = it)) }, Modifier.fillMaxWidth(), label = { Text("Name (optional)") }, singleLine = true)
                OutlinedTextField(draft.code, { onDraft(draft.copy(code = it)) }, Modifier.fillMaxWidth(), label = { Text("Friend's link or code") }, maxLines = 3)
                error?.let { Text(it.replaceFirstChar(Char::uppercase), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                {
                    scope.launch {
                        val pasted = inviteIn(draft.code)
                        error = if (draft.name.isBlank() && pasted != null) vm.addInvited(pasted, confirmed = true) {} else vm.addContact(pasted?.code ?: draft.code, draft.name)
                        if (error == null) onDraft(null)
                    }
                },
                enabled = draft.code.isNotBlank(),
            ) { Text("Add") }
        },
        dismissButton = { TextButton({ onDraft(null) }) { Text("Cancel") } },
    )
}

/** The code is public, so it may be copied and sent anywhere. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyCodeSheet(link: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp, 0.dp, 24.dp, 24.dp),
            Arrangement.spacedBy(16.dp),
            Alignment.CenterHorizontally,
        ) {
            Text("My QR code", style = MaterialTheme.typography.titleMedium)
            if (link.isNotEmpty()) QrCode(link, "QR code that adds me on Nexus", 300.dp)
            Text(
                "Your friend scans this with their camera or in Nexus. Once your phones meet, you accept their request in Chats.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton({
                    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Nexus invitation", link))
                    // Newer versions say so themselves.
                    if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                }, enabled = link.isNotEmpty()) { Text("Copy link") }
                Button({
                    scope.launch {
                        try {
                            context.startActivity(Intent.createChooser(context.inviteWithQr(link, invitation(link)), null))
                        } catch (_: IOException) {
                            Toast.makeText(context, "No space left for the picture.", Toast.LENGTH_LONG).show()
                        }
                    }
                }, enabled = link.isNotEmpty()) { Text("Share") }
            }
        }
    }
}
