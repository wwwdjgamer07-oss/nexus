package org.nexus.app.ui.mesh

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import org.nexus.app.R
import org.nexus.app.core.Device
import org.nexus.app.core.MeshViewModel
import org.nexus.app.core.Neighbour
import org.nexus.app.core.Radio
import org.nexus.app.core.RadioState
import org.nexus.app.core.keyPrefix
import org.nexus.app.ui.ConservationBanner
import org.nexus.app.ui.DeviceBadge
import org.nexus.app.ui.Fact
import org.nexus.app.ui.MeshOffNotice
import org.nexus.app.ui.MeshSwitch
import org.nexus.app.ui.Pill
import org.nexus.app.ui.ScreenTitle
import org.nexus.app.ui.Section

@Composable
fun MeshScreen(vm: MeshViewModel, device: Device, switch: MeshSwitch, onMesh: (Boolean) -> Unit) {
    val state by vm.mesh.collectAsStateWithLifecycle()
    val mesh = state ?: return
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 12.dp), Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            ScreenTitle("Mesh")
            DeviceBadge(device)
        }
        if (device.paused) ConservationBanner(device)

        if (switch == MeshSwitch.Denied) MeshOffNotice(switch, { onMesh(true) })
        Section("Radio") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(switch == MeshSwitch.On, role = Role.Switch, onValueChange = onMesh),
                Arrangement.SpaceBetween,
                Alignment.CenterVertically,
            ) {
                Text("Mesh", fontWeight = FontWeight.Medium)
                Switch(switch == MeshSwitch.On, onCheckedChange = null)
            }
            val used = (mesh.contacts.mapNotNull { it.link } + mesh.strangers).flatMap { it.radios }.toSet()
            Radio.entries.forEach { radio ->
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(radio.label, fontWeight = if (radio in used) FontWeight.Medium else FontWeight.Normal)
                    if (radio in used) Pill("Active", R.drawable.ic_sent)
                    else Text((mesh.radios[radio] ?: RadioState.Off).label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Section("${mesh.contacts.count { it.link != null } + mesh.strangers.size} nearby") {
            if (mesh.contacts.isEmpty() && mesh.strangers.isEmpty()) {
                Text("Contacts and connected devices appear here.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            mesh.contacts.sortedBy { it.link == null }.forEach {
                Peer(it.name, it.keyPrefix, it.link, if (it.relayed) "Relay, ${(it.chance * 100).roundToInt()}%" else "Not in range")
            }
            mesh.strangers.forEach { Peer("Unknown device", keyPrefix(it.peerId), it, "") }
        }

        Section("Internet gateway") {
            val gateway = mesh.gateway
            if (gateway == null) {
                Text("No gateway in reach.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(gateway.name, fontWeight = FontWeight.Medium)
                    if (gateway.trusted) Pill("Trusted", R.drawable.ic_lock) else Pill("Unknown", warn = true)
                }
                Fact("Key", gateway.keyPrefix)
                Fact("Distance", "${gateway.hops} hops")
                Fact("Beacon expires", DateUtils.getRelativeTimeSpanString(gateway.expiresAt).toString())
            }
        }

        Section("Queues") {
            Fact("Messages waiting to send", "${mesh.queuedMessages}")
            Fact("Carrying for others", "${mesh.relaying}")
            Fact(if (device.paused) "Background items, paused" else "Background items", "${mesh.queuedIntel}")
            Fact("Community documents", "${mesh.communityDocs}")
            Fact("Documents to verify", "${mesh.quarantinePending}")
        }
    }
}

@Composable
private fun Peer(name: String, keyPrefix: String, link: Neighbour?, away: String) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, fontWeight = FontWeight.Medium)
            Text(
                if (link == null) "Key $keyPrefix" else "${link.radio.label} · Key $keyPrefix",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val signal = link?.rssiDbm?.let { "${signalLabel(it)}, $it dBm" }
        Text(if (link == null) away else signal ?: "Connected", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun signalLabel(rssiDbm: Int) = when {
    rssiDbm >= -60 -> "Strong"
    rssiDbm >= -75 -> "Good"
    else -> "Weak"
}
