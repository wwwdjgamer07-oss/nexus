package org.nexus.app.ui

import android.graphics.BitmapFactory
import android.text.format.DateUtils
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.nexus.app.R
import org.nexus.app.core.Chat
import org.nexus.app.core.Device
import org.nexus.app.core.Route
import org.nexus.app.core.ffi.DeviceTier
import org.nexus.app.core.ffi.PowerMode
import org.nexus.app.mesh.RelayState
import org.nexus.app.ui.theme.palette

@Composable
fun Glyph(@DrawableRes icon: Int, description: String?, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
    Icon(painterResource(icon), description, modifier, tint)

@Composable
fun Pill(text: String, @DrawableRes icon: Int? = null, warn: Boolean = false) {
    val content = if (warn) palette.warn else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier
            .background(if (warn) palette.warnSurface else palette.incoming, CircleShape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Glyph(icon, null, Modifier.size(12.dp), content)
        Text(text, style = MaterialTheme.typography.labelMedium, color = content, maxLines = 1)
    }
}

/** How messages reach the friend right now. [failing] means that the last try over the internet failed. */
fun transportLabel(route: Route, onWifi: Boolean, relay: RelayState, failing: Boolean) = when (route) {
    Route.Direct -> if (onWifi) "Mesh · Wi-Fi" else "Mesh · BT"
    Route.Relayed -> "Mesh · via another phone"
    Route.Switching -> "Switching to Internet…"
    Route.Internet -> if (failing) "Waiting for Internet" else if (relay == RelayState.Friend) "Via Friend's Gateway" else "Internet Relay (DHT)"
    Route.Queued -> when (relay) {
        RelayState.Off -> "DHT Off"
        RelayState.Paused -> "DHT paused, saving battery"
        else -> "Waiting for Internet"
    }
}

@Composable
fun RoutePill(route: Route) = when (route) {
    Route.Direct -> Pill("Direct", R.drawable.ic_sent)
    Route.Relayed -> Pill("Relayed", R.drawable.ic_mesh)
    Route.Switching -> Pill("Switching…", R.drawable.ic_mesh)
    Route.Internet -> Pill("Over the internet", R.drawable.ic_lock)
    Route.Queued -> Pill("Queued offline", R.drawable.ic_queued, warn = true)
}

val PowerMode.label
    get() = when (this) {
        PowerMode.CONSERVATION -> "Conservation"
        PowerMode.BALANCED -> "Balanced"
        PowerMode.HIGH_PERF -> "High performance"
    }

val DeviceTier.label
    get() = when (this) {
        DeviceTier.LOW -> "Low"
        DeviceTier.MID -> "Mid"
        DeviceTier.HIGH -> "High"
    }

@Composable
fun DeviceBadge(device: Device) =
    Pill("${device.profile.deviceTier.label} · ${device.profile.powerMode.label}", R.drawable.ic_battery, warn = device.paused)

@Composable
fun ConservationBanner(device: Device, modifier: Modifier = Modifier) {
    val reason = if (device.readings.throttled) "phone is hot" else "${device.readings.batteryPct}% battery"
    Notice("Conservation mode, $reason", "Messages still send, but finding devices takes longer. Wi-Fi Direct, Wi-Fi Aware and Community AI are paused.", modifier)
}

@Composable
fun Notice(
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int = R.drawable.ic_battery,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .background(palette.warnSurface, RoundedCornerShape(16.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Glyph(icon, null, tint = palette.warn)
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.warn)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = palette.warn)
            action?.invoke()
        }
    }
}

enum class MeshSwitch { Off, On, Denied }

@Composable
fun MeshOffNotice(state: MeshSwitch, onTurnOn: () -> Unit, modifier: Modifier = Modifier) = when (state) {
    MeshSwitch.On -> Unit
    MeshSwitch.Off -> Notice("Mesh is off", "Messages wait on this phone.", modifier, R.drawable.ic_mesh) {
        TextButton(onTurnOn) { Text("Turn on") }
    }
    MeshSwitch.Denied -> Notice(
        "Nexus may not find nearby devices",
        "Allow it for Nexus in the phone's settings, under app permissions.",
        modifier,
        R.drawable.ic_mesh,
    ) { TextButton(onTurnOn) { Text("Try again") } }
}

/** Whole characters, also if the name starts with an emoji. */
fun initials(name: String) = name.split(' ').filter { it.isNotEmpty() }.take(2).joinToString("") { String(Character.toChars(it.codePointAt(0))).uppercase() }

