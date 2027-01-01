package org.nexus.app

import java.io.DataInputStream
import java.io.File
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.nexus.app.calls.CallMedia
import org.nexus.app.calls.CallPhase
import org.nexus.app.calls.Calls
import org.nexus.app.calls.MediaBridge
import org.nexus.app.calls.MediaState
import org.nexus.app.core.Chat
import org.nexus.app.core.DeviceReadings
import org.nexus.app.core.MeshState
import org.nexus.app.core.Message
import org.nexus.app.core.Neighbour
import org.nexus.app.core.NexusCoreRepository
import org.nexus.app.core.Radio
import org.nexus.app.core.RadioState
import org.nexus.app.core.Route
import org.nexus.app.core.ffi.Core
import org.nexus.app.core.ffi.CoreException
import org.nexus.app.core.ffi.Delivery
import org.nexus.app.core.ffi.DeviceTier
import org.nexus.app.core.ffi.FileState
import org.nexus.app.core.ffi.FriendRequest
import org.nexus.app.core.ffi.Media
import org.nexus.app.core.ffi.PowerMode
import org.nexus.app.core.ffi.ProfileRecord
import org.nexus.app.core.ffi.WifiOffer
import org.nexus.app.core.ffi.isContactCode
import org.nexus.app.core.ffi.isSafeSticker
import org.nexus.app.core.searchChats
import org.nexus.app.mesh.CallPath
import org.nexus.app.mesh.Dht
import org.nexus.app.mesh.GATEWAY_BYTES_PER_DAY
import org.nexus.app.mesh.Gateway
import org.nexus.app.mesh.Mesh
import org.nexus.app.mesh.PROXY_PORT
import org.nexus.app.mesh.Pipe
import org.nexus.app.mesh.RelayState
import org.nexus.app.mesh.SocketPipe
import org.nexus.app.mesh.WorldRelay
import org.nexus.app.mesh.isPublic
import org.nexus.app.mesh.parseTarget
import org.nexus.app.mesh.requestTitle
import org.nexus.app.mesh.sameNetwork
import org.nexus.app.mesh.wifiNeeded
import org.nexus.app.share.GuestRoom
import org.nexus.app.share.ShareServer
import org.nexus.app.share.wifiQr
import org.nexus.app.ui.chats.ContactDraft
import org.nexus.app.ui.chats.animatedWebp
import org.nexus.app.ui.chats.contactCodeIn
import org.nexus.app.ui.chats.decodeQr
import org.nexus.app.ui.chats.invitation
import org.nexus.app.ui.chats.inviteIn
import org.nexus.app.ui.chats.inviteLink
import org.nexus.app.ui.chats.isStuck
import org.nexus.app.ui.chats.photoSize
import org.nexus.app.ui.chats.whatsAppLink
import org.nexus.app.ui.qrSquares
import org.nexus.app.ui.transportLabel

/** Runs the Kotlin repository against the real Rust core, built for this computer. */
class CoreTest {
    @get:Rule
    val temp = TemporaryFolder()
    private val scope = CoroutineScope(Dispatchers.Default)

    private val phone = DeviceReadings(8_000, 100_000, 8, false, false, 80, false)

    @After
    fun stop() = scope.cancel()

    private class Phone(val repo: NexusCoreRepository, val readings: MutableStateFlow<DeviceReadings>, scope: CoroutineScope) {
        val mesh = Mesh(repo)
        @Volatile var media: FakeMedia? = null
        val calls = Calls(scope, repo, mesh) { onState -> FakeMedia(onState).also { media = it } }
        val call get() = calls.call
    }

    private class FakeMedia(val onState: (MediaState) -> Unit) : CallMedia {
        @Volatile var path: CallPath? = null
        @Volatile var port = 0
        @Volatile var theirs = 0
        @Volatile var remote = ""
        @Volatile var closed = false
        override suspend fun offer(restart: Boolean) = if (restart) "restart" else "offer"
        override suspend fun answer(offer: String) = "answer".also { remote = offer }
        override suspend fun accept(answer: String) { remote = answer }
        override fun openPath(path: CallPath): Int {
            this.path = path
            theirs = 0
            port = nextPort.incrementAndGet()
            return port
        }
        override fun setPeerPort(port: Int) { theirs = port }
        override fun setMuted(muted: Boolean) = Unit
        override fun setCamera(on: Boolean) = on
        override fun flipCamera() = Unit
        override fun close() { closed = true }
        companion object { val nextPort = AtomicInteger(1_000) }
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
        return Phone(repo, readings, scope)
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

    /** A Wi-Fi link. Closing the socket breaks it. */
    private fun connectWifi(a: Phone, b: Phone, radio: Radio = Radio.Lan): Socket {
        val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        val socket = Socket(server.inetAddress, server.localPort)
        scope.launch { a.mesh.serve(SocketPipe(socket, radio, true)) }
        scope.launch { b.mesh.serve(SocketPipe(server.accept(), radio, false)) }
        return socket
    }

    private suspend fun wifiFriends(radio: Radio = Radio.Lan): Triple<Phone, Phone, Socket> {
        val (alice, bob) = start() to start()
        befriend(alice, bob)
        val socket = connectWifi(alice, bob, radio)
        for (phone in listOf(alice, bob)) phone.repo.chats.until { it.single().onWifi }
        return Triple(alice, bob, socket)
    }

    private fun Phone.dial(video: Boolean = false) = calls.start(repo.chats.value.single().peerId!!, video)
    private suspend fun Phone.phase(phase: CallPhase) = call.until { it?.phase == phase }!!

    private suspend fun talk(from: Phone, to: Phone, video: Boolean = false) {
        from.dial(video)
        to.phase(CallPhase.Ringing)
        to.calls.answer(video)
        for (phone in listOf(from, to)) {
            phone.phase(CallPhase.Connecting)
            until { phone.media!!.theirs != 0 && phone.media!!.remote.isNotEmpty() }
            phone.media!!.onState(MediaState.Connected)
            phone.phase(CallPhase.Connected)
        }
        assertEquals(to.media!!.port, from.media!!.theirs)
        assertEquals(from.media!!.port, to.media!!.theirs)
    }

    private suspend fun until(check: () -> Boolean) = withTimeout(10_000) { while (!check()) delay(20) }

