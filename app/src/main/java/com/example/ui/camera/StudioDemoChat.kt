package com.example.ui.camera

// =============================================================================
//  CHAT DEMO ESCLUSIVA PER AI STUDIO / EMULATORE
//  Protetta da UserProfiles.isRunningInEmulator(): su telefono fisico resta
//  completamente disattivata e non altera mai i dati reali su Firebase.
// =============================================================================

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class StudioDemoState(
    val seeded: Boolean = false,
    val incomingRequests: List<FriendshipEntry> = emptyList(),
    val outgoingRequests: List<FriendshipEntry> = emptyList(),
    val friends: List<FriendshipEntry> = emptyList(),
    val chats: List<ChatSummary> = emptyList(),
    val messagesByChat: Map<String, List<ChatMessage>> = emptyMap(),
    val blockedUsers: List<BlockEntry> = emptyList(),
    val blockedUids: Set<String> = emptySet(),
    val busyFriendshipIds: Set<String> = emptySet(),
    val busySendTargetUids: Set<String> = emptySet(),
    val searchResults: List<ChatUser> = emptyList(),
    val searching: Boolean = false,
    val error: String? = null,
    val infoMessageKey: String? = null,
    val threadInfoMessageKey: String? = null,
    val once: OnceViewState = OnceViewState.Hidden,
    val uploadingPhoto: Boolean = false
)

object StudioDemoChat {
    const val MY_UID = "studio_demo_me"
    private const val CHAT_PREFIX = "studio_demo_chat_"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(StudioDemoState())
    val state: StateFlow<StudioDemoState> = _state.asStateFlow()

    @Volatile
    private var samplePhotosLoaded = false
    private var simulatedRequestCounter = 0

    /** Attiva solo dentro emulatore / AI Studio — mai su dispositivi fisici. */
    fun isEnabled(): Boolean = UserProfiles.isRunningInEmulator()

    fun isDemoChatId(chatId: String): Boolean = isEnabled() && chatId.startsWith(CHAT_PREFIX)

    private fun chatIdFor(peerUid: String): String = "${CHAT_PREFIX}$peerUid"

    // Utenti demo accettati (amici)
    private val userMarco = ChatUser(
        uid = "studio_demo_marco",
        username = "marcorossi",
        displayName = "Marco Rossi",
        avatarEmoji = "📸",
        avatarColorArgb = 0xFF42A5F5,
        bio = "Street & sunset photography"
    )
    private val userElena = ChatUser(
        uid = "studio_demo_elena",
        username = "elenaconti",
        displayName = "Elena Conti",
        avatarEmoji = "🌙",
        avatarColorArgb = 0xFFAB47BC,
        bio = "Night shots & long exposure"
    )
    private val userLuca = ChatUser(
        uid = "studio_demo_luca",
        username = "lucaferri",
        displayName = "Luca Ferri",
        avatarEmoji = "🎬",
        avatarColorArgb = 0xFF66BB6A,
        bio = "4K 60fps handheld clips"
    )

    // Utenti demo con richieste di amicizia ricevute (mostrate nell'Inbox)
    private val userGiulia = ChatUser(
        uid = "studio_demo_giulia",
        username = "giuliabianchi",
        displayName = "Giulia Bianchi",
        avatarEmoji = "✨",
        avatarColorArgb = 0xFFFFCA28,
        bio = "Portraits & golden hour"
    )
    private val userMatteo = ChatUser(
        uid = "studio_demo_matteo",
        username = "matteoneri",
        displayName = "Matteo Neri",
        avatarEmoji = "🏔️",
        avatarColorArgb = 0xFF26C6DA,
        bio = "Alpine hikes & panoramas"
    )
    private val userSofia = ChatUser(
        uid = "studio_demo_sofia",
        username = "sofiamoretti",
        displayName = "Sofia Moretti",
        avatarEmoji = "🎞️",
        avatarColorArgb = 0xFFFF7043,
        bio = "Film grain & analog vibes"
    )

