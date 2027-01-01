package org.nexus.app.core

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.nexus.app.core.ffi.Privacy
import org.nexus.app.core.ffi.ProfileRecord
import org.nexus.app.core.ffi.StickerRecord
import org.nexus.app.ui.chats.ContactDraft

/** Finishes even if the screen closes. Returns why it failed, or null. */
private suspend fun ViewModel.attempt(action: suspend () -> Unit): String? = viewModelScope.async {
    try {
        action()
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        e.message ?: e.toString()
    }
}.await()

class DeviceViewModel(private val core: CoreRepository) : ViewModel() {
    val device = core.device
    val startupError = core.startupError
    val simulateLowBattery = core.simulateLowBattery.asStateFlow()

    fun simulateLowBattery(on: Boolean) {
        core.simulateLowBattery.value = on
    }
}

/** The user's stickers and GIFs, and those in chats. */
class StickersViewModel(private val core: CoreRepository) : ViewModel() {
    val kept = MutableStateFlow<List<StickerRecord>>(emptyList())

    suspend fun refresh() {
        attempt { kept.value = core.stickers() }
    }

    suspend fun content(id: String) = core.stickerContent(id)

    suspend fun inChat(messageId: String) = core.fileContent(messageId)

    suspend fun keptFromChat(messageId: String) = core.keptSticker(inChat(messageId))

    suspend fun save(content: ByteArray, gif: Boolean, custom: Boolean) = attempt {
        core.saveSticker(content, gif, custom)
        kept.value = core.stickers()
    }

    suspend fun remove(id: String) {
        core.removeSticker(id)
        refresh()
    }

    suspend fun send(chatId: String, content: ByteArray, gif: Boolean) = attempt { core.sendSticker(chatId, content, gif) }
}

class ChatsViewModel(private val core: CoreRepository) : ViewModel() {
    private val _query = MutableStateFlow("")
    val query = _query.asStateFlow()

    /** Every chat, for the open conversation. */
    val chats = core.chats

    /** Chats matching the search, most recent first. */
    val results = combine(core.chats, _query, ::searchChats)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), searchChats(core.chats.value, ""))

    fun search(text: String) {
        _query.value = text
    }

    fun markRead(chatId: String) {
        viewModelScope.launch { attempt { core.markRead(chatId) } }
    }

    suspend fun send(chatId: String, text: String, replyTo: String?) = attempt { core.send(chatId, text.trim(), replyTo) }

    suspend fun react(messageId: String, emoji: String) = attempt { core.react(messageId, emoji) }

    suspend fun star(messageId: String, on: Boolean) = attempt { core.star(messageId, on) }

    suspend fun starred() = core.starred()

    suspend fun pin(chatId: String, messageId: String?) = attempt { core.pin(chatId, messageId) }

    suspend fun setWallpaper(chatId: String, wallpaper: Int) = attempt { core.setWallpaper(chatId, wallpaper) }

    suspend fun setKeepHours(chatId: String, hours: Int) = attempt { core.setKeepHours(chatId, hours) }

    suspend fun sendFile(chatId: String, read: () -> Pair<String, ByteArray>) = attempt {
        val (name, content) = withContext(Dispatchers.IO) { read() }
        core.sendFile(chatId, name, content)
    }

    suspend fun sendVoice(chatId: String, durationMs: Int, content: ByteArray) = attempt { core.sendVoice(chatId, durationMs, content) }

    suspend fun openFile(messageId: String, open: suspend (ByteArray) -> Unit) = attempt { open(core.fileContent(messageId)) }

    suspend fun removeFile(messageId: String) = attempt { core.removeFile(messageId) }

    suspend fun contactCode() = core.contactCode()

    val profile = core.profile

    suspend fun setName(name: String) = attempt { core.setOwnName(name) }

    suspend fun addInvited(invite: ContactDraft, confirmed: Boolean, onAdded: (chatId: String) -> Unit) = attempt { onAdded(core.addInvited(invite.code, invite.name, confirmed)) }

    suspend fun rename(peerId: String, name: String) = attempt { core.renameFriend(peerId, name) }

    /** Null once the user stops. */
    fun typing(chatId: String?) {
        viewModelScope.launch { attempt { core.setTyping(chatId) } }
    }

    suspend fun acceptFriend(peerId: String) = attempt { core.requestFriend(peerId) }

    suspend fun declineFriend(peerId: String) = attempt { core.declineFriend(peerId) }

    suspend fun addContact(code: String, name: String) = attempt { core.addContact(code, name) }
}

fun searchChats(chats: List<Chat>, query: String): List<Chat> {
    val q = query.trim()
    return chats
        .filter { c -> !c.request }
        .filter { c -> c.name.contains(q, true) || c.messages.any { it.text.contains(q, true) } }
        .sortedByDescending { c -> c.messages.maxOfOrNull { it.sentAt } ?: 0 }
}

class ProfileViewModel(private val core: CoreRepository) : ViewModel() {
    val profile = core.profile

    suspend fun save(profile: ProfileRecord) = attempt { core.setProfile(profile) }

    val privacy = core.privacy

    fun setPrivacy(privacy: Privacy) {
        viewModelScope.launch { attempt { core.setPrivacy(privacy) } }
    }
}

class MeshViewModel(private val core: CoreRepository) : ViewModel() {
    val mesh = core.mesh
    val profile = core.profile

    private val _key = MutableStateFlow("")

    /** Start of this phone's key, for friends to compare. */
    val key = _key.asStateFlow()

    init {
        viewModelScope.launch {
            attempt {
                _key.value = keyPrefix(core.contactCode().removePrefix("nexus:"))
            }
        }
    }

    suspend fun setName(name: String) = attempt { core.setOwnName(name) }

    suspend fun requestFriend(peerId: String) = attempt { core.requestFriend(peerId) }

    suspend fun declineFriend(peerId: String) = attempt { core.declineFriend(peerId) }
}

data class AiState(val repo: Repo = Repo.Private, val thinking: Boolean = false, val answers: List<Answer> = emptyList())

class CommunityAiViewModel(private val core: CoreRepository) : ViewModel() {
    private val _state = MutableStateFlow(AiState())
    val state = _state.asStateFlow()

    fun choose(repo: Repo) = _state.update { it.copy(repo = repo) }

    fun ask(question: String) {
        val q = question.trim()
        if (q.isEmpty() || _state.value.thinking) return
        _state.update { it.copy(thinking = true) }
        viewModelScope.launch {
            val answer = core.ask(q, _state.value.repo)
            _state.update { it.copy(thinking = false, answers = it.answers + answer) }
        }
    }
}
