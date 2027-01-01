package org.nexus.app.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.nexus.app.core.ffi.Privacy
import org.nexus.app.core.ffi.ProfileRecord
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

    /** [replyTo] is a message of the same chat. */
    suspend fun send(chatId: String, text: String, replyTo: String? = null)

    /** From a link or a QR code, which may say a [name]. Stays [Chat.pending] unless the user [confirmed] it in the app. Returns the chat. */
    suspend fun addInvited(code: String, name: String, confirmed: Boolean): String

    /** Empty goes back to what they call themselves. */
    suspend fun renameFriend(peerId: String, name: String)

    /** Empty takes it back. */
    suspend fun react(messageId: String, emoji: String)
    suspend fun star(messageId: String, on: Boolean)

    /** From all chats, newest first. */
    suspend fun starred(): List<Starred>

    /** Only on this phone, like the two below. Null unpins. */
    suspend fun pin(chatId: String, messageId: String?)
    suspend fun setWallpaper(chatId: String, wallpaper: Int)
    suspend fun setKeepHours(chatId: String, hours: Int)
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

    /** Null until storage is open. */
    val privacy: StateFlow<Privacy?>
    suspend fun setPrivacy(privacy: Privacy)

    /** The chat in which the user is typing right now. */
    suspend fun setTyping(chatId: String?)

    /** Null until storage is open. People nearby see the name, friends also the rest. */
    val profile: StateFlow<ProfileRecord?>
    suspend fun setOwnName(name: String)
    suspend fun setProfile(profile: ProfileRecord)
    suspend fun avatar(peerId: String): ByteArray?

    /** Asks somebody nearby, or accepts if they asked first. */
    suspend fun requestFriend(peerId: String)
    suspend fun declineFriend(peerId: String)
    suspend fun ask(question: String, repo: Repo): Answer
}
