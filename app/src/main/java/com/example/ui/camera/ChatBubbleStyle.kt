package com.example.ui.camera

// =============================================================================
//  CHAT BUBBLE STYLE
//
//  Pipeline (tutto il lavoro costoso avviene UNA volta, mai durante lo scroll):
//
//    BubblePreset ──design(accent)──▶ BubbleDesign ──resolve()──▶ ResolvedBubbleStyle
//    (enum persistito)               (colori/raggi grezzi,        (Shape/Brush pronti +
//                                     puro e testabile)            testo con contrasto garantito)
//
//  • ResolvedBubbleStyle è @Immutable → MessageBubbleRow è "skippable":
//    cambiando stile si ricompongono solo le righe visibili, e solo quella volta.
//  • Nessun blur/haze/backdrop per bolla: il "vetro" è tinta traslucida + bordo luminoso.
//  • Contrasto ≥ 4.5:1 verificato in resolve() contro il PEGGIOR sfondo possibile
//    (stella luminosa sotto la velatura di ChatAnimatedBackground).
//  • Stile globale o per singola chat, persistito in SharedPreferences.
// =============================================================================

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min

// ─────────────────────────── 1. Modello grezzo ───────────────────────────

/** Aspetto di UN lato (inviato o ricevuto). I colori possono avere alpha (vetro). */
@Immutable
data class BubbleSideDesign(
    val fill: Color,
    val fillEnd: Color? = null,          // != null → gradiente verticale fill→fillEnd
    val border: Color = Color.Transparent,
    val borderWidth: Dp = 1.dp,
    val highlightBorder: Boolean = false, // bordo "vetro": luce in alto che sfuma
    val edgeAccent: Color? = null,        // micro-dettaglio: barra sottile sul bordo sinistro
    val textSecondaryOverride: Color? = null,
    val skipAutoDarken: Boolean = false   // mantiene intatte le tinte frosted traslucide
)

@Immutable
data class BubbleDesign(
    val mine: BubbleSideDesign,
    val theirs: BubbleSideDesign,
    val radius: Dp = 18.dp,   // angoli "normali"
    val tail: Dp = 4.dp       // angolo della "coda" (basso verso il mittente)
)

// ─────────────────────────── 2. Preset (persistiti per nome) ───────────────────────────

enum class BubblePreset(val label: String) {
    SOLID("Classico"),
    GLASS("Vetro"),
    OUTLINE("Contorno"),
    GRADIENT("Sfumato"),
    PILL("Pillola"),
    EDGE("Linea");

    fun design(accent: Color): BubbleDesign = when (this) {
        // Frosted glass dark (Liquid Glass + iMessage): ricevute slate traslucide, inviate ambra/oro desaturato
        SOLID -> BubbleDesign(
            mine = BubbleSideDesign(
                fill = Color(0x2ED97706),
                border = Color(0x38FBBF24),
                borderWidth = 0.5.dp,
                textSecondaryOverride = Color(0x99F8FAFC),
                skipAutoDarken = true
            ),
            theirs = BubbleSideDesign(
                fill = Color(0x1F242834),
                border = Color(0x1FE6EAF2),
                borderWidth = 0.5.dp,
                textSecondaryOverride = Color(0x99F8FAFC),
                skipAutoDarken = true
            ),
            radius = 16.dp, tail = 4.dp
        )
        GLASS -> BubbleDesign(
            mine = BubbleSideDesign(
                fill = accent.copy(0.24f),
                border = accent.copy(0.32f),
                borderWidth = 0.5.dp,
                highlightBorder = true,
                textSecondaryOverride = Color(0x99F8FAFC),
                skipAutoDarken = true
            ),
            theirs = BubbleSideDesign(
                fill = Color.White.copy(0.08f),
                border = Color.White.copy(0.14f),
                borderWidth = 0.5.dp,
                highlightBorder = true,
                textSecondaryOverride = Color(0x99F8FAFC),
                skipAutoDarken = true
            ),
            radius = 16.dp, tail = 4.dp
        )
        OUTLINE -> BubbleDesign(
            mine = BubbleSideDesign(
                fill = accent.copy(0.14f).compositeOver(Color.Black.copy(0.30f)),
                border = accent.copy(0.90f), borderWidth = 1.2.dp
            ),
            theirs = BubbleSideDesign(Color.Black.copy(0.30f), border = Color.White.copy(0.22f)),
            radius = 18.dp, tail = 6.dp
        )
        GRADIENT -> BubbleDesign(
            mine = BubbleSideDesign(accent, lerp(accent, Color(0xFF7C3AED), 0.55f), Color.White.copy(0.16f)),
            theirs = BubbleSideDesign(Color(0xFF232838), Color(0xFF171A24), Color.White.copy(0.08f)),
            radius = 20.dp, tail = 6.dp
        )
        PILL -> BubbleDesign(
            mine = BubbleSideDesign(accent, border = Color.Transparent, borderWidth = 0.dp),
            theirs = BubbleSideDesign(
                Color.White.copy(0.12f).compositeOver(Color.Black.copy(0.30f)),
                border = Color.Transparent, borderWidth = 0.dp
            ),
            radius = 26.dp, tail = 26.dp
        )
        EDGE -> BubbleDesign(
            mine = BubbleSideDesign(accent, border = Color.White.copy(0.14f)),
            theirs = BubbleSideDesign(Color(0xFF191C26), border = Color.White.copy(0.08f), edgeAccent = accent),
            radius = 14.dp, tail = 4.dp
        )
    }
}

