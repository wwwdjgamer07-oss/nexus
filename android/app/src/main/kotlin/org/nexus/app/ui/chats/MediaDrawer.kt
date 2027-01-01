package org.nexus.app.ui.chats

import android.graphics.Paint
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.widget.ImageView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.nexus.app.core.StickersViewModel
import org.nexus.app.core.ffi.StickerRecord
import org.nexus.app.ui.plainFieldColors

/** Loads once per [key]. [onLoaded] gets null if it cannot be shown. */
@Composable
fun StickerImage(key: String, description: String, modifier: Modifier, playing: Boolean = true, onLoaded: (Drawable?) -> Unit = {}, load: suspend () -> ByteArray) {
    val drawable by produceState<Drawable?>(null, key) {
        value = withContext(Dispatchers.IO) {
            try {
                decodeSticker(load())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null // deleted meanwhile
            }
        }
        onLoaded(value)
    }
    // Screen readers ignore what is said on the AndroidView itself.
    Box(modifier.semantics { contentDescription = description }) {
        AndroidView(
            { ImageView(it).apply { scaleType = ImageView.ScaleType.FIT_CENTER } },
            Modifier.fillMaxSize(),
            onReset = { it.setImageDrawable(null) },
        ) { view ->
            if (view.drawable !== drawable) view.setImageDrawable(drawable)
            if (Build.VERSION.SDK_INT >= 28) (drawable as? AnimatedImageDrawable)?.run { if (playing) start() else stop() }
        }
    }
}

/** Below the message field. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MediaDrawer(vm: StickersViewModel, onEmoji: (String) -> Unit, onSend: suspend (content: ByteArray, gif: Boolean) -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun act(action: suspend () -> Unit) {
        scope.launch {
            error = try {
                action()
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) { // whatever the gallery throws
                (e.message ?: e.toString()).replaceFirstChar(Char::uppercase)
            }
        }
    }
    LaunchedEffect(Unit) { vm.refresh() }
    // Searching needs the keyboard as well, and small phones have little room left.
    val typing = WindowInsets.isImeVisible
    Column(Modifier.fillMaxWidth().height(if (typing) 200.dp else 360.dp)) {
        if (!typing) PrimaryTabRow(tab) {
            listOf("Emoji", "Stickers", "GIFs").forEachIndexed { index, name -> Tab(tab == index, { tab = index; error = null }, text = { Text(name) }) }
        }
        error?.let { Text(it, Modifier.padding(12.dp, 4.dp), color = MaterialTheme.colorScheme.error) }
        when (tab) {
            0 -> EmojiGrid(onEmoji)
            1 -> StickerTab(vm, ::act, onSend)
            else -> GifTab(vm, ::act, onSend)
        }
    }
}

private val EMOJI_BLOCKS = listOf(
    0x1F600..0x1F64F, 0x1F910..0x1F93A, 0x1F970..0x1F97A, 0x1F9D0..0x1F9DF, 0x1F440..0x1F4A9, 0x1FAE0..0x1FAF8, 0x1F400..0x1F43F,
    0x1F980..0x1F9CC, 0x1F330..0x1F37F, 0x1F950..0x1F96F, 0x1F380..0x1F3CF, 0x1F680..0x1F6C5, 0x1F300..0x1F32C, 0x1F4AA..0x1F4FF,
    0x1F500..0x1F53D, 0x2600..0x26FF, 0x2700..0x27BF,
)

/** Every emoji that this phone can draw, so none shows up as a box. */
private fun phoneEmoji(): List<String> {
    val paint = Paint()
    val simple = EMOJI_BLOCKS.flatMap { it }.map { String(Character.toChars(it)) + if (it < 0x1F000) "\uFE0F" else "" }
    val letters = 0x1F1E6..0x1F1FF
    val flags = letters.flatMap { a -> letters.map { b -> String(Character.toChars(a)) + String(Character.toChars(b)) } }
    return (listOf("❤️") + simple + flags).distinct().filter(paint::hasGlyph)
}

@Composable
private fun EmojiGrid(onEmoji: (String) -> Unit) {
    val emoji by produceState(emptyList<String>()) { value = withContext(Dispatchers.Default) { phoneEmoji() } }
    LazyVerticalGrid(GridCells.Adaptive(48.dp), Modifier.fillMaxSize()) {
        items(emoji, key = { it }) { Box(Modifier.size(48.dp).clickable(role = Role.Button) { onEmoji(it) }, Alignment.Center) { Text(it, fontSize = 26.sp) } }
    }
}

