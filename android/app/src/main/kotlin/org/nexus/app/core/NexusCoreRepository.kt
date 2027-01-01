package org.nexus.app.core

import android.util.Log
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.nexus.app.core.ffi.ChatRecord
import org.nexus.app.core.ffi.Core
import org.nexus.app.core.ffi.CoreException
import org.nexus.app.core.ffi.DeviceLimits
import org.nexus.app.core.ffi.DeviceProfile
import org.nexus.app.core.ffi.Link
import org.nexus.app.core.ffi.MailCarrier
import org.nexus.app.core.ffi.MailReport
import org.nexus.app.core.ffi.MessageRecord
import org.nexus.app.core.ffi.Presence
import org.nexus.app.core.ffi.Privacy
import org.nexus.app.core.ffi.ProfileRecord
import org.nexus.app.core.ffi.Reach
import org.nexus.app.core.ffi.StatusRecord
import org.nexus.app.core.ffi.deviceLimits
import org.nexus.app.core.ffi.deviceProfile
import org.nexus.app.core.ffi.powerMode

const val SYNC_TAG = "NexusSync"

/** The Rust core. It lives as long as the process, like the database connections it holds. */
class NexusCoreRepository(
    scope: CoroutineScope,
    readings: Flow<DeviceReadings>,
    private val now: () -> Long = System::currentTimeMillis,
    private val openCore: (DeviceProfile) -> Core,
) : CoreRepository {
    override val chats = MutableStateFlow<List<Chat>>(emptyList())
    override val device = MutableStateFlow<Device?>(null)
    override val mesh = MutableStateFlow<MeshState?>(null)
    override val profile = MutableStateFlow<ProfileRecord?>(null)
    override val privacy = MutableStateFlow<Privacy?>(null)
    override val simulateLowBattery = MutableStateFlow(false)
    private val _startupError = MutableStateFlow<String?>(null)
    override val startupError: StateFlow<String?> = _startupError.asStateFlow()

    // Written by the mesh.
    val neighbours = MutableStateFlow<List<Neighbour>>(emptyList())
    val radios = MutableStateFlow<Map<Radio, RadioState>>(emptyMap())
    /** Of connected friends who share it. */
    val presence = MutableStateFlow<Map<String, Presence>>(emptyMap())

    /** Whether the user has the app open. */
    val onScreen = MutableStateFlow(false)
    private var mailReady = false

    /** Changes when there may be something new to send. */
    val outgoing = MutableStateFlow(0)
    /** Changes when the user wrote a text. */
    val written = MutableStateFlow(0)
    private val meshChanges = Channel<Unit>(Channel.CONFLATED)

    /** One call at a time, so an older snapshot never replaces a newer one. Guards the four below. */
    private val dispatcher = Dispatchers.IO.limitedParallelism(1)
    private var core: Core? = null
    private var applied: DeviceLimits? = null
    private var typingIn: String? = null
    private var records: Pair<List<ChatRecord>, StatusRecord>? = null

    init {
        scope.launch(dispatcher) {
            combine(readings, simulateLowBattery) { real, low -> if (low) real.copy(batteryPct = 12) else real }
                .collect(::onReadings)
        }
        scope.launch(dispatcher) { combine(neighbours, radios, presence, privacy) { _, _, _, _ -> }.collect { publish() } }
        scope.launch(dispatcher) {
            for (change in meshChanges) {
                outgoing.update { it + 1 } // a message taken from one device may go on to another
                tryRefresh()
            }
        }
    }

    private fun onReadings(r: DeviceReadings) {
        val profile = deviceProfile(
            r.ramMb.toUInt(), r.freeStorageMb.toULong(), r.cpuCores.toUInt(), r.hasWifiAware, r.hasStrongbox,
            powerMode(r.batteryPct.toUByte(), r.throttled),
        )
        val limits = deviceLimits(profile)
        try {
            val open = core
            if (open == null) {
                core = openCore(profile).also {
                    this.profile.value = it.ownProfile()
                    privacy.value = it.privacy()
                    it.setOnScreen(onScreen.value)
                }
                applied = limits
            } else if (limits != applied) {
                open.setProfile(profile, now())
                applied = limits
                outgoing.update { it + 1 } // paused files may go on
            }
            opened().setBattery(r.batteryPct.toUByte())
            _startupError.value = null
            // Also moves expired messages and gateways along.
            refresh()
        } catch (e: Exception) {
            // The next reading tries again. Once open, one failed update must not hide the chats.
            if (core == null) _startupError.value = e.message ?: e.toString()
        }
        // After loading, so the first screen never claims there are no chats.
        if (core != null) device.value = Device(r, profile, limits)
    }

    override suspend fun markRead(chatId: String) {
        change { if (it.markRead(chatId, now())) outgoing.update { n -> n + 1 } }
    }

    override suspend fun setPrivacy(privacy: Privacy) {
        change {
            it.setPrivacy(privacy)
            this.privacy.value = it.privacy()
        }
        outgoing.update { it + 1 }
    }

    override suspend fun setTyping(chatId: String?) = withContext(dispatcher) {
        if (chatId == typingIn) return@withContext
        opened().setTyping(chatId)
        typingIn = chatId
        outgoing.update { it + 1 }
    }

    suspend fun setOnScreen(on: Boolean) = withContext(dispatcher) {
        onScreen.value = on
        core?.setOnScreen(on)
        outgoing.update { it + 1 }
    }

    override suspend fun send(chatId: String, text: String, replyTo: String?) {
        change { it.sendReply(chatId, text, replyTo, now()) }
        outgoing.update { it + 1 }
        written.update { it + 1 }
    }

    override suspend fun react(messageId: String, emoji: String) {
        change { it.react(messageId, emoji, now()) }
        outgoing.update { it + 1 }
        written.update { it + 1 }
    }

    override suspend fun star(messageId: String, on: Boolean) = change { it.setStarred(messageId, on) }

    override suspend fun starred() =
        withContext(dispatcher) { opened().starred(now()) }.map { Starred(it.chatId, it.chatName, it.message.toMessage()) }

    override suspend fun pin(chatId: String, messageId: String?) = change { it.pinMessage(chatId, messageId) }

    override suspend fun setWallpaper(chatId: String, wallpaper: Int) = change { it.setWallpaper(chatId, wallpaper.toUInt()) }

    override suspend fun setKeepHours(chatId: String, hours: Int) = change { it.setKeepHours(chatId, hours.toUInt(), now()) }

    override suspend fun sendFile(chatId: String, name: String, content: ByteArray) {
        change { it.sendFile(chatId, name, content, now()) }
        outgoing.update { it + 1 }
    }

    override suspend fun sendVoice(chatId: String, durationMs: Int, content: ByteArray) {
        change { it.sendVoice(chatId, durationMs.toUInt(), content, now()) }
        outgoing.update { it + 1 }
    }

    override suspend fun sendSticker(chatId: String, content: ByteArray, gif: Boolean) {
        change { it.sendSticker(chatId, content, gif, now()) }
        outgoing.update { it + 1 }
    }

    override suspend fun stickers() = withContext(dispatcher) { opened().stickers() }

    override suspend fun stickerContent(id: String) = withContext(dispatcher) { opened().stickerContent(id) }

    override suspend fun saveSticker(content: ByteArray, gif: Boolean, custom: Boolean) =
        withContext(dispatcher) { opened().saveSticker(content, gif, custom, now()) }

    override suspend fun keptSticker(content: ByteArray) = withContext(dispatcher) { opened().keptSticker(content) }

    override suspend fun removeSticker(id: String) = withContext(dispatcher) { opened().removeSticker(id) }

    override suspend fun fileContent(messageId: String) = withContext(dispatcher) { opened().fileContent(messageId) }

    override suspend fun removeFile(messageId: String) = change { it.removeFile(messageId) }

    /** Waits until storage is open. The caller closes the link. */
    suspend fun openLink(initiator: Boolean, maxPacket: Int): Link {
        device.first { it != null }
        return withContext(dispatcher) { opened().openLink(initiator, maxPacket.toUInt()) }
    }

    /** Messages or routes came in over the mesh. */
    fun onMeshChange() {
        meshChanges.trySend(Unit)
    }

    override suspend fun addContact(code: String, name: String) = change { it.addContact(code, name, now()) }

    override suspend fun addInvited(code: String, name: String, confirmed: Boolean): String {
        var chat = ""
        change { chat = it.addInvited(code, name, confirmed, now()) }
        outgoing.update { it + 1 }
        return chat
    }

    override suspend fun renameFriend(peerId: String, name: String) = change { it.renameFriend(peerId, name, now()) }

    override suspend fun contactCode() = withContext(dispatcher) { opened().contactCode() }

    override suspend fun setOwnName(name: String) {
        change {
            it.setOwnName(name)
            profile.value = it.ownProfile()
        }
        outgoing.update { it + 1 }
    }

    override suspend fun setProfile(profile: ProfileRecord) {
        change {
            it.setOwnName(profile.name)
            it.setOwnDetails(profile.about, profile.avatar)
            this.profile.value = it.ownProfile()
        }
        outgoing.update { it + 1 }
    }

    override suspend fun avatar(peerId: String) = withContext(dispatcher) { opened().avatar(peerId) }

    override suspend fun requestFriend(peerId: String) {
        change { it.requestFriend(peerId, now()) }
        outgoing.update { it + 1 }
    }

    override suspend fun declineFriend(peerId: String) = change { it.declineFriend(peerId) }

    /** Whether friends may use this phone's internet. Waits until storage is open. */
    suspend fun setGateway(on: Boolean) {
        device.first { it != null }
        withContext(dispatcher) { opened().setGateway(on) }
        outgoing.update { it + 1 }
    }

    /** Whether friends out of range may be reached over the internet. Waits until storage is open. */
    suspend fun setMail(ready: Boolean, graceMs: Long) {
        device.first { it != null }
        change {
            it.setMail(ready, graceMs.toUInt())
            mailReady = ready
        }
    }

    /** One round through the mailboxes. It can take minutes, so it must not hold up everything else. */
    suspend fun syncMail(carrier: MailCarrier): MailReport {
        val open = withContext(dispatcher) { opened() }
        return try {
            withContext(Dispatchers.IO) { open.syncMail(carrier, now()) }
        } catch (e: CoreException) {
            Log.w("Nexus", "Mail round failed: ${e.message}")
            MailReport(changed = false, pending = false, grace = false, failed = true)
        } finally {
            withContext(NonCancellable + dispatcher) { tryRefresh() }
        }
    }

    /** Returns the friend's total for the day. */
    suspend fun addGatewayUse(peerId: String, day: Long, bytes: Int) =
        withContext(dispatcher) { opened().addGatewayUse(peerId, day, bytes.toUInt()).toLong() }

    suspend fun gatewayUse(day: Long) = withContext(dispatcher) { opened().gatewayUse(day).toLong() }

    // shortcut: no model yet, replace when the on-device model is added
    override suspend fun ask(question: String, repo: Repo) =
        Answer(question, "The on-device model is not connected yet, so there is no answer.", emptyList(), repo)

    private fun opened() = checkNotNull(core) { "Storage is not open yet." }

    private suspend fun change(action: (Core) -> Unit) = withContext(dispatcher) {
        action(opened())
        // The change is saved. If only this reload fails, reporting an error would invite a repeat.
        tryRefresh()
    }

    private fun tryRefresh() {
        try {
            refresh()
        } catch (_: Exception) {
        }
    }

    // shortcut: reloads every chat after each change, load only what changed once histories get long
    private fun refresh() {
        val open = opened()
        records = open.chats(now()) to open.status(now())
        publish()
    }

    private fun publish() {
        val (chatRecords, status) = records ?: return
        val near = neighbours.value.associateBy { it.peerId }
        val reach = status.peers.associate { it.id to it.reach }
        val relayed = neighbours.value.flatMap { it.relaysFor }.toSet()
        chats.value = chatRecords.map { chat ->
            val route = when {
                chat.peerId in near -> Route.Direct
                chat.peerId in relayed -> Route.Relayed
                reach[chat.peerId] == Reach.INTERNET_SYNC -> Route.Internet
                reach[chat.peerId] == Reach.MESH_OUT_OF_REACH && mailReady -> Route.Switching
                else -> Route.Queued
            }
            if (chat.peerId != null) logRoute(chat.peerId, route)
            chat.toChat(route, near[chat.peerId], chat.peerId?.let(presence.value::get), privacy.value)
        }
        mesh.value = status.toMesh(near, relayed, radios.value)
    }
}