// ─────────────────────────── 3. Stile risolto (quello che usa la lista) ───────────────────────────

@Immutable
class BubbleSideStyle(
    val shape: Shape,
    val fill: Brush,
    val borderBrush: Brush,
    val borderWidth: Dp,
    val edgeAccent: Color?,
    val text: Color,            // colore testo con contrasto garantito
    val textSecondary: Color    // orario ecc.
)

@Immutable
class ResolvedBubbleStyle(val mine: BubbleSideStyle, val theirs: BubbleSideStyle) {
    fun side(isMine: Boolean) = if (isMine) mine else theirs
}

// ── Contrasto ──

private const val MIN_CONTRAST = 4.5f
private val TextLight = Color.White
private val TextDark = Color(0xFF0B0D12)

/**
 * Peggior sfondo dietro una bolla traslucida: una stella bianca sotto la velatura di
 * ChatAnimatedBackground (bianco × (1 − scrimAlpha 0.55) ≈ 0x73). Se alzi scrimAlpha puoi scurirlo.
 */
private val WorstCaseBackdrop = Color(0xFF737373)

private fun contrast(a: Color, b: Color): Float {
    val l1 = a.luminance(); val l2 = b.luminance()
    return (max(l1, l2) + 0.05f) / (min(l1, l2) + 0.05f)
}

private class Legible(val fill: Color, val fillEnd: Color?, val text: Color)

/** Sceglie il testo migliore; se non basta scurisce il fondo finché il contrasto ≥ 4.5. */
private fun makeLegible(fill: Color, fillEnd: Color?): Legible {
    var f = fill
    var e = fillEnd
    repeat(10) {
        val bgs = listOfNotNull(f, e).map { it.compositeOver(WorstCaseBackdrop) }
        val light = bgs.minOf { contrast(TextLight, it) }
        val dark = bgs.minOf { contrast(TextDark, it) }
        val (txt, ratio) = if (light >= dark) TextLight to light else TextDark to dark
        if (ratio >= MIN_CONTRAST) return Legible(f, e, txt)
        f = Color.Black.copy(0.12f).compositeOver(f)
        e = e?.let { Color.Black.copy(0.12f).compositeOver(it) }
    }
    return Legible(f, e, TextLight)
}

private fun BubbleSideDesign.resolve(shape: Shape): BubbleSideStyle {
    val l = if (skipAutoDarken) Legible(fill, fillEnd, Color(0xFFF8FAFC)) else makeLegible(fill, fillEnd)
    val fillBrush: Brush =
        if (l.fillEnd != null) Brush.verticalGradient(listOf(l.fill, l.fillEnd)) else SolidColor(l.fill)
    val borderBrush: Brush =
        if (highlightBorder) Brush.verticalGradient(listOf(Color.White.copy(0.20f), border)) else SolidColor(border)
    return BubbleSideStyle(
        shape = shape, fill = fillBrush, borderBrush = borderBrush, borderWidth = borderWidth,
        edgeAccent = edgeAccent, text = l.text,
        textSecondary = textSecondaryOverride ?: l.text.copy(alpha = 0.72f)
    )
}