    @Test
    fun callConnectsSwitchesCameraAndEnds() = runBlocking {
        val (alice, bob) = wifiFriends()
        talk(alice, bob)
        assertEquals("Alice" to true, bob.call.value!!.name to bob.call.value!!.incoming)
        assertEquals("offer" to "answer", bob.media!!.remote to alice.media!!.remote)
        assertFalse(alice.call.value!!.remoteCamera)
        bob.calls.setCamera(true)
        alice.call.until { it!!.remoteCamera }
        // The battery runs low: the camera goes off, the voice stays.
        bob.readings.value = phone.copy(batteryPct = 10)
        alice.call.until { !it!!.remoteCamera }
        assertEquals(CallPhase.Connected, bob.call.value!!.phase)

        val media = alice.media!!
        alice.calls.hangUp()
        assertEquals("Call ended", bob.phase(CallPhase.Ended).ended)
        until { media.closed && bob.media!!.closed }
        bob.call.until { it == null }
        talk(bob, alice, video = true)
        assertTrue(alice.call.value!!.camera && alice.call.value!!.remoteCamera)
    }

    @Test
    fun callsAreRefusedForAReason() = runBlocking {
        val (alice, bob) = wifiFriends()
        alice.dial()
        bob.phase(CallPhase.Ringing)
        bob.calls.hangUp()
        assertEquals("Declined", alice.phase(CallPhase.Ended).ended)

        // Saving battery refuses video only.
        bob.readings.value = phone.copy(batteryPct = 10)
        withTimeout(10_000) { bob.repo.device.first { it!!.paused } }
        bob.call.until { it == null }
        alice.dial(video = true)
        alice.call.until { it?.video == true && it.phase == CallPhase.Ended }
        assertTrue(alice.call.value!!.ended!!.contains("saving battery"))
        assertNull(bob.call.value)
        talk(alice, bob)

        // Carol calls Alice, who is talking to Bob.
        val carol = start()
        carol.repo.addContact(alice.repo.contactCode(), "Alice")
        alice.repo.addContact(carol.repo.contactCode(), "Carol")
        connectWifi(carol, alice)
        carol.repo.chats.until { it.single().onWifi }
        carol.dial()
        assertEquals("Alice is on another call", carol.phase(CallPhase.Ended).ended)
        assertEquals("Bob", alice.call.value!!.name)
    }

    @Test
    fun callingEachOtherAtOnceMakesOneCall() = runBlocking {
        val (alice, bob) = wifiFriends()
        repeat(5) {
            alice.dial()
            bob.dial()
            // Either they crossed and connect by themselves, or one was first and the other rings.
            until { listOf(alice, bob).any { it.call.value?.phase in setOf(CallPhase.Connecting, CallPhase.Ringing) } }
            delay(300)
            for (phone in listOf(alice, bob)) if (phone.call.value?.phase == CallPhase.Ringing) phone.calls.answer(false)
            alice.phase(CallPhase.Connecting)
            bob.phase(CallPhase.Connecting)
            assertEquals(alice.call.value!!.id, bob.call.value!!.id)
            until { alice.media!!.theirs == bob.media!!.port && bob.media!!.theirs == alice.media!!.port }
            alice.calls.hangUp()
            bob.phase(CallPhase.Ended)
            for (phone in listOf(alice, bob)) phone.call.until { it == null }
        }
    }

    @Test
    fun callSurvivesAChangeOfLink() = runBlocking {
        val (alice, bob, first) = wifiFriends(Radio.WifiDirect)
        talk(alice, bob)
        val old = alice.media!!.path
        alice.media!!.onState(MediaState.Interrupted)
        alice.phase(CallPhase.Reconnecting)
        first.close()
        connectWifi(bob, alice)
        until { alice.media!!.path !== old && alice.media!!.theirs == bob.media!!.port && bob.media!!.theirs == alice.media!!.port }
        until { bob.media!!.remote == "restart" }
        assertTrue(bob.mesh.isOpen(bob.media!!.path!!))
        alice.media!!.onState(MediaState.Connected)
        val since = bob.call.value!!.connectedAt
        alice.phase(CallPhase.Connected)
        assertEquals("the timer goes on", since, bob.call.value!!.connectedAt)
    }

    /** A phone that lost Wi-Fi is back before the other one notices. */
    @Test
    fun newWifiLinkReplacesADeadOne() = runBlocking {
        val (alice, bob, first) = wifiFriends()
        talk(alice, bob)
        val old = alice.media!!.path!!
        connectWifi(bob, alice)
        until { first.isClosed && alice.media!!.path !== old && bob.media!!.remote == "restart" }
        until { alice.media!!.theirs == bob.media!!.port && bob.media!!.theirs == alice.media!!.port }
        assertFalse(alice.mesh.isOpen(old))
        assertEquals(1 to 1, alice.mesh.linkCount(Radio.Lan) to bob.mesh.linkCount(Radio.Lan))
        assertEquals(CallPhase.Connected, alice.call.value!!.phase)
    }

    @Test
    fun sameNetworkComparesOnlyThePrefix() {
        fun same(a: String, b: String, prefix: Int) = sameNetwork(InetAddress.getByName(a).address, InetAddress.getByName(b).address, prefix)
        assertTrue(same("192.168.1.5", "192.168.1.200", 24))
        assertFalse(same("192.168.1.5", "192.168.49.1", 24))
        assertTrue(same("10.0.130.1", "10.0.255.1", 17))
        assertFalse(same("10.0.130.1", "10.0.1.1", 17))
        assertFalse(same("10.0.0.1", "fe80::1", 8))
    }

    private suspend fun bluetoothFriends(vararg radios: Radio): Pair<Phone, Phone> {
        val (alice, bob) = start() to start()
        befriend(alice, bob)
        connect(alice, bob)
        for (phone in listOf(alice, bob)) {
            phone.mesh.directRadios = { radios.toSet() }
            phone.repo.chats.until { it.single().route == Route.Direct }
        }
        return alice to bob
    }

