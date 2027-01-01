package org.nexus.app.mesh

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.ParcelUuid
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.nexus.app.core.Radio
import org.nexus.app.core.RadioState
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val SERVICE = UUID.fromString("6e657875-7300-4d65-8a1c-5b0f1e2d3c01")
private val PACKETS = UUID.fromString("6e657875-7300-4d65-8a1c-5b0f1e2d3c02")

/** The connecting phone measures the signal and writes it here, because the other one cannot. */
private val SIGNAL = UUID.fromString("6e657875-7300-4d65-8a1c-5b0f1e2d3c03")
private val SIGNAL_INTERVAL = 1.minutes

/** Fixed by the Bluetooth standard: the switch for notifications. */
private val NOTIFY_SWITCH = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

private val SETUP_TIMEOUT = 20.seconds

/** A fixed token would let others follow this phone around. */
private val TOKEN_LIFETIME = 15.minutes

/** Android quietly weakens scans that run longer than 30 minutes. */
private val SCAN_ROUND = 10.minutes
private val SAVING_SCAN = 10.seconds
private val SAVING_PAUSE = 50.seconds
private const val DEFAULT_MTU = 23
private const val MAX_TRACKED = 500

/**
 * Finds devices and links them over Bluetooth LE. Every phone advertises a random token and scans;
 * of two phones, the one with the lower token connects, so they do not connect twice.
 */
