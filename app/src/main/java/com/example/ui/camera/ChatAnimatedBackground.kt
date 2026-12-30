package com.example.ui.camera

// =============================================================================
//  CHAT ANIMATED BACKGROUND
//  • Stili: OFF / STATIC / STARS (stelle cadenti) / AURORA (flusso fluido)
//  • Zero allocazioni per frame, nessuna recomposition durante l'animazione
//    (il tempo viene letto SOLO nella draw phase)
//  • Si ferma da solo quando l'app va sotto STARTED (onPause/onStop),
//    con risparmio energetico attivo o con "Rimuovi animazioni" di sistema
//  • Velatura (scrim) integrata: testo e bolle restano sempre leggibili
//  • Preferenze persistenti, globali o per singola chat
// =============================================================================

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

// ─────────────────────────── Modello + preferenze ───────────────────────────

enum class ChatBackgroundStyle(val label: String) {
    OFF("Nessuno"),
    STATIC("Statico"),
    STARS("Stelle"),
    AURORA("Aurora")
}

/**
 * Stato condiviso (Compose-observable) + persistenza SharedPreferences.
 * Singleton come CameraPreferences: l'impostazione cambia live nella chat.
 */
object ChatBackgroundSettings {
    private const val FILE = "cameraxp_chat_background"
    private const val KEY_STYLE = "style"
    private const val KEY_RESPECT_SAVER = "respect_power_saver"

    var style by mutableStateOf(ChatBackgroundStyle.STARS)
        private set
    var respectPowerSaver by mutableStateOf(true)
        private set

    private const val PREFIX_CHAT = "chat_"
    private val perChat = mutableStateMapOf<String, ChatBackgroundStyle>()
    private var loaded = false

    fun styleFor(chatId: String?): ChatBackgroundStyle = chatId?.let { perChat[it] } ?: style
    fun hasOverride(chatId: String): Boolean = perChat.containsKey(chatId)

    fun selectForChat(context: Context, chatId: String, value: ChatBackgroundStyle) {
        perChat[chatId] = value
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putString(PREFIX_CHAT + chatId, value.name).apply()
    }

    fun clearOverride(context: Context, chatId: String) {
        perChat.remove(chatId)
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().remove(PREFIX_CHAT + chatId).apply()
    }

    fun load(context: Context) {
        if (loaded) return
        val p = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        style = runCatching {
            ChatBackgroundStyle.valueOf(p.getString(KEY_STYLE, null).orEmpty())
        }.getOrDefault(ChatBackgroundStyle.STARS)
        respectPowerSaver = p.getBoolean(KEY_RESPECT_SAVER, true)
        p.all.forEach { (k, v) ->
            if (k.startsWith(PREFIX_CHAT)) {
                runCatching { ChatBackgroundStyle.valueOf(v as String) }.getOrNull()
                    ?.let { perChat[k.removePrefix(PREFIX_CHAT)] = it }
            }
        }
        loaded = true
    }

    fun selectStyle(context: Context, value: ChatBackgroundStyle) {
        style = value
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putString(KEY_STYLE, value.name).apply()
    }

    fun setRespectPowerSaver(context: Context, value: Boolean) {
        respectPowerSaver = value
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_RESPECT_SAVER, value).apply()
    }
}

// ─────────────────────────── Sfondo vero e proprio ───────────────────────────

