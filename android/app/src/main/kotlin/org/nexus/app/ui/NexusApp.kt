package org.nexus.app.ui

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import org.nexus.app.R
import org.nexus.app.calls.Call
import org.nexus.app.calls.WebRtcMedia
import org.nexus.app.core.ChatsViewModel
import org.nexus.app.core.CommunityAiViewModel
import org.nexus.app.core.CoreRepository
import org.nexus.app.core.Device
import org.nexus.app.core.DeviceViewModel
import org.nexus.app.core.MeshViewModel
import org.nexus.app.core.ProfileViewModel
import org.nexus.app.core.StickersViewModel
import org.nexus.app.core.ffi.maxFileBytes
import org.nexus.app.mesh.Gateway
import org.nexus.app.mesh.MeshWifi
import org.nexus.app.mesh.WorldRelay
import org.nexus.app.mesh.granted
import org.nexus.app.ui.ai.CommunityAiScreen
import org.nexus.app.ui.calls.CallActions
import org.nexus.app.ui.calls.CallScreen
import org.nexus.app.ui.chats.ChatsScreen
import org.nexus.app.ui.chats.ContactDraft
import org.nexus.app.ui.chats.ConversationScreen
import org.nexus.app.ui.chats.ScanScreen
import org.nexus.app.ui.chats.contactCodeIn
import org.nexus.app.ui.chats.inviteIn
import org.nexus.app.ui.mesh.MeshScreen
import org.nexus.app.ui.settings.SettingsScreen
import org.nexus.app.ui.settings.StarredScreen
import org.nexus.app.ui.share.ShareScreen
import org.nexus.app.ui.theme.NexusTheme

private enum class Tab(val label: String, @DrawableRes val icon: Int) {
    Chats("Chats", R.drawable.ic_chat),
    Mesh("Mesh", R.drawable.ic_mesh),
    Ai("AI", R.drawable.ic_spark),
    Settings("Settings", R.drawable.ic_settings),
}

/** Four tabs plus one conversation on top, so a navigation library is not needed yet. */
@Composable
fun NexusApp(
    core: CoreRepository,
    gateway: Gateway,
    relay: WorldRelay,
    meshWifi: MeshWifi,
    deviceVm: DeviceViewModel,
    mesh: MeshSwitch,
    onMesh: (Boolean) -> Unit,
    call: Call?,
    media: () -> WebRtcMedia?,
    callActions: CallActions,
    /** From a link that was opened, until [onInvited]. */
    invited: ContactDraft?,
    onInvited: () -> Unit,
    /** Found in the clipboard after installing, until [onCopied]. */
    copied: ContactDraft?,
    onCopied: () -> Unit,
    theme: NexusTheme,
    onTheme: (NexusTheme) -> Unit,
) {
    val chatsVm = viewModel { ChatsViewModel(core) }
    val avatars = remember { Avatars(core::avatar) }
    CompositionLocalProvider(LocalAvatars provides avatars) {
        Screens(core, chatsVm, gateway, relay, meshWifi, deviceVm, mesh, onMesh, call, media, callActions, invited, onInvited, copied, onCopied, theme, onTheme)
    }
}

