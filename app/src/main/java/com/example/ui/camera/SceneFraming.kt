package com.example.ui.camera

/*
 * SceneFraming.kt  -  "AI Scene Scan": assistente di inquadratura dal vivo (stile ShootFramed)
 *
 * Come funziona:
 *  1. Tocchi il pulsante ✦  ->  "Cerco l'inquadratura..."
 *  2. Ogni ~1 secondo manda un fotogramma a Gemini che riconosce il soggetto migliore
 *     (albero, persona, edificio, cibo...), ne restituisce il riquadro e dove metterlo
 *     secondo la regola dei terzi.
 *  3. Tra una risposta e l'altra il riquadro viene tenuto agganciato al soggetto usando il giroscopio,
 *     quindi segue il movimento del telefono in tempo reale.
 *  4. Ti guida: "Sposta il telefono a sinistra e in basso".
 *  5. Quando il soggetto e' sul punto giusto: riquadro verde, "Centrato...", zoom automatico,
 *     poi la nota sulla luce ("luce bellissima, resta li").
 *
 * Nessuna dipendenza nuova: usa OkHttp, org.json e i sensori Android gia' presenti nel progetto.
 */

import android.content.Context
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.util.Base64
import android.util.Log
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.example.ui.motion.bounceClick
import com.example.ui.motion.rememberIsLifecycleStarted
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.tan

private val FramingYellow = Color(0xFFFED34C)
private val FramingGreen = Color(0xFF4ADE80)

// ---------------------------------------------------------------------------
// Modelli
// ---------------------------------------------------------------------------

enum class FramingPhase { IDLE, SCANNING, GUIDING, ALIGNED }

enum class FramingTone { INFO, WORKING, GOOD }

/** Risposta dell'AI. Tutte le coordinate sono normalizzate 0..1 rispetto al mirino. */
data class FramingResult(
    val label: String,
    val kind: String,          // landscape | person | group | animal | food | architecture | object
    val box: Rect?,            // null = nessun soggetto chiaro
    val idealCenter: Offset,   // dove dovrebbe stare il centro del soggetto (regola dei terzi)
    val idealFill: Float,      // quanta altezza del fotogramma dovrebbe occupare il soggetto
    val lightNote: String,
    val poseTip: String?
)

private class FramingText(private val ita: Boolean) {
    val finding get() = if (ita) "Cerco l'inquadratura..." else "Finding your shot..."
    val noSubject get() = if (ita) "Avvicinati a un soggetto" else "Move closer to a subject"
    val centered get() = if (ita) "Centrato — sistemo l'inquadratura..." else "Centered — framing up..."
    val framing get() = if (ita) "Rifinisco lo scatto..." else "Framing your shot..."
    val offline get() = if (ita) "AI non raggiungibile, riprovo..." else "AI unreachable, retrying..."
    val noKey get() = if (ita) "Manca la chiave Gemini per la scansione AI" else "Add your Gemini key to use AI scan"
    val noKeyNotice get() = if (ita) "Chiave Gemini non impostata: uso il riconoscimento offline" else "Gemini key missing: using offline detection"
    val offlineNotice get() = if (ita) "AI non raggiungibile: uso il riconoscimento offline" else "AI unreachable: using offline detection"

    fun offlineNoticeWithCode(code: String?): String {
        val c = if (!code.isNullOrBlank()) " ($code)" else ""
        return if (ita) "AI non raggiungibile$c: uso il riconoscimento offline"
               else "AI unreachable$c: using offline detection"
    }

    fun move(left: Boolean, right: Boolean, up: Boolean, down: Boolean): String {
        val parts = ArrayList<String>()
        if (left) parts += if (ita) "a sinistra" else "left"
        if (right) parts += if (ita) "a destra" else "right"
        if (up) parts += if (ita) "in alto" else "up"
        if (down) parts += if (ita) "in basso" else "down"
        val joined = parts.joinToString(if (ita) " e " else " & ")
        return if (ita) "Sposta il telefono $joined" else "Move your phone $joined"
    }
}

// ---------------------------------------------------------------------------
// Chiamata a Gemini: riconosce il soggetto e restituisce riquadro + indicazioni
// ---------------------------------------------------------------------------