/** A size in [modifier] wins. */
@Composable
fun Avatar(name: String, modifier: Modifier = Modifier, picture: ImageBitmap? = null) {
    Box(modifier.size(48.dp).clip(CircleShape).background(palette.incoming), Alignment.Center) {
        if (picture != null) Image(picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(initials(name), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** Pictures of friends, each loaded once. */
class Avatars(private val load: suspend (peerId: String) -> ByteArray?) {
    private val kept = LruCache<String, ImageBitmap>(64)

    fun cached(avatarId: String): ImageBitmap? = kept[avatarId]

    suspend fun get(peerId: String, avatarId: String) = cached(avatarId) ?: withContext(Dispatchers.IO) {
        // Checked by the core when it arrived.
        load(peerId)?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }?.asImageBitmap()
    }?.also { kept.put(avatarId, it) }
}

private val Online = Color(0xFF22C55E)

val LocalAvatars = staticCompositionLocalOf { Avatars { null } }

/** With a green dot while the friend has Nexus open. */
@Composable
fun ChatAvatar(chat: Chat, modifier: Modifier = Modifier) {
    val avatars = LocalAvatars.current
    val (peerId, avatarId) = chat.peerId to chat.avatarId
    val picture by produceState(avatarId?.let(avatars::cached), avatarId) {
        value = if (peerId == null || avatarId == null) null else avatars.get(peerId, avatarId)
    }
    Box {
        Avatar(chat.name, modifier, picture)
        if (chat.online) Box(
            Modifier.align(Alignment.BottomEnd).size(14.dp).background(MaterialTheme.colorScheme.surface, CircleShape).padding(2.dp)
                .background(Online, CircleShape).semantics { contentDescription = "Online" },
        )
    }
}

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)

/** Titled group on a surface. */
@Composable
fun Section(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
fun Fact(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp)) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Medium)
    }
}

// Always fits the core's 64 KiB message limit: a UTF-16 unit takes at most 3 bytes.
private const val MAX_CHARS = 20_000

/** Rounded text field with a send button. The text stays until [onSend] returns true. */
@Composable
fun Composer(
    hint: String,
    onSend: suspend (String) -> Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    /** In place of the send button while there is no text. */
    whenEmpty: (@Composable () -> Unit)? = null,
    /** Goes in where the cursor is. */
    insert: Flow<String> = emptyFlow(),
    onFocus: () -> Unit = {},
    /** Each change by the user, and whether there is text now. */
    onType: (Boolean) -> Unit = {},
) {
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    val text = field.text
    LaunchedEffect(insert) {
        insert.collect {
            val (start, end) = field.selection.min to field.selection.max
            val now = field.text
            if (now.length + it.length <= MAX_CHARS) field = TextFieldValue(now.replaceRange(start, end, it), TextRange(start + it.length))
        }
    }
    val scope = rememberCoroutineScope()
    var sending by remember { mutableStateOf(false) }
    val canSend = enabled && !sending && text.isNotBlank()
    fun submit() {
        if (canSend) {
            sending = true
            scope.launch {
                val sent = text
                // Keep anything typed while this was being saved.
                if (onSend(sent)) field = field.text.removePrefix(sent).let { TextFieldValue(it, TextRange(it.length)) }
                sending = false
            }
        }
    }
    Row(modifier.fillMaxWidth().padding(8.dp), Arrangement.spacedBy(8.dp), Alignment.Bottom) {
        leading?.invoke()
        TextField(
            value = field,
            onValueChange = {
                if (it.text != text) onType(it.text.isNotBlank())
                field = if (it.text.length <= MAX_CHARS) it else TextFieldValue(it.text.take(MAX_CHARS), TextRange(MAX_CHARS))
            },
            modifier = Modifier.weight(1f).onFocusChanged { if (it.isFocused) onFocus() },
            enabled = enabled,
            placeholder = { Text(hint) },
            maxLines = 5,
            shape = RoundedCornerShape(24.dp),
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { submit() }),
            colors = plainFieldColors(),
        )
        if (text.isBlank() && whenEmpty != null) whenEmpty() else IconButton(
            onClick = ::submit,
            modifier = Modifier.padding(bottom = 4.dp).size(48.dp),
            enabled = canSend,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                disabledContainerColor = palette.incoming,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        ) { Icon(painterResource(R.drawable.ic_send), "Send", Modifier.size(20.dp)) }
    }
}

@Composable
fun plainFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = palette.incoming,
    unfocusedContainerColor = palette.incoming,
    disabledContainerColor = palette.incoming,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent,
)

/** "14:05" today, otherwise a short date, in the phone's own format. */
@Composable
fun timeLabel(at: Long): String {
    val flags = if (DateUtils.isToday(at)) DateUtils.FORMAT_SHOW_TIME else DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH
    return DateUtils.formatDateTime(LocalContext.current, at, flags)
}

/** One cell per square, with the empty border that scanners need. */
fun qrSquares(text: String): BitMatrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 4))

/** Black on white in both themes, because many cameras cannot read it otherwise. */
@Composable
fun QrCode(text: String, description: String, size: Dp = 220.dp) {
    val code = remember(text) { qrSquares(text) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.size(size).semantics {
                contentDescription = description
                role = Role.Image
            },
        ) {
            drawRect(Color.White)
            // Whole pixels, or thin lines show between the squares.
            val cell = (this.size.width / code.width).toInt().toFloat()
            val edge = (this.size.width - cell * code.width) / 2
            for (y in 0 until code.height) for (x in 0 until code.width) {
                if (code[x, y]) drawRect(Color.Black, Offset(edge + x * cell, edge + y * cell), Size(cell, cell))
            }
        }
    }
}
