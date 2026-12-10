package com.example.ui.camera

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.ui.motion.BouncyIconButton
import com.example.ui.motion.bounceClick
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** True se il frame è (quasi) tutto nero: succede quando la TextureView non ha ancora un'immagine valida. */
fun Bitmap.isMostlyBlank(): Boolean {
    if (isRecycled || width < 8 || height < 8) return true
    var bright = 0
    for (i in 0 until 64) {
        val x = (width * ((i % 8) + 0.5f) / 8f).toInt().coerceIn(0, width - 1)
        val y = (height * ((i / 8) + 0.5f) / 8f).toInt().coerceIn(0, height - 1)
        val p = getPixel(x, y)
        val l = ((p shr 16) and 255) + ((p shr 8) and 255) + (p and 255)
        if (l > 24) bright++
    }
    return bright < 3
}

/**
 * Frame della preview gia' ridotto dalla GPU (TextureView.getBitmap(w, h)): molto piu' leggero di
 * PreviewView.bitmap (screenshot a piena risoluzione + copia). Chiamare dal main thread.
 * Il chiamante deve riciclare il Bitmap quando ha finito.
 */
fun androidx.camera.view.PreviewView.grabSmallBitmap(maxSide: Int): Bitmap? {
    val tv = (0 until childCount).map { getChildAt(it) }
        .firstOrNull { it is android.view.TextureView } as? android.view.TextureView
    if (tv == null) return try { bitmap } catch (_: Throwable) { null }
    if (!tv.isAvailable || tv.width <= 0 || tv.height <= 0) return null
    val s = (maxSide.toFloat() / max(tv.width, tv.height)).coerceAtMost(1f)
    val w = (tv.width * s).roundToInt().coerceAtLeast(16)
    val h = (tv.height * s).roundToInt().coerceAtLeast(16)
    return try { tv.getBitmap(w, h) } catch (_: Throwable) { null }
}

data class DocumentQuad(
    val tl: Offset,
    val tr: Offset,
    val br: Offset,
    val bl: Offset,
    val confidence: Float
)

enum class DocumentFilter {
    CLEAN_BW,
    COLOR_SCAN,
    ORIGINAL
}

object DocumentQuadDetector {
    /**
     * Detects the dominant quadrilateral paper/document region on a frame bitmap
     * in normalized [0f..1f] coordinates. Runs fast (~5-10ms) on a downscaled buffer.
     */
    fun detectQuad(bitmap: Bitmap): DocumentQuad? {
        if (bitmap.isRecycled || bitmap.width < 32 || bitmap.height < 32) return null
        // OpenCV (contorni + quadrilatero): molto più affidabile. Se non è disponibile resta il vecchio metodo.
        if (CvDocScanner.isReady()) return CvDocScanner.detect(bitmap, 480)
        val targetMax = 140
        val scale = (targetMax.toFloat() / max(bitmap.width, bitmap.height)).coerceAtMost(1f)
        val w = (bitmap.width * scale).roundToInt().coerceAtLeast(24)
        val h = (bitmap.height * scale).roundToInt().coerceAtLeast(24)
        val small = Bitmap.createScaledBitmap(bitmap, w, h, true)
        val pixels = IntArray(w * h)
        small.getPixels(pixels, 0, w, 0, 0, w, h)
        if (small != bitmap) small.recycle()

        val luma = FloatArray(w * h)
        val sat = FloatArray(w * h)
        var sumL = 0f
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = ((c shr 16) and 0xFF).toFloat()
            val g = ((c shr 8) and 0xFF).toFloat()
            val b = (c and 0xFF).toFloat()
            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val l = 0.299f * r + 0.587f * g + 0.114f * b
            luma[i] = l
            sat[i] = if (maxC > 1f) (maxC - minC) / maxC else 0f
            sumL += l
        }
        val meanL = sumL / luma.size

        // Estimate border brightness (background around edges) to adaptively find paper
        var borderSum = 0f
        var borderCnt = 0
        for (x in 0 until w) {
            borderSum += luma[x] + luma[(h - 1) * w + x]
            borderCnt += 2
        }
        for (y in 1 until h - 1) {
            borderSum += luma[y * w] + luma[y * w + w - 1]
            borderCnt += 2
        }
        val borderL = borderSum / borderCnt.coerceAtLeast(1)

