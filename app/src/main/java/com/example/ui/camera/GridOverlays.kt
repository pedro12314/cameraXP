package com.example.ui.camera

// =============================================================================
//  GRIGLIE DI COMPOSIZIONE
//
//  14 stili invece della sola regola dei terzi. Si sceglie toccando l'icona griglia
//  in alto: si apre una fila di anteprime. Toccando di nuovo lo stile già scelto
//  cambia variante (spirale/triangoli/formati ruotano o si specchiano).
//
//   Off · 3×3 · 3×3+diagonali · 4×4 · 5×5 · 6×6 · Sezione aurea (φ) · Spirale aurea ·
//   Triangoli aurei · Diagonali · Centro · Simmetria · Formati (1:1, 4:5, 16:9, 2.39:1) · Ritratto
//
//  Nessuna dipendenza nuova.
// =============================================================================

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// ─────────────────────────────────────────────────────────────────────────────
//  1. STILI + PREFERENZE
// ─────────────────────────────────────────────────────────────────────────────

enum class GridStyle(val id: String, val hasVariants: Boolean = false) {
    OFF("off"),
    THIRDS("thirds"),
    THIRDS_DIAG("thirds_diag"),
    QUARTERS("quarters"),
    FIFTHS("fifths"),
    SIXTHS("sixths"),
    GOLDEN_RATIO("golden_ratio"),
    GOLDEN_SPIRAL("golden_spiral", hasVariants = true),
    GOLDEN_TRIANGLES("golden_triangles", hasVariants = true),
    DIAGONALS("diagonals"),
    CENTER("center"),
    SYMMETRY("symmetry"),
    FORMATS("formats", hasVariants = true),
    PORTRAIT("portrait");

    companion object {
        fun fromId(id: String?): GridStyle = values().firstOrNull { it.id == id } ?: OFF
    }
}

/** Salva lo stile scelto. Compatibile con la vecchia impostazione on/off (acceso = 3×3). */
object GridPrefs {
    private const val PREFS = "cameraxp_preferences"
    private const val KEY_STYLE = "pref_grid_style"
    private const val KEY_VARIANT = "pref_grid_variant"
    private const val KEY_OLD_ON_OFF = "pref_grid"

    fun getStyle(context: Context): GridStyle {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val saved = p.getString(KEY_STYLE, null)
        if (saved != null) return GridStyle.fromId(saved)
        return if (p.getBoolean(KEY_OLD_ON_OFF, false)) GridStyle.THIRDS else GridStyle.OFF
    }

    fun getVariant(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_VARIANT, 0)

    fun save(context: Context, style: GridStyle, variant: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_STYLE, style.id)
            .putInt(KEY_VARIANT, variant)
            .putBoolean(KEY_OLD_ON_OFF, style != GridStyle.OFF) // tiene allineato il vecchio flag
            .apply()
    }
}

fun gridLabel(
    style: GridStyle,
    trans: (String, String, String, String, String, String) -> String
): String = when (style) {
    GridStyle.OFF -> trans("Off", "Off", "Off", "Aus", "Off", "Выкл")
    GridStyle.THIRDS -> "3×3"
    GridStyle.THIRDS_DIAG -> "3×3 + X"
    GridStyle.QUARTERS -> "4×4"
    GridStyle.FIFTHS -> "5×5"
    GridStyle.SIXTHS -> "6×6"
    GridStyle.GOLDEN_RATIO -> trans("Golden", "Aurea φ", "Or φ", "Gold φ", "Áurea φ", "Золото φ")
    GridStyle.GOLDEN_SPIRAL -> trans("Spiral", "Spirale", "Spirale", "Spirale", "Espiral", "Спираль")
    GridStyle.GOLDEN_TRIANGLES -> trans("Triangles", "Triangoli", "Triangles", "Dreiecke", "Triángulos", "Треуг.")
    GridStyle.DIAGONALS -> trans("Diagonals", "Diagonali", "Diagonales", "Diagonal", "Diagonales", "Диагонали")
    GridStyle.CENTER -> trans("Center", "Centro", "Centre", "Mitte", "Centro", "Центр")
    GridStyle.SYMMETRY -> trans("Symmetry", "Simmetria", "Symétrie", "Symmetrie", "Simetría", "Симметрия")
    GridStyle.FORMATS -> trans("Formats", "Formati", "Formats", "Formate", "Formatos", "Форматы")
    GridStyle.PORTRAIT -> trans("Portrait", "Ritratto", "Portrait", "Porträt", "Retrato", "Портрет")
}