private val routes = ConcurrentHashMap<String, Route>()
private val salt = Random.nextInt()

/** Follow it with `adb logcat -s NexusSync`. Friends get a number that is different after each start, no name or key. */
private fun logRoute(peerId: String, route: Route) {
    val old = routes.put(peerId, route)
    if (old != route) Log.d(SYNC_TAG, "friend %04x: ${old?.state ?: "START"} -> ${route.state}".format((peerId.hashCode() xor salt) and 0xffff))
}

private val Route.state
    get() = when (this) {
        Route.Direct -> "LOCAL_MESH"
        Route.Relayed -> "LOCAL_MESH (relayed)"
        Route.Switching -> "MESH_OUT_OF_REACH"
        Route.Internet -> "INTERNET_SYNC"
        Route.Queued -> "QUEUED"
    }

private fun ChatRecord.toChat(route: Route, link: Neighbour?, presence: Presence?, privacy: Privacy?) = Chat(
    id, name, route, unread.toInt(),
    messages.map { it.toMessage() },
    peerId, link?.radios.orEmpty().any { it != Radio.Ble }, request, pending,
    about, avatarId, pinned?.toMessage(), wallpaper.toInt(), keepHours.toInt(),
    // Who hides it does not see it either.
    presence?.online == true && privacy?.presence == true, presence?.typing == true && privacy?.typing == true, lastSeen,
)

