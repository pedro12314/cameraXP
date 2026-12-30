package com.example.data.forum

import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties

const val FORUM_CHANNEL_ID = "cameraXP_forum"

@IgnoreExtraProperties
data class ForumMessage(
    val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val text: String = "",
    val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ForumMembership(
    val role: String = "read_only",
    val joinedAt: Timestamp? = null,
    val canLeave: Boolean = false
)

@IgnoreExtraProperties
data class ForumChannel(
    val name: String = "cameraXP forum",
    val readOnlyForMembers: Boolean = true,
    val adminUids: List<String> = emptyList()
)
