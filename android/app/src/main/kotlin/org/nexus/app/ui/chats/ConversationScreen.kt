package org.nexus.app.ui.chats

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.nexus.app.R
import org.nexus.app.core.Attachment
import org.nexus.app.core.Chat
import org.nexus.app.core.Message
import org.nexus.app.core.Route
import org.nexus.app.core.ffi.Delivery
import org.nexus.app.ui.Composer
import org.nexus.app.ui.Glyph
import org.nexus.app.ui.Notice
import org.nexus.app.ui.RoutePill
import org.nexus.app.ui.theme.palette
import org.nexus.app.ui.timeLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationScreen(
    chat: Chat,
    onBack: () -> Unit,
    onSend: suspend (String) -> String?,
    saving: Boolean,
    onCall: (video: Boolean) -> Unit,
) {
    var error by remember { mutableStateOf<String?>(null) }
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
                    error?.let { Notice("Message not saved", it, Modifier.padding(8.dp)) }
                    Composer(
                        hint = if (chat.route == Route.Queued) "Message, sends when in range" else "Message",
                        onSend = {
                            error = onSend(it)
                            error == null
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
            items(chat.messages.asReversed(), key = { it.id }) { Bubble(it, Modifier.animateItem()) }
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

@Composable
private fun Bubble(message: Message, modifier: Modifier) {
    val content = if (message.mine) Color.White else MaterialTheme.colorScheme.onSurface
    // The corner nearest the sender is tighter, like a speech tail.
    val shape = RoundedCornerShape(16.dp, 16.dp, if (message.mine) 4.dp else 16.dp, if (message.mine) 16.dp else 4.dp)
    Box(modifier.fillMaxWidth(), if (message.mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(
            Modifier
                .widthIn(max = 300.dp)
                .background(if (message.mine) palette.outgoing else palette.incoming, shape)
                .padding(12.dp, 8.dp),
            Arrangement.spacedBy(4.dp),
        ) {
            message.attachment?.let { ShardProgress(it, message.mine, content) }
            if (message.text.isNotEmpty()) Text(message.text, color = content)
            Row(Modifier.align(Alignment.End), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                Text(timeLabel(message.sentAt), style = MaterialTheme.typography.labelSmall, color = content)
                Glyph(R.drawable.ic_lock, "Encrypted", Modifier.size(11.dp), content)
                if (message.mine) DeliveryTick(message.delivery, content)
            }
        }
    }
}

@Composable
private fun ShardProgress(file: Attachment, mine: Boolean, content: Color) {
    // Sending finishes at 6 shards; receiving only needs enough to rebuild the file.
    val total = if (mine) 6 else Attachment.NEEDED
    val done = file.shards.coerceAtMost(total)
    val progress by animateFloatAsState(done / total.toFloat(), label = "shards")
    Row(Modifier.padding(vertical = 4.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Glyph(R.drawable.ic_file, null, Modifier.size(28.dp), content)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(file.name, style = MaterialTheme.typography.titleSmall, color = content, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            if (done < total) {
                LinearProgressIndicator({ progress }, color = content, trackColor = content.copy(alpha = 0.25f), drawStopIndicator = {})
            }
            val status = when {
                done == total -> if (mine) "All 6 shards sent" else "Ready to open"
                mine -> "$done of 6 shards sent"
                else -> "$done of ${Attachment.NEEDED} shards received"
            }
            Text("${file.size} · $status", style = MaterialTheme.typography.labelMedium, color = content)
        }
    }
}

@Composable
fun DeliveryTick(delivery: Delivery, tint: Color) = when (delivery) {
    Delivery.QUEUED -> Glyph(R.drawable.ic_queued, "Queued", Modifier.size(14.dp), tint)
    Delivery.SENT -> Glyph(R.drawable.ic_sent, "Sent", Modifier.size(14.dp), tint)
    Delivery.FAILED -> Glyph(R.drawable.ic_close, "Not delivered", Modifier.size(14.dp), tint)
    Delivery.DELIVERED -> Glyph(R.drawable.ic_delivered, "Delivered", Modifier.size(16.dp), tint)
}
