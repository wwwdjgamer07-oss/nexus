package org.nexus.app.ui

import android.text.format.DateUtils
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import org.nexus.app.R
import org.nexus.app.core.DeviceProfile
import org.nexus.app.core.PowerMode
import org.nexus.app.core.Route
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

@Composable
fun RoutePill(route: Route, hops: Int) = when (route) {
    Route.Direct -> Pill("Direct", R.drawable.ic_sent)
    Route.Relayed -> Pill("Relayed, $hops hops", R.drawable.ic_mesh)
    Route.Queued -> Pill("Queued offline", R.drawable.ic_queued, warn = true)
}

val PowerMode.label
    get() = when (this) {
        PowerMode.Conservation -> "Conservation"
        PowerMode.Balanced -> "Balanced"
        PowerMode.HighPerf -> "High performance"
    }

@Composable
fun DeviceBadge(device: DeviceProfile) =
    Pill("${device.tier} · ${device.powerMode.label}", R.drawable.ic_battery, warn = device.paused)

@Composable
fun ConservationBanner(batteryPct: Int, modifier: Modifier = Modifier) {
    Notice("Conservation mode, $batteryPct% battery", "Messages still send. Community AI and background sync are paused.", modifier)
}

@Composable
fun Notice(title: String, text: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .background(palette.warnSurface, RoundedCornerShape(16.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Glyph(R.drawable.ic_battery, null, tint = palette.warn)
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.warn)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = palette.warn)
        }
    }
}

@Composable
fun Avatar(name: String, modifier: Modifier = Modifier) {
    Box(modifier.size(48.dp).background(palette.incoming, CircleShape), Alignment.Center) {
        val initials = name.split(' ').filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1).uppercase() }
        Text(initials, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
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

/** Rounded text field with a send button; the text survives rotation. */
@Composable
fun Composer(
    hint: String,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
) {
    var text by rememberSaveable { mutableStateOf("") }
    val canSend = enabled && text.isNotBlank()
    fun submit() {
        if (canSend) {
            onSend(text)
            text = ""
        }
    }
    Row(modifier.fillMaxWidth().padding(8.dp), Arrangement.spacedBy(8.dp), Alignment.Bottom) {
        TextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            enabled = enabled,
            placeholder = { Text(hint) },
            leadingIcon = leading,
            maxLines = 5,
            shape = RoundedCornerShape(24.dp),
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { submit() }),
            colors = plainFieldColors(),
        )
        IconButton(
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
