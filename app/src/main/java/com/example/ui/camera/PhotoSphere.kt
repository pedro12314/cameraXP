package com.example.ui.camera

// =============================================================================
//  PHOTO SPHERE (stile Google Pixel)
//  - 35 punti guida su tutta la sfera (zenit, alto, orizzonte, basso, nadir)
//  - scatto automatico quando il cerchio centrale è sul punto e il telefono è fermo
//  - ricucitura equirettangolare (inverse mapping con la rotazione reale del sensore)
//  - JPEG salvato con metadati XMP GPano => Google Foto lo apre come foto 360°
//  - viewer sferico OpenGL (trascina, pizzica per zoom, giroscopio opzionale)
//
//  Nessuna dipendenza nuova: usa solo SDK Android + Compose già nel progetto.
// =============================================================================

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.motion.BouncyIconButton
import com.example.ui.motion.bounceClick
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

// ─────────────────────────────────────────────────────────────────────────────
//  1. GEOMETRIA / PUNTI GUIDA
// ─────────────────────────────────────────────────────────────────────────────

data class SphereTarget(val id: Int, val yawDeg: Float, val pitchDeg: Float)

object SphereLayout {
    // (pitch in gradi, numero di scatti su quella fila) – 35 scatti totali
    private val rows = listOf(70f to 4, 35f to 8, 0f to 11, -35f to 8, -70f to 4)

    val targets: List<SphereTarget> = buildList {
        var id = 0
        rows.forEachIndexed { r, (pitch, n) ->
            val step = 360f / n
            val offset = if (r % 2 == 1) step / 2f else 0f // file sfalsate = più sovrapposizione
            for (i in 0 until n) add(SphereTarget(id++, sphereNormDeg(i * step + offset), pitch))
        }
    }
}

fun sphereNormDeg(deg: Float): Float {
    var d = deg % 360f
    if (d < 0f) d += 360f
    return d
}

/** Direzione nel mondo (X=Est, Y=Nord, Z=Su) di un punto guida. */
fun sphereTargetDir(t: SphereTarget, headingDeg: Float): FloatArray {
    val y = Math.toRadians((t.yawDeg + headingDeg).toDouble())
    val p = Math.toRadians(t.pitchDeg.toDouble())
    return floatArrayOf(
        (cos(p) * sin(y)).toFloat(),
        (cos(p) * cos(y)).toFloat(),
        sin(p).toFloat()
    )
}

/** Dove punta la fotocamera posteriore (telefono in verticale). R = matrice dispositivo→mondo. */
fun sphereCameraForward(r: FloatArray) = floatArrayOf(-r[2], -r[5], -r[8])

fun sphereAngleDeg(a: FloatArray, b: FloatArray): Float {
    val dot = (a[0] * b[0] + a[1] * b[1] + a[2] * b[2]).coerceIn(-1f, 1f)
    return Math.toDegrees(acos(dot).toDouble()).toFloat()
}

private val IDENTITY = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)

// ─────────────────────────────────────────────────────────────────────────────
//  2. SENSORE DI ORIENTAMENTO (matrice di rotazione completa)
// ─────────────────────────────────────────────────────────────────────────────

