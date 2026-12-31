package org.nexus.app

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.nexus.app.core.DeviceViewModel
import org.nexus.app.mesh.MeshService
import org.nexus.app.mesh.askedPermissions
import org.nexus.app.mesh.granted
import org.nexus.app.mesh.requiredPermissions
import org.nexus.app.ui.MeshSwitch
import org.nexus.app.ui.NexusApp
import org.nexus.app.ui.theme.NexusTheme

private val NexusTheme.windowTheme
    get() = if (this == NexusTheme.Dark) R.style.Theme_Nexus_Dark else R.style.Theme_Nexus

class MainActivity : ComponentActivity() {
    private val core get() = (application as NexusApplication).core
    private val deviceVm: DeviceViewModel by viewModels {
        viewModelFactory { initializer { DeviceViewModel(core) } }
    }

    private val prefs by lazy { getSharedPreferences("ui", MODE_PRIVATE) }
    private var mesh by mutableStateOf(MeshSwitch.Off)

    private val askPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (requiredPermissions.all(::granted)) startMesh() else mesh = MeshSwitch.Denied
    }

    private fun startMesh() {
        prefs.edit { putBoolean("mesh", true) }
        MeshService.start(this)
        mesh = MeshSwitch.On
    }

    private fun switchMesh(on: Boolean) {
        if (on) {
            if (askedPermissions.all(::granted)) startMesh() else askPermissions.launch(askedPermissions.toTypedArray())
        } else {
            prefs.edit { putBoolean("mesh", false) }
            MeshService.stop(this)
            mesh = MeshSwitch.Off
        }
    }

    override fun onStart() {
        super.onStart()
        // Also covers a restart by the system, and permissions changed in the phone's settings.
        if (prefs.getBoolean("mesh", false)) {
            if (requiredPermissions.all(::granted)) startMesh() else mesh = MeshSwitch.Off
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val saved = NexusTheme.entries.find { it.name == prefs.getString("theme", null) } ?: NexusTheme.Light
        setTheme(saved.windowTheme)
        super.onCreate(savedInstanceState)
        setContent {
            var theme by remember { mutableStateOf(saved) }
            // System bar icons follow the app's theme, not the phone's.
            LaunchedEffect(theme) {
                val bars = if (theme == NexusTheme.Dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(bars, bars)
                // Android 12+ draws a splash screen before our code runs; it remembers this.
                if (Build.VERSION.SDK_INT >= 31) splashScreen.setSplashScreenTheme(theme.windowTheme)
            }
            NexusTheme(theme) {
                NexusApp(core, deviceVm, mesh, ::switchMesh, theme) {
                    theme = it
                    prefs.edit { putString("theme", it.name) }
                }
            }
        }
    }
}
