package org.nexus.app.ui.chats

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.SystemClock
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.IOException
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.nexus.app.R
import org.nexus.app.core.Chat
import org.nexus.app.core.ChatsViewModel
import org.nexus.app.core.Message
import org.nexus.app.core.Route
import org.nexus.app.core.StickersViewModel
import org.nexus.app.core.ffi.Delivery
import org.nexus.app.core.ffi.FileRecord
import org.nexus.app.core.ffi.FileState
import org.nexus.app.core.ffi.Media
import org.nexus.app.core.ffi.StickerRecord
import org.nexus.app.core.ffi.shardsNeeded
import org.nexus.app.core.keyPrefix
import org.nexus.app.mesh.RelayState
import org.nexus.app.mesh.WorldRelay
import org.nexus.app.mesh.askForBluetooth
import org.nexus.app.mesh.askForWifi
import org.nexus.app.mesh.bluetoothOn
import org.nexus.app.mesh.granted
import org.nexus.app.mesh.wifiOn
import org.nexus.app.ui.ChatAvatar
import org.nexus.app.ui.Composer
import org.nexus.app.ui.Glyph
import org.nexus.app.ui.Notice
import org.nexus.app.ui.Pill
import org.nexus.app.ui.theme.palette
import org.nexus.app.ui.timeLabel
import org.nexus.app.ui.transportLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationScreen(
    chat: Chat,
    vm: ChatsViewModel,
    relay: WorldRelay,
    /** A message to scroll to, until [onShown]. */
    shown: String?,
    onShown: () -> Unit,
    onBack: () -> Unit,
    onSend: suspend (text: String, replyTo: String?) -> String?,
    saving: Boolean,
    onCall: (video: Boolean) -> Unit,
    /** In bytes, for a file. */
    maxFile: Int,
    onVoice: suspend (VoiceNote) -> String?,
    onAttach: suspend (read: () -> Pair<String, ByteArray>) -> String?,
    onOpenFile: suspend (messageId: String, open: suspend (ByteArray) -> Unit) -> String?,
    onRemoveFile: suspend (messageId: String) -> String?,
    stickers: StickersViewModel,
    /** Where a sticker can be forwarded to. */
    friends: List<Chat>,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val relayState by relay.state.collectAsStateWithLifecycle()
    val failing by relay.failing.collectAsStateWithLifecycle()
    /** Title and details. */
    var error by remember { mutableStateOf<Pair<String, String>?>(null) }
    var attaching by remember { mutableStateOf(false) }
    /** Waits for the user's decision. */
    var large by remember { mutableStateOf<Pair<String, ByteArray>?>(null) }
    suspend fun attach(file: Pair<String, ByteArray>) {
        error = onAttach { file }?.let { "File not sent" to it }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            attaching = true
            try {
                val file = withContext(Dispatchers.IO) { context.readAttachment(uri, maxFile) }
                if (file.second.size > SLOW_OVER_BLUETOOTH && !chat.onWifi) large = file else attach(file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) { // whatever the other app throws
                error = "File not sent" to (e.message ?: e.toString())
            } finally {
                attaching = false
            }
        }
    }
    large?.let { file ->
        AlertDialog(
            onDismissRequest = { large = null },
            title = { Text("Send ${Formatter.formatShortFileSize(context, file.second.size.toLong())} without Wi-Fi?") },
            text = { Text("You have no Wi-Fi link to ${chat.name}. Over Bluetooth this can take very long. It is much faster once both phones are on the same Wi-Fi.") },
            confirmButton = { TextButton({ large = null; scope.launch { attach(file) } }) { Text("Send anyway") } },
            dismissButton = { TextButton({ large = null }) { Text("Wait for Wi-Fi") } },
        )
    }

    val player = remember { VoicePlayer(context) }
    val recorder = remember { VoiceRecorder(context) }
    DisposableEffect(Unit) {
        onDispose {
            player.stop()
            recorder.discard()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        player.pause()
        recorder.discard()
    }
    val askMicrophone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        error = if (granted) null else "No microphone" to "Allow the microphone for Nexus in the phone's settings."
    }
    fun endRecording(send: Boolean) {
        if (recorder.startedAt == null) return // already ended by itself
        if (!send) return recorder.discard()
        val note = recorder.finish()
        if (note == null) error = "Nothing recorded" to "Hold the microphone while you speak, then release to send."
        else scope.launch { error = onVoice(note)?.let { "Voice note not sent" to it } }
    }
    fun startRecording(): Boolean {
        if (!context.granted(Manifest.permission.RECORD_AUDIO)) {
            askMicrophone.launch(Manifest.permission.RECORD_AUDIO)
            return false
        }
        player.pause()
        val started = recorder.start(onFull = { endRecording(true) })
        error = if (started) null else "No microphone" to "Another app may be using it."
        return started
    }
    var askedForRadio by rememberSaveable { mutableStateOf(false) }
    var smsText by rememberSaveable { mutableStateOf<String?>(null) }
    smsText?.let { PhoneSheet("Send outside Nexus", null, it, null) { smsText = null } }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    fun remove(id: String) {
        if (player.current == id) player.stop()
        scope.launch {
            context.forgetOpened(id)
            error = onRemoveFile(id)?.let { "File not removed" to it }
        }
    }
    deleting?.let { id ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = {
                val file = chat.messages.find { it.id == id }?.file
                Text("Delete this ${if (file?.media != null) (if (file.media == Media.GIF) "GIF" else "sticker") else if (file?.voiceMs != null) "voice note" else "file"}?")
            },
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
    var drawer by rememberSaveable { mutableStateOf(false) }
    val emoji = remember { MutableSharedFlow<String>(extraBufferCapacity = 8) }
    val focus = LocalFocusManager.current
    /** Content, and whether it is a GIF. */
    var forwarding by remember { mutableStateOf<Pair<ByteArray, Boolean>?>(null) }
    suspend fun sendSticker(chatId: String, content: ByteArray, gif: Boolean) {
        error = stickers.send(chatId, content, gif)?.let { "Not sent" to it }
    }
    forwarding?.let { (content, gif) ->
        AlertDialog(
            onDismissRequest = { forwarding = null },
            title = { Text("Forward to") },
            text = {
                LazyColumn {
                    items(friends, key = { it.id }) { friend ->
                        TextButton({ forwarding = null; scope.launch { sendSticker(friend.id, content, gif) } }, Modifier.fillMaxWidth()) { Text(friend.name) }
                    }
                }
            },
            confirmButton = { TextButton({ forwarding = null }) { Text("Cancel") } },
        )
    }
    val list = rememberLazyListState()
    // Follow new messages, unless the user is reading older ones. The list is reversed, so item 0 is the newest.
    var following by remember { mutableStateOf(shown == null) }
    LaunchedEffect(list) { snapshotFlow { list.isScrollInProgress }.drop(1).collect { if (!it) following = !list.canScrollBackward } }
    val newest = chat.messages.lastOrNull()
    LaunchedEffect(newest?.id) { if (shown == null && (following || newest?.mine == true)) list.animateScrollToItem(0) }
    /** Goes up with each change of the text. 0 = not typing. */
    var typed by remember { mutableIntStateOf(0) }
    LaunchedEffect(typed) {
        vm.typing(chat.id.takeIf { typed > 0 && chat.peerId != null })
        if (typed > 0) {
            delay(5.seconds)
            typed = 0
        }
    }
    DisposableEffect(Unit) { onDispose { vm.typing(null) } }
    var replyingTo by rememberSaveable { mutableStateOf<String?>(null) }
    val answered = chat.messages.find { it.id == replyingTo }
    /** Stands out for a moment. */
    var found by remember { mutableStateOf<String?>(null) }
    fun show(id: String) {
        val index = chat.messages.asReversed().indexOfFirst { it.id == id }
        if (index < 0) {
            error = "Message not found" to "It is too old to show here, or was deleted."
            return
        }
        scope.launch {
            found = id
            list.animateScrollToItem(index)
            delay(1.5.seconds)
            found = null
        }
    }
    LaunchedEffect(shown) {
        if (shown != null) {
            show(shown)
            onShown()
        }
    }
    fun act(title: String, action: suspend () -> String?) {
        scope.launch { error = action()?.let { title to it } }
    }
    fun author(message: Message) = if (message.mine) "You" else chat.name
    var info by rememberSaveable { mutableStateOf(false) }
    if (info) ChatInfo(chat, { name -> act("Not renamed") { vm.rename(chat.peerId.orEmpty(), name) } }, { act("Not saved") { vm.setKeepHours(chat.id, it) } }, { act("Not saved") { vm.setWallpaper(chat.id, it) } }) { info = false }
    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Row(Modifier.clickable(!chat.pending, onClickLabel = "Chat info") { info = true }, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                            ChatAvatar(chat, Modifier.size(40.dp))
                            Column {
                                Text(chat.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (chat.pending) Pill("Pending", warn = true)
                                    else if (chat.peerId != null) Pill(
                                        transportLabel(chat.route, chat.onWifi, relayState, failing),
                                        when (chat.route) {
                                            Route.Direct, Route.Relayed -> R.drawable.ic_mesh
                                            Route.Internet, Route.Switching -> R.drawable.ic_lock
                                            Route.Queued -> R.drawable.ic_queued
                                        },
                                        warn = chat.route == Route.Queued || chat.route == Route.Internet && failing,
                                    )
                                    if (chat.typing || chat.online) Text(
                                        if (chat.typing) "typing…" else "Online",
                                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    },
                    navigationIcon = { IconButton(onBack) { Glyph(R.drawable.ic_back, "Back", tint = MaterialTheme.colorScheme.onSurface) } },
                    actions = {
                        if (chat.peerId != null && !chat.pending) {
                            val far = when {
                                chat.onWifi -> null
                                chat.route != Route.Direct -> "Calls need ${chat.name} nearby"
                                !context.wifiOn() -> "Turn on Wi-Fi to call. No network is needed."
                                else -> null
                            }
                            val reach = { if (!context.wifiOn()) context.askForWifi() }
                            CallButton(R.drawable.ic_call, "Voice call", far, reach) { onCall(false) }
                            CallButton(R.drawable.ic_videocam, "Video call", far ?: "Video is off while saving battery".takeIf { saving }, reach.takeIf { far != null }) { onCall(true) }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                )
                chat.pinned?.let { pinned ->
                    Surface(color = MaterialTheme.colorScheme.surface) {
                        Row(Modifier.fillMaxWidth().clickable(onClickLabel = "Show") { show(pinned.id) }.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Quote("📌 ${author(pinned)}", pinned.preview(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                            IconButton({ act("Not unpinned") { vm.pin(chat.id, null) } }) { Glyph(R.drawable.ic_close, "Unpin") }
                        }
                    }
                }
            }
        },
        bottomBar = {
            Surface {
                Column(Modifier.navigationBarsPadding().imePadding()) {
                    error?.let { (title, text) -> Notice(title, text.replaceFirstChar(Char::uppercase), Modifier.padding(8.dp)) }
                    if (chat.pending) {
                        val peerId = chat.peerId.orEmpty()
                        PendingBanner(chat.name, peerId, { act("Not accepted") { vm.acceptFriend(peerId) } }) {
                            act("Not removed") { vm.declineFriend(peerId).also { problem -> if (problem == null) onBack() } }
                        }
                        return@Column
                    }
                    if (chat.peerId != null && chat.route == Route.Queued && relayState == RelayState.Off) {
                        Row(Modifier.fillMaxWidth().background(palette.warnSurface).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${chat.name} is out of range. Send encrypted texts over the public DHT? It sees your IP address, and your friend must turn it on too.",
                                Modifier.weight(1f).padding(vertical = 8.dp), style = MaterialTheme.typography.bodySmall, color = palette.warn,
                            )
                            TextButton({ relay.on.value = true }) { Text("Turn on") }
                        }
                    }
                    recorder.startedAt?.let { RecordingRow(it) }
                    answered?.let {
                        Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Quote("Reply to ${author(it)}", it.preview(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                            IconButton({ replyingTo = null }) { Glyph(R.drawable.ic_close, "Cancel reply") }
                        }
                    }
                    Composer(
                        hint = if (chat.route == Route.Queued) "Message, sends when in range" else "Message",
                        onSend = {
                            typed = 0
                            error = onSend(it, answered?.id)?.let { reason -> "Message not saved" to reason }
                            if (error == null) replyingTo = null
                            // Saved either way. Asks once per visit, so that a no stays a no.
                            if (error == null && !askedForRadio && !context.bluetoothOn() && !context.wifiOn()) {
                                askedForRadio = true
                                context.askForBluetooth()
                            }
                            error == null
                        },
                        leading = if (chat.peerId == null) null else {
                            {
                                Row(Modifier.padding(bottom = 4.dp)) {
                                    IconButton({
                                        focus.clearFocus() // no room for the keyboard as well
                                        drawer = !drawer
                                    }, Modifier.size(44.dp, 48.dp)) { Glyph(R.drawable.ic_emoji, if (drawer) "Close emoji and stickers" else "Emoji, stickers and GIFs") }
                                    IconButton({ pick.launch("*/*") }, Modifier.size(44.dp, 48.dp), enabled = !attaching) {
                                        if (attaching) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                        else Glyph(R.drawable.ic_attach, "Attach a file")
                                    }
                                }
                            }
                        },
                        whenEmpty = if (chat.peerId == null) null else {
                            { MicButton(recorder.startedAt != null, ::startRecording, ::endRecording) }
                        },
                        insert = emoji,
                        onFocus = { drawer = false },
                        onType = { typed = if (it) typed + 1 else 0 },
                    )
                    if (drawer) MediaDrawer(stickers, { emoji.tryEmit(it) }, { content, gif -> sendSticker(chat.id, content, gif) }) { drawer = false }
                }
            }
        },
        floatingActionButton = {
            if (!following) SmallFloatingActionButton({ scope.launch { list.animateScrollToItem(0) } }, containerColor = MaterialTheme.colorScheme.surface) {
                Glyph(R.drawable.ic_back, "Newest message", Modifier.size(20.dp).rotate(-90f))
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner).wallpaper(chat.peerId, chat.wallpaper),
            state = list,
            reverseLayout = true,
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(chat.messages.asReversed(), key = { it.id }) { message ->
                val quoted = message.replyTo?.let { id ->
                    val original = chat.messages.find { it.id == id }
                    Quoted(original?.let(::author) ?: "Reply", original?.preview() ?: "Message not on this phone") { show(id) }
                }
                Bubble(
                    message, saving, isStuck(message, now), player,
                    Modifier.animateItem().background(if (message.id == found) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.Transparent, RoundedCornerShape(16.dp))
                        .then(if (chat.peerId != null) Modifier.swipeToReply { replyingTo = message.id } else Modifier),
                    chat.name, quoted,
                    onReact = { act("No reaction sent") { vm.react(message.id, it) } },
                    menu = { close ->
                        if (chat.peerId != null) {
                            ReactionPicker(message.myReaction) { close(); act("No reaction sent") { vm.react(message.id, it) } }
                            DropdownMenuItem({ Text("Reply") }, { close(); replyingTo = message.id })
                        }
                        if (message.text.isNotEmpty()) DropdownMenuItem({ Text("Copy") }, { close(); context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Nexus message", message.text)) })
                        DropdownMenuItem({ Text(if (message.starred) "Unstar" else "Star") }, { close(); act("Not saved") { vm.star(message.id, !message.starred) } })
                        val pinned = chat.pinned?.id == message.id
                        DropdownMenuItem({ Text(if (pinned) "Unpin" else "Pin") }, { close(); act("Not saved") { vm.pin(chat.id, message.id.takeIf { !pinned }) } })
                    },
                    onSms = { smsText = message.text },
                    onOpen = {
                        val name = message.file?.name.orEmpty()
                        scope.launch { error = onOpenFile(message.id) { context.openFile(message.id, name, it) }?.let { "File not opened" to it } }
                    },
                    onPlay = {
                        when {
                            player.current != message.id -> scope.launch { error = onOpenFile(message.id) { player.play(message.id, it) }?.let { "Not played" to it } }
                            player.playing -> player.pause()
                            else -> player.resume()
                        }
                    },
                    sticker = { modifier, onLoaded, playing ->
                        StickerImage(message.id, if (message.file?.media == Media.GIF) "GIF" else "Sticker", modifier, playing, onLoaded) { stickers.inChat(message.id) }
                    },
                    kept = { stickers.keptFromChat(message.id) },
                    onUnkeep = { scope.launch { stickers.remove(it) } },
                    onKeep = {
                        scope.launch {
                            error = onOpenFile(message.id) { content -> stickers.save(content, message.file?.media == Media.GIF, custom = false)?.let { throw IOException(it) } }?.let { "Not kept" to it }
                        }
                    },
                    onForward = { scope.launch { error = onOpenFile(message.id) { forwarding = it to (message.file?.media == Media.GIF) }?.let { "Not forwarded" to it } } },
                    onRemove = { if (message.file?.isMoving(message) == false) deleting = message.id else remove(message.id) },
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

/** Greyed out when [blocked]; a tap then says why, and [unblock] may help. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CallButton(@DrawableRes icon: Int, label: String, blocked: String?, unblock: (() -> Unit)?, onClick: () -> Unit) {
    val tooltip = rememberTooltipState()
    val scope = rememberCoroutineScope()
    TooltipBox(
        TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        { PlainTooltip { Text(blocked ?: label) } },
        tooltip,
    ) {
        IconButton(
            onClick = { 
                if (blocked == null) onClick()
                else {
                    scope.launch { tooltip.show() }
                    unblock?.invoke()
                }
            },
            modifier = Modifier.semantics { if (blocked != null) stateDescription = blocked },
        ) {
            Glyph(icon, label, tint = if (blocked == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
        }
    }
}

/** The usual blue cannot be seen on a blue bubble. */
private val ReadOnBubble = Color(0xFF67E8F9)

private val STUCK_AFTER = 2.minutes

/** Files above this many bytes need minutes without Wi-Fi. */
private const val SLOW_OVER_BLUETOOTH = 2_000_000

/** Not delivered in time, even if another phone carries it. Only for text: files do not fit an SMS. */
fun isStuck(message: Message, now: Long) = message.mine && message.file == null && message.delivery != Delivery.DELIVERED &&
    (message.delivery == Delivery.FAILED || now - message.sentAt > STUCK_AFTER.inWholeMilliseconds)

@Composable
private fun Bubble(
    message: Message,
    saving: Boolean,
    stuck: Boolean,
    player: VoicePlayer,
    modifier: Modifier,
    friend: String,
    quoted: Quoted?,
    onReact: (String) -> Unit,
    menu: @Composable (close: () -> Unit) -> Unit,
    onSms: () -> Unit,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
    sticker: @Composable (Modifier, onLoaded: (Drawable?) -> Unit, playing: Boolean) -> Unit,
    kept: suspend () -> StickerRecord?,
    onUnkeep: (id: String) -> Unit,
    onKeep: () -> Unit,
    onForward: () -> Unit,
) {
    val file = message.file
    // Ours is here from the start, others once they are complete.
    var broken by remember { mutableStateOf(false) }
    if (file?.media != null && !broken && (file.state == FileState.READY || file.state == FileState.SENDING)) {
        StickerBubble(message, file.media == Media.GIF, saving, modifier, friend, onReact, menu, { broken = true }, sticker, kept, onUnkeep, onKeep, onForward, onRemove)
        return
    }
    val content = if (message.mine) Color.White else MaterialTheme.colorScheme.onSurface
    // The corner nearest the sender is tighter, like a speech tail.
    val shape = RoundedCornerShape(16.dp, 16.dp, if (message.mine) 4.dp else 16.dp, if (message.mine) 16.dp else 4.dp)
    Column(modifier.fillMaxWidth(), horizontalAlignment = if (message.mine) Alignment.End else Alignment.Start) {
        var open by remember { mutableStateOf(false) }
        Box {
            Column(
                Modifier
                    .widthIn(max = 300.dp)
                    .clip(shape)
                    .background(if (message.mine) palette.outgoing else palette.incoming)
                    .combinedClickable(onLongClickLabel = "More", onLongClick = { open = true }) {}
                    .padding(12.dp, 8.dp),
                Arrangement.spacedBy(4.dp),
            ) {
                quoted?.let { Quote(it.author, it.text, content, Modifier.clickable(onClickLabel = "Show") { it.onShow() }) }
                message.file?.let {
                    if (it.voiceMs != null) VoiceContent(it, message, player, content, onPlay, onRemove)
                    else FileContent(it, message, saving, content, onOpen, onRemove)
                }
                if (message.text.isNotEmpty()) Text(message.text, color = content)
                Details(message, content, Modifier.align(Alignment.End))
            }
            DropdownMenu(open, { open = false }) { menu { open = false } }
        }
        Reactions(message, friend) { onReact("") }
        if (stuck) TextButton(onSms) { Text("Send via SMS or WhatsApp", style = MaterialTheme.typography.labelMedium) }
    }
}

/** What a message answers. */
private class Quoted(val author: String, val text: String, val onShow: () -> Unit)

@Composable
private fun Details(message: Message, content: Color, modifier: Modifier) {
    Row(modifier, Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        if (message.starred) Text("★", Modifier.semantics { contentDescription = "Starred" }, style = MaterialTheme.typography.labelSmall, color = content)
        Text(timeLabel(message.sentAt), style = MaterialTheme.typography.labelSmall, color = content)
        Glyph(R.drawable.ic_lock, "Encrypted", Modifier.size(11.dp), content)
        if (message.mine) DeliveryTick(message, content, if (content == Color.White) ReadOnBubble else MaterialTheme.colorScheme.primary)
    }
}

/** Stickers stand alone; a GIF keeps the bubble. */
@Composable
private fun StickerBubble(
    message: Message,
    gif: Boolean,
    saving: Boolean,
    modifier: Modifier,
    friend: String,
    onReact: (String) -> Unit,
    menu: @Composable (close: () -> Unit) -> Unit,
    onBroken: () -> Unit,
    sticker: @Composable (Modifier, onLoaded: (Drawable?) -> Unit, playing: Boolean) -> Unit,
    kept: suspend () -> StickerRecord?,
    onUnkeep: (id: String) -> Unit,
    onKeep: () -> Unit,
    onForward: () -> Unit,
    onRemove: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    var playing by rememberSaveable { mutableStateOf(true) }
    var ratio by rememberSaveable { mutableFloatStateOf(1f) }
    val moves = gif && Build.VERSION.SDK_INT >= 28
    val runs = playing && !saving
    Column(modifier.fillMaxWidth(), horizontalAlignment = if (message.mine) Alignment.End else Alignment.Start) {
        Column(if (gif) Modifier.background(if (message.mine) palette.outgoing else palette.incoming, RoundedCornerShape(16.dp)).padding(4.dp) else Modifier) {
            Box(
                Modifier.combinedClickable(
                    onClickLabel = if (!moves) null else if (runs) "Pause" else "Play",
                    onLongClickLabel = "More",
                    onLongClick = { open = true },
                ) { if (moves) playing = !playing },
                Alignment.Center,
            ) {
                sticker(
                    if (gif) Modifier.width(240.dp).aspectRatio(ratio).clip(RoundedCornerShape(12.dp)) else Modifier.size(160.dp),
                    { if (it == null) onBroken() else if (gif) ratio = (it.intrinsicWidth / it.intrinsicHeight.toFloat()).coerceIn(0.5f, 2.5f) },
                    runs,
                )
                if (moves && !runs) Glyph(R.drawable.ic_play, null, Modifier.size(44.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape).padding(8.dp), Color.White)
                DropdownMenu(open, { open = false }) {
                    menu { open = false }
                    val mine by produceState<StickerRecord?>(null) { value = kept() }
                    // The user's own stickers are in the collection anyway, and would be lost here.
                    if (mine?.custom != true) DropdownMenuItem(
                        { Text(if (mine == null) "Add to favorites" else "Remove from favorites") },
                        { open = false; mine?.let { onUnkeep(it.id) } ?: onKeep() },
                    )
                    DropdownMenuItem({ Text("Forward") }, { open = false; onForward() })
                    DropdownMenuItem({ Text("Delete") }, { open = false; onRemove() })
                }
            }
            val content = if (gif && message.mine) Color.White else MaterialTheme.colorScheme.onSurface
            Details(message, content, Modifier.align(Alignment.End).padding(horizontal = 4.dp))
        }
        Reactions(message, friend) { onReact("") }
    }
}

/** Any [SHARDS_NEEDED] of the 6 shards rebuild a file. */
private val SHARDS_NEEDED = shardsNeeded().toInt()

private fun FileRecord.isMoving(message: Message) = when (state) {
    FileState.SENDING -> message.delivery == Delivery.QUEUED || message.delivery == Delivery.SENT
    FileState.RECEIVING, FileState.NO_ROOM -> true
    else -> false
}

private fun FileRecord.status(message: Message, paused: Boolean) = when (state) {
    FileState.READY -> null
    FileState.REMOVED -> if (message.mine && message.delivery != Delivery.DELIVERED) "Cancelled" else "Deleted"
    FileState.EXPIRED -> "Never arrived completely"
    FileState.NO_ROOM -> "No room for it. Delete another file."
    else -> when {
        !isMoving(message) -> if (message.delivery == Delivery.DELIVERED) "Delivered" else "Not delivered"
        paused -> "Paused while saving battery"
        else -> "$percent%, ${shards.toInt().coerceAtMost(SHARDS_NEEDED)} of $SHARDS_NEEDED shards " + if (message.mine) "sent" else "received"
    }
}

/** Shown while the microphone is open. */
@Composable
private fun RecordingRow(startedAt: Long) {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val seconds by produceState(0) {
        while (true) {
            value = (SystemClock.elapsedRealtime() - startedAt).toInt()
            delay(200)
        }
    }
    Text(
        "Recording ${durationLabel(seconds)} · release to send, slide away to discard",
        Modifier.padding(16.dp, 8.dp),
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.labelLarge,
    )
}

@Composable
private fun VoiceContent(file: FileRecord, message: Message, player: VoicePlayer, content: Color, onPlay: () -> Unit, onRemove: () -> Unit) {
    val length = file.voiceMs?.toInt() ?: 0
    val current = player.current == message.id
    val playing = current && player.playing
    val playable = file.state == FileState.READY || file.state == FileState.SENDING // ours stays here
    val position by produceState(0, current, playing) {
        value = if (current) player.positionMs else 0
        while (playing) {
            delay(100)
            value = player.positionMs
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onPlay, enabled = playable) {
            Glyph(if (playing) R.drawable.ic_pause else R.drawable.ic_play, if (playing) "Pause" else "Play voice note", tint = content.copy(alpha = if (playable) 1f else 0.4f))
        }
        Column(Modifier.weight(1f, fill = false), Arrangement.spacedBy(4.dp)) {
            LinearProgressIndicator(
                { if (length > 0) (position / length.toFloat()).coerceIn(0f, 1f) else 0f },
                color = content, trackColor = content.copy(alpha = 0.25f), drawStopIndicator = {},
            )
            val time = if (position > 0) "${durationLabel(position)} / ${durationLabel(length)}" else durationLabel(length)
            // The tick says the rest.
            val status = file.status(message, paused = false).takeIf { file.state != FileState.SENDING || message.delivery == Delivery.FAILED }
            Text(listOfNotNull(time, status).joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = content)
        }
    }
    if (playable || file.isMoving(message)) TextButton(onRemove, colors = ButtonDefaults.textButtonColors(contentColor = content)) {
        Text(if (file.isMoving(message)) "Cancel" else "Delete")
    }
}

@Composable
private fun FileContent(file: FileRecord, message: Message, saving: Boolean, content: Color, onOpen: () -> Unit, onRemove: () -> Unit) {
    val moving = file.isMoving(message)
    val status = file.status(message, saving)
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
fun DeliveryTick(message: Message, tint: Color, read: Color) = when (message.delivery) {
    Delivery.QUEUED -> Glyph(R.drawable.ic_queued, "Queued", Modifier.size(14.dp), tint)
    Delivery.SENT -> Glyph(R.drawable.ic_sent, "Sent", Modifier.size(14.dp), tint)
    Delivery.FAILED -> Glyph(R.drawable.ic_close, "Not delivered", Modifier.size(14.dp), tint)
    Delivery.DELIVERED -> Glyph(R.drawable.ic_delivered, if (message.read) "Read" else "Delivered", Modifier.size(16.dp), if (message.read) read else tint)
}

/** Takes the place of the message field, so nothing can be sent before. */
@Composable
private fun PendingBanner(name: String, peerId: String, onAccept: () -> Unit, onRemove: () -> Unit) =
    Notice(
        "$name was added by a link",
        "Anyone can make a link, so compare the key with them: ${keyPrefix(peerId)}. Until you accept, they cannot see your profile or online status, use your internet or call you.",
        Modifier.padding(8.dp), R.drawable.ic_lock,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onAccept) { Text("Accept & Connect") }
            TextButton(onRemove) { Text("Remove") }
        }
    }
