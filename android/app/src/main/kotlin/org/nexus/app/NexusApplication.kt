package org.nexus.app

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.flowOn
import org.nexus.app.calls.CallEffects
import org.nexus.app.calls.Calls
import org.nexus.app.calls.WebRtcMedia
import org.nexus.app.core.NexusCoreRepository
import org.nexus.app.core.deviceReadings
import org.nexus.app.core.ffi.DeviceTier
import org.nexus.app.core.openCore
import org.nexus.app.mesh.Mesh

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

    val calls: Calls by lazy {
        Calls(scope, core, mesh) { onState ->
            WebRtcMedia(this, core.device.value?.profile?.deviceTier ?: DeviceTier.LOW, onState)
        }
    }

    val callEffects by lazy { CallEffects(this, scope, calls) }
}
