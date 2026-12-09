package com.example.ui.camera

/*
 * ChristmasCode.kt - orologio del tema natalizio.
 * Mostra lo stato del codice e, mentre il tema è attivo, il tempo che manca alla scadenza
 * (aggiornato ogni secondo). Dopo il 6 gennaio mostra che il tema è bloccato per sempre.
 */

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** "now" che si aggiorna con un tick di 1 secondo solo quando serve (es. tema attivo). */
@Composable
fun rememberChristmasNow(enabled: Boolean = true): State<Long> =
    produceState(initialValue = System.currentTimeMillis(), key1 = enabled) {
        if (!enabled) return@produceState
        while (true) {
            val now = System.currentTimeMillis()
            val delayToNextSecond = (1000L - (now % 1000L)).coerceIn(200L, 1000L)
            kotlinx.coroutines.delay(delayToNextSecond)
            value = System.currentTimeMillis()
        }
    }

/** 12 giorni 04:33:10 (giorni nella lingua scelta). */
fun formatChristmasRemaining(ms: Long, dayLabel: String): String {
    val totalSec = ms.coerceAtLeast(0L) / 1000L
    val days = totalSec / 86_400L
    val h = (totalSec % 86_400L) / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    val hms = String.format(java.util.Locale.US, "%02d:%02d:%02d", h, m, s)
    return if (days > 0) "$days$dayLabel  $hms" else hms
}

@Composable
fun ChristmasCountdownBadge(
    accent: Color,
    trans: (String, String, String, String, String, String) -> String,
    modifier: Modifier = Modifier,
    refreshKey: Any? = Unit
) {
    val context = LocalContext.current
    var isTicking by remember(refreshKey) {
        mutableStateOf(CameraPreferences.christmasStatus(context) == CameraPreferences.ChristmasStatus.ACTIVE)
    }
    val now by rememberChristmasNow(enabled = isTicking)
    val status = remember(now, refreshKey) { CameraPreferences.christmasStatus(context, now) }
    LaunchedEffect(status) {
        isTicking = status == CameraPreferences.ChristmasStatus.ACTIVE
    }
    val remaining = remember(status, now) {
        if (status == CameraPreferences.ChristmasStatus.ACTIVE) {
            CameraPreferences.christmasRemainingMs(context, now)
        } else {
            0L
        }
    }
    val dayLabel = trans("d", "g", "j", "T", "d", "д")

    val (title, sub, color) = when (status) {
        CameraPreferences.ChristmasStatus.NOT_REDEEMED -> Triple(
            trans(
                "Christmas theme locked",
                "Tema natalizio bloccato",
                "Thème de Noël verrouillé",
                "Weihnachtsthema gesperrt",
                "Tema navideño bloqueado",
                "Рождественская тема заблокирована"
            ),
            trans(
                "Enter the code to unlock it. Usable until 6 January.",
                "Inserisci il codice per sbloccarlo. Utilizzabile fino al 6 gennaio.",
                "Saisissez le code pour le débloquer. Utilisable jusqu'au 6 janvier.",
                "Code zum Freischalten eingeben. Nutzbar bis zum 6. Januar.",
                "Introduce el código para desbloquearlo. Disponible hasta el 6 de enero.",
                "Введите код для разблокировки. Доступна до 6 января."
            ),
            Color.White.copy(alpha = 0.6f)
        )
        CameraPreferences.ChristmasStatus.ACTIVE -> Triple(
            trans(
                "Expires in ",
                "Scade tra ",
                "Expire dans ",
                "Läuft ab in ",
                "Caduca en ",
                "Истекает через "
            ) + formatChristmasRemaining(remaining, dayLabel),
            trans(
                "Available until 6 January, 23:59.",
                "Disponibile fino al 6 gennaio alle 23:59.",
                "Disponible jusqu'au 6 janvier, 23h59.",
                "Verfügbar bis zum 6. Januar, 23:59 Uhr.",
                "Disponible hasta el 6 de enero, 23:59.",
                "Доступна до 6 января, 23:59."
            ),
            accent
        )
        CameraPreferences.ChristmasStatus.EXPIRED -> Triple(
            trans("Expired", "Scaduto", "Expiré", "Abgelaufen", "Caducado", "Срок истёк"),
            trans(
                "Locked for good. It cannot be redeemed again.",
                "Bloccato per sempre: non è più riscattabile.",
                "Verrouillé définitivement. Impossible à réutiliser.",
                "Dauerhaft gesperrt. Nicht erneut einlösbar.",
                "Bloqueado para siempre. No se puede volver a canjear.",
                "Тема заблокирована навсегда. Повторная активация невозможна."
            ),
            Color(0xFFFF5252)
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(color.copy(alpha = 0.10f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = title,
            color = color,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = if (status == CameraPreferences.ChristmasStatus.ACTIVE) FontFamily.Monospace else null
        )
        Text(
            text = sub,
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}