// ─────────────────────────────────────────────────────────────────────────────
//  2. DISEGNO (usato sia sul mirino sia nelle anteprime)
// ─────────────────────────────────────────────────────────────────────────────

private const val PHI = 1.6180339887f

/** Spirale aurea in coordinate [0,φ]×[0,1], calcolata una volta sola (archi di quarto di cerchio, raggio /φ). */
private val SPIRAL_POINTS: List<FloatArray> by lazy {
    val pts = ArrayList<FloatArray>()
    var cx = 1f; var cy = 0f        // centro del primo arco
    var ux = -1f; var uy = 0f       // direzione dal centro al punto di partenza
    var r = 1f
    val steps = 28
    for (k in 0 until 11) {
        for (s in 0..steps) {
            val th = (Math.PI / 2.0) * s / steps
            val c = cos(th).toFloat(); val sn = sin(th).toFloat()
            // rotazione di -θ (senso orario)
            val rx = ux * c + uy * sn
            val ry = -ux * sn + uy * c
            pts.add(floatArrayOf(cx + r * rx, cy + r * ry))
        }
        // fine arco: rotazione di -90°
        val nux = uy; val nuy = -ux
        val ex = cx + r * nux; val ey = cy + r * nuy
        val ncx = ex + (cx - ex) / PHI
        val ncy = ey + (cy - ey) / PHI
        cx = ncx; cy = ncy; ux = nux; uy = nuy; r /= PHI
    }
    pts
}

/**
 * Disegna lo stile nella dimensione di questo DrawScope.
 * [mini] = anteprima piccola: linee sottili, niente ombra.
 */