        // Threshold for paper-like bright & relatively low-saturation pixels
        val thresh = max(meanL + 10f, borderL + 22f).coerceIn(95f, 225f)
        val mask = BooleanArray(w * h)
        var fgCount = 0
        for (y in 2 until h - 2) {
            for (x in 2 until w - 2) {
                val idx = y * w + x
                val isPaper = luma[idx] >= thresh && sat[idx] < 0.45f
                if (isPaper) {
                    mask[idx] = true
                    fgCount++
                }
            }
        }

        val areaRatio = fgCount.toFloat() / (w * h).toFloat()
        if (areaRatio < 0.09f || areaRatio > 0.90f) {
            return null
        }

        // Morphological clean: keep pixels with at least 3 bright 4/8-neighbors to suppress noise
        val clean = BooleanArray(w * h)
        var cleanCount = 0
        var minSum = Float.MAX_VALUE
        var maxSum = -Float.MAX_VALUE
        var maxDiff = -Float.MAX_VALUE
        var minDiff = Float.MAX_VALUE

        var tlx = 0; var tly = 0
        var brx = w - 1; var bry = h - 1
        var trx = w - 1; var try_ = 0
        var blx = 0; var bly = h - 1

        for (y in 3 until h - 3) {
            for (x in 3 until w - 3) {
                val idx = y * w + x
                if (!mask[idx]) continue
                var neighbors = 0
                if (mask[idx - 1]) neighbors++
                if (mask[idx + 1]) neighbors++
                if (mask[idx - w]) neighbors++
                if (mask[idx + w]) neighbors++
                if (neighbors >= 2) {
                    clean[idx] = true
                    cleanCount++
                    val s = (x + y).toFloat()
                    val d = (x - y).toFloat()
                    if (s < minSum) { minSum = s; tlx = x; tly = y }
                    if (s > maxSum) { maxSum = s; brx = x; bry = y }
                    if (d > maxDiff) { maxDiff = d; trx = x; try_ = y }
                    if (d < minDiff) { minDiff = d; blx = x; bly = y }
                }
            }
        }

        val cleanRatio = cleanCount.toFloat() / (w * h).toFloat()
        if (cleanRatio < 0.08f) return null

        val tl = Offset(tlx.toFloat() / w, tly.toFloat() / h)
        val tr = Offset(trx.toFloat() / w, try_.toFloat() / h)
        val br = Offset(brx.toFloat() / w, bry.toFloat() / h)
        val bl = Offset(blx.toFloat() / w, bly.toFloat() / h)

        val topW = hypot(tr.x - tl.x, tr.y - tl.y)
        val botW = hypot(br.x - bl.x, br.y - bl.y)
        val leftH = hypot(bl.x - tl.x, bl.y - tl.y)
        val rightH = hypot(br.x - tr.x, br.y - tr.y)

        if (min(topW, botW) < 0.18f || min(leftH, rightH) < 0.18f) return null
        val quadArea = 0.5f * abs(
            (tl.x * tr.y - tr.x * tl.y) +
                (tr.x * br.y - br.x * tr.y) +
                (br.x * bl.y - bl.x * br.y) +
                (bl.x * tl.y - tl.x * bl.y)
        )
        if (quadArea < 0.10f || quadArea > 0.94f) return null

        val rectFillRatio = (cleanRatio / quadArea.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
        if (rectFillRatio < 0.42f) return null

        return DocumentQuad(
            tl = tl,
            tr = tr,
            br = br,
            bl = bl,
            confidence = rectFillRatio.coerceIn(0.45f, 0.98f)
        )
    }

    /**
     * Rileva il documento SULLA FOTO SCATTATA (non sulla preview): preview e foto hanno campo visivo
     * e ritaglio diversi, quindi il quad della preview applicato alla foto deformava e ruotava il risultato.
     * Le coordinate normalizzate restano valide anche dopo il ridimensionamento.
     */
    fun detectStillQuad(bitmap: Bitmap): DocumentQuad? {
        if (CvDocScanner.isReady()) {
            return CvDocScanner.detect(bitmap, 720)?.takeIf { isPlausibleQuad(it) }
        }
        val maxSide = 900f
        val s = min(1f, maxSide / max(bitmap.width, bitmap.height).toFloat())
        val small = if (s < 1f) {
            Bitmap.createScaledBitmap(bitmap, (bitmap.width * s).roundToInt(), (bitmap.height * s).roundToInt(), true)
        } else bitmap
        val q = try { detectQuad(small) } finally { if (small !== bitmap) small.recycle() }
        return q?.takeIf { isPlausibleQuad(it) }
    }

