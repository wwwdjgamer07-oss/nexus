package org.nexus.app.ui.mesh

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.nexus.app.R
import org.nexus.app.core.Device
import org.nexus.app.core.MeshViewModel
import org.nexus.app.core.Radio
import org.nexus.app.ui.ConservationBanner
import org.nexus.app.ui.DeviceBadge
import org.nexus.app.ui.Fact
import org.nexus.app.ui.Pill
import org.nexus.app.ui.ScreenTitle
import org.nexus.app.ui.Section

@Composable
fun MeshScreen(vm: MeshViewModel, device: Device) {
    val state by vm.mesh.collectAsStateWithLifecycle()
    val mesh = state ?: return
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 12.dp), Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            ScreenTitle("Mesh")
            DeviceBadge(device)
        }
        if (device.paused) ConservationBanner(device)

        Section("${mesh.contacts.count { it.link != null }} peers nearby") {
            if (mesh.contacts.isEmpty()) Text("Contacts you add appear here.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            mesh.contacts.forEach { peer ->
                Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(peer.name, fontWeight = FontWeight.Medium)
                        Text(
                            when (peer.link?.hops) {
                                null -> "Key ${peer.keyPrefix}"
                                1 -> "Direct"
                                else -> "${peer.link.hops} hops away"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(peer.link?.let { signalLabel(it.rssiDbm) } ?: "Not in range", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Section("Radio") {
            Radio.entries.forEach { radio ->
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    val active = radio == mesh.radio
                    Text(radio.label, fontWeight = if (active) FontWeight.Medium else FontWeight.Normal)
                    if (active) Pill("Active", R.drawable.ic_sent)
                    else Text(if (mesh.radio == null) "Off" else "Standby", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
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
            Fact(if (device.paused) "Background items, paused" else "Background items", "${mesh.queuedIntel}")
            Fact("Community documents", "${mesh.communityDocs}")
            Fact("Documents to verify", "${mesh.quarantinePending}")
        }
    }
}

private fun signalLabel(rssiDbm: Int) = when {
    rssiDbm >= -60 -> "Strong"
    rssiDbm >= -75 -> "Good"
    else -> "Weak"
}
