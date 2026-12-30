package com.example.ui.camera

// =============================================================================
//  MODELLI DATI CHAT PRIVATA 1-A-1 (100% Firestore con immagini JPEG Base64)
// =============================================================================

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap

enum class MessageType(val raw: String) {
    TEXT("text"),
    PHOTO_NORMAL("photo_normal"),
    PHOTO_VIEW_ONCE("photo_view_once");

    companion object {
        fun fromRaw(raw: String?): MessageType =
            entries.firstOrNull { it.raw == raw } ?: TEXT
    }
}

enum class FriendshipStatus(val raw: String) {
    PENDING("pending"),
    ACCEPTED("accepted"),
    DECLINED("declined");

    companion object {
        fun fromRaw(raw: String?): FriendshipStatus =
            entries.firstOrNull { it.raw == raw } ?: PENDING
    }
}

data class ChatUser(
    val uid: String = "",
    val username: String = "",
    val displayName: String = "",
    val avatarEmoji: String = "",
    val avatarColorArgb: Long = 0xFF42A5F5,
    val avatarBase64: String = "",
    val bannerBase64: String = "",
    val bio: String = "",
    val frame: String = "none",
    val badge: String = "auto",
    val followersCount: Int = 0,
    val createdAtMs: Long = 0L
)

data class ChatMessage(
    val id: String = "",
    val senderUid: String = "",
    val type: MessageType = MessageType.TEXT,
    val text: String = "",
    val photoUrl: String = "",
    val imageBase64: String = "",
    val claimedBy: String = "",
    val claimedAtMs: Long = 0L,
    val openedBy: List<String> = emptyList(),
    val createdAtMs: Long = 0L
)

data class ChatSummary(
    val chatId: String = "",
    val participants: List<String> = emptyList(),
    val peerUid: String = "",
    val peer: ChatUser? = null,
    val lastMessage: String = "",
    val lastMessageType: MessageType = MessageType.TEXT,
    val lastSenderUid: String = "",
    val lastMessageAtMs: Long = 0L
)

data class FriendshipEntry(
    val id: String = "",
    val users: List<String> = emptyList(),
    val requesterUid: String = "",
    val receiverUid: String = "",
    val status: FriendshipStatus = FriendshipStatus.PENDING,
    val peerUid: String = "",
    val peer: ChatUser? = null,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

data class BlockEntry(
    val id: String = "",
    val blockerUid: String = "",
    val blockedUid: String = "",
    val peer: ChatUser? = null,
    val createdAtMs: Long = 0L
)

sealed interface OnceViewState {
    data object Hidden : OnceViewState
    data object Loading : OnceViewState
    data class Ready(
        val chatId: String,
        val messageId: String,
        val viewerUid: String,
        val bitmap: ImageBitmap,
        internal val backingBitmap: Bitmap? = null
    ) : OnceViewState
    data class Error(val key: String) : OnceViewState
}
