package com.example.ui.camera

// =============================================================================
//  REPOSITORY FIRESTORE PER CHAT 1-A-1 (SENZA FIREBASE STORAGE):
//   - Foto chat (normali e "1 visual") salvate come JPEG Base64 leggero (<350 KB)
//     direttamente su Firestore
//   - "1 visual": blocco atomico via transazione all'apertura, poi alla
//     chiusura aggiornamento stato visualizzato + cancellazione immediata Base64
//   - Anti-abuso (rate limit) e blocchi utente
// =============================================================================

import android.content.Context
import android.net.Uri
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object ChatRepository {
    private fun db(): FirebaseFirestore = FirebaseFirestore.getInstance()

    fun chatIdFor(uidA: String, uidB: String): String =
        if (uidA <= uidB) "${uidA}_${uidB}" else "${uidB}_${uidA}"

    fun friendshipIdFor(uidA: String, uidB: String): String = chatIdFor(uidA, uidB)
    fun blockIdFor(blockerUid: String, blockedUid: String): String = "${blockerUid}_${blockedUid}"

    fun observeFriendships(myUid: String): Flow<List<FriendshipEntry>> = callbackFlow {
        if (myUid.isBlank()) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val firestore = runCatching { db() }.getOrNull()
        if (firestore == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }

        val registration = firestore.collection("friendships")
            .whereArrayContains("users", myUid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val docs = snap?.documents.orEmpty()
                launch(Dispatchers.IO) {
                    val parsed = docs.mapNotNull { doc -> doc.toFriendshipEntry(myUid) }
                    val peerUids = parsed.map { it.peerUid }.filter { it.isNotBlank() }.distinct()
                    val peers = peerUids.associateWith { uid -> ChatIdentity.getUser(uid) }
                    val enriched = parsed
                        .map { entry -> entry.copy(peer = peers[entry.peerUid]) }
                        .sortedByDescending { it.updatedAtMs }
                    trySend(enriched)
                }
            }
        awaitClose { registration.remove() }
    }

    fun observeFriendshipEntry(myUid: String, peerUid: String): Flow<FriendshipEntry?> = callbackFlow {
        if (myUid.isBlank() || peerUid.isBlank() || myUid == peerUid) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        val firestore = runCatching { db() }.getOrNull()
        if (firestore == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        val fid = friendshipIdFor(myUid, peerUid)
        val registration = firestore.collection("friendships")
            .document(fid)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null || !snap.exists()) {
                    trySend(null)
                    return@addSnapshotListener
                }
                trySend(snap.toFriendshipEntry(myUid))
            }
        awaitClose { registration.remove() }
    }

    suspend fun canMessage(myUid: String, peerUid: String): Boolean {
        if (myUid.isBlank() || peerUid.isBlank() || myUid == peerUid) return false
        return isChatAccepted(friendshipIdFor(myUid, peerUid))
    }

    suspend fun isChatAccepted(chatId: String): Boolean {
        if (chatId.isBlank()) return false
        return runCatching {
            val snap = db().collection("friendships").document(chatId).get().await()
            snap.exists() && FriendshipStatus.fromRaw(snap.getString("status")) == FriendshipStatus.ACCEPTED
        }.getOrDefault(false)
    }

    fun observeChats(myUid: String): Flow<List<ChatSummary>> = callbackFlow {
        if (myUid.isBlank()) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val firestore = runCatching { db() }.getOrNull()
        if (firestore == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }

        val registration = firestore.collection("chats")
            .whereArrayContains("participants", myUid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val docs = snap?.documents.orEmpty()
                launch(Dispatchers.IO) {
                    val parsed = docs.mapNotNull { doc -> doc.toChatSummary(myUid) }
                    val peerUids = parsed.map { it.peerUid }.filter { it.isNotBlank() }.distinct()
                    val peers = peerUids.associateWith { uid -> ChatIdentity.getUser(uid) }
                    val enriched = parsed
                        .map { chat -> chat.copy(peer = peers[chat.peerUid]) }
                        .sortedByDescending { it.lastMessageAtMs }
                    trySend(enriched)
                }
            }
        awaitClose { registration.remove() }
    }

    fun observeBlocks(myUid: String): Flow<List<BlockEntry>> = callbackFlow {
        if (myUid.isBlank()) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val firestore = runCatching { db() }.getOrNull()
        if (firestore == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }

        val registration = firestore.collection("blocks")
            .whereEqualTo("blockerUid", myUid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val docs = snap?.documents.orEmpty()
                launch(Dispatchers.IO) {
                    val parsed = docs.mapNotNull { doc ->
                        val blocker = doc.getString("blockerUid").orEmpty()
                        val blocked = doc.getString("blockedUid").orEmpty()
                        if (blocker != myUid || blocked.isBlank()) null
                        else BlockEntry(
                            id = doc.id,
                            blockerUid = blocker,
                            blockedUid = blocked,
                            createdAtMs = (doc.get("createdAtMs") as? Number)?.toLong() ?: 0L
                        )
                    }
                    val peers = parsed.map { it.blockedUid }.distinct().associateWith { ChatIdentity.getUser(it) }
                    trySend(parsed.map { it.copy(peer = peers[it.blockedUid]) })
                }
            }
        awaitClose { registration.remove() }
    }

    fun observeMessages(chatId: String): Flow<List<ChatMessage>> = callbackFlow {
        if (chatId.isBlank()) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val firestore = runCatching { db() }.getOrNull()
        if (firestore == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }

        val registration = firestore.collection("chats")
            .document(chatId)
            .collection("messages")
            .orderBy("createdAtMs", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { it.toChatMessage() }
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    fun observeSharedFeed(chatId: String): Flow<List<ChatMessage>> =
        observeMessages(chatId).map { messages ->
            messages
                .filter {
                    it.type == MessageType.PHOTO_NORMAL &&
                        (it.imageBase64.isNotBlank() || it.photoUrl.isNotBlank())
                }
                .sortedByDescending { it.createdAtMs }
        }

    private suspend fun isBlockedByMe(myUid: String, targetUid: String): Boolean {
        if (myUid.isBlank() || targetUid.isBlank()) return false
        return runCatching {
            db().collection("blocks").document(blockIdFor(myUid, targetUid)).get().await().exists()
        }.getOrDefault(false)
    }

    suspend fun sendFriendRequest(myUid: String, targetUid: String): Result<Unit> = runCatching {
        if (myUid.isBlank() || targetUid.isBlank() || myUid == targetUid) {
            throw IllegalArgumentException("invalid_uid")
        }
        if (ChatSession.checkFriendRequestAllowed() > 0L) {
            throw IllegalStateException("rate_limited")
        }
        if (isBlockedByMe(myUid, targetUid)) {
            throw IllegalStateException("user_blocked")
        }

        val fid = friendshipIdFor(myUid, targetUid)
        val users = listOf(myUid, targetUid).sorted()
        val now = System.currentTimeMillis()
        val ref = db().collection("friendships").document(fid)

        val snap = try {
            ref.get().await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) null else throw e
        }

        if (snap != null && snap.exists()) {
            val status = FriendshipStatus.fromRaw(snap.getString("status"))
            if (status == FriendshipStatus.ACCEPTED) {
                throw IllegalStateException("already_friends")
            }
            if (status == FriendshipStatus.PENDING) {
                val existingReceiver = snap.getString("receiverUid")
                if (existingReceiver == myUid) {
                    acceptFriendRequest(fid, myUid).getOrThrow()
                    ChatSession.recordFriendRequest()
                    return@runCatching
                }
                throw IllegalStateException("already_pending")
            }
            if (status == FriendshipStatus.DECLINED) {
                runCatching { ref.delete().await() }
            }
        }

        ref.set(
            mapOf(
                "users" to users,
                "requesterUid" to myUid,
                "receiverUid" to targetUid,
                "status" to FriendshipStatus.PENDING.raw,
                "createdAtMs" to now,
                "updatedAtMs" to now
            )
        ).await()
        ChatSession.recordFriendRequest()
        Unit
    }.rethrowCancellation()

    suspend fun acceptFriendRequest(friendshipId: String, myUid: String): Result<Unit> = runCatching {
        val firestore = db()
        val fRef = firestore.collection("friendships").document(friendshipId)
        val snap = fRef.get().await()
        if (!snap.exists()) throw IllegalStateException("not_found")
        val users = (snap.get("users") as? List<*>)?.mapNotNull { it as? String }?.sorted().orEmpty()
        if (users.size != 2 || !users.contains(myUid)) {
            throw IllegalStateException("not_participant")
        }
        val peerUid = users.first { it != myUid }
        if (isBlockedByMe(myUid, peerUid)) {
            throw IllegalStateException("user_blocked")
        }

        val now = System.currentTimeMillis()
        val chatId = chatIdFor(users[0], users[1])
        val chatRef = firestore.collection("chats").document(chatId)

        fRef.update(
            mapOf(
                "status" to FriendshipStatus.ACCEPTED.raw,
                "updatedAtMs" to now
            )
        ).await()

        chatRef.set(
            mapOf(
                "participants" to users,
                "lastMessageAtMs" to now
            ),
            SetOptions.merge()
        ).await()
        Unit
    }.rethrowCancellation()

    suspend fun declineOrRemoveFriend(friendshipId: String): Result<Unit> = runCatching {
        db().collection("friendships").document(friendshipId).delete().await()
        Unit
    }.rethrowCancellation()

    suspend fun blockUser(myUid: String, targetUid: String): Result<Unit> = runCatching {
        if (myUid.isBlank() || targetUid.isBlank() || myUid == targetUid) {
            throw IllegalArgumentException("invalid_uid")
        }
        val firestore = db()
        val bid = blockIdFor(myUid, targetUid)
        firestore.collection("blocks").document(bid).set(
            mapOf(
                "blockerUid" to myUid,
                "blockedUid" to targetUid,
                "createdAtMs" to System.currentTimeMillis()
            )
        ).await()

        val fid = friendshipIdFor(myUid, targetUid)
        runCatching { firestore.collection("friendships").document(fid).delete().await() }
        Unit
    }.rethrowCancellation()

    suspend fun unblockUser(myUid: String, targetUid: String): Result<Unit> = runCatching {
        if (myUid.isBlank() || targetUid.isBlank()) throw IllegalArgumentException("invalid_uid")
        db().collection("blocks").document(blockIdFor(myUid, targetUid)).delete().await()
        Unit
    }.rethrowCancellation()

    suspend fun ensureChatExists(myUid: String, peerUid: String): String {
        val chatId = chatIdFor(myUid, peerUid)
        val participants = listOf(myUid, peerUid).sorted()
        val ref = db().collection("chats").document(chatId)
        val snap = ref.get().await()
        if (!snap.exists()) {
            ref.set(
                mapOf(
                    "participants" to participants,
                    "lastMessage" to "",
                    "lastMessageType" to MessageType.TEXT.raw,
                    "lastSenderUid" to "",
                    "lastMessageAtMs" to System.currentTimeMillis()
                ),
                SetOptions.merge()
            ).await()
        }
        return chatId
    }

    suspend fun sendTextMessage(chatId: String, senderUid: String, text: String): Result<Unit> = runCatching {
        val clean = InputValidation.sanitizeMessageText(text)
        if (clean.isEmpty() || chatId.isBlank() || senderUid.isBlank()) {
            throw IllegalArgumentException("empty_message")
        }
        if (ChatSession.checkTextSendAllowed() > 0L) {
            throw IllegalStateException("rate_limited")
        }
        if (!isChatAccepted(chatId)) {
            throw IllegalStateException("not_friends")
        }

        val now = System.currentTimeMillis()
        db().collection("chats")
            .document(chatId)
            .collection("messages")
            .add(
                mapOf(
                    "senderUid" to senderUid,
                    "type" to MessageType.TEXT.raw,
                    "text" to clean,
                    "photoUrl" to "",
                    "imageBase64" to "",
                    "claimedBy" to "",
                    "claimedAtMs" to 0L,
                    "openedBy" to emptyList<String>(),
                    "createdAtMs" to now
                )
            )
            .await()
        ChatSession.recordTextSend()
        touchChatSummary(chatId, senderUid, clean, MessageType.TEXT, now)
    }.rethrowCancellation()

    suspend fun sendPhotoMessage(
        context: Context,
        chatId: String,
        senderUid: String,
        uri: Uri,
        viewOnce: Boolean
    ): Result<Unit> = runCatching {
        if (chatId.isBlank() || senderUid.isBlank()) throw IllegalArgumentException("invalid_chat")
        if (ChatSession.checkPhotoSendAllowed() > 0L) {
            throw IllegalStateException("rate_limited")
        }
        if (!isChatAccepted(chatId)) {
            throw IllegalStateException("not_friends")
        }

        val base64Image = withContext(Dispatchers.IO) {
            SecureImageLoader.compressUriToBase64(context, uri)
        } ?: throw IllegalStateException("decode_failed")

        when (val mod = ImageModeration.checkBase64(base64Image)) {
            is ModerationResult.Allowed -> Unit
            is ModerationResult.Blocked -> throw IllegalStateException("content_blocked")
            is ModerationResult.Error -> throw IllegalStateException(mod.reason)
        }

        val msgType = if (viewOnce) MessageType.PHOTO_VIEW_ONCE else MessageType.PHOTO_NORMAL
        val now = System.currentTimeMillis()
        db().collection("chats")
            .document(chatId)
            .collection("messages")
            .add(
                mapOf(
                    "senderUid" to senderUid,
                    "type" to msgType.raw,
                    "text" to "",
                    "photoUrl" to "",
                    "imageBase64" to base64Image,
                    "claimedBy" to "",
                    "claimedAtMs" to 0L,
                    "openedBy" to emptyList<String>(),
                    "createdAtMs" to now
                )
            )
            .await()
        ChatSession.recordPhotoSend()
        touchChatSummary(chatId, senderUid, "", msgType, now)
    }.rethrowCancellation()

    /**
     * Fase 1 ("1 visual"): blocca atomicamente l'apertura via transazione Firestore
     * al solo destinatario e legge i dati Base64 dell'immagine in memoria.
     */
    suspend fun claimViewOncePhoto(
        chatId: String,
        messageId: String,
        viewerUid: String
    ): Result<String> = runCatching {
        if (chatId.isBlank() || messageId.isBlank() || viewerUid.isBlank()) {
            throw IllegalArgumentException("invalid_args")
        }
        val firestore = db()
        val msgRef = firestore.collection("chats")
            .document(chatId)
            .collection("messages")
            .document(messageId)

        val now = System.currentTimeMillis()
        firestore.runTransaction { tx ->
            val snap = tx.get(msgRef)
            if (!snap.exists()) throw IllegalStateException("not_found")
            val senderUid = snap.getString("senderUid").orEmpty()
            val type = MessageType.fromRaw(snap.getString("type"))
            val claimedBy = snap.getString("claimedBy").orEmpty()
            val opened = (snap.get("openedBy") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            val b64 = snap.getString("imageBase64").orEmpty()

            if (type != MessageType.PHOTO_VIEW_ONCE) throw IllegalStateException("not_view_once")
            if (senderUid == viewerUid) throw IllegalStateException("sender_cannot_open")
            if (claimedBy.isNotBlank() || opened.contains(viewerUid) || b64.isBlank()) {
                throw IllegalStateException("already_opened")
            }

            tx.update(
                msgRef,
                mapOf(
                    "claimedBy" to viewerUid,
                    "claimedAtMs" to now
                )
            )
            b64
        }.await()
    }.rethrowCancellation()

    /**
     * Fase 2 ("1 visual"): dopo la chiusura da parte del destinatario,
     * aggiorna il messaggio come visualizzato (openedBy) e svuota subito
     * imageBase64 e photoUrl su Firestore.
     */
    suspend fun markViewOnceConsumedAndWipe(
        chatId: String,
        messageId: String,
        viewerUid: String
    ): Result<Unit> = runCatching {
        if (chatId.isBlank() || messageId.isBlank() || viewerUid.isBlank()) return@runCatching
        val msgRef = db().collection("chats")
            .document(chatId)
            .collection("messages")
            .document(messageId)

        msgRef.update(
            mapOf(
                "openedBy" to FieldValue.arrayUnion(viewerUid),
                "imageBase64" to "",
                "photoUrl" to ""
            )
        ).await()
        Unit
    }.rethrowCancellation()

    private suspend fun touchChatSummary(
        chatId: String,
        senderUid: String,
        lastMessage: String,
        type: MessageType,
        nowMs: Long
    ) {
        db().collection("chats")
            .document(chatId)
            .set(
                mapOf(
                    "lastMessage" to lastMessage.take(InputValidation.MESSAGE_MAX),
                    "lastMessageType" to type.raw,
                    "lastSenderUid" to senderUid,
                    "lastMessageAtMs" to nowMs
                ),
                SetOptions.merge()
            )
            .await()
    }

    private fun DocumentSnapshot.toFriendshipEntry(myUid: String): FriendshipEntry? {
        val users = (get("users") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        if (users.size != 2) return null
        val peerUid = users.firstOrNull { it != myUid } ?: return null
        return FriendshipEntry(
            id = id,
            users = users,
            requesterUid = getString("requesterUid").orEmpty(),
            receiverUid = getString("receiverUid").orEmpty(),
            status = FriendshipStatus.fromRaw(getString("status")),
            peerUid = peerUid,
            createdAtMs = (get("createdAtMs") as? Number)?.toLong() ?: 0L,
            updatedAtMs = (get("updatedAtMs") as? Number)?.toLong() ?: 0L
        )
    }

    private fun DocumentSnapshot.toChatSummary(myUid: String): ChatSummary? {
        val participants = (get("participants") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        if (participants.size != 2) return null
        val peerUid = participants.firstOrNull { it != myUid } ?: return null
        return ChatSummary(
            chatId = id,
            participants = participants,
            peerUid = peerUid,
            lastMessage = getString("lastMessage").orEmpty(),
            lastMessageType = MessageType.fromRaw(getString("lastMessageType")),
            lastSenderUid = getString("lastSenderUid").orEmpty(),
            lastMessageAtMs = (get("lastMessageAtMs") as? Number)?.toLong() ?: 0L
        )
    }

    private fun DocumentSnapshot.toChatMessage(): ChatMessage? {
        val sender = getString("senderUid").orEmpty()
        if (sender.isBlank()) return null
        val opened = (get("openedBy") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        return ChatMessage(
            id = id,
            senderUid = sender,
            type = MessageType.fromRaw(getString("type")),
            text = getString("text").orEmpty(),
            photoUrl = getString("photoUrl").orEmpty(),
            imageBase64 = getString("imageBase64").orEmpty(),
            claimedBy = getString("claimedBy").orEmpty(),
            claimedAtMs = (get("claimedAtMs") as? Number)?.toLong() ?: 0L,
            openedBy = opened,
            createdAtMs = (get("createdAtMs") as? Number)?.toLong() ?: 0L
        )
    }

    private fun <T> Result<T>.rethrowCancellation(): Result<T> {
        exceptionOrNull()?.let { if (it is CancellationException) throw it }
        return this
    }
}
