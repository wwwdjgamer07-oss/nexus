package org.nexus.app

import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
import org.nexus.app.core.MeshState
import org.nexus.app.core.Message
import org.nexus.app.core.NexusCoreRepository
import org.nexus.app.core.Radio
import org.nexus.app.core.Route
import org.nexus.app.core.ffi.Core
import org.nexus.app.core.ffi.CoreException
import org.nexus.app.core.ffi.Delivery
import org.nexus.app.core.ffi.DeviceTier
import org.nexus.app.core.ffi.PowerMode
import org.nexus.app.core.searchChats
import org.nexus.app.mesh.Mesh
import org.nexus.app.mesh.Pipe
import org.nexus.app.mesh.SocketPipe

/** Runs the Kotlin repository against the real Rust core, built for this computer. */
class CoreTest {
    @get:Rule
    val temp = TemporaryFolder()
    private val scope = CoroutineScope(Dispatchers.Default)

    private val phone = DeviceReadings(8_000, 100_000, 8, false, false, 80, false)

    @After
    fun stop() = scope.cancel()

    private class Phone(val repo: NexusCoreRepository, val readings: MutableStateFlow<DeviceReadings>) {
        val mesh = Mesh(repo)
    }

    /** Stands in for a radio. Packets are small, like Bluetooth's. */
    private class TestPipe(
        override val radio: Radio,
        override val initiator: Boolean,
        override val packets: Channel<ByteArray>,
        private val out: Channel<ByteArray>,
    ) : Pipe {
        override val maxPacket = 100
        override val rssi = MutableStateFlow<Int?>(-60)
        override suspend fun send(packet: ByteArray) {
            check(packet.size <= maxPacket)
            out.send(packet)
        }
        override fun close() {
            packets.close()
            out.close()
        }
    }

    private suspend fun start(dir: File = temp.newFolder()): Phone {
        val readings = MutableStateFlow(phone)
        val repo = NexusCoreRepository(scope, readings) { profile -> Core.open(dir.path, ByteArray(32) { 7 }, profile, 0) }
        withTimeout(10_000) { repo.device.first { it != null } }
        return Phone(repo, readings)
    }

    /** Returns the pipe of [a]; closing it breaks the connection. */
    private fun connect(a: Phone, b: Phone, radio: Radio = Radio.Ble): Pipe {
        val (toA, toB) = Channel<ByteArray>(8) to Channel<ByteArray>(8)
        val pipe = TestPipe(radio, true, toA, toB)
        scope.launch { a.mesh.serve(pipe) }
        scope.launch { b.mesh.serve(TestPipe(radio, false, toB, toA)) }
        return pipe
    }

    private suspend fun befriend(a: Phone, b: Phone): String {
        b.repo.addContact(a.repo.contactCode(), "Alice")
        a.repo.addContact(b.repo.contactCode(), "Bob")
        return a.repo.chats.value.single().id
    }

    private suspend fun <T> StateFlow<T>.until(check: (T) -> Boolean) = withTimeout(10_000) { first(check) }

    @Test
    fun messagesTravelOverALinkAndShowUpOnBothSides() = runBlocking {
        val (alice, bob) = start() to start()
        val chat = befriend(alice, bob)
        alice.repo.send(chat, "नमस्ते 👋")
        assertEquals(Delivery.QUEUED, alice.repo.chats.value.single().messages.single().delivery)
        assertEquals(1, alice.repo.mesh.value!!.queuedMessages)

        val pipe = connect(alice, bob)
        alice.repo.chats.until { it.single().route == Route.Direct && it.single().messages.single().delivery == Delivery.DELIVERED }
        val received = bob.repo.chats.until { it.single().unread == 1 }.single()
        assertEquals("नमस्ते 👋", received.messages.single().text)
        bob.repo.markRead(received.id)
        assertEquals(0, bob.repo.chats.value.single().unread)

        // Sent while connected: goes out at once.
        bob.repo.send(received.id, "hello")
        alice.repo.chats.until { it.single().messages.size == 2 }
        assertEquals(-60, alice.repo.mesh.value!!.contacts.single().link!!.rssiDbm)

        pipe.close()
        alice.repo.chats.until { it.single().route == Route.Queued }
        bob.repo.mesh.until { it!!.contacts.single().link == null }
        Unit
    }

    @Test
    fun strangerRelaysBetweenTwoPhonesThatNeverMeet() = runBlocking {
        val (alice, relay, bob) = listOf(start(), start(), start())
        val chat = befriend(alice, bob)
        connect(relay, bob)
        relay.repo.mesh.until { it!!.strangers.size == 1 }
        // The relay has to know Bob before it says hello to Alice.
        delay(500)
        connect(alice, relay)
        alice.repo.chats.until { it.single().route == Route.Relayed }
        alice.repo.send(chat, "over the hill")
        val received = bob.repo.chats.until { it.single().messages.isNotEmpty() }.single()
        assertEquals("over the hill", received.messages.single().text)
        alice.repo.chats.until { it.single().messages.single().delivery == Delivery.SENT }
        relay.repo.mesh.until { it!!.relaying == 0 }
        assertTrue(relay.repo.chats.value.isEmpty())
    }

    @Test
    fun wifiTakesOverFromBluetoothAndBack() = runBlocking {
        val (alice, bob) = start() to start()
        val chat = befriend(alice, bob)
        fun MeshState?.radio() = this!!.contacts.single().link?.radio
        connect(alice, bob, Radio.Ble)
        alice.repo.mesh.until { it.radio() == Radio.Ble }
        val wifi = connect(alice, bob, Radio.WifiDirect)
        val both = alice.repo.mesh.until { it.radio() == Radio.WifiDirect }
        assertEquals("one person, not two", 0, both!!.strangers.size)
        // A second link over the same radio is refused.
        connect(alice, bob, Radio.WifiDirect)
        delay(500)
        assertEquals(1, alice.mesh.linkCount(Radio.WifiDirect))

        wifi.close()
        alice.repo.mesh.until { it.radio() == Radio.Ble }
        alice.repo.send(chat, "still here")
        bob.repo.chats.until { it.single().messages.size == 1 }
        Unit
    }

    @Test
    fun socketsCarryALink() = runBlocking {
        val (alice, bob) = start() to start()
        val chat = befriend(alice, bob)
        val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        val socket = Socket(server.inetAddress, server.localPort)
        scope.launch { alice.mesh.serve(SocketPipe(socket, Radio.WifiAware, true)) }
        scope.launch { bob.mesh.serve(SocketPipe(server.accept(), Radio.WifiAware, false)) }
        val long = "x".repeat(60_000)
        alice.repo.send(chat, long)
        assertEquals(long, bob.repo.chats.until { it.single().messages.isNotEmpty() }.single().messages.single().text)
        socket.close()
        bob.repo.mesh.until { it!!.contacts.single().link == null }
        Unit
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
            Chat(id, id, Route.Direct, 0, listOf(Message("$id-1", false, text, at)))
        val chats = listOf(chat("ravi", "Signal is weak", 1), chat("meera", "The clinic opens at nine", 2))
        assertEquals(listOf("ravi"), searchChats(chats, " RAVI ").map { it.id })
        assertEquals(listOf("meera"), searchChats(chats, "clinic").map { it.id })
        assertTrue(searchChats(chats, "zzz").isEmpty())
        assertEquals(listOf("meera", "ravi"), searchChats(chats, "").map { it.id })
    }
}