object SceneFramingService {
    private const val TAG = "SceneFraming"

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun offline(bitmap: Bitmap): FramingResult? = withContext(Dispatchers.Default) {
        try {
            val detected = OfflineSubjectDetector.detect(bitmap)
            if (!detected.found || detected.box.width <= 0.01f || detected.box.height <= 0.01f) {
                return@withContext null
            }
            val b = detected.box
            val isPerson = detected.label.equals("Persona", ignoreCase = true) || detected.label.equals("Gruppo", ignoreCase = true)
            FramingResult(
                label = detected.label.lowercase(Locale.getDefault()),
                kind = if (isPerson) "person" else "object",
                box = b,
                idealCenter = Offset(snapThird(b.center.x), snapThird(b.center.y)),
                idealFill = if (isPerson) 0.65f else 0.45f,
                lightNote = "",
                poseTip = null
            )
        } catch (e: Throwable) {
            Log.w(TAG, "offline detection failed: ${e.message}")
            null
        }
    }

    suspend fun analyze(bitmap: Bitmap, apiKey: String, italian: Boolean): Result<FramingResult> =
        withContext(Dispatchers.IO) {
            try {
                if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
                    return@withContext Result.failure<FramingResult>(IllegalStateException("NO_KEY"))
                }

                // Immagine a 640px per bilanciare velocità di upload e precisione dei dettagli
                val maxDim = 640
                val scale = (maxDim.toFloat() / maxOf(bitmap.width, bitmap.height)).coerceAtMost(1f)
                val scaled = if (scale < 1f) {
                    Bitmap.createScaledBitmap(
                        bitmap,
                        (bitmap.width * scale).toInt().coerceAtLeast(1),
                        (bitmap.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                } else bitmap
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 75, out)
                val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)

                val language = if (italian) "Italian" else "English"
                val prompt = """
                    You are a professional photography composition director inside a live camera app (like ShootFramed).
                    Look at this camera frame (portrait) and identify the single best element to frame:
                    - A key subject (person or group, animal, solitary tree, monument, food, architecture, vehicle, object)
                    - OR a striking light effect or reflection (sunset reflection on water/glass, golden hour glow, dramatic beam of light, neon reflections, silhouette).

                    Choose where to place it using the rule of thirds (idealCenterX and idealCenterY = 0.333, 0.5, or 0.667).
                    Leave breathing room in the direction the subject faces or light flows. Use 0.5 only for centered symmetry.

                    If the light is already beautiful or interesting, write a positive lightNote telling them to hold ("Luce stupenda, resta lì" or "Luce ottima, tieni fermo"). If poor/harsh, give a 3-5 word tip.

                    Rules:
                    - box_2d is the tight bounding box of the subject or focal light/reflection element, coordinates normalized to 0-1000 [ymin, xmin, ymax, xmax].
                    - Write subjectLabel, lightNote and poseTip in $language.
                """.trimIndent()

                val schema = JSONObject().apply {
                    put("type", "OBJECT")
                    put("properties", JSONObject().apply {
                        put("subjectLabel", JSONObject().apply {
                            put("type", "STRING")
                            put("description", "2-4 words lowercase subject or light description, e.g. riflesso del tramonto, albero solitario")
                        })
                        put("kind", JSONObject().apply {
                            put("type", "STRING")
                            put("enum", JSONArray(listOf("landscape", "person", "group", "animal", "food", "architecture", "light", "object")))
                        })
                        put("box_2d", JSONObject().apply {
                            put("type", "ARRAY")
                            put("description", "[ymin, xmin, ymax, xmax] coordinates normalized 0-1000")
                            put("items", JSONObject().put("type", "INTEGER"))
                        })
                        put("idealCenterX", JSONObject().apply {
                            put("type", "NUMBER")
                            put("description", "Rule of thirds target X: 0.333, 0.5, or 0.667")
                        })
                        put("idealCenterY", JSONObject().apply {
                            put("type", "NUMBER")
                            put("description", "Rule of thirds target Y: 0.333, 0.5, or 0.667")
                        })
                        put("idealFill", JSONObject().apply {
                            put("type", "NUMBER")
                            put("description", "Target fraction of frame height to fill, 0.25 to 0.85")
                        })
                        put("lightNote", JSONObject().apply {
                            put("type", "STRING")
                            put("description", "Short note about the light, e.g. Luce stupenda, resta lì")
                        })
                        put("poseTip", JSONObject().apply {
                            put("type", "STRING")
                            put("description", "Short pose suggestion if person, or empty string")
                        })
                    })
                    put("required", JSONArray(listOf("subjectLabel", "kind", "box_2d", "idealCenterX", "idealCenterY", "idealFill", "lightNote")))
                }

                val responseText = GeminiClient.generate(client, apiKey, GeminiModels.visionFast) { model ->
                    JSONObject().apply {
                        put("contents", JSONArray().put(JSONObject().apply {
                            put("parts", JSONArray().apply {
                                put(JSONObject().put("text", prompt))
                                put(JSONObject().put("inlineData", JSONObject().apply {
                                    put("mimeType", "image/jpeg")
                                    put("data", b64)
                                }))
                            })
                        }))
                        put("generationConfig", JSONObject().apply {
                            put("responseMimeType", "application/json")
                            put("responseSchema", schema)
                            GeminiModels.thinkingConfig(model)?.let { put("thinkingConfig", it) }
                        })
                    }
                }

                val raw = JSONObject(responseText)
                    .getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts").getJSONObject(0)
                    .getString("text")
                    .trim()
                    .removePrefix("```json").removePrefix("```").removeSuffix("```").trim()

                Result.success(parse(JSONObject(raw)))
            } catch (e: Exception) {
                Log.w(TAG, "analyze failed: ${e.message}")
                Result.failure<FramingResult>(e)
            }
        }

    private fun parse(j: JSONObject): FramingResult {
        val arr = j.optJSONArray("box_2d")
        val box: Rect? = if (arr != null && arr.length() == 4) {
            val ymin = (arr.optDouble(0).toFloat() / 1000f).coerceIn(0f, 1f)
            val xmin = (arr.optDouble(1).toFloat() / 1000f).coerceIn(0f, 1f)
            val ymax = (arr.optDouble(2).toFloat() / 1000f).coerceIn(0f, 1f)
            val xmax = (arr.optDouble(3).toFloat() / 1000f).coerceIn(0f, 1f)
            if (!ymin.isNaN() && !xmin.isNaN() && xmax > xmin + 0.03f && ymax > ymin + 0.03f) {
                Rect(xmin, ymin, xmax, ymax)
            } else null
        } else null

        val pose = if (j.isNull("poseTip")) null
        else j.optString("poseTip").trim().takeIf { it.isNotEmpty() && it != "null" }

        return FramingResult(
            label = j.optString("subjectLabel", "").trim(),
            kind = j.optString("kind", "object"),
            box = box,
            idealCenter = Offset(
                snapThird(j.optDouble("idealCenterX", 0.5).toFloat()),
                snapThird(j.optDouble("idealCenterY", 0.5).toFloat())
            ),
            idealFill = j.optDouble("idealFill", 0.5).toFloat().coerceIn(0.25f, 0.85f),
            lightNote = j.optString("lightNote", "").trim(),
            poseTip = pose
        )
    }

    private fun snapThird(v: Float): Float {
        val options = floatArrayOf(1f / 3f, 0.5f, 2f / 3f)
        var best = options[1]
        for (o in options) if (abs(o - v) < abs(best - v)) best = o
        return best
    }
}