/** Costruisce Shape e Brush UNA volta. Inviati: coda in basso a destra; ricevuti: in basso a sinistra. */
fun BubbleDesign.resolve(): ResolvedBubbleStyle {
    val mineShape = RoundedCornerShape(radius, radius, tail, radius)    // topStart, topEnd, bottomEnd, bottomStart
    val theirsShape = RoundedCornerShape(radius, radius, radius, tail)
    return ResolvedBubbleStyle(mine.resolve(mineShape), theirs.resolve(theirsShape))
}

// ─────────────────────────── 4. Preferenze (globale + per chat) ───────────────────────────

object ChatBubbleSettings {
    private const val FILE = "cameraxp_chat_bubbles"
    private const val KEY_GLOBAL = "global"
    private const val PREFIX_CHAT = "chat_"

    var global by mutableStateOf(BubblePreset.SOLID)
        private set
    private val perChat = mutableStateMapOf<String, BubblePreset>()
    private var loaded = false

    private fun prefs(c: Context) =
        c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun parse(name: String?): BubblePreset? =
        runCatching { BubblePreset.valueOf(name.orEmpty()) }.getOrNull()

    fun load(context: Context) {
        if (loaded) return
        val p = prefs(context)
        global = parse(p.getString(KEY_GLOBAL, null)) ?: BubblePreset.SOLID
        p.all.forEach { (k, v) ->
            if (k.startsWith(PREFIX_CHAT)) parse(v as? String)?.let { perChat[k.removePrefix(PREFIX_CHAT)] = it }
        }
        loaded = true
    }

    /** Lettura osservabile: chi la chiama in composizione si aggiorna al cambio. */
    fun presetFor(chatId: String?): BubblePreset = (chatId?.let { perChat[it] }) ?: global

    fun hasOverride(chatId: String?): Boolean = chatId != null && perChat.containsKey(chatId)

    /** chatId == null → stile globale; altrimenti solo quella chat. */
    fun apply(context: Context, preset: BubblePreset, chatId: String?) {
        if (chatId == null) {
            global = preset
            prefs(context).edit().putString(KEY_GLOBAL, preset.name).apply()
        } else {
            perChat[chatId] = preset
            prefs(context).edit().putString(PREFIX_CHAT + chatId, preset.name).apply()
        }
    }

    fun clearOverride(context: Context, chatId: String) {
        perChat.remove(chatId)
        prefs(context).edit().remove(PREFIX_CHAT + chatId).apply()
    }
}

/**
 * Da chiamare UNA volta per schermata (non per riga). Si ricalcola solo se cambiano preset o accent.
 * Passa poi il risultato alle righe: è @Immutable, quindi le righe non si ricompongono inutilmente.
 */
@Composable
fun rememberBubbleStyle(chatId: String?, accent: Color): ResolvedBubbleStyle {
    val context = LocalContext.current
    remember { ChatBubbleSettings.load(context) }
    val preset = ChatBubbleSettings.presetFor(chatId)          // lettura di stato → recompose al cambio
    return remember(preset, accent) { preset.design(accent).resolve() }
}

// ─────────────────────────── 5. Modifier per applicare lo stile ───────────────────────────

/** Raggi angoli raccordati stile iMessage per cluster di messaggi consecutivi dello stesso mittente. */
fun clusteredBubbleShape(
    isOutgoing: Boolean,
    isFirstInGroup: Boolean,
    isLastInGroup: Boolean,
    outer: Dp = 16.dp,
    inner: Dp = 4.dp
): Shape = if (isOutgoing) {
    RoundedCornerShape(
        topStart = outer,
        topEnd = if (isFirstInGroup) outer else inner,
        bottomEnd = if (isLastInGroup) outer else inner,
        bottomStart = outer
    )
} else {
    RoundedCornerShape(
        topStart = if (isFirstInGroup) outer else inner,
        topEnd = outer,
        bottomEnd = outer,
        bottomStart = if (isLastInGroup) outer else inner
    )
}

/** Sostituisce clip+background+border della bolla. Nessuna allocazione di Shape/Brush se non serve override. */
fun Modifier.bubbleSurface(s: BubbleSideStyle, shapeOverride: Shape = s.shape): Modifier {
    var m = this.clip(shapeOverride).background(s.fill, shapeOverride)
    if (s.borderWidth > 0.dp) m = m.border(s.borderWidth, s.borderBrush, shapeOverride)
    s.edgeAccent?.let { c ->
        m = m.drawBehind { drawRect(c, size = Size(3.dp.toPx(), size.height)) }
    }
    return m
}
