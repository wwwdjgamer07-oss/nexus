package org.nexus.app.ui.chats

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

/** [tags] are in lower case, the name first. */
class OpenMoji(val id: String, val file: String, val category: String, val tags: String) {
    val name get() = tags.substringBefore(',')
}

val OPENMOJI_CATEGORIES = listOf("Smileys", "People", "Animals", "Food", "Travel", "Activities", "Objects", "Symbols", "Flags")

/** Every word has to start one of the tags, so "cat" does not find "education". Null is every category. */
fun List<OpenMoji>.matching(words: String, category: String?): List<OpenMoji> {
    val wanted = words.lowercase().split(' ', ',').filter { it.isNotEmpty() }
    return filter { sticker -> (category == null || sticker.category == category) && wanted.all { " ${sticker.tags}".contains(" $it") } }
}

/** The pack inside the app, see licenses/OPENMOJI-CC-BY-SA-4.0.txt. */
object OpenMojiPack {
    private const val FOLDER = "stickers/openmoji"
    private var all: List<OpenMoji>? = null

    /** In bytes: about 110 thumbnails, several screens. */
    private val thumbnails = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    suspend fun load(context: Context) = all ?: withContext(Dispatchers.IO) {
        val list = JSONArray(context.assets.open("$FOLDER/manifest.json").use { it.readBytes() }.decodeToString())
        List(list.length()) { i -> list.getJSONObject(i).run { OpenMoji(getString("id"), getString("file"), getString("category"), getString("tags")) } }
    }.also { all = it }

    suspend fun content(context: Context, sticker: OpenMoji) = withContext(Dispatchers.IO) { context.assets.open("$FOLDER/${sticker.file}").use { it.readBytes() } }

    fun cached(sticker: OpenMoji): Bitmap? = thumbnails[sticker.id]

    suspend fun thumbnail(context: Context, sticker: OpenMoji): Bitmap? = cached(sticker) ?: withContext(Dispatchers.IO) {
        context.assets.open("$FOLDER/${sticker.file}").use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 }) }
    }?.also { thumbnails.put(sticker.id, it) }
}