private fun LazyGridScope.heading(text: String) = item(span = { GridItemSpan(maxLineSpan) }) {
    Text(text, Modifier.padding(4.dp, 8.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun LazyGridScope.kept(vm: StickersViewModel, stickers: List<StickerRecord>, onTap: (StickerRecord) -> Unit, onHold: (StickerRecord) -> Unit) =
    items(stickers, key = { it.id }) { sticker ->
        StickerImage(
            sticker.id, if (sticker.gif) "GIF" else "Sticker",
            Modifier.size(84.dp).padding(4.dp).combinedClickable(onLongClick = { onHold(sticker) }, onLongClickLabel = "Remove", onClickLabel = "Send") { onTap(sticker) },
        ) { vm.content(sticker.id) }
    }

@Composable
private fun RemoveDialog(sticker: StickerRecord?, onRemove: (StickerRecord) -> Unit, onClose: () -> Unit) {
    if (sticker != null) AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Remove this ${if (sticker.gif) "GIF" else "sticker"}?") },
        text = { Text("It leaves your collection. Chats keep theirs.") },
        confirmButton = { TextButton({ onRemove(sticker); onClose() }) { Text("Remove") } },
        dismissButton = { TextButton(onClose) { Text("Cancel") } },
    )
}

@Composable
private fun StickerTab(vm: StickersViewModel, act: (suspend () -> Unit) -> Unit, onSend: suspend (ByteArray, Boolean) -> Unit) {
    val context = LocalContext.current
    val all by vm.kept.collectAsStateWithLifecycle()
    var photo by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var removing by remember { mutableStateOf<StickerRecord?>(null) }
    val pick = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) act { photo = withContext(Dispatchers.IO) { context.decodePhoto(uri) } ?: throw IOException("this photo cannot be read") }
    }
    photo?.let { StickerMaker(it, { content -> vm.save(content, gif = false, custom = true) }) { photo = null } }
    RemoveDialog(removing, { act { vm.remove(it.id) } }) { removing = null }
    val send = { sticker: StickerRecord -> act { onSend(vm.content(sticker.id), false) } }
    fun LazyGridScope.collection() {
        item(span = { GridItemSpan(maxLineSpan) }) { TextButton({ pick.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }) { Text("Make a sticker from a photo") } }
        val (custom, favorites) = all.filter { !it.gif }.partition { it.custom }
        if (custom.isNotEmpty()) heading("Your stickers")
        kept(vm, custom, send) { removing = it }
        if (favorites.isNotEmpty()) heading("Favorites")
        kept(vm, favorites, send) { removing = it }
        heading("Starter pack")
        items(STARTER_PACK, key = { it.second }) { (emoji, caption) ->
            val picture = remember { starterSticker(emoji, caption, 168).asImageBitmap() }
            Image(picture, caption, Modifier.size(84.dp).padding(4.dp).clickable(onClickLabel = "Send", role = Role.Button) {
                act { onSend(withContext(Dispatchers.Default) { starterSticker(emoji, caption).toSticker() }, false) }
            })
        }
        heading("OpenMoji")
    }
    var words by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    val pack by produceState(emptyList<OpenMoji>()) { value = OpenMojiPack.load(context) }
    val found = remember(pack, words, category) { pack.matching(words, category) }
    val grid = rememberLazyGridState()
    TextField(
        words, { words = it.take(40) }, Modifier.fillMaxWidth(),
        placeholder = { Text("Search OpenMoji") }, singleLine = true, colors = plainFieldColors(),
        trailingIcon = { if (words.isNotEmpty()) TextButton({ words = "" }) { Text("Clear") } },
    )
    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(listOf(null) + OPENMOJI_CATEGORIES) { FilterChip(it == category, { category = it }, { Text(it ?: "All") }) }
    }
    LaunchedEffect(words, category) { grid.scrollToItem(0) }
    LazyVerticalGrid(GridCells.Adaptive(84.dp), Modifier.fillMaxSize().padding(horizontal = 8.dp), grid) {
        if (words.isBlank() && category == null) collection()
        if (pack.isNotEmpty() && found.isEmpty()) heading("Nothing found. Tags are in English.")
        items(found, key = { "openmoji " + it.id }, contentType = { "openmoji" }) { sticker ->
            val picture by produceState(OpenMojiPack.cached(sticker), sticker.id) { value = OpenMojiPack.thumbnail(context, sticker) }
            Box(
                Modifier.size(84.dp).padding(4.dp).clickable(onClickLabel = "Send", role = Role.Button) { act { onSend(OpenMojiPack.content(context, sticker), false) } }
                    .semantics { contentDescription = sticker.name },
            ) { picture?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize()) } }
        }
    }
}

@Composable
private fun GifTab(vm: StickersViewModel, act: (suspend () -> Unit) -> Unit, onSend: suspend (ByteArray, Boolean) -> Unit) {
    val context = LocalContext.current
    val all by vm.kept.collectAsStateWithLifecycle()
    var removing by remember { mutableStateOf<StickerRecord?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun work(action: suspend () -> Unit) = act {
        busy = true
        try {
            action()
        } finally {
            busy = false
        }
    }
    val pick = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) work {
            val content = withContext(Dispatchers.IO) { gifToWebp(context.readFile(uri, 20_000_000)) }
            vm.save(content, gif = true, custom = true)?.let { throw IOException(it) }
        }
    }
    RemoveDialog(removing, { act { vm.remove(it.id) } }) { removing = null }
    LazyVerticalGrid(GridCells.Adaptive(84.dp), Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            TextButton({ pick.launch(PickVisualMediaRequest(PickVisualMedia.SingleMimeType("image/gif"))) }, enabled = !busy) { Text(if (busy) "Working…" else "Add a GIF from this phone") }
        }
        val gifs = all.filter { it.gif }
        kept(vm, gifs, { act { onSend(vm.content(it.id), true) } }) { removing = it }
        if (gifs.isEmpty()) heading("Your GIFs appear here. Hold a GIF in a chat to keep it.")
    }
}