    // Utenti demo aggiuntivi per ricerca @username e simulazione nuove richieste live
    private val extraUsers = listOf(
        ChatUser(
            uid = "studio_demo_davide",
            username = "davidegallo",
            displayName = "Davide Gallo",
            avatarEmoji = "⚡",
            avatarColorArgb = 0xFFEF5350,
            bio = "Action & fast shutter"
        ),
        ChatUser(
            uid = "studio_demo_chiara",
            username = "chiaragreco",
            displayName = "Chiara Greco",
            avatarEmoji = "🌅",
            avatarColorArgb = 0xFF26A69A,
            bio = "Minimal coastal shots"
        ),
        ChatUser(
            uid = "studio_demo_andrea",
            username = "andrearizzo",
            displayName = "Andrea Rizzo",
            avatarEmoji = "🔭",
            avatarColorArgb = 0xFF5C6BC0,
            bio = "Astrophotography lover"
        )
    )

    private val allDirectoryUsers: List<ChatUser> by lazy {
        listOf(userMarco, userElena, userLuca, userGiulia, userMatteo, userSofia) + extraUsers
    }

    fun ensureSeeded() {
        if (!isEnabled()) return
        if (_state.value.seeded) {
            if (!samplePhotosLoaded) loadSamplePhotosAsync()
            return
        }

        val now = System.currentTimeMillis()
        val m = 60_000L

        val initialFriends = listOf(
            FriendshipEntry(
                id = "demo_fr_marco",
                users = listOf(MY_UID, userMarco.uid).sorted(),
                requesterUid = userMarco.uid,
                receiverUid = MY_UID,
                status = FriendshipStatus.ACCEPTED,
                peerUid = userMarco.uid,
                peer = userMarco,
                createdAtMs = now - 5 * 24 * 60 * m,
                updatedAtMs = now - 5 * 24 * 60 * m
            ),
            FriendshipEntry(
                id = "demo_fr_elena",
                users = listOf(MY_UID, userElena.uid).sorted(),
                requesterUid = MY_UID,
                receiverUid = userElena.uid,
                status = FriendshipStatus.ACCEPTED,
                peerUid = userElena.uid,
                peer = userElena,
                createdAtMs = now - 3 * 24 * 60 * m,
                updatedAtMs = now - 3 * 24 * 60 * m
            ),
            FriendshipEntry(
                id = "demo_fr_luca",
                users = listOf(MY_UID, userLuca.uid).sorted(),
                requesterUid = userLuca.uid,
                receiverUid = MY_UID,
                status = FriendshipStatus.ACCEPTED,
                peerUid = userLuca.uid,
                peer = userLuca,
                createdAtMs = now - 1 * 24 * 60 * m,
                updatedAtMs = now - 1 * 24 * 60 * m
            )
        )

        val initialIncoming = listOf(
            FriendshipEntry(
                id = "demo_req_giulia",
                users = listOf(MY_UID, userGiulia.uid).sorted(),
                requesterUid = userGiulia.uid,
                receiverUid = MY_UID,
                status = FriendshipStatus.PENDING,
                peerUid = userGiulia.uid,
                peer = userGiulia,
                createdAtMs = now - 8 * m,
                updatedAtMs = now - 8 * m
            ),
            FriendshipEntry(
                id = "demo_req_matteo",
                users = listOf(MY_UID, userMatteo.uid).sorted(),
                requesterUid = userMatteo.uid,
                receiverUid = MY_UID,
                status = FriendshipStatus.PENDING,
                peerUid = userMatteo.uid,
                peer = userMatteo,
                createdAtMs = now - 25 * m,
                updatedAtMs = now - 25 * m
            ),
            FriendshipEntry(
                id = "demo_req_sofia",
                users = listOf(MY_UID, userSofia.uid).sorted(),
                requesterUid = userSofia.uid,
                receiverUid = MY_UID,
                status = FriendshipStatus.PENDING,
                peerUid = userSofia.uid,
                peer = userSofia,
                createdAtMs = now - 54 * m,
                updatedAtMs = now - 54 * m
            )
        )

        val marcoChatId = chatIdFor(userMarco.uid)
        val elenaChatId = chatIdFor(userElena.uid)
        val lucaChatId = chatIdFor(userLuca.uid)

        val marcoMessages = listOf(
            ChatMessage(
                id = "demo_m_1",
                senderUid = userMarco.uid,
                type = MessageType.TEXT,
                text = "Ehi! Hai già provato l'HDR di cameraXP al tramonto?",
                createdAtMs = now - 48 * m
            ),
            ChatMessage(
                id = "demo_m_2",
                senderUid = MY_UID,
                type = MessageType.TEXT,
                text = "Sì, la resa delle alte luci è pulitissima! Mandami uno scatto.",
                createdAtMs = now - 44 * m
            ),
            ChatMessage(
                id = "demo_m_3",
                senderUid = userMarco.uid,
                type = MessageType.PHOTO_NORMAL,
                text = "",
                createdAtMs = now - 40 * m
            ),
            ChatMessage(
                id = "demo_m_4",
                senderUid = userMarco.uid,
                type = MessageType.PHOTO_VIEW_ONCE,
                text = "",
                createdAtMs = now - 6 * m
            )
        )

        val elenaMessages = listOf(
            ChatMessage(
                id = "demo_e_1",
                senderUid = userElena.uid,
                type = MessageType.TEXT,
                text = "Ho fatto un paio di foto notturne in centro ✨",
                createdAtMs = now - 135 * m
            ),
            ChatMessage(
                id = "demo_e_2",
                senderUid = userElena.uid,
                type = MessageType.PHOTO_NORMAL,
                text = "",
                createdAtMs = now - 122 * m
            ),
            ChatMessage(
                id = "demo_e_3",
                senderUid = MY_UID,
                type = MessageType.TEXT,
                text = "Colori pazzeschi, zero rumore!",
                createdAtMs = now - 110 * m
            )
        )

        val lucaMessages = listOf(
            ChatMessage(
                id = "demo_l_1",
                senderUid = userLuca.uid,
                type = MessageType.TEXT,
                text = "Stasera usciamo a registrare un po' di clip a 4K 60fps?",
                createdAtMs = now - 260 * m
            ),
            ChatMessage(
                id = "demo_l_2",
                senderUid = MY_UID,
                type = MessageType.TEXT,
                text = "Ci sto! Porto anche il treppiede per sicurezza.",
                createdAtMs = now - 245 * m
            )
        )

        val initialChats = listOf(
            ChatSummary(
                chatId = marcoChatId,
                participants = listOf(MY_UID, userMarco.uid).sorted(),
                peerUid = userMarco.uid,
                peer = userMarco,
                lastMessage = "",
                lastMessageType = MessageType.PHOTO_VIEW_ONCE,
                lastSenderUid = userMarco.uid,
                lastMessageAtMs = now - 6 * m
            ),
            ChatSummary(
                chatId = elenaChatId,
                participants = listOf(MY_UID, userElena.uid).sorted(),
                peerUid = userElena.uid,
                peer = userElena,
                lastMessage = "Colori pazzeschi, zero rumore!",
                lastMessageType = MessageType.TEXT,
                lastSenderUid = MY_UID,
                lastMessageAtMs = now - 110 * m
            ),
            ChatSummary(
                chatId = lucaChatId,
                participants = listOf(MY_UID, userLuca.uid).sorted(),
                peerUid = userLuca.uid,
                peer = userLuca,
                lastMessage = "Ci sto! Porto anche il treppiede per sicurezza.",
                lastMessageType = MessageType.TEXT,
                lastSenderUid = MY_UID,
                lastMessageAtMs = now - 245 * m
            )
        )

        _state.value = StudioDemoState(
            seeded = true,
            incomingRequests = initialIncoming,
            friends = initialFriends,
            chats = initialChats,
            messagesByChat = mapOf(
                marcoChatId to marcoMessages,
                elenaChatId to elenaMessages,
                lucaChatId to lucaMessages
            )
        )

        loadSamplePhotosAsync()
    }