    /** No router: Bluetooth carries the signals, and both phones bring up a Wi-Fi link for the call. */
    @Test
    fun callOverBluetoothOpensAWifiLink() = runBlocking {
        for (answerFirst in listOf(true, false)) {
            val (alice, bob) = bluetoothFriends(Radio.WifiDirect)
            alice.dial()
            val asked = bob.call.until { it?.direct != null }!!.direct!!
            assertEquals(asked.copy(owner = true), alice.call.value!!.direct)
            assertEquals(Radio.WifiDirect to false, asked.radio to asked.owner)
            assertEquals("Ringing…\nConnecting over Wi-Fi Direct…", alice.call.value!!.status)
            if (answerFirst) {
                bob.calls.answer(false)
                for (phone in listOf(alice, bob)) assertEquals("Connecting over Wi-Fi Direct…", phone.phase(CallPhase.Connecting).status)
            }
            connectWifi(bob, alice, Radio.WifiDirect)
            for (phone in listOf(alice, bob)) phone.call.until { it!!.linked }
            if (!answerFirst) bob.calls.answer(false)
            for (phone in listOf(alice, bob)) phone.phase(CallPhase.Connecting)
            until { alice.media!!.theirs == bob.media?.port && bob.media!!.theirs == alice.media!!.port }
            for (phone in listOf(alice, bob)) {
                phone.media!!.onState(MediaState.Connected)
                phone.phase(CallPhase.Connected)
            }
            bob.calls.hangUp()
            // Without a call there is nothing left that asks for the link.
            for (phone in listOf(alice, bob)) phone.call.until { it == null }
        }
    }

    @Test
    fun friendsNearbyLearnAboutMeshWifi() = runBlocking<Unit> {
        val (alice, bob) = bluetoothFriends()
        val carol = start()
        connect(alice, carol)
        alice.repo.neighbours.until { it.size == 2 }
        val offer = WifiOffer("AndroidShare_1234", "only-for-friends")
        alice.mesh.ownWifi = offer
        val id = bob.repo.chats.value.single().peerId!!
        bob.mesh.wifiOffers.until { it == mapOf(id to offer) }
        alice.mesh.ownWifi = null
        bob.mesh.wifiOffers.until { it.isEmpty() }

        // Somebody who comes later is told too, and forgets it after leaving.
        alice.mesh.ownWifi = offer
        val late = start()
        late.repo.addContact(alice.repo.contactCode(), "Alice")
        alice.repo.addContact(late.repo.contactCode(), "Late")
        val pipe = connect(late, alice)
        late.mesh.wifiOffers.until { it.values.singleOrNull() == offer }
        pipe.close()
        late.mesh.wifiOffers.until { it.isEmpty() }
        assertTrue("a stranger must not get the password", carol.mesh.wifiOffers.value.isEmpty())
    }

    @Test
    fun callWithoutACommonRadioSuggestsAVoiceNote() = runBlocking {
        val (alice, bob) = bluetoothFriends(Radio.WifiDirect)
        bob.mesh.directRadios = { setOf(Radio.WifiAware) }
        alice.dial()
        for (phone in listOf(alice, bob)) assertEquals("Direct call failed — send a voice note instead", phone.phase(CallPhase.Ended).ended)
        // Declining works over Bluetooth too.
        bob.mesh.directRadios = { setOf(Radio.WifiDirect) }
        for (phone in listOf(alice, bob)) phone.call.until { it == null }
        alice.dial()
        bob.call.until { it?.direct != null }
        bob.calls.hangUp()
        assertEquals("Declined", alice.phase(CallPhase.Ended).ended)
    }

