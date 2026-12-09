package com.example.ui.camera

/*
 * PhotoPostProcessor.kt  -  post-processing foto veloce e a prova di memoria
 *
 * Perche' il vecchio processAIEnhancement "non faceva nulla":
 *   copiava TUTTA la foto in una ventina di array float (a 12 MP sono 600+ MB). Su Android
 *   la memoria finiva (OutOfMemoryError), il try/catch lo nascondeva e restituiva la foto originale.
 *
 * Come funziona questo:
 *   1. ANALISI su una griglia minuscola (~320 px): istogramma, bilanciamento del bianco, esposizione,
 *      mappa della luce locale. Costa pochi millisecondi anche su foto da 50 MP.
 *   2. PASSATA UNICA a piena risoluzione, a strisce di 64 righe, in parallelo su tutti i core.
 *      Per ogni pixel: riduzione rumore (luma + colore) o nitidezza, bilanciamento bianco,
 *      curva tonale, recupero ombre / alte luci, micro-contrasto, vibranza con protezione della pelle.
 *   3. Se la memoria non basta, ritenta al 60% della dimensione invece di restituire l'originale.
 *
 * Memoria usata: la foto di uscita + ~2 MB per thread. Nessuna dipendenza nuova.
 */

import android.graphics.Bitmap
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class PostPreset { AUTO, NATURAL, VIVID, PORTRAIT, NIGHT }

data class PostProcessOptions(
    val preset: PostPreset = PostPreset.AUTO,
    /** 0 = nessun effetto, 1 = massimo. 0.9 e' un buon default. */
    val strength: Float = PhotoPostProcessor.defaultStrength,
    val isNight: Boolean = false,
    val isMacro: Boolean = false,
    /** true per filtri tipo B/N o seppia: niente nitidezza extra. */
    val skipSharpen: Boolean = false
)

data class PostProcessReport(
    val preset: PostPreset,
    val width: Int,
    val height: Int,
    val millis: Long,
    val blackPoint: Float,
    val whitePoint: Float,
    val gamma: Float,
    val noiseSigma: Float,
    val meanLuma: Float,
    val downscaled: Boolean
)

private data class PostParams(
    val shadow: Float,
    val highlights: Float,
    val clarity: Float,
    val sharp: Float,
    val denoise: Float,
    val chroma: Float,
    val saturation: Float,
    val vibrance: Float,
    val contrast: Float,
    val whiteBalance: Float,
    val targetMean: Float,
    val noiseMul: Float
)

object PhotoPostProcessor {
    private const val TAG = "PhotoPostProcessor"

    /** Forza usata quando non ne specifichi una. Puoi collegarla a un'impostazione. */
    @Volatile
    var defaultStrength: Float = 0.9f

    /** Ultimo report (tempo, parametri automatici scelti): utile per debug / toast. */
    @Volatile
    var lastReport: PostProcessReport? = null

    private val NATURAL = PostParams(0.30f, 0.25f, 0.35f, 0.55f, 0.50f, 0.40f, 0.10f, 0.30f, 0.22f, 0.50f, 0.47f, 1.0f)
    private val VIVID = PostParams(0.30f, 0.30f, 0.50f, 0.70f, 0.45f, 0.35f, 0.14f, 0.45f, 0.24f, 0.50f, 0.48f, 1.0f)
    private val PORTRAIT = PostParams(0.25f, 0.25f, 0.12f, 0.40f, 0.70f, 0.50f, 0.04f, 0.20f, 0.12f, 0.45f, 0.50f, 1.2f)
    private val NIGHT = PostParams(0.40f, 0.35f, 0.25f, 0.45f, 0.70f, 0.60f, 0.09f, 0.30f, 0.20f, 0.40f, 0.40f, 1.6f)

