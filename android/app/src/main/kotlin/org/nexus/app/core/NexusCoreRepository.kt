package org.nexus.app.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
import org.nexus.app.core.ffi.DeviceLimits
import org.nexus.app.core.ffi.DeviceProfile
import org.nexus.app.core.ffi.Link
import org.nexus.app.core.ffi.StatusRecord
import org.nexus.app.core.ffi.deviceLimits
import org.nexus.app.core.ffi.deviceProfile
import org.nexus.app.core.ffi.powerMode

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
    override val simulateLowBattery = MutableStateFlow(false)
    private val _startupError = MutableStateFlow<String?>(null)
    override val startupError: StateFlow<String?> = _startupError.asStateFlow()

    // Written by the mesh.
    val neighbours = MutableStateFlow<List<Neighbour>>(emptyList())
    val radios = MutableStateFlow<Map<Radio, RadioState>>(emptyMap())

    /** Changes when there may be something new to send. */
    val outgoing = MutableStateFlow(0)
    private val meshChanges = Channel<Unit>(Channel.CONFLATED)

    /** One call at a time, so an older snapshot never replaces a newer one. Guards the three below. */
    private val dispatcher = Dispatchers.IO.limitedParallelism(1)
    private var core: Core? = null
    private var applied: DeviceLimits? = null
    private var records: Pair<List<ChatRecord>, StatusRecord>? = null

    init {
        scope.launch(dispatcher) {
            combine(readings, simulateLowBattery) { real, low -> if (low) real.copy(batteryPct = 12) else real }
                .collect(::onReadings)
        }
        scope.launch(dispatcher) { combine(neighbours, radios) { _, _ -> }.collect { publish() } }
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
                core = openCore(profile)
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

    override suspend fun markRead(chatId: String) = change { it.markRead(chatId) }

    override suspend fun send(chatId: String, text: String) {
        change { it.sendMessage(chatId, text, now()) }
        outgoing.update { it + 1 }
    }

    override suspend fun sendFile(chatId: String, name: String, content: ByteArray) {
        change { it.sendFile(chatId, name, content, now()) }
        outgoing.update { it + 1 }
    }

    override suspend fun sendVoice(chatId: String, durationMs: Int, content: ByteArray) {
        change { it.sendVoice(chatId, durationMs.toUInt(), content, now()) }
        outgoing.update { it + 1 }
    }

    override suspend fun fileContent(messageId: String) = withContext(dispatcher) { opened().fileContent(messageId) }

    override suspend fun removeFile(messageId: String) = change { it.removeFile(messageId) }

    /** Waits until storage is open. The caller closes the link. */
    suspend fun openLink(initiator: Boolean, maxPacket: Int, directWifi: Boolean): Link {
        device.first { it != null }
        return withContext(dispatcher) { opened().openLink(initiator, maxPacket.toUInt(), directWifi) }
    }

    /** Messages or routes came in over the mesh. */
    fun onMeshChange() {
        meshChanges.trySend(Unit)
    }

    override suspend fun addContact(code: String, name: String) = change { it.addContact(code, name, now()) }

    override suspend fun contactCode() = withContext(dispatcher) { opened().contactCode() }

    override suspend fun ownName() = withContext(dispatcher) { opened().ownName() }

    override suspend fun setOwnName(name: String) {
        change { it.setOwnName(name) }
        outgoing.update { it + 1 }
    }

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
        val relayed = neighbours.value.flatMap { it.relaysFor }.toSet()
        chats.value = chatRecords.map { chat ->
            val route = when {
                chat.peerId in near -> Route.Direct
                chat.peerId in relayed -> Route.Relayed
                else -> Route.Queued
            }
            chat.toChat(route, near[chat.peerId])
        }
        mesh.value = status.toMesh(near, relayed, radios.value)
    }
}

private fun ChatRecord.toChat(route: Route, link: Neighbour?) = Chat(
    id, name, route, unread.toInt(),
    messages.map { Message(it.id, it.mine, it.text, it.sentAt, it.delivery, it.file) },
    peerId, link?.radios.orEmpty().any { it != Radio.Ble }, request,
)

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
