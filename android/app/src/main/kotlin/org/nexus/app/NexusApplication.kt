package org.nexus.app

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.flowOn
import org.nexus.app.core.NexusCoreRepository
import org.nexus.app.core.deviceReadings
import org.nexus.app.core.openCore

class NexusApplication : Application() {
    /** One per process: two would open the same databases twice. */
    val core: NexusCoreRepository by lazy {
        NexusCoreRepository(
            CoroutineScope(SupervisorJob() + Dispatchers.Default),
            deviceReadings(this).flowOn(Dispatchers.Main),
        ) { openCore(this, it) }
    }
}