class SphereOrientationTracker(
    context: Context,
    private val onRotation: (FloatArray) -> Unit
) : SensorEventListener {
    private val sm = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val sensor: Sensor? =
        sm?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val m = FloatArray(9)

    val isAvailable: Boolean get() = sensor != null

    fun start() {
        sensor?.let { sm?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    fun stop() {
        sm?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val e = event ?: return
        val v = if (e.values.size > 4) e.values.copyOf(4) else e.values
        SensorManager.getRotationMatrixFromVector(m, v)
        onRotation(m.copyOf())
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}

// ─────────────────────────────────────────────────────────────────────────────
//  3. STATO
// ─────────────────────────────────────────────────────────────────────────────

class SphereFrame(
    val targetId: Int,
    val w: Int,
    val h: Int,
    val pixels: IntArray,
    val rot: FloatArray // matrice 3x3 dispositivo→mondo al momento dello scatto
)

@Stable
class PhotoSphereController {
    var isCapturing by mutableStateOf(false)
    var isStitching by mutableStateOf(false)
    var finishRequested by mutableStateOf(false)
    var showViewer by mutableStateOf(false)
    var rot by mutableStateOf(IDENTITY)
    var headingDeg by mutableFloatStateOf(0f)
    var result by mutableStateOf<Bitmap?>(null)
    var savedUri by mutableStateOf<Uri?>(null)
    val frames = mutableStateListOf<SphereFrame>()

    var busy = false
    var angularSpeedDegS = 0f
    private var lastFwd: FloatArray? = null
    private var lastNs = 0L

    fun onRotation(r: FloatArray) {
        val f = sphereCameraForward(r)
        val now = System.nanoTime()
        val prev = lastFwd
        if (prev != null) {
            val dt = (now - lastNs) / 1e9f
            if (dt > 0.001f) {
                val inst = sphereAngleDeg(prev, f) / dt
                angularSpeedDegS = angularSpeedDegS * 0.7f + inst * 0.3f
            }
        }
        lastFwd = f
        lastNs = now
        rot = r
    }

    /** Tocco sul pulsante di scatto: inizia la sfera dalla direzione attuale. */
    fun start() {
        frames.clear()
        val f = sphereCameraForward(rot)
        headingDeg = Math.toDegrees(atan2(f[0].toDouble(), f[1].toDouble())).toFloat()
        finishRequested = false
        isCapturing = true
    }

    fun cancel() {
        isCapturing = false
        finishRequested = false
        frames.clear()
    }

    /** Tocco su "Fine": cuce quello che c'è (minimo 8 scatti). */
    fun requestFinish() {
        finishRequested = true
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  4. RICUCITURA EQUIRETTANGOLARE
// ─────────────────────────────────────────────────────────────────────────────

object SphereStitcher {

    /** Riduce il frame della preview e lo converte in pixel (veloce e leggero in memoria). */
    fun prepareFrame(raw: Bitmap, rot: FloatArray, targetId: Int, targetW: Int = 720): SphereFrame {
        val scale = targetW.toFloat() / raw.width
        val h = (raw.height * scale).roundToInt().coerceAtLeast(64)
        val scaled = if (raw.width == targetW) raw else Bitmap.createScaledBitmap(raw, targetW, h, true)
        val px = IntArray(scaled.width * scaled.height)
        scaled.getPixels(px, 0, scaled.width, 0, 0, scaled.width, scaled.height)
        val w = scaled.width
        val hh = scaled.height
        if (scaled !== raw) scaled.recycle()
        return SphereFrame(targetId, w, hh, px, rot)
    }

    /**
     * Costruisce la panoramica equirettangolare (outW x outW/2).
     * Per ogni pixel di uscita calcola il raggio 3D, lo porta nel sistema di ogni foto con la
     * rotazione del sensore e campiona con interpolazione bilineare. Le zone sovrapposte sono
     * fuse con pesi che calano verso i bordi + compensazione dell'esposizione.
     */
    suspend fun stitch(
        frames: List<SphereFrame>,
        fovWidthDeg: Float,
        fovHeightDeg: Float,
        headingDeg: Float,
        outW: Int = 4096
    ): Bitmap? = withContext(Dispatchers.Default) {
        if (frames.size < 3) return@withContext null
        val outH = outW / 2
        val n = frames.size

        val tx = tan(Math.toRadians(fovWidthDeg / 2.0)).toFloat()
        val ty = tan(Math.toRadians(fovHeightDeg / 2.0)).toFloat()
        val cosLimit = cos(atan(sqrt((tx * tx + ty * ty).toDouble()))).toFloat() * 0.98f

        val rots = Array(n) { frames[it].rot }
        val fwdX = FloatArray(n) { -rots[it][2] }
        val fwdY = FloatArray(n) { -rots[it][5] }
        val fwdZ = FloatArray(n) { -rots[it][8] }

        // Compensazione esposizione: porta la luminosità media di ogni scatto verso la media globale
        val means = FloatArray(n) { i ->
            val p = frames[i].pixels
            var sum = 0.0
            var cnt = 0
            val step = max(1, p.size / 5000)
            var k = 0
            while (k < p.size) {
                val c = p[k]
                sum += 0.299 * ((c shr 16) and 0xFF) + 0.587 * ((c shr 8) and 0xFF) + 0.114 * (c and 0xFF)
                cnt++
                k += step
            }
            (sum / max(1, cnt)).toFloat().coerceAtLeast(20f)
        }
        val globalMean = means.average().toFloat()
        val gains = FloatArray(n) { (globalMean / means[it]).coerceIn(0.8f, 1.25f) }

        val headingRad = Math.toRadians(headingDeg.toDouble())
        val sinLon = FloatArray(outW)
        val cosLon = FloatArray(outW)
        for (x in 0 until outW) {
            val lon = ((x + 0.5) / outW - 0.5) * 2.0 * PI // il centro della panoramica = direzione di partenza
            sinLon[x] = sin(lon + headingRad).toFloat()
            cosLon[x] = cos(lon + headingRad).toFloat()
        }
        val sinLat = FloatArray(outH)
        val cosLat = FloatArray(outH)
        for (y in 0 until outH) {
            val lat = (0.5 - (y + 0.5) / outH) * PI
            sinLat[y] = sin(lat).toFloat()
            cosLat[y] = cos(lat).toFloat()
        }

        val out = IntArray(outW * outH)
        val holeColor = 0xFF111318.toInt()
        val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 8)

        coroutineScope {
            (0 until threads).map { t ->
                async(Dispatchers.Default) {
                    var y = t
                    while (y < outH) {
                        val cl = cosLat[y]
                        val sl = sinLat[y]
                        val rowOff = y * outW
                        for (x in 0 until outW) {
                            val rx = cl * sinLon[x]
                            val ry = cl * cosLon[x]
                            val rz = sl
                            var aR = 0f
                            var aG = 0f
                            var aB = 0f
                            var aW = 0f
                            for (i in 0 until n) {
                                if (rx * fwdX[i] + ry * fwdY[i] + rz * fwdZ[i] < cosLimit) continue
                                val r = rots[i]
                                val dz = r[2] * rx + r[5] * ry + r[8] * rz
                                val f = -dz
                                if (f <= 0.02f) continue
                                val dx = r[0] * rx + r[3] * ry + r[6] * rz
                                val dy = r[1] * rx + r[4] * ry + r[7] * rz
                                val sx = dx / f / tx
                                val sy = dy / f / ty
                                if (abs(sx) >= 0.999f || abs(sy) >= 0.999f) continue
                                val fr = frames[i]
                                val u = (sx * 0.5f + 0.5f) * (fr.w - 1)
                                val v = (0.5f - sy * 0.5f) * (fr.h - 1)
                                val x0 = u.toInt()
                                val y0 = v.toInt()
                                val ax = u - x0
                                val ay = v - y0
                                val px = fr.pixels
                                val i00 = y0 * fr.w + x0
                                val p00 = px[i00]
                                val p10 = px[i00 + 1]
                                val p01 = px[i00 + fr.w]
                                val p11 = px[i00 + fr.w + 1]
                                val w00 = (1 - ax) * (1 - ay)
                                val w10 = ax * (1 - ay)
                                val w01 = (1 - ax) * ay
                                val w11 = ax * ay
                                val cr = ((p00 shr 16) and 0xFF) * w00 + ((p10 shr 16) and 0xFF) * w10 +
                                    ((p01 shr 16) and 0xFF) * w01 + ((p11 shr 16) and 0xFF) * w11
                                val cg = ((p00 shr 8) and 0xFF) * w00 + ((p10 shr 8) and 0xFF) * w10 +
                                    ((p01 shr 8) and 0xFF) * w01 + ((p11 shr 8) and 0xFF) * w11
                                val cb = (p00 and 0xFF) * w00 + (p10 and 0xFF) * w10 +
                                    (p01 and 0xFF) * w01 + (p11 and 0xFF) * w11
                                // peso: massimo al centro dello scatto, ~0 ai bordi (cubico = meno ghosting)
                                val e = (1f - abs(sx)) * (1f - abs(sy))
                                val wgt = e * e * e + 1e-5f
                                val g = gains[i]
                                aR += cr * g * wgt
                                aG += cg * g * wgt
                                aB += cb * g * wgt
                                aW += wgt
                            }
                            out[rowOff + x] = if (aW > 1e-4f) {
                                val rr = (aR / aW).roundToInt().coerceIn(0, 255)
                                val gg = (aG / aW).roundToInt().coerceIn(0, 255)
                                val bb = (aB / aW).roundToInt().coerceIn(0, 255)
                                (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
                            } else holeColor
                        }
                        y += threads
                    }
                }
            }.awaitAll()
        }

        val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        bmp.setPixels(out, 0, outW, 0, 0, outW, outH)
        bmp
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  5. SALVATAGGIO CON METADATI GPano (Google Foto lo riconosce come foto 360°)
// ─────────────────────────────────────────────────────────────────────────────

fun encodeSphereJpeg(bmp: Bitmap, quality: Int = 92): ByteArray {
    val bos = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.JPEG, quality, bos)
    val jpeg = bos.toByteArray()

    val w = bmp.width
    val h = bmp.height
    val xmp = """<?xpacket begin="${'\uFEFF'}" id="W5M0MpCehiHzreSzNTczkc9d"?>
<x:xmpmeta xmlns:x="adobe:ns:meta/"><rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#"><rdf:Description rdf:about="" xmlns:GPano="http://ns.google.com/photos/1.0/panorama/"><GPano:UsePanoramaViewer>True</GPano:UsePanoramaViewer><GPano:ProjectionType>equirectangular</GPano:ProjectionType><GPano:FullPanoWidthPixels>$w</GPano:FullPanoWidthPixels><GPano:FullPanoHeightPixels>$h</GPano:FullPanoHeightPixels><GPano:CroppedAreaImageWidthPixels>$w</GPano:CroppedAreaImageWidthPixels><GPano:CroppedAreaImageHeightPixels>$h</GPano:CroppedAreaImageHeightPixels><GPano:CroppedAreaLeftPixels>0</GPano:CroppedAreaLeftPixels><GPano:CroppedAreaTopPixels>0</GPano:CroppedAreaTopPixels><GPano:PoseHeadingDegrees>0.0</GPano:PoseHeadingDegrees></rdf:Description></rdf:RDF></x:xmpmeta>
<?xpacket end="w"?>"""

    val header = "http://ns.adobe.com/xap/1.0/\u0000".toByteArray(Charsets.US_ASCII)
    val payload = xmp.toByteArray(Charsets.UTF_8)
    val segLen = 2 + header.size + payload.size
    if (segLen > 65535 || jpeg.size < 4) return jpeg

    val out = ByteArrayOutputStream(jpeg.size + segLen + 4)
    out.write(0xFF); out.write(0xD8)                       // SOI
    out.write(0xFF); out.write(0xE1)                       // APP1
    out.write((segLen shr 8) and 0xFF); out.write(segLen and 0xFF)
    out.write(header)
    out.write(payload)
    out.write(jpeg, 2, jpeg.size - 2)                      // resto del JPEG dopo SOI
    return out.toByteArray()
}

suspend fun saveSphereToGallery(context: Context, bitmap: Bitmap): Uri? = withContext(Dispatchers.IO) {
    try {
        val bytes = encodeSphereJpeg(bitmap)
        val name = "CAMERA_XP_SPHERE_${System.currentTimeMillis()}.jpg"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/CAMERA_XP")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri != null) {
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            return@withContext uri
        }
        // fallback vecchi dispositivi
        val dir = java.io.File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "CAMERA_XP"
        ).apply { mkdirs() }
        val f = java.io.File(dir, name)
        f.writeBytes(bytes)
        android.media.MediaScannerConnection.scanFile(context, arrayOf(f.absolutePath), arrayOf("image/jpeg"), null)
        Uri.fromFile(f)
    } catch (t: Throwable) {
        Log.e("PhotoSphere", "Errore salvataggio sfera", t)
        null
    }
}

fun sharePhotoSphere(context: Context, uri: Uri) {
    try {
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(i, "Condividi foto 360°"))
    } catch (t: Throwable) {
        Toast.makeText(context, "Errore durante la condivisione", Toast.LENGTH_SHORT).show()
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  6. LOGICA: sensori + scatto automatico + cucitura (da chiamare in CameraScreen)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun PhotoSphereEffects(
    controller: PhotoSphereController,
    enabled: Boolean,
    fovWidthDeg: Float,          // es. sceneFraming.fovWidthDeg1x
    fovHeightDeg: Float,         // es. sceneFraming.fovHeightDeg1x
    grabPreviewBitmap: () -> Bitmap?,
    onHaptic: () -> Unit,
    onResult: (Bitmap) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestHaptic by rememberUpdatedState(onHaptic)
    val latestOnResult by rememberUpdatedState(onResult)
    val latestFovW by rememberUpdatedState(fovWidthDeg)
    val latestFovH by rememberUpdatedState(fovHeightDeg)

    // Sensore attivo solo in modalità 360
    DisposableEffect(enabled) {
        if (!enabled) {
            controller.cancel()
            onDispose { }
        } else {
            val tracker = SphereOrientationTracker(context) { controller.onRotation(it) }
            tracker.start()
            onDispose { tracker.stop() }
        }
    }

    // Scatto automatico: cerchio sul punto + telefono fermo
    LaunchedEffect(controller.rot) {
        if (!enabled || !controller.isCapturing || controller.isStitching || controller.busy) return@LaunchedEffect
        if (controller.angularSpeedDegS > 14f) return@LaunchedEffect

        val rotNow = controller.rot
        val fwd = sphereCameraForward(rotNow)
        val taken = controller.frames.map { it.targetId }.toSet()
        var best: SphereTarget? = null
        var bestAngle = 999f
        for (t in SphereLayout.targets) {
            if (t.id in taken) continue
            val a = sphereAngleDeg(fwd, sphereTargetDir(t, controller.headingDeg))
            if (a < bestAngle) { bestAngle = a; best = t }
        }
        val target = best ?: return@LaunchedEffect
        if (bestAngle > 4.5f) return@LaunchedEffect

        controller.busy = true
        val raw = try { grabPreviewBitmap() } catch (_: Throwable) { null }
        if (raw == null) { controller.busy = false; return@LaunchedEffect }

        scope.launch {
            try {
                val frame = withContext(Dispatchers.Default) {
                    SphereStitcher.prepareFrame(raw, rotNow, target.id)
                }
                if (controller.isCapturing) {
                    controller.frames.add(frame)
                    latestHaptic()
                    if (controller.frames.size >= SphereLayout.targets.size) controller.finishRequested = true
                }
            } finally {
                controller.busy = false
            }
        }
    }

    // Fine scatti → cucitura → salvataggio → viewer
    // IMPORTANTE: il lavoro gira in `scope.launch`, NON dentro il LaunchedEffect. Se girasse qui, appena
    // finishRequested torna a false (cambia la chiave) Compose annullerebbe la cucitura a metà e il
    // caricamento resterebbe bloccato per sempre.
    LaunchedEffect(controller.finishRequested) {
        if (!controller.finishRequested) return@LaunchedEffect
        controller.finishRequested = false
        scope.launch {
            try {
                while (controller.busy) delay(20)
                val snapshot = controller.frames.toList()
                if (snapshot.size < 8) {
                    controller.cancel()
                    Toast.makeText(context, "Servono almeno 8 scatti", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                controller.isCapturing = false
                controller.isStitching = true
                val bmp = SphereStitcher.stitch(snapshot, latestFovW, latestFovH, controller.headingDeg)
                controller.frames.clear()
                if (bmp != null) {
                    controller.result = bmp
                    controller.savedUri = saveSphereToGallery(context, bmp)
                    controller.showViewer = true
                    latestOnResult(bmp)
                }
            } catch (t: Throwable) {
                Log.e("PhotoSphere", "Errore durante la cucitura", t)
                controller.frames.clear()
                Toast.makeText(context, "Errore creazione sfera 360°", Toast.LENGTH_SHORT).show()
            } finally {
                controller.isStitching = false
                controller.isCapturing = false
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  7. OVERLAY SUL MIRINO (punti guida + riquadri già scattati)
// ─────────────────────────────────────────────────────────────────────────────

private fun projectWorld(r: FloatArray, w: FloatArray, cx: Float, cy: Float, k: Float): Offset? {
    // dispositivo = R^T * mondo ; camera: destra = x, su = y, avanti = -z
    val dx = r[0] * w[0] + r[3] * w[1] + r[6] * w[2]
    val dy = r[1] * w[0] + r[4] * w[1] + r[7] * w[2]
    val dz = r[2] * w[0] + r[5] * w[1] + r[8] * w[2]
    val f = -dz
    if (f < 0.05f) return null
    return Offset(cx + k * dx / f, cy - k * dy / f)
}

@Composable
fun PhotoSphereOverlay(
    controller: PhotoSphereController,
    fovWidthDeg: Float,
    fovHeightDeg: Float,
    accentColor: Color,
    trans: (String, String, String, String, String, String) -> String,
    onOpenViewer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rot = controller.rot
    val frames = controller.frames.toList()
    val taken = frames.map { it.targetId }.toSet()
    val total = SphereLayout.targets.size
    val tx = tan(Math.toRadians(fovWidthDeg / 2.0)).toFloat()
    val ty = tan(Math.toRadians(fovHeightDeg / 2.0)).toFloat()

    // punto non ancora scattato più vicino alla direzione attuale
    val fwd = sphereCameraForward(rot)
    var nearest: SphereTarget? = null
    var nearestAngle = 999f
    for (t in SphereLayout.targets) {
        if (t.id in taken) continue
        val a = sphereAngleDeg(fwd, sphereTargetDir(t, controller.headingDeg))
        if (a < nearestAngle) { nearestAngle = a; nearest = t }
    }
    val tooFast = controller.angularSpeedDegS > 14f
    val green = Color(0xFF34D399)

    Box(modifier = modifier.fillMaxSize()) {
        if (controller.isCapturing) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val k = (size.height / 2f) / ty

                // riquadri già scattati (come Pixel)
                frames.forEach { fr ->
                    val corners = listOf(-1f to 1f, 1f to 1f, 1f to -1f, -1f to -1f).map { (sx, sy) ->
                        val dx = sx * tx
                        val dy = sy * ty
                        val dz = -1f
                        val r = fr.rot
                        val wv = floatArrayOf(
                            r[0] * dx + r[1] * dy + r[2] * dz,
                            r[3] * dx + r[4] * dy + r[5] * dz,
                            r[6] * dx + r[7] * dy + r[8] * dz
                        )
                        projectWorld(rot, wv, cx, cy, k)
                    }
                    if (corners.all { it != null }) {
                        val path = Path().apply {
                            moveTo(corners[0]!!.x, corners[0]!!.y)
                            for (i in 1..3) lineTo(corners[i]!!.x, corners[i]!!.y)
                            close()
                        }
                        drawPath(path, green.copy(alpha = 0.20f))
                        drawPath(path, green.copy(alpha = 0.65f), style = Stroke(width = 1.5.dp.toPx()))
                    }
                }

                // punti da raggiungere
                SphereLayout.targets.forEach { t ->
                    if (t.id in taken) return@forEach
                    val p = projectWorld(rot, sphereTargetDir(t, controller.headingDeg), cx, cy, k) ?: return@forEach
                    if (p.x < -40f || p.x > size.width + 40f || p.y < -40f || p.y > size.height + 40f) return@forEach
                    val isNear = t.id == nearest?.id
                    drawCircle(Color.White.copy(alpha = if (isNear) 0.95f else 0.55f), radius = if (isNear) 11.dp.toPx() else 7.dp.toPx(), center = p)
                    drawCircle(Color.Black.copy(alpha = 0.35f), radius = if (isNear) 11.dp.toPx() else 7.dp.toPx(), center = p, style = Stroke(width = 1.dp.toPx()))
                }

                // freccia verso il punto più vicino se è fuori schermo
                val nt = nearest
                if (nt != null) {
                    val w = sphereTargetDir(nt, controller.headingDeg)
                    val dx = rot[0] * w[0] + rot[3] * w[1] + rot[6] * w[2]
                    val dy = rot[1] * w[0] + rot[4] * w[1] + rot[7] * w[2]
                    val dz = rot[2] * w[0] + rot[5] * w[1] + rot[8] * w[2]
                    val p = projectWorld(rot, w, cx, cy, k)
                    val onScreen = p != null && p.x in 0f..size.width && p.y in 0f..size.height
                    if (!onScreen) {
                        val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-4f)
                        val ux = dx / len
                        val uy = -dy / len
                        val c = Offset(cx + ux * 130.dp.toPx(), cy + uy * 130.dp.toPx())
                        val s = 12.dp.toPx()
                        val path = Path().apply {
                            moveTo(c.x + ux * s, c.y + uy * s)
                            lineTo(c.x - ux * s + (-uy) * s * 0.8f, c.y - uy * s + ux * s * 0.8f)
                            lineTo(c.x - ux * s - (-uy) * s * 0.8f, c.y - uy * s - ux * s * 0.8f)
                            close()
                        }
                        drawPath(path, Color.White.copy(alpha = 0.9f))
                    }
                }

                // mirino centrale
                val ringColor = when {
                    nearestAngle <= 4.5f && !tooFast -> green
                    nearestAngle <= 4.5f -> Color(0xFFFFB74D)
                    else -> Color.White
                }
                drawCircle(ringColor, radius = 22.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                drawCircle(ringColor, radius = 3.dp.toPx(), center = Offset(cx, cy))
            }

            // testo in alto
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 122.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(22.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        "360° • ${frames.size}/$total",
                        color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when {
                            tooFast -> trans("Slow down", "Più piano", "Plus lentement", "Langsamer", "Más despacio", "Помедленнее")
                            nearestAngle > 4.5f -> trans("Move the ring onto a dot", "Porta il cerchio su un punto", "Placez le cercle sur un point", "Kreis auf einen Punkt bewegen", "Lleva el círculo a un punto", "Наведите круг на точку")
                            else -> trans("Hold still…", "Fermo così…", "Ne bougez pas…", "Ruhig halten…", "Quieto…", "Не двигайтесь…")
                        },
                        color = if (tooFast) Color(0xFFFFB74D) else Color.White.copy(alpha = 0.85f),
                        fontSize = 11.5.sp
                    )
                }
            }

            // pulsanti in basso
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 290.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(50))
                        .bounceClick { controller.cancel() }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Close, null, tint = Color(0xFFFF6B6B), modifier = Modifier.size(16.dp))
                    Text(trans("Cancel", "Annulla", "Annuler", "Abbrechen", "Cancelar", "Отмена"), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                if (frames.size >= 8) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(green)
                            .bounceClick { controller.requestFinish() }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Check, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Text(trans("Done", "Fine", "Terminé", "Fertig", "Listo", "Готово"), color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (!controller.isStitching) {
            // istruzioni + riapri ultimo risultato
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 290.dp)
            ) {
                Text(
                    trans("Tap the shutter, then follow the dots", "Premi scatta e segui i punti", "Appuyez et suivez les points", "Auslösen und den Punkten folgen", "Toca disparar y sigue los puntos", "Нажмите и следуйте за точками"),
                    color = Color.White, fontSize = 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
                if (controller.result != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(accentColor)
                            .bounceClick { onOpenViewer() }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Vrpano, null, tint = Color.Black, modifier = Modifier.size(17.dp))
                        Text(trans("Open 360° Viewer", "Apri Vista 360°", "Ouvrir Vue 360°", "360° Öffnen", "Abrir Vista 360°", "Открыть 360°"), color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (controller.isStitching) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = accentColor, strokeWidth = 4.dp, modifier = Modifier.size(48.dp))
                    Text(
                        trans("Building 360° sphere…", "Creazione sfera 360°…", "Création de la sphère 360°…", "360°-Sphäre wird erstellt…", "Creando esfera 360°…", "Создание сферы 360°…"),
                        color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  8. VIEWER SFERICO OpenGL
// ─────────────────────────────────────────────────────────────────────────────

private const val SPHERE_VS = """
attribute vec2 aPos;
varying vec2 vPos;
void main() { vPos = aPos; gl_Position = vec4(aPos, 0.0, 1.0); }
"""

private const val SPHERE_FS = """
precision highp float;
varying vec2 vPos;
uniform sampler2D uTex;
uniform float uAspect;
uniform float uYaw;
uniform float uPitch;
uniform float uTan;
void main() {
    vec3 ray = normalize(vec3(vPos.x * uTan * uAspect, vPos.y * uTan, -1.0));
    float cp = cos(uPitch); float sp = sin(uPitch);
    ray = vec3(ray.x, cp * ray.y - sp * ray.z, sp * ray.y + cp * ray.z);
    float cy = cos(uYaw); float sy = sin(uYaw);
    ray = vec3(cy * ray.x - sy * ray.z, ray.y, sy * ray.x + cy * ray.z);
    float lon = atan(ray.x, -ray.z);
    float lat = asin(clamp(ray.y, -1.0, 1.0));
    vec2 uv = vec2(lon / 6.28318530718 + 0.5, 0.5 - lat / 3.14159265359);
    gl_FragColor = texture2D(uTex, uv);
}
"""

private class SphereGlRenderer(private val source: Bitmap) : GLSurfaceView.Renderer {
    @Volatile var yawRad = 0f
    @Volatile var pitchRad = 0f
    @Volatile var fovRad = 1.4f

    private var program = 0
    private var texId = 0
    private var aspect = 1f
    private var uTex = 0
    private var uAspect = 0
    private var uYaw = 0
    private var uPitch = 0
    private var uTan = 0
    private var aPos = 0
    private val verts: FloatBuffer = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
        put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)); position(0)
    }

    private fun compile(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        return s
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        program = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, compile(GLES20.GL_VERTEX_SHADER, SPHERE_VS))
            GLES20.glAttachShader(it, compile(GLES20.GL_FRAGMENT_SHADER, SPHERE_FS))
            GLES20.glLinkProgram(it)
        }
        aPos = GLES20.glGetAttribLocation(program, "aPos")
        uTex = GLES20.glGetUniformLocation(program, "uTex")
        uAspect = GLES20.glGetUniformLocation(program, "uAspect")
        uYaw = GLES20.glGetUniformLocation(program, "uYaw")
        uPitch = GLES20.glGetUniformLocation(program, "uPitch")
        uTan = GLES20.glGetUniformLocation(program, "uTan")

        val t = IntArray(1)
        GLES20.glGenTextures(1, t, 0)
        texId = t[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        val maxTex = IntArray(1)
        GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, maxTex, 0)
        val bmp = if (source.width > maxTex[0]) {
            Bitmap.createScaledBitmap(source, maxTex[0], maxTex[0] / 2, true)
        } else source
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        if (bmp !== source) bmp.recycle()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspect = width.toFloat() / max(1, height).toFloat()
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1i(uTex, 0)
        GLES20.glUniform1f(uAspect, aspect)
        GLES20.glUniform1f(uYaw, yawRad)
        GLES20.glUniform1f(uPitch, pitchRad)
        GLES20.glUniform1f(uTan, tan(fovRad / 2f))
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, verts)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(aPos)
    }
}

@Composable
fun PhotoSphereViewerDialog(
    bitmap: Bitmap,
    savedUri: Uri?,
    accentColor: Color,
    hazeState: HazeState?,
    trans: (String, String, String, String, String, String) -> String,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val renderer = remember(bitmap) { SphereGlRenderer(bitmap) }
    var glView by remember { mutableStateOf<GLSurfaceView?>(null) }

    var dragYaw by remember { mutableFloatStateOf(0f) }
    var dragPitch by remember { mutableFloatStateOf(0f) }
    var fov by remember { mutableFloatStateOf(1.45f) }          // ~83° verticali
    var gyroEnabled by remember { mutableStateOf(false) }
    var sensorYaw by remember { mutableFloatStateOf(0f) }
    var sensorPitch by remember { mutableFloatStateOf(0f) }
    var baseYaw by remember { mutableStateOf<Float?>(null) }
    var basePitch by remember { mutableFloatStateOf(0f) }

    fun gyroYawDelta(): Float {
        val b = baseYaw ?: return 0f
        val d = sensorYaw - b
        return atan2(sin(d), cos(d))
    }
    fun gyroPitchDelta(): Float = if (baseYaw == null) 0f else sensorPitch - basePitch

    DisposableEffect(gyroEnabled) {
        if (!gyroEnabled) {
            onDispose { }
        } else {
            val tracker = SphereOrientationTracker(context) { r ->
                val f = sphereCameraForward(r)
                val y = atan2(f[0], f[1])
                val p = asin(f[2].coerceIn(-1f, 1f))
                sensorYaw = y
                sensorPitch = p
                if (baseYaw == null) { baseYaw = y; basePitch = p }
            }
            tracker.start()
            onDispose { tracker.stop() }
        }
    }
    DisposableEffect(glView) {
        glView?.onResume()
        onDispose { glView?.onPause() }
    }

    val yawEff = dragYaw + if (gyroEnabled) gyroYawDelta() else 0f
    val pitchEff = (dragPitch + if (gyroEnabled) gyroPitchDelta() else 0f).coerceIn(-1.48f, 1.48f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
                    glView = this
                }
            },
            update = { v ->
                renderer.yawRad = yawEff
                renderer.pitchRad = pitchEff
                renderer.fovRad = fov
                v.requestRender()
            }
        )

        // gesture layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        fov = (fov / zoom).coerceIn(0.5f, 2.1f)
                        val perPx = fov / size.height.coerceAtLeast(1)
                        dragYaw -= pan.x * perPx
                        dragPitch = (dragPitch + pan.y * perPx).coerceIn(-1.48f, 1.48f)
                    }
                }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BouncyIconButton(
                onClick = onClose,
                modifier = Modifier.size(48.dp).liquidGlassCircleButton(hazeState = hazeState)
            ) { Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White) }

            Row(
                modifier = Modifier
                    .liquidGlass(shape = RoundedCornerShape(50), hazeState = hazeState)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Vrpano, null, tint = accentColor, modifier = Modifier.size(18.dp))
                Text("PHOTO SPHERE", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }

            BouncyIconButton(
                onClick = {
                    if (gyroEnabled) {
                        dragYaw += gyroYawDelta()
                        dragPitch = (dragPitch + gyroPitchDelta()).coerceIn(-1.48f, 1.48f)
                    }
                    baseYaw = null
                    gyroEnabled = !gyroEnabled
                },
                modifier = Modifier.size(48.dp).liquidGlassCircleButton(isActive = gyroEnabled, activeColor = accentColor, hazeState = hazeState)
            ) {
                Icon(
                    Icons.Default.ScreenRotation,
                    contentDescription = trans("Gyroscope", "Giroscopio", "Gyroscope", "Gyroskop", "Giroscopio", "Гироскоп"),
                    tint = if (gyroEnabled) accentColor else Color.White
                )
            }
        }

        if (savedUri != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(18.dp)
                    .liquidGlass(shape = RoundedCornerShape(50), hazeState = hazeState)
                    .bounceClick { sharePhotoSphere(context, savedUri) }
                    .padding(horizontal = 20.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Share, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Text(trans("Share", "Condividi", "Partager", "Teilen", "Compartir", "Поделиться"), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  9. VISUALIZZORE DI UNA SFERA SALVATA (dalla galleria)
// ─────────────────────────────────────────────────────────────────────────────

/** Riconosce le foto sferiche salvate dall'app (nome CAMERA_XP_SPHERE_...). */
fun isSphereFileName(name: String?): Boolean =
    name?.startsWith("CAMERA_XP_SPHERE", ignoreCase = true) == true

/**
 * Apre una sfera 360 salvata: decodifica l'immagine equirettangolare (max 4096 px per il GL)
 * e mostra il visualizzatore interattivo, invece della foto piatta.
 */
@Composable
fun PhotoSphereFileViewer(
    uri: Uri,
    accentColor: Color,
    hazeState: HazeState?,
    trans: (String, String, String, String, String, String) -> String,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var bitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(uri) { mutableStateOf(false) }

    BackHandler(enabled = bitmap == null) { onClose() }

    LaunchedEffect(uri) {
        bitmap = withContext(Dispatchers.IO) {
            try {
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    android.graphics.BitmapFactory.decodeStream(it, null, bounds)
                }
                val longSide = maxOf(bounds.outWidth, bounds.outHeight)
                var sample = 1
                while (longSide / sample > 4096) sample *= 2
                val opts = android.graphics.BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                context.contentResolver.openInputStream(uri)?.use {
                    android.graphics.BitmapFactory.decodeStream(it, null, opts)
                }
            } catch (t: Throwable) {
                Log.e("PhotoSphere", "Impossibile aprire la sfera", t)
                null
            }
        }
        if (bitmap == null) failed = true
    }

    val bmp = bitmap
    when {
        bmp != null -> PhotoSphereViewerDialog(
            bitmap = bmp,
            savedUri = uri,
            accentColor = accentColor,
            hazeState = hazeState,
            trans = trans,
            onClose = onClose
        )
        failed -> Box(
            Modifier.fillMaxSize().background(Color.Black).clickable { onClose() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                trans(
                    "Could not open the 360° photo",
                    "Impossibile aprire la foto 360°",
                    "Impossible d'ouvrir la photo 360°",
                    "360°-Foto konnte nicht geöffnet werden",
                    "No se pudo abrir la foto 360°",
                    "Не удалось открыть фото 360°"
                ),
                color = Color.White
            )
        }
        else -> Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = accentColor, strokeWidth = 3.dp, modifier = Modifier.size(40.dp))
        }
    }
}