fun DrawScope.drawGridStyle(style: GridStyle, variant: Int, mini: Boolean, accent: Color) {
    if (style == GridStyle.OFF) return
    val w = size.width
    val h = size.height
    val sw = if (mini) 1f else 1.dp.toPx()
    val shadow = if (mini) 0f else 0.9f * sw

    fun ln(ax: Float, ay: Float, bx: Float, by: Float, alpha: Float = 0.55f, width: Float = sw) {
        if (shadow > 0f) {
            drawLine(Color.Black.copy(alpha = alpha * 0.45f), Offset(ax + shadow, ay + shadow), Offset(bx + shadow, by + shadow), width)
        }
        drawLine(Color.White.copy(alpha = alpha), Offset(ax, ay), Offset(bx, by), width)
    }
    fun dot(x: Float, y: Float, rDp: Float = 3f) {
        val rr = if (mini) 1.6f else rDp.dp.toPx()
        drawCircle(Color.White.copy(alpha = 0.8f), rr, Offset(x, y))
        if (!mini) drawCircle(Color.Black.copy(alpha = 0.25f), rr, Offset(x, y), style = Stroke(width = 1f))
    }
    fun divisions(nx: Int, ny: Int, alpha: Float = 0.5f) {
        for (i in 1 until nx) ln(w * i / nx, 0f, w * i / nx, h, alpha)
        for (j in 1 until ny) ln(0f, h * j / ny, w, h * j / ny, alpha)
    }
    fun diagonals(alpha: Float) {
        ln(0f, 0f, w, h, alpha)
        ln(w, 0f, 0f, h, alpha)
    }

    when (style) {
        GridStyle.OFF -> Unit

        GridStyle.THIRDS -> {
            divisions(3, 3)
            for (i in 1..2) for (j in 1..2) dot(w * i / 3f, h * j / 3f)
        }

        GridStyle.THIRDS_DIAG -> {
            divisions(3, 3)
            diagonals(0.28f)
            for (i in 1..2) for (j in 1..2) dot(w * i / 3f, h * j / 3f)
        }

        GridStyle.QUARTERS -> divisions(4, 4)
        GridStyle.FIFTHS -> divisions(5, 5, 0.45f)
        GridStyle.SIXTHS -> divisions(6, 6, 0.4f)

        GridStyle.GOLDEN_RATIO -> {
            val a = 1f / (PHI * PHI)   // 0.382
            val b = 1f / PHI           // 0.618
            ln(w * a, 0f, w * a, h); ln(w * b, 0f, w * b, h)
            ln(0f, h * a, w, h * a); ln(0f, h * b, w, h * b)
            dot(w * a, h * a); dot(w * b, h * a); dot(w * a, h * b); dot(w * b, h * b)
        }

        GridStyle.GOLDEN_SPIRAL -> {
            val v = ((variant % 8) + 8) % 8
            val transpose = v and 1 != 0
            val flipX = v and 2 != 0
            val flipY = v and 4 != 0
            val path = Path()
            SPIRAL_POINTS.forEachIndexed { i, p ->
                var nx = p[0] / PHI
                var ny = p[1]
                if (transpose) { val t = nx; nx = ny; ny = t }
                if (flipX) nx = 1f - nx
                if (flipY) ny = 1f - ny
                val x = nx * w
                val y = ny * h
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            if (shadow > 0f) {
                drawPath(path, Color.Black.copy(alpha = 0.25f), style = Stroke(width = sw * 2.2f))
            }
            drawPath(path, Color.White.copy(alpha = 0.8f), style = Stroke(width = sw * 1.4f))
            // griglia aurea leggera come riferimento
            val a = 1f / (PHI * PHI); val b = 1f / PHI
            ln(w * a, 0f, w * a, h, 0.18f); ln(w * b, 0f, w * b, h, 0.18f)
            ln(0f, h * a, w, h * a, 0.18f); ln(0f, h * b, w, h * b, 0.18f)
        }

        GridStyle.GOLDEN_TRIANGLES -> {
            val mirror = variant % 2 != 0
            // diagonale principale + perpendicolari dagli altri due angoli
            val d = w * w + h * h
            if (!mirror) {
                ln(0f, 0f, w, h, 0.6f)
                val t1 = w * w / d
                ln(w, 0f, t1 * w, t1 * h, 0.5f)
                val t2 = h * h / d
                ln(0f, h, t2 * w, t2 * h, 0.5f)
            } else {
                ln(w, 0f, 0f, h, 0.6f)
                val t1 = w * w / d
                ln(0f, 0f, w - t1 * w, t1 * h, 0.5f)
                val t2 = h * h / d
                ln(w, h, w - t2 * w, t2 * h, 0.5f)
            }
        }

        GridStyle.DIAGONALS -> {
            diagonals(0.55f)
            dot(w / 2f, h / 2f, 3.5f)
        }

        GridStyle.CENTER -> {
            ln(w / 2f, 0f, w / 2f, h, 0.35f)
            ln(0f, h / 2f, w, h / 2f, 0.35f)
            val r = min(w, h) * 0.07f
            drawCircle(Color.White.copy(alpha = 0.8f), r, Offset(w / 2f, h / 2f), style = Stroke(width = sw * 1.4f))
            drawCircle(Color.White.copy(alpha = 0.9f), if (mini) 1.6f else 3.dp.toPx(), Offset(w / 2f, h / 2f))
            val tick = min(w, h) * 0.04f
            ln(0f, h / 2f, tick, h / 2f, 0.9f, sw * 1.6f); ln(w - tick, h / 2f, w, h / 2f, 0.9f, sw * 1.6f)
            ln(w / 2f, 0f, w / 2f, tick, 0.9f, sw * 1.6f); ln(w / 2f, h - tick, w / 2f, h, 0.9f, sw * 1.6f)
        }

        GridStyle.SYMMETRY -> {
            ln(w / 2f, 0f, w / 2f, h, 0.7f)
            ln(0f, h / 2f, w, h / 2f, 0.7f)
            ln(w / 4f, 0f, w / 4f, h, 0.22f); ln(3 * w / 4f, 0f, 3 * w / 4f, h, 0.22f)
            ln(0f, h / 4f, w, h / 4f, 0.22f); ln(0f, 3 * h / 4f, w, 3 * h / 4f, 0.22f)
        }

        GridStyle.FORMATS -> {
            val aspect = when (((variant % 4) + 4) % 4) {
                0 -> 1f          // 1:1
                1 -> 4f / 5f     // 4:5
                2 -> 16f / 9f    // 16:9
                else -> 2.39f    // 2.39:1
            }
            val cw = min(w, h * aspect)
            val ch = cw / aspect
            val left = (w - cw) / 2f
            val top = (h - ch) / 2f
            val dim = Color.Black.copy(alpha = if (mini) 0.5f else 0.38f)
            drawRect(dim, Offset(0f, 0f), Size(w, top))
            drawRect(dim, Offset(0f, top + ch), Size(w, h - top - ch))
            drawRect(dim, Offset(0f, top), Size(left, ch))
            drawRect(dim, Offset(left + cw, top), Size(w - left - cw, ch))
            drawRect(Color.White.copy(alpha = 0.75f), Offset(left, top), Size(cw, ch), style = Stroke(width = sw * 1.3f))
            // terzi dentro il formato
            for (i in 1..2) {
                ln(left + cw * i / 3f, top, left + cw * i / 3f, top + ch, 0.3f)
                ln(left, top + ch * i / 3f, left + cw, top + ch * i / 3f, 0.3f)
            }
        }

        GridStyle.PORTRAIT -> {
            ln(w / 2f, 0f, w / 2f, h, 0.2f)
            ln(0f, h / 3f, w, h / 3f, 0.45f, sw) // linea degli occhi
            val rx = w * 0.20f
            val ry = w * 0.27f
            val cy = h * 0.34f
            val dash = if (mini) floatArrayOf(4f, 4f) else floatArrayOf(10.dp.toPx(), 8.dp.toPx())
            drawOval(
                Color.White.copy(alpha = 0.75f),
                Offset(w / 2f - rx, cy - ry), Size(rx * 2f, ry * 2f),
                style = Stroke(width = sw * 1.3f, pathEffect = PathEffect.dashPathEffect(dash))
            )
            // spalle
            val sh = Path().apply {
                moveTo(w * 0.12f, h * 0.78f)
                quadraticBezierTo(w * 0.22f, h * 0.58f, w * 0.5f, h * 0.58f)
                quadraticBezierTo(w * 0.78f, h * 0.58f, w * 0.88f, h * 0.78f)
            }
            drawPath(sh, Color.White.copy(alpha = 0.5f), style = Stroke(width = sw, pathEffect = PathEffect.dashPathEffect(dash)))
        }
    }
}

/** Griglia sul mirino. */
@Composable
fun GridOverlay(style: GridStyle, variant: Int, accentColor: Color, modifier: Modifier = Modifier) {
    if (style == GridStyle.OFF) return
    Canvas(modifier = modifier.fillMaxSize()) {
        drawGridStyle(style, variant, mini = false, accent = accentColor)
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  3. SELETTORE CON ANTEPRIME
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun GridStylePicker(
    visible: Boolean,
    selected: GridStyle,
    variant: Int,
    accentColor: Color,
    trans: (String, String, String, String, String, String) -> String,
    onSelect: (GridStyle, Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var interactions by remember { mutableIntStateOf(0) }

    // si chiude da solo dopo 8 s senza tocchi
    LaunchedEffect(visible, interactions) {
        if (visible) {
            delay(8000)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { -it / 3 },
        exit = fadeOut() + slideOutVertically { -it / 3 },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 10.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color.Black.copy(alpha = 0.66f))
                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(22.dp))
                .padding(vertical = 10.dp)
        ) {
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(GridStyle.values().toList()) { style ->
                    val isSel = style == selected
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                interactions++
                                if (isSel && style.hasVariants) onSelect(style, variant + 1) else onSelect(style, 0)
                            }
                            .padding(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(54.dp)
                                .height(72.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF2A2C33))
                                .border(
                                    if (isSel) 2.dp else 1.dp,
                                    if (isSel) accentColor else Color.White.copy(alpha = 0.25f),
                                    RoundedCornerShape(10.dp)
                                )
                        ) {
                            if (style == GridStyle.OFF) {
                                Text("—", color = Color.White.copy(alpha = 0.7f), fontSize = 20.sp, modifier = Modifier.align(Alignment.Center))
                            } else {
                                Canvas(modifier = Modifier.size(54.dp, 72.dp)) {
                                    drawGridStyle(style, if (isSel) variant else 0, mini = true, accent = accentColor)
                                }
                            }
                        }
                        Text(
                            text = gridLabel(style, trans) + if (style.hasVariants) " ↻" else "",
                            color = if (isSel) accentColor else Color.White.copy(alpha = 0.85f),
                            fontSize = 10.5.sp,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
