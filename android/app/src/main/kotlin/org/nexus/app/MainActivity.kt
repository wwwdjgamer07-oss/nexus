package org.nexus.app

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import org.nexus.app.core.DeviceViewModel
import org.nexus.app.core.readDeviceProfile
import org.nexus.app.ui.NexusApp
import org.nexus.app.ui.theme.NexusTheme

private val NexusTheme.windowTheme
    get() = if (this == NexusTheme.Dark) R.style.Theme_Nexus_Dark else R.style.Theme_Nexus

class MainActivity : ComponentActivity() {
    private val deviceVm: DeviceViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val prefs = getSharedPreferences("ui", MODE_PRIVATE)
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
                NexusApp(deviceVm, theme) {
                    theme = it
                    prefs.edit { putString("theme", it.name) }
                }
            }
        }
    }

    // shortcut: battery is read on resume only, register a receiver when the mesh service exists
    override fun onResume() {
        super.onResume()
        deviceVm.refresh(readDeviceProfile(this))
    }
}
