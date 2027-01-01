package org.nexus.app.ui.mesh

import android.os.Build
import android.text.format.Formatter
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.nexus.app.R
import org.nexus.app.core.Contact
import org.nexus.app.core.Device
import org.nexus.app.core.MeshViewModel
import org.nexus.app.core.Neighbour
import org.nexus.app.core.Radio
import org.nexus.app.core.RadioState
import org.nexus.app.core.Stranger
import org.nexus.app.core.ffi.FriendRequest
import org.nexus.app.core.keyPrefix
import org.nexus.app.mesh.GATEWAY_BYTES_PER_DAY
import org.nexus.app.mesh.Gateway
import org.nexus.app.mesh.MeshWifi
import org.nexus.app.mesh.PROXY_PORT
import org.nexus.app.mesh.askForBluetooth
import org.nexus.app.mesh.askForWifi
import org.nexus.app.share.Hotspot
import org.nexus.app.share.wifiQr
import org.nexus.app.ui.ConservationBanner
import org.nexus.app.ui.DeviceBadge
import org.nexus.app.ui.Fact
import org.nexus.app.ui.MeshOffNotice
import org.nexus.app.ui.MeshSwitch
import org.nexus.app.ui.Pill
import org.nexus.app.ui.QrCode
import org.nexus.app.ui.ScreenTitle
import org.nexus.app.ui.Section
import org.nexus.app.ui.chats.short