    private fun loadSamplePhotosAsync() {
        if (samplePhotosLoaded) return
        samplePhotosLoaded = true
        scope.launch {
            val (sunsetB64, nightB64, onceB64) = withContext(Dispatchers.Default) {
                Triple(
                    generateSamplePhotoBase64(variant = 0),
                    generateSamplePhotoBase64(variant = 1),
                    generateSamplePhotoBase64(variant = 2)
                )
            }
            val marcoChatId = chatIdFor(userMarco.uid)
            val elenaChatId = chatIdFor(userElena.uid)
            _state.update { st ->
                val nextMessages = st.messagesByChat.toMutableMap()
                nextMessages[marcoChatId] = nextMessages[marcoChatId].orEmpty().map { msg ->
                    when (msg.id) {
                        "demo_m_3" -> if (msg.imageBase64.isBlank()) msg.copy(imageBase64 = sunsetB64) else msg
                        "demo_m_4" -> if (msg.imageBase64.isBlank() && msg.openedBy.isEmpty() && msg.claimedBy.isBlank()) {
                            msg.copy(imageBase64 = onceB64)
                        } else msg
                        else -> msg
                    }
                }
                nextMessages[elenaChatId] = nextMessages[elenaChatId].orEmpty().map { msg ->
                    if (msg.id == "demo_e_2" && msg.imageBase64.isBlank()) msg.copy(imageBase64 = nightB64) else msg
                }
                st.copy(messagesByChat = nextMessages)
            }
        }
    }

