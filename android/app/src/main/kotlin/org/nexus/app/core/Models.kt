package org.nexus.app.core

import org.nexus.app.core.ffi.Delivery
import org.nexus.app.core.ffi.DeviceLimits
import org.nexus.app.core.ffi.DeviceProfile
import org.nexus.app.core.ffi.FileRecord
import org.nexus.app.core.ffi.FriendRequest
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

/** [Switching] lasts a few seconds after a link is lost, if the internet can take over. */
enum class Route { Direct, Relayed, Switching, Internet, Queued }

data class Message(
    val id: String,
    val mine: Boolean,
    val text: String,
    val sentAt: Long,
    val delivery: Delivery = Delivery.DELIVERED,
    /** If set, [text] is empty. */
    val file: FileRecord? = null,
    val myReaction: String? = null,
    val theirReaction: String? = null,
    /** The message that this one answers. It may not be here. */
    val replyTo: String? = null,
    val starred: Boolean = false,
    /** Ours, and the friend said that they read it. */
    val read: Boolean = false,
)

data class Starred(val chatId: String, val chatName: String, val message: Message)

data class Chat(
    val id: String,
    val name: String,
    val route: Route,
    val unread: Int,
    val messages: List<Message>,
    /** Null for a group. */
    val peerId: String?,
    /** Connected over Wi-Fi, which calls need. */
    val onWifi: Boolean,
    /** From somebody who is not a friend yet. */
    val request: Boolean = false,
    /** Added by a link from outside. Nothing is shared or sent before the user accepts. */
    val pending: Boolean = false,
    /** The friend's own words. */
    val about: String = "",
    /** Changes with the friend's picture. */
    val avatarId: String? = null,
    val pinned: Message? = null,
    val wallpaper: Int = 0,
    /** New messages disappear after this time. 0 = never. */
    val keepHours: Int = 0,
    /** Connected right now, and with Nexus open. This and the next two only if both sides share it. */
    val online: Boolean = false,
    val typing: Boolean = false,
    val lastSeen: Long? = null,
)

/** Fastest first. */
enum class Radio(val label: String) {
    WifiAware("Wi-Fi Aware"),
    WifiDirect("Wi-Fi Direct"),
    Lan("Same Wi-Fi network"),
    Ble("BLE"),
}

enum class RadioState(val label: String) {
    Off("Off"),
    Searching("Searching"),
    Paused("Paused"),
    Unavailable("Turned off"),
    NoNetwork("Not connected"),
    Unsupported("Not supported"),
    NoPermission("Not allowed"),
}

/** A device connected right now, over one or more radios, fastest first. Only Bluetooth reports the signal. */
data class Neighbour(val peerId: String, val radios: List<Radio>, val rssiDbm: Int?, val relaysFor: Set<String>) {
    val radio get() = radios.first()
}

/** `link` is null while out of range. `chance` is how likely they get a message anyway, 0 to 1. */
data class Contact(val name: String, val keyPrefix: String, val link: Neighbour?, val relayed: Boolean, val chance: Double)

/** Nearby, but not a friend. They chose the [name] themselves; it may be empty. */
data class Stranger(val link: Neighbour, val name: String, val request: FriendRequest?)

/** [usable] means a friend, connected right now. */
data class Gateway(val id: String, val usable: Boolean, val name: String, val keyPrefix: String, val hops: Int, val trusted: Boolean, val expiresAt: Long)

data class MeshState(
    val contacts: List<Contact>,
    /** Connected devices that are not contacts. They relay messages but cannot read them. */
    val strangers: List<Stranger>,
    val radios: Map<Radio, RadioState>,
    val gateway: Gateway?,
    val queuedMessages: Int,
    val relaying: Int,
    val queuedIntel: Int,
    val quarantinePending: Int,
    val communityDocs: Int,
)

enum class Repo { Private, Shared }

data class Answer(val question: String, val text: String, val sources: List<String>, val repo: Repo)
