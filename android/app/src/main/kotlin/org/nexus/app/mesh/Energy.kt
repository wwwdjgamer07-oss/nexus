package org.nexus.app.mesh

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import org.nexus.app.core.MeshState
import org.nexus.app.core.Neighbour
import org.nexus.app.core.Radio
import org.nexus.app.core.RadioState
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Everything periodic in the background happens at multiples of this, so the radios wake up once. */
val BURST = 15.minutes

/** Long enough for Wi-Fi Direct to find a phone and open a group. */
private val LOOK = 3.minutes

/** How long a fast Wi-Fi link stays after its last large transfer. */
private val WIFI_IDLE = 2.minutes

/** Until the next multiple of [period]. Clocks of phones agree well enough to be awake together. */
fun untilNext(period: Duration, now: Long = System.currentTimeMillis()) =
    (period.inWholeMilliseconds - now.mod(period.inWholeMilliseconds))

/** True at once, false only after a while, so that a glance at the phone does not restart the radios. */
@OptIn(ExperimentalCoroutinesApi::class)
fun Flow<Boolean>.lingering(time: Duration = 10.seconds) = transformLatest {
    if (!it) delay(time)
    emit(it)
}.distinctUntilChanged()

/**
 * Whether Wi-Fi Aware and Direct are worth their power. They are while the app is open, while something of ours waits
 * to be sent, while much data moves, when Bluetooth is not there to find people, and when somebody is connected
 * over Wi-Fi alone. Otherwise they sleep, and look around briefly in each [BURST] for phones beyond Bluetooth.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun wifiNeeded(
    visible: Flow<Boolean>,
    mesh: Flow<MeshState?>,
    neighbours: Flow<List<Neighbour>>,
    radios: Flow<Map<Radio, RadioState>>,
    transfers: Flow<Int>,
    now: () -> Long = System::currentTimeMillis,
): Flow<Boolean> {
    val reasons = combine(
        visible,
        mesh.map { it != null && it.queuedMessages > 0 }.distinctUntilChanged(),
        neighbours.map { all -> all.any { Radio.Ble !in it.radios && Radio.Lan !in it.radios } }.distinctUntilChanged(),
        radios.map { it[Radio.Ble] != RadioState.Searching }.distinctUntilChanged(),
        transfers,
    ) { open, waiting, wifiOnly, noBluetooth, transfer -> (open || waiting || wifiOnly || noBluetooth) to transfer }
    return reasons.distinctUntilChanged().transformLatest { (needed, _) ->
        emit(true)
        if (needed) return@transformLatest
        delay(WIFI_IDLE)
        while (true) {
            emit(false)
            delay(untilNext(BURST, now()))
            emit(true)
            delay(LOOK)
        }
    }.distinctUntilChanged()
}
