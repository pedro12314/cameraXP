package com.example.ui.camera

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.gesturerecognizer.GestureRecognizer
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import kotlin.math.hypot
import kotlin.math.roundToInt

private const val PALM_MODEL_URL =
    "https://storage.googleapis.com/mediapipe-models/gesture_recognizer/gesture_recognizer/float16/1/gesture_recognizer.task"
private const val PALM_MODEL_FILE = "gesture_recognizer.task"

@Composable
fun ZoomMapInset(
    previewView: PreviewView?,
    zoomRatio: Float,
    digitalZoom: Float,
    visualStyleEffect: String,
    accentColor: Color,
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    showFromZoom: Float = 30f
) {
    val visible = previewView != null && zoomRatio >= showFromZoom && digitalZoom > 1.05f
    var frame by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(visible, previewView) {
        if (!visible || previewView == null) return@LaunchedEffect
        while (isActive) {
            val raw = try {
                previewView.bitmap
            } catch (_: Throwable) {
                null
            }
            if (raw != null) {
                val scaled = withContext(Dispatchers.Default) {
                    val out = raw.scaledToWidth(240)
                    if (out !== raw) raw.recycle()
                    out
                }
                frame = scaled
            }
            delay(150)
        }
    }

    AnimatedVisibility(
        visible = visible && frame != null,
        enter = fadeIn(animationSpec = tween(220)) + scaleIn(
            initialScale = 0.84f,
            animationSpec = tween(220)
        ),
        exit = fadeOut(animationSpec = tween(180)) + scaleOut(
            targetScale = 0.84f,
            animationSpec = tween(180)
        ),
        modifier = modifier
    ) {
        val activeFrame = frame ?: return@AnimatedVisibility
        val frameAspect = (activeFrame.width.toFloat() / activeFrame.height.toFloat().coerceAtLeast(1f))
            .coerceIn(0.6f, 1.5f)
        val outerShape = RoundedCornerShape(14.dp)
        val innerShape = RoundedCornerShape(10.dp)

        val containerModifier = when (visualStyleEffect) {
            "opaque" -> Modifier
                .width(92.dp)
                .aspectRatio(frameAspect)
                .clip(outerShape)
                .background(Color(0xFF101014), outerShape)
                .border(1.5.dp, accentColor, outerShape)
                .padding(3.dp)

            "disabled" -> Modifier
                .width(92.dp)
                .aspectRatio(frameAspect)
                .clip(outerShape)
                .background(Color.Black.copy(alpha = 0.52f), outerShape)
                .border(1.dp, Color.White.copy(alpha = 0.25f), outerShape)
                .padding(3.dp)

            "classic" -> Modifier
                .width(92.dp)
                .aspectRatio(frameAspect)
                .clip(outerShape)
                .background(Color(0xFF151518).copy(alpha = 0.85f), outerShape)
                .border(1.5.dp, accentColor.copy(alpha = 0.9f), outerShape)
                .padding(3.dp)

            else -> Modifier // "liquid_glass"
                .width(92.dp)
                .aspectRatio(frameAspect)
                .liquidGlass(
                    shape = outerShape,
                    refractionHeight = 10.dp,
                    refractionAmount = 14.dp,
                    blurRadius = 0.dp,
                    tint = Color.White.copy(alpha = 0.06f),
                    hasDepthEffect = true,
                    hazeState = hazeState
                )
                .border(1.dp, Color.White.copy(alpha = 0.35f), outerShape)
                .padding(3.dp)
        }

        Box(modifier = containerModifier) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(innerShape)
            ) {
                Image(
                    bitmap = activeFrame.asImageBitmap(),
                    contentDescription = "Zoom map",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                val cropFraction = (1f / digitalZoom.coerceAtLeast(1f)).coerceIn(0.08f, 0.96f)
                val boxColor = if (visualStyleEffect == "opaque") accentColor else Color.White

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val boxW = size.width * cropFraction
                    val boxH = size.height * cropFraction
                    val left = (size.width - boxW) / 2f
                    val top = (size.height - boxH) / 2f
                    val right = left + boxW
                    val bottom = top + boxH

                    val scrim = Color.Black.copy(alpha = 0.36f)
                    if (top > 0f) {
                        drawRect(scrim, Offset.Zero, Size(size.width, top))
                    }
                    if (bottom < size.height) {
                        drawRect(scrim, Offset(0f, bottom), Size(size.width, size.height - bottom))
                    }
                    if (left > 0f) {
                        drawRect(scrim, Offset(0f, top), Size(left, boxH))
                    }
                    if (right < size.width) {
                        drawRect(scrim, Offset(right, top), Size(size.width - right, boxH))
                    }

                    drawRect(
                        color = boxColor,
                        topLeft = Offset(left, top),
                        size = Size(boxW, boxH),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "${zoomRatio.roundToInt()}x",
                        color = if (visualStyleEffect == "opaque") accentColor else Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun PalmTimerTrigger(
    enabled: Boolean,
    previewView: PreviewView?,
    onPalmDetected: () -> Unit
) {
    val context = LocalContext.current
    val currentOnPalm by rememberUpdatedState(onPalmDetected)
    val detector = remember(context) { PalmGestureDetector(context.applicationContext) }
    var requireRelease by remember { mutableStateOf(false) }

    DisposableEffect(detector) {
        onDispose {
            detector.close()
        }
    }

    LaunchedEffect(enabled, previewView) {
        if (!enabled || previewView == null) return@LaunchedEffect

        var ready = withContext(Dispatchers.IO) {
            detector.ensureInitialized()
        }
        while (!ready && isActive) {
            delay(4000L)
            ready = withContext(Dispatchers.IO) {
                detector.ensureInitialized()
            }
        }
        if (!isActive) return@LaunchedEffect

        var hits = 0
        while (isActive) {
            val loopStart = android.os.SystemClock.elapsedRealtime()
            // Usa previewView.bitmap (già orientato, specchiato e ritagliato per la frontale)
            val bmp = try {
                previewView.bitmap
            } catch (_: Throwable) {
                null
            }
            if (bmp != null) {
                val palm = withContext(Dispatchers.Default) {
                    val scaled = bmp.scaledToWidth(384)
                    try {
                        detector.isOpenPalm(scaled)
                    } finally {
                        if (scaled !== bmp) {
                            scaled.recycle()
                        }
                        bmp.recycle()
                    }
                }
                if (!palm) {
                    requireRelease = false
                    hits = 0
                } else if (!requireRelease) {
                    hits++
                    if (hits >= 2) {
                        hits = 0
                        requireRelease = true
                        currentOnPalm()
                        break
                    }
                }
            }
            val took = android.os.SystemClock.elapsedRealtime() - loopStart
            delay(maxOf(220L, took))
        }
    }
}

private class PalmGestureDetector(private val context: Context) {
    @Volatile
    private var recognizer: GestureRecognizer? = null

    fun ensureInitialized(): Boolean {
        if (recognizer != null) return true
        return synchronized(this) {
            if (recognizer != null) return@synchronized true
            try {
                val modelBuffer = loadModelBuffer(context) ?: return@synchronized false
                val baseOptions = BaseOptions.builder()
                    .setModelAssetBuffer(modelBuffer)
                    .build()
                val options = GestureRecognizer.GestureRecognizerOptions.builder()
                    .setBaseOptions(baseOptions)
                    .setRunningMode(RunningMode.IMAGE)
                    .setNumHands(1)
                    .setMinHandDetectionConfidence(0.40f)
                    .setMinHandPresenceConfidence(0.40f)
                    .setMinTrackingConfidence(0.40f)
                    .build()
                recognizer = GestureRecognizer.createFromOptions(context, options)
                true
            } catch (t: Throwable) {
                Log.e("PalmGestureDetector", "Failed to initialize MediaPipe GestureRecognizer", t)
                false
            }
        }
    }

    fun isOpenPalm(bitmap: Bitmap): Boolean {
        val activeRecognizer = recognizer ?: return false
        var argb: Bitmap? = null
        return try {
            val inputBitmap = if (bitmap.config == Bitmap.Config.ARGB_8888) {
                bitmap
            } else {
                bitmap.copy(Bitmap.Config.ARGB_8888, false).also { argb = it }
            }
            val mpImage = BitmapImageBuilder(inputBitmap).build()
            val result = activeRecognizer.recognize(mpImage)
            val gestureMatch = result.gestures().any { handCategories ->
                handCategories.any { cat ->
                    cat.categoryName() == "Open_Palm" && cat.score() >= 0.40f
                }
            }
            if (gestureMatch) return true

            result.landmarks().any { hand -> isOpenPalmFromLandmarks(hand) }
        } catch (t: Throwable) {
            Log.w("PalmGestureDetector", "Gesture recognition failed", t)
            false
        } finally {
            argb?.recycle()
        }
    }

    private fun isOpenPalmFromLandmarks(
        hand: List<com.google.mediapipe.tasks.components.containers.NormalizedLandmark>
    ): Boolean {
        if (hand.size < 21) return false
        val wrist = hand[0]
        val middleMcp = hand[9]
        val handScale = hypot(middleMcp.x() - wrist.x(), middleMcp.y() - wrist.y())
        if (handScale < 0.06f) return false

        fun distWrist(idx: Int): Float {
            val p = hand[idx]
            return hypot(p.x() - wrist.x(), p.y() - wrist.y())
        }

        val fingerIndices = arrayOf(
            intArrayOf(5, 6, 8),
            intArrayOf(9, 10, 12),
            intArrayOf(13, 14, 16),
            intArrayOf(17, 18, 20)
        )
        var extended = 0
        for (f in fingerIndices) {
            val mcpD = distWrist(f[0])
            val pipD = distWrist(f[1])
            val tipD = distWrist(f[2])
            if (tipD > pipD * 1.05f && tipD > mcpD * 1.15f) {
                extended++
            }
        }
        if (extended < 4) return false

        val indexTip = hand[8]
        val pinkyTip = hand[20]
        val spread = hypot(indexTip.x() - pinkyTip.x(), indexTip.y() - pinkyTip.y())
        return spread >= handScale * 0.55f
    }

    fun close() {
        synchronized(this) {
            try {
                recognizer?.close()
            } catch (_: Throwable) {
                // Ignore
            } finally {
                recognizer = null
            }
        }
    }
}

private fun loadModelBuffer(context: Context): ByteBuffer? {
    try {
        context.assets.open(PALM_MODEL_FILE).use { input ->
            val bytes = input.readBytes()
            if (bytes.size > 100_000) {
                return ByteBuffer.allocateDirect(bytes.size).apply {
                    put(bytes)
                    rewind()
                }
            }
        }
    } catch (_: Throwable) {
        // Fallback to cached/downloaded file
    }
    val modelFile = ensurePalmModel(context) ?: return null
    return try {
        val bytes = modelFile.readBytes()
        if (bytes.size <= 100_000) return null
        ByteBuffer.allocateDirect(bytes.size).apply {
            put(bytes)
            rewind()
        }
    } catch (t: Throwable) {
        Log.e("PalmGestureDetector", "Error reading model file", t)
        null
    }
}

private fun ensurePalmModel(context: Context): File? {
    val target = File(context.filesDir, PALM_MODEL_FILE)
    if (target.exists() && target.length() > 100_000L) {
        return target
    }
    val tmp = File(context.filesDir, "$PALM_MODEL_FILE.tmp")
    return try {
        val conn = (URL(PALM_MODEL_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 20_000
            instanceFollowRedirects = true
        }
        try {
            if (conn.responseCode !in 200..299) {
                Log.w("PalmGestureDetector", "Model download HTTP ${conn.responseCode}")
                return null
            }
            conn.inputStream.use { input ->
                tmp.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (tmp.length() > 100_000L) {
                if (target.exists()) target.delete()
                if (tmp.renameTo(target)) target else tmp
            } else {
                tmp.delete()
                null
            }
        } finally {
            conn.disconnect()
        }
    } catch (t: Throwable) {
        Log.e("PalmGestureDetector", "Error downloading gesture_recognizer.task", t)
        tmp.delete()
        null
    }
}

private fun Bitmap.scaledToWidth(targetWidth: Int): Bitmap {
    if (width <= 0 || height <= 0 || width <= targetWidth) return this
    val targetHeight = ((height.toFloat() / width.toFloat()) * targetWidth).roundToInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(this, targetWidth, targetHeight, true)
}