@Composable
private fun Screens(
    core: CoreRepository,
    chatsVm: ChatsViewModel,
    gateway: Gateway,
    relay: WorldRelay,
    meshWifi: MeshWifi,
    deviceVm: DeviceViewModel,
    mesh: MeshSwitch,
    onMesh: (Boolean) -> Unit,
    call: Call?,
    media: () -> WebRtcMedia?,
    callActions: CallActions,
    invited: ContactDraft?,
    onInvited: () -> Unit,
    copied: ContactDraft?,
    onCopied: () -> Unit,
    theme: NexusTheme,
    onTheme: (NexusTheme) -> Unit,
) {
    val device by deviceVm.device.collectAsStateWithLifecycle()
    val chats by chatsVm.chats.collectAsStateWithLifecycle()
    val startupError by deviceVm.startupError.collectAsStateWithLifecycle()
    startupError?.let {
        Box(Modifier.safeDrawingPadding().padding(16.dp)) {
            Notice("Your messages cannot be opened", "Nothing was deleted. Restart the phone and try again. Details: $it")
        }
        return
    }
    var tab by rememberSaveable { mutableStateOf(Tab.Chats) }
    var openChat by rememberSaveable { mutableStateOf<String?>(null) }

    var sharing by rememberSaveable { mutableStateOf(false) }
    var starred by rememberSaveable { mutableStateOf(false) }
    /** Message to show in the open chat. */
    var shown by rememberSaveable { mutableStateOf<String?>(null) }

    var draft by rememberSaveable { mutableStateOf<ContactDraft?>(null) }
    var scanning by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) scanning = true
        else Toast.makeText(context, "Scanning needs the camera. Allow it for Nexus in the phone's settings, or paste the code.", Toast.LENGTH_LONG).show()
    }
    val scope = rememberCoroutineScope()
    /** Straight to the chat. Any page can open a link, so then the chat asks before anything is shared. */
    fun addInvited(invite: ContactDraft, confirmed: Boolean) {
        scope.launch {
            chatsVm.addInvited(invite, confirmed) { openChat = it }?.let { Toast.makeText(context, it.replaceFirstChar(Char::uppercase), Toast.LENGTH_LONG).show() }
        }
    }
    // Null until storage is open.
    val open = device != null
    LaunchedEffect(invited, open) {
        if (invited == null || !open) return@LaunchedEffect
        scanning = false
        sharing = false
        starred = false
        openChat = null
        draft = null
        tab = Tab.Chats
        if (invited.code == chatsVm.contactCode()) Toast.makeText(context, "This is your own link. Send it to a friend.", Toast.LENGTH_LONG).show()
        else addInvited(invited, confirmed = false)
        onInvited()
    }
    // A video call needs the camera itself.
    LaunchedEffect(call != null) { if (call != null) scanning = false }

    BackHandler(scanning || sharing || starred || openChat != null || tab != Tab.Chats) {
        when {
            scanning -> scanning = false
            sharing -> sharing = false
            openChat != null -> openChat = null
            starred -> starred = false
            else -> tab = Tab.Chats
        }
    }

    if (scanning) {
        val own by produceState("") { value = chatsVm.contactCode() }
        ScanScreen(
            problem = {
                when (contactCodeIn(it)) {
                    null -> "This is not a Nexus contact code."
                    own -> "This is your own code. Scan the one on your friend's phone."
                    else -> null
                }
            },
            onFound = {
                draft = null
                scanning = false
                inviteIn(it)?.let { invite -> addInvited(invite, confirmed = true) }
            },
            onBack = { scanning = false },
        )
    } else if (sharing) ShareScreen(device?.paused == true) { sharing = false } else if (starred && openChat == null) StarredScreen(chatsVm, {
        shown = it.message.id
        openChat = it.chatId
    }) { starred = false } else AnimatedContent(
        openChat,
        // Still there under the call screen, but not for screen readers.
        if (call != null) Modifier.clearAndSetSemantics {} else Modifier,
        transitionSpec = {
            val direction = if (targetState != null) 1 else -1
            (slideInHorizontally { direction * it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -direction * it / 4 } + fadeOut())
        },
        label = "conversation",
    ) { id ->
        val chat = chats.find { it.id == id && !it.request }
        if (chat != null) {
            // Also covers messages that arrive while the chat is open.
            LaunchedEffect(chat.unread) { if (chat.unread > 0) chatsVm.markRead(chat.id) }
            ConversationScreen(
                chat,
                vm = chatsVm,
                relay = relay,
                shown = shown,
                onShown = { shown = null },
                onBack = { openChat = null },
                onSend = { text, replyTo -> chatsVm.send(chat.id, text, replyTo) },
                saving = device?.paused == true,
                onAttach = { chatsVm.sendFile(chat.id, it) },
                maxFile = device?.limits?.let { maxFileBytes(it).toInt() } ?: 0,
                onVoice = { chatsVm.sendVoice(chat.id, it.durationMs, it.content) },
                onOpenFile = chatsVm::openFile,
                onRemoveFile = chatsVm::removeFile,
                stickers = viewModel { StickersViewModel(core) },
                friends = chats.filter { it.peerId != null && !it.request && !it.pending },
                onCall = { video -> chat.peerId?.let { callActions.start(it, video) } },
            )
        } else {
            device?.let { Tabs(core, gateway, relay, meshWifi, mesh, onMesh, tab, { tab = it }, chats.count { c -> c.unread > 0 || c.request }, it, deviceVm, chatsVm, theme, onTheme, { sharing = true }, { starred = true }, draft, { d -> draft = d }, { if (context.granted(Manifest.permission.CAMERA)) scanning = true else askCamera.launch(Manifest.permission.CAMERA) }, copied, onCopied, { invite -> addInvited(invite, confirmed = true) }) { c -> openChat = c } }
        }
    }
    if (call != null) CallScreen(call, chats.find { it.peerId == call.peerId }, media, device?.paused == true, callActions)
}

@Composable
private fun Tabs(
    core: CoreRepository,
    gateway: Gateway,
    relay: WorldRelay,
    meshWifi: MeshWifi,
    mesh: MeshSwitch,
    onMesh: (Boolean) -> Unit,
    tab: Tab,
    onTab: (Tab) -> Unit,
    unreadChats: Int,
    device: Device,
    deviceVm: DeviceViewModel,
    chatsVm: ChatsViewModel,
    theme: NexusTheme,
    onTheme: (NexusTheme) -> Unit,
    onShare: () -> Unit,
    onStarred: () -> Unit,
    draft: ContactDraft?,
    onDraft: (ContactDraft?) -> Unit,
    onScan: () -> Unit,
    copied: ContactDraft?,
    onCopied: () -> Unit,
    onInvite: (ContactDraft) -> Unit,
    onOpenChat: (String) -> Unit,
) {
    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                Tab.entries.forEach {
                    NavigationBarItem(
                        selected = it == tab,
                        onClick = { onTab(it) },
                        icon = { Icon(painterResource(it.icon), null) },
                        label = { Text(if (it == Tab.Chats && unreadChats > 0) "${it.label} ($unreadChats)" else it.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onSurface,
                            // The accent colour is too faint for text this small.
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { inner ->
        Box(Modifier.padding(inner).consumeWindowInsets(inner).imePadding()) {
            when (tab) {
                Tab.Chats -> ChatsScreen(chatsVm, device, mesh, onMesh, onShare, draft, onDraft, onScan, copied, onCopied, onInvite, onOpenChat)
                Tab.Mesh -> MeshScreen(viewModel { MeshViewModel(core) }, gateway, meshWifi, device, mesh, onMesh)
                Tab.Ai -> CommunityAiScreen(viewModel { CommunityAiViewModel(core) }, device)
                Tab.Settings -> SettingsScreen(deviceVm, relay, device, theme, onTheme, onShare, viewModel { ProfileViewModel(core) }, onStarred)
            }
        }
    }
}
