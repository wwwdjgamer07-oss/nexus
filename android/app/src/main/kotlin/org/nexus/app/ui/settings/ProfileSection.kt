package org.nexus.app.ui.settings

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.nexus.app.core.ProfileViewModel
import org.nexus.app.core.ffi.ProfileRecord
import org.nexus.app.ui.Avatar
import org.nexus.app.ui.Section
import org.nexus.app.ui.chats.Crop
import org.nexus.app.ui.chats.CropSquare
import org.nexus.app.ui.chats.decodePhoto
import org.nexus.app.ui.chats.drawCropped
import org.nexus.app.ui.chats.short
import org.nexus.app.ui.chats.square
import org.nexus.app.ui.chats.webpUnder
import org.nexus.app.ui.initials

private const val EDGE = 256
private const val MAX_BYTES = 25_000
private const val MAX_ABOUT = 140

private val COLORS = listOf(0xFF2563EB, 0xFF7C3AED, 0xFFDB2777, 0xFFDC2626, 0xFFEA580C, 0xFF16A34A, 0xFF0D9488, 0xFF475569).map(::Color)
private val FACES = listOf("😀", "😎", "🤖", "👻", "🦊", "🐼", "🐯", "🦄", "🌸", "🌈", "⚡", "🔥", "🎧", "⚽", "🎸", "🚀")

/** Initials or an emoji on a color, drawn on this phone. */
fun drawnAvatar(text: String, color: Color): Bitmap = square(EDGE) {
    drawColor(color.toArgb())
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = android.graphics.Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = EDGE * 0.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    drawMiddle(text, paint)
}

private fun Canvas.drawMiddle(text: String, paint: Paint) = drawText(text, EDGE / 2f, EDGE / 2f - (paint.ascent() + paint.descent()) / 2, paint)

@Composable
fun ProfileSection(vm: ProfileViewModel) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }
    val known = profile ?: return
    if (editing) ProfileEditor(known, vm::save) { editing = false }
    Section("Profile") {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Avatar(known.name, Modifier.size(64.dp), known.picture())
            Column(Modifier.weight(1f)) {
                Text(known.name.ifEmpty { "No name yet" }, style = MaterialTheme.typography.titleMedium)
                Text(known.about.ifEmpty { "Nothing about you yet" }, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton({ editing = true }) { Text("Edit") }
        }
        Text(
            "Phones you connect to see your name. Only friends see your picture and the text about you, over an encrypted link when you meet.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ProfileRecord.picture() = remember(this) { avatar?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() } }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileEditor(profile: ProfileRecord, onSave: suspend (ProfileRecord) -> String?, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(profile.name.short()) }
    var about by remember { mutableStateOf(profile.about) }
    var avatar by remember { mutableStateOf(profile.avatar) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var crop by remember { mutableStateOf(Crop()) }
    var color by remember { mutableStateOf(COLORS[0]) }
    /** What is drawn on the color: null for initials. */
    var face by remember { mutableStateOf<String?>(null) }
    var drawing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val pick = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            photo = withContext(Dispatchers.IO) { context.decodePhoto(uri) }
            crop = Crop()
            drawing = false
            error = if (photo == null) "This photo cannot be read." else null
        }
    }
    fun draw() {
        drawing = true
        photo = null
    }
    /** The one that Save would store. */
    suspend fun chosen() = withContext(Dispatchers.Default) {
        val picture = photo?.let { square(EDGE) { drawCropped(it, crop, EDGE.toFloat()) } } ?: if (drawing) drawnAvatar(face ?: initials(name), color) else null
        picture?.webpUnder(MAX_BYTES) ?: avatar
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Your profile") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                val cropping = photo
                if (cropping != null) CropSquare(cropping, crop, { crop = it }, 1f..4f)
                else Box(Modifier.fillMaxWidth(), Alignment.Center) {
                    val drawn = remember(drawing, face, name, color) { if (drawing) drawnAvatar(face ?: initials(name), color).asImageBitmap() else null }
                    Avatar(name, Modifier.size(96.dp), drawn ?: profile.copy(avatar = avatar).picture())
                }
                Row {
                    TextButton({ pick.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }) { Text("Choose photo") }
                    TextButton({ avatar = null; photo = null; drawing = false }, enabled = avatar != null || photo != null || drawing) { Text("Remove") }
                }
                FlowRow {
                    COLORS.forEachIndexed { index, it ->
                        Box(Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button) { color = it; draw() }.semantics { contentDescription = "Color ${index + 1}" }, Alignment.Center) {
                            Box(Modifier.size(if (drawing && it == color) 36.dp else 26.dp).background(it, CircleShape))
                        }
                    }
                }
                FlowRow {
                    Box(Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button) { face = null; draw() }.semantics { contentDescription = "Initials" }, Alignment.Center) { Text("Ab") }
                    FACES.forEach { Box(Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button) { face = it; draw() }, Alignment.Center) { Text(it, fontSize = 24.sp) } }
                }
                OutlinedTextField(name, { if (it.short() == it) name = it }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true)
                OutlinedTextField(about, { about = it.take(MAX_ABOUT) }, Modifier.fillMaxWidth(), label = { Text("About") }, maxLines = 3)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton({
                scope.launch {
                    error = onSave(ProfileRecord(name, about, chosen()))?.replaceFirstChar(Char::uppercase)
                    if (error == null) onClose()
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClose) { Text("Cancel") } },
    )
}
