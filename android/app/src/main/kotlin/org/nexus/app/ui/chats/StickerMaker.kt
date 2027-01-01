package org.nexus.app.ui.chats

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Below 1 the whole photo fits, with clear edges. */
private val ZOOM = 0.5f..4f

/** Move with one finger, zoom with two or with the slider. */
@Composable
fun CropSquare(photo: Bitmap, crop: Crop, onCrop: (Crop) -> Unit, zoom: ClosedFloatingPointRange<Float> = ZOOM, caption: String = "") {
    val current by androidx.compose.runtime.rememberUpdatedState(crop)
    val change by androidx.compose.runtime.rememberUpdatedState(onCrop)
    // The photo cannot be pushed out of the square.
    fun limited(scale: Float, x: Float, y: Float): Crop {
        val short = minOf(photo.width, photo.height).toFloat()
        val s = scale.coerceIn(zoom)
        fun room(side: Int) = kotlin.math.abs(side / short * s - 1) / 2
        return Crop(s, x.coerceIn(-room(photo.width), room(photo.width)), y.coerceIn(-room(photo.height), room(photo.height)))
    }
    Canvas(
        Modifier
            .fillMaxWidth()
            .widthIn(max = 320.dp)
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .semantics { contentDescription = "Your photo. Drag to move it." }
            .pointerInput(photo) {
                detectTransformGestures { _, pan, by, _ -> change(limited(current.scale * by, current.x + pan.x / size.width, current.y + pan.y / size.width)) }
            },
    ) {
        drawIntoCanvas {
            it.nativeCanvas.drawCropped(photo, crop, size.width)
            it.nativeCanvas.drawCaption(caption, size.width)
        }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Text("Zoom")
        Slider(crop.scale, { onCrop(limited(it, crop.x, crop.y)) }, Modifier.weight(1f).semantics { contentDescription = "Zoom" }, valueRange = zoom)
    }
}

@Composable
fun StickerMaker(photo: Bitmap, onSave: suspend (ByteArray) -> String?, onClose: () -> Unit) {
    var crop by remember { mutableStateOf(Crop()) }
    var caption by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("New sticker") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                CropSquare(photo, crop, { crop = it }, caption = caption)
                OutlinedTextField(caption, { caption = it.take(30) }, Modifier.fillMaxWidth(), label = { Text("Caption (optional)") }, singleLine = true)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton({
                saving = true
                scope.launch {
                    val content = withContext(Dispatchers.Default) {
                        square(STICKER_EDGE) {
                            drawCropped(photo, crop, STICKER_EDGE.toFloat())
                            drawCaption(caption.trim(), STICKER_EDGE.toFloat())
                        }.toSticker()
                    }
                    error = onSave(content)
                    saving = false
                    if (error == null) onClose()
                }
            }, enabled = !saving) { Text("Save") }
        },
        dismissButton = { TextButton(onClose) { Text("Cancel") } },
    )
}
