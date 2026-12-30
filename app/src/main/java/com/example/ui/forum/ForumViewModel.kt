package com.example.ui.forum

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.forum.ForumMessage
import com.example.data.forum.ForumRepository
import com.example.ui.camera.ChatIdentity
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class ForumViewModel(
    private val repo: ForumRepository = ForumRepository()
) : ViewModel() {

    private val _messages = MutableStateFlow<List<ForumMessage>>(emptyList())
    val messages: StateFlow<List<ForumMessage>> = _messages

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin

    private val _justAdded = MutableStateFlow(false)
    val justAdded: StateFlow<Boolean> = _justAdded

    private var messagesJob: Job? = null
    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            ChatIdentity.authRevision.collect {
                refresh()
            }
        }
    }

    fun refresh() {
        refreshJob?.cancel()
        _isAdmin.value = false
        refreshJob = viewModelScope.launch {
            _justAdded.value = repo.ensureMembership()
            _isAdmin.value = repo.isAdmin()
        }
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            repo.messagesFlow().collect { _messages.value = it }
        }
    }

    fun dismissAddedNotice() {
        _justAdded.value = false
    }

    fun send(text: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(repo.sendMessage(text))
        }
    }
}
