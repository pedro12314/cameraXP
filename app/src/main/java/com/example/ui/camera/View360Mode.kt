package com.example.ui.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.motion.BouncyIconButton
import com.example.ui.motion.bounceClick
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

const val VIEW360_SECTORS = 12
const val VIEW360_STEP_DEG = 360f / VIEW360_SECTORS // 30 degrees per sector

data class Captured360Frame(
    val sectorIndex: Int,
    val yawDeg: Float,
    val pitchDeltaDeg: Float,
    val bitmap: Bitmap
)

data class View360StitchResult(
    val bitmap: Bitmap,
    val isFull360: Boolean,
    val coverageDegrees: Int
)

class Orientation360Tracker(
    context: Context,
    private val onOrientation: (azimuthDeg: Float, pitchDeg: Float) -> Unit
) : SensorEventListener {
    private val sm = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val rotSensor: Sensor? =
        sm?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val gyroSensor: Sensor? = sm?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private val rotMatrix = FloatArray(9)
    private val remapped = FloatArray(9)
    private val orient = FloatArray(3)

    private var integratedYaw = 0f
    private var integratedPitch = 0f
    private var lastGyroNs = 0L
    private var hasRotVector = false

    fun start() {
        lastGyroNs = 0L
        hasRotVector = rotSensor != null
        rotSensor?.let { sm?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        if (rotSensor == null) {
            gyroSensor?.let { sm?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        }
    }

    fun stop() {
        sm?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        when (event.sensor.type) {
            Sensor.TYPE_GAME_ROTATION_VECTOR, Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                // Remap for upright portrait camera holding
                SensorManager.remapCoordinateSystem(
                    rotMatrix,
                    SensorManager.AXIS_X,
                    SensorManager.AXIS_Z,
                    remapped
                )
                SensorManager.getOrientation(remapped, orient)
                val azDeg = ((orient[0] * 180f / PI.toFloat()) + 360f) % 360f
                val pitchDeg = (orient[1] * 180f / PI.toFloat())
                onOrientation(azDeg, pitchDeg)
            }
            Sensor.TYPE_GYROSCOPE -> {
                if (hasRotVector) return
                if (lastGyroNs != 0L) {
                    val dt = (event.timestamp - lastGyroNs) * 1e-9f
                    if (dt in 0f..0.25f) {
                        // Portrait Y-axis rotation controls yaw
                        integratedYaw = ((integratedYaw - event.values[1] * 180f / PI.toFloat() * dt) + 360f) % 360f
                        integratedPitch = (integratedPitch + event.values[0] * 180f / PI.toFloat() * dt).coerceIn(-85f, 85f)
                        onOrientation(integratedYaw, integratedPitch)
                    }
                }
                lastGyroNs = event.timestamp
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}

fun normalizeDeg360(deg: Float): Float {
    var d = deg % 360f
    if (d < 0f) d += 360f
    return d
}

fun shortestAngleDiffDeg(a: Float, b: Float): Float {
    var diff = (a - b + 540f) % 360f - 180f
    if (diff < -180f) diff += 360f
    return diff
}

object Panorama360Stitcher {
    /**
     * Scales a live preview frame down to a consistent stitch height (~720px) to keep
     * 12-frame 360 stitching ultra fast and memory-safe across all Android devices.
     */
    fun prepareFrame(raw: Bitmap, targetHeight: Int = 680): Bitmap {
        if (raw.height <= targetHeight) return raw.copy(Bitmap.Config.ARGB_8888, false)
        val scale = targetHeight.toFloat() / raw.height.toFloat()
        val w = (raw.width * scale).roundToInt().coerceAtLeast(64)
        return Bitmap.createScaledBitmap(raw, w, targetHeight, true)
    }

    /**
     * Stitches ordered angular frames into a seamless cylindrical 360° panorama with
     * linear alpha-feathered overlap blending and exposure matching.
     */
    suspend fun stitch(frames: List<Captured360Frame>): View360StitchResult? = withContext(Dispatchers.Default) {
        if (frames.isEmpty()) return@withContext null
        val sorted = frames.sortedBy { it.sectorIndex }
        if (sorted.size == 1) {
            val single = sorted[0].bitmap
            return@withContext View360StitchResult(
                bitmap = single.copy(Bitmap.Config.ARGB_8888, false),
                isFull360 = false,
                coverageDegrees = 30
            )
        }

        val frameH = sorted.first().bitmap.height
        val frameW = sorted.first().bitmap.width
        // Assume ~54 deg horizontal FOV in portrait camera -> pixels per degree
        val fovDeg = 54f
        val pxPerDeg = frameW / fovDeg
        val isFull360 = sorted.size >= VIEW360_SECTORS - 1

        val minSector = sorted.first().sectorIndex
        val maxSector = sorted.last().sectorIndex
        val spanDeg = if (isFull360) 360f else ((maxSector - minSector) * VIEW360_STEP_DEG + fovDeg).coerceIn(fovDeg, 360f)
        val outW = (spanDeg * pxPerDeg).roundToInt().coerceIn(frameW, 6400)
        val outH = frameH

        // Accumulate RGB + weights per pixel for seamless multi-band feathering
        val accR = FloatArray(outW * outH)
        val accG = FloatArray(outW * outH)
        val accB = FloatArray(outW * outH)
        val accW = FloatArray(outW * outH)

        // Compute mean luma of each frame to gently harmonize auto-exposure differences
        val frameMeans = sorted.map { f ->
            val p = IntArray(frameW * frameH)
            f.bitmap.getPixels(p, 0, frameW, 0, 0, frameW, frameH)
            var sum = 0.0
            val step = max(1, p.size / 4000)
            var cnt = 0
            var idx = 0
            while (idx < p.size) {
                val c = p[idx]
                sum += 0.299 * ((c shr 16) and 0xFF) + 0.587 * ((c shr 8) and 0xFF) + 0.114 * (c and 0xFF)
                cnt++
                idx += step
            }
            (sum / cnt.coerceAtLeast(1)).toFloat().coerceAtLeast(20f)
        }
        val targetLuma = frameMeans.average().toFloat()

        sorted.forEachIndexed { idx, frame ->
            val bmp = frame.bitmap
            val w = bmp.width
            val h = bmp.height
            val pixels = IntArray(w * h)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)

            val gain = (targetLuma / frameMeans[idx]).coerceIn(0.82f, 1.22f)
            val startDeg = if (isFull360) {
                frame.sectorIndex * VIEW360_STEP_DEG
            } else {
                (frame.sectorIndex - minSector) * VIEW360_STEP_DEG
            }
            val centerX = (startDeg * pxPerDeg) + (if (isFull360) 0f else w * 0.5f)
            val xLeft = (centerX - w * 0.5f).roundToInt()
            val pitchShiftY = (frame.pitchDeltaDeg * (pxPerDeg * 0.65f)).roundToInt().coerceIn(-outH / 8, outH / 8)

            // Raised-cosine horizontal feather weight inside each frame
            val xWeights = FloatArray(w) { x ->
                val edge = min(x, w - 1 - x).toFloat() / (w * 0.42f)
                val t = edge.coerceIn(0.02f, 1f)
                (0.5f - 0.5f * cos(t * PI.toFloat())).coerceAtLeast(0.02f)
            }

            for (y in 0 until h) {
                val dstY = (y + pitchShiftY).coerceIn(0, outH - 1)
                val rowOff = y * w
                val dstRowOff = dstY * outW
                for (x in 0 until w) {
                    var dstX = xLeft + x
                    if (isFull360) {
                        dstX = ((dstX % outW) + outW) % outW
                    } else if (dstX !in 0 until outW) {
                        continue
                    }

                    val c = pixels[rowOff + x]
                    val weight = xWeights[x]
                    val dIdx = dstRowOff + dstX
                    accR[dIdx] += ((c shr 16) and 0xFF) * gain * weight
                    accG[dIdx] += ((c shr 8) and 0xFF) * gain * weight
                    accB[dIdx] += (c and 0xFF) * gain * weight
                    accW[dIdx] += weight
                }
            }
        }

        val outPixels = IntArray(outW * outH)
        for (i in outPixels.indices) {
            val wSum = accW[i]
            if (wSum > 0.001f) {
                val r = (accR[i] / wSum).roundToInt().coerceIn(0, 255)
                val g = (accG[i] / wSum).roundToInt().coerceIn(0, 255)
                val b = (accB[i] / wSum).roundToInt().coerceIn(0, 255)
                outPixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            } else {
                outPixels[i] = 0xFF0A0B0E.toInt()
            }
        }

        val resultBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        resultBmp.setPixels(outPixels, 0, outW, 0, 0, outW, outH)

        View360StitchResult(
            bitmap = resultBmp,
            isFull360 = isFull360,
            coverageDegrees = (sorted.size * 30).coerceAtMost(360)
        )
    }
}

@Composable
fun View360Overlay(
    isCapturing: Boolean,
    isStitching: Boolean,
    currentYawDeg: Float,
    startYawDeg: Float,
    pitchDeltaDeg: Float,
    capturedFrames: List<Captured360Frame>,
    lastStitched: View360StitchResult?,
    accentColor: Color,
    visualStyleEffect: String,
    hazeState: HazeState?,
    trans: (String, String, String, String, String, String) -> String,
    onFinishEarly: () -> Unit,
    onCancelCapture: () -> Unit,
    onOpenLastViewer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val relYaw = if (isCapturing) normalizeDeg360(currentYawDeg - startYawDeg) else 0f
    val capturedSectors = remember(capturedFrames) { capturedFrames.map { it.sectorIndex }.toSet() }
    val animatedYaw by animateFloatAsState(
        targetValue = relYaw,
        animationSpec = tween(80),
        label = "yaw_anim"
    )
    val isPitchGood = abs(pitchDeltaDeg) <= 12f

    Box(modifier = modifier.fillMaxSize()) {
        // Center horizon guide line + level bar
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.44f

            // Subtle horizon reference line
            drawLine(
                color = Color.White.copy(alpha = 0.28f),
                start = Offset(cx - 110.dp.toPx(), cy),
                end = Offset(cx + 110.dp.toPx(), cy),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Pitch offset indicator dot/bar
            val pitchOffsetPx = (pitchDeltaDeg * 2.5f).coerceIn(-60f, 60f).dp.toPx()
            val levelColor = if (isPitchGood) Color(0xFF34D399) else Color(0xFFFFB74D)
            drawCircle(
                color = levelColor,
                radius = 7.dp.toPx(),
                center = Offset(cx, cy + pitchOffsetPx)
            )
            drawCircle(
                color = levelColor.copy(alpha = 0.4f),
                radius = 16.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 1.8.dp.toPx())
            )
        }

        // Top 360° Radar Compass Ring & captured sector dots
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 122.dp)
        ) {
            val radarShape = RoundedCornerShape(28.dp)
            val radarMod = if (visualStyleEffect == "liquid_glass") {
                Modifier.liquidGlass(shape = radarShape, hazeState = hazeState)
            } else {
                Modifier
                    .clip(radarShape)
                    .background(Color.Black.copy(alpha = 0.7f))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), radarShape)
            }

            Row(
                modifier = radarMod.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Mini 360° Circular Radar
                Canvas(modifier = Modifier.size(64.dp)) {
                    val r = size.minDimension / 2f - 6.dp.toPx()
                    val c = Offset(size.width / 2f, size.height / 2f)

                    drawCircle(
                        color = Color.White.copy(alpha = 0.22f),
                        radius = r,
                        center = c,
                        style = Stroke(width = 2.dp.toPx())
                    )

                    // 12 sector dots around the 360 circle
                    for (s in 0 until VIEW360_SECTORS) {
                        val angleRad = ((s * VIEW360_STEP_DEG) - 90f) * (PI / 180.0)
                        val px = c.x + (r * cos(angleRad)).toFloat()
                        val py = c.y + (r * sin(angleRad)).toFloat()
                        val done = s in capturedSectors
                        drawCircle(
                            color = if (done) Color(0xFF34D399) else Color.White.copy(alpha = 0.35f),
                            radius = if (done) 4.dp.toPx() else 2.5.dp.toPx(),
                            center = Offset(px, py)
                        )
                    }

                    // Live camera direction cone
                    if (isCapturing) {
                        drawArc(
                            color = accentColor.copy(alpha = 0.45f),
                            startAngle = animatedYaw - 90f - 22f,
                            sweepAngle = 44f,
                            useCenter = true,
                            topLeft = Offset(c.x - r, c.y - r),
                            size = Size(r * 2f, r * 2f)
                        )
                    } else {
                        val idleAngle = currentYawDeg - 90f - 20f
                        drawArc(
                            color = accentColor.copy(alpha = 0.40f),
                            startAngle = idleAngle,
                            sweepAngle = 40f,
                            useCenter = true,
                            topLeft = Offset(c.x - r, c.y - r),
                            size = Size(r * 2f, r * 2f)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    val pct = ((capturedFrames.size.toFloat() / VIEW360_SECTORS) * 100f).roundToInt().coerceIn(0, 100)
                    Text(
                        text = if (isCapturing) {
                            "360° • ${capturedFrames.size}/$VIEW360_SECTORS ($pct%)"
                        } else {
                            trans(
                                "360° Panorama Ready",
                                "Panorama 360° Pronto",
                                "Panorama 360° Prêt",
                                "360°-Panorama Bereit",
                                "Panorama 360° Listo",
                                "Панорама 360° готова"
                            )
                        },
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when {
                            isStitching -> trans("Stitching 360°...", "Unione 360° in corso...", "Assemblage 360°...", "360° wird erstellt...", "Uniendo 360°...", "Склейка 360°...")
                            isCapturing && !isPitchGood -> trans("Keep phone level", "Tieni il telefono dritto", "Gardez l'appareil droit", "Gerät gerade halten", "Mantén el móvil recto", "Держите ровно")
                            isCapturing -> trans("Rotate slowly 360°", "Ruota lentamente a 360°", "Tournez lentement à 360°", "Langsam um 360° drehen", "Gira despacio 360°", "Плавно поверните на 360°")
                            else -> trans("Tap shutter & spin around", "Premi scatta e ruota su te stesso", "Appuyez et tournez", "Auslösen & drehen", "Toca disparar y gira", "Нажмите и вращайтесь")
                        },
                        color = if (isCapturing && !isPitchGood) Color(0xFFFFB74D) else Color.White.copy(alpha = 0.8f),
                        fontSize = 11.5.sp
                    )
                }
            }

            // Live mini strip of captured frames
            if (isCapturing && capturedFrames.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    capturedFrames.sortedBy { it.sectorIndex }.forEach { f ->
                        Image(
                            bitmap = f.bitmap.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 22.dp, height = 34.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }
        }

        // Bottom controls during capture OR quick reopen of last 360 view
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 290.dp)
        ) {
            if (isCapturing) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(50))
                            .bounceClick { onCancelCapture() }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = Color(0xFFFF6B6B), modifier = Modifier.size(16.dp))
                        Text(trans("Cancel", "Annulla", "Annuler", "Abbrechen", "Cancelar", "Отмена"), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    if (capturedFrames.size >= 2) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF34D399))
                                .bounceClick { onFinishEarly() }
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                            Text(
                                trans("Stitch Now", "Completa Ora", "Assembler", "Erstellen", "Unir ahora", "Создать"),
                                color = Color.Black,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else if (lastStitched != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accentColor)
                        .bounceClick { onOpenLastViewer() }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Vrpano, contentDescription = null, tint = Color.Black, modifier = Modifier.size(17.dp))
                    Text(
                        trans("Open 360° Viewer", "Apri Vista 360°", "Ouvrir Vue 360°", "360° Öffnen", "Abrir Vista 360°", "Открыть 360°"),
                        color = Color.Black,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (isStitching) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = accentColor, strokeWidth = 4.dp, modifier = Modifier.size(48.dp))
                    Text(
                        text = trans("Rendering 360° View...", "Creazione Vista 360°...", "Création Vue 360°...", "360°-Ansicht wird erstellt...", "Creando Vista 360°...", "Создание 360°..."),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun Panorama360ViewerDialog(
    result: View360StitchResult,
    accentColor: Color,
    hazeState: HazeState?,
    trans: (String, String, String, String, String, String) -> String,
    onSaveCopy: (Bitmap) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val context = LocalContext.current
    var gyroEnabled by remember { mutableStateOf(true) }
    var panFraction by remember { mutableFloatStateOf(0f) } // 0f..1f across panorama width
    var zoom by remember { mutableFloatStateOf(1.1f) }
    var lastSensorYaw by remember { mutableStateOf<Float?>(null) }

    DisposableEffect(gyroEnabled) {
        if (!gyroEnabled) {
            lastSensorYaw = null
            onDispose { }
        } else {
            val tracker = Orientation360Tracker(context) { yaw, _ ->
                val prev = lastSensorYaw
                if (prev != null) {
                    val delta = shortestAngleDiffDeg(yaw, prev)
                    if (abs(delta) > 0.05f) {
                        val deltaFrac = delta / result.coverageDegrees.coerceAtLeast(60).toFloat()
                        panFraction = if (result.isFull360) {
                            ((panFraction + deltaFrac) % 1f + 1f) % 1f
                        } else {
                            (panFraction + deltaFrac).coerceIn(0f, 1f)
                        }
                    }
                }
                lastSensorYaw = yaw
            }
            tracker.start()
            onDispose { tracker.stop() }
        }
    }

    val imageBmp = remember(result.bitmap) { result.bitmap.asImageBitmap() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Interactive 360° Canvas Viewport (supports seamless wrap-around + zoom + drag)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(result.isFull360) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        zoom = (zoom * gestureZoom).coerceIn(1f, 3.2f)
                        val dragFrac = -pan.x / (size.width * 1.4f * zoom)
                        panFraction = if (result.isFull360) {
                            ((panFraction + dragFrac) % 1f + 1f) % 1f
                        } else {
                            (panFraction + dragFrac).coerceIn(0f, 1f)
                        }
                    }
                }
        ) {
            val bmpW = imageBmp.width.toFloat()
            val bmpH = imageBmp.height.toFloat()
            val canvasW = size.width
            val canvasH = size.height

            // Scale panorama vertically to fill screen height * zoom
            val viewAspect = canvasW / canvasH.coerceAtLeast(1f)
            val srcH = (bmpH / zoom).roundToInt().coerceIn(1, imageBmp.height)
            val srcY = ((bmpH - srcH) / 2f).roundToInt().coerceIn(0, imageBmp.height - srcH)
            val srcW = (srcH * viewAspect).roundToInt().coerceIn(1, imageBmp.width)

            val centerPx = if (result.isFull360) {
                (panFraction * bmpW).roundToInt()
            } else {
                val maxTravel = (bmpW - srcW).coerceAtLeast(0f)
                ((srcW / 2f) + panFraction * maxTravel).roundToInt()
            }

            var leftPx = centerPx - srcW / 2
            if (result.isFull360) {
                leftPx = ((leftPx % imageBmp.width) + imageBmp.width) % imageBmp.width
                if (leftPx + srcW <= imageBmp.width) {
                    drawImage(
                        image = imageBmp,
                        srcOffset = IntOffset(leftPx, srcY),
                        srcSize = IntSize(srcW, srcH),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(canvasW.roundToInt(), canvasH.roundToInt())
                    )
                } else {
                    // Seamless wrap across 360° seam
                    val firstW = imageBmp.width - leftPx
                    val secondW = srcW - firstW
                    val splitDstX = ((firstW.toFloat() / srcW.toFloat()) * canvasW).roundToInt()
                    drawImage(
                        image = imageBmp,
                        srcOffset = IntOffset(leftPx, srcY),
                        srcSize = IntSize(firstW, srcH),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(splitDstX, canvasH.roundToInt())
                    )
                    drawImage(
                        image = imageBmp,
                        srcOffset = IntOffset(0, srcY),
                        srcSize = IntSize(secondW.coerceAtMost(imageBmp.width), srcH),
                        dstOffset = IntOffset(splitDstX, 0),
                        dstSize = IntSize((canvasW.roundToInt() - splitDstX).coerceAtLeast(1), canvasH.roundToInt())
                    )
                }
            } else {
                val clampedLeft = leftPx.coerceIn(0, (imageBmp.width - srcW).coerceAtLeast(0))
                drawImage(
                    image = imageBmp,
                    srcOffset = IntOffset(clampedLeft, srcY),
                    srcSize = IntSize(srcW, srcH),
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(canvasW.roundToInt(), canvasH.roundToInt())
                )
            }
        }

        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BouncyIconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .liquidGlassCircleButton(hazeState = hazeState)
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
            }

            val deg = (panFraction * result.coverageDegrees).roundToInt() % 360
            Row(
                modifier = Modifier
                    .liquidGlass(shape = RoundedCornerShape(50), hazeState = hazeState)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Vrpano, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                Text(
                    text = "360° VIEW • ${deg}°",
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            BouncyIconButton(
                onClick = { gyroEnabled = !gyroEnabled },
                modifier = Modifier
                    .size(48.dp)
                    .liquidGlassCircleButton(isActive = gyroEnabled, activeColor = accentColor, hazeState = hazeState)
            ) {
                Icon(
                    Icons.Default.ScreenRotation,
                    contentDescription = trans("Gyroscope", "Giroscopio", "Gyroscope", "Gyroskop", "Giroscopio", "Гироскоп"),
                    tint = if (gyroEnabled) accentColor else Color.White
                )
            }
        }

        // Bottom Controls
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(18.dp)
                .liquidGlass(shape = RoundedCornerShape(50), hazeState = hazeState)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(accentColor)
                    .bounceClick {
                        onSaveCopy(result.bitmap)
                        Toast.makeText(
                            context,
                            trans("360° saved to gallery", "Vista 360° salvata in galleria", "Enregistré", "Gespeichert", "Guardado", "Сохранено"),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.SaveAlt, contentDescription = null, tint = Color.Black, modifier = Modifier.size(17.dp))
                Text(
                    trans("Save 360°", "Salva 360°", "Sauver 360°", "360° Speich.", "Guardar 360°", "Сохр. 360°"),
                    color = Color.Black,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.14f))
                    .bounceClick { shareBitmap(context, result.bitmap) }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                Text(
                    trans("Share", "Condividi", "Partager", "Teilen", "Compartir", "Поделиться"),
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