// ---------------------------------------------------------------------------
// Sensori: giroscopio (per agganciare il riquadro al soggetto) + livella (orizzonte)
// ---------------------------------------------------------------------------

class DeviceMotionTracker(context: Context) : SensorEventListener {
    private val sm = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val gyro: Sensor? = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val accel: Sensor? = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    /** Radianti accumulati: positivo = fotocamera girata a sinistra. */
    var yaw = 0f
        private set

    /** Radianti accumulati: positivo = fotocamera inclinata verso l'alto. */
    var pitch = 0f
        private set

    /** Inclinazione laterale in gradi (0 = telefono dritto). */
    var rollDeg by mutableFloatStateOf(0f)
        private set

    private var started = false
    private var lastNs = 0L
    private var gx = 0f
    private var gy = 9.8f

    fun start() {
        if (started) return
        started = true
        lastNs = 0L
        gyro?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        accel?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    fun stop() {
        if (!started) return
        started = false
        sm.unregisterListener(this)
    }

    override fun onSensorChanged(e: SensorEvent) {
        when (e.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> {
                if (lastNs != 0L) {
                    val dt = (e.timestamp - lastNs) * 1e-9f
                    if (dt > 0f && dt < 0.2f) {
                        pitch += e.values[0] * dt
                        yaw += e.values[1] * dt
                    }
                }
                lastNs = e.timestamp
            }
            Sensor.TYPE_ACCELEROMETER -> {
                gx = gx * 0.85f + e.values[0] * 0.15f
                gy = gy * 0.85f + e.values[1] * 0.15f
                val deg = Math.toDegrees(atan2((-gx).toDouble(), gy.toDouble())).toFloat()
                if (abs(deg - rollDeg) > 0.15f) rollDeg = deg
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}

// ---------------------------------------------------------------------------
// Controller: la "macchina a stati" della scansione
// ---------------------------------------------------------------------------

@Stable
class SceneFramingController(context: Context, private val scope: CoroutineScope) {

    // --- da collegare a CameraScreen (vedi rememberSceneFramingController) ---
    var grabFrame: () -> Bitmap? = { null }
    var getZoom: () -> Float = { 1f }
    var setZoom: (Float) -> Unit = {}
    var apiKey: String = ""
    var notice: (String) -> Unit = {}

    /** Campo visivo (gradi) a zoom 1.0 in verticale: larghezza e altezza del mirino. Da tarare. */
    var fovWidthDeg1x = 52f
    var fovHeightDeg1x = 66f

    // --- stato letto dall'interfaccia ---
    var phase by mutableStateOf(FramingPhase.IDLE)
        private set
    var status by mutableStateOf<String?>(null)
        private set
    var tone by mutableStateOf(FramingTone.INFO)
        private set
    var label by mutableStateOf<String?>(null)
        private set
    var box by mutableStateOf<Rect?>(null)
        private set
    var target by mutableStateOf<Offset?>(null)
        private set
    var boxLocked by mutableStateOf(false)
        private set
    var poseTip by mutableStateOf<String?>(null)
        private set

    val motion = DeviceMotionTracker(context)

    private val italian = Locale.getDefault().language == "it"
    private val text = FramingText(italian)

    private class Anchor(
        val rect: Rect,
        val yaw: Float,
        val pitch: Float,
        val zoom: Float,
        val target: Offset,
        val fill: Float,
        val light: String,
        val pose: String?
    )

    private var anchor: Anchor? = null
    private var job: Job? = null

    /** Un tocco: parte / si ferma / (da ALIGNED) riparte con una nuova scena. */
    fun toggle() {
        when (phase) {
            FramingPhase.IDLE, FramingPhase.ALIGNED -> start()
            else -> stop()
        }
    }

    fun start() {
        job?.cancel()
        clearState()
        job = scope.launch { runSession() }
    }

    fun stop() {
        job?.cancel()
        job = null
        motion.stop()
        clearState()
        phase = FramingPhase.IDLE
    }

    fun release() = stop()

    private fun clearState() {
        anchor = null
        status = null
        tone = FramingTone.INFO
        label = null
        box = null
        target = null
        boxLocked = false
        poseTip = null
    }

    private fun setStatus(t: String?, newTone: FramingTone) {
        if (status != t) status = t
        if (tone != newTone) tone = newTone
    }

    private fun fovRad(deg1x: Float, zoom: Float): Float {
        val half = Math.toRadians(deg1x.toDouble() / 2.0)
        return (2.0 * atan(tan(half) / zoom.toDouble())).toFloat()
    }

    private fun edgeLimit(edge: Float): Float {
        val d = abs(edge - 0.5f)
        return if (d < 0.001f) Float.MAX_VALUE else 0.47f / d
    }

    private suspend fun runSession() {
        coroutineScope {
            motion.start()
            phase = FramingPhase.SCANNING
            setStatus(text.finding, FramingTone.WORKING)

            val sessionStart = SystemClock.elapsedRealtime()
            var lastSubjectAt = sessionStart
            var finishing = false
            var failures = 0
            var lastErrorCode: String? = null

            // 1) Ciclo di analisi a ritmo controllato con fallback offline
            var offlineFallback = apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY"
            var notifiedNoKey = false
            var notifiedOffline = false
            var rateLimitedUntil = 0L

            val analysis = launch {
                while (isActive && !finishing) {
                    val bmp = try { grabFrame() } catch (t: Throwable) { null }
                    if (bmp == null) {
                        delay(400)
                        continue
                    }
                    val yaw0 = motion.yaw
                    val pitch0 = motion.pitch
                    val zoom0 = getZoom().coerceAtLeast(0.1f)
                    val now = SystemClock.elapsedRealtime()

                    val isKeyMissing = apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY"
                    if (isKeyMissing) {
                        if (!notifiedNoKey) {
                            notifiedNoKey = true
                            notice(text.noKeyNotice)
                        }
                        offlineFallback = true
                    }

                    var result: FramingResult? = null
                    var delayMs = 3500L

                    if (!offlineFallback && now >= rateLimitedUntil) {
                        val res = withContext(Dispatchers.Default) {
                            SceneFramingService.analyze(bmp, apiKey, italian)
                        }
                        if (finishing || !isActive) break

                        if (res.isSuccess) {
                            failures = 0
                            lastErrorCode = null
                            result = res.getOrNull()
                            delayMs = 3500L
                        } else {
                            val ex = res.exceptionOrNull()
                            val msg = ex?.message ?: ""
                            Log.w("SceneFraming", "Gemini error: $msg")
                            val httpCode = Regex("""\b(?:HTTP\s*)?([45]\d\d)\b""").find(msg)?.groupValues?.get(1)
                                ?: if (msg.contains("429")) "429" else null
                            if (httpCode != null) {
                                lastErrorCode = "HTTP $httpCode"
                            }
                            if (msg.contains("429")) {
                                failures++
                                rateLimitedUntil = SystemClock.elapsedRealtime() + 15_000L
                                delayMs = 15_000L
                                if (failures >= 2 && !notifiedOffline) {
                                    notifiedOffline = true
                                    notice(text.offlineNoticeWithCode(lastErrorCode ?: "HTTP 429"))
                                }
                            } else if (msg == "NO_KEY") {
                                if (!notifiedNoKey) {
                                    notifiedNoKey = true
                                    notice(text.noKeyNotice)
                                }
                                offlineFallback = true
                                delayMs = 600L
                            } else {
                                failures++
                                delayMs = 4000L
                                if (failures >= 2 && !notifiedOffline) {
                                    notifiedOffline = true
                                    notice(text.offlineNoticeWithCode(lastErrorCode))
                                }
                            }
                            result = SceneFramingService.offline(bmp)
                        }
                    } else {
                        result = SceneFramingService.offline(bmp)
                        delayMs = if (now < rateLimitedUntil) 800L else 600L
                    }

                    if (finishing || !isActive) break

                    if (result != null && result.box != null) {
                        lastSubjectAt = SystemClock.elapsedRealtime()
                        anchor = Anchor(
                            rect = result.box,
                            yaw = yaw0,
                            pitch = pitch0,
                            zoom = zoom0,
                            target = result.idealCenter,
                            fill = result.idealFill,
                            light = result.lightNote,
                            pose = result.poseTip
                        )
                        label = result.label.ifBlank { null }
                        target = result.idealCenter
                        poseTip = result.poseTip
                        phase = FramingPhase.GUIDING
                    } else {
                        val lost = SystemClock.elapsedRealtime() - lastSubjectAt > 5000L
                        if (lost) {
                            anchor = null
                            box = null
                            label = null
                            target = null
                            boxLocked = false
                            phase = FramingPhase.SCANNING
                            setStatus(text.noSubject, FramingTone.WORKING)
                        } else if (anchor == null) {
                            setStatus(text.finding, FramingTone.WORKING)
                        }
                    }

                    delay(delayMs)
                }
            }

            // 2) Ciclo "ad ogni fotogramma": aggancia il riquadro col giroscopio e calcola le indicazioni
            var lastFrameNs = 0L
            var alignedMs = 0L
            val tol = 0.07f
            while (isActive) {
                val nowNs = withFrameNanos { it }
                val dtMs = if (lastFrameNs == 0L) 16L else ((nowNs - lastFrameNs) / 1_000_000L).coerceAtMost(100L)
                lastFrameNs = nowNs

                val a = anchor
                if (a == null) {
                    if (SystemClock.elapsedRealtime() - sessionStart > 30_000L && phase == FramingPhase.SCANNING) {
                        stop()
                        return@coroutineScope
                    }
                    continue
                }

                // dove si trova ORA il soggetto: posizione al momento dell'analisi + movimento del telefono
                val zoomNow = getZoom().coerceAtLeast(0.1f)
                val hFov = fovRad(fovWidthDeg1x, zoomNow)
                val vFov = fovRad(fovHeightDeg1x, zoomNow)
                val dx = tan(motion.yaw - a.yaw) / (2f * tan(hFov / 2f))
                val dy = tan(motion.pitch - a.pitch) / (2f * tan(vFov / 2f))
                val s = zoomNow / a.zoom
                val cx = 0.5f + (a.rect.center.x - 0.5f) * s + dx
                val cy = 0.5f + (a.rect.center.y - 0.5f) * s + dy
                val hw = a.rect.width * s / 2f
                val hh = a.rect.height * s / 2f
                val desired = Rect(cx - hw, cy - hh, cx + hw, cy + hh)

                val cur = box
                val live = if (cur == null) desired else {
                    val k = 0.35f // morbidezza del movimento del riquadro
                    Rect(
                        cur.left + (desired.left - cur.left) * k,
                        cur.top + (desired.top - cur.top) * k,
                        cur.right + (desired.right - cur.right) * k,
                        cur.bottom + (desired.bottom - cur.bottom) * k
                    )
                }
                box = live

                val ex = live.center.x - a.target.x
                val ey = live.center.y - a.target.y
                val okX = abs(ex) < tol
                val okY = abs(ey) < tol

                if (okX && okY) alignedMs += dtMs else alignedMs = 0L
                boxLocked = okX && okY

                if (okX && okY) {
                    setStatus(text.centered, FramingTone.GOOD)
                } else {
                    // soggetto a sinistra del punto giusto -> sposta il telefono a sinistra, e cosi' via
                    setStatus(
                        text.move(left = ex < -tol, right = ex > tol, up = ey < -tol, down = ey > tol),
                        FramingTone.WORKING
                    )
                }

                if (alignedMs >= 500L) {
                    finishing = true
                    break
                }
            }

            analysis.cancelAndJoin()
            if (!isActive) return@coroutineScope
            val a = anchor ?: return@coroutineScope

            // 3) Finale: zoom automatico + nota sulla luce
            boxLocked = true
            setStatus(text.centered, FramingTone.GOOD)
            delay(650)

            val liveBox = box ?: a.rect
            val boxH = liveBox.height.coerceAtLeast(0.05f)
            var factor = (a.fill / boxH).coerceIn(1f, 3f)
            // non zoomare mai oltre il punto in cui il soggetto uscirebbe dall'inquadratura
            val limit = minOf(
                edgeLimit(liveBox.left), edgeLimit(liveBox.right),
                edgeLimit(liveBox.top), edgeLimit(liveBox.bottom)
            )
            factor = minOf(factor, limit)
            if (factor > 1.15f) {
                setStatus(text.framing, FramingTone.GOOD)
                setZoom(getZoom() * factor)
                delay(1000)
            }

            phase = FramingPhase.ALIGNED
            boxLocked = true
            setStatus(a.light.ifBlank { null }, FramingTone.GOOD)

            // dopo un po' l'assistente si spegne da solo (risparmia batteria e dati)
            delay(25_000)
            stop()
        }
    }
}

@Composable
fun rememberSceneFramingController(
    grabFrame: () -> Bitmap?,
    getZoom: () -> Float,
    setZoom: (Float) -> Unit,
    apiKey: String
): SceneFramingController {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember { SceneFramingController(context.applicationContext, scope) }
    SideEffect {
        controller.grabFrame = grabFrame
        controller.getZoom = getZoom
        controller.setZoom = setZoom
        controller.apiKey = apiKey
    }
    DisposableEffect(controller) {
        onDispose { controller.release() }
    }
    return controller
}

// ---------------------------------------------------------------------------
// Interfaccia
// ---------------------------------------------------------------------------

/**
 * Da mettere SOPRA l'anteprima, nello stesso Box del mirino (stesse dimensioni):
 * griglia dei terzi con i punti gialli, livella, riquadro del soggetto con etichetta.
 */
@Composable
fun SceneFramingOverlay(controller: SceneFramingController, modifier: Modifier = Modifier) {
    val phase = controller.phase
    if (phase == FramingPhase.IDLE) return

    val isStarted = rememberIsLifecycleStarted()
    val pulse = if (isStarted) {
        val infinite = rememberInfiniteTransition(label = "framingPulse")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Restart),
            label = "pulse"
        ).value
    } else {
        0f
    }
    val boxColor by animateColorAsState(
        targetValue = if (controller.boxLocked) FramingGreen else FramingYellow,
        animationSpec = tween(250),
        label = "boxColor"
    )
    val boxAlpha by animateFloatAsState(
        targetValue = if ((phase == FramingPhase.GUIDING || phase == FramingPhase.ALIGNED) && controller.box != null) 1f else 0f,
        animationSpec = tween(220),
        label = "boxAlpha"
    )
    val lineColor = Color.White.copy(alpha = 0.22f)

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val hair = 1.dp.toPx()

            // griglia dei terzi
            for (i in 1..2) {
                drawLine(lineColor, Offset(w * i / 3f, 0f), Offset(w * i / 3f, h), hair)
                drawLine(lineColor, Offset(0f, h * i / 3f), Offset(w, h * i / 3f), hair)
            }

            // punti di forza (quello consigliato dall'AI pulsa)
            val tgt = controller.target
            for (ix in 1..2) {
                for (iy in 1..2) {
                    val c = Offset(w * ix / 3f, h * iy / 3f)
                    val isTarget = tgt != null &&
                        abs(tgt.x - ix / 3f) < 0.05f && abs(tgt.y - iy / 3f) < 0.05f
                    drawCircle(FramingYellow, radius = if (isTarget) 5.dp.toPx() else 3.dp.toPx(), center = c)
                    if (isTarget) {
                        drawCircle(
                            color = FramingYellow.copy(alpha = 0.55f * (1f - pulse)),
                            radius = 8.dp.toPx() + pulse * 10.dp.toPx(),
                            center = c,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
                }
            }

            // livella: resta orizzontale rispetto al mondo, verde quando sei dritto
            val roll = controller.motion.rollDeg
            val levelColor = if (abs(roll) < 1.5f) FramingGreen else FramingYellow
            val center = Offset(w / 2f, h / 2f)
            rotate(degrees = -roll, pivot = center) {
                drawLine(
                    color = levelColor,
                    start = Offset(center.x - 60.dp.toPx(), center.y),
                    end = Offset(center.x + 60.dp.toPx(), center.y),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            drawLine(levelColor, Offset(center.x - 7.dp.toPx(), center.y), Offset(center.x + 7.dp.toPx(), center.y), 1.5.dp.toPx())
            drawLine(levelColor, Offset(center.x, center.y - 7.dp.toPx()), Offset(center.x, center.y + 7.dp.toPx()), 1.5.dp.toPx())

            // riquadro del soggetto: angoli arrotondati con 4 staffe agli angoli
            val b = controller.box
            if (b != null && boxAlpha > 0.01f) {
                val topLeft = Offset(b.left * w, b.top * h)
                val sz = Size(b.width * w, b.height * h)
                val x = topLeft.x
                val y = topLeft.y
                val width = sz.width
                val height = sz.height

                // Riquadro ad angoli arrotondati (sfondo tenue + contorno sottile)
                drawRoundRect(
                    color = boxColor.copy(alpha = 0.08f * boxAlpha),
                    topLeft = topLeft,
                    size = sz,
                    cornerRadius = CornerRadius(14.dp.toPx())
                )
                drawRoundRect(
                    color = boxColor.copy(alpha = 0.40f * boxAlpha),
                    topLeft = topLeft,
                    size = sz,
                    cornerRadius = CornerRadius(14.dp.toPx()),
                    style = Stroke(width = 1.2.dp.toPx())
                )

                // 4 staffe marcate agli angoli
                val bracketLen = minOf(width * 0.28f, height * 0.28f, 26.dp.toPx())
                val r = 14.dp.toPx().coerceAtMost(bracketLen)
                val bracketStroke = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)

                // Staffa Alto-Sinistra
                val pathTL = androidx.compose.ui.graphics.Path().apply {
                    moveTo(x + bracketLen, y)
                    lineTo(x + r, y)
                    quadraticTo(x, y, x, y + r)
                    lineTo(x, y + bracketLen)
                }
                drawPath(pathTL, color = boxColor.copy(alpha = boxAlpha), style = bracketStroke)

                // Staffa Alto-Destra
                val pathTR = androidx.compose.ui.graphics.Path().apply {
                    moveTo(x + width - bracketLen, y)
                    lineTo(x + width - r, y)
                    quadraticTo(x + width, y, x + width, y + r)
                    lineTo(x + width, y + bracketLen)
                }
                drawPath(pathTR, color = boxColor.copy(alpha = boxAlpha), style = bracketStroke)

                // Staffa Basso-Sinistra
                val pathBL = androidx.compose.ui.graphics.Path().apply {
                    moveTo(x, y + height - bracketLen)
                    lineTo(x, y + height - r)
                    quadraticTo(x, y + height, x + r, y + height)
                    lineTo(x + bracketLen, y + height)
                }
                drawPath(pathBL, color = boxColor.copy(alpha = boxAlpha), style = bracketStroke)

                // Staffa Basso-Destra
                val pathBR = androidx.compose.ui.graphics.Path().apply {
                    moveTo(x + width, y + height - bracketLen)
                    lineTo(x + width, y + height - r)
                    quadraticTo(x + width, y + height, x + width - r, y + height)
                    lineTo(x + width - bracketLen, y + height)
                }
                drawPath(pathBR, color = boxColor.copy(alpha = boxAlpha), style = bracketStroke)
            }
        }

        // etichetta in una "chip" sotto il riquadro ("albero solitario")
        val label = controller.label
        if (label != null && boxAlpha > 0.01f) {
            Text(
                text = label,
                color = boxColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                        val b = controller.box
                        val cx = (b?.center?.x ?: 0.5f) * constraints.maxWidth
                        val top = (b?.bottom ?: 0.5f) * constraints.maxHeight + 8.dp.roundToPx()
                        val x = (cx - p.width / 2f).toInt()
                            .coerceIn(0, (constraints.maxWidth - p.width).coerceAtLeast(0))
                        val y = top.toInt()
                            .coerceIn(0, (constraints.maxHeight - p.height).coerceAtLeast(0))
                        layout(constraints.maxWidth, constraints.maxHeight) { p.place(x, y) }
                    }
                    .alpha(boxAlpha)
                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(50))
                    .border(1.dp, boxColor.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

/** Testo di stato sopra le pillole delle lenti: grigio / giallo (sto lavorando) / verde (ok). */
@Composable
fun SceneFramingStatus(controller: SceneFramingController, modifier: Modifier = Modifier) {
    val color by animateColorAsState(
        targetValue = when (controller.tone) {
            FramingTone.INFO -> Color.White.copy(alpha = 0.5f)
            FramingTone.WORKING -> FramingYellow
            FramingTone.GOOD -> FramingGreen
        },
        animationSpec = tween(250),
        label = "statusColor"
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Crossfade(targetState = controller.status, label = "statusText") { t ->
            if (t != null) {
                Text(
                    text = t,
                    color = color,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            }
        }
        val tip = controller.poseTip
        AnimatedVisibility(
            visible = tip != null && controller.phase == FramingPhase.ALIGNED,
            enter = fadeIn(tween(250)) + scaleIn(initialScale = 0.95f),
            exit = fadeOut(tween(150))
        ) {
            Text(
                text = tip ?: "",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 2.dp)
            )
        }
    }
}

/**
 * Pulsante ✦ (giallo) -> ✕ (annulla, mentre cerca) -> ↻ (nuova scansione, a inquadratura pronta).
 * Stessa forma a capsula del vecchio AiPoseSparkleButton, quindi non sposta nulla nel layout.
 */
@Composable
fun FramingSparkleButton(
    phase: FramingPhase,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val phaseColor = when (phase) {
        FramingPhase.IDLE -> FramingYellow
        FramingPhase.SCANNING, FramingPhase.GUIDING -> Color.White
        FramingPhase.ALIGNED -> FramingGreen
    }
    val targetTintAlpha = when (phase) {
        FramingPhase.IDLE -> 0.18f
        FramingPhase.SCANNING, FramingPhase.GUIDING -> 0.10f
        FramingPhase.ALIGNED -> 0.22f
    }
    val tintAlpha by animateFloatAsState(targetTintAlpha, tween(250), label = "sparkleTintAlpha")

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(34.dp)
            .width(76.dp)
            .bounceClick(pressedScale = 0.88f) { onClick() }
            .clip(RoundedCornerShape(percent = 50))
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.16f),
                        phaseColor.copy(alpha = tintAlpha),
                        Color.White.copy(alpha = 0.04f)
                    )
                )
            )
            .border(
                1.2.dp,
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.55f),
                        phaseColor.copy(alpha = 0.35f),
                        Color.White.copy(alpha = 0.10f)
                    )
                ),
                RoundedCornerShape(percent = 50)
            )
    ) {
        AnimatedContent(
            targetState = phase,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(initialScale = 0.7f, animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f))) togetherWith
                    (fadeOut(tween(120)) + scaleOut(targetScale = 0.7f))
            },
            label = "framingIcon"
        ) { p ->
            when (p) {
                FramingPhase.IDLE -> Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "Scansione AI",
                    tint = FramingYellow,
                    modifier = Modifier.size(20.dp)
                )
                FramingPhase.SCANNING, FramingPhase.GUIDING -> Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Annulla scansione",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                FramingPhase.ALIGNED -> Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Nuova scansione",
                    tint = FramingGreen,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