    fun updateSearch(query: String) {
        if (!isEnabled()) return
        val clean = InputValidation.extractSearchUsername(query)
        if (clean.length < 2) {
            _state.update { it.copy(searchResults = emptyList(), searching = false, error = null) }
            return
        }
        val blocked = _state.value.blockedUids
        val hits = allDirectoryUsers.filter { u ->
            u.uid !in blocked && (
                u.username.contains(clean, ignoreCase = true) ||
                    u.displayName.contains(clean, ignoreCase = true)
                )
        }
        _state.update { it.copy(searchResults = hits, searching = false, error = null) }
    }

    fun clearMessages() {
        _state.update { it.copy(error = null, infoMessageKey = null, threadInfoMessageKey = null) }
    }

    fun sendFriendRequest(target: ChatUser) {
        if (!isEnabled()) return
        if (target.uid in _state.value.blockedUids) {
            _state.update { it.copy(error = "user_blocked") }
            return
        }
        if (_state.value.friends.any { it.peerUid == target.uid }) {
            _state.update { it.copy(error = "already_friends") }
            return
        }
        if (_state.value.outgoingRequests.any { it.peerUid == target.uid }) {
            _state.update { it.copy(error = "already_pending") }
            return
        }
        _state.update { it.copy(busySendTargetUids = it.busySendTargetUids + target.uid, error = null, infoMessageKey = null) }
        scope.launch {
            delay(450)
            val now = System.currentTimeMillis()
            val entry = FriendshipEntry(
                id = "demo_out_${target.uid}_$now",
                users = listOf(MY_UID, target.uid).sorted(),
                requesterUid = MY_UID,
                receiverUid = target.uid,
                status = FriendshipStatus.PENDING,
                peerUid = target.uid,
                peer = target,
                createdAtMs = now,
                updatedAtMs = now
            )
            _state.update { st ->
                st.copy(
                    outgoingRequests = listOf(entry) + st.outgoingRequests,
                    busySendTargetUids = st.busySendTargetUids - target.uid,
                    infoMessageKey = "request_sent"
                )
            }
        }
    }

