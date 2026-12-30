package com.example.ui.camera

// =============================================================================
//  VIEWMODEL CHAT: LISTA/AMICIZIE/BLOCCHI & THREAD SICURO CON "1 VISUAL" IN RAM
// =============================================================================

import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Collections

data class ChatListUiState(
    val myUid: String? = null,
    val firebaseReady: Boolean = true,
    val isLegacySession: Boolean = false,
    val searchQuery: String = "",
    val searching: Boolean = false,
    val searchResults: List<ChatUser> = emptyList(),
    val incomingRequests: List<FriendshipEntry> = emptyList(),
    val outgoingRequests: List<FriendshipEntry> = emptyList(),
    val friends: List<FriendshipEntry> = emptyList(),
    val chats: List<ChatSummary> = emptyList(),
    val blockedUsers: List<BlockEntry> = emptyList(),
    val blockedUids: Set<String> = emptySet(),
    val busyFriendshipIds: Set<String> = emptySet(),
    val busySendTargetUids: Set<String> = emptySet(),
    val error: String? = null,
    val infoMessageKey: String? = null
)

class ChatListViewModel : ViewModel() {
    private val _state = MutableStateFlow(ChatListUiState())
    val state: StateFlow<ChatListUiState> = _state.asStateFlow()

    private var observeJob: Job? = null
    private var searchJob: Job? = null
    private var observedUid: String? = null

    init {
        refreshAuth()
    }

    fun refreshAuth() {
        val ready = ChatIdentity.isFirebaseConfigured()
        val uid = if (ready) ChatIdentity.currentUid() else null
        val legacy = ready && uid != null && ChatIdentity.isLegacySyntheticSession()
        _state.update { it.copy(myUid = uid, firebaseReady = ready, isLegacySession = legacy) }
        if (uid != observedUid) {
            observedUid = uid
            startObserving(uid)
        }
    }

    private fun startObserving(uid: String?) {
        observeJob?.cancel()
        searchJob?.cancel()
        if (uid.isNullOrBlank()) {
            _state.value = ChatListUiState(
                myUid = null,
                firebaseReady = _state.value.firebaseReady,
                isLegacySession = false
            )
            return
        }
        observeJob = viewModelScope.launch {
            launch {
                ChatRepository.observeBlocks(uid)
                    .catch { emit(emptyList()) }
                    .collect { blocks ->
                        val blockedSet = blocks.map { it.blockedUid }.toSet()
                        _state.update { st ->
                            st.copy(
                                blockedUsers = blocks,
                                blockedUids = blockedSet,
                                searchResults = st.searchResults.filter { it.uid !in blockedSet }
                            )
                        }
                    }
            }
            launch {
                ChatRepository.observeFriendships(uid)
                    .catch { emit(emptyList()) }
                    .collect { all ->
                        _state.update { st ->
                            st.copy(
                                incomingRequests = all.filter {
                                    it.status == FriendshipStatus.PENDING && it.receiverUid == uid
                                },
                                outgoingRequests = all.filter {
                                    it.status == FriendshipStatus.PENDING && it.requesterUid == uid
                                },
                                friends = all.filter { it.status == FriendshipStatus.ACCEPTED }
                            )
                        }
                    }
            }
            launch {
                ChatRepository.observeChats(uid)
                    .catch { emit(emptyList()) }
                    .collect { chats ->
                        _state.update { it.copy(chats = chats) }
                    }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        val display = InputValidation.filterUserSearchInput(query)
        _state.update { it.copy(searchQuery = display, error = null) }
        searchJob?.cancel()
        val clean = InputValidation.extractSearchUsername(display)
        if (clean.length < 2) {
            _state.update { it.copy(searchResults = emptyList(), searching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(280)
            runSearch(clean)
        }
    }

    fun performSearch() {
        val clean = InputValidation.extractSearchUsername(_state.value.searchQuery)
        if (clean.isEmpty()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            runSearch(clean)
        }
    }

    private suspend fun runSearch(clean: String) {
        _state.update { it.copy(searching = true, error = null) }
        val results = withContext(Dispatchers.IO) {
            val prefixHits = ChatIdentity.searchByUsernamePrefix(clean)
            if (prefixHits.isNotEmpty()) prefixHits
            else listOfNotNull(ChatIdentity.lookupByUsername(clean)).filter {
                it.uid != _state.value.myUid
            }
        }
        val blocked = _state.value.blockedUids
        _state.update {
            it.copy(
                searching = false,
                searchResults = results.filter { u -> u.uid !in blocked }
            )
        }
    }

    fun sendFriendRequest(target: ChatUser) {
        val myUid = _state.value.myUid ?: return
        _state.update {
            it.copy(
                busySendTargetUids = it.busySendTargetUids + target.uid,
                error = null,
                infoMessageKey = null
            )
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                ChatRepository.sendFriendRequest(myUid, target.uid)
            }
            _state.update { st ->
                val nextBusy = st.busySendTargetUids - target.uid
                res.fold(
                    onSuccess = {
                        st.copy(busySendTargetUids = nextBusy, infoMessageKey = "request_sent")
                    },
                    onFailure = { err ->
                        st.copy(busySendTargetUids = nextBusy, error = err.message ?: "error")
                    }
                )
            }
        }
    }

    fun acceptRequest(entry: FriendshipEntry) {
        val myUid = _state.value.myUid ?: return
        _state.update { it.copy(busyFriendshipIds = it.busyFriendshipIds + entry.id, error = null) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                ChatRepository.acceptFriendRequest(entry.id, myUid)
            }
            _state.update { st ->
                st.copy(
                    busyFriendshipIds = st.busyFriendshipIds - entry.id,
                    error = res.exceptionOrNull()?.message
                )
            }
        }
    }

    fun declineRequest(entry: FriendshipEntry) {
        _state.update { it.copy(busyFriendshipIds = it.busyFriendshipIds + entry.id, error = null) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                ChatRepository.declineOrRemoveFriend(entry.id)
            }
            _state.update { st ->
                st.copy(
                    busyFriendshipIds = st.busyFriendshipIds - entry.id,
                    error = res.exceptionOrNull()?.message
                )
            }
        }
    }

    fun unblockUser(targetUid: String) {
        val myUid = _state.value.myUid ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                ChatRepository.unblockUser(myUid, targetUid)
            }
            res.onSuccess {
                _state.update { it.copy(infoMessageKey = "user_unblocked") }
            }.onFailure { err ->
                _state.update { it.copy(error = err.message ?: "error") }
            }
        }
    }

    fun notifyEmailVerificationSent() {
        _state.update { it.copy(infoMessageKey = "email_link_sent") }
    }

    fun openChatWithFriend(entry: FriendshipEntry): ChatSummary? {
        if (entry.status != FriendshipStatus.ACCEPTED || entry.peerUid.isBlank()) {
            _state.update { it.copy(error = "not_friends") }
            return null
        }
        val myUid = _state.value.myUid.orEmpty()
        if (myUid.isBlank()) return null
        val chatId = ChatRepository.chatIdFor(myUid, entry.peerUid)
        val existing = _state.value.chats.firstOrNull { it.chatId == chatId }
        if (existing != null) return existing
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { ChatRepository.ensureChatExists(myUid, entry.peerUid) }
        }
        return ChatSummary(
            chatId = chatId,
            participants = listOf(myUid, entry.peerUid).sorted(),
            peerUid = entry.peerUid,
            peer = entry.peer
        )
    }

    fun clearMessages() {
        _state.update { it.copy(error = null, infoMessageKey = null) }
    }
}

