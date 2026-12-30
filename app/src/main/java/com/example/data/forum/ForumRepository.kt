package com.example.data.forum

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class ForumRepository(
    private val db: FirebaseFirestore? = runCatching { FirebaseFirestore.getInstance() }.getOrNull(),
    private val auth: FirebaseAuth? = runCatching { FirebaseAuth.getInstance() }.getOrNull()
) {
    private val channelRef get() = db?.collection("channels")?.document(FORUM_CHANNEL_ID)
    private val membersRef get() = channelRef?.collection("members")
    private val messagesRef get() = channelRef?.collection("messages")

    val uid: String? get() = runCatching { auth?.currentUser?.uid }.getOrNull()

    /**
     * Chiamata dopo login/registrazione.
     * Crea la membership read_only se non esiste già.
     * Ritorna true se l'utente è stato aggiunto ORA (per mostrare l'avviso).
     */
    suspend fun ensureMembership(): Boolean {
        val u = uid ?: return false
        val mRef = membersRef ?: return false
        return try {
            val doc = mRef.document(u).get().await()
            if (doc.exists()) return false
            mRef.document(u).set(
                mapOf(
                    "role" to "read_only",
                    "joinedAt" to Timestamp.now(),
                    "canLeave" to false
                )
            ).await()
            true
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "ensureMembership failed", e)
            false
        }
    }

    /** Unico admin autorizzato a scrivere nel forum: @pedrotech33. */
    suspend fun isAdmin(): Boolean {
        val u = uid ?: return false
        val firestore = db ?: return false
        return try {
            val unameDoc = firestore.collection("usernames")
                .document(FORUM_ADMIN_USERNAME)
                .get()
                .await()
            unameDoc.getString("uid") == u
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "isAdmin check failed", e)
            false
        }
    }

    /** Flusso messaggi ordinati per data. */
    fun messagesFlow(): Flow<List<ForumMessage>> = callbackFlow {
        val ref = messagesRef
        if (ref == null || uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = ref
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "messagesFlow listener error", err)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { d ->
                    val m = runCatching { d.toObject(ForumMessage::class.java) }.getOrNull()
                    m?.copy(id = d.id)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    /** Solo @pedrotech33. */
    suspend fun sendMessage(text: String): Result<Unit> {
        val u = uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = messagesRef ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        if (!isAdmin()) {
            return Result.failure(IllegalStateException("Solo @$FORUM_ADMIN_USERNAME può scrivere nel forum"))
        }
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_MESSAGE_LEN) {
            return Result.failure(IllegalArgumentException("Invalid message length"))
        }
        val doc = ref.document()
        val data = mapOf(
            "authorUid" to u,
            "authorName" to "@$FORUM_ADMIN_USERNAME",
            "text" to trimmed,
            "createdAt" to Timestamp.now()
        )
        return try {
            doc.set(data).await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Una-tantum: seed del canale (scrittura consentita solo a @pedrotech33). */
    suspend fun seedChannel(adminUids: List<String> = emptyList()) {
        val cRef = channelRef ?: return
        cRef.set(
            mapOf(
                "name" to "cameraXP forum",
                "readOnlyForMembers" to true,
                "adminUsernames" to listOf(FORUM_ADMIN_USERNAME),
                "adminUids" to adminUids,
                "createdAt" to Timestamp.now()
            )
        ).await()
    }

    companion object {
        private const val TAG = "ForumRepository"
        private const val MAX_MESSAGE_LEN = 2000
        const val FORUM_ADMIN_USERNAME = "pedrotech33"
        val FORUM_ADMIN_USERNAMES = setOf(FORUM_ADMIN_USERNAME)
    }
}
