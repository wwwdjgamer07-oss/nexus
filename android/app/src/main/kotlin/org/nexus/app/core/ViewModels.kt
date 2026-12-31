package org.nexus.app.core

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private fun <T> ViewModel.state(flow: Flow<T>, initial: T): StateFlow<T> =
    flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

class DeviceViewModel(private val core: MockCore = MockCore.shared) : ViewModel() {
    val device = state(core.device, null)
    val simulateLowBattery = core.simulateLowBattery.asStateFlow()

    fun refresh(profile: DeviceProfile) = core.setDevice(profile)
    fun simulateLowBattery(on: Boolean) {
        core.simulateLowBattery.value = on
    }
}

class ChatsViewModel(private val core: MockCore = MockCore.shared) : ViewModel() {
    private val _query = MutableStateFlow("")
    val query = _query.asStateFlow()

    /** Every chat, for the open conversation. */
    val chats = core.chats

    /** Chats matching the search, most recent first. */
    val results = state(combine(core.chats, _query, ::searchChats), searchChats(core.chats.value, ""))

    fun search(text: String) {
        _query.value = text
    }

    fun markRead(chatId: String) = core.markRead(chatId)

    fun send(chatId: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) viewModelScope.launch { core.send(chatId, trimmed) }
    }

    fun sendSampleFile(chatId: String) {
        viewModelScope.launch { core.send(chatId, "", Attachment("Sample file.pdf", "1.1 MB", 0)) }
    }
}

fun searchChats(chats: List<Chat>, query: String): List<Chat> {
    val q = query.trim()
    return chats
        .filter { c -> c.name.contains(q, true) || c.messages.any { it.text.contains(q, true) } }
        .sortedByDescending { c -> c.messages.maxOfOrNull { it.sentAt } ?: 0 }
}

class MeshViewModel(core: MockCore = MockCore.shared) : ViewModel() {
    val mesh = state(core.mesh, null)
}

data class AiState(val repo: Repo = Repo.Private, val thinking: Boolean = false, val answers: List<Answer> = emptyList())

class CommunityAiViewModel(private val core: MockCore = MockCore.shared) : ViewModel() {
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
