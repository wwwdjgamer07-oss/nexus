package org.nexus.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.nexus.app.core.ffi.isSafeSticker
import org.nexus.app.ui.chats.OPENMOJI_CATEGORIES
import org.nexus.app.ui.chats.OpenMoji
import org.nexus.app.ui.chats.matching
import java.io.File

class OpenMojiTest {
    private val folder = File("src/main/assets/stickers/openmoji")
    private val pack = Regex("""\{"id":"([^"]+)","file":"([^"]+)","category":"([^"]+)","tags":"(.*)"}""").findAll(File(folder, "manifest.json").readText())
        .map { it.destructured.let { (id, file, category, tags) -> OpenMoji(id, file, category, tags) } }.toList()

    @Test
    fun everyStickerCanBeSent() {
        assertEquals(folder.list()!!.toSet() - "manifest.json", pack.map { it.file }.toSet())
        assertEquals(OPENMOJI_CATEGORIES.toSet(), pack.map { it.category }.toSet())
        for (sticker in pack) {
            val content = File(folder, sticker.file).readBytes()
            assertTrue("${sticker.file} ${content.size}", content.size < 20_000 && isSafeSticker(content))
        }
    }

    @Test
    fun searchFindsWordsByTheirStart() {
        assertTrue(pack.matching("Gri fac", null).any { it.name == "grinning face" })
        assertTrue(pack.matching("cat", "Animals").let { found -> found.any { it.name == "cat" } && found.all { it.category == "Animals" } })
        assertTrue(listOf(OpenMoji("1", "1.webp", "Objects", "education")).matching("cat", null).isEmpty())
        assertEquals(pack, pack.matching(" ", null))
    }
}