@Composable
fun AnimatedChatBackground(
    style: ChatBackgroundStyle,
    accent: Color,
    modifier: Modifier = Modifier,
    paused: Boolean = false,
    /** 0..1: più alto = più scuro/leggibile. 0.45–0.65 è un buon intervallo. */
    scrimAlpha: Float = 0.55f
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val powerSave = rememberPowerSaveMode()
    val systemAnimationsOff = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val animate = style.isAnimated() && !paused && !systemAnimationsOff &&
        !(ChatBackgroundSettings.respectPowerSaver && powerSave)

    // Tempo e simulazione: stato letto SOLO nel draw → invalida solo il disegno, mai la composizione.
    var timeSec by remember { mutableFloatStateOf(0f) }
    val stars = remember { StarField(count = 48) }

    LaunchedEffect(animate, style) {
        if (!animate) return@LaunchedEffect
        // repeatOnLifecycle: il loop viene cancellato sotto STARTED (onPause/onStop/schermo spento)
        // e riparte da solo al ritorno in primo piano.
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var last = 0L
            while (isActive) {
                withFrameNanos { now ->
                    if (last != 0L) {
                        // dt clampato: dopo un hitch (tastiera, GC) niente salti
                        val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                        if (style == ChatBackgroundStyle.STARS) stars.step(dt)
                        timeSec += dt
                    }
                    last = now
                }
            }
        }
    }

    Box(
        modifier
            .fillMaxSize()
            // Layer dedicato: l'invalidazione dello sfondo non ri-registra il resto della UI
            .graphicsLayer()
            .drawWithCache {
                // ── Cache: ricostruita SOLO al cambio di size/accent/stile (mai per frame) ──
                val w = size.width
                val h = size.height
                val baseBrush = Brush.verticalGradient(listOf(Color(0xFF0B0E16), Color(0xFF05060A)))
                val scrimBrush = Brush.verticalGradient(
                    listOf(
                        Color.Black.copy(alpha = scrimAlpha * 0.75f),
                        Color.Black.copy(alpha = scrimAlpha)
                    )
                )
                val blobR = max(w, h) * 0.55f
                // Brush centrato su (0,0): si sposta con translate(), nessuna nuova allocazione per frame
                val blobA = Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.55f), Color.Transparent), Offset.Zero, blobR
                )
                val blobB = Brush.radialGradient(
                    listOf(Color(0xFF3B82F6).copy(alpha = 0.40f), Color.Transparent), Offset.Zero, blobR
                )
                val blobC = Brush.radialGradient(
                    listOf(Color(0xFFA855F7).copy(alpha = 0.35f), Color.Transparent), Offset.Zero, blobR
                )
                val starColor = Color.White
                val starTint = accent.copy(alpha = 1f)

                onDrawBehind {
                    drawRect(baseBrush)

                    when (style) {
                        ChatBackgroundStyle.STATIC -> {
                            translate(w * 0.25f, h * 0.2f) { drawCircle(blobA, blobR, Offset.Zero) }
                            translate(w * 0.8f, h * 0.85f) { drawCircle(blobB, blobR, Offset.Zero) }
                        }

                        ChatBackgroundStyle.AURORA -> {
                            val t = timeSec            // ← lettura in draw phase
                            val k = 0.12f              // velocità: bassa = fluido e rilassante
                            translate(w * (0.5f + 0.35f * sin(t * k * 6.28f)), h * (0.3f + 0.2f * cos(t * k * 4.1f))) {
                                drawCircle(blobA, blobR, Offset.Zero)
                            }
                            translate(w * (0.5f + 0.4f * cos(t * k * 5.2f + 1f)), h * (0.7f + 0.2f * sin(t * k * 3.7f))) {
                                drawCircle(blobB, blobR, Offset.Zero)
                            }
                            translate(w * (0.5f + 0.3f * sin(t * k * 4.4f + 2f)), h * (0.5f + 0.3f * cos(t * k * 5.9f))) {
                                drawCircle(blobC, blobR, Offset.Zero)
                            }
                        }

                        ChatBackgroundStyle.STARS -> {
                            translate(w * 0.5f, h * 0.15f) { drawCircle(blobA, blobR, Offset.Zero) }
                            val t = timeSec
                            val s = stars
                            for (i in 0 until s.count) {
                                val tw = 0.6f + 0.4f * sin(t * s.twinkle[i] + s.phase[i])
                                val a = s.alpha[i] * tw
                                val x = s.x[i] * w
                                val y = s.y[i] * h
                                // scia nella direzione opposta al moto
                                val tail = s.len[i] * h
                                drawLine(
                                    color = (if (s.tinted[i]) starTint else starColor).copy(alpha = a),
                                    start = Offset(x, y),
                                    end = Offset(x - (s.vx[i] * w) / (s.vy[i] * h) * tail, y - tail),
                                    strokeWidth = s.size[i],
                                    cap = StrokeCap.Round
                                )
                            }
                        }

                        else -> Unit
                    }

                    // Velatura: garantisce contrasto per testo/bolle indipendentemente dallo sfondo
                    drawRect(scrimBrush)
                }
            }
    )
}

private fun ChatBackgroundStyle.isAnimated() =
    this == ChatBackgroundStyle.STARS || this == ChatBackgroundStyle.AURORA

// ─────────────────────────── Simulazione stelle (SoA, niente oggetti per particella) ───────────────────────────

private class StarField(val count: Int) {
    val x = FloatArray(count)
    val y = FloatArray(count)
    val vx = FloatArray(count)       // frazioni di larghezza / s
    val vy = FloatArray(count)       // frazioni di altezza / s
    val len = FloatArray(count)      // lunghezza scia (frazione altezza)
    val size = FloatArray(count)     // spessore px
    val alpha = FloatArray(count)
    val twinkle = FloatArray(count)
    val phase = FloatArray(count)
    val tinted = BooleanArray(count)

    private val rnd = Random(42)

    init { for (i in 0 until count) spawn(i, anywhere = true) }

    private fun spawn(i: Int, anywhere: Boolean) {
        x[i] = rnd.nextFloat() * 1.2f
        y[i] = if (anywhere) rnd.nextFloat() else -rnd.nextFloat() * 0.2f
        vy[i] = 0.05f + rnd.nextFloat() * 0.16f   // più veloci = più "vicine"
        vx[i] = -vy[i] * 0.35f                    // leggera diagonale
        len[i] = 0.02f + vy[i] * 0.18f
        size[i] = 1.5f + vy[i] * 8f
        alpha[i] = 0.25f + rnd.nextFloat() * 0.55f
        twinkle[i] = 1.5f + rnd.nextFloat() * 3f
        phase[i] = rnd.nextFloat() * 6.28f
        tinted[i] = rnd.nextFloat() < 0.25f
    }

    fun step(dt: Float) {
        for (i in 0 until count) {
            x[i] += vx[i] * dt
            y[i] += vy[i] * dt
            if (y[i] > 1.1f || x[i] < -0.2f) spawn(i, anywhere = false)
        }
    }
}

// ─────────────────────────── Risparmio energetico ───────────────────────────

@Composable
private fun rememberPowerSaveMode(): Boolean {
    val context = LocalContext.current
    val pm = remember { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    var saver by remember { mutableStateOf(pm?.isPowerSaveMode == true) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                saver = pm?.isPowerSaveMode == true
            }
        }
        ContextCompat.registerReceiver(
            context, receiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose { context.unregisterReceiver(receiver) }
    }
    return saver
}
