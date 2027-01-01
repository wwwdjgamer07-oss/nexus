package org.nexus.app.ui.share

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.delay
import org.nexus.app.NexusApplication
import org.nexus.app.R
import org.nexus.app.mesh.granted
import org.nexus.app.mesh.wifiPermission
import org.nexus.app.share.GuestMessage
import org.nexus.app.share.Hotspot
import org.nexus.app.share.LocalSharing
import org.nexus.app.share.Reach
import org.nexus.app.share.localHotspot
import org.nexus.app.share.wifiQr
import org.nexus.app.ui.Composer
import org.nexus.app.ui.Fact
import org.nexus.app.ui.Glyph
import org.nexus.app.ui.Notice
import org.nexus.app.ui.Section
import org.nexus.app.ui.theme.palette
import kotlin.time.Duration.Companion.seconds

/** A web page for people without Nexus. It exists only while this screen is open and the phone is not saving power. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareScreen(saving: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as NexusApplication
    val sharing = remember { LocalSharing(app) }
    val urls by sharing.urls.collectAsStateWithLifecycle()
    val messages by sharing.room.messages.collectAsStateWithLifecycle()
    var wanted by remember { mutableStateOf(false) }
    var hotspot by remember { mutableStateOf<Hotspot>(Hotspot.Off) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(saving) { if (!saving) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { sharing.run() } }
    LaunchedEffect(saving, wanted) {
        if (saving || !wanted) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                // Wi-Fi Direct and Aware would fight over the radio. Give them a moment to let go.
                app.hotspot.value = true
                hotspot = Hotspot.Starting
                delay(1.seconds)
                localHotspot(app).collect {
                    hotspot = it
                    if (it is Hotspot.Failed) wanted = false
                }
            } finally {
                app.hotspot.value = false
                if (hotspot !is Hotspot.Failed) hotspot = Hotspot.Off
            }
        }
    }
    val view = LocalView.current
    DisposableEffect(view) {
        // The page goes away with the screen, so the phone must not fall asleep.
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (context.granted(wifiPermission)) wanted = true
        else hotspot = Hotspot.Failed("Nexus may not use Wi-Fi. Allow it in the phone's settings, or turn on the hotspot there.")
    }
    val startHotspot = {
        // Android 12 only offers precise location together with approximate.
        if (context.granted(wifiPermission)) wanted = true
        else ask.launch(listOfNotNull(wifiPermission, Manifest.permission.ACCESS_COARSE_LOCATION.takeIf { wifiPermission == Manifest.permission.ACCESS_FINE_LOCATION }).toTypedArray())
    }

    val list = rememberLazyListState()
    LaunchedEffect(messages.lastOrNull()?.id) { if (messages.isNotEmpty()) list.animateScrollToItem(list.layoutInfo.totalItemsCount.coerceAtLeast(1) - 1) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Share Nexus offline", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = { IconButton(onBack) { Glyph(R.drawable.ic_back, "Back", tint = MaterialTheme.colorScheme.onSurface) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        bottomBar = {
            Surface {
                Composer("Message to everyone on the page", { sharing.room.post("Host", it, host = true) }, Modifier.navigationBarsPadding().imePadding(), enabled = !saving)
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            state = list,
            contentPadding = PaddingValues(16.dp, 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "access") {
                if (saving) Notice("Sharing is off while saving battery", "Charge the phone or let it cool down to share again.")
                else Access(urls, hotspot, startHotspot, canDownload = sharing.apk != null)
            }
            item(key = "about") {
                Section("Guest chat") {
                    Text(
                        "Guests can write here from their browser. This chat is not end-to-end encrypted, and nobody checks who the guests are. " +
                            "They cannot see your other chats. Leaving this screen closes the page and deletes these messages.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(messages, key = { it.id }) { GuestBubble(it) }
        }
    }
}

@Composable
private fun Access(urls: Map<Reach, String>, hotspot: Hotspot, onHotspot: () -> Unit, canDownload: Boolean) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    if (hotspot is Hotspot.Failed) Notice("The hotspot did not start", hotspot.reason, icon = R.drawable.ic_mesh)
    val own = hotspot as? Hotspot.On
    if (own != null) {
        Section("1. Join this Wi-Fi") {
            QrCode(wifiQr(own.ssid, own.password), "QR code to join the hotspot")
            Fact("Name", own.ssid)
            SelectionContainer { Fact("Password", own.password) }
        }
    }
    // The address on the usual Wi-Fi would not help guests on the hotspot.
    val reach = listOf(Reach.Hotspot, Reach.Wifi, Reach.Direct).find { it in urls && (own == null || it == Reach.Hotspot) }
    val url = urls[reach]
    Section(if (own != null) "2. Open this page" else "Open this page") {
        if (url != null) {
            QrCode(url, "QR code of the page")
            SelectionContainer { Text(url, fontWeight = FontWeight.Medium) }
            Text(
                (if (canDownload) "It has a chat and the Nexus app to download. " else "It has a chat. This installation of Nexus cannot be passed on. ") +
                    when {
                        own != null -> "If it does not open, turn off mobile data on the other phone."
                        reach == Reach.Hotspot -> "The other phone must join this phone's hotspot."
                        reach == Reach.Direct -> "Only phones linked to this one over Wi-Fi Direct can open it. Start a hotspot for others."
                        else -> "The other phone must be on the same Wi-Fi network as this one."
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(if (own != null || hotspot == Hotspot.Starting) "Starting…" else "This phone is not on a Wi-Fi network. Start a hotspot that others can join. It has no internet.")
        }
        if (own == null) {
            val starting = hotspot == Hotspot.Starting
            val label = if (starting) "Starting hotspot…" else "Start hotspot"
            if (url == null) Button(onHotspot, enabled = !starting) { Text(label) } else TextButton(onHotspot, enabled = !starting) { Text(label) }
        }
    }
}

/** Black on white in both themes, because many cameras cannot read it otherwise. */
@Composable
private fun QrCode(text: String, description: String) {
    val code = remember(text) { QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 4)) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.size(220.dp).semantics {
                contentDescription = description
                role = Role.Image
            },
        ) {
            drawRect(Color.White)
            // Whole pixels, or thin lines show between the squares.
            val cell = (size.width / code.width).toInt().toFloat()
            val edge = (size.width - cell * code.width) / 2
            for (y in 0 until code.height) for (x in 0 until code.width) {
                if (code[x, y]) drawRect(Color.Black, Offset(edge + x * cell, edge + y * cell), Size(cell, cell))
            }
        }
    }
}

@Composable
private fun GuestBubble(message: GuestMessage) = Column(Modifier.fillMaxWidth(), horizontalAlignment = if (message.host) Alignment.End else Alignment.Start) {
    val content = if (message.host) Color.White else MaterialTheme.colorScheme.onSurface
    Column(Modifier.background(if (message.host) palette.outgoing else palette.incoming, RoundedCornerShape(16.dp)).padding(12.dp, 8.dp)) {
        Text(if (message.host) "You" else "${message.name} (guest)", style = MaterialTheme.typography.labelMedium, color = content)
        Text(message.text, color = content)
    }
}
