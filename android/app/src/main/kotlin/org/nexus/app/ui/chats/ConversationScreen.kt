package org.nexus.app.ui.chats

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.nexus.app.R
import org.nexus.app.core.Chat
import org.nexus.app.core.Message
import org.nexus.app.core.Route
import org.nexus.app.core.ffi.Delivery
import org.nexus.app.core.ffi.FileRecord
import org.nexus.app.core.ffi.FileState
import org.nexus.app.core.ffi.fileLimits
import org.nexus.app.ui.Composer
import org.nexus.app.ui.Glyph
import org.nexus.app.ui.Notice
import org.nexus.app.ui.RoutePill
import org.nexus.app.ui.theme.palette
import org.nexus.app.ui.timeLabel
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationScreen(
    chat: Chat,
    onBack: () -> Unit,
    onSend: suspend (String) -> String?,
    saving: Boolean,
    onCall: (video: Boolean) -> Unit,
    onAttach: suspend (read: () -> Pair<String, ByteArray>) -> String?,
    onOpenFile: suspend (messageId: String, open: suspend (ByteArray) -> Unit) -> String?,
    onRemoveFile: suspend (messageId: String) -> String?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    /** Title and details. */
    var error by remember { mutableStateOf<Pair<String, String>?>(null) }
    var attaching by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            attaching = true
            error = onAttach { context.readFile(uri) }?.let { "File not sent" to it }
            attaching = false
        }
    }
    var smsText by rememberSaveable { mutableStateOf<String?>(null) }
    smsText?.let { text ->
        SmsDialog({ smsText = null }) {
            smsText = null
            if (!context.composeSms(text)) error = "No SMS app" to "This phone has no app that can send SMS."
        }
    }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    fun remove(id: String) {
        scope.launch {
            context.forgetOpened(id)
            error = onRemoveFile(id)?.let { "File not removed" to it }
        }
    }
    deleting?.let { id ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete this file?") },
            text = { Text("It is deleted from this phone only.") },
            confirmButton = { TextButton({ deleting = null; remove(id) }) { Text("Delete") } },
            dismissButton = { TextButton({ deleting = null }) { Text("Cancel") } },
        )
    }
    // Messages count as stuck after a while, even if nothing else changes.
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(15.seconds)
            value = System.currentTimeMillis()
        }
    }
    val list = rememberLazyListState()
    // Follow new messages. The list is reversed, so item 0 is the newest.
    LaunchedEffect(chat.messages.size) { list.animateScrollToItem(0) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(chat.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        RoutePill(chat.route)
                    }
                },
                navigationIcon = { IconButton(onBack) { Glyph(R.drawable.ic_back, "Back", tint = MaterialTheme.colorScheme.onSurface) } },
                actions = {
                    if (chat.peerId != null) {
                        val far = if (chat.onWifi) null else "Calls need a direct Wi-Fi link to ${chat.name}"
                        CallButton(R.drawable.ic_call, "Voice call", far) { onCall(false) }
                        CallButton(R.drawable.ic_videocam, "Video call", far ?: "Video is off while saving battery".takeIf { saving }) { onCall(true) }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        bottomBar = {
            Surface {
                Column(Modifier.navigationBarsPadding().imePadding()) {
                    error?.let { (title, text) -> Notice(title, text.replaceFirstChar(Char::uppercase), Modifier.padding(8.dp)) }
                    Composer(
                        hint = if (chat.route == Route.Queued) "Message, sends when in range" else "Message",
                        onSend = {
                            error = onSend(it)?.let { reason -> "Message not saved" to reason }
                            error == null
                        },
                        leading = if (chat.peerId == null) null else {
                            {
                                IconButton({ pick.launch("*/*") }, Modifier.padding(bottom = 4.dp).size(48.dp), enabled = !attaching) {
                                    if (attaching) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                    else Glyph(R.drawable.ic_attach, "Attach a file")
                                }
                            }
                        },
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            state = list,
            reverseLayout = true,
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(chat.messages.asReversed(), key = { it.id }) { message ->
                Bubble(
                    message, saving, isStuck(message, now), Modifier.animateItem(),
                    onSms = { smsText = message.text },
                    onOpen = {
                        val name = message.file?.name.orEmpty()
                        scope.launch { error = onOpenFile(message.id) { context.openFile(message.id, name, it) }?.let { "File not opened" to it } }
                    },
                    onRemove = { if (message.file?.state == FileState.READY) deleting = message.id else remove(message.id) },
                )
            }
            item(key = "encrypted") {
                Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
                    Glyph(R.drawable.ic_lock, null, Modifier.size(14.dp))
                    Text("End-to-end encrypted", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Greyed out when [blocked]; a tap then says why. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CallButton(@DrawableRes icon: Int, label: String, blocked: String?, onClick: () -> Unit) {
    val tooltip = rememberTooltipState()
    val scope = rememberCoroutineScope()
    TooltipBox(
        TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        { PlainTooltip { Text(blocked ?: label) } },
        tooltip,
    ) {
        IconButton(
            onClick = { if (blocked == null) onClick() else scope.launch { tooltip.show() } },
            modifier = Modifier.semantics { if (blocked != null) stateDescription = blocked },
        ) {
            Glyph(icon, label, tint = if (blocked == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
        }
    }
}

private val STUCK_AFTER = 2.minutes

/** Not delivered in time, even if another phone carries it. Only for text: files do not fit an SMS. */
fun isStuck(message: Message, now: Long) = message.mine && message.file == null && message.delivery != Delivery.DELIVERED &&
    (message.delivery == Delivery.FAILED || now - message.sentAt > STUCK_AFTER.inWholeMilliseconds)

@Composable
private fun SmsDialog(onClose: () -> Unit, onOpen: () -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text("Send via SMS?") },
    text = { Text("SMS is not encrypted: your mobile operator can read it.") },
    confirmButton = { TextButton(onOpen) { Text("Open SMS app") } },
    dismissButton = { TextButton(onClose) { Text("Cancel") } },
)

@Composable
private fun Bubble(
    message: Message,
    saving: Boolean,
    stuck: Boolean,
    modifier: Modifier,
    onSms: () -> Unit,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    val content = if (message.mine) Color.White else MaterialTheme.colorScheme.onSurface
    // The corner nearest the sender is tighter, like a speech tail.
    val shape = RoundedCornerShape(16.dp, 16.dp, if (message.mine) 4.dp else 16.dp, if (message.mine) 16.dp else 4.dp)
    Column(modifier.fillMaxWidth(), horizontalAlignment = if (message.mine) Alignment.End else Alignment.Start) {
        Column(
            Modifier
                .widthIn(max = 300.dp)
                .background(if (message.mine) palette.outgoing else palette.incoming, shape)
                .padding(12.dp, 8.dp),
            Arrangement.spacedBy(4.dp),
        ) {
            message.file?.let { FileContent(it, message, saving, content, onOpen, onRemove) }
            if (message.text.isNotEmpty()) Text(message.text, color = content)
            Row(Modifier.align(Alignment.End), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                Text(timeLabel(message.sentAt), style = MaterialTheme.typography.labelSmall, color = content)
                Glyph(R.drawable.ic_lock, "Encrypted", Modifier.size(11.dp), content)
                if (message.mine) DeliveryTick(message.delivery, content)
            }
        }
        if (stuck) TextButton(onSms) { Text("Send via SMS", style = MaterialTheme.typography.labelMedium) }
    }
}

/** Any [SHARDS_NEEDED] of the 6 shards rebuild a file. */
private val SHARDS_NEEDED = fileLimits().shardsNeeded.toInt()

@Composable
private fun FileContent(file: FileRecord, message: Message, saving: Boolean, content: Color, onOpen: () -> Unit, onRemove: () -> Unit) {
    val moving = when (file.state) {
        FileState.SENDING -> message.delivery == Delivery.QUEUED || message.delivery == Delivery.SENT
        FileState.RECEIVING, FileState.NO_ROOM -> true
        else -> false
    }
    val done = file.shards.toInt().coerceAtMost(SHARDS_NEEDED)
    val status = when (file.state) {
        FileState.READY -> null
        FileState.REMOVED -> if (message.mine) "Cancelled" else "Deleted"
        FileState.EXPIRED -> "Never arrived completely"
        FileState.NO_ROOM -> "No room for it. Delete another file."
        else -> when {
            !moving -> if (message.delivery == Delivery.DELIVERED) "Delivered" else "Not delivered"
            saving -> "Paused while saving battery"
            else -> "${file.percent}%, $done of $SHARDS_NEEDED shards " + if (message.mine) "sent" else "received"
        }
    }
    val progress by animateFloatAsState(file.percent.toInt() / 100f, label = "shards")
    Row(Modifier.padding(vertical = 4.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Glyph(R.drawable.ic_file, null, Modifier.size(28.dp), content)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(file.name, style = MaterialTheme.typography.titleSmall, color = content, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            if (moving) LinearProgressIndicator({ progress }, color = content, trackColor = content.copy(alpha = 0.25f), drawStopIndicator = {})
            val size = Formatter.formatShortFileSize(LocalContext.current, file.size.toLong())
            Text(listOfNotNull(size, status).joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = content)
        }
    }
    if (file.state == FileState.READY || moving) Row {
        val colors = ButtonDefaults.textButtonColors(contentColor = content)
        if (file.state == FileState.READY) TextButton(onOpen, colors = colors) { Text("Open") }
        TextButton(onRemove, colors = colors) { Text(if (file.state == FileState.READY) "Delete" else "Cancel") }
    }
}

@Composable
fun DeliveryTick(delivery: Delivery, tint: Color) = when (delivery) {
    Delivery.QUEUED -> Glyph(R.drawable.ic_queued, "Queued", Modifier.size(14.dp), tint)
    Delivery.SENT -> Glyph(R.drawable.ic_sent, "Sent", Modifier.size(14.dp), tint)
    Delivery.FAILED -> Glyph(R.drawable.ic_close, "Not delivered", Modifier.size(14.dp), tint)
    Delivery.DELIVERED -> Glyph(R.drawable.ic_delivered, "Delivered", Modifier.size(16.dp), tint)
}
