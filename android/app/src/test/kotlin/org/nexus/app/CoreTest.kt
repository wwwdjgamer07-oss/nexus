package org.nexus.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.nexus.app.core.Chat
import org.nexus.app.core.DeviceReadings
import org.nexus.app.core.Message
import org.nexus.app.core.NexusCoreRepository
import org.nexus.app.core.Route
import org.nexus.app.core.ffi.Core
import org.nexus.app.core.ffi.CoreException
import org.nexus.app.core.ffi.Delivery
import org.nexus.app.core.ffi.DeviceTier
import org.nexus.app.core.ffi.PowerMode
import org.nexus.app.core.searchChats
import java.io.File

/** Runs the Kotlin repository against the real Rust core, built for this computer. */
class CoreTest {
    @get:Rule
    val temp = TemporaryFolder()
    private val scope = CoroutineScope(Dispatchers.Default)

    private val phone = DeviceReadings(8_000, 100_000, 8, false, false, 80, false)

    @After
    fun stop() = scope.cancel()

    private class Phone(val repo: NexusCoreRepository, val readings: MutableStateFlow<DeviceReadings>) {
        /** Direct access, standing in for the radios. */
        lateinit var core: Core
    }

    private suspend fun start(dir: File = temp.newFolder()): Phone {
        val readings = MutableStateFlow(phone)
        lateinit var core: Core
        val repo = NexusCoreRepository(scope, readings, now = { 1_000 }) { profile ->
            Core.open(dir.path, ByteArray(32) { 7 }, profile, 1_000).also { core = it }
        }
        withTimeout(10_000) { repo.device.first { it != null } }
        return Phone(repo, readings).also { it.core = core }
    }

    @Test
    fun messageGoesFromOnePhoneToTheOther() = runBlocking {
        val (alice, bob) = start() to start()
        alice.repo.addContact(bob.repo.contactCode(), "Bob")
        bob.repo.addContact(alice.repo.contactCode(), "Alice")
        val chat = alice.repo.chats.value.single()
        assertEquals("Bob" to Route.Queued, chat.name to chat.route)

        alice.repo.send(chat.id, "नमस्ते 👋")
        assertEquals(Delivery.QUEUED, alice.repo.chats.value.single().messages.single().delivery)
        assertEquals(1, alice.repo.mesh.value!!.queuedMessages)
        assertEquals("Bob", alice.repo.mesh.value!!.contacts.single().name)

        val out = alice.core.nextOutgoing(1_000)!!
        assertFalse(String(out.payload).contains("नमस्ते"))
        assertTrue(bob.core.receiveEnvelope(out.payload, 1_000))
        assertFalse("a repeat is ignored", bob.core.receiveEnvelope(out.payload, 1_000))
        alice.core.acknowledge(out.outboxId, true)

        // Any new reading reloads both sides.
        alice.readings.value = phone.copy(batteryPct = 79)
        bob.readings.value = phone.copy(batteryPct = 79)
        withTimeout(10_000) {
            alice.repo.chats.first { it.single().messages.single().delivery == Delivery.DELIVERED }
            val received = bob.repo.chats.first { it.single().unread == 1 }.single()
            assertEquals("नमस्ते 👋", received.messages.single().text)
            bob.repo.markRead(received.id)
        }
        assertEquals(0, bob.repo.chats.value.single().unread)
    }

    @Test
    fun batteryAndHeatSwitchConservationWhileRunning() = runBlocking {
        val phone = start()
        val start = phone.repo.device.value!!
        assertEquals(DeviceTier.MID to PowerMode.BALANCED, start.profile.deviceTier to start.profile.powerMode)
        assertTrue(start.limits.allowLocalLlm)

        suspend fun expect(paused: Boolean) = withTimeout(10_000) { phone.repo.device.first { it!!.paused == paused }!! }
        phone.readings.value = this@CoreTest.phone.copy(batteryPct = 14)
        assertFalse(expect(paused = true).limits.allowLocalLlm)
        phone.readings.value = this@CoreTest.phone.copy(batteryPct = 15)
        expect(paused = false)
        phone.readings.value = this@CoreTest.phone.copy(throttled = true)
        expect(paused = true)

        // Conservation never stops messages.
        phone.repo.addContact(start().repo.contactCode(), "Bob")
        phone.repo.send(phone.repo.chats.value.single().id, "hi")
        assertEquals(1, phone.repo.mesh.value!!.queuedMessages)

        phone.readings.value = this@CoreTest.phone
        expect(paused = false)
        phone.repo.simulateLowBattery.value = true
        assertEquals(12, expect(paused = true).readings.batteryPct)
    }

    @Test
    fun rustErrorsReachKotlin() = runBlocking {
        val phone = start()
        assertThrows(CoreException.InvalidContact::class.java) { runBlocking { phone.repo.addContact("nexus:00", "X") } }
        assertThrows(CoreException.UnknownChat::class.java) { runBlocking { phone.repo.send("00", "hi") } }
        assertThrows(CoreException.BadKeyLength::class.java) {
            Core.open(temp.newFolder().path, ByteArray(31), phone.repo.device.value!!.profile, 0)
        }
        Unit
    }

    @Test
    fun failedStartIsReportedAndRetried() = runBlocking {
        val readings = MutableStateFlow(phone)
        val dir = temp.newFolder()
        var broken = true
        val repo = NexusCoreRepository(scope, readings) { profile ->
            check(!broken) { "no key" }
            Core.open(dir.path, ByteArray(32), profile, 0)
        }
        withTimeout(10_000) { repo.startupError.first { it == "no key" } }
        assertNull(repo.device.value)
        broken = false
        readings.value = phone.copy(batteryPct = 79)
        withTimeout(10_000) { repo.device.first { it != null } }
        assertNull(repo.startupError.value)
    }

    @Test
    fun searchCoversNamesAndMessagesNewestFirst() {
        fun chat(id: String, text: String, at: Long) =
            Chat(id, id, Route.Direct, 1, 0, listOf(Message("$id-1", false, text, at)))
        val chats = listOf(chat("ravi", "Signal is weak", 1), chat("meera", "The clinic opens at nine", 2))
        assertEquals(listOf("ravi"), searchChats(chats, " RAVI ").map { it.id })
        assertEquals(listOf("meera"), searchChats(chats, "clinic").map { it.id })
        assertTrue(searchChats(chats, "zzz").isEmpty())
        assertEquals(listOf("meera", "ravi"), searchChats(chats, "").map { it.id })
    }
}
