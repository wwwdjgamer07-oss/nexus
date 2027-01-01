package org.nexus.app.ui.chats

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.nexus.app.R
import org.nexus.app.core.Chat
import org.nexus.app.core.ChatsViewModel
import org.nexus.app.core.Device
import org.nexus.app.core.Message
import org.nexus.app.core.ffi.Media
import org.nexus.app.core.keyPrefix
import org.nexus.app.ui.Avatar
import org.nexus.app.ui.ConservationBanner
import org.nexus.app.ui.DeviceBadge
import org.nexus.app.ui.Glyph
import org.nexus.app.ui.MeshOffNotice
import org.nexus.app.ui.MeshSwitch
import org.nexus.app.ui.Notice
import org.nexus.app.ui.RoutePill
import org.nexus.app.ui.ScreenTitle
import org.nexus.app.ui.plainFieldColors
import org.nexus.app.ui.timeLabel

@Composable
fun ChatsScreen(
    vm: ChatsViewModel,
    device: Device,
    mesh: MeshSwitch,
    onMesh: (Boolean) -> Unit,
    onShare: () -> Unit,
    draft: ContactDraft?,
    onDraft: (ContactDraft?) -> Unit,
    onScan: () -> Unit,
    copied: String?,
    onCopied: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val query by vm.query.collectAsStateWithLifecycle()
    val chats by vm.results.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val myCode by produceState("") { value = vm.contactCode() }
    var showingCode by rememberSaveable { mutableStateOf(false) }
    draft?.let { AddContactDialog(vm, it, onDraft, onScan) { showingCode = true } }
    if (showingCode) MyCodeSheet(myCode) { showingCode = false }

    var invited by remember { mutableStateOf<PhoneContact?>(null) }
    val pick = rememberLauncherForActivityResult(PickPhoneNumber()) { uri ->
        if (uri != null) scope.launch {
            invited = withContext(Dispatchers.IO) { runCatching { context.readPhoneContact(uri) }.getOrNull() }
            if (invited == null) Toast.makeText(context, "This contact has no phone number.", Toast.LENGTH_LONG).show()
        }
    }
    invited?.let {
        PhoneSheet(it.name, it, invitation(myCode), onShare, qrCode = myCode) { invited = null }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            ScreenTitle("Chats")
            Row(verticalAlignment = Alignment.CenterVertically) {
                DeviceBadge(device)
                Box {
                    var menu by remember { mutableStateOf(false) }
                    IconButton({ menu = true }) { Glyph(R.drawable.ic_add, "Add") }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem({ Text("Add contact") }, { menu = false; onDraft(ContactDraft()) })
                        DropdownMenuItem({ Text("Scan QR code") }, { menu = false; onScan() })
                        DropdownMenuItem({ Text("My QR code") }, { menu = false; showingCode = true })
                        DropdownMenuItem({ Text("Invite or message via phone") }, {
                            menu = false
                            try {
                                pick.launch(Unit)
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(context, "This phone has no contacts app.", Toast.LENGTH_LONG).show()
                            }
                        })
                        DropdownMenuItem({ Text("Share Nexus offline") }, { menu = false; onShare() })
                    }
                }
            }
        }
        TextField(
            value = query,
            onValueChange = vm::search,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text("Search chats and messages") },
            leadingIcon = { Glyph(R.drawable.ic_search, null) },
            trailingIcon = if (query.isEmpty()) null else {
                { IconButton({ vm.search("") }) { Glyph(R.drawable.ic_close, "Clear search") } }
            },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            colors = plainFieldColors(),
        )
        if (copied != null) Notice("Add this friend?", "You copied a Nexus friend code. Key ${keyPrefix(copied.removePrefix("nexus:"))}", Modifier.padding(16.dp, 12.dp, 16.dp, 0.dp), R.drawable.ic_add) {
            Row {
                TextButton({
                    scope.launch {
                        val problem = vm.addContact(copied, "")
                        if (problem == null) onCopied() else Toast.makeText(context, problem.replaceFirstChar(Char::uppercase), Toast.LENGTH_LONG).show()
                    }
                }) { Text("Add friend") }
                TextButton(onCopied) { Text("No thanks") }
            }
        }
        if (device.paused) ConservationBanner(device, Modifier.padding(16.dp, 12.dp, 16.dp, 0.dp))
        MeshOffNotice(mesh, { onMesh(true) }, Modifier.padding(16.dp, 12.dp, 16.dp, 0.dp))
        val requests by vm.chats.collectAsStateWithLifecycle()
        val waiting = requests.filter { it.request }
        if (chats.isEmpty() && (waiting.isEmpty() || query.isNotBlank())) {
            Text(
                if (query.isBlank()) "No chats yet. Add a contact to start one." else "Nothing matches \"${query.trim()}\".",
                Modifier.fillMaxWidth().padding(32.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
            if (waiting.isNotEmpty() && query.isBlank()) {
                item(key = "requests") { Text("Message requests", Modifier.padding(16.dp, 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall) }
                items(waiting, key = { it.id }) { RequestRow(it, vm::acceptFriend, vm::declineFriend, Modifier.animateItem()) }
            }
            items(chats, key = { it.id }) { ChatRow(it, Modifier.animateItem()) { onOpen(it.id) } }
        }
    }
}

/** Opening it is not possible before accepting, and the sender learns nothing until then. */
@Composable
private fun RequestRow(chat: Chat, onAccept: suspend (String) -> String?, onDecline: suspend (String) -> String?, modifier: Modifier) {
    val peerId = chat.peerId ?: return
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    Row(modifier.fillMaxWidth().padding(16.dp, 10.dp), Arrangement.spacedBy(12.dp)) {
        Avatar(chat.name)
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Text(chat.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Wants to be friends. Anyone can use any name, so compare the key with them: ${keyPrefix(peerId)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            chat.messages.forEach { Text("“${it.text}”", style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis) }
            error?.let { Text(it.replaceFirstChar(Char::uppercase), color = MaterialTheme.colorScheme.error) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ scope.launch { error = onAccept(peerId) } }) { Text("Accept") }
                OutlinedButton({ scope.launch { error = onDecline(peerId) } }) { Text("Decline") }
            }
        }
    }
}

@Composable
private fun ChatRow(chat: Chat, modifier: Modifier, onClick: () -> Unit) {
    val last = chat.messages.lastOrNull()
    val unread = chat.unread > 0
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp, 10.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        Avatar(chat.name)
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Text(chat.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (last != null) {
                    Text(timeLabel(last.sentAt), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                if (last?.mine == true) DeliveryTick(last.delivery, MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    last?.preview().orEmpty(),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (unread) FontWeight.Medium else FontWeight.Normal,
                    color = if (unread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (unread) {
                    Badge(
                        Modifier.semantics { contentDescription = "${chat.unread} unread" },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                    ) { Text(if (chat.unread > 99) "99+" else "${chat.unread}") }
                }
            }
            RoutePill(chat.route)
        }
    }
}

private fun Message.preview() = file?.run {
    when (media) {
        Media.STICKER -> "Sticker"
        Media.GIF -> "GIF"
        null -> voiceMs?.let { "Voice note, ${durationLabel(it.toInt())}" } ?: name
    }
} ?: text