data class ChatThreadUiState(
    val messages: List<ChatMessage> = emptyList(),
    val sharedFeed: List<ChatMessage> = emptyList(),
    val canWrite: Boolean = false,
    val once: OnceViewState = OnceViewState.Hidden,
    val sending: Boolean = false,
    val uploadingPhoto: Boolean = false,
    val infoMessageKey: String? = null,
    val error: String? = null
)

class ChatThreadViewModel : ViewModel() {
    private val _state = MutableStateFlow(ChatThreadUiState())
    val state: StateFlow<ChatThreadUiState> = _state.asStateFlow()

    private val wipeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val wipedMessageIds = Collections.synchronizedSet(mutableSetOf<String>())
    private var pendingClaim: Triple<String, String, String>? = null

    private var boundChatId: String? = null
    private var boundKey: String? = null
    private var observeJob: Job? = null

    fun bind(chatId: String, myUid: String = "", peerUid: String = "") {
        val key = "$chatId|$myUid|$peerUid"
        if (boundKey == key && observeJob?.isActive == true) return
        boundChatId = chatId
        boundKey = key
        observeJob?.cancel()
        closeViewOnce()
        val hasPair = myUid.isNotBlank() && peerUid.isNotBlank()
        _state.value = ChatThreadUiState(canWrite = !hasPair)
        observeJob = viewModelScope.launch {
            launch {
                ChatRepository.observeMessages(chatId)
                    .catch { emit(emptyList()) }
                    .collect { msgs ->
                        _state.update { it.copy(messages = msgs) }
                    }
            }
            launch {
                ChatRepository.observeSharedFeed(chatId)
                    .catch { emit(emptyList()) }
                    .collect { feed ->
                        _state.update { it.copy(sharedFeed = feed) }
                    }
            }
            if (hasPair) {
                launch {
                    ChatRepository.observeFriendshipEntry(myUid, peerUid)
                        .catch { emit(null) }
                        .collect { entry ->
                            _state.update {
                                it.copy(canWrite = entry?.status == FriendshipStatus.ACCEPTED)
                            }
                        }
                }
            }
        }
    }