    /** Scarta quad degeneri: troppo piccoli, non convessi o con angoli fuori frame. */
    fun isPlausibleQuad(q: DocumentQuad): Boolean {
        val pts = listOf(q.tl, q.tr, q.br, q.bl)
        if (pts.any { it.x < -0.02f || it.x > 1.02f || it.y < -0.02f || it.y > 1.02f }) return false
        // area (formula dei lacci)
        var area = 0f
        for (i in 0 until 4) {
            val a = pts[i]; val b = pts[(i + 1) % 4]
            area += a.x * b.y - b.x * a.y
        }
        area = kotlin.math.abs(area) / 2f
        if (area < 0.12f) return false
        // convessità: tutti i prodotti vettoriali stesso segno
        var sign = 0
        for (i in 0 until 4) {
            val a = pts[i]; val b = pts[(i + 1) % 4]; val c = pts[(i + 2) % 4]
            val cross = (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
            val sg = if (cross > 0) 1 else -1
            if (sign == 0) sign = sg else if (sg != sign) return false
        }
        return true
    }

    /**
     * Warps and perspective-rectifies the captured high-resolution bitmap into a flat
     * rectangular document scan using Matrix.setPolyToPoly.
     */
    fun warpAndCrop(bitmap: Bitmap, previewQuad: DocumentQuad?): Bitmap {
        val quad = previewQuad ?: detectQuad(bitmap)
        if (quad != null) {
            CvDocScanner.warp(bitmap, quad)?.let { return it }   // prospettiva corretta con OpenCV
        }
        if (quad == null) {
            // Gentle centered document crop if background contrast was low
            val marginX = (bitmap.width * 0.06f).roundToInt()
            val marginY = (bitmap.height * 0.08f).roundToInt()
            val cw = (bitmap.width - 2 * marginX).coerceAtLeast(100)
            val ch = (bitmap.height - 2 * marginY).coerceAtLeast(100)
            return Bitmap.createBitmap(bitmap, marginX, marginY, cw, ch)
        }

        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val src = floatArrayOf(
            quad.tl.x * w, quad.tl.y * h,
            quad.tr.x * w, quad.tr.y * h,
            quad.br.x * w, quad.br.y * h,
            quad.bl.x * w, quad.bl.y * h
        )

        val topW = hypot(src[2] - src[0], src[3] - src[1])
        val botW = hypot(src[4] - src[6], src[5] - src[7])
        val leftH = hypot(src[6] - src[0], src[7] - src[1])
        val rightH = hypot(src[4] - src[2], src[5] - src[3])

        var outW = max(topW, botW).roundToInt().coerceAtLeast(300)
        var outH = max(leftH, rightH).roundToInt().coerceAtLeast(300)
        val maxSide = 2400
        if (max(outW, outH) > maxSide) {
            val s = maxSide.toFloat() / max(outW, outH)
            outW = (outW * s).roundToInt()
            outH = (outH * s).roundToInt()
        }

        val dst = floatArrayOf(
            0f, 0f,
            outW.toFloat(), 0f,
            outW.toFloat(), outH.toFloat(),
            0f, outH.toFloat()
        )

        val matrix = Matrix()
        val ok = matrix.setPolyToPoly(src, 0, dst, 0, 4)
        if (!ok) return bitmap

        val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bitmap, matrix, paint)
        return output
    }

