package com.example.ui.camera

/*
 * FollowersStats.kt – conteggio follower del profilo e filtro condiviso degli amici.
 * Regola: ogni amico accettato vale un follower (esclusi gli utenti bloccati).
 * Quando accetti una richiesta il numero sale, quando rimuovi un amico o lo blocchi scende.
 */

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.motion.bounceClick
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

object FollowersStats {
    /** Account ufficiali il cui conteggio follower riflette il totale utenti registrati. */
    fun isOfficialAccount(username: String?): Boolean = isOwnerUsername(username)

    /**
     * Legge il totale utenti da `meta/app_stats.totalUsers` con fallback sulla
     * query aggregata `users.count()` (nessuna lista pubblica di follower esposta).
     */
    suspend fun fetchTotalUsersCount(): Int? {
        val firestore = runCatching { FirebaseFirestore.getInstance() }.getOrNull() ?: return null
        val fromMeta = runCatching {
            val snap = firestore.collection("meta").document("app_stats").get().await()
            (snap.get("totalUsers") as? Number)?.toInt()?.takeIf { it > 0 }
        }.getOrNull()
        if (fromMeta != null) return fromMeta
        return runCatching {
            firestore.collection("users")
                .count()
                .get(AggregateSource.SERVER)
                .await()
                .count
                .toInt()
                .takeIf { it >= 0 }
        }.getOrNull()
    }

    /**
     * Restituisce il conteggio follower effettivo: per gli account ufficiali usa
     * il maggiore tra amici accettati/fallback e totale utenti, lasciando separata
     * la logica di amicizia e accesso alle chat dirette.
     */
    suspend fun effectiveCount(username: String?, fallbackCount: Int): Int {
        val safeFallback = fallbackCount.coerceAtLeast(0)
        if (!isOfficialAccount(username)) return safeFallback
        val total = fetchTotalUsersCount() ?: return safeFallback
        return maxOf(safeFallback, total)
    }

    /** Elenco amici accettati, escludendo gli utenti bloccati (riutilizzato da Chat e Profilo). */
    fun acceptedFriends(friends: List<FriendshipEntry>, blocked: Set<String>): List<FriendshipEntry> =
        friends.filter { it.status == FriendshipStatus.ACCEPTED && it.peerUid !in blocked }

    /** Un follower per ogni amico accettato, escludendo gli utenti bloccati. */
    fun count(friends: List<FriendshipEntry>, blocked: Set<String>): Int =
        acceptedFriends(friends, blocked).size

    /** Formattazione compatta uniforme in tutte le lingue: 0..999 esatto, poi 1,2k / 12k. */
    fun formatCount(count: Int): String {
        if (count <= 0) return "0"
        if (count < 1000) return count.toString()
        if (count < 10_000) {
            val tenths = count / 100
            val whole = tenths / 10
            val frac = tenths % 10
            return if (frac == 0) "${whole}k" else "${whole},${frac}k"
        }
        if (count < 1_000_000) {
            return "${count / 1000}k"
        }
        if (count < 10_000_000) {
            val tenths = count / 100_000
            val whole = tenths / 10
            val frac = tenths % 10
            return if (frac == 0) "${whole}M" else "${whole},${frac}M"
        }
        return "${count / 1_000_000}M"
    }
}

@Composable
fun FollowersPill(
    count: Int,
    accentColor: Color,
    trans: (String, String, String, String, String, String) -> String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(50)
    val baseModifier = modifier
        .defaultMinSize(minHeight = 40.dp)
        .clip(shape)
        .let { m -> if (onClick != null) m.bounceClick(onClick = onClick) else m }
        .background(Color.White.copy(alpha = 0.06f), shape)
        .border(1.dp, accentColor.copy(alpha = 0.35f), shape)
        .padding(horizontal = 16.dp, vertical = 9.dp)
        .testTag("profile_followers_pill")

    Row(
        modifier = baseModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Person,
            contentDescription = trans("Followers", "Follower", "Abonnés", "Follower", "Seguidores", "Подписчики"),
            tint = accentColor,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = FollowersStats.formatCount(count),
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = trans("followers", "follower", "abonnés", "Follower", "seguidores", "подписчики"),
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
