package com.example.ui.camera

/*
 * PhotoEditEngine.kt - motore dell'editor foto (versione ottimizzata per dispositivi di fascia bassa).
 *
 * Cosa e' cambiato rispetto alla versione precedente:
 *  - EditPerf: profilo prestazioni in base alla RAM/CPU del telefono (risoluzione bozza, anteprima e salvataggio).
 *  - EditSession: tiene in cache pixel e luminosita' della foto e riusa 3 bitmap di uscita -> zero allocazioni
 *    per fotogramma (prima ogni movimento dello slider creava 2 bitmap nuove + getPixels).
 *  - Tabelle (LUT) per ombre/luci/contrasto e vignettatura invece di calcoli per pixel; piano di luminosita'
 *    precalcolato per nitidezza/chiarezza/rumore; clamp inline.
 *  - Il percorso di salvataggio resta "a strisce" (poca RAM) e libera la memoria appena possibile.
 */

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Profilo prestazioni: lati lunghi (px) di bozza, anteprima finale e copia salvata. */
class EditPerf(val tier: Int, val draftSide: Int, val fineSide: Int, val exportSide: Int, val idleMs: Long) {
    companion object {
        fun forDevice(context: Context): EditPerf {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val mem = am?.memoryClass ?: 128
            val cores = Runtime.getRuntime().availableProcessors()
            val lowRam = am?.isLowRamDevice == true
            return when {
                lowRam || mem < 192 || (cores <= 4 && mem < 256) -> EditPerf(0, 400, 800, 2560, 160L)
                mem >= 384 && cores >= 8 -> EditPerf(2, 720, 1400, 4096, 90L)
                else -> EditPerf(1, 560, 1080, 3200, 120L)
            }
        }
    }
}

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
        val cw = min(w / (c + s / a), h / (s + c / a))
        val ch = cw / a
        val out = Bitmap.createBitmap(max(1, cw.roundToInt()), max(1, ch.roundToInt()), Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        cv.translate(out.width / 2f, out.height / 2f)
        cv.rotate(st.straighten)
        cv.translate(-w / 2f, -h / 2f)
        cv.drawBitmap(b, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        if (b !== src) b.recycle()   // bitmap intermedio non piu' necessario
        return out
    }

    internal fun noTonal(e: EditState) =
        abs(e.exposure) + abs(e.contrast) + abs(e.highlights) + abs(e.shadows) + abs(e.saturation) +
            abs(e.vibrance) + abs(e.warmth) + abs(e.tint) + e.fade + e.sharpness + e.clarity +
            e.denoise + abs(e.vignette) < 0.002f

    /** Geometria + tono su una bitmap (miniature filtri, salvataggio). Usa poca RAM: lavora a strisce. */
    suspend fun render(src: Bitmap, st: EditState): Bitmap = withContext(Dispatchers.Default) {
        val geo = geometry(src, st)
        val e = st.effective()
        if (noTonal(e)) geo else processBitmap(geo, e)
    }

    private suspend fun processBitmap(src: Bitmap, e: EditState): Bitmap = coroutineScope {
        val w = src.width
        val h = src.height
        val p = TonalParams(e, w, h)
        val pad = if (p.needDetail) max(p.r1, p.r2) else 0
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val chunk = 64
        var y0 = 0
        while (y0 < h) {
            val cy0 = y0
            launch {
                val job = coroutineContext.job
                val cy1 = min(h, cy0 + chunk)
                val ry0 = max(0, cy0 - pad)
                val ry1 = min(h, cy1 + pad)
                val inBuf = IntArray((ry1 - ry0) * w)
                src.getPixels(inBuf, 0, w, 0, ry0, w, ry1 - ry0)
                val luma = if (p.needDetail) ByteArray(inBuf.size).also { buildLuma(inBuf, it) } else null
                val outBuf = IntArray((cy1 - cy0) * w)
                processRows(p, w, h, cy0, cy1, inBuf, ry0, luma, outBuf, cy0, job)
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

// =====================================================================================================
//  Kernel per pixel (condiviso da EditSession e dal salvataggio)
// =====================================================================================================
private const val TLUT = 1023   // risoluzione tabella toni
private const val VLUT = 511    // risoluzione tabella vignettatura

@Suppress("NOTHING_TO_INLINE") private inline fun c01(v: Float): Float = if (v < 0f) 0f else if (v > 1f) 1f else v
@Suppress("NOTHING_TO_INLINE") private inline fun clampF(v: Float, a: Float, b: Float): Float = if (v < a) a else if (v > b) b else v
@Suppress("NOTHING_TO_INLINE") private inline fun to8(v: Float): Int { val i = (v * 255f + 0.5f).toInt(); return if (i < 0) 0 else if (i > 255) 255 else i }
private fun smooth01(a: Float, b: Float, x: Float): Float {
    val t = clampF((x - a) / (b - a), 0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Luminosita' 0..255 per ogni pixel (intera, veloce). */
private fun buildLuma(src: IntArray, dst: ByteArray) {
    for (i in src.indices) {
        val p = src[i]
        dst[i] = ((((p shr 16) and 255) * 77 + ((p shr 8) and 255) * 150 + (p and 255) * 29) shr 8).toByte()
    }
}

/** Tutto cio' che si puo' calcolare UNA volta per fotogramma invece che per ogni pixel. */
private class TonalParams(e: EditState, w: Int, h: Int) {
    val sharp = e.sharpness
    val clar = e.clarity
    val dn = e.denoise
    val needDetail = sharp > 0f || clar > 0f || dn > 0f
    val r1 = max(1, max(w, h) / 1600)
    val r2 = max(3, max(w, h) / 360)

    private val gE = 2f.pow(e.exposure * 1.1f).pow(0.65f)
    val rG = gE * (1f + 0.20f * e.warmth) * (1f + 0.05f * e.tint)
    val gG = gE * (1f - 0.14f * e.tint)
    val bG = gE * (1f - 0.20f * e.warmth) * (1f + 0.05f * e.tint)
    val needGain = abs(rG - 1f) > 0.0005f || abs(gG - 1f) > 0.0005f || abs(bG - 1f) > 0.0005f

    val needTone = e.shadows != 0f || e.highlights != 0f || e.contrast != 0f
    val lutScale = FloatArray(TLUT + 1)
    val lutAdd = FloatArray(TLUT + 1)

    val sat = e.saturation
    val vib = e.vibrance
    val needSat = sat != 0f || vib != 0f
    val needFade = e.fade > 0f
    val f1 = 1f - 0.18f * e.fade
    val f2 = 0.07f * e.fade

    val needVig = e.vignette != 0f
    val vigLut = FloatArray(VLUT + 1)
    val dx2 = FloatArray(w)

    init {
        if (needTone) {
            for (i in 0..TLUT) {
                val yl = i / TLUT.toFloat()
                var ny = c01(yl + e.shadows * 1.2f * yl * (1f - yl) * (1f - yl) + e.highlights * 1.2f * yl * yl * (1f - yl))
                if (e.contrast != 0f) ny += e.contrast * (ny * ny * (3f - 2f * ny) - ny) * 1.6f
                ny = c01(ny)
                if (yl > 0.01f) { lutScale[i] = clampF(ny / yl, 0.2f, 4f); lutAdd[i] = 0f }
                else { lutScale[i] = 1f; lutAdd[i] = ny - yl }
            }
        }
        if (needVig) {
            for (i in 0..VLUT) vigLut[i] = 1f - e.vignette * 0.6f * smooth01(0.35f, 1f, sqrt(i / VLUT.toFloat()))
            for (x in 0 until w) { val dx = (x - w / 2f) / (w / 2f); dx2[x] = dx * dx }
        }
    }
}

/**
 * Calcola le righe [cy0, cy1) dell'immagine.
 * inBuf contiene i pixel a partire dalla riga inY0; luma ha lo stesso indice di inBuf (solo se serve il dettaglio);
 * outBuf parte dalla riga outY0.
 */
private fun processRows(
    p: TonalParams, w: Int, h: Int, cy0: Int, cy1: Int,
    inBuf: IntArray, inY0: Int, luma: ByteArray?, outBuf: IntArray, outY0: Int, job: Job
) {
    val inv = 1f / 255f
    val q = 0.25f * inv
    for (y in cy0 until cy1) {
        job.ensureActive()
        val row = (y - inY0) * w
        val orow = (y - outY0) * w
        val u1 = (max(0, y - p.r1) - inY0) * w
        val d1 = (min(h - 1, y + p.r1) - inY0) * w
        val u2 = (max(0, y - p.r2) - inY0) * w
        val d2 = (min(h - 1, y + p.r2) - inY0) * w
        val dy = (y - h / 2f) / (h / 2f)
        val dy2 = dy * dy

        for (x in 0 until w) {
            val px = inBuf[row + x]
            var r = ((px shr 16) and 255) * inv
            var g = ((px shr 8) and 255) * inv
            var b = (px and 255) * inv

            // 1) dettaglio: nitidezza / chiarezza / riduzione rumore (usa il piano di luminosita')
            if (p.needDetail && luma != null) {
                val lum = (luma[row + x].toInt() and 255) * inv
                val nb = ((luma[row + max(0, x - p.r1)].toInt() and 255) + (luma[row + min(w - 1, x + p.r1)].toInt() and 255) +
                    (luma[u1 + x].toInt() and 255) + (luma[d1 + x].toInt() and 255)) * q
                val det = lum - nb
                var dY = 0f
                if (p.dn > 0f && abs(det) < 0.035f) dY -= det * p.dn * 0.9f
                if (p.sharp > 0f) dY += clampF(det * p.sharp * 1.6f, -0.14f, 0.14f)
                if (p.clar > 0f) {
                    val nb2 = ((luma[row + max(0, x - p.r2)].toInt() and 255) + (luma[row + min(w - 1, x + p.r2)].toInt() and 255) +
                        (luma[u2 + x].toInt() and 255) + (luma[d2 + x].toInt() and 255)) * q
                    dY += clampF((lum - nb2) * p.clar * 0.9f * (4f * lum * (1f - lum)), -0.12f, 0.12f)
                }
                r += dY; g += dY; b += dY
            }

            // 2) esposizione + bilanciamento del bianco
            if (p.needDetail || p.needGain) {
                r = c01(r * p.rG); g = c01(g * p.gG); b = c01(b * p.bG)
            }

            // 3) ombre / luci / contrasto: una lettura di tabella
            if (p.needTone) {
                val yl = 0.299f * r + 0.587f * g + 0.114f * b
                val i = (yl * TLUT + 0.5f).toInt()
                val sc = p.lutScale[i]
                val ad = p.lutAdd[i]
                r = r * sc + ad; g = g * sc + ad; b = b * sc + ad
                val mx0 = max(r, max(g, b))
                if (mx0 > 1f) { val k = 1f / mx0; r *= k; g *= k; b *= k }
            }

            // 4) saturazione + vibranza (pelle protetta)
            if (p.needSat) {
                val gray = 0.299f * r + 0.587f * g + 0.114f * b
                val mx = max(r, max(g, b))
                val mn = min(r, min(g, b))
                val sat = if (mx > 0f) (mx - mn) / mx else 0f
                val skin = r > g && g > b && (r - b) > 0.06f && sat < 0.65f && r > 0.28f
                val k = max(0f, 1f + p.sat + p.vib * (1f - sat) * (if (skin) 0.5f else 1f))
                r = gray + (r - gray) * k
                g = gray + (g - gray) * k
                b = gray + (b - gray) * k
            }

            // 5) dissolvenza
            if (p.needFade) { r = r * p.f1 + p.f2; g = g * p.f1 + p.f2; b = b * p.f1 + p.f2 }

            // 6) vignettatura (tabella invece di sqrt per pixel)
            if (p.needVig) {
                var vi = ((p.dx2[x] + dy2) * 0.5f * VLUT).toInt()
                if (vi > VLUT) vi = VLUT
                val m = p.vigLut[vi]
                r *= m; g *= m; b *= m
            }

            outBuf[orow + x] = (0xFF shl 24) or (to8(r) shl 16) or (to8(g) shl 8) or to8(b)
        }
    }
}

// =====================================================================================================
//  Sessione di anteprima: cache + bitmap riusate. Usarne UNA per ogni dimensione (bozza / finale).
// =====================================================================================================
class EditSession(private val source: Bitmap) {
    private data class GeoKey(val rot: Int, val flip: Boolean, val straighten: Float, val aspect: Int)

    private val mutex = Mutex()
    private var geoKey: GeoKey? = null
    private var gw = 0
    private var gh = 0
    private var geoPix: IntArray? = null
    private var geoLuma: ByteArray? = null
    private var outPix: IntArray? = null
    private val ring = arrayOfNulls<Bitmap>(3)   // 3 bitmap che ruotano: quella mostrata non viene mai riscritta
    private var ri = 0

    private fun nextBitmap(w: Int, h: Int): Bitmap {
        ri = (ri + 1) % ring.size
        var b = ring[ri]
        if (b == null || b.isRecycled || b.width != w || b.height != h) {
            b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            ring[ri] = b
        }
        return b!!
    }

    suspend fun render(st: EditState): Bitmap = mutex.withLock {
        withContext(Dispatchers.Default) {
            // geometria: ricalcolata solo se cambia rotazione / specchio / raddrizza / ritaglio
            val key = GeoKey(st.rotation % 4, st.flipH, st.straighten, st.aspect)
            if (key != geoKey) {
                val g = PhotoEditEngine.geometry(source, st)
                val n = g.width * g.height
                var buf = geoPix
                if (buf == null || buf.size != n) buf = IntArray(n)
                g.getPixels(buf, 0, g.width, 0, 0, g.width, g.height)
                geoPix = buf; gw = g.width; gh = g.height; geoLuma = null; geoKey = key
                if (g !== source) g.recycle()
            }
            val w = gw
            val h = gh
            val pix = geoPix!!
            val out = nextBitmap(w, h)
            val e = st.effective()
            if (PhotoEditEngine.noTonal(e)) {
                out.setPixels(pix, 0, w, 0, 0, w, h)
                return@withContext out
            }

            val p = TonalParams(e, w, h)
            var luma: ByteArray? = null
            if (p.needDetail) {
                luma = geoLuma ?: ByteArray(pix.size).also { buildLuma(pix, it); geoLuma = it }
            }
            var dst = outPix
            if (dst == null || dst.size != pix.size) { dst = IntArray(pix.size); outPix = dst }

            val cores = Runtime.getRuntime().availableProcessors()
            val chunk = (h / (cores * 2)).coerceIn(16, 96)
            val lumaF = luma
            val dstF = dst
            coroutineScope {
                var y0 = 0
                while (y0 < h) {
                    val a = y0
                    launch { processRows(p, w, h, a, min(h, a + chunk), pix, 0, lumaF, dstF, 0, coroutineContext.job) }
                    y0 += chunk
                }
            }
            out.setPixels(dstF, 0, w, 0, 0, w, h)
            out
        }
    }
}