    fun acceptRequest(entry: FriendshipEntry) {
        if (!isEnabled() || entry.id in _state.value.busyFriendshipIds) return
        _state.update { it.copy(busyFriendshipIds = it.busyFriendshipIds + entry.id, error = null) }
        scope.launch {
            delay(600)
            val now = System.currentTimeMillis()
            val accepted = entry.copy(status = FriendshipStatus.ACCEPTED, updatedAtMs = now)
            val cId = chatIdFor(entry.peerUid)
            val welcomeMsg = ChatMessage(
                id = "demo_welcome_${entry.peerUid}_$now",
                senderUid = entry.peerUid,
                type = MessageType.TEXT,
                text = "Ciao! Grazie per aver accettato la richiesta 😊",
                createdAtMs = now
            )
            _state.update { st ->
                val stillPresent = st.incomingRequests.any { it.id == entry.id }
                val nextIncoming = st.incomingRequests.filterNot { it.id == entry.id }
                val nextFriends = if (stillPresent && st.friends.none { it.peerUid == entry.peerUid }) {
                    listOf(accepted) + st.friends
                } else {
                    st.friends
                }
                val nextMessages = st.messagesByChat.toMutableMap()
                val hasChat = st.chats.any { it.chatId == cId }
                val nextChats = if (stillPresent && !hasChat) {
                    nextMessages[cId] = listOf(welcomeMsg)
                    listOf(
                        ChatSummary(
                            chatId = cId,
                            participants = listOf(MY_UID, entry.peerUid).sorted(),
                            peerUid = entry.peerUid,
                            peer = entry.peer,
                            lastMessage = welcomeMsg.text,
                            lastMessageType = MessageType.TEXT,
                            lastSenderUid = welcomeMsg.senderUid,
                            lastMessageAtMs = now
                        )
                    ) + st.chats
                } else {
                    st.chats
                }
                st.copy(
                    incomingRequests = nextIncoming,
                    friends = nextFriends,
                    chats = nextChats,
                    messagesByChat = nextMessages,
                    busyFriendshipIds = st.busyFriendshipIds - entry.id
                )
            }
        }
    }

    fun declineRequest(entry: FriendshipEntry) {
        if (!isEnabled() || entry.id in _state.value.busyFriendshipIds) return
        _state.update { it.copy(busyFriendshipIds = it.busyFriendshipIds + entry.id, error = null) }
        scope.launch {
            delay(500)
            _state.update { st ->
                st.copy(
                    incomingRequests = st.incomingRequests.filterNot { it.id == entry.id },
                    outgoingRequests = st.outgoingRequests.filterNot { it.id == entry.id },
                    busyFriendshipIds = st.busyFriendshipIds - entry.id
                )
            }
        }
    }

    /** Aggiunge in tempo reale una nuova richiesta demo per testare il badge e l'aggiornamento live dell'Inbox. */
    fun simulateIncomingRequest() {
        if (!isEnabled()) return
        val st = _state.value
        val existingPeerUids = (
            st.incomingRequests.map { it.peerUid } +
                st.outgoingRequests.map { it.peerUid } +
                st.friends.map { it.peerUid } +
                st.blockedUids
            ).toSet()
        val now = System.currentTimeMillis()
        val candidate = extraUsers.firstOrNull { it.uid !in existingPeerUids } ?: run {
            simulatedRequestCounter += 1
            val base = extraUsers[(simulatedRequestCounter - 1) % extraUsers.size]
            base.copy(
                uid = "${base.uid}_sim_$simulatedRequestCounter",
                username = "${base.username}$simulatedRequestCounter",
                displayName = "${base.displayName} #$simulatedRequestCounter"
            )
        }
        val req = FriendshipEntry(
            id = "demo_sim_req_${candidate.uid}_$now",
            users = listOf(MY_UID, candidate.uid).sorted(),
            requesterUid = candidate.uid,
            receiverUid = MY_UID,
            status = FriendshipStatus.PENDING,
            peerUid = candidate.uid,
            peer = candidate,
            createdAtMs = now,
            updatedAtMs = now
        )
        _state.update { cur ->
            cur.copy(incomingRequests = listOf(req) + cur.incomingRequests)
        }
    }

