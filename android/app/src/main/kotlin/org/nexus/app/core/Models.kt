package org.nexus.app.core

import org.nexus.app.core.ffi.Delivery
import org.nexus.app.core.ffi.DeviceLimits
import org.nexus.app.core.ffi.DeviceProfile
import org.nexus.app.core.ffi.PowerMode

/** What Android reports. Rust derives the tier, power mode and limits from it. */
data class DeviceReadings(
    val ramMb: Int,
    val freeStorageMb: Long,
    val cpuCores: Int,
    val hasWifiAware: Boolean,
    val hasStrongbox: Boolean,
    val batteryPct: Int,
    val throttled: Boolean,
)

data class Device(val readings: DeviceReadings, val profile: DeviceProfile, val limits: DeviceLimits) {
    val paused get() = profile.powerMode == PowerMode.CONSERVATION
}

enum class Route { Direct, Relayed, Queued }

/** A file travels as 6 shards; any [NEEDED] of them rebuild it. */
data class Attachment(val name: String, val size: String, val shards: Int) {
    companion object {
        const val NEEDED = 4
    }
}

data class Message(
    val id: String,
    val mine: Boolean,
    val text: String,
    val sentAt: Long,
    val delivery: Delivery = Delivery.DELIVERED,
    val attachment: Attachment? = null,
)

data class Chat(
    val id: String,
    val name: String,
    val route: Route,
    val hops: Int,
    val unread: Int,
    val messages: List<Message>,
)

enum class Radio(val label: String) {
    WifiAware("Wi-Fi Aware"),
    WifiDirect("Wi-Fi Direct"),
    Ble("BLE"),
}

/** How a peer is reached right now. */
data class Link(val hops: Int, val rssiDbm: Int)

/** `link` is null while the peer is out of range. */
data class Contact(val name: String, val keyPrefix: String, val link: Link?)

data class Gateway(val name: String, val keyPrefix: String, val hops: Int, val trusted: Boolean, val expiresAt: Long)

data class MeshState(
    val contacts: List<Contact>,
    /** Null while no radio is running. */
    val radio: Radio?,
    val gateway: Gateway?,
    val queuedMessages: Int,
    val queuedIntel: Int,
    val quarantinePending: Int,
    val communityDocs: Int,
)

enum class Repo { Private, Shared }

data class Answer(val question: String, val text: String, val sources: List<String>, val repo: Repo)