private fun MessageRecord.toMessage() = Message(id, mine, text, sentAt, delivery, file, myReaction, theirReaction, replyTo, starred, read)

private fun StatusRecord.toMesh(near: Map<String, Neighbour>, relayed: Set<String>, radios: Map<Radio, RadioState>) = MeshState(
    contacts = peers.map { Contact(it.name, keyPrefix(it.id), near[it.id], it.id in relayed, it.predictability) },
    strangers = (near - peers.map { it.id }.toSet()).values.map { link ->
        val known = strangers.find { it.id == link.peerId }
        Stranger(link, known?.name.orEmpty(), known?.request)
    },
    radios = radios,
    gateway = (gateways.firstOrNull { it.trusted && it.id in near } ?: gateways.firstOrNull())?.let {
        Gateway(it.id, it.trusted && it.id in near, it.name ?: "Unknown gateway", keyPrefix(it.id), it.hops.toInt(), it.trusted, it.expiresAt)
    },
    queuedMessages = counts.queuedMessages.toInt(),
    relaying = counts.relaying.toInt(),
    queuedIntel = counts.queuedIntel.toInt(),
    quarantinePending = counts.quarantinePending.toInt(),
    communityDocs = counts.communityDocs.toInt(),
)

fun keyPrefix(id: String) = id.take(8).chunked(4).joinToString(" ")
