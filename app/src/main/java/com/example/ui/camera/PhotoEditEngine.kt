package com.example.ui.camera

/*
 * PhotoEditEngine.kt - motore dell'editor foto della galleria.
 * Nessuna dipendenza nuova. Tutto in un solo passaggio a strisce, in parallelo (come PhotoPostProcessor),
 * quindi e' veloce sia in anteprima (~1280 px) sia in salvataggio (fino a 4096 px).
 */

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Tutti i valori -1..1 (0 = nessuna modifica), salvo dove indicato. */
data class EditState(
    val source: Int = 0,          // 0 originale, 1 "Migliora AI" locale, 2 ricreata con Gemini
    val exposure: Float = 0f,
    val contrast: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val saturation: Float = 0f,
    val vibrance: Float = 0f,
    val warmth: Float = 0f,
    val tint: Float = 0f,         // + = magenta, - = verde
    val fade: Float = 0f,         // 0..1
    val sharpness: Float = 0f,    // 0..1
    val clarity: Float = 0f,      // 0..1
    val denoise: Float = 0f,      // 0..1
    val vignette: Float = 0f,     // + scurisce i bordi, - li schiarisce
    val filter: Int = 0,
    val filterAmount: Float = 1f, // 0..1
    val rotation: Int = 0,        // 0..3 (x 90 gradi)
    val flipH: Boolean = false,
    val straighten: Float = 0f,   // gradi, -30..30
    val aspect: Int = 0           // indice in EditAspects
)

data class FilterPreset(
    val en: String, val itName: String,
    val exposure: Float = 0f, val contrast: Float = 0f, val saturation: Float = 0f, val vibrance: Float = 0f,
    val warmth: Float = 0f, val tint: Float = 0f, val fade: Float = 0f, val vignette: Float = 0f,
    val clarity: Float = 0f
)

object EditFilters {
    val all = listOf(
        FilterPreset("Original", "Originale"),
        FilterPreset("Vivid", "Vivido", contrast = 0.15f, saturation = 0.25f, vibrance = 0.2f, clarity = 0.15f),
        FilterPreset("Warm", "Caldo", exposure = 0.05f, saturation = 0.08f, warmth = 0.35f, tint = 0.05f),
        FilterPreset("Cool", "Freddo", contrast = 0.08f, warmth = -0.35f, tint = -0.05f),
        FilterPreset("Cinema", "Cinema", contrast = 0.25f, saturation = -0.1f, warmth = 0.15f, tint = -0.12f, fade = 0.1f, vignette = 0.25f),
        FilterPreset("Vintage", "Vintage", contrast = -0.05f, saturation = -0.2f, warmth = 0.3f, fade = 0.35f, vignette = 0.3f),
        FilterPreset("B&W", "B/N", contrast = 0.2f, saturation = -1f, clarity = 0.15f),
        FilterPreset("Dramatic", "Drammatico", exposure = -0.05f, contrast = 0.35f, saturation = -0.25f, vignette = 0.3f, clarity = 0.45f),
        FilterPreset("Soft", "Morbido", exposure = 0.1f, contrast = -0.15f, saturation = -0.05f, fade = 0.2f)
    )
}

object EditAspects {
    val labels = listOf("Originale", "1:1", "4:5", "3:4", "2:3", "16:9")
    private val values = floatArrayOf(0f, 1f, 0.8f, 0.75f, 0.6667f, 1.7778f)

    /** Rapporto larghezza/altezza, adattato all'orientamento dell'immagine. */
    fun ratio(index: Int, w: Float, h: Float): Float {
        if (index <= 0 || index >= values.size) return w / h
        val v = values[index]
        if (v == 1f) return 1f
        return if ((w >= h) == (v >= 1f)) v else 1f / v
    }
}

/** Stato + filtro scelto -> valori finali usati dal motore. */
fun EditState.effective(): EditState {
    val f = EditFilters.all.getOrNull(filter) ?: return this
    if (filter == 0) return this
    val a = filterAmount
    return copy(
        exposure = exposure + f.exposure * a,
        contrast = contrast + f.contrast * a,
        saturation = saturation + f.saturation * a,
        vibrance = vibrance + f.vibrance * a,
        warmth = warmth + f.warmth * a,
        tint = tint + f.tint * a,
        fade = fade + f.fade * a,
        vignette = vignette + f.vignette * a,
        clarity = clarity + f.clarity * a
    )
}

object PhotoEditEngine {

