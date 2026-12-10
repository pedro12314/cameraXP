package com.example.ui.camera

// =============================================================================
//  Rilevamento e raddrizzamento documenti con OpenCV.
//  Il vecchio algoritmo sceglieva gli angoli come "pixel estremi" di una soglia di luminosità:
//  bastava una macchia chiara per sbagliare, e falliva con fogli colorati o sfondi chiari.
//  Qui si cercano i CONTORNI (bordi Canny + soglia Otsu chiara/scura), si approssimano a un
//  quadrilatero convesso e si sceglie il migliore per area, rettangolarità e angoli.
// =============================================================================

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.ui.geometry.Offset
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.imgproc.Imgproc
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

object CvDocScanner {
    private const val TAG = "CvDocScanner"
    @Volatile private var state = 0   // 0 = da inizializzare, 1 = pronto, -1 = non disponibile

    /** True se OpenCV è caricato. Se no, l'app usa il vecchio rilevatore (nessun crash). */
    fun isReady(): Boolean {
        if (state == 0) synchronized(this) {
            if (state == 0) {
                state = try {
                    if (OpenCVLoader.initLocal()) 1 else -1
                } catch (t: Throwable) {
                    Log.e(TAG, "Inizializzazione OpenCV fallita", t)
                    -1
                }
                Log.i(TAG, "OpenCV pronto = ${state == 1}")
            }
        }
        return state == 1
    }

    private class Cand(val pts: Array<Point>, val score: Double)

    /** Quad normalizzato [0..1] (tl, tr, br, bl) oppure null se non c'è un documento credibile. */
    fun detect(bitmap: Bitmap, workSide: Int = 560): DocumentQuad? {
        if (!isReady() || bitmap.isRecycled || bitmap.width < 32 || bitmap.height < 32) return null
        val src = Mat(); val small = Mat(); val gray = Mat()
        return try {
            Utils.bitmapToMat(bitmap, src)
            val s = min(1.0, workSide.toDouble() / max(src.cols(), src.rows()))
            if (s < 1.0) Imgproc.resize(src, small, org.opencv.core.Size(), s, s, Imgproc.INTER_AREA) else src.copyTo(small)
            Imgproc.cvtColor(small, gray, Imgproc.COLOR_RGBA2GRAY)
            Imgproc.GaussianBlur(gray, gray, org.opencv.core.Size(5.0, 5.0), 0.0)

            val w = small.cols().toDouble()
            val h = small.rows().toDouble()
            var best: Cand? = null
            fun consider(c: Cand?) { if (c != null && (best == null || c.score > best!!.score)) best = c }

            consider(fromEdges(gray, w, h))
            consider(fromThreshold(gray, w, h, invert = false))
            consider(fromThreshold(gray, w, h, invert = true))

            val b = best ?: return null
            if (b.score < 0.28) return null
            val o = order(b.pts)
            fun n(p: Point) = Offset((p.x / w).toFloat().coerceIn(0f, 1f), (p.y / h).toFloat().coerceIn(0f, 1f))
            DocumentQuad(n(o[0]), n(o[1]), n(o[2]), n(o[3]), b.score.toFloat().coerceIn(0.5f, 0.98f))
        } catch (t: Throwable) {
            Log.e(TAG, "detect fallita", t)
            null
        } finally {
            src.release(); small.release(); gray.release()
        }
    }