    fun openChatWithFriend(entry: FriendshipEntry): ChatSummary {
        val cId = chatIdFor(entry.peerUid)
        val existing = _state.value.chats.firstOrNull { it.chatId == cId }
        if (existing != null) return existing
        return ChatSummary(
            chatId = cId,
            participants = listOf(MY_UID, entry.peerUid).sorted(),
            peerUid = entry.peerUid,
            peer = entry.peer
        )
    }

    fun sendText(chatId: String, rawText: String) {
        if (!isEnabled()) return
        val text = rawText.trim().take(InputValidation.MESSAGE_MAX)
        if (text.isEmpty()) return
        val now = System.currentTimeMillis()
        val msg = ChatMessage(
            id = "demo_txt_$now",
            senderUid = MY_UID,
            type = MessageType.TEXT,
            text = text,
            createdAtMs = now
        )
        appendMessage(chatId, msg)
    }

    fun sendPhoto(context: Context, chatId: String, uri: Uri, viewOnce: Boolean) {
        if (!isEnabled()) return
        _state.update { it.copy(uploadingPhoto = true, error = null) }
        scope.launch {
            val b64 = withContext(Dispatchers.IO) {
                SecureImageLoader.compressUriToBase64(context, uri)
            }
            if (b64.isNullOrBlank()) {
                _state.update { it.copy(uploadingPhoto = false, error = "photo_failed") }
                return@launch
            }
            val now = System.currentTimeMillis()
            val msg = ChatMessage(
                id = "demo_photo_$now",
                senderUid = MY_UID,
                type = if (viewOnce) MessageType.PHOTO_VIEW_ONCE else MessageType.PHOTO_NORMAL,
                text = "",
                imageBase64 = b64,
                createdAtMs = now
            )
            appendMessage(chatId, msg)
            _state.update { it.copy(uploadingPhoto = false) }
        }
    }

    private fun appendMessage(chatId: String, msg: ChatMessage) {
        _state.update { st ->
            val nextMsgs = st.messagesByChat.toMutableMap()
            nextMsgs[chatId] = nextMsgs[chatId].orEmpty() + msg
            val peerUid = chatId.removePrefix(CHAT_PREFIX)
            val peer = st.chats.firstOrNull { it.chatId == chatId }?.peer
                ?: st.friends.firstOrNull { it.peerUid == peerUid }?.peer
                ?: allDirectoryUsers.firstOrNull { it.uid == peerUid }
            val updatedSummary = ChatSummary(
                chatId = chatId,
                participants = listOf(MY_UID, peerUid).sorted(),
                peerUid = peerUid,
                peer = peer,
                lastMessage = msg.text,
                lastMessageType = msg.type,
                lastSenderUid = msg.senderUid,
                lastMessageAtMs = msg.createdAtMs
            )
            val nextChats = (listOf(updatedSummary) + st.chats.filterNot { it.chatId == chatId })
                .sortedByDescending { it.lastMessageAtMs }
            st.copy(chats = nextChats, messagesByChat = nextMsgs)
        }
    }