    // -------- geometria: rotazione, specchio, raddrizza, ritaglio --------------------------
    fun geometry(src: Bitmap, st: EditState): Bitmap {
        var b = src
        if (st.rotation % 4 != 0 || st.flipH) {
            val m = Matrix()
            if (st.flipH) m.postScale(-1f, 1f)
            m.postRotate(90f * (st.rotation % 4))
            b = Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
        }
        val w = b.width.toFloat()
        val h = b.height.toFloat()
        val a = EditAspects.ratio(st.aspect, w, h)
        if (abs(st.straighten) < 0.05f && abs(a - w / h) < 0.001f) return b

        val th = Math.toRadians(abs(st.straighten).toDouble())
        val c = kotlin.math.cos(th).toFloat()
        val s = kotlin.math.sin(th).toFloat()
        // rettangolo piu' grande con rapporto "a" che sta dentro l'immagine ruotata (niente bordi neri)
        val cw = min(w / (c + s / a), h / (s + c / a))
        val ch = cw / a
        val out = Bitmap.createBitmap(max(1, cw.roundToInt()), max(1, ch.roundToInt()), Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        cv.translate(out.width / 2f, out.height / 2f)
        cv.rotate(st.straighten)
        cv.translate(-w / 2f, -h / 2f)
        cv.drawBitmap(b, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    private fun noTonal(e: EditState) =
        abs(e.exposure) + abs(e.contrast) + abs(e.highlights) + abs(e.shadows) + abs(e.saturation) +
            abs(e.vibrance) + abs(e.warmth) + abs(e.tint) + e.fade + e.sharpness + e.clarity +
            e.denoise + abs(e.vignette) < 0.002f

    /** Applica geometria + tono/colore/dettagli. Annullabile (cancellazione della coroutine). */
    suspend fun render(src: Bitmap, st: EditState): Bitmap = withContext(Dispatchers.Default) {
        val geo = geometry(src, st)
        val e = st.effective()
        if (noTonal(e)) geo else process(geo, e)
    }

    private fun lumaOf(p: Int): Float =
        (0.299f * ((p shr 16) and 255) + 0.587f * ((p shr 8) and 255) + 0.114f * (p and 255)) / 255f

    private fun smooth(a: Float, b: Float, x: Float): Float {
        val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private suspend fun process(src: Bitmap, e: EditState): Bitmap = coroutineScope {
        val w = src.width
        val h = src.height
        val long = max(w, h)
        val r1 = max(1, long / 1600)
        val r2 = max(3, long / 360)
        val pad = max(r1, r2)
        val needDetail = e.sharpness > 0f || e.clarity > 0f || e.denoise > 0f
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)

        val gExp = 2f.pow(e.exposure * 1.1f).pow(0.65f)
        val rGain = gExp * (1f + 0.20f * e.warmth) * (1f + 0.05f * e.tint)
        val bGain = gExp * (1f - 0.20f * e.warmth) * (1f + 0.05f * e.tint)
        val gGain = gExp * (1f - 0.14f * e.tint)

        val chunk = 64
        var y0 = 0
        while (y0 < h) {
            val cy0 = y0
            launch {
                val cy1 = min(h, cy0 + chunk)
                val ry0 = max(0, cy0 - pad)
                val ry1 = min(h, cy1 + pad)
                val inBuf = IntArray((ry1 - ry0) * w)
                src.getPixels(inBuf, 0, w, 0, ry0, w, ry1 - ry0)
                val outBuf = IntArray((cy1 - cy0) * w)

                for (y in cy0 until cy1) {
                    ensureActive()
                    val row = (y - ry0) * w
                    val u1 = (max(0, y - r1) - ry0) * w
                    val d1 = (min(h - 1, y + r1) - ry0) * w
                    val u2 = (max(0, y - r2) - ry0) * w
                    val d2 = (min(h - 1, y + r2) - ry0) * w
                    val dy = (y - h / 2f) / (h / 2f)

                    for (x in 0 until w) {
                        val p = inBuf[row + x]
                        var r = ((p shr 16) and 255) / 255f
                        var g = ((p shr 8) and 255) / 255f
                        var b = (p and 255) / 255f

                        // 1) dettaglio: nitidezza / micro-contrasto / riduzione rumore
                        if (needDetail) {
                            val lum = 0.299f * r + 0.587f * g + 0.114f * b
                            val nb = (lumaOf(inBuf[row + max(0, x - r1)]) + lumaOf(inBuf[row + min(w - 1, x + r1)]) +
                                lumaOf(inBuf[u1 + x]) + lumaOf(inBuf[d1 + x])) * 0.25f
                            val det = lum - nb
                            var dY = 0f
                            if (e.denoise > 0f && abs(det) < 0.035f) dY -= det * e.denoise * 0.9f
                            if (e.sharpness > 0f) dY += (det * e.sharpness * 1.6f).coerceIn(-0.14f, 0.14f)
                            if (e.clarity > 0f) {
                                val nb2 = (lumaOf(inBuf[row + max(0, x - r2)]) + lumaOf(inBuf[row + min(w - 1, x + r2)]) +
                                    lumaOf(inBuf[u2 + x]) + lumaOf(inBuf[d2 + x])) * 0.25f
                                dY += ((lum - nb2) * e.clarity * 0.9f * (4f * lum * (1f - lum))).coerceIn(-0.12f, 0.12f)
                            }
                            r += dY; g += dY; b += dY
                        }

                        // 2) esposizione + bilanciamento del bianco
                        r = (r * rGain).coerceIn(0f, 1f)
                        g = (g * gGain).coerceIn(0f, 1f)
                        b = (b * bGain).coerceIn(0f, 1f)

                        // 3) ombre / luci / contrasto sulla luminosita' (neri e bianchi restano ancorati)
                        val yl = 0.299f * r + 0.587f * g + 0.114f * b
                        var ny = yl +
                            e.shadows * 1.2f * yl * (1f - yl) * (1f - yl) +
                            e.highlights * 1.2f * yl * yl * (1f - yl)
                        ny = ny.coerceIn(0f, 1f)
                        if (e.contrast != 0f) ny += e.contrast * (ny * ny * (3f - 2f * ny) - ny) * 1.6f
                        ny = ny.coerceIn(0f, 1f)
                        if (yl > 0.01f) {
                            val sc = (ny / yl).coerceIn(0.2f, 4f)
                            r *= sc; g *= sc; b *= sc
                        } else {
                            val d = ny - yl
                            r += d; g += d; b += d
                        }
                        val mx0 = max(r, max(g, b))
                        if (mx0 > 1f) { r /= mx0; g /= mx0; b /= mx0 }

                        // 4) saturazione + vibranza (pelle protetta)
                        if (e.saturation != 0f || e.vibrance != 0f) {
                            val gray = 0.299f * r + 0.587f * g + 0.114f * b
                            val mx = max(r, max(g, b))
                            val mn = min(r, min(g, b))
                            val sat = if (mx > 0f) (mx - mn) / mx else 0f
                            val skin = r > g && g > b && (r - b) > 0.06f && sat < 0.65f && r > 0.28f
                            val k = max(0f, 1f + e.saturation + e.vibrance * (1f - sat) * (if (skin) 0.5f else 1f))
                            r = gray + (r - gray) * k
                            g = gray + (g - gray) * k
                            b = gray + (b - gray) * k
                        }

                        // 5) dissolvenza (neri sollevati, look "pellicola")
                        if (e.fade > 0f) {
                            val f1 = 1f - 0.18f * e.fade
                            val f2 = 0.07f * e.fade
                            r = r * f1 + f2; g = g * f1 + f2; b = b * f1 + f2
                        }

                        // 6) vignettatura
                        if (e.vignette != 0f) {
                            val dx = (x - w / 2f) / (w / 2f)
                            val dist = sqrt(dx * dx + dy * dy) / 1.4142f
                            val m = 1f - e.vignette * 0.6f * smooth(0.35f, 1f, dist)
                            r *= m; g *= m; b *= m
                        }

                        val ri = (r * 255f + 0.5f).toInt().coerceIn(0, 255)
                        val gi = (g * 255f + 0.5f).toInt().coerceIn(0, 255)
                        val bi = (b * 255f + 0.5f).toInt().coerceIn(0, 255)
                        outBuf[(y - cy0) * w + x] = (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
                    }
                }
                synchronized(out) { out.setPixels(outBuf, 0, w, 0, cy0, w, cy1 - cy0) }
            }
            y0 += chunk
        }
        out
    }

    // -------- "Auto": analizza la foto e propone i valori degli slider (offline, istantaneo) ---
    fun autoAdjust(src: Bitmap): EditState {
        val sc = 220f / max(src.width, src.height)
        val t = if (sc < 1f) Bitmap.createScaledBitmap(
            src, max(1, (src.width * sc).toInt()), max(1, (src.height * sc).toInt()), true
        ) else src
        val n = t.width * t.height
        val px = IntArray(n)
        t.getPixels(px, 0, t.width, 0, 0, t.width, t.height)
        val hist = IntArray(256)
        var sr = 0.0; var sg = 0.0; var sb = 0.0; var sl = 0.0
        for (p in px) {
            val r = (p shr 16) and 255; val g = (p shr 8) and 255; val b = p and 255
            sr += r; sg += g; sb += b
            val l = (0.299 * r + 0.587 * g + 0.114 * b)
            sl += l
            hist[l.toInt().coerceIn(0, 255)]++
        }
        fun pct(q: Float): Float {
            var acc = 0
            val target = (n * q).toInt()
            for (i in 0..255) { acc += hist[i]; if (acc >= target) return i / 255f }
            return 1f
        }
        val p1 = pct(0.01f)
        val p99 = pct(0.99f)
        val mean = (sl / n / 255.0).toFloat()
        val ar = (sr / n).toFloat(); val ag = (sg / n).toFloat(); val ab = (sb / n).toFloat()
        val gray = max((ar + ag + ab) / 3f, 1f)

        val range = p99 - p1
        return EditState(
            exposure = ((0.45f - mean) * 1.6f).coerceIn(-0.5f, 0.6f),
            contrast = if (range < 0.8f) ((0.85f - range) * 0.9f).coerceIn(0f, 0.4f) else 0f,
            shadows = ((0.30f - mean) * 1.5f).coerceIn(0f, 0.5f),
            highlights = if (p99 > 0.96f) -((p99 - 0.9f) * 5f).coerceIn(0f, 0.5f) else 0f,
            warmth = ((ab - ar) / gray).coerceIn(-0.30f, 0.30f),
            tint = (((ag - (ar + ab) / 2f) / gray) * 2f).coerceIn(-0.35f, 0.35f),
            vibrance = 0.30f,
            saturation = 0.04f,
            sharpness = 0.25f,
            clarity = 0.15f
        )
    }
}
