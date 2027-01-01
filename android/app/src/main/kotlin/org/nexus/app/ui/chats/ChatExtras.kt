package org.nexus.app.ui.chats

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.launch
import org.nexus.app.core.Chat
import org.nexus.app.core.Message
import org.nexus.app.core.ffi.Media
import org.nexus.app.core.keyPrefix
import org.nexus.app.ui.ChatAvatar
import org.nexus.app.ui.timeLabel

val REACTIONS = listOf("👍", "❤️", "😂", "😮", "😢", "🙏")

/** One line for lists and quotes. */
fun Message.preview() = file?.run {
    when (media) {
        Media.STICKER -> "Sticker"
        Media.GIF -> "GIF"
        null -> voiceMs?.let { "Voice note, ${durationLabel(it.toInt())}" } ?: name
    }
} ?: text

/** Who wrote something, and its beginning. */
@Composable
fun Quote(author: String, text: String, color: Color, modifier: Modifier = Modifier) {
    Row(modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(color, CircleShape))
        Column {
            Text(author, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text, color = color, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A swipe to the right answers a message. The menu offers the same. */
@Composable
fun Modifier.swipeToReply(onReply: () -> Unit): Modifier {
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val reply by rememberUpdatedState(onReply)
    return pointerInput(Unit) {
        val far = 64.dp.toPx()
        fun back() = scope.launch { offset.animateTo(0f) }
        detectHorizontalDragGestures(
            onDragEnd = {
                if (offset.value >= far) reply()
                back()
            },
            onDragCancel = { back() },
        ) { change, by ->
            change.consume()
            scope.launch { offset.snapTo((offset.value + by).coerceIn(0f, far * 1.2f)) }
        }
    }.offset { IntOffset(offset.value.roundToInt(), 0) }
}

@Composable
fun ReactionPicker(mine: String?, onPick: (String) -> Unit) {
    Row(Modifier.padding(horizontal = 8.dp)) {
        REACTIONS.forEach { emoji ->
            Box(
                Modifier.size(48.dp).clip(CircleShape)
                    .background(if (emoji == mine) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .selectable(emoji == mine, role = Role.Button) { onPick(if (emoji == mine) "" else emoji) },
                Alignment.Center,
            ) { Text(emoji, fontSize = 24.sp) }
        }
    }
}

/** Under a message. A tap takes ours back. */
@Composable
fun Reactions(message: Message, friend: String, onTakeBack: () -> Unit) {
    val (mine, theirs) = message.myReaction to message.theirReaction
    if (mine == null && theirs == null) return
    Row(
        Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(mine != null, "Take back your reaction") { onTakeBack() }
            .padding(8.dp, 3.dp)
            .semantics(mergeDescendants = true) { contentDescription = listOfNotNull(mine?.let { "You: $it" }, theirs?.let { "$friend: $it" }).joinToString() },
        Arrangement.spacedBy(4.dp),
    ) { Text(if (mine == theirs) "$mine 2" else listOfNotNull(theirs, mine).joinToString(" "), style = MaterialTheme.typography.labelLarge) }
}

// ---- Looks ----

private enum class Shape { Circles, Waves, Squares, Plus }

/** [hue] null is the friend's own. The position in the list is what gets stored. */
private class Look(val name: String, val hue: Float?, val shape: Shape?)

private val LOOKS = listOf(
    Look("Their own", null, Shape.Circles), Look("Plain", null, null), Look("Ocean", 205f, Shape.Waves),
    Look("Forest", 140f, Shape.Circles), Look("Sunset", 20f, Shape.Plus), Look("Lavender", 265f, Shape.Squares),
)

/** A faint pattern that is always the same for the same key. */
fun Modifier.wallpaper(peerId: String?, choice: Int): Modifier {
    val look = LOOKS.getOrElse(choice) { LOOKS[0] }
    val seed = peerId?.take(15)?.toLong(16) ?: 0
    val own = Random(seed)
    val hue = look.hue ?: (own.nextFloat() * 360)
    val shape = (if (choice == 0) Shape.entries.random(own) else look.shape) ?: return this
    val color = Color.hsl(hue, 0.6f, 0.5f)
    return drawBehind {
        drawRect(color.copy(alpha = 0.05f))
        val random = Random(seed)
        val cell = 56.dp.toPx()
        val line = Stroke(1.5.dp.toPx())
        for (row in 0..(size.height / cell).toInt()) for (column in 0..(size.width / cell).toInt()) {
            val center = Offset((column + 0.2f + 0.6f * random.nextFloat()) * cell, (row + 0.2f + 0.6f * random.nextFloat()) * cell)
            val r = cell * (0.1f + 0.12f * random.nextFloat())
            rotate(random.nextFloat() * 90, center) {
                val faint = color.copy(alpha = 0.16f)
                when (shape) {
                    Shape.Circles -> drawCircle(faint, r, center, style = line)
                    Shape.Squares -> drawRect(faint, center - Offset(r, r), Size(2 * r, 2 * r), style = line)
                    Shape.Waves -> {
                        drawArc(faint, 180f, 180f, false, center - Offset(2 * r, r), Size(2 * r, 2 * r), style = line)
                        drawArc(faint, 0f, 180f, false, center - Offset(0f, r), Size(2 * r, 2 * r), style = line)
                    }
                    Shape.Plus -> {
                        drawLine(faint, center - Offset(r, 0f), center + Offset(r, 0f), line.width)
                        drawLine(faint, center - Offset(0f, r), center + Offset(0f, r), line.width)
                    }
                }
            }
        }
    }
}

private val KEEP = listOf(0 to "Off", 24 to "24 hours", 168 to "7 days")

/** Opens from the title of a chat. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatInfo(chat: Chat, onRename: (String) -> Unit, onKeep: (hours: Int) -> Unit, onWallpaper: (Int) -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ChatAvatar(chat, Modifier.size(72.dp))
                Text(chat.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                if (chat.about.isNotEmpty()) Text(chat.about)
                if (chat.lastSeen != null && !chat.online) Text("Last seen ${timeLabel(chat.lastSeen)}", style = MaterialTheme.typography.bodyMedium)
                if (chat.peerId != null) {
                    var name by rememberSaveable { mutableStateOf(chat.name) }
                    OutlinedTextField(
                        name, { if (it.short() == it) name = it }, Modifier.fillMaxWidth(), label = { Text("Name on this phone") }, singleLine = true,
                        supportingText = { Text("Empty uses the name they chose.") },
                        trailingIcon = { if (name.trim() != chat.name) TextButton({ onRename(name) }) { Text("Save") } },
                    )
                }
                chat.peerId?.let { Text("Key: ${keyPrefix(it)}", style = MaterialTheme.typography.bodyMedium) }
                Text("Disappearing messages", style = MaterialTheme.typography.titleSmall)
                Column(Modifier.selectableGroup()) {
                    KEEP.forEach { (hours, label) ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(chat.keepHours == hours, role = Role.RadioButton) { onKeep(hours) },
                            Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                        ) {
                            RadioButton(chat.keepHours == hours, onClick = null)
                            Text(label)
                        }
                    }
                }
                Text("New messages are deleted from this phone after this time. Your friend's phone keeps its own copy.", style = MaterialTheme.typography.bodySmall)
                Text("Wallpaper", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LOOKS.forEachIndexed { index, look -> FilterChip(chat.wallpaper == index, { onWallpaper(index) }, { Text(look.name) }) }
                }
                Box(Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.background).wallpaper(chat.peerId, chat.wallpaper))
            }
        },
        confirmButton = { TextButton(onClose) { Text("Done") } },
    )
}