    /**
     * Enhances a rectified document scan with crisp white paper balance and readable ink.
     */
    suspend fun applyFilter(src: Bitmap, filter: DocumentFilter): Bitmap = withContext(Dispatchers.Default) {
        if (filter == DocumentFilter.ORIGINAL) return@withContext src
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        // Compute 90th percentile brightness for paper white point calibration
        val hist = IntArray(256)
        val step = max(1, (w * h) / 20000)
        var sampleCount = 0
        var i = 0
        while (i < pixels.size) {
            val c = pixels[i]
            val l = ((((c shr 16) and 0xFF) * 77 + ((c shr 8) and 0xFF) * 150 + (c and 0xFF) * 29) shr 8)
            hist[l.coerceIn(0, 255)]++
            sampleCount++
            i += step
        }
        var acc = 0
        var whitePoint = 220f
        for (k in 0..255) {
            acc += hist[k]
            if (acc >= sampleCount * 0.85f) {
                whitePoint = k.toFloat().coerceIn(135f, 248f)
                break
            }
        }
        val blackPoint = (whitePoint * 0.28f).coerceIn(20f, 95f)

        val out = IntArray(w * h)
        if (filter == DocumentFilter.COLOR_SCAN) {
            val gain = 255f / whitePoint
            for (p in pixels.indices) {
                val c = pixels[p]
                var r = ((c shr 16) and 0xFF) * gain
                var g = ((c shr 8) and 0xFF) * gain
                var b = (c and 0xFF) * gain
                // Subtle S-curve contrast for crisp ink on bright paper
                r = (((r / 255f) - 0.5f) * 1.24f + 0.52f) * 255f
                g = (((g / 255f) - 0.5f) * 1.24f + 0.52f) * 255f
                b = (((b / 255f) - 0.5f) * 1.24f + 0.52f) * 255f
                val ri = r.roundToInt().coerceIn(0, 255)
                val gi = g.roundToInt().coerceIn(0, 255)
                val bi = b.roundToInt().coerceIn(0, 255)
                out[p] = (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
            }
        } else {
            // CLEAN_BW: high-clarity monochrome document scan with smooth anti-aliased text edges
            val span = (whitePoint * 0.86f - blackPoint).coerceAtLeast(35f)
            for (p in pixels.indices) {
                val c = pixels[p]
                val l = ((((c shr 16) and 0xFF) * 77 + ((c shr 8) and 0xFF) * 150 + (c and 0xFF) * 29) shr 8).toFloat()
                val t = ((l - blackPoint) / span).coerceIn(0f, 1f)
                // Smoothstep tone curve pushes background to pure white and text to deep black
                val curved = t * t * (3f - 2f * t)
                val v = (curved * 255f).roundToInt().coerceIn(0, 255)
                out[p] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
            }
        }

        val res = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        res.setPixels(out, 0, w, 0, 0, w, h)
        res
    }

    fun rotate90(src: Bitmap): Bitmap {
        val m = Matrix().apply { postRotate(90f) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    suspend fun savePdfToDocuments(
        context: Context,
        pages: List<Bitmap>,
        filter: DocumentFilter
    ): Uri? = withContext(Dispatchers.IO) {
        if (pages.isEmpty()) return@withContext null
        val pdf = PdfDocument()
        try {
            pages.forEachIndexed { idx, rawPage ->
                val filtered = applyFilter(rawPage, filter)
                // Standard A4-like proportion at 150 DPI max width 1240
                val pageW = filtered.width.coerceIn(400, 1400)
                val pageH = ((filtered.height.toFloat() / filtered.width.coerceAtLeast(1)) * pageW).roundToInt().coerceAtLeast(400)
                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
                val page = pdf.startPage(pageInfo)
                val scaled = if (filtered.width != pageW || filtered.height != pageH) {
                    Bitmap.createScaledBitmap(filtered, pageW, pageH, true)
                } else {
                    filtered
                }
                page.canvas.drawBitmap(scaled, 0f, 0f, null)
                pdf.finishPage(page)
                if (scaled != filtered && scaled != rawPage) scaled.recycle()
                if (filtered != rawPage) filtered.recycle()
            }

            val filename = "CAMERA_XP_DOC_${System.currentTimeMillis()}.pdf"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOCUMENTS + "/CAMERA_XP")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val uri = resolver.insert(collection, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        pdf.writeTo(out)
                    }
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    return@withContext uri
                }
            }

            val docsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            val camDir = File(docsDir, "CAMERA_XP").apply { if (!exists()) mkdirs() }
            val outFile = File(camDir, filename)
            FileOutputStream(outFile).use { pdf.writeTo(it) }
            MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf("application/pdf"), null)
            Uri.fromFile(outFile)
        } catch (e: Throwable) {
            Log.e("DocumentScanMode", "Failed to save PDF", e)
            null
        } finally {
            pdf.close()
        }
    }

    suspend fun sharePdf(
        context: Context,
        pages: List<Bitmap>,
        filter: DocumentFilter,
        chooserTitle: String
    ) = withContext(Dispatchers.IO) {
        if (pages.isEmpty()) return@withContext
        val pdf = PdfDocument()
        try {
            pages.forEachIndexed { idx, rawPage ->
                val filtered = applyFilter(rawPage, filter)
                val pageW = filtered.width.coerceIn(400, 1400)
                val pageH = ((filtered.height.toFloat() / filtered.width.coerceAtLeast(1)) * pageW).roundToInt().coerceAtLeast(400)
                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
                val page = pdf.startPage(pageInfo)
                val scaled = if (filtered.width != pageW || filtered.height != pageH) {
                    Bitmap.createScaledBitmap(filtered, pageW, pageH, true)
                } else filtered
                page.canvas.drawBitmap(scaled, 0f, 0f, null)
                pdf.finishPage(page)
                if (scaled != filtered && scaled != rawPage) scaled.recycle()
                if (filtered != rawPage) filtered.recycle()
            }
            val dir = File(context.cacheDir, "images").apply { mkdirs() }
            val pdfFile = File(dir, "CAMERA_XP_DOC_${System.currentTimeMillis()}.pdf")
            FileOutputStream(pdfFile).use { pdf.writeTo(it) }
            val contentUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
            withContext(Dispatchers.Main) {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, chooserTitle))
            }
        } catch (e: Throwable) {
            Log.e("DocumentScanMode", "Failed sharing PDF", e)
        } finally {
            pdf.close()
        }
    }
}

