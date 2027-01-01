package org.nexus.app.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.nexus.app.core.ffi.StickerRecord

/** Everything the screens need. Functions throw if the change was not saved. */
interface CoreRepository {
    val chats: StateFlow<List<Chat>>

    /** Null until storage is open. */
    val device: StateFlow<Device?>

    /** Null until storage is open. */
    val mesh: StateFlow<MeshState?>

    /** Why storage could not be opened, or null. */
    val startupError: StateFlow<String?>

    /** Preview aid: enters Conservation mode without draining the phone. */
    val simulateLowBattery: MutableStateFlow<Boolean>

    suspend fun markRead(chatId: String)
    suspend fun send(chatId: String, text: String)
    suspend fun sendFile(chatId: String, name: String, content: ByteArray)

    suspend fun sendVoice(chatId: String, durationMs: Int, content: ByteArray)

    /** A small WebP, see `isSafeSticker`. */
    suspend fun sendSticker(chatId: String, content: ByteArray, gif: Boolean)

    /** The user's own collection, newest first. */
    suspend fun stickers(): List<StickerRecord>
    suspend fun stickerContent(id: String): ByteArray
    suspend fun saveSticker(content: ByteArray, gif: Boolean, custom: Boolean)

    /** The one in the collection with this content. */
    suspend fun keptSticker(content: ByteArray): StickerRecord?
    suspend fun removeSticker(id: String)

    /** A file that has arrived completely, or a voice note of ours. */
    suspend fun fileContent(messageId: String): ByteArray

    /** Deletes a received file, or stops sending one. */
    suspend fun removeFile(messageId: String)

    /** Public text to give to a friend. */
    suspend fun contactCode(): String
    suspend fun addContact(code: String, name: String)

    /** What people nearby see. Empty if not set. */
    suspend fun ownName(): String
    suspend fun setOwnName(name: String)

    /** Asks somebody nearby, or accepts if they asked first. */
    suspend fun requestFriend(peerId: String)
    suspend fun declineFriend(peerId: String)
    suspend fun ask(question: String, repo: Repo): Answer
}
