package com.example.ui.camera

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import com.example.ui.motion.perfShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.kyant.backdrop.backdrops.LayerBackdrop

internal object ChatSafetyNoticeStore {
    private const val PREFS_NAME = "cameraxp_chat_safety_notice"
    private const val KEY_ACK_USERNAMES = "acknowledged_usernames"

    private fun normalize(username: String?): String =
        username?.trim()?.lowercase().orEmpty()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun markPending(context: Context, username: String?) {
        val key = normalize(username)
        if (key.isEmpty()) return
        val p = prefs(context)
        val current = p.getStringSet(KEY_ACK_USERNAMES, emptySet()) ?: return
        if (key !in current) return
        val next = current.toMutableSet()
        next.remove(key)
        p.edit().putStringSet(KEY_ACK_USERNAMES, next).apply()
    }

    fun isPending(context: Context, username: String?): Boolean {
        val key = normalize(username)
        if (key.isEmpty()) return false
        return prefs(context).getStringSet(KEY_ACK_USERNAMES, emptySet())?.contains(key) != true
    }

    fun markAcknowledged(context: Context, username: String?) {
        val key = normalize(username)
        if (key.isEmpty()) return
        val p = prefs(context)
        val next = p.getStringSet(KEY_ACK_USERNAMES, emptySet())?.toMutableSet() ?: mutableSetOf()
        next.add(key)
        p.edit().putStringSet(KEY_ACK_USERNAMES, next).apply()
    }
}

@Composable
internal fun ChatSafetyNoticeOverlay(
    visible: Boolean,
    backdrop: LayerBackdrop,
    onAcknowledge: () -> Unit
) {
    if (visible) {
        BackHandler(enabled = true) { onAcknowledge() }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(140))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { /* block background taps until Understood */ }
                )
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            val cardShape = RoundedCornerShape(34.dp)
            val rimBrush = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.45f),
                    Color.White.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.28f)
                )
            )
            val iconShape = RoundedCornerShape(16.dp)

            Box(
                modifier = Modifier
                    .animateEnterExit(
                        enter = scaleIn(
                            initialScale = 0.92f,
                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
                        ),
                        exit = scaleOut(targetScale = 0.95f, animationSpec = tween(140))
                    )
                    .widthIn(max = 336.dp)
                    .fillMaxWidth()
                    .perfShadow(elevation = 24.dp, shape = cardShape, spotColor = Color.Black.copy(alpha = 0.55f))
                    .liquidGlass(
                        shape = cardShape,
                        refractionHeight = 16.dp,
                        refractionAmount = 22.dp,
                        blurRadius = 26.dp,
                        tint = Color(0xFF1A1B20).copy(alpha = 0.72f),
                        hasDepthEffect = true,
                        backdrop = backdrop
                    )
                    .border(1.dp, rimBrush, cardShape)
                    .testTag("chat_safety_notice_card")
                    .padding(horizontal = 26.dp, vertical = 26.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_art),
                        contentDescription = "cameraXP",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(58.dp)
                            .perfShadow(10.dp, iconShape)
                            .clip(iconShape)
                            .border(1.dp, Color.White.copy(alpha = 0.24f), iconShape)
                    )

                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = "Safety Notice",
                        color = Color(0xFFFFD54F),
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.2.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(16.dp))

                    Text(
                        text = "Use a unique password and never share it. Watch what you send (including 1-view) and keep in your gallery—a stolen account or device can expose chats and photos. Firebase handles auth/chat; the dev isn't involved, and account/content safety are on you.",
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal,
                        lineHeight = 22.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(26.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.20f))
                            .border(1.dp, Color.White.copy(alpha = 0.38f), CircleShape)
                            .testTag("chat_safety_notice_understood_button")
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(color = Color.White),
                                onClick = onAcknowledge
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Understood",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.1.sp
                        )
                    }
                }
            }
        }
    }
}