    fun openViewOnce(chatId: String, message: ChatMessage) {
        if (!isEnabled()) return
        if (message.imageBase64.isBlank() || message.claimedBy.isNotBlank() || message.openedBy.contains(MY_UID)) {
            _state.update { it.copy(once = OnceViewState.Error("already_opened")) }
            return
        }
        _state.update { it.copy(once = OnceViewState.Loading) }
        scope.launch {
            delay(220)
            val bmp = withContext(Dispatchers.Default) {
                SecureImageLoader.decodeViewOnceBitmap(message.imageBase64)
            }
            if (bmp == null) {
                _state.update { it.copy(once = OnceViewState.Error("decode_failed")) }
                return@launch
            }
            _state.update { st ->
                val nextMsgs = st.messagesByChat.toMutableMap()
                nextMsgs[chatId] = nextMsgs[chatId].orEmpty().map { m ->
                    if (m.id == message.id) m.copy(claimedBy = MY_UID, claimedAtMs = System.currentTimeMillis()) else m
                }
                st.copy(
                    messagesByChat = nextMsgs,
                    once = OnceViewState.Ready(
                        chatId = chatId,
                        messageId = message.id,
                        viewerUid = MY_UID,
                        bitmap = bmp.asImageBitmap(),
                        backingBitmap = bmp
                    )
                )
            }
        }
    }

    fun closeViewOnce() {
        val current = _state.value.once
        if (current is OnceViewState.Ready) {
            runCatching { current.backingBitmap?.recycle() }
            _state.update { st ->
                val nextMsgs = st.messagesByChat.toMutableMap()
                nextMsgs[current.chatId] = nextMsgs[current.chatId].orEmpty().map { m ->
                    if (m.id == current.messageId) {
                        m.copy(
                            imageBase64 = "",
                            claimedBy = MY_UID,
                            openedBy = (m.openedBy + MY_UID).distinct()
                        )
                    } else m
                }
                st.copy(messagesByChat = nextMsgs, once = OnceViewState.Hidden)
            }
        } else {
            _state.update { it.copy(once = OnceViewState.Hidden) }
        }
    }

    fun blockPeer(peerUid: String, onBlocked: () -> Unit) {
        if (!isEnabled()) return
        val peer = _state.value.friends.firstOrNull { it.peerUid == peerUid }?.peer
            ?: _state.value.incomingRequests.firstOrNull { it.peerUid == peerUid }?.peer
            ?: allDirectoryUsers.firstOrNull { it.uid == peerUid }
        val entry = BlockEntry(
            id = "demo_blk_$peerUid",
            blockerUid = MY_UID,
            blockedUid = peerUid,
            peer = peer,
            createdAtMs = System.currentTimeMillis()
        )
        _state.update { st ->
            st.copy(
                blockedUsers = (st.blockedUsers.filterNot { it.blockedUid == peerUid } + entry),
                blockedUids = st.blockedUids + peerUid
            )
        }
        onBlocked()
    }

    fun unblockUser(targetUid: String) {
        if (!isEnabled()) return
        _state.update { st ->
            st.copy(
                blockedUsers = st.blockedUsers.filterNot { it.blockedUid == targetUid },
                blockedUids = st.blockedUids - targetUid,
                infoMessageKey = "user_unblocked"
            )
        }
    }

