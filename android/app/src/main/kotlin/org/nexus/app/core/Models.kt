package org.nexus.app.core

/** Mirrors `nexus-core`. UniFFI will generate the types marked (Rust); delete them here then. */

/** (Rust) */
enum class DeviceTier { Low, Mid, High }

/** (Rust) */
enum class PowerMode { Conservation, Balanced, HighPerf }

/** (Rust) plus the battery level it was derived from. */
data class DeviceProfile(
    val ramMb: Int,
    val freeStorageMb: Long,
    val cpuCores: Int,
    val hasWifiAware: Boolean,
    val hasStrongbox: Boolean,
    val batteryPct: Int,
) {
    /** Same cutoffs as `DeviceTier::from_ram_mb`. */
    val tier = when {
        ramMb < 5_120 -> DeviceTier.Low
        ramMb < 10_240 -> DeviceTier.Mid
        else -> DeviceTier.High
    }
    val powerMode = if (batteryPct < 15) PowerMode.Conservation else PowerMode.Balanced
    val paused get() = powerMode == PowerMode.Conservation
}

enum class Route { Direct, Relayed, Queued }

enum class Delivery { Queued, Sent, Delivered }

/** A file travels as 6 shards; any [NEEDED] of them rebuild it. */
data class Attachment(val name: String, val size: String, val shards: Int) {
    val ready get() = shards >= NEEDED

    companion object {
        const val NEEDED = 4
    }
}

data class Message(
    val id: Long,
    val mine: Boolean,
    val text: String,
    val sentAt: Long,
    val delivery: Delivery = Delivery.Delivered,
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

data class NearbyPeer(val name: String, val hops: Int, val rssiDbm: Int)

/** (Rust) `GatewayBeacon`, with the trust flag from `peers`. */
data class Gateway(val name: String, val keyPrefix: String, val hops: Int, val trusted: Boolean, val expiresAt: Long)

data class MeshState(
    val peers: List<NearbyPeer>,
    val radio: Radio,
    val gateway: Gateway?,
    val queuedMessages: Int,
    val queuedIntel: Int,
    val quarantinePending: Int,
)

enum class Repo { Private, Shared }

data class Answer(val question: String, val text: String, val sources: List<String>, val repo: Repo)