    /**
     * Elabora la foto. Restituisce SEMPRE una foto valida:
     * l'elaborata, oppure (solo in caso di errore grave) l'originale, con il motivo nel Logcat (tag PhotoPostProcessor).
     */
    suspend fun process(src: Bitmap, options: PostProcessOptions = PostProcessOptions()): Bitmap =
        withContext(Dispatchers.Default) {
            try {
                runPipeline(src, options, false)
            } catch (oom: OutOfMemoryError) {
                Log.e(TAG, "Memoria insufficiente a ${src.width}x${src.height}: riprovo al 60%", oom)
                try {
                    val small = Bitmap.createScaledBitmap(
                        src,
                        (src.width * 0.6f).toInt().coerceAtLeast(2),
                        (src.height * 0.6f).toInt().coerceAtLeast(2),
                        true
                    )
                    runPipeline(small, options, true)
                } catch (t: Throwable) {
                    Log.e(TAG, "Post-processing fallito anche al 60%, restituisco l'originale", t)
                    src
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Post-processing fallito, restituisco l'originale", t)
                src
            }
        }

    // -----------------------------------------------------------------------------------------

    private suspend fun runPipeline(input: Bitmap, o: PostProcessOptions, downscaled: Boolean): Bitmap {
        val t0 = System.nanoTime()
        val src = if (input.config == Bitmap.Config.HARDWARE) {
            input.copy(Bitmap.Config.ARGB_8888, false)
        } else input
        val w = src.width
        val h = src.height
        val longSide = max(w, h)
        val s = o.strength.coerceIn(0f, 1f)

        // ---- 1. ANALISI: griglia di celle con luma e colore medio -------------------------------
        val cell = max(4, (longSide / 320f).roundToInt())
        val sw = (w + cell - 1) / cell
        val sh = (h + cell - 1) / cell
        val n = sw * sh
        val sumR = FloatArray(n)
        val sumG = FloatArray(n)
        val sumB = FloatArray(n)
        val cnt = IntArray(n)
        val st = max(1, cell / 4)
        val rowBuf = IntArray(w)
        var yy = 0
        while (yy < h) {
            src.getPixels(rowBuf, 0, w, 0, yy, w, 1)
            val base = (yy / cell) * sw
            var xx = 0
            while (xx < w) {
                val pv = rowBuf[xx]
                val idx = base + xx / cell
                sumR[idx] += ((pv shr 16) and 255).toFloat()
                sumG[idx] += ((pv shr 8) and 255).toFloat()
                sumB[idx] += (pv and 255).toFloat()
                cnt[idx]++
                xx += st
            }
            yy += st
        }
        val aR = FloatArray(n)
        val aG = FloatArray(n)
        val aB = FloatArray(n)
        val lum = FloatArray(n)
        for (i in 0 until n) {
            val c = cnt[i]
            if (c > 0) {
                aR[i] = sumR[i] / c
                aG[i] = sumG[i] / c
                aB[i] = sumB[i] / c
            } else {
                val j = if (i % sw > 0) i - 1 else if (i >= sw) i - sw else -1
                if (j >= 0) {
                    aR[i] = aR[j]; aG[i] = aG[j]; aB[i] = aB[j]
                } else {
                    aR[i] = 128f; aG[i] = 128f; aB[i] = 128f
                }
            }
            lum[i] = 0.299f * aR[i] + 0.587f * aG[i] + 0.114f * aB[i]
        }

        // istogramma e percentili
        val hist = IntArray(256)
        var meanL = 0f
        for (i in 0 until n) {
            hist[lum[i].toInt().coerceIn(0, 255)]++
            meanL += lum[i]
        }
        meanL /= n
        val lo = percentile(hist, n, 0.004f)
        val hi = percentile(hist, n, 0.996f)

        // scelta del preset
        val preset = if (o.preset == PostPreset.AUTO) {
            if (o.isNight || meanL < 40f) PostPreset.NIGHT else PostPreset.NATURAL
        } else o.preset
        var p = when (preset) {
            PostPreset.VIVID -> VIVID
            PostPreset.PORTRAIT -> PORTRAIT
            PostPreset.NIGHT -> NIGHT
            else -> NATURAL
        }
        if (o.isMacro) p = p.copy(sharp = p.sharp * 1.15f, clarity = p.clarity * 1.1f)
        if (o.skipSharpen) p = p.copy(sharp = 0f, clarity = p.clarity * 0.5f)

        // bilanciamento del bianco "gray world" morbido, solo su celle non estreme
        var wbCount = 0
        var mr = 0.0
        var mg = 0.0
        var mb = 0.0
        for (i in 0 until n) {
            if (lum[i] > 20f && lum[i] < 235f) {
                mr += aR[i]; mg += aG[i]; mb += aB[i]; wbCount++
            }
        }
        if (wbCount < 10) {
            mr = 0.0; mg = 0.0; mb = 0.0; wbCount = n
            for (i in 0 until n) {
                mr += aR[i]; mg += aG[i]; mb += aB[i]
            }
        }
        val avgR = (mr / wbCount).toFloat()
        val avgG = (mg / wbCount).toFloat()
        val avgB = (mb / wbCount).toFloat()
        val grayAvg = (avgR + avgG + avgB) / 3f
        val gainR = (1f + p.whiteBalance * s * (grayAvg / max(avgR, 1f) - 1f)).coerceIn(0.88f, 1.14f)
        val gainG = (1f + p.whiteBalance * s * (grayAvg / max(avgG, 1f) - 1f)).coerceIn(0.88f, 1.14f)
        val gainB = (1f + p.whiteBalance * s * (grayAvg / max(avgB, 1f) - 1f)).coerceIn(0.88f, 1.14f)

        // livelli automatici + esposizione
        val black = min(max(lo, 0f), 40f) * 0.85f * s
        val white = 255f - (255f - min(max(hi, 190f), 255f)) * s
        val meanN = ((meanL * (gainR + gainG + gainB) / 3f - black) / (white - black)).coerceIn(0.05f, 0.95f)
        var gamma = ln(p.targetMean) / ln(meanN)
        gamma = gamma.coerceIn(0.80f, 1.10f)
        gamma = 1f + (gamma - 1f) * s

        // curva tonale globale (256 voci): livelli -> gamma -> curva a S
        val lut = FloatArray(256)
        for (i in 0..255) {
            var yn = ((i - black) / (white - black)).coerceIn(0f, 1f)
            yn = yn.pow(gamma)
            yn += p.contrast * s * ((yn * yn * (3f - 2f * yn)) - yn) * 2f
            lut[i] = yn.coerceIn(0f, 1f) * 255f
        }

        // mappe della luce locale: fine (micro-contrasto) e larga (ombre / alte luci)
        val ambF = boxBlur(boxBlur(lum, sw, sh, 1), sw, sh, 1)
        val ambC = boxBlur(boxBlur(lum, sw, sh, 4), sw, sh, 4)

        // rumore stimato su 5 piccole zone della foto a piena risoluzione
        val rr = if (longSide < 2200) 1 else 2
        val sigma = estimateNoise(src, rr)
        val noiseBase = (2.2f * sigma + 1.5f) * p.noiseMul

        val shadowA = p.shadow * s
        val hlA = p.highlights * s
        val clarA = p.clarity * s
        val sharpA = p.sharp * s
        val denA = p.denoise * s
        val chromaA = p.chroma * s
        val satA = p.saturation * s
        val vibA = p.vibrance * s

        // interpolazione orizzontale delle mappe (uguale per tutte le righe)
        val invCell = 1f / cell
        val ix0 = IntArray(w)
        val ix1 = IntArray(w)
        val wx = FloatArray(w)
        for (x in 0 until w) {
            val fx = ((x + 0.5f) * invCell - 0.5f).coerceIn(0f, (sw - 1).toFloat())
            val i0 = fx.toInt()
            ix0[x] = i0
            ix1[x] = min(i0 + 1, sw - 1)
            wx[x] = fx - i0
        }

        // ---- 2. PASSATA A PIENA RISOLUZIONE, a strisce, in parallelo ---------------------------
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val chunkRows = 64
        val chunks = (h + chunkRows - 1) / chunkRows

        coroutineScope {
            for (c in 0 until chunks) {
                launch {
                    val y0 = c * chunkRows
                    val y1 = min(h, y0 + chunkRows)
                    val ry0 = max(0, y0 - rr)
                    val ry1 = min(h, y1 + rr)
                    val inBuf = IntArray((ry1 - ry0) * w)
                    src.getPixels(inBuf, 0, w, 0, ry0, w, ry1 - ry0)
                    val outBuf = IntArray((y1 - y0) * w)
                    val rowF = FloatArray(sw)
                    val rowC = FloatArray(sw)

                    for (y in y0 until y1) {
                        ensureActive()
                        // mappe locali interpolate in verticale per questa riga
                        val fy = ((y + 0.5f) * invCell - 0.5f).coerceIn(0f, (sh - 1).toFloat())
                        val iy0 = fy.toInt()
                        val iy1 = min(iy0 + 1, sh - 1)
                        val wy = fy - iy0
                        for (k in 0 until sw) {
                            rowF[k] = ambF[iy0 * sw + k] * (1f - wy) + ambF[iy1 * sw + k] * wy
                            rowC[k] = ambC[iy0 * sw + k] * (1f - wy) + ambC[iy1 * sw + k] * wy
                        }

                        val rowOff = (y - ry0) * w
                        val upOff = (max(0, y - rr) - ry0) * w
                        val dnOff = (min(h - 1, y + rr) - ry0) * w
                        val outOff = (y - y0) * w

                        for (x in 0 until w) {
                            val px = inBuf[rowOff + x]
                            val r0 = ((px shr 16) and 255).toFloat()
                            val g0 = ((px shr 8) and 255).toFloat()
                            val b0 = (px and 255).toFloat()
                            val yLum = 0.299f * r0 + 0.587f * g0 + 0.114f * b0

                            val xl = max(0, x - rr)
                            val xr = min(w - 1, x + rr)
                            val pl = inBuf[rowOff + xl]
                            val pr = inBuf[rowOff + xr]
                            val pu = inBuf[upOff + x]
                            val pd = inBuf[dnOff + x]
                            val nbR = (((pl shr 16) and 255) + ((pr shr 16) and 255) + ((pu shr 16) and 255) + ((pd shr 16) and 255)) * 0.25f
                            val nbG = (((pl shr 8) and 255) + ((pr shr 8) and 255) + ((pu shr 8) and 255) + ((pd shr 8) and 255)) * 0.25f
                            val nbB = ((pl and 255) + (pr and 255) + (pu and 255) + (pd and 255)) * 0.25f
                            val nbY = 0.299f * nbR + 0.587f * nbG + 0.114f * nbB

                            // luce locale in questo punto (0..1)
                            val aF = (rowF[ix0[x]] * (1f - wx[x]) + rowF[ix1[x]] * wx[x]) / 255f
                            val aC = (rowC[ix0[x]] * (1f - wx[x]) + rowC[ix1[x]] * wx[x]) / 255f

                            // rumore (zone piatte) oppure dettaglio (bordi): nitidezza / riduzione rumore
                            val det = yLum - nbY
                            val noiseT = noiseBase * (1f + (1f - aC) * 0.8f)
                            val dY = if (abs(det) < noiseT) -det * denA
                            else (det * sharpA).coerceIn(-35f, 35f)

                            // riduzione rumore del colore, piu' forte nelle zone scure
                            val wc = chromaA * (0.3f + 0.7f * (1f - aC))
                            val chR = (r0 - yLum) + ((nbR - nbY) - (r0 - yLum)) * wc
                            val chG = (g0 - yLum) + ((nbG - nbY) - (g0 - yLum)) * wc
                            val chB = (b0 - yLum) + ((nbB - nbY) - (b0 - yLum)) * wc

                            // bilanciamento del bianco
                            var r1 = ((yLum + chR + dY).coerceIn(0f, 255f) * gainR).coerceIn(0f, 255f)
                            var g1 = ((yLum + chG + dY).coerceIn(0f, 255f) * gainG).coerceIn(0f, 255f)
                            var b1 = ((yLum + chB + dY).coerceIn(0f, 255f) * gainB).coerceIn(0f, 255f)
                            val y1l = 0.299f * r1 + 0.587f * g1 + 0.114f * b1

                            // curva tonale globale
                            val li = y1l.toInt().coerceIn(0, 254)
                            val lf = y1l - li
                            var yn = (lut[li] * (1f - lf) + lut[li + 1] * lf) / 255f

                            // ombre piu' aperte dove la luce locale e' bassa, alte luci recuperate dove e' alta
                            // i neri restano neri: la spinta e' proporzionale a yn
                            yn += shadowA * (1f - smooth(0f, 0.5f, aC)) * yn * (1f - yn) * 1.2f
                            // i bianchi restano bianchi: il recupero svanisce a yn = 1
                            yn -= hlA * smooth(0.6f, 1f, aC) * max(yn - 0.6f, 0f) * (1f - yn) * 4f
                            // micro-contrasto sulle tonalita' medie
                            val det2 = (y1l / 255f - aF).coerceIn(-0.25f, 0.25f)
                            yn += clarA * det2 * 4f * yn * (1f - yn)
                            yn = yn.coerceIn(0f, 1f)

                            // applica la nuova luminosita' mantenendo il colore
                            val scale = if (y1l < 1f) 1f else (yn * 255f / y1l).coerceIn(0.4f, 3.5f)
                            r1 *= scale; g1 *= scale; b1 *= scale
                            val mx0 = max(r1, max(g1, b1))
                            if (mx0 > 255f) {
                                val f = 255f / mx0
                                r1 *= f; g1 *= f; b1 *= f
                            }

                            // saturazione + vibranza (la pelle viene protetta)
                            val gray = 0.299f * r1 + 0.587f * g1 + 0.114f * b1
                            val mx = max(r1, max(g1, b1))
                            val mn = min(r1, min(g1, b1))
                            val sat = (mx - mn) / max(mx, 1f)
                            val skin = r1 > 70f && g1 > 35f && b1 > 15f && r1 > g1 && g1 > b1 &&
                                (r1 - g1) < 80f && (r1 - b1) > 15f
                            val sf = if (skin) 0.3f else 1f
                            val k = 1f + (satA + vibA * (1f - sat)) * sf
                            val ro = (gray + (r1 - gray) * k).coerceIn(0f, 255f)
                            val go = (gray + (g1 - gray) * k).coerceIn(0f, 255f)
                            val bo = (gray + (b1 - gray) * k).coerceIn(0f, 255f)

                            outBuf[outOff + x] = (0xFF shl 24) or
                                ((ro + 0.5f).toInt() shl 16) or
                                ((go + 0.5f).toInt() shl 8) or
                                (bo + 0.5f).toInt()
                        }
                    }
                    synchronized(out) {
                        out.setPixels(outBuf, 0, w, 0, y0, w, y1 - y0)
                    }
                }
            }
        }

        val ms = (System.nanoTime() - t0) / 1_000_000L
        val report = PostProcessReport(preset, w, h, ms, black, white, gamma, sigma, meanL, downscaled)
        lastReport = report
        Log.i(
            TAG,
            "OK ${w}x$h preset=$preset strength=$s ${ms}ms black=${"%.1f".format(black)} white=${"%.1f".format(white)} " +
                "gamma=${"%.2f".format(gamma)} noise=${"%.2f".format(sigma)} mean=${"%.0f".format(meanL)} downscaled=$downscaled"
        )
        return out
    }

    // -----------------------------------------------------------------------------------------

    private fun smooth(a: Float, b: Float, x: Float): Float {
        val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun percentile(hist: IntArray, total: Int, q: Float): Float {
        val target = total * q
        var acc = 0f
        for (i in 0..255) {
            acc += hist[i]
            if (acc >= target) return i.toFloat()
        }
        return 255f
    }

    /** Sfocatura a scatola separabile con bordi replicati (mappe piccole, costo trascurabile). */
    private fun boxBlur(src: FloatArray, w: Int, h: Int, r: Int): FloatArray {
        val size = (2 * r + 1).toFloat()
        val tmp = FloatArray(src.size)
        val out = FloatArray(src.size)
        for (y in 0 until h) {
            val row = y * w
            var acc = 0f
            for (k in -r..r) acc += src[row + k.coerceIn(0, w - 1)]
            for (x in 0 until w) {
                tmp[row + x] = acc / size
                val add = min(x + r + 1, w - 1)
                val rem = max(x - r, 0)
                acc += src[row + add] - src[row + rem]
            }
        }
        for (x in 0 until w) {
            var acc = 0f
            for (k in -r..r) acc += tmp[k.coerceIn(0, h - 1) * w + x]
            for (y in 0 until h) {
                out[y * w + x] = acc / size
                val add = min(y + r + 1, h - 1)
                val rem = max(y - r, 0)
                acc += tmp[add * w + x] - tmp[rem * w + x]
            }
        }
        return out
    }

    /**
     * Stima il rumore del sensore: in 5 zone piccole misura quanto ogni pixel differisce dai vicini
     * (mediana del valore assoluto) e prende la zona piu' "liscia", cosi' la texture non viene scambiata per rumore.
     */
    private fun estimateNoise(src: Bitmap, rr: Int): Float {
        val w = src.width
        val h = src.height
        val ps = min(96, min(w, h) / 4).coerceAtLeast(16)
        val xs = floatArrayOf(0.30f, 0.70f, 0.30f, 0.70f, 0.50f)
        val ys = floatArrayOf(0.35f, 0.35f, 0.65f, 0.65f, 0.50f)
        val buf = IntArray(ps * ps)
        val luma = FloatArray(ps * ps)
        var best = Float.MAX_VALUE
        for (k in xs.indices) {
            val px = ((w * xs[k]).toInt() - ps / 2).coerceIn(0, max(0, w - ps))
            val py = ((h * ys[k]).toInt() - ps / 2).coerceIn(0, max(0, h - ps))
            src.getPixels(buf, 0, ps, px, py, ps, ps)
            for (i in buf.indices) {
                val v = buf[i]
                luma[i] = 0.299f * ((v shr 16) and 255) + 0.587f * ((v shr 8) and 255) + 0.114f * (v and 255)
            }
            val bins = IntArray(256)
            var count = 0
            for (y in rr until ps - rr) {
                for (x in rr until ps - rr) {
                    val i = y * ps + x
                    val nb = (luma[i - rr] + luma[i + rr] + luma[i - rr * ps] + luma[i + rr * ps]) * 0.25f
                    val d = abs(luma[i] - nb)
                    bins[(d * 4f).toInt().coerceAtMost(255)]++
                    count++
                }
            }
            if (count == 0) continue
            var acc = 0
            var median = 0f
            for (b in 0..255) {
                acc += bins[b]
                if (acc * 2 >= count) {
                    median = b / 4f
                    break
                }
            }
            if (median < best) best = median
        }
        if (best == Float.MAX_VALUE) best = 0.5f
        return (best * 1.4826f).coerceIn(0.6f, 10f)
    }
}

/**
 * Recupero dettaglio adattivo allo zoom: nitidezza multi-scala con raggio proporzionale
 * all'ingrandimento, soglia sul rumore e controllo degli aloni.
 */
object ZoomDetailEnhancer {
    private const val TAG = "ZoomDetailEnhancer"
    private const val CHUNK_ROWS = 160
    private const val LIM = 0.11f   // massimo incremento di luminosita' per pixel (compressione aloni)

    suspend fun enhance(
        src: Bitmap,
        zoom: Float,
        strength: Float = 1f,
        isNight: Boolean = false
    ): Bitmap = withContext(Dispatchers.Default) {
        if (zoom < 1.2f || strength < 0.02f) return@withContext src
        try {
            runEnhance(src, zoom, strength.coerceIn(0f, 1f), isNight)
        } catch (oom: OutOfMemoryError) {
            Log.e(TAG, "Memoria insufficiente a ${src.width}x${src.height}: salto il dettaglio zoom", oom)
            src
        } catch (t: Throwable) {
            Log.e(TAG, "Dettaglio zoom fallito, restituisco la foto di partenza", t)
            src
        }
    }

    private suspend fun runEnhance(input: Bitmap, zoom: Float, strength: Float, isNight: Boolean): Bitmap {
        val t0 = System.nanoTime()
        val src = if (input.config == Bitmap.Config.HARDWARE) {
            input.copy(Bitmap.Config.ARGB_8888, false)
        } else input
        val w = src.width
        val h = src.height

        // intensita' e scale in px di uscita
        val d = strength * (0.45f + 0.55f * ((zoom - 1f) / 9f).coerceIn(0f, 1f))
        val s1 = (0.5f * zoom).coerceIn(0.9f, 10f)
        val sa = 0.55f * s1
        val sb = 1.3f * s1
        val sc = 3.2f * s1
        val ra = boxRadii(sa)
        val r2 = boxRadii(sqrt(sb * sb - sa * sa))
        val r3 = boxRadii(sqrt(sc * sc - sb * sb))
        val halo = ra.sum() + r2.sum() + r3.sum() + 2

        val sigma = (estimateNoise(src, ra) * (if (isNight) 1.7f else 1f)).coerceIn(0.0015f, 0.05f)

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val sem = Semaphore(3)
        coroutineScope {
            var y0 = 0
            while (y0 < h) {
                val cy0 = y0
                val cy1 = min(h, y0 + CHUNK_ROWS)
                launch {
                    sem.withPermit {
                        processStrip(src, out, w, h, cy0, cy1, halo, ra, r2, r3, d, sigma)
                    }
                }
                y0 = cy1
            }
        }
        Log.i(
            TAG,
            "OK ${w}x$h zoom=${"%.1f".format(zoom)} d=${"%.2f".format(d)} s1=${"%.1f".format(s1)} " +
                "noise=${"%.4f".format(sigma)} ${(System.nanoTime() - t0) / 1_000_000L}ms"
        )
        return out
    }

    private fun processStrip(
        src: Bitmap, out: Bitmap, w: Int, h: Int, cy0: Int, cy1: Int, halo: Int,
        ra: IntArray, r2: IntArray, r3: IntArray, d: Float, sigma: Float
    ) {
        val ry0 = max(0, cy0 - halo)
        val ry1 = min(h, cy1 + halo)
        val rows = ry1 - ry0
        val n = rows * w
        val pix = IntArray(n)
        src.getPixels(pix, 0, w, 0, ry0, w, rows)

        val l = FloatArray(n)
        for (i in 0 until n) {
            val p = pix[i]
            l[i] = (0.299f * ((p shr 16) and 255) + 0.587f * ((p shr 8) and 255) + 0.114f * (p and 255)) / 255f
        }
        val tmp = FloatArray(n)
        val col = FloatArray(w)
        val ga = l.copyOf()
        gaussian(ga, tmp, col, w, rows, ra)
        val gb = ga.copyOf()
        gaussian(gb, tmp, col, w, rows, r2)
        val gc = gb.copyOf()
        gaussian(gc, tmp, col, w, rows, r3)

        val gcGain = 1f + 0.55f * d
        val gbGain = 1f + 1.5f * d
        val cs = 0.10f * d
        val satK = 1f + 0.14f * d
        val outBuf = IntArray((cy1 - cy0) * w)

        for (y in cy0 until cy1) {
            val rowIdx = (y - ry0) * w
            val oRow = (y - cy0) * w
            for (x in 0 until w) {
                val i = rowIdx + x
                val lv = l[i]
                val a = ga[i]
                val b = gb[i]
                val c = gc[i]
                val da = lv - a
                val db = a - b
                val dc = b - c

                // sotto ~1 sigma e' rumore: non amplificarlo (anzi, attenualo)
                val tg = ((abs(da) - sigma) / (2f * sigma)).coerceIn(0f, 1f)
                val gate = tg * tg * (3f - 2f * tg)
                val da2 = da * (1f + 2.2f * d * gate - (1f - gate) * 0.35f * d)

                var o = c + gcGain * dc + gbGain * db + da2
                o = lv + LIM * fastTanh((o - lv) / LIM)      // niente aloni duri
                o = o.coerceIn(0f, 1f)
                o += cs * (o * o * (3f - 2f * o) - o)        // neri piu' profondi, leggera curva S

                val scale = (o / (lv + 0.001f)).coerceIn(0.4f, 2.5f)
                val p = pix[i]
                var r = ((p shr 16) and 255) * scale
                var g = ((p shr 8) and 255) * scale
                var bl = (p and 255) * scale
                val gray = 0.299f * r + 0.587f * g + 0.114f * bl
                r = (gray + (r - gray) * satK).coerceIn(0f, 255f)
                g = (gray + (g - gray) * satK).coerceIn(0f, 255f)
                bl = (gray + (bl - gray) * satK).coerceIn(0f, 255f)
                outBuf[oRow + x] = (0xFF shl 24) or
                    ((r + 0.5f).toInt() shl 16) or ((g + 0.5f).toInt() shl 8) or (bl + 0.5f).toInt()
            }
        }
        synchronized(out) { out.setPixels(outBuf, 0, w, 0, cy0, w, cy1 - cy0) }
    }

    /** Rumore stimato (MAD) su 5 zone 96x96 della foto: mediana delle stime. */
    private fun estimateNoise(src: Bitmap, ra: IntArray): Float {
        val w = src.width
        val h = src.height
        val pw = min(96, w)
        val ph = min(96, h)
        val centers = arrayOf(0.5f to 0.5f, 0.25f to 0.25f, 0.75f to 0.25f, 0.25f to 0.75f, 0.75f to 0.75f)
        val estimates = FloatArray(centers.size)
        centers.forEachIndexed { k, (fx, fy) ->
            val x0 = ((w * fx).toInt() - pw / 2).coerceIn(0, w - pw)
            val y0 = ((h * fy).toInt() - ph / 2).coerceIn(0, h - ph)
            val pix = IntArray(pw * ph)
            src.getPixels(pix, 0, pw, x0, y0, pw, ph)
            val l = FloatArray(pw * ph) {
                val p = pix[it]
                (0.299f * ((p shr 16) and 255) + 0.587f * ((p shr 8) and 255) + 0.114f * (p and 255)) / 255f
            }
            val g = l.copyOf()
            gaussian(g, FloatArray(l.size), FloatArray(pw), pw, ph, ra)
            val dev = FloatArray(l.size) { abs(l[it] - g[it]) }
            dev.sort()
            estimates[k] = 1.4826f * dev[dev.size / 2]
        }
        estimates.sort()
        return estimates[estimates.size / 2]
    }

    // ---------------- blur gaussiano approssimato con 3 box blur (O(1) per pixel) ----------------

    private fun boxRadii(sigma: Float): IntArray {
        val n = 3
        val wIdeal = sqrt(12f * sigma * sigma / n + 1f)
        var wl = floor(wIdeal).toInt()
        if (wl % 2 == 0) wl--
        if (wl < 1) wl = 1
        val wu = wl + 2
        val mIdeal = (12f * sigma * sigma - n * wl * wl - 4f * n * wl - 3f * n) / (-4f * wl - 4f)
        val m = mIdeal.roundToInt().coerceIn(0, n)
        return IntArray(n) { i -> (((if (i < m) wl else wu) - 1) / 2) }
    }

    private fun gaussian(buf: FloatArray, tmp: FloatArray, col: FloatArray, w: Int, rows: Int, radii: IntArray) {
        for (r in radii) {
            if (r <= 0) continue
            boxH(buf, tmp, w, rows, r)
            boxV(tmp, buf, w, rows, r, col)
        }
    }

    private fun boxH(src: FloatArray, dst: FloatArray, w: Int, rows: Int, r: Int) {
        val inv = 1f / (2 * r + 1)
        for (y in 0 until rows) {
            val o = y * w
            var acc = src[o] * (r + 1)
            for (j in 1..r) acc += src[o + min(j, w - 1)]
            for (x in 0 until w) {
                dst[o + x] = acc * inv
                acc += src[o + min(x + r + 1, w - 1)] - src[o + max(x - r, 0)]
            }
        }
    }

    private fun boxV(src: FloatArray, dst: FloatArray, w: Int, rows: Int, r: Int, col: FloatArray) {
        val inv = 1f / (2 * r + 1)
        for (x in 0 until w) col[x] = src[x] * (r + 1)
        for (j in 1..r) {
            val o = min(j, rows - 1) * w
            for (x in 0 until w) col[x] += src[o + x]
        }
        for (y in 0 until rows) {
            val o = y * w
            for (x in 0 until w) dst[o + x] = col[x] * inv
            val add = min(y + r + 1, rows - 1) * w
            val sub = max(y - r, 0) * w
            for (x in 0 until w) col[x] += src[add + x] - src[sub + x]
        }
    }

    private fun fastTanh(x: Float): Float {
        if (x > 3f) return 1f
        if (x < -3f) return -1f
        val x2 = x * x
        return x * (27f + x2) / (27f + 9f * x2)
    }
}


/**
 * Fusione multi-frame stile "Super Res Zoom" (GCam): piu' scatti a mano libera hanno micro-spostamenti
 * sub-pixel. Si allineano (SAD grossolano + Lucas-Kanade sub-pixel) e si sommano su una griglia piu' fine
 * (shift-and-add). Il rumore cala (~sqrt(N)) e si recupera dettaglio vero invece di ingrandire un frame solo.
 * I pixel che non combaciano col riferimento (soggetti in movimento) vengono scartati (anti-ghosting).
 */
object MultiFrameMerger {
    private const val TAG = "MultiFrameMerger"
    private const val SEARCH_R = 10        // raggio ricerca grossolana (px a meta' risoluzione)
    private const val MAX_FRAME_COST = 0.09f // frame troppo diverso dal riferimento -> scartato
    private const val FALLBACK_W = 0.25f

    suspend fun merge(frames: List<Bitmap>): Bitmap = withContext(Dispatchers.Default) {
        if (frames.size < 2) return@withContext frames.first()
        try {
            runMerge(frames)
        } catch (oom: OutOfMemoryError) {
            Log.e(TAG, "Memoria insufficiente: uso un solo frame", oom)
            frames.first()
        } catch (t: Throwable) {
            Log.e(TAG, "Fusione fallita: uso un solo frame", t)
            frames.first()
        }
    }

    private fun lumaOf(bmp: Bitmap, pix: IntArray): FloatArray {
        val w = bmp.width
        val h = bmp.height
        bmp.getPixels(pix, 0, w, 0, 0, w, h)
        val l = FloatArray(w * h)
        for (i in l.indices) {
            val p = pix[i]
            l[i] = (0.299f * ((p shr 16) and 255) + 0.587f * ((p shr 8) and 255) + 0.114f * (p and 255)) / 255f
        }
        return l
    }

    private fun half(a: FloatArray, w: Int, h: Int): FloatArray {
        val hw = w / 2
        val hh = h / 2
        val o = FloatArray(hw * hh)
        for (y in 0 until hh) for (x in 0 until hw) {
            val i = (2 * y) * w + 2 * x
            o[y * hw + x] = (a[i] + a[i + 1] + a[i + w] + a[i + w + 1]) * 0.25f
        }
        return o
    }

    private fun sharpness(l: FloatArray, w: Int, h: Int): Float {
        var s = 0f
        var y = 1
        while (y < h - 1) {
            var x = 1
            while (x < w - 1) {
                val i = y * w + x
                s += abs(l[i + 1] - l[i - 1]) + abs(l[i + w] - l[i - w])
                x += 2
            }
            y += 2
        }
        return s
    }

    private fun bil(a: FloatArray, w: Int, h: Int, x: Float, y: Float): Float {
        val xc = x.coerceIn(0f, w - 1.001f)
        val yc = y.coerceIn(0f, h - 1.001f)
        val x0 = xc.toInt()
        val y0 = yc.toInt()
        val fx = xc - x0
        val fy = yc - y0
        val i = y0 * w + x0
        return (a[i] * (1 - fx) + a[i + 1] * fx) * (1 - fy) + (a[i + w] * (1 - fx) + a[i + w + 1] * fx) * fy
    }

    /** Ritorna (dx, dy, costo). Convenzione: cur(x+dx, y+dy) ~ ref(x, y). */
    private fun estimateShift(ref: FloatArray, cur: FloatArray, w: Int, h: Int, refHalf: FloatArray, curHalf: FloatArray): FloatArray {
        val hw = w / 2
        val hh = h / 2
        val r = SEARCH_R
        val m = r + 2
        val st = 3
        var best = Float.MAX_VALUE
        var bdx = 0
        var bdy = 0
        for (dy in -r..r) for (dx in -r..r) {
            var sum = 0f
            var n = 0
            var y = m
            while (y < hh - m) {
                var x = m
                val rr = y * hw
                val cr = (y + dy) * hw + dx
                while (x < hw - m) {
                    sum += abs(refHalf[rr + x] - curHalf[cr + x])
                    n++
                    x += st
                }
                y += st
            }
            val c = if (n > 0) sum / n else Float.MAX_VALUE
            if (c < best) { best = c; bdx = dx; bdy = dy }
        }
        var dx = 2f * bdx
        var dy = 2f * bdy

        // Lucas-Kanade sub-pixel a piena risoluzione
        val mg = (max(abs(dx), abs(dy))).toInt() + 8
        var cost = best
        if (w > 2 * mg + 8 && h > 2 * mg + 8) {
            for (it in 0 until 6) {
                var sxx = 0.0; var sxy = 0.0; var syy = 0.0; var bx = 0.0; var by = 0.0
                var absErr = 0.0; var cnt = 0
                var y = mg
                while (y < h - mg) {
                    var x = mg
                    while (x < w - mg) {
                        val px = x + dx
                        val py = y + dy
                        val c = bil(cur, w, h, px, py)
                        val gx = bil(cur, w, h, px + 0.5f, py) - bil(cur, w, h, px - 0.5f, py)
                        val gy = bil(cur, w, h, px, py + 0.5f) - bil(cur, w, h, px, py - 0.5f)
                        val e = ref[y * w + x] - c
                        sxx += gx * gx; sxy += gx * gy; syy += gy * gy
                        bx += gx * e; by += gy * e
                        absErr += abs(e); cnt++
                        x += 2
                    }
                    y += 2
                }
                if (cnt > 0) cost = (absErr / cnt).toFloat()
                sxx += 1e-6; syy += 1e-6
                val det = sxx * syy - sxy * sxy
                if (det < 1e-9) break
                val ddx = ((syy * bx - sxy * by) / det).toFloat()
                val ddy = ((sxx * by - sxy * bx) / det).toFloat()
                dx += ddx.coerceIn(-2f, 2f)
                dy += ddy.coerceIn(-2f, 2f)
                if (abs(ddx) < 0.003f && abs(ddy) < 0.003f) break
            }
        }
        return floatArrayOf(dx, dy, cost)
    }

    private fun runMerge(input: List<Bitmap>): Bitmap {
        val w = input[0].width
        val h = input[0].height
        val frames = input.filter { it.width == w && it.height == h && !it.isRecycled }
        if (frames.size < 2 || w < 64 || h < 64) return input.first()

        val pix = IntArray(w * h)
        val lumas = frames.map { lumaOf(it, pix) }
        var refIdx = 0
        var bestSharp = -1f
        for (i in lumas.indices) {
            val s = sharpness(lumas[i], w, h)
            if (s > bestSharp) { bestSharp = s; refIdx = i }
        }
        val refL = lumas[refIdx]
        val refHalf = half(refL, w, h)

        val scale = if (w.toLong() * h <= 1_700_000L) 2 else 1
        val ow = w * scale
        val oh = h * scale
        val n = ow * oh
        val accR = FloatArray(n); val accG = FloatArray(n); val accB = FloatArray(n); val accW = FloatArray(n)

        var used = 0
        for (k in frames.indices) {
            var dx = 0f
            var dy = 0f
            if (k != refIdx) {
                val est = estimateShift(refL, lumas[k], w, h, refHalf, half(lumas[k], w, h))
                if (est[2] > MAX_FRAME_COST) {
                    Log.i(TAG, "frame $k scartato (costo=${est[2]})")
                    continue
                }
                dx = est[0]; dy = est[1]
            }
            used++
            val l = lumas[k]
            frames[k].getPixels(pix, 0, w, 0, 0, w, h)
            for (sy in 0 until h) {
                val ry = (sy - dy).let { if (it < 0f) 0 else min(h - 1, (it + 0.5f).toInt()) }
                val v = (sy + 0.5f - dy) * scale - 0.5f
                val iy = floor(v).toInt()
                val fy = v - iy
                for (sx in 0 until w) {
                    val i = sy * w + sx
                    var g = 1f
                    if (k != refIdx) {
                        val rx = sx - dx
                        val ryf = sy - dy
                        if (rx < 0f || ryf < 0f || rx > w - 1f || ryf > h - 1f) continue
                        val d = abs(l[i] - refL[ry * w + min(w - 1, (rx + 0.5f).toInt())]) / 0.07f
                        g = 1f / (1f + d * d)
                    }
                    val u = (sx + 0.5f - dx) * scale - 0.5f
                    val ix = floor(u).toInt()
                    val fx = u - ix
                    val p = pix[i]
                    val r = ((p shr 16) and 255).toFloat()
                    val gr = ((p shr 8) and 255).toFloat()
                    val b = (p and 255).toFloat()
                    for (oy in 0..1) {
                        val yy = iy + oy
                        if (yy < 0 || yy >= oh) continue
                        val wy = if (oy == 0) 1f - fy else fy
                        for (ox in 0..1) {
                            val xx = ix + ox
                            if (xx < 0 || xx >= ow) continue
                            val wgt = (if (ox == 0) 1f - fx else fx) * wy * g
                            val o = yy * ow + xx
                            accR[o] += r * wgt; accG[o] += gr * wgt; accB[o] += b * wgt; accW[o] += wgt
                        }
                    }
                }
            }
        }
        Log.i(TAG, "fusi ${used}/${frames.size} frame, ${w}x$h -> ${ow}x$oh")
        if (used < 2) return frames[refIdx]

        // riempimento buchi / bordi con il riferimento ingrandito in modo bilineare
        frames[refIdx].getPixels(pix, 0, w, 0, 0, w, h)
        val rr = FloatArray(w * h); val rg = FloatArray(w * h); val rb = FloatArray(w * h)
        for (i in pix.indices) {
            rr[i] = ((pix[i] shr 16) and 255).toFloat()
            rg[i] = ((pix[i] shr 8) and 255).toFloat()
            rb[i] = (pix[i] and 255).toFloat()
        }
        val out = IntArray(n)
        for (oy in 0 until oh) {
            val sy = (oy + 0.5f) / scale - 0.5f
            for (ox in 0 until ow) {
                val sx = (ox + 0.5f) / scale - 0.5f
                val o = oy * ow + ox
                val wsum = accW[o] + FALLBACK_W
                val r = (accR[o] + FALLBACK_W * bil(rr, w, h, sx, sy)) / wsum
                val g = (accG[o] + FALLBACK_W * bil(rg, w, h, sx, sy)) / wsum
                val b = (accB[o] + FALLBACK_W * bil(rb, w, h, sx, sy)) / wsum
                out[o] = (255 shl 24) or
                    (r.roundToInt().coerceIn(0, 255) shl 16) or
                    (g.roundToInt().coerceIn(0, 255) shl 8) or
                    b.roundToInt().coerceIn(0, 255)
            }
        }
        val result = Bitmap.createBitmap(ow, oh, Bitmap.Config.ARGB_8888)
        result.setPixels(out, 0, ow, 0, 0, ow, oh)
        return result
    }
}