    /** Genera una piccola immagine JPEG stilizzata in memoria (tramonto / notte / vista 1x). */
    private fun generateSamplePhotoBase64(variant: Int): String {
        val w = 480
        val h = 600
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        when (variant) {
            0 -> {
                // Tramonto sulle colline
                paint.shader = LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    intArrayOf(0xFF1E1A3D.toInt(), 0xFFB84C5E.toInt(), 0xFFFF9E57.toInt(), 0xFFFFE082.toInt()),
                    floatArrayOf(0f, 0.42f, 0.72f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                paint.shader = RadialGradient(w * 0.55f, h * 0.56f, 130f, 0xFFFFF3C0.toInt(), 0x00FFE082, Shader.TileMode.CLAMP)
                canvas.drawCircle(w * 0.55f, h * 0.56f, 130f, paint)
                paint.shader = null
                paint.color = 0xFFFFF5D1.toInt()
                canvas.drawCircle(w * 0.55f, h * 0.56f, 46f, paint)

                val hill1 = Path().apply {
                    moveTo(0f, h * 0.74f)
                    cubicTo(w * 0.25f, h * 0.62f, w * 0.60f, h * 0.78f, w.toFloat(), h * 0.66f)
                    lineTo(w.toFloat(), h.toFloat())
                    lineTo(0f, h.toFloat())
                    close()
                }
                paint.color = 0xFF2B1C34.toInt()
                canvas.drawPath(hill1, paint)

                val hill2 = Path().apply {
                    moveTo(0f, h * 0.84f)
                    cubicTo(w * 0.35f, h * 0.74f, w * 0.72f, h * 0.88f, w.toFloat(), h * 0.78f)
                    lineTo(w.toFloat(), h.toFloat())
                    lineTo(0f, h.toFloat())
                    close()
                }
                paint.color = 0xFF140E1C.toInt()
                canvas.drawPath(hill2, paint)
            }
            1 -> {
                // Notte urbana con bokeh
                paint.shader = LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    intArrayOf(0xFF0A0F24.toInt(), 0xFF161E3D.toInt(), 0xFF261D42.toInt()),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                val bokeh = listOf(
                    Triple(0.20f, 0.28f, 0x6642A5F5 to 58f),
                    Triple(0.75f, 0.22f, 0x66AB47BC to 72f),
                    Triple(0.52f, 0.45f, 0x55FFCA28 to 48f),
                    Triple(0.32f, 0.62f, 0x5526C6DA to 64f),
                    Triple(0.80f, 0.68f, 0x66FF7043 to 52f),
                    Triple(0.18f, 0.80f, 0x44FFCA28 to 44f)
                )
                bokeh.forEach { (xf, yf, style) ->
                    val (col, r) = style
                    paint.shader = RadialGradient(w * xf, h * yf, r, col, Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    canvas.drawCircle(w * xf, h * yf, r, paint)
                }
                paint.shader = null
                paint.color = 0xEE0B0E16.toInt()
                val skyline = listOf(
                    0f to 0.72f, 0.14f to 0.72f, 0.14f to 0.56f, 0.28f to 0.56f,
                    0.28f to 0.66f, 0.40f to 0.66f, 0.40f to 0.48f, 0.56f to 0.48f,
                    0.56f to 0.64f, 0.72f to 0.64f, 0.72f to 0.52f, 0.86f to 0.52f,
                    0.86f to 0.70f, 1f to 0.70f
                )
                val city = Path().apply {
                    moveTo(0f, h.toFloat())
                    skyline.forEach { (x, y) -> lineTo(w * x, h * y) }
                    lineTo(w.toFloat(), h.toFloat())
                    close()
                }
                canvas.drawPath(city, paint)
                paint.color = 0xAAFFE082.toInt()
                for (row in 0..4) {
                    for (col in 0..2) {
                        canvas.drawRect(
                            w * (0.43f + col * 0.04f),
                            h * (0.52f + row * 0.06f),
                            w * (0.45f + col * 0.04f),
                            h * (0.54f + row * 0.06f),
                            paint
                        )
                    }
                }
            }
            else -> {
                // Anteprima foto "1 visual"
                paint.shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(0xFF102A30.toInt(), 0xFF1C4E52.toInt(), 0xFFE68A47.toInt()),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                paint.shader = RadialGradient(w * 0.5f, h * 0.44f, 180f, 0x88FFD54F.toInt(), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                canvas.drawCircle(w * 0.5f, h * 0.44f, 180f, paint)
                paint.shader = null
                paint.color = Color.WHITE
                paint.alpha = 230
                paint.textAlign = Paint.Align.CENTER
                paint.textSize = 40f
                paint.isFakeBoldText = true
                canvas.drawText("cameraXP", w / 2f, h * 0.47f, paint)
                paint.alpha = 190
                paint.textSize = 22f
                paint.isFakeBoldText = false
                canvas.drawText("1-view demo photo", w / 2f, h * 0.53f, paint)
            }
        }

        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 76, out)
        bmp.recycle()
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
