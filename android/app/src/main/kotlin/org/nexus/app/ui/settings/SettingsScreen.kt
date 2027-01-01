package org.nexus.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.nexus.app.core.Device
import org.nexus.app.core.DeviceViewModel
import org.nexus.app.ui.Fact
import org.nexus.app.ui.ScreenTitle
import org.nexus.app.ui.Section
import org.nexus.app.ui.label
import org.nexus.app.ui.theme.DarkPalette
import org.nexus.app.ui.theme.LightPalette
import org.nexus.app.ui.theme.NexusTheme

@Composable
fun SettingsScreen(vm: DeviceViewModel, device: Device, theme: NexusTheme, onTheme: (NexusTheme) -> Unit, onShare: () -> Unit) {
    val simulated by vm.simulateLowBattery.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 12.dp), Arrangement.spacedBy(12.dp)) {
        ScreenTitle("Settings")

        Section("Theme") {
            Column(Modifier.selectableGroup()) {
                NexusTheme.entries.forEach { option ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(option == theme, role = Role.RadioButton) { onTheme(option) },
                        Arrangement.spacedBy(12.dp),
                        Alignment.CenterVertically,
                    ) {
                        RadioButton(option == theme, onClick = null)
                        Text(option.label, Modifier.weight(1f))
                        val colors = if (option == NexusTheme.Dark) DarkPalette else LightPalette
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(colors.primary, colors.accent, colors.incoming).forEach {
                                Row(Modifier.size(16.dp).background(it, CircleShape)) {}
                            }
                        }
                    }
                }
            }
        }

        Section("Share Nexus offline") {
            Text(
                "People next to you can chat from their browser and download this app, without internet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onShare) { Text("Open") }
        }

        Section("This phone") {
            Fact("Tier", device.profile.deviceTier.label)
            Fact("Power mode", device.profile.powerMode.label)
            Fact("Battery", "${device.readings.batteryPct}%")
            Fact("Heat", if (device.readings.throttled) "Too hot" else "Normal")
            Fact("Memory", "%.1f GB".format(device.readings.ramMb / 1024f))
            Fact("Free storage", "%.1f GB".format(device.readings.freeStorageMb / 1024f))
            Fact("CPU cores", "${device.readings.cpuCores}")
            Fact("Wi-Fi Aware", if (device.readings.hasWifiAware) "Supported" else "Not supported")
            Fact("StrongBox", if (device.readings.hasStrongbox) "Supported" else "Not supported")
        }

        Section("Preview") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(simulated, role = Role.Switch, onValueChange = vm::simulateLowBattery),
                Arrangement.spacedBy(12.dp),
                Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Simulate low battery")
                    Text(
                        "Enters Conservation mode as if at 12%.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(simulated, onCheckedChange = null)
            }
            Text(
                "Messages are encrypted on this phone. They travel straight to nearby phones, never through a server.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