    // ── Strategia A: bordi ────────────────────────────────────────────────────
    private fun fromEdges(gray: Mat, w: Double, h: Double): Cand? {
        val edges = Mat(); val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, org.opencv.core.Size(3.0, 3.0))
        val hier = Mat(); val contours = ArrayList<MatOfPoint>()
        return try {
            val v = Core.mean(gray).`val`[0]
            Imgproc.Canny(gray, edges, max(10.0, 0.66 * v), min(255.0, max(60.0, 1.33 * v)))
            Imgproc.dilate(edges, edges, kernel, Point(-1.0, -1.0), 2)
            Imgproc.findContours(edges, contours, hier, Imgproc.RETR_LIST, Imgproc.CHAIN_APPROX_SIMPLE)
            bestOf(contours, w, h)
        } finally {
            edges.release(); kernel.release(); hier.release(); contours.forEach { it.release() }
        }
    }

    // ── Strategia B: soglia Otsu (foglio chiaro su sfondo scuro, o viceversa) ──
    private fun fromThreshold(gray: Mat, w: Double, h: Double, invert: Boolean): Cand? {
        val bin = Mat(); val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, org.opencv.core.Size(9.0, 9.0))
        val hier = Mat(); val contours = ArrayList<MatOfPoint>()
        return try {
            val type = (if (invert) Imgproc.THRESH_BINARY_INV else Imgproc.THRESH_BINARY) or Imgproc.THRESH_OTSU
            Imgproc.threshold(gray, bin, 0.0, 255.0, type)
            Imgproc.morphologyEx(bin, bin, Imgproc.MORPH_CLOSE, kernel, Point(-1.0, -1.0), 2)
            Imgproc.morphologyEx(bin, bin, Imgproc.MORPH_OPEN, kernel)
            Imgproc.findContours(bin, contours, hier, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)
            bestOf(contours, w, h)
        } finally {
            bin.release(); kernel.release(); hier.release(); contours.forEach { it.release() }
        }
    }

    private fun bestOf(contours: List<MatOfPoint>, w: Double, h: Double): Cand? {
        val frame = w * h
        var best: Cand? = null
        for (c in contours.sortedByDescending { Imgproc.contourArea(it) }.take(8)) {
            val cand = candidate(c, w, h, frame) ?: continue
            if (best == null || cand.score > best!!.score) best = cand
        }
        return best
    }

    private fun candidate(contour: MatOfPoint, w: Double, h: Double, frame: Double): Cand? {
        val area = Imgproc.contourArea(contour)
        if (area < frame * 0.12 || area > frame * 0.985) return null
        val c2f = MatOfPoint2f(*contour.toArray())
        val approx = MatOfPoint2f()
        return try {
            val peri = Imgproc.arcLength(c2f, true)
            Imgproc.approxPolyDP(c2f, approx, 0.02 * peri, true)
            var pts: Array<Point>
            var penalty = 1.0
            val ap = approx.toArray()
            val asInt = MatOfPoint(*ap)
            val convex4 = ap.size == 4 && Imgproc.isContourConvex(asInt)
            asInt.release()
            if (convex4) {
                pts = ap
            } else {
                // contorno irregolare (ombre, angoli piegati): rettangolo ruotato minimo, con penalità
                val rect = Imgproc.minAreaRect(c2f)
                val box = Array(4) { Point() }
                rect.points(box)
                pts = box
                penalty = 0.78
            }
            val o = order(pts)
            val quadArea = polyArea(o)
            if (quadArea < frame * 0.12) return null

            // angoli vicini a 90° (la prospettiva ne tollera fino a ~±35°)
            var maxDev = 0.0
            for (i in 0 until 4) {
                val a = o[(i + 3) % 4]; val b = o[i]; val c = o[(i + 1) % 4]
                val v1x = a.x - b.x; val v1y = a.y - b.y
                val v2x = c.x - b.x; val v2y = c.y - b.y
                val cos = (v1x * v2x + v1y * v2y) / (sqrt(v1x * v1x + v1y * v1y) * sqrt(v2x * v2x + v2y * v2y) + 1e-9)
                val ang = Math.toDegrees(acos(cos.coerceIn(-1.0, 1.0)))
                maxDev = max(maxDev, abs(ang - 90.0))
            }
            val angleQ = (1.0 - maxDev / 50.0).coerceIn(0.0, 1.0)
            if (angleQ < 0.15) return null

            // lati non degeneri
            val minSide = min(min(dist(o[0], o[1]), dist(o[3], o[2])), min(dist(o[0], o[3]), dist(o[1], o[2])))
            if (minSide < min(w, h) * 0.18) return null

            // quanto il contorno riempie il quadrilatero
            val fill = min(area, quadArea) / max(area, quadArea)
            // il documento non dovrebbe coincidere con il bordo dell'immagine
            var onBorder = 0
            for (p in o) if (p.x < 2 || p.y < 2 || p.x > w - 3 || p.y > h - 3) onBorder++
            val borderPenalty = 1.0 - 0.10 * onBorder

            val score = (quadArea / frame).coerceAtMost(0.92).pow(0.55) * fill * angleQ * penalty * borderPenalty
            Cand(o, score)
        } finally {
            c2f.release(); approx.release()
        }
    }

    // ── Raddrizzamento ───────────────────────────────────────────────────────
    /** Prospettiva corretta sulla foto piena. Null se OpenCV non è disponibile. */
    fun warp(bitmap: Bitmap, quad: DocumentQuad, maxOut: Int = 3000): Bitmap? {
        if (!isReady() || bitmap.isRecycled) return null
        val src = Mat(); val dst = Mat()
        var m: Mat? = null
        var srcM: MatOfPoint2f? = null
        var dstM: MatOfPoint2f? = null
        return try {
            Utils.bitmapToMat(bitmap, src)
            val bw = bitmap.width.toDouble(); val bh = bitmap.height.toDouble()
            // piccolo rientro verso il centro: toglie il bordo scuro del foglio
            val cx = (quad.tl.x + quad.tr.x + quad.br.x + quad.bl.x) / 4.0
            val cy = (quad.tl.y + quad.tr.y + quad.br.y + quad.bl.y) / 4.0
            fun pt(o: Offset) = Point((o.x + (cx - o.x) * 0.004) * bw, (o.y + (cy - o.y) * 0.004) * bh)
            val tl = pt(quad.tl); val tr = pt(quad.tr); val br = pt(quad.br); val bl = pt(quad.bl)

            var outW = max(dist(tl, tr), dist(bl, br))
            var outH = max(dist(tl, bl), dist(tr, br))
            val k = min(1.0, maxOut / max(outW, outH))
            outW *= k; outH *= k
            if (outW < 64 || outH < 64) return null

            srcM = MatOfPoint2f(tl, tr, br, bl)
            dstM = MatOfPoint2f(Point(0.0, 0.0), Point(outW - 1, 0.0), Point(outW - 1, outH - 1), Point(0.0, outH - 1))
            m = Imgproc.getPerspectiveTransform(srcM, dstM)
            Imgproc.warpPerspective(src, dst, m, org.opencv.core.Size(outW, outH), Imgproc.INTER_CUBIC, Core.BORDER_REPLICATE)
            val out = Bitmap.createBitmap(dst.cols(), dst.rows(), Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(dst, out)
            out
        } catch (t: Throwable) {
            Log.e(TAG, "warp fallita", t)
            null
        } finally {
            src.release(); dst.release(); m?.release(); srcM?.release(); dstM?.release()
        }
    }

    // ── Geometria ────────────────────────────────────────────────────────────
    private fun dist(a: Point, b: Point) = sqrt((a.x - b.x).pow(2) + (a.y - b.y).pow(2))

    /** tl, tr, br, bl */
    private fun order(p: Array<Point>): Array<Point> {
        val tl = p.minByOrNull { it.x + it.y }!!
        val br = p.maxByOrNull { it.x + it.y }!!
        val tr = p.minByOrNull { it.y - it.x }!!
        val bl = p.maxByOrNull { it.y - it.x }!!
        return arrayOf(tl, tr, br, bl)
    }

    private fun polyArea(o: Array<Point>): Double {
        var a = 0.0
        for (i in 0 until 4) { val p = o[i]; val q = o[(i + 1) % 4]; a += p.x * q.y - q.x * p.y }
        return abs(a) / 2.0
    }
}
