package com.example.ui.camera

// =============================================================================
//  ROOT TAB CHAT: GESTISCE TRANSIZIONE TRA LISTA CHAT E CONVERSAZIONE 1-A-1
//  Reset automatico dello stato se avviene un logout.
// =============================================================================

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import com.example.data.forum.FORUM_CHANNEL_ID
import com.example.ui.forum.ForumScreen

@Composable
fun ChatTabRoot(
    accentColor: Color,
    trans: Trans6,
    onOpenLinks: () -> Unit,
    initialChat: ChatSummary? = null,
    onInitialChatConsumed: () -> Unit = {},
    onOpenThreadChange: (String?) -> Unit = {}
) {
    var selectedChat by remember { mutableStateOf<ChatSummary?>(null) }
    var showForum by remember { mutableStateOf(false) }
    val authRev by ChatIdentity.authRevision.collectAsState()

    LaunchedEffect(selectedChat?.chatId, showForum) {
        onOpenThreadChange(selectedChat?.chatId ?: if (showForum) FORUM_CHANNEL_ID else null)
    }

    LaunchedEffect(initialChat) {
        if (initialChat != null) {
            showForum = false
            selectedChat = initialChat
            onInitialChatConsumed()
        }
    }

    LaunchedEffect(authRev) {
        if (!StudioDemoChat.isEnabled() && ChatIdentity.currentUid().isNullOrBlank()) {
            selectedChat = null
            showForum = false
        }
    }

    BackHandler(enabled = selectedChat != null || showForum) {
        if (showForum) showForum = false else selectedChat = null
    }

    AnimatedContent(
        targetState = Triple(selectedChat, showForum, Unit),
        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
        label = "chatTabNavigation"
    ) { (chat, forumOpen, _) ->
        PageGuard {
            when {
                forumOpen -> ForumScreen(
                    onBack = { showForum = false },
                    accentColor = accentColor
                )
                chat == null -> ChatListScreen(
                    accentColor = accentColor,
                    trans = trans,
                    onOpenChat = { selectedChat = it },
                    onOpenLinks = onOpenLinks,
                    onOpenForum = { showForum = true }
                )
                else -> ChatThreadScreen(
                    chat = chat,
                    accentColor = accentColor,
                    trans = trans,
                    onBack = { selectedChat = null }
                )
            }
        }
    }
}