@SuppressLint("MissingPermission") // MeshService starts this only with the permissions granted.
class BleRadio(
    private val context: Context,
    private val mesh: Mesh,
    private val saving: Flow<Boolean>,
    /** Whether the app is open. */
    private val visible: Flow<Boolean>,
) {
    private val manager = context.getSystemService(BluetoothManager::class.java)
    private val adapter: BluetoothAdapter? = manager?.adapter

    /** Null while not advertising: then nobody can find us, so we always connect. */
    @Volatile
    private var token: String? = null

    private class Seen {
        @Volatile
        var peerId: String? = null
        var busy = false
        var failures = 0
        var retryAt = 0L
    }

    private val seen = ConcurrentHashMap<String, Seen>()

    /** Android handles one connection attempt at a time reliably. */
    private val connecting = Mutex()

    suspend fun run() {
        if (adapter == null) return mesh.setState(Radio.Ble, RadioState.Unsupported)
        broadcasts(context, BluetoothAdapter.ACTION_STATE_CHANGED)
            .map { adapter.isEnabled }.distinctUntilChanged()
            .collectLatest { on ->
                mesh.setState(Radio.Ble, if (on) RadioState.Searching else RadioState.Unavailable)
                if (on) session()
            }
    }

    private suspend fun session(): Unit = coroutineScope {
        seen.clear()
        val server = Server(this)
        try {
            server.open()
            launch { saving.collectLatest { advertise(it) } }
            launch { combine(saving, visible, ::Pair).distinctUntilChanged().collectLatest { (saving, visible) -> scan(saving, visible) } }
            awaitCancellation()
        } finally {
            token = null
            server.close()
        }
    }

    // ---- Being found ----

    private suspend fun advertise(saving: Boolean) {
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(if (saving) AdvertiseSettings.ADVERTISE_MODE_LOW_POWER else AdvertiseSettings.ADVERTISE_MODE_BALANCED)
            .setConnectable(true)
            .build()
        while (true) {
            val advertiser = adapter?.bluetoothLeAdvertiser
            if (advertiser == null) {
                Log.w(TAG, "This phone cannot advertise; it can only find others")
                return
            }
            val fresh = newToken()
            val failure = CompletableDeferred<Int>()
            val callback = object : AdvertiseCallback() {
                override fun onStartFailure(errorCode: Int) {
                    failure.complete(errorCode)
                }
            }
            try {
                // The service ID fills the first packet, so the token goes in the scan response.
                advertiser.startAdvertising(
                    settings,
                    AdvertiseData.Builder().addServiceUuid(ParcelUuid(SERVICE)).build(),
                    AdvertiseData.Builder().addServiceData(ParcelUuid(SERVICE), fresh.hexToByteArray()).build(),
                    callback,
                )
                token = fresh
                val error = withTimeoutOrNull(TOKEN_LIFETIME) { failure.await() }
                if (error != null) {
                    token = null
                    Log.w(TAG, "Advertising failed: $error")
                    delay(30.seconds)
                }
            } finally {

                quietly { advertiser.stopAdvertising(callback) }
            }
        }
    }

    // ---- Finding others ----

    private suspend fun scan(saving: Boolean, visible: Boolean) = coroutineScope {
        // Listens a quarter of the time while the app is open, a tenth in the background.
        val mode = if (visible && !saving) ScanSettings.SCAN_MODE_BALANCED else ScanSettings.SCAN_MODE_LOW_POWER
        val settings = ScanSettings.Builder().setScanMode(mode).build()
        // The Bluetooth chip checks this by itself, so strangers' headphones and watches do not wake the processor.
        val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(SERVICE)).build()
        while (true) {
            val failure = CompletableDeferred<Int>()
            val results = Channel<ScanResult>(64)
            val callback = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    results.trySend(result)
                }

                override fun onScanFailed(errorCode: Int) {
                    failure.complete(errorCode)
                }
            }
            val scanner = adapter?.bluetoothLeScanner
            val handler = launch { for (result in results) onFound(result) }
            try {
                scanner?.startScan(listOf(filter), settings, callback)
                val error = withTimeoutOrNull(if (saving) SAVING_SCAN else SCAN_ROUND) { failure.await() }
                if (error != null) {
                    Log.w(TAG, "Scan failed: $error")
                    delay(30.seconds)
                }
            } finally {
                quietly { scanner?.stopScan(callback) }
                handler.cancel()
            }
            // Android refuses more than 5 scan starts in 30 seconds.
            delay(if (saving) SAVING_PAUSE else 6.seconds)
        }
    }

    private lateinit var links: CoroutineScope

    private fun onFound(result: ScanResult) {
        val theirs = result.scanRecord?.getServiceData(ParcelUuid(SERVICE))?.takeIf { it.size == 8 }?.toHexString() ?: return
        // Anyone can advertise endless tokens.
        if (seen.size > MAX_TRACKED) seen.entries.removeIf { !it.value.busy }
        val peer = seen.getOrPut(theirs, ::Seen)
        val linked = peer.peerId?.let { mesh.isLinked(it, Radio.Ble) } == true
        val ours = token
        if (peer.busy || linked || !mesh.hasRoom(Radio.Ble) || System.currentTimeMillis() < peer.retryAt) return
        if (ours != null && ours >= theirs) return
        peer.busy = true
        links.launch {
            try {
                connect(result.device, result.rssi, peer)
                peer.failures = 0
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                peer.failures++
                Log.i(TAG, "Connecting failed: ${e.message ?: e}")
            } finally {
                peer.retryAt = System.currentTimeMillis() + (5_000L shl minOf(peer.failures, 6))
                peer.busy = false
            }
        }
    }

    // ---- Connecting ----

    private suspend fun connect(device: BluetoothDevice, rssi: Int, peer: Seen) {
        val client = Client(rssi)
        var gatt: BluetoothGatt? = null
        try {
            connecting.withLock {
                try {
                    withTimeout(SETUP_TIMEOUT) {
                        gatt = device.connectGatt(context, false, client.callback, BluetoothDevice.TRANSPORT_LE)
                            ?: throw IOException("Bluetooth is off")
                        client.setUp(gatt)
                    }
                } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                    throw IOException("timed out", e)
                }
            }
            coroutineScope {
                val signal = launch { client.reportSignal() }
                mesh.serve(client) { peer.peerId = it }
                signal.cancel()
            }
        } finally {
            withContext(NonCancellable) {
                gatt?.disconnect()
                // Closing at once can leave the other phone thinking we are still there.
                delay(300)
                gatt?.close()
            }
        }
    }

    private enum class Step { Connected, Mtu, Services, Subscribed, Written, Signal }

    private inner class Client(firstRssi: Int) : Pipe {
        override val rssi = MutableStateFlow<Int?>(firstRssi)
        override val radio = Radio.Ble
        override val initiator = true
        override var maxPacket = DEFAULT_MTU - 3
        override val packets = Channel<ByteArray>(256)
        private val steps = Channel<Pair<Step, Int>>(Channel.UNLIMITED)
        private lateinit var gatt: BluetoothGatt
        private lateinit var characteristic: BluetoothGattCharacteristic

        /** Android runs one Bluetooth operation per connection at a time. */
        private val operation = Mutex()

        val callback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    steps.trySend(Step.Connected to status)
                } else {
                    steps.close(IOException("disconnected, status $status"))
                    packets.close()
                }
            }

            override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
                if (status == BluetoothGatt.GATT_SUCCESS) maxPacket = usable(mtu)
                steps.trySend(Step.Mtu to BluetoothGatt.GATT_SUCCESS) // the default still works
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                steps.trySend(Step.Services to status)
            }

            override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
                steps.trySend(Step.Subscribed to status)
            }

            override fun onCharacteristicWrite(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
                steps.trySend(Step.Written to status)
            }

            override fun onReadRemoteRssi(gatt: BluetoothGatt, dbm: Int, status: Int) {
                if (status == BluetoothGatt.GATT_SUCCESS) rssi.value = dbm
                steps.trySend(Step.Signal to status)
            }

            override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray) =
                received(value)

            @Deprecated("Called below Android 13")
            @Suppress("DEPRECATION")
            override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                if (Build.VERSION.SDK_INT < 33) received(characteristic.value.copyOf())
            }
        }

        private fun received(value: ByteArray) {
            // Skipping a packet would break decryption anyway.
            if (packets.trySend(value).isFailure) packets.close()
        }

        private suspend fun await(step: Step) {
            while (true) {
                val (done, status) = steps.receive()
                if (done != step) continue
                if (status != BluetoothGatt.GATT_SUCCESS) throw IOException("$step failed, status $status")
                return
            }
        }

        suspend fun setUp(gatt: BluetoothGatt) {
            this.gatt = gatt
            await(Step.Connected)
            check(gatt.requestMtu(517), "MTU")
            await(Step.Mtu)
            check(gatt.discoverServices(), "discovery")
            await(Step.Services)
            characteristic = gatt.getService(SERVICE)?.getCharacteristic(PACKETS) ?: throw IOException("not a Nexus device")
            val switch = characteristic.getDescriptor(NOTIFY_SWITCH) ?: throw IOException("not a Nexus device")
            check(gatt.setCharacteristicNotification(characteristic, true), "subscription")
            val on = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            if (Build.VERSION.SDK_INT >= 33) {
                check(gatt.writeDescriptor(switch, on) == BluetoothStatusCodes.SUCCESS, "subscription")
            } else {
                @Suppress("DEPRECATION")
                switch.value = on
                @Suppress("DEPRECATION")
                check(gatt.writeDescriptor(switch), "subscription")
            }
            await(Step.Subscribed)
        }

        override suspend fun send(packet: ByteArray) = operation.withLock { write(characteristic, packet) }

        /** Runs until cancelled. A failure is not worth losing the connection. */
        suspend fun reportSignal() {
            val target = gatt.getService(SERVICE)?.getCharacteristic(SIGNAL) ?: return
            try {
                while (true) {
                    operation.withLock {
                        check(gatt.readRemoteRssi(), "signal")
                        await(Step.Signal)
                        rssi.value?.let { write(target, byteArrayOf(it.toByte())) }
                    }
                    delay(SIGNAL_INTERVAL)
                }
            } catch (e: IOException) {
                Log.i(TAG, "No more signal readings: ${e.message}")
            }
        }

        private suspend fun write(target: BluetoothGattCharacteristic, value: ByteArray) {
            val type = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            if (Build.VERSION.SDK_INT >= 33) {
                check(gatt.writeCharacteristic(target, value, type) == BluetoothStatusCodes.SUCCESS, "write")
            } else {
                @Suppress("DEPRECATION")
                target.value = value
                target.writeType = type
                @Suppress("DEPRECATION")
                check(gatt.writeCharacteristic(target), "write")
            }
            await(Step.Written)
        }

        override fun close() {
            packets.close()
        }
    }

    // ---- Being connected to ----

    private inner class Server(private val scope: CoroutineScope) : BluetoothGattServerCallback() {
        private val ready = CompletableDeferred<Unit>()
        private val pipes = ConcurrentHashMap<String, ServerPipe>()
        private val mtus = ConcurrentHashMap<String, Int>()
        private var gatt: BluetoothGattServer? = null
        private val characteristic = BluetoothGattCharacteristic(
            PACKETS,
            BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_NOTIFY,
            BluetoothGattCharacteristic.PERMISSION_WRITE,
        ).apply {
            addDescriptor(
                BluetoothGattDescriptor(NOTIFY_SWITCH, BluetoothGattDescriptor.PERMISSION_READ or BluetoothGattDescriptor.PERMISSION_WRITE),
            )
        }

        suspend fun open() {
            links = scope
            gatt = manager!!.openGattServer(context, this) ?: throw IOException("no Bluetooth server")
            val service = BluetoothGattService(SERVICE, BluetoothGattService.SERVICE_TYPE_PRIMARY)
            service.addCharacteristic(characteristic)
            val write = BluetoothGattCharacteristic.PROPERTY_WRITE
            service.addCharacteristic(BluetoothGattCharacteristic(SIGNAL, write, BluetoothGattCharacteristic.PERMISSION_WRITE))
            check(gatt!!.addService(service), "service")
            withTimeoutOrNull(SETUP_TIMEOUT) { ready.await() } ?: throw IOException("Bluetooth service did not start")
        }

        fun close() {
            pipes.values.forEach { it.close() }
            quietly { gatt?.close() }
        }

        override fun onServiceAdded(status: Int, service: BluetoothGattService) {
            if (status == BluetoothGatt.GATT_SUCCESS) ready.complete(Unit)
        }

        override fun onMtuChanged(device: BluetoothDevice, mtu: Int) {
            mtus[device.address] = mtu
        }

        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                mtus.remove(device.address)
                pipes.remove(device.address)?.ended()
            }
        }

        override fun onDescriptorWriteRequest(
            device: BluetoothDevice, requestId: Int, descriptor: BluetoothGattDescriptor,
            preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray,
        ) {
            val on = value.contentEquals(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            val accept = !on || mesh.hasRoom(Radio.Ble)
            if (responseNeeded) {
                gatt?.sendResponse(device, requestId, if (accept) BluetoothGatt.GATT_SUCCESS else BluetoothGatt.GATT_FAILURE, 0, null)
            }
            pipes.remove(device.address)?.ended()
            if (!on || !accept) return
            val pipe = ServerPipe(device, usable(mtus[device.address] ?: DEFAULT_MTU))
            pipes[device.address] = pipe
            scope.launch {
                try {
                    mesh.serve(pipe)
                } finally {
                    pipes.remove(device.address, pipe)
                }
            }
        }

        override fun onCharacteristicWriteRequest(
            device: BluetoothDevice, requestId: Int, characteristic: BluetoothGattCharacteristic,
            preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray,
        ) {
            if (characteristic.uuid == SIGNAL) {
                // Only a claim, but it does no more than rank relays and fill the Mesh screen.
                if (value.size == 1) pipes[device.address]?.rssi?.value = value[0].toInt()
                if (responseNeeded) gatt?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, 0, null)
                return
            }
            // Packets always fit one write, so anything longer is not ours.
            val taken = !preparedWrite && offset == 0 && pipes[device.address]?.packets?.trySend(value)?.isSuccess == true
            if (responseNeeded) {
                gatt?.sendResponse(device, requestId, if (taken) BluetoothGatt.GATT_SUCCESS else BluetoothGatt.GATT_FAILURE, 0, null)
            }
            if (!taken) pipes[device.address]?.close()
        }

        override fun onNotificationSent(device: BluetoothDevice, status: Int) {
            pipes[device.address]?.sent?.trySend(status)
        }

        private inner class ServerPipe(private val device: BluetoothDevice, override val maxPacket: Int) : Pipe {
            override val radio = Radio.Ble
            override val initiator = false
            override val packets = Channel<ByteArray>(256)
            override val rssi = MutableStateFlow<Int?>(null)
            val sent = Channel<Int>(Channel.UNLIMITED)

            override suspend fun send(packet: ByteArray) {
                val server = gatt ?: throw IOException("closed")
                if (Build.VERSION.SDK_INT >= 33) {
                    val result = server.notifyCharacteristicChanged(device, characteristic, false, packet)
                    check(result == BluetoothStatusCodes.SUCCESS, "notify")
                } else {
                    @Suppress("DEPRECATION")
                    characteristic.value = packet
                    @Suppress("DEPRECATION")
                    check(server.notifyCharacteristicChanged(device, characteristic, false), "notify")
                }
                val status = sent.receive()
                check(status == BluetoothGatt.GATT_SUCCESS, "notify")
            }

            /** The other phone is gone. */
            fun ended() {
                packets.close()
                sent.close(IOException("disconnected"))
            }

            override fun close() {
                ended()
                quietly { gatt?.cancelConnection(device) }
            }
        }
    }
}

/** 3 bytes are Bluetooth's own; a value never exceeds 512. */
private fun usable(mtu: Int) = (mtu - 3).coerceIn(DEFAULT_MTU - 3, 512)

private fun check(ok: Boolean, what: String) {
    if (!ok) throw IOException("$what refused")
}

/** For cleaning up: Android throws if the radio was switched off meanwhile. */
internal inline fun quietly(action: () -> Unit) {
    try {
        action()
    } catch (_: Exception) {
    }
}