@Composable
fun MeshScreen(vm: MeshViewModel, sharing: Gateway, wifi: MeshWifi, device: Device, switch: MeshSwitch, onMesh: (Boolean) -> Unit) {
    val state by vm.mesh.collectAsStateWithLifecycle()
    val mesh = state ?: return
    val context = LocalContext.current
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
            val used = (mesh.contacts.mapNotNull { it.link } + mesh.strangers.map { it.link }).flatMap { it.radios }.toSet()
            Radio.entries.forEach { radio ->
                val radioState = mesh.radios[radio] ?: RadioState.Off
                val off = radio !in used && (radioState == RadioState.Unavailable || radioState == RadioState.NoNetwork)
                val turnOn = { if (radio == Radio.Ble) context.askForBluetooth() else context.askForWifi() }
                Row(
                    if (off) Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = "Turn on", role = Role.Button, onClick = turnOn) else Modifier.fillMaxWidth(),
                    Arrangement.SpaceBetween,
                    Alignment.CenterVertically,
                ) {
                    Text(radio.label, fontWeight = if (radio in used) FontWeight.Medium else FontWeight.Normal)
                    if (radio in used) Pill("Active", R.drawable.ic_sent)
                    else Text(if (off) "${radioState.label} · Tap to open" else radioState.label, color = if (off) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        MeshWifiSection(wifi, mesh.contacts, device, switch)
        Section("Friends, ${mesh.contacts.count { it.link != null }} nearby") {
            if (mesh.contacts.isEmpty()) Text("Nobody yet. Add people below, or scan their code in Chats.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            mesh.contacts.sortedBy { it.link == null }.forEach {
                Peer(it.name, it.keyPrefix, it.link, if (it.relayed) "Relay, ${(it.chance * 100).roundToInt()}%" else "Not in range")
            }
        }
        Discoverable(vm, mesh.strangers)
        GatewaySection(mesh.gateway, sharing, device, switch)

        Section("Queues") {
            Fact("Messages waiting to send", "${mesh.queuedMessages}")
            Fact("Carrying for others", "${mesh.relaying}")
            Fact(if (device.paused) "Background items, paused" else "Background items", "${mesh.queuedIntel}")
            Fact("Community documents", "${mesh.communityDocs}")
            Fact("Documents to verify", "${mesh.quarantinePending}")
        }
    }
}

/** One phone opens a network, friends nearby join it with one tap. */
@Composable
private fun MeshWifiSection(wifi: MeshWifi, friends: List<Contact>, device: Device, switch: MeshSwitch) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val hotspot by wifi.hotspot.collectAsStateWithLifecycle()
    val offers by wifi.offers.collectAsStateWithLifecycle()
    val joining by wifi.joining.collectAsStateWithLifecycle()
    val joined by wifi.joined.collectAsStateWithLifecycle()
    val problem by wifi.problem.collectAsStateWithLifecycle()
    val connected = friends.filter { it.link?.radios?.contains(Radio.Lan) == true }.map { it.name }
    val people = if (connected.isEmpty()) "Nobody yet" else connected.joinToString()
    Section("Mesh Wi-Fi") {
        val own = hotspot
        val target = joining
        when {
            own is Hotspot.On -> {
                Fact("Network", own.ssid)
                Fact("Friends connected", people)
                Text("Friends nearby see a Join button here. Others with Nexus can scan this code with the phone's camera.", color = quiet)
                QrCode(wifiQr(own.ssid, own.password), "QR code to join this Mesh Wi-Fi")
                Button({ wifi.hosting.value = false }) { Text("Stop Mesh Wi-Fi") }
            }
            own is Hotspot.Starting -> Text("Starting…")
            target != null -> {
                Fact("Network", target.ssid)
                Fact("Friends connected", if (joined == null) "Connecting…" else people)
                OutlinedButton({ wifi.joining.value = null }) { Text("Leave") }
            }
            switch != MeshSwitch.On -> Text("Turn on the mesh to use it.", color = quiet)
            device.paused -> Text("Off while saving battery.", color = quiet)
            else -> {
                offers.forEach { (id, offer) ->
                    val name = friends.find { it.link?.peerId == id }?.name ?: return@forEach
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("$name opened a Mesh Wi-Fi", Modifier.weight(1f), fontWeight = FontWeight.Medium)
                        if (Build.VERSION.SDK_INT >= 29) Button({ wifi.joining.value = offer }) { Text("Join") }
                    }
                    if (Build.VERSION.SDK_INT < 29) Text("Scan the code on their phone with your camera to join.", color = quiet)
                }
                (own as? Hotspot.Failed)?.let { Text("It did not start. ${it.reason}", color = MaterialTheme.colorScheme.error) }
                problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Text("A fast network between phones, for calls and large files. No router or internet needed. It uses more battery.", color = quiet)
                Button({ wifi.hosting.value = true }) { Text("Start Mesh Wi-Fi") }
            }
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

/** Connected phones of people who are not friends. Names travel inside the encrypted link, not over the air. */
@Composable
private fun Discoverable(vm: MeshViewModel, strangers: List<Stranger>) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val name = profile?.name.orEmpty()
    val key by vm.key.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var naming by rememberSaveable { mutableStateOf(false) }
    /** Who to ask once the name is set. */
    var asking by rememberSaveable { mutableStateOf<String?>(null) }
    if (naming) NameDialog(name, { naming = false; asking = null }) { chosen ->
        error = vm.setName(chosen) ?: asking?.let { vm.requestFriend(it) }
        naming = false
        asking = null
    }
    Section("Discoverable nearby") {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("${if (name.isEmpty()) "You appear without a name" else "You appear as $name"}\nYour key: $key", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton({ naming = true }) { Text(if (name.isEmpty()) "Set name" else "Change") }
        }
        if (strangers.isEmpty()) Text("Other phones with Nexus appear here when they are close.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        strangers.forEach { stranger ->
            val id = stranger.link.peerId
            Column(Modifier.fillMaxWidth()) {
                Peer(stranger.name.ifEmpty { "Unnamed phone" }, keyPrefix(id), stranger.link, "")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (stranger.request) {
                        FriendRequest.SENT -> OutlinedButton({}, enabled = false) { Text("Requested") }
                        FriendRequest.RECEIVED, FriendRequest.INVITED -> {
                            Button({ scope.launch { error = vm.requestFriend(id) } }) { Text("Accept") }
                            OutlinedButton({ scope.launch { error = vm.declineFriend(id) } }) { Text(if (stranger.request == FriendRequest.INVITED) "Remove" else "Decline") }
                        }
                        FriendRequest.DECLINED, null -> Button({
                            if (name.isNotEmpty()) scope.launch { error = vm.requestFriend(id) }
                            else {
                                asking = id
                                naming = true
                            }
                        }) { Text("Add friend") }
                    }
                }
            }
        }
        error?.let { Text(it.replaceFirstChar(Char::uppercase), color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
fun NameDialog(current: String, onClose: () -> Unit, onSave: suspend (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(current) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Your name") },
        text = {
            OutlinedTextField(
                text, { if (it.short() == it) text = it }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true,
                supportingText = { Text("Everyone nearby with Nexus can see it. Leave it empty to hide it.") },
            )
        },
        confirmButton = { TextButton({ scope.launch { onSave(text) } }) { Text("Save") } },
        dismissButton = { TextButton(onClose) { Text("Cancel") } },
    )
}

@Composable
private fun GatewaySection(gateway: org.nexus.app.core.Gateway?, sharing: Gateway, device: Device, switch: MeshSwitch) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val own by sharing.state.collectAsStateWithLifecycle()
    val using by sharing.using.collectAsStateWithLifecycle()
    var result by remember { mutableStateOf<String?>(null) }
    Section("Internet gateway") {
        if (gateway == null) {
            Text("No gateway in reach.", color = quiet)
        } else {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("Gateway available", fontWeight = FontWeight.Medium)
                if (gateway.trusted) Pill("Friend", R.drawable.ic_lock) else Pill("Unknown", warn = true)
            }
            Fact(gateway.name, if (gateway.hops == 1) "Connected" else "${gateway.hops} phones away")
            Fact("Key", gateway.keyPrefix)
            if (!gateway.usable) Text(if (gateway.trusted) "Move closer to use it: it needs a direct link." else "Only friends of this person can use it.", color = quiet)
        }
        if (using || gateway?.usable == true) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(using, role = Role.Switch) { result = sharing.use(it) },
                Arrangement.SpaceBetween,
                Alignment.CenterVertically,
            ) {
                Text("Use it on this phone", fontWeight = FontWeight.Medium)
                Switch(using, onCheckedChange = null)
            }
        }
        if (using) {
            Text("Set the HTTP proxy of another app, or of a Wi-Fi network, to 127.0.0.1 and port $PROXY_PORT. Secure pages (HTTPS) only.", color = quiet)
            OutlinedButton({
                result = "Checking…"
                scope.launch { result = if (sharing.check()) "It works: a web page answered." else "No answer. Stay close to the gateway and try again." }
            }) { Text("Check connection") }
        }
        result?.let { Text(it) }

        HorizontalDivider()
        if (!own.sharing) {
            Text(
                "Friends next to you can use this phone's internet, up to ${Formatter.formatShortFileSize(context, GATEWAY_BYTES_PER_DAY)} a day each. " +
                    "It uses your data, and websites see your internet address, not theirs. You cannot see what they send.",
                color = quiet,
            )
            Button({ sharing.sharing.value = true }) { Text("Share my internet") }
        } else {
            val status = when {
                switch != MeshSwitch.On -> "Waiting, the mesh is off"
                device.paused -> "Paused while saving battery"
                !own.online -> "Waiting, no internet"
                else -> "On"
            }
            Fact("Sharing my internet", status)
            Fact("Friends using it now", "${own.users}")
            Fact("Passed on today", Formatter.formatShortFileSize(context, own.bytesToday))
            OutlinedButton({ sharing.sharing.value = false }) { Text("Stop sharing") }
        }
    }
}
