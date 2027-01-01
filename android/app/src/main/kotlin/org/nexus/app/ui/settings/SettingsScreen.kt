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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.nexus.app.core.Device
import org.nexus.app.core.DeviceViewModel
import org.nexus.app.core.ProfileViewModel
import org.nexus.app.donate.SupportSheet
import org.nexus.app.mesh.RelayState
import org.nexus.app.mesh.WorldRelay
import org.nexus.app.ui.Fact
import org.nexus.app.ui.ScreenTitle
import org.nexus.app.ui.Section
import org.nexus.app.ui.label
import org.nexus.app.ui.theme.DarkPalette
import org.nexus.app.ui.theme.LightPalette
import org.nexus.app.ui.theme.NexusTheme

@Composable
fun SettingsScreen(vm: DeviceViewModel, relay: WorldRelay, device: Device, theme: NexusTheme, onTheme: (NexusTheme) -> Unit, onShare: () -> Unit, profile: ProfileViewModel, onStarred: () -> Unit) {
    val simulated by vm.simulateLowBattery.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 12.dp), Arrangement.spacedBy(12.dp)) {
        ScreenTitle("Settings")

        ProfileSection(profile)

        Section("Starred messages") { Button(onStarred) { Text("Open") } }

        Section("Privacy") {
            val privacy by profile.privacy.collectAsStateWithLifecycle()
            privacy?.let { now ->
                Toggle("Read receipts", "Friends see when you read a message, and you see when they do", now.readReceipts) { profile.setPrivacy(now.copy(readReceipts = it)) }
                Toggle("Typing indicator", "Shown to friends in range while you write, and the same about them", now.typing) { profile.setPrivacy(now.copy(typing = it)) }
                Toggle("Online and last seen", "Friends in range see when you have Nexus open, and you see the same about them", now.presence) { profile.setPrivacy(now.copy(presence = it)) }
                Toggle(
                    "Auto-download media",
                    if (now.mediaAlways) "Always: photos and files also arrive over Bluetooth" else "Wi-Fi and Mesh Wi-Fi only: photos and files wait for it, voice notes and stickers do not",
                    now.mediaAlways,
                ) { profile.setPrivacy(now.copy(mediaAlways = it)) }
            }
        }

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

        Section("Internet") {
            val on by relay.on.collectAsStateWithLifecycle()
            val state by relay.state.collectAsStateWithLifecycle()
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(on, role = Role.Switch) { relay.on.value = it },
                Arrangement.spacedBy(12.dp),
                Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Worldwide relay (DHT)")
                    Text(
                        when (state) {
                            RelayState.Off -> "Off"
                            RelayState.Paused -> "Paused while saving battery"
                            RelayState.NoInternet -> "Waiting for internet, here or on a friend's phone nearby"
                            RelayState.Own -> "On"
                            RelayState.Friend -> "On, through a friend's phone"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(on, onCheckedChange = null)
            }
            Text(
                "Friends out of range get your texts through the public BitTorrent network, if they turn this on too. Texts are encrypted, and " +
                    "the place where they wait changes daily. Computers in that network see an internet address, like every website does: yours, or that of " +
                    "the friend whose internet you use. Texts wait there for about 2 hours and are renewed while this phone is online. Files, photos, stickers and voice notes still need the mesh.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
                "Messages are encrypted on this phone. They travel from phone to phone, never through a server of ours.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Section("About") {
            val context = LocalContext.current
            Text("NEXUS v${remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }}")
            Linked("License: ", "AGPLv3" to "https://www.gnu.org/licenses/agpl-3.0.html")
            Linked(
                "All emojis designed by ", "OpenMoji" to "https://openmoji.org/", " – the open-source emoji and icon project. License: ",
                "CC BY-SA 4.0" to "https://creativecommons.org/licenses/by-sa/4.0/", ". Resized and converted to WebP.",
            )
            var supporting by rememberSaveable { mutableStateOf(false) }
            Button({ supporting = true }) { Text("Support NEXUS") }
            if (supporting) SupportSheet { supporting = false }
        }
    }
}

/** Text, and pairs of text and address. */
@Composable
private fun Linked(vararg parts: Any) = Text(
    buildAnnotatedString {
        for (part in parts) when (part) {
            is Pair<*, *> -> withLink(LinkAnnotation.Url("${part.second}", TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline)))) { append("${part.first}") }
            else -> append("$part")
        }
    },
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun Toggle(title: String, text: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(on, role = Role.Switch, onValueChange = onChange),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(on, onCheckedChange = null)
    }
}