    fun resetSession() {
        boundChatId = null
        boundKey = null
        observeJob?.cancel()
        closeViewOnce()
        _state.value = ChatThreadUiState()
    }

    fun sendText(chatId: String, senderUid: String, text: String) {
        val clean = InputValidation.sanitizeMessageText(text)
        if (clean.isEmpty()) return
        _state.update { it.copy(sending = true, error = null) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                ChatRepository.sendTextMessage(chatId, senderUid, clean)
            }
            _state.update {
                it.copy(sending = false, error = res.exceptionOrNull()?.message)
            }
        }
    }

    fun sendPhoto(
        context: Context,
        chatId: String,
        senderUid: String,
        uri: Uri,
        viewOnce: Boolean
    ) {
        _state.update { it.copy(uploadingPhoto = true, error = null) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                ChatRepository.sendPhotoMessage(context, chatId, senderUid, uri, viewOnce)
            }
            _state.update {
                it.copy(uploadingPhoto = false, error = res.exceptionOrNull()?.message)
            }
        }
    }

    fun openViewOncePhoto(chatId: String, message: ChatMessage, viewerUid: String) {
        if (message.type != MessageType.PHOTO_VIEW_ONCE) return
        if (viewerUid.isBlank() || message.senderUid == viewerUid) return
        if (message.claimedBy.isNotBlank() || message.openedBy.contains(viewerUid) || message.imageBase64.isBlank()) return

        closeViewOnce()
        pendingClaim = Triple(chatId, message.id, viewerUid)
        _state.update { it.copy(once = OnceViewState.Loading, error = null) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                ChatRepository.claimViewOncePhoto(chatId, message.id, viewerUid)
            }
            res.fold(
                onSuccess = { base64Image ->
                    val decoded = withContext(Dispatchers.Default) {
                        SecureImageLoader.decodeViewOnceBitmap(base64Image)
                    }
                    if (decoded != null) {
                        pendingClaim = null
                        _state.update {
                            it.copy(
                                once = OnceViewState.Ready(
                                    chatId = chatId,
                                    messageId = message.id,
                                    viewerUid = viewerUid,
                                    bitmap = decoded.asImageBitmap(),
                                    backingBitmap = decoded
                                )
                            )
                        }
                    } else {
                        pendingClaim = null
                        if (wipedMessageIds.add(message.id)) {
                            withContext(NonCancellable + Dispatchers.IO) {
                                ChatRepository.markViewOnceConsumedAndWipe(chatId, message.id, viewerUid)
                            }
                        }
                        _state.update { it.copy(once = OnceViewState.Error("decode_failed")) }
                    }
                },
                onFailure = { err ->
                    pendingClaim = null
                    _state.update {
                        it.copy(once = OnceViewState.Error(err.message ?: "open_failed"))
                    }
                }
            )
        }
    }

    fun closeViewOnce() {
        val current = _state.value.once
        val claimedWhileLoading = pendingClaim
        pendingClaim = null
        _state.update { it.copy(once = OnceViewState.Hidden) }

        if (current is OnceViewState.Ready) {
            runCatching { current.backingBitmap?.recycle() }
            if (wipedMessageIds.add(current.messageId)) {
                wipeScope.launch {
                    ChatRepository.markViewOnceConsumedAndWipe(
                        chatId = current.chatId,
                        messageId = current.messageId,
                        viewerUid = current.viewerUid
                    )
                }
            }
        } else if (claimedWhileLoading != null) {
            val (cId, mId, vUid) = claimedWhileLoading
            if (wipedMessageIds.add(mId)) {
                wipeScope.launch {
                    ChatRepository.markViewOnceConsumedAndWipe(cId, mId, vUid)
                }
            }
        }
    }

    fun wipeStaleViewOnce(chatId: String, messageId: String, viewerUid: String) {
        if (chatId.isBlank() || messageId.isBlank() || viewerUid.isBlank()) return
        if (!wipedMessageIds.add(messageId)) return
        wipeScope.launch {
            ChatRepository.markViewOnceConsumedAndWipe(chatId, messageId, viewerUid)
        }
    }

    fun blockPeer(myUid: String, peerUid: String, onBlocked: () -> Unit) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                ChatRepository.blockUser(myUid, peerUid)
            }
            res.onSuccess { onBlocked() }
                .onFailure { err -> _state.update { it.copy(error = err.message ?: "error") } }
        }
    }

    fun clearBanner() {
        _state.update { it.copy(error = null, infoMessageKey = null) }
    }

    override fun onCleared() {
        super.onCleared()
        closeViewOnce()
    }
}
