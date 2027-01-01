package org.nexus.app

import android.app.Application
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import org.nexus.app.calls.CallEffects
import org.nexus.app.calls.Calls
import org.nexus.app.calls.WebRtcMedia
import org.nexus.app.core.NexusCoreRepository
import org.nexus.app.core.deviceReadings
import org.nexus.app.core.ffi.DeviceTier
import org.nexus.app.core.openCore
import org.nexus.app.mesh.Gateway
import org.nexus.app.mesh.Internet
import org.nexus.app.mesh.Mesh
import org.nexus.app.mesh.MeshWifi
import org.nexus.app.mesh.OwnDht
import org.nexus.app.mesh.WorldRelay
import org.nexus.app.mesh.announceRequests
import org.nexus.app.ui.chats.openedFiles
import org.nexus.app.ui.chats.sharedQr

class NexusApplication : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** One per process: two would open the same databases twice. */
    val core: NexusCoreRepository by lazy {
        NexusCoreRepository(
            scope,
            deviceReadings(this).flowOn(Dispatchers.Main),
        ) { openCore(this, it) }
    }

    val mesh by lazy { Mesh(core) }

    private val prefs by lazy { getSharedPreferences("ui", MODE_PRIVATE) }

    /** Off until the user turns it on. */
    val gateway by lazy {
        val sharing = MutableStateFlow(prefs.getBoolean("gateway", false))
        scope.launch { sharing.collect { on -> prefs.edit { putBoolean("gateway", on) } } }
        Gateway(scope, core, mesh, internet.online, sharing, connect = internet::connect)
    }

    private val internet by lazy { Internet(this) }

    /** Off until the user turns it on. */
    val relay by lazy {
        val on = MutableStateFlow(prefs.getBoolean("relay", false))
        scope.launch { on.collect { prefs.edit { putBoolean("relay", it) } } }
        WorldRelay(scope, core, gateway, internet.online, on, callEffects.onScreen, connected = internet.connected, openDht = ::OwnDht)
    }

    /** On while the share screen runs a hotspot. Most phones cannot do Wi-Fi Direct at the same time. */
    val hotspot = MutableStateFlow(false)

    val meshWifi by lazy { MeshWifi(this, mesh) }

    val calls: Calls by lazy {
        Calls(scope, core, mesh) { onState ->
            WebRtcMedia(this, core.device.value?.profile?.deviceTier ?: DeviceTier.LOW, onState)
        }
    }

    override fun onCreate() {
        super.onCreate()
        scope.launch { callEffects.onScreen.collect(core::setOnScreen) }
        scope.launch { announceRequests(core, callEffects.onScreen) }
        // Files opened earlier were decrypted for other apps.
        scope.launch(Dispatchers.IO) {
            openedFiles.deleteRecursively()
            sharedQr.deleteRecursively()
        }
    }

    val callEffects by lazy { CallEffects(this, scope, calls) }
}
