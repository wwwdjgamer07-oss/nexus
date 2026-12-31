package org.nexus.app.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.nexus.app.core.ffi.ChatRecord
import org.nexus.app.core.ffi.Core
import org.nexus.app.core.ffi.DeviceLimits
import org.nexus.app.core.ffi.DeviceProfile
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

    /** One call at a time, so an older snapshot never replaces a newer one. Guards the two below. */
    private val dispatcher = Dispatchers.IO.limitedParallelism(1)
    private var core: Core? = null
    private var applied: DeviceLimits? = null

    init {
        scope.launch(dispatcher) {
            combine(readings, simulateLowBattery) { real, low -> if (low) real.copy(batteryPct = 12) else real }
                .collect(::onReadings)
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
            }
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

    override suspend fun send(chatId: String, text: String) = change { it.sendMessage(chatId, text, now()) }

    override suspend fun addContact(code: String, name: String) = change { it.addContact(code, name, now()) }

    override suspend fun contactCode() = withContext(dispatcher) { opened().contactCode() }

    // shortcut: no model yet, replace when the on-device model is added
    override suspend fun ask(question: String, repo: Repo) =
        Answer(question, "The on-device model is not connected yet, so there is no answer.", emptyList(), repo)

    private fun opened() = checkNotNull(core) { "Storage is not open yet." }

    private suspend fun change(action: (Core) -> Unit) = withContext(dispatcher) {
        action(opened())
        // The change is saved. If only this reload fails, reporting an error would invite a repeat.
        try {
            refresh()
        } catch (_: Exception) {
        }
    }

    // shortcut: reloads every chat after each change, load only what changed once histories get long
    private fun refresh() {
        val open = opened()
        chats.value = open.chats(now()).map { it.toChat() }
        mesh.value = open.status(now()).toMesh()
    }
}

// Until a radio reports peers, nobody is in range: every chat queues, and links are null.
private fun ChatRecord.toChat() = Chat(
    id, name, Route.Queued, 0, unread.toInt(),
    messages.map { Message(it.id, it.mine, it.text, it.sentAt, it.delivery) },
)

private fun StatusRecord.toMesh() = MeshState(
    contacts = peers.map { Contact(it.name, keyPrefix(it.id), null) },
    radio = null,
    gateway = gateways.firstOrNull()?.let {
        Gateway(it.name ?: "Unknown gateway", keyPrefix(it.id), it.hops.toInt(), it.trusted, it.expiresAt)
    },
    queuedMessages = counts.queuedMessages.toInt(),
    queuedIntel = counts.queuedIntel.toInt(),
    quarantinePending = counts.quarantinePending.toInt(),
    communityDocs = counts.communityDocs.toInt(),
)

private fun keyPrefix(id: String) = id.take(8).chunked(4).joinToString(" ")