    @Test
    fun bridgeCarriesMediaBothWaysAndDropsStrangers() {
        val home = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))
        val path = CallPath(null, home, home)
        fun DatagramSocket.text(): String {
            val packet = DatagramPacket(ByteArray(100), 100)
            receive(packet)
            return String(packet.data, 0, packet.length)
        }
        fun DatagramSocket.send(text: String, port: Int) = send(DatagramPacket(text.toByteArray(), text.length, home, port))
        val (rtcA, rtcB, stranger) = List(3) { DatagramSocket(0, home).apply { soTimeout = 5_000 } }
        MediaBridge().use { a ->
            MediaBridge().use { b ->
                a.webRtcPort = rtcA.localPort
                b.webRtcPort = rtcB.localPort
                fun link() {
                    val (portA, portB) = a.open(path) to b.open(path)
                    a.setPeerPort(portB)
                    b.setPeerPort(portA)
                    stranger.send("x", portA)
                    stranger.send("x", a.port)
                }
                repeat(2) { // the second time after a change of link
                    link()
                    rtcA.send("hello $it", a.port)
                    assertEquals("hello $it", rtcB.text())
                    rtcB.send("hi $it", b.port)
                    assertEquals("hi $it", rtcA.text())
                }
            }
        }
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
            Chat(id, id, Route.Direct, 0, listOf(Message("$id-1", false, text, at)), null, false)
        val chats = listOf(chat("ravi", "Signal is weak", 1), chat("meera", "The clinic opens at nine", 2))
        assertEquals(listOf("ravi"), searchChats(chats, " RAVI ").map { it.id })
        assertEquals(listOf("meera"), searchChats(chats, "clinic").map { it.id })
        assertTrue(searchChats(chats, "zzz").isEmpty())
        assertEquals(listOf("meera", "ravi"), searchChats(chats, "").map { it.id })
    }

    @Test
    fun fileTravelsAndCanBeOpenedAndDeleted() = runBlocking {
        val (a, b, _) = wifiFriends()
        val content = ByteArray(500_000) { (it * 7).toByte() }
        a.repo.sendFile(a.repo.chats.value.single().id, "plan.pdf", content)
        a.repo.chats.until { it.single().messages.singleOrNull()?.delivery == Delivery.DELIVERED }
        val got = b.repo.chats.until { it.single().messages.singleOrNull()?.file?.state == FileState.READY }.single().messages.single()
        assertEquals("plan.pdf", got.file!!.name)
        assertTrue(content.contentEquals(b.repo.fileContent(got.id)))
        b.repo.removeFile(got.id)
        assertEquals(FileState.REMOVED, b.repo.chats.value.single().messages.single().file!!.state)
        assertThrows(CoreException::class.java) { runBlocking { b.repo.fileContent(got.id) } }
        Unit
    }

    @Test
    fun filesResumeAtOnceWhenEitherPhoneStopsSavingPower() = runBlocking {
        for (senderSaves in listOf(true, false)) {
            val (a, b, _) = wifiFriends()
            val weak = if (senderSaves) a else b
            weak.readings.value = phone.copy(batteryPct = 12)
            weak.repo.device.until { it!!.paused }
            val chat = a.repo.chats.value.single().id
            a.repo.sendFile(chat, "x.bin", ByteArray(300_000))
            a.repo.send(chat, "text goes first")
            b.repo.chats.until { chats -> chats.single().messages.any { it.text == "text goes first" } }
            delay(300)
            assertFalse(b.repo.chats.value.single().messages.any { it.file?.state == FileState.READY })
            weak.readings.value = phone
            // Well before the links look again by themselves, after 30 s.
            b.repo.chats.until { chats -> chats.single().messages.any { it.file?.state == FileState.READY } }
        }
    }

    @Test
    fun reactionsRepliesAndProfilesReachAFriend() = runBlocking<Unit> {
        val (alice, bob) = start() to start()
        val chat = befriend(alice, bob)
        connect(alice, bob)
        alice.repo.send(chat, "question")
        val question = bob.repo.chats.until { it.single().messages.isNotEmpty() }.single().messages.single()
        bob.repo.react(question.id, "👍")
        bob.repo.send(bob.repo.chats.value.single().id, "answer", question.id)
        val seen = alice.repo.chats.until { c -> c.single().messages.let { it.size == 2 && it[0].theirReaction != null && it[1].replyTo != null } }.single()
        assertEquals("👍" to question.id, seen.messages[0].theirReaction to seen.messages[1].replyTo)

        // 1 x 1 pixel, lossless: enough for the checks of the core.
        val avatar = "RIFF\u0000\u0000\u0000\u0000WEBPVP8L\u0005\u0000\u0000\u0000\u002f\u0000\u0000\u0000\u0000".toByteArray()
        bob.repo.setProfile(ProfileRecord("Bob B.", "On the hill", avatar))
        val friend = alice.repo.chats.until { it.single().avatarId != null }.single()
        assertEquals("On the hill", friend.about)
        assertArrayEquals(avatar, alice.repo.avatar(friend.peerId!!))

        alice.repo.star(question.id, true)
        alice.repo.pin(chat, question.id)
        alice.repo.setKeepHours(chat, 24)
        assertEquals(question.id, alice.repo.starred().single().message.id)
        val own = alice.repo.chats.value.single()
        assertEquals(question.id to 24, own.pinned!!.id to own.keepHours)
    }

    @Test
    fun ticksTypingAndPresenceAreLive() = runBlocking<Unit> {
        val (alice, bob) = start() to start()
        bob.repo.setOnScreen(true)
        val toBob = befriend(alice, bob)
        connect(alice, bob)
        alice.repo.chats.until { it.single().online }
        alice.repo.send(toBob, "hi")
        val toAlice = bob.repo.chats.until { it.single().messages.isNotEmpty() }.single().id
        assertFalse(alice.repo.chats.until { it.single().messages.single().delivery == Delivery.DELIVERED }.single().messages.single().read)
        bob.repo.setTyping(toAlice)
        alice.repo.chats.until { it.single().typing }
        bob.repo.markRead(toAlice)
        alice.repo.chats.until { it.single().messages.single().read }
        bob.repo.setTyping(null)
        alice.repo.chats.until { !it.single().typing }

        // Hidden on either side.
        alice.repo.setPrivacy(alice.repo.privacy.value!!.copy(presence = false))
        alice.repo.chats.until { !it.single().online && it.single().lastSeen == null }
        alice.repo.setPrivacy(alice.repo.privacy.value!!.copy(presence = true))
        alice.repo.chats.until { it.single().online && it.single().lastSeen != null }
        bob.repo.setPrivacy(bob.repo.privacy.value!!.copy(presence = false))
        alice.repo.chats.until { !it.single().online && it.single().lastSeen == null }
    }

    @Test
    fun stickersArriveWhileSavingPowerAndCanBeKept() = runBlocking {
        val (alice, bob) = start() to start()
        val chat = befriend(alice, bob)
        connect(alice, bob)
        listOf(alice, bob).forEach { it.readings.value = phone.copy(batteryPct = 10) }
        // A still WebP with one chunk inside is enough for the container.
        val still = "RIFF\u0000\u0000\u0000\u0000WEBPVP8 \u0003\u0000\u0000\u0000abc\u0000".toByteArray()
        val gif = animatedWebp(listOf(still to 80, still to 120), 320, 200)
        assertEquals(gif.size - 8, java.nio.ByteBuffer.wrap(gif, 4, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).int)
        assertTrue(isSafeSticker(gif))
        assertFalse(isSafeSticker(animatedWebp(listOf(still to 80), 4_000, 200)))

        alice.repo.sendSticker(chat, gif, true)
        val got = bob.repo.chats.until { it.single().messages.firstOrNull()?.file?.state == FileState.READY }.single().messages.single()
        assertEquals(Media.GIF, got.file!!.media)
        assertArrayEquals(gif, bob.repo.fileContent(got.id))
        bob.repo.saveSticker(bob.repo.fileContent(got.id), gif = true, custom = false)
        assertEquals(bob.repo.stickers().single(), bob.repo.keptSticker(gif))
        assertArrayEquals(gif, bob.repo.stickerContent(bob.repo.stickers().single().id))
    }

    @Test
    fun voiceNoteArrivesWhileBothPhonesSavePower() = runBlocking {
        val (a, b, _) = wifiFriends()
        for (one in listOf(a, b)) one.readings.value = phone.copy(batteryPct = 12)
        for (one in listOf(a, b)) one.repo.device.until { it!!.paused }
        val sound = ByteArray(60_000) { (it * 3).toByte() }
        a.repo.sendVoice(a.repo.chats.value.single().id, 20_000, sound)
        val got = b.repo.chats.until { it.single().messages.singleOrNull()?.file?.state == FileState.READY }.single().messages.single()
        assertEquals(20_000u, got.file!!.voiceMs)
        assertTrue(sound.contentEquals(b.repo.fileContent(got.id)))
        assertTrue(sound.contentEquals(a.repo.fileContent(a.repo.chats.value.single().messages.single().id)))
    }

    @Test
    fun photosKeepTheirShape() {
        assertEquals(1280 to 960, photoSize(4000, 3000))
        assertEquals(720 to 1280, photoSize(2160, 3840))
        assertEquals(800 to 600, photoSize(800, 600))
        assertEquals(1280 to 1, photoSize(100_000, 10))
    }

    /** What a camera would see: grey on grey, in rows longer than the picture. */
    /** The reader misses about 1 in 80 pictures. The camera takes many, this takes two. */
    private fun photo(text: String, scale: Int, turned: Boolean) = onePhoto(text, scale, turned) ?: onePhoto(text, scale + 1, turned)

    private fun onePhoto(text: String, scale: Int, turned: Boolean): String? {
        val code = qrSquares(text)
        val (side, stride) = code.width * scale to code.width * scale + 13
        val luma = ByteArray(stride * side) { at ->
            val (x, y) = (at % stride).coerceAtMost(side - 1) / scale to at / stride / scale
            (if (if (turned) code[y, code.width - 1 - x] else code[x, y]) 60 else 190).toByte()
        }
        return decodeQr(luma, stride, side, side)
    }

    @Test
    fun contactCodeSurvivesTheWayThroughAQrCode() = runBlocking {
        val code = start().repo.contactCode()
        for (turned in listOf(false, true)) {
            val read = photo(code, 4, turned)
            assertEquals(code, read)
            assertTrue(isContactCode(read!!))
        }
        assertFalse(isContactCode(photo("https://example.com", 4, false)!!))
        assertEquals(null, decodeQr(ByteArray(640 * 480), 640, 640, 480))
    }

    @Test
    fun invitationsWorkAsLinkAsTextAndAsPicture() = runBlocking {
        val code = start().repo.contactCode()
        val link = inviteLink(code)
        assertEquals(link, photo(link, 4, true))
        val query = "nexus://add?code=${code.replace(":", "%3A")}"
        for (good in listOf(code, link, query, invitation(code), " $code\n", code.uppercase())) assertEquals(code, contactCodeIn(good))
        for (bad in listOf("", "nexus:", link.dropLast(1), "${link}0", link.dropLast(2) + "zz", "https://example.com")) assertNull(bad, contactCodeIn(bad))
        // The right length, but not a real key.
        assertNull(contactCodeIn("nexus:" + "ab".repeat(128)))
    }

    @Test
    fun strangersAskAndBecomeFriends() = runBlocking {
        val (alice, bob) = start() to start()
        alice.repo.setOwnName("Alice")
        connect(alice, bob)
        val seen = bob.repo.mesh.until { it!!.strangers.singleOrNull()?.name == "Alice" }!!.strangers.single()
        assertNull(seen.request)
        val bobId = alice.repo.mesh.until { it!!.strangers.isNotEmpty() }!!.strangers.single().link.peerId
        alice.repo.requestFriend(bobId)
        val asked = bob.repo.chats.until { it.isNotEmpty() }.single()
        assertTrue(asked.request && searchChats(listOf(asked), "").isEmpty())
        assertEquals(FriendRequest.SENT, alice.repo.mesh.value!!.strangers.single().request)
        bob.repo.requestFriend(asked.peerId!!)
        val chat = alice.repo.chats.until { it.isNotEmpty() }.single()
        alice.repo.send(chat.id, "hi")
        bob.repo.chats.until { !it.single().request && it.single().messages.size == 1 }
        Unit
    }

    /** Answers every connection with what it got, twice. */
    private fun echo() = ServerSocket(0, 8, InetAddress.getLoopbackAddress()).also { server ->
        thread(isDaemon = true) {
            while (true) {
                val socket = server.accept()
                thread(isDaemon = true) {
                    socket.use {
                        val input = it.getInputStream()
                        val buffer = ByteArray(8_192)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            repeat(2) { _ -> it.getOutputStream().write(buffer, 0, count) }
                        }
                    }
                }
            }
        }
    }

    private fun ask(request: String): Pair<Socket, String> {
        val socket = Socket(InetAddress.getByName("127.0.0.1"), PROXY_PORT)
        socket.soTimeout = 10_000
        socket.getOutputStream().write("$request\r\n\r\n".toByteArray())
        val answer = StringBuilder()
        while (!answer.endsWith("\r\n\r\n")) answer.append(socket.getInputStream().read().also { check(it >= 0) }.toChar())
        return socket to answer.lines().first()
    }

    @Test
    fun aFriendsPhoneCarriesConnectionsToTheInternet() = runBlocking<Unit> {
        val (alice, bob) = start() to start()
        val server = echo()
        val online = MutableStateFlow(true)
        val asked = CopyOnWriteArrayList<String>()
        fun gateway(phone: Phone) = Gateway(scope, phone.repo, phone.mesh, online, MutableStateFlow(false)) { host, port ->
            asked += "$host:$port"
            Socket(server.inetAddress, server.localPort)
        }
        val (client, sharer) = gateway(alice) to gateway(bob)
        connect(alice, bob)
        assertNull(client.use(true))
        try {
            val connect = "CONNECT example.org:443 HTTP/1.1\r\nHost: example.org"
            assertEquals("HTTP/1.1 503 No gateway in reach", ask(connect).second)
            sharer.sharing.value = true
            alice.repo.mesh.until { it!!.gateway != null }
            assertFalse("a stranger", alice.repo.mesh.value!!.gateway!!.usable)
            befriend(alice, bob)
            alice.repo.mesh.until { it!!.gateway?.usable == true }

            assertEquals("HTTP/1.1 403 Only HTTPS", ask("GET http://example.org/ HTTP/1.1").second)
            assertEquals("HTTP/1.1 403 Only HTTPS", ask("CONNECT example.org:22 HTTP/1.1").second)
            val (socket, answer) = ask(connect)
            assertEquals("HTTP/1.1 200 Connected", answer)
            val sent = ByteArray(40_000) { it.toByte() }
            val writer = thread { socket.getOutputStream().write(sent) }
            val received = ByteArray(80_000)
            DataInputStream(socket.getInputStream()).readFully(received)
            writer.join()
            assertEquals(sent.sumOf { it.toLong() } * 2, received.sumOf { it.toLong() })
            assertEquals(listOf("example.org:443"), asked)
            sharer.state.until { it.users == 1 && it.bytesToday == 120_000L }

            // Stopping ends what is running, and is told at once.
            sharer.sharing.value = false
            assertEquals(-1, socket.getInputStream().read())
            sharer.state.until { it.users == 0 }
            alice.repo.mesh.until { it!!.gateway == null }
            assertEquals("HTTP/1.1 503 No gateway in reach", ask(connect).second)

            // Saving power pauses it.
            sharer.sharing.value = true
            alice.repo.mesh.until { it!!.gateway != null }
            bob.readings.value = phone.copy(batteryPct = 10)
            alice.repo.mesh.until { it!!.gateway == null }
            bob.readings.value = phone
            alice.repo.mesh.until { it!!.gateway != null }
        } finally {
            client.use(false)
            server.close()
        }
    }

    /** Stands in for the public DHT. */
    private class FakeDht : Dht {
        val items = ConcurrentHashMap<String, ByteArray>()
        val seen = CopyOnWriteArrayList<ByteArray>()

        override fun perform(request: ByteArray): ByteArray? {
            seen += request
            val rest = request.drop(1).toByteArray()
            when (request[0].toInt()) {
                2 -> items[rest.copyOf(32).toHexString()] = rest.copyOfRange(32, rest.size)
                3 -> items[MessageDigest.getInstance("SHA-1").digest("${rest.size}:".toByteArray() + rest).toHexString()] = rest
                else -> return items[rest.toHexString()] ?: ByteArray(0)
            }
            return ByteArray(0)
        }

        override fun close() = Unit
    }

    @Test
    fun offlinePhonesReachEachOtherThroughTwoGateways() = runBlocking<Unit> {
        val (alice, bob, aliceGate, bobGate) = List(4) { start() }
        val dht = FakeDht()
        val (none, yes) = MutableStateFlow(false) to MutableStateFlow(true)
        fun gateway(phone: Phone, shares: Boolean) =
            Gateway(scope, phone.repo, phone.mesh, if (shares) yes else none, MutableStateFlow(shares), { dht }) { _, _ -> throw IOException("no web here") }
        gateway(aliceGate, true)
        gateway(bobGate, true)
        val relays = listOf(alice, bob).map {
            WorldRelay(scope, it.repo, gateway(it, false), none, MutableStateFlow(true), yes, 300.milliseconds) { error("has no internet of its own") }
        }
        fun texts(phone: Phone) = phone.repo.chats.value.flatMap { it.messages }.map { it.text }
        suspend fun Phone.say(to: String, text: String) = repo.send(repo.chats.value.single { it.name == to }.id, text)

        for ((phone, gate) in listOf(alice to aliceGate, bob to bobGate)) {
            befriend(phone, gate)
            connect(phone, gate)
        }
        alice.repo.addContact(bob.repo.contactCode(), "Far Bob")
        bob.repo.addContact(alice.repo.contactCode(), "Far Alice")
        relays.forEach { relay -> relay.state.until { it == RelayState.Friend } }

        for (n in 1..3) alice.say("Far Bob", "secret $n")
        alice.repo.chats.until { chats -> chats.single { it.name == "Far Bob" }.route == Route.Internet }
        bob.say("Far Alice", "secret answer") // also makes Bob look at once
        withTimeout(60_000) {
            while (texts(bob).size < 4 || texts(alice).size < 4) {
                delay(500)
                alice.repo.written.update { it + 1 }
                bob.repo.written.update { it + 1 }
            }
            // The confirmations travel back the same way.
            while (alice.repo.chats.value.single { it.name == "Far Bob" }.messages.any { it.mine && it.delivery != Delivery.DELIVERED }) {
                delay(500)
                listOf(alice, bob).forEach { phone -> phone.repo.written.update { it + 1 } }
            }
        }

        // Neither the gateways nor the DHT could read or attribute anything.
        assertTrue(texts(aliceGate).isEmpty() && texts(bobGate).isEmpty())
        val ids = listOf(alice, bob).map { phone -> phone.repo.contactCode().substringAfter(':').take(64) }
        for (request in dht.seen) {
            assertFalse(request.decodeToString().contains("secret"))
            assertTrue(ids.none { it in request.toHexString() })
        }

        // Back in range: the mesh takes over, and nothing arrives twice.
        connect(alice, bob)
        alice.repo.chats.until { chats -> chats.single { it.name == "Far Bob" }.route == Route.Direct }
        alice.say("Far Bob", "near again")
        bob.repo.chats.until { "near again" in texts(bob) }
        assertEquals(listOf("near again", "secret 1", "secret 2", "secret 3", "secret answer"), texts(bob).sorted())
        assertEquals(5, texts(alice).size)
    }

    /** The core tests what the other side learns. */
    @Test
    fun aLinkFromOutsideWaitsForTheUser() = runBlocking<Unit> {
        val (alice, bob) = start() to start()
        bob.repo.addContact(alice.repo.contactCode(), "Alice")
        val chat = alice.repo.addInvited(bob.repo.contactCode(), "Bob", confirmed = false)
        connect(alice, bob)
        alice.repo.mesh.until { it?.strangers?.singleOrNull()?.request == FriendRequest.INVITED }
        val waiting = alice.repo.chats.value.single()
        assertTrue(waiting.pending && !waiting.request && !waiting.online)
        assertTrue(runCatching { alice.repo.send(chat, "too early") }.isFailure)
        alice.repo.requestFriend(waiting.peerId!!)
        alice.repo.send(chat, "hello")
        assertFalse(alice.repo.chats.value.single().pending)
        bob.repo.chats.until { it.single().messages.singleOrNull()?.text == "hello" }
    }

    /** Nobody closes anything: the packets just stop arriving, as when somebody walks away from the Wi-Fi. */
    @Test
    fun theInternetTakesOverSecondsAfterAWifiLinkGoesSilent() = runBlocking<Unit> {
        val (alice, bob) = start() to start()
        val chat = befriend(alice, bob)
        val dht = FakeDht()
        val yes = MutableStateFlow(true)
        for (phone in listOf(alice, bob)) {
            phone.repo.setOnScreen(true)
            val gateway = Gateway(scope, phone.repo, phone.mesh, yes, MutableStateFlow(false)) { _, _ -> throw IOException("no web here") }
            WorldRelay(scope, phone.repo, gateway, yes, MutableStateFlow(true), yes) { dht }
        }
        var gone = false
        fun wire() = (Channel<ByteArray>(8) to Channel<ByteArray>(8)).also { (from, to) -> scope.launch { for (packet in from) if (!gone) to.send(packet) } }
        val (there, back) = wire() to wire()
        scope.launch { alice.mesh.serve(TestPipe(Radio.Lan, true, back.second, there.first)) }
        scope.launch { bob.mesh.serve(TestPipe(Radio.Lan, false, there.second, back.first)) }
        alice.repo.chats.until { it.single().onWifi }
        delay(5.seconds)
        assertEquals("a quiet link stays", Route.Direct, alice.repo.chats.value.single().route)

        gone = true
        alice.repo.send(chat, "on my way out")
        alice.repo.chats.until { it.single().route == Route.Switching }
        alice.repo.chats.until { it.single().route == Route.Internet }
        withTimeout(25_000) { bob.repo.chats.first { it.single().messages.isNotEmpty() } }
        withTimeout(25_000) { alice.repo.chats.first { it.single().messages.single().delivery == Delivery.DELIVERED } }
    }

    @Test
    fun theHeaderSaysHowMessagesTravel() {
        fun label(route: Route, relay: RelayState = RelayState.Own, wifi: Boolean = false, failing: Boolean = false) = transportLabel(route, wifi, relay, failing)
        assertEquals("Mesh · BT", label(Route.Direct))
        assertEquals("Mesh · Wi-Fi", label(Route.Direct, wifi = true))
        assertEquals("Switching to Internet…", label(Route.Switching))
        assertEquals("Internet Relay (DHT)", label(Route.Internet))
        assertEquals("Via Friend's Gateway", label(Route.Internet, RelayState.Friend))
        assertEquals("Waiting for Internet", label(Route.Internet, failing = true))
        assertEquals("Waiting for Internet", label(Route.Queued, RelayState.NoInternet))
        assertEquals("DHT Off", label(Route.Queued, RelayState.Off))
    }

    @Test
    fun invitationsCarryTheNameAndAddTheFriendAtOnce() = runBlocking<Unit> {
        val (alice, bob) = start() to start()
        for (name in listOf("Deepthan", "दीप & तन 👋", "A+B #1?")) {
            val code = bob.repo.contactCode()
            val link = inviteLink(code, name)
            assertEquals(ContactDraft(name, code), inviteIn(link))
            assertEquals(ContactDraft(name, code), inviteIn(photo(invitation(link), 4, true)!!))
        }
        val code = bob.repo.contactCode()
        assertEquals("", inviteIn(inviteLink(code))!!.name)
        assertEquals("", inviteIn("nexus://add?code=$code&name=%")!!.name)
        assertEquals("👋".repeat(32), inviteIn(inviteLink(code, "\u202e" + "👋".repeat(40)))!!.name)

        bob.repo.setOwnName("Deepthan")
        alice.repo.setOwnName("Ann")
        val chat = alice.repo.addInvited(code, "Deepthan", confirmed = true)
        assertEquals(chat to "Deepthan", alice.repo.chats.value.single().let { it.id to it.name })
        assertEquals(chat, alice.repo.addInvited(code, "Eve", confirmed = true))
        connect(alice, bob)
        val request = bob.repo.chats.until { it.isNotEmpty() }.single()
        assertEquals("Ann is requesting", requestTitle(listOf(request.name)))
        bob.repo.requestFriend(request.peerId!!)
        bob.repo.renameFriend(request.peerId, "Annie")
        assertEquals("Annie", bob.repo.chats.value.single().name)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun wifiSleepsInTheBackgroundUnlessItIsNeeded() = runTest {
        val visible = MutableStateFlow(true)
        val neighbours = MutableStateFlow(listOf(Neighbour("a", listOf(Radio.WifiAware, Radio.Ble), null, emptySet())))
        val radios = MutableStateFlow(mapOf(Radio.Ble to RadioState.Searching))
        val transfers = MutableStateFlow(0)
        var on = false
        backgroundScope.launch {
            wifiNeeded(visible, flowOf(null), neighbours, radios, transfers) { testScheduler.currentTime }.collect { on = it }
        }
        advanceTimeBy(5.minutes)
        assertTrue("the app is open", on)
        visible.value = false
        advanceTimeBy(1.minutes)
        transfers.value++
        advanceTimeBy(90.seconds)
        assertTrue("a transfer keeps it", on)
        advanceTimeBy(1.minutes)
        assertFalse("idle", on)
        // 8.5 minutes have passed. It looks around from 15 to 18.
        advanceTimeBy(7.minutes)
        assertTrue(on)
        advanceTimeBy(3.minutes)
        assertFalse(on)
        transfers.value++
        runCurrent()
        assertTrue("a file arrives over Bluetooth", on)
        advanceTimeBy(150.seconds)
        assertFalse(on)
        // Nobody is cut off.
        neighbours.value = listOf(Neighbour("a", listOf(Radio.WifiAware), null, emptySet()))
        advanceTimeBy(30.minutes)
        assertTrue(on)
        neighbours.value = emptyList()
        radios.value = mapOf(Radio.Ble to RadioState.Unavailable)
        advanceTimeBy(30.minutes)
        assertTrue("no Bluetooth", on)
    }

    @Test
    fun aGatewayStopsAtTheDailyLimit() = runBlocking<Unit> {
        val (alice, bob) = start() to start()
        val server = echo()
        befriend(alice, bob)
        fun gateway(phone: Phone, on: Boolean) = Gateway(scope, phone.repo, phone.mesh, MutableStateFlow(on), MutableStateFlow(on)) { _, _ -> Socket(server.inetAddress, server.localPort) }
        val (client, _) = gateway(alice, false) to gateway(bob, true)
        connect(alice, bob)
        alice.repo.mesh.until { it!!.gateway?.usable == true }
        // Saved earlier today, as before a restart.
        val aliceId = bob.repo.mesh.until { it!!.contacts.single().link != null }!!.contacts.single().link!!.peerId
        bob.repo.addGatewayUse(aliceId, LocalDate.now().toEpochDay(), GATEWAY_BYTES_PER_DAY.toInt() - 1_000)
        assertNull(client.use(true))
        try {
            val (socket, answer) = ask("CONNECT example.org:443 HTTP/1.1")
            assertEquals("HTTP/1.1 200 Connected", answer)
            socket.getOutputStream().write(ByteArray(2_000))
            assertEquals(-1, socket.getInputStream().read())
        } finally {
            client.use(false)
            server.close()
        }
    }

    @Test
    fun aGatewayReachesOnlyThePublicInternet() {
        for (bad in listOf(
            "0.0.0.0", "10.1.2.3", "100.64.0.1", "127.0.0.1", "169.254.169.254", "172.16.0.1", "172.31.0.1", "192.168.1.1", "192.0.2.1",
            "198.18.0.1", "224.0.0.1", "255.255.255.255", "::", "::1", "fe80::1", "fd00::1", "ff02::1", "64:ff9b::192.168.1.1", "2002:c0a8:0101::1", "2001::1",
        )) assertFalse(bad, isPublic(InetAddress.getByName(bad)))
        for (good in listOf("1.1.1.1", "100.128.0.1", "172.32.0.1", "192.169.0.1", "2606:4700::1111", "2001:4860::8888", "64:ff9b::1.1.1.1")) {
            assertTrue(good, isPublic(InetAddress.getByName(good)))
        }
        assertEquals("a.example.org" to 443, parseTarget("a.example.org:443"))
        for (bad in listOf("", ":443", "a.org", "a.org:80", "a.org:4430", "a b.org:443", "[::1]:443", "a@b:443", "-a.org:443")) assertNull(bad, parseTarget(bad))
    }

    @Test
    fun whatsAppLinksAreEncoded() {
        assertEquals("https://wa.me/?text=a%20%26%20b%2B%0A%E0%A4%A8", whatsAppLink("a & b+\nन"))
    }

    @Test
    fun smsIsOfferedOnlyForStuckText() {
        val minute = 60_000L
        fun message(delivery: Delivery, mine: Boolean = true) = Message("1", mine, "hi", 0, delivery)
        assertFalse(isStuck(message(Delivery.QUEUED), minute))
        assertTrue(isStuck(message(Delivery.QUEUED), 3 * minute))
        assertTrue(isStuck(message(Delivery.FAILED), 0))
        assertFalse(isStuck(message(Delivery.SENT), minute))
        assertTrue(isStuck(message(Delivery.SENT), 3 * minute))
        assertFalse(isStuck(message(Delivery.DELIVERED), 3 * minute))
        assertFalse(isStuck(message(Delivery.DELIVERED, mine = false), 3 * minute))
    }

    @Test
    fun wifiQrEscapesSpecialCharacters() =
        assertEquals("""WIFI:T:WPA;S:a\;b;P:c\:\\\"d;;""", wifiQr("a;b", "c:\\\"d"))

    /** Sends raw bytes and returns the whole answer. */
    private fun http(port: Int, request: String, body: ByteArray = ByteArray(0)): String =
        Socket(InetAddress.getLoopbackAddress(), port).use {
            it.soTimeout = 5_000
            it.getOutputStream().write(request.toByteArray() + body)
            it.getInputStream().readBytes().decodeToString()
        }

    @Test
    fun guestPageServesChatAndApkButNothingElse() = runBlocking {
        val apk = temp.newFile().apply { writeBytes(ByteArray(300_000) { 'x'.code.toByte() }) }
        val room = GuestRoom()
        val socket = ServerSocket(0, 8, InetAddress.getLoopbackAddress())
        val job = scope.launch(Dispatchers.IO) { ShareServer(room, "<p>page</p>", apk).serve(socket) { true } }
        fun get(path: String) = http(socket.localPort, "GET $path HTTP/1.1\r\nHost: x\r\n\r\n")
        fun post(name: String, body: ByteArray) =
            http(socket.localPort, "POST /${room.code}/messages?name=$name HTTP/1.1\r\nContent-Length: ${body.size}\r\n\r\n", body)

        val page = get("/${room.code}")
        assertTrue(page.startsWith("HTTP/1.1 200") && page.endsWith("<p>page</p>"))
        assertTrue(post("Zo%C3%AB", "नमस्ते \"<b>\"\n".toByteArray()).startsWith("HTTP/1.1 204"))
        room.post("Host", "hello", host = true)
        val first = room.messages.value.first()
        assertEquals("Zoë" to "नमस्ते \"<b>\"", first.name to first.text)
        assertTrue(get("/${room.code}/messages?after=0").endsWith("""[{"id":1,"name":"Zoë","text":"नमस्ते \u0022<b>\u0022","host":false},{"id":2,"name":"Host","text":"hello","host":true}]"""))
        assertTrue(get("/${room.code}/messages?after=2").endsWith("\r\n\r\n[]"))
        val (head, file) = get("/${room.code}/nexus.apk").split("\r\n\r\n")
        assertEquals(300_000, file.length)
        for (header in listOf("Content-Type: application/vnd.android.package-archive", "Content-Length: 300000", "Content-Disposition: attachment; filename=\"nexus.apk\"")) {
            assertTrue(header, header in head.lines())
        }

        // Without the code there is nothing, and bad requests do no harm.
        for (path in listOf("/", "/messages", "/nexus.apk", "/${room.code}/../private.db", "/${room.code}/private.db")) {
            assertTrue(path, get(path).startsWith("HTTP/1.1 404"))
        }
        assertTrue(post("x", ByteArray(0)).startsWith("HTTP/1.1 400"))
        for (bad in listOf("nonsense\r\n\r\n", "GET /?a=%zz HTTP/1.1\r\n\r\n", "POST / HTTP/1.1\r\nContent-Length: 99999\r\n\r\n", "POST / HTTP/1.1\r\nContent-Length: -1\r\n\r\n")) {
            assertTrue(bad, http(socket.localPort, bad).startsWith("HTTP/1.1 400"))
        }
        assertEquals(2, room.messages.value.size)

        // An open connection must not keep the server alive.
        val idle = Socket(InetAddress.getLoopbackAddress(), socket.localPort)
        delay(100)
        withTimeout(5_000) { job.cancelAndJoin() }
        assertTrue(socket.isClosed)
        assertEquals(-1, idle.getInputStream().read())
    }

    @Test
    fun guestPageRefusesOtherNetworks() = runBlocking {
        val room = GuestRoom()
        val socket = ServerSocket(0, 8, InetAddress.getLoopbackAddress())
        scope.launch(Dispatchers.IO) { ShareServer(room, "page", null).serve(socket) { false } }
        val answer = try {
            http(socket.localPort, "GET /${room.code} HTTP/1.1\r\n\r\n")
        } catch (_: java.io.IOException) {
            ""
        }
        assertEquals("", answer)
    }
}