@Composable
fun DocumentScannerOverlay(
    quad: DocumentQuad?,
    pageCount: Int,
    accentColor: Color,
    visualStyleEffect: String,
    hazeState: HazeState?,
    trans: (String, String, String, String, String, String) -> String,
    onOpenReview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val detected = quad != null
    val alpha by animateFloatAsState(
        targetValue = if (detected) 1f else 0.55f,
        animationSpec = tween(220),
        label = "doc_quad_alpha"
    )

    // Animate corners smoothly so HUD doesn't jitter frame-to-frame
    val tlX by animateFloatAsState(quad?.tl?.x ?: 0.14f, tween(160), label = "tlX")
    val tlY by animateFloatAsState(quad?.tl?.y ?: 0.18f, tween(160), label = "tlY")
    val trX by animateFloatAsState(quad?.tr?.x ?: 0.86f, tween(160), label = "trX")
    val trY by animateFloatAsState(quad?.tr?.y ?: 0.18f, tween(160), label = "trY")
    val brX by animateFloatAsState(quad?.br?.x ?: 0.86f, tween(160), label = "brX")
    val brY by animateFloatAsState(quad?.br?.y ?: 0.78f, tween(160), label = "brY")
    val blX by animateFloatAsState(quad?.bl?.x ?: 0.14f, tween(160), label = "blX")
    val blY by animateFloatAsState(quad?.bl?.y ?: 0.78f, tween(160), label = "blY")

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pTl = Offset(tlX * size.width, tlY * size.height)
            val pTr = Offset(trX * size.width, trY * size.height)
            val pBr = Offset(brX * size.width, brY * size.height)
            val pBl = Offset(blX * size.width, blY * size.height)

            val frameColor = if (detected) Color(0xFF34D399) else accentColor
            val path = Path().apply {
                moveTo(pTl.x, pTl.y)
                lineTo(pTr.x, pTr.y)
                lineTo(pBr.x, pBr.y)
                lineTo(pBl.x, pBl.y)
                close()
            }

            if (detected) {
                drawPath(
                    path = path,
                    color = frameColor.copy(alpha = 0.14f * alpha)
                )
            }
            drawPath(
                path = path,
                color = frameColor.copy(alpha = (if (detected) 0.92f else 0.45f) * alpha),
                style = Stroke(
                    width = if (detected) 2.5.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Corner dots / anchors
            val r = if (detected) 6.dp.toPx() else 4.dp.toPx()
            listOf(pTl, pTr, pBr, pBl).forEach { corner ->
                drawCircle(color = frameColor.copy(alpha = alpha), radius = r, center = corner)
                drawCircle(color = Color.White, radius = r * 0.45f, center = corner)
            }
        }

        // Status pill & multi-page review trigger
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 290.dp)
        ) {
            val pillShape = RoundedCornerShape(50)
            val pillMod = if (visualStyleEffect == "liquid_glass") {
                Modifier.liquidGlass(shape = pillShape, hazeState = hazeState)
            } else {
                Modifier
                    .clip(pillShape)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), pillShape)
            }
            Row(
                modifier = pillMod.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(if (detected) Color(0xFF34D399) else accentColor, CircleShape)
                )
                Text(
                    text = if (detected) {
                        trans(
                            "Document locked — Tap shutter",
                            "Documento agganciato — Tocca scatta",
                            "Document détecté — Appuyez",
                            "Dokument erkannt — Auslösen",
                            "Documento detectado — Toca disparar",
                            "Документ найден — Нажмите спуск"
                        )
                    } else {
                        trans(
                            "Point camera at a document",
                            "Inquadra un documento",
                            "Cadrez un document",
                            "Dokument einrahmen",
                            "Enfoca un documento",
                            "Наведите камеру на документ"
                        )
                    },
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (pageCount > 0) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accentColor.copy(alpha = 0.9f))
                        .bounceClick { onOpenReview() }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$pageCount " + trans(
                            "pages • Review / PDF",
                            "pagine • Rivedi / PDF",
                            "pages • Voir / PDF",
                            "Seiten • Vorschau / PDF",
                            "páginas • Revisar / PDF",
                            "стр. • Обзор / PDF"
                        ),
                        color = Color.Black,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun DocumentReviewDialog(
    pages: List<Bitmap>,
    accentColor: Color,
    hazeState: HazeState?,
    trans: (String, String, String, String, String, String) -> String,
    onUpdatePages: (List<Bitmap>) -> Unit,
    onAddPage: () -> Unit,
    onSaveJpg: (Bitmap) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var currentIndex by remember(pages.size) { mutableIntStateOf((pages.size - 1).coerceAtLeast(0)) }
    var filter by remember { mutableStateOf(DocumentFilter.CLEAN_BW) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isProcessing by remember { mutableStateOf(false) }

    val activeRaw = pages.getOrNull(currentIndex)
    LaunchedEffect(activeRaw, filter, currentIndex) {
        if (activeRaw != null) {
            isProcessing = true
            previewBitmap = DocumentQuadDetector.applyFilter(activeRaw, filter)
            isProcessing = false
        } else {
            previewBitmap = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0B0E))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BouncyIconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlassCircleButton(hazeState = hazeState)
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = trans("Close", "Chiudi", "Fermer", "Schließen", "Cerrar", "Закрыть"),
                        tint = Color.White
                    )
                }

                Text(
                    text = trans("Document Scan", "Scansione Documento", "Scan Document", "Dokument-Scan", "Escaneo Documento", "Скан документа") +
                        if (pages.isNotEmpty()) " (${currentIndex + 1}/${pages.size})" else "",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                BouncyIconButton(
                    onClick = {
                        if (pages.size <= 1) {
                            onUpdatePages(emptyList())
                            onClose()
                        } else {
                            val updated = pages.toMutableList().also { it.removeAt(currentIndex) }
                            currentIndex = currentIndex.coerceAtMost(updated.lastIndex)
                            onUpdatePages(updated)
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlassCircleButton(hazeState = hazeState)
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = trans("Delete page", "Elimina pagina", "Supprimer", "Seite löschen", "Eliminar página", "Удалить стр."),
                        tint = Color(0xFFFF6B6B)
                    )
                }
            }

            // Document preview viewport
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF14151B))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                val bmp = previewBitmap ?: activeRaw
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = trans("Scanned document page", "Pagina scansionata", "Page numérisée", "Gescannte Seite", "Página escaneada", "Скан страницы"),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                    )
                }
                if (isProcessing) {
                    CircularProgressIndicator(color = accentColor, modifier = Modifier.size(36.dp))
                }

                if (pages.size > 1) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BouncyIconButton(
                            enabled = currentIndex > 0,
                            onClick = { if (currentIndex > 0) currentIndex-- },
                            modifier = Modifier
                                .size(48.dp)
                                .liquidGlassCircleButton(hazeState = hazeState)
                        ) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Prev", tint = Color.White)
                        }
                        BouncyIconButton(
                            enabled = currentIndex < pages.lastIndex,
                            onClick = { if (currentIndex < pages.lastIndex) currentIndex++ },
                            modifier = Modifier
                                .size(48.dp)
                                .liquidGlassCircleButton(hazeState = hazeState)
                        ) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next", tint = Color.White)
                        }
                    }
                }
            }

            // Filter selector pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                val options = listOf(
                    DocumentFilter.CLEAN_BW to trans("B/W Crisp", "B/N Nitido", "N&B Net", "S/W Klar", "B/N Nítido", "Ч/Б Чёткий"),
                    DocumentFilter.COLOR_SCAN to trans("Color", "Colore", "Couleur", "Farbe", "Color", "Цвет"),
                    DocumentFilter.ORIGINAL to trans("Original", "Originale", "Original", "Original", "Original", "Оригинал")
                )
                options.forEach { (f, label) ->
                    val selected = filter == f
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) accentColor else Color.White.copy(alpha = 0.1f))
                            .bounceClick { filter = f }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color.Black else Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Action bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(24.dp), hazeState = hazeState)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DocActionItem(
                    icon = Icons.Default.RotateRight,
                    label = trans("Rotate", "Ruota", "Pivoter", "Drehen", "Rotar", "Повернуть"),
                    onClick = {
                        if (activeRaw != null) {
                            val rotated = DocumentQuadDetector.rotate90(activeRaw)
                            val updated = pages.toMutableList().also { it[currentIndex] = rotated }
                            onUpdatePages(updated)
                        }
                    }
                )
                DocActionItem(
                    icon = Icons.Default.AddAPhoto,
                    label = trans("+ Page", "+ Pagina", "+ Page", "+ Seite", "+ Página", "+ Стр."),
                    onClick = onAddPage
                )
                DocActionItem(
                    icon = Icons.Default.Image,
                    label = trans("Save JPG", "Salva JPG", "Sauv. JPG", "JPG Speich.", "Guardar JPG", "Сохр. JPG"),
                    onClick = {
                        val toSave = previewBitmap ?: activeRaw
                        if (toSave != null) {
                            onSaveJpg(toSave)
                            Toast.makeText(
                                context,
                                trans("Saved in Pictures/CAMERA_XP", "Salvato in Pictures/CAMERA_XP", "Enregistré", "Gespeichert", "Guardado", "Сохранено"),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )
                DocActionItem(
                    icon = Icons.Default.PictureAsPdf,
                    label = trans("Save PDF", "Salva PDF", "Sauv. PDF", "PDF Speich.", "Guardar PDF", "Сохр. PDF"),
                    tint = accentColor,
                    onClick = {
                        scope.launch {
                            isProcessing = true
                            val uri = DocumentQuadDetector.savePdfToDocuments(context, pages, filter)
                            isProcessing = false
                            val msg = if (uri != null) {
                                trans("PDF saved in Documents/CAMERA_XP", "PDF salvato in Documents/CAMERA_XP", "PDF enregistré dans Documents/CAMERA_XP", "PDF gespeichert", "PDF guardado en Documents/CAMERA_XP", "PDF сохранён")
                            } else {
                                trans("PDF error", "Errore PDF", "Erreur PDF", "PDF-Fehler", "Error PDF", "Ошибка PDF")
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    }
                )
                DocActionItem(
                    icon = Icons.Default.Share,
                    label = trans("Share", "Condividi", "Partager", "Teilen", "Compartir", "Поделиться"),
                    onClick = {
                        scope.launch {
                            isProcessing = true
                            DocumentQuadDetector.sharePdf(
                                context,
                                pages,
                                filter,
                                trans("Share PDF", "Condividi PDF", "Partager PDF", "PDF teilen", "Compartir PDF", "Поделиться PDF")
                            )
                            isProcessing = false
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun DocActionItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .bounceClick { onClick() }
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .semantics { contentDescription = label }
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.height(3.dp))
        Text(text = label, color = tint, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
    }
}
