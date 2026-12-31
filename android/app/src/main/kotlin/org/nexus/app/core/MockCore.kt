package org.nexus.app.core

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update

/**
 * Sample data standing in for `nexus-core`. The ViewModels only touch the functions below, so
 * UniFFI replaces this one file. The comments name the Rust call each one becomes.
 */
class MockCore(now: Long = System.currentTimeMillis()) {
    private val _chats = MutableStateFlow(sampleChats(now))
    val chats: StateFlow<List<Chat>> = _chats.asStateFlow()

    private val realDevice = MutableStateFlow(DeviceProfile(0, 0, 0, false, false, 100))

    /** Preview aid: shows Conservation mode without draining the phone. */
    val simulateLowBattery = MutableStateFlow(false)

    /** `SharedDb::set_profile` / `PrivateDb::set_profile` will follow this. */
    val device: Flow<DeviceProfile> = combine(realDevice, simulateLowBattery) { real, low ->
        if (low) real.copy(batteryPct = 12) else real
    }

    /** `RoutingTable`, `SharedDb::gateways`, and the outbox and quarantine counts. */
    val mesh: Flow<MeshState> = chats.combine(MutableStateFlow(sampleMesh(now))) { chats, mesh ->
        mesh.copy(queuedMessages = chats.sumOf { c -> c.messages.count { it.mine && it.delivery == Delivery.Queued } })
    }

    fun setDevice(profile: DeviceProfile) {
        realDevice.value = profile
    }

    fun markRead(chatId: String) = edit(chatId) { it.copy(unread = 0) }

    /** `Identity::seal_for`, then `SharedDb::enqueue_message`. */
    suspend fun send(chatId: String, text: String, attachment: Attachment? = null) {
        val id = System.nanoTime()
        edit(chatId) { chat ->
            // Everything is stored as queued first, so nothing is lost if sending fails.
            chat.copy(messages = chat.messages + Message(id, true, text, System.currentTimeMillis(), Delivery.Queued, attachment))
        }
        val route = chats.value.first { it.id == chatId }.route
        if (route == Route.Queued) return
        if (attachment != null) {
            for (shards in 1..6) {
                delay(350)
                editMessage(chatId, id) { it.copy(attachment = attachment.copy(shards = shards)) }
            }
        }
        delay(400)
        editMessage(chatId, id) { it.copy(delivery = Delivery.Sent) }
        delay(if (route == Route.Direct) 500 else 1_500)
        editMessage(chatId, id) { it.copy(delivery = Delivery.Delivered) }
    }

    /** Retrieval over `private_embeddings` or `shared_embeddings`, then the local model. */
    suspend fun ask(question: String, repo: Repo): Answer {
        delay(700)
        return Answer(
            question = question,
            text = "Sample answer. The on-device model is not connected yet, so this text does not depend on your question.",
            sources = if (repo == Repo.Private) listOf("Chat with Asha", "Chat with Ravi") else listOf("Clean water points", "First aid basics"),
            repo = repo,
        )
    }

    private fun edit(chatId: String, change: (Chat) -> Chat) =
        _chats.update { list -> list.map { if (it.id == chatId) change(it) else it } }

    private fun editMessage(chatId: String, id: Long, change: (Message) -> Message) =
        edit(chatId) { chat -> chat.copy(messages = chat.messages.map { if (it.id == id) change(it) else it }) }

    companion object {
        /** One instance per process, like the database connections it stands in for. */
        val shared by lazy { MockCore() }
    }
}

private const val MINUTE = 60_000L
private const val HOUR = 60 * MINUTE

private fun sampleMesh(now: Long) = MeshState(
    peers = listOf(NearbyPeer("Asha", 1, -52), NearbyPeer("Ravi", 1, -67), NearbyPeer("Library node", 2, -74), NearbyPeer("Farid", 3, -83)),
    radio = Radio.WifiAware,
    gateway = Gateway("Library node", "9f3a 71c2", 2, trusted = true, expiresAt = now + 5 * HOUR),
    queuedMessages = 0,
    queuedIntel = 7,
    quarantinePending = 3,
)

private fun sampleChats(now: Long) = listOf(
    Chat(
        "asha", "Asha", Route.Direct, 1, 2,
        listOf(
            Message(1, false, "Are you near the library?", now - 42 * MINUTE),
            Message(2, true, "Yes, about five minutes away.", now - 40 * MINUTE),
            Message(3, true, "I'll bring the spare battery pack.", now - 39 * MINUTE),
            Message(4, false, "", now - 9 * MINUTE, attachment = Attachment("Water points map.pdf", "2.4 MB", 3)),
            Message(5, false, "Sending the updated map. It has the two new wells on it.", now - 8 * MINUTE),
            Message(6, false, "Tell me when it opens.", now - 7 * MINUTE),
        ),
    ),
    Chat(
        "ravi", "Ravi", Route.Relayed, 3, 0,
        listOf(
            Message(1, false, "Signal is weak on the hill.", now - 3 * HOUR),
            Message(2, true, "Your messages still come through the relay.", now - 2 * HOUR, Delivery.Sent),
        ),
    ),
    Chat(
        "meera", "Meera", Route.Queued, 0, 0,
        listOf(
            Message(1, false, "Going offline until evening.", now - 6 * HOUR),
            Message(2, true, "OK. Clinic opens at nine tomorrow, bring the forms.", now - 5 * HOUR, Delivery.Queued),
        ),
    ),
    Chat(
        "ward", "Ward 12 volunteers", Route.Relayed, 2, 14,
        listOf(Message(1, false, "Farid: The east road is clear again.", now - 26 * HOUR)),
    ),
    Chat(
        "library", "Library node", Route.Direct, 1, 0,
        listOf(Message(1, false, "Three new verified guides are available.", now - 50 * HOUR)),
    ),
)
