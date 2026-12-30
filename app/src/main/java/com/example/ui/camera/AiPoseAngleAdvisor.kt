package com.example.ui.camera

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.objects.DetectedObject
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

import com.example.ui.motion.BouncyIconButton
import com.example.ui.motion.bounceClick
import com.example.ui.motion.perfShadow
import com.example.ui.motion.pulse
import com.example.ui.motion.rememberIsLifecycleStarted

enum class VisualCueType {
    TILT_UP,
    TILT_DOWN,
    MOVE_LEFT,
    MOVE_RIGHT,
    EYE_LEVEL,
    STEP_BACK,
    STEP_CLOSER,
    NONE
}

data class AiPoseAdvice(
    val quickTip: String,
    val angleAdvice: String,
    val poseAdvice: String,
    val lightingAdvice: String,
    val score: Int = 85,
    val subjectType: String = "Soggetto",
    val visualCue: VisualCueType = VisualCueType.NONE,
    val isFallback: Boolean = false
)

data class AiFramingResult(
    val found: Boolean,
    val label: String,
    val box: androidx.compose.ui.geometry.Rect // normalizzato 0..1
)

data class AiFramingGuide(
    val text: String,
    val cue: VisualCueType,
    val aligned: Boolean,
    val zoomMultiplier: Float
)

fun computeFramingGuide(box: androidx.compose.ui.geometry.Rect): AiFramingGuide {
    val tol = 0.06f
    val tx = if (box.center.x < 0.5f) 1f / 3f else 2f / 3f   // terzo più vicino
    val ty = 0.5f
    val dx = box.center.x - tx
    val dy = box.center.y - ty
    val area = box.width * box.height
    val zoomMul = if (area < 0.12f)
        kotlin.math.sqrt(0.2f / area.coerceAtLeast(0.01f)).coerceIn(1f, 2f) else 1f

    // soggetto a sinistra del punto target -> muovi il telefono a sinistra (e viceversa)
    val horiz = when { dx < -tol -> "a sinistra"; dx > tol -> "a destra"; else -> null }
    val vert = when { dy < -tol -> "in alto"; dy > tol -> "in basso"; else -> null }
    val aligned = horiz == null && vert == null

    val text = when {
        aligned && zoomMul > 1.15f -> "Zoom automatico…"
        aligned -> "Inquadratura perfetta"
        else -> "Sposta il telefono " + listOfNotNull(horiz, vert).joinToString(" e ")
    }
    val cue = when {
        horiz == "a sinistra" -> VisualCueType.MOVE_LEFT
        horiz == "a destra" -> VisualCueType.MOVE_RIGHT
        vert == "in alto" -> VisualCueType.TILT_UP
        vert == "in basso" -> VisualCueType.TILT_DOWN
        else -> VisualCueType.NONE
    }
    return AiFramingGuide(text, cue, aligned, zoomMul)
}

@Composable
fun AiSubjectFrameOverlay(
    box: androidx.compose.ui.geometry.Rect,
    label: String,
    aligned: Boolean,
    modifier: Modifier = Modifier
) {
    val color by animateColorAsState(
        if (aligned) Color(0xFF4CD964) else Color(0xFFFED34C),
        tween(250), label = "frame_color"
    )
    val spec = tween<Float>(350, easing = FastOutSlowInEasing)
    val l by animateFloatAsState(box.left, spec, label = "fl")
    val t by animateFloatAsState(box.top, spec, label = "ft")
    val r by animateFloatAsState(box.right, spec, label = "fr")
    val b by animateFloatAsState(box.bottom, spec, label = "fb")

    BoxWithConstraints(modifier) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        Canvas(Modifier.fillMaxSize()) {
            drawRoundRect(
                color = color,
                topLeft = androidx.compose.ui.geometry.Offset(l * size.width, t * size.height),
                size = androidx.compose.ui.geometry.Size((r - l) * size.width, (b - t) * size.height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx()),
                style = Stroke(width = 3.dp.toPx())
            )
        }
        Box(
            Modifier
                .offset { androidx.compose.ui.unit.IntOffset((l * w).toInt(), (b * h).toInt() + 8.dp.roundToPx()) }
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(label, color = color, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

private suspend fun <T> com.google.android.gms.tasks.Task<T>.awaitResult(): T =
    kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener { cont.resumeWithException(it) }
    }

/** Rilevamento soggetto on-device: nessuna chiave, nessuna rete. */
object OfflineSubjectDetector {
    private const val TAG = "OfflineSubjectDetector"

    private val faceDetector by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .build()
        )
    }
    private val objectDetector by lazy {
        ObjectDetection.getClient(
            ObjectDetectorOptions.Builder()
                .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
                .enableClassification()
                .build()
        )
    }

    suspend fun detect(source: Bitmap): AiFramingResult = withContext(Dispatchers.Default) {
        val none = AiFramingResult(false, "", androidx.compose.ui.geometry.Rect(0f, 0f, 0f, 0f))
        try {
            val scale = (640f / maxOf(source.width, source.height)).coerceAtMost(1f)
            val bmp = if (scale < 1f) Bitmap.createScaledBitmap(
                source,
                (source.width * scale).toInt().coerceAtLeast(1),
                (source.height * scale).toInt().coerceAtLeast(1), true
            ) else source
            val w = bmp.width.toFloat()
            val h = bmp.height.toFloat()
            val image = InputImage.fromBitmap(bmp, 0)

            // 1) Volti -> persona / gruppo (riquadro allargato fino al busto)
            val faces = try {
                faceDetector.process(image).awaitResult()
            } catch (e: Exception) {
                emptyList<Face>()
            }
            val face = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
            if (face != null) {
                val b = face.boundingBox
                return@withContext AiFramingResult(
                    true,
                    if (faces.size > 1) "Gruppo" else "Persona",
                    normalizedRect(
                        b.left - b.width() * 0.4f, b.top - b.height() * 0.5f,
                        b.right + b.width() * 0.4f, b.bottom + b.height() * 1.3f, w, h
                    )
                )
            }

            // 2) Oggetti
            val objs = try {
                objectDetector.process(image).awaitResult()
            } catch (e: Exception) {
                emptyList<DetectedObject>()
            }
            val obj = objs.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
                ?: return@withContext none
            val b = obj.boundingBox
            val label = when (obj.labels.maxByOrNull { it.confidence }?.text) {
                "Fashion good" -> "Abbigliamento"
                "Food" -> "Cibo"
                "Home good" -> "Oggetto"
                "Place" -> "Luogo"
                "Plant" -> "Pianta"
                else -> "Soggetto"
            }
            AiFramingResult(
                true, label,
                normalizedRect(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(), w, h)
            )
        } catch (e: Exception) {
            Log.e(TAG, "offline detect error", e)
            none
        }
    }

    private fun normalizedRect(l: Float, t: Float, r: Float, b: Float, w: Float, h: Float) =
        androidx.compose.ui.geometry.Rect(
            left = (l / w).coerceIn(0f, 1f), top = (t / h).coerceIn(0f, 1f),
            right = (r / w).coerceIn(0f, 1f), bottom = (b / h).coerceIn(0f, 1f)
        )
}

@Composable
fun AiFramingHint(text: String, aligned: Boolean, modifier: Modifier = Modifier) {
    val color by animateColorAsState(
        if (aligned) Color(0xFF4CD964) else Color(0xFFFED34C), label = "hint_color"
    )
    Text(
        text, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center, modifier = modifier
    )
}

object AiPoseAdvisorService {
    private const val TAG = "AiPoseAdvisor"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun analyzeFrame(
        bitmap: Bitmap,
        apiKey: String
    ): Result<AiPoseAdvice> = withContext(Dispatchers.IO) {
        try {
            if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
                Log.w(TAG, "Gemini API key is missing or placeholder. Providing smart photography heuristic.")
                return@withContext Result.success(getSmartHeuristicAdvice(bitmap))
            }

            // Downsample bitmap for fast transmission (max 720px)
            val maxDim = 720
            val scale = (maxDim.toFloat() / maxOf(bitmap.width, bitmap.height)).coerceAtMost(1.0f)
            val scaledBitmap = if (scale < 1.0f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                bitmap
            }

            val outputStream = ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 78, outputStream)
            val base64Image = Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)

            val prompt = """
                Sei un acclamato direttore della fotografia e posing coach professionista.
                Osserva con attenzione questo fotogramma inquadrato dalla fotocamera dello smartphone.
                Analizza la composizione, i soggetti (persone, animali, cibo, paesaggi o oggetti), la prospettiva, l'angolazione e l'illuminazione.
                Fornisci consigli immediati, specifici ed efficaci per scattare una foto straordinaria.

                Rispondi ESCLUSIVAMENTE con un oggetto JSON valido con questa struttura esatta:
                {
                  "subjectType": "Ritratto / Gruppo / Paesaggio / Oggetto / Selfie / Architettura",
                  "score": 82,
                  "quickTip": "Un consiglio d'oro sintetico ed efficace di 1 frase",
                  "angleAdvice": "Indicazione precisa su altezza e inclinazione della fotocamera (es. abbassa all'altezza del torace, inclina verso l'alto)",
                  "poseAdvice": "Indicazione pratica sulla posa del soggetto (o sulla disposizione degli elementi se non ci sono persone)",
                  "lightingAdvice": "Consiglio sulla direzione della luce, ombre e sfondo",
                  "visualCue": "TILT_UP"
                }

                Nota su visualCue: scegli ESATTAMENTE uno tra: "TILT_UP", "TILT_DOWN", "MOVE_LEFT", "MOVE_RIGHT", "EYE_LEVEL", "STEP_BACK", "STEP_CLOSER", "NONE".
                Usa un italiano naturale, incoraggiante e professionale. Non includere blocchi di testo fuori dal JSON.
            """.trimIndent()

            val responseBody = GeminiClient.generate(httpClient, apiKey, GeminiModels.visionSmart) { model ->
                JSONObject().apply {
                    val contentsArray = JSONArray().apply {
                        val contentObj = JSONObject().apply {
                            val partsArray = JSONArray().apply {
                                put(JSONObject().apply {
                                    put("text", prompt)
                                })
                                put(JSONObject().apply {
                                    put("inlineData", JSONObject().apply {
                                        put("mimeType", "image/jpeg")
                                        put("data", base64Image)
                                    })
                                })
                            }
                            put("parts", partsArray)
                        }
                        put(contentObj)
                    }
                    put("contents", contentsArray)
                    put("generationConfig", JSONObject().apply {
                        put("responseMimeType", "application/json")
                        GeminiModels.thinkingConfig(model)?.let { put("thinkingConfig", it) }
                    })
                }
            }

            val respJson = JSONObject(responseBody)
            val candidates = respJson.getJSONArray("candidates")
            val content = candidates.getJSONObject(0).getJSONObject("content")
            val parts = content.getJSONArray("parts")
            val rawText = parts.getJSONObject(0).getString("text")

            val cleanJsonStr = rawText.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            val parsed = JSONObject(cleanJsonStr)
            val cueStr = parsed.optString("visualCue", "NONE").uppercase()
            val visualCue = try {
                VisualCueType.valueOf(cueStr)
            } catch (e: Exception) {
                VisualCueType.NONE
            }

            val advice = AiPoseAdvice(
                quickTip = parsed.optString("quickTip", "Migliora l'inquadratura allineando l'orizzonte e curando la luce."),
                angleAdvice = parsed.optString("angleAdvice", "Mantieni la fotocamera all'altezza degli occhi del soggetto."),
                poseAdvice = parsed.optString("poseAdvice", "Ruota leggermente il busto a 45° per una posa più naturale."),
                lightingAdvice = parsed.optString("lightingAdvice", "Posiziona la sorgente di luce principale di fronte o a tre quarti."),
                score = parsed.optInt("score", 85).coerceIn(40, 100),
                subjectType = parsed.optString("subjectType", "Scena rilevata"),
                visualCue = visualCue,
                isFallback = false
            )

            Result.success(advice)
        } catch (e: Exception) {
            Log.e(TAG, "Error during AI pose analysis", e)
            Result.success(getSmartHeuristicAdvice(bitmap, note = e.localizedMessage ?: "Connessione"))
        }
    }

    private fun getSmartHeuristicAdvice(bitmap: Bitmap, note: String? = null): AiPoseAdvice {
        val isPortrait = bitmap.height > bitmap.width
        val aspect = if (isPortrait) "verticale" else "orizzontale"
        val quickTip = if (isPortrait) {
            "Abbassa la fotocamera all'altezza del petto o vita per dare slancio ed eleganza al soggetto."
        } else {
            "Applica la Regola dei Terzi posizionando il punto focale lungo una delle linee guida laterali."
        }

        return AiPoseAdvice(
            quickTip = quickTip,
            angleAdvice = if (isPortrait) {
                "Inclinazione leggera verso l'alto (+5°). Mantieni lo sfondo pulito dietro la testa del soggetto."
            } else {
                "Mantieni l'orizzonte perfettamente dritto. Prova un punto di vista ribassato per dare profondità."
            },
            poseAdvice = "Fai ruotare le spalle di 30-45° rispetto all'obiettivo, rilassa le braccia e sposta il peso sulla gamba posteriore per una silhouette fluida.",
            lightingAdvice = "Verifica che la luce principale arrivi lateralmente per esaltare i volumi del viso senza ombre marcate sotto gli occhi.",
            score = 82,
            subjectType = if (isPortrait) "Ritratto ($aspect)" else "Composizione ($aspect)",
            visualCue = if (isPortrait) VisualCueType.TILT_UP else VisualCueType.EYE_LEVEL,
            isFallback = true
        )
    }

    suspend fun detectSubject(bitmap: Bitmap, apiKey: String): Result<AiFramingResult> =
        withContext(Dispatchers.IO) {
            val none = AiFramingResult(false, "", androidx.compose.ui.geometry.Rect(0f, 0f, 0f, 0f))
            try {
                if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") return@withContext Result.success(none)

                val scale = (480f / maxOf(bitmap.width, bitmap.height)).coerceAtMost(1f)
                val small = if (scale < 1f) Bitmap.createScaledBitmap(
                    bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1), true
                ) else bitmap
                val out = ByteArrayOutputStream()
                small.compress(Bitmap.CompressFormat.JPEG, 70, out)
                val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)

                val prompt = """
                    Individua il soggetto principale da fotografare in questo fotogramma
                    (persona, albero, edificio, monumento, animale, oggetto...).
                    Rispondi SOLO con JSON valido:
                    {"found": true, "label": "nome breve in italiano, max 3 parole", "box": [ymin, xmin, ymax, xmax]}
                    Le coordinate sono interi normalizzati 0-1000 rispetto al fotogramma.
                    Se non c'è un soggetto chiaro: {"found": false, "label": "", "box": [0,0,0,0]}
                """.trimIndent()

                val raw = GeminiClient.generate(httpClient, apiKey, GeminiModels.visionFast) { model ->
                    JSONObject().apply {
                        put("contents", JSONArray().put(JSONObject().put("parts", JSONArray()
                            .put(JSONObject().put("text", prompt))
                            .put(JSONObject().put("inlineData", JSONObject()
                                .put("mimeType", "image/jpeg").put("data", b64))))))
                        put("generationConfig", JSONObject().apply {
                            put("responseMimeType", "application/json")
                            GeminiModels.thinkingConfig(model)?.let { put("thinkingConfig", it) }
                        })
                    }
                }

                val text = JSONObject(raw).getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
                    .trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
                val j = JSONObject(text)
                if (!j.optBoolean("found", false)) return@withContext Result.success(none)

                val a = j.getJSONArray("box")
                val rect = androidx.compose.ui.geometry.Rect(
                    left = a.getDouble(1).toFloat() / 1000f,
                    top = a.getDouble(0).toFloat() / 1000f,
                    right = a.getDouble(3).toFloat() / 1000f,
                    bottom = a.getDouble(2).toFloat() / 1000f
                )
                if (rect.width <= 0.02f || rect.height <= 0.02f) return@withContext Result.success(none)
                Result.success(AiFramingResult(true, j.optString("label", "Soggetto"), rect))
            } catch (e: Exception) {
                Log.e(TAG, "detectSubject error", e)
                Result.failure(e)
            }
        }
}

/**
 * Yellow capsule button matching the user's reference screenshot:
 * Warm golden yellow pill (#FED34C) with centered black concave 4-point star sparkle.
 */
@Composable
fun AiPoseSparkleButton(
    onClick: () -> Unit,
    isAnalyzing: Boolean,
    modifier: Modifier = Modifier
) {
    val isStarted = rememberIsLifecycleStarted()
    val pulseScale: Float
    val haloAlpha: Float
    if (isAnalyzing && isStarted) {
        val infiniteTransition = rememberInfiniteTransition(label = "ai_button_pulse")
        pulseScale = infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_scale"
        ).value
        haloAlpha = infiniteTransition.animateFloat(
            initialValue = 0.2f,
            targetValue = 0.8f,
            animationSpec = infiniteRepeatable(
                animation = tween(800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "halo_alpha"
        ).value
    } else {
        pulseScale = 1f
        haloAlpha = 0.2f
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer {
                scaleX = pulseScale
                scaleY = pulseScale
            }
            .height(34.dp)
            .width(76.dp)
            .bounceClick { onClick() }
            .then(
                if (isAnalyzing) {
                    Modifier.border(
                        2.dp,
                        Color(0xFFFED34C).copy(alpha = haloAlpha),
                        RoundedCornerShape(percent = 50)
                    )
                } else Modifier
            )
            .perfShadow(elevation = 6.dp, shape = RoundedCornerShape(percent = 50))
            .background(
                color = Color(0xFFFED34C), // Exact golden yellow from user screenshot
                shape = RoundedCornerShape(percent = 50)
            )
    ) {
        if (isAnalyzing) {
            // Subtle rotating spark indicator while analyzing
            CircularProgressIndicator(
                color = Color.Black,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(20.dp)
            )
        } else {
            // Concave 4-point black star icon matching the screenshot
            Canvas(modifier = Modifier.size(26.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val rx = size.width * 0.44f
                val ry = size.height * 0.44f

                // Inward curve sharpness factor (0.12f gives the elegant concave diamond)
                val curveSharpness = 0.13f

                val path = Path().apply {
                    moveTo(cx, cy - ry)
                    quadraticBezierTo(cx + rx * curveSharpness, cy - ry * curveSharpness, cx + rx, cy)
                    quadraticBezierTo(cx + rx * curveSharpness, cy + ry * curveSharpness, cx, cy + ry)
                    quadraticBezierTo(cx - rx * curveSharpness, cy + ry * curveSharpness, cx - rx, cy)
                    quadraticBezierTo(cx - rx * curveSharpness, cy - ry * curveSharpness, cx, cy - ry)
                    close()
                }

                drawPath(path = path, color = Color.Black)
            }
        }
    }
}

/**
 * Visual directional cues overlaid on the camera viewfinder when recommended by the AI.
 */
@Composable
fun AiVisualCueOverlay(
    visualCue: VisualCueType,
    modifier: Modifier = Modifier
) {
    if (visualCue == VisualCueType.NONE) return

    val isStarted = rememberIsLifecycleStarted()
    val offsetAnim = if (isStarted) {
        val infiniteTransition = rememberInfiniteTransition(label = "cue_anim")
        infiniteTransition.animateFloat(
            initialValue = -8f,
            targetValue = 8f,
            animationSpec = infiniteRepeatable(
                animation = tween(700, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "cue_offset"
        ).value
    } else {
        0f
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        when (visualCue) {
            VisualCueType.TILT_UP -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .offset(y = (-40).dp)
                        .graphicsLayer { translationY = offsetAnim.dp.toPx() }
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = "Inclina fotocamera verso l'alto",
                        tint = Color(0xFFFED34C),
                        modifier = Modifier.size(54.dp)
                    )
                    Text(
                        text = "INCLINA VERSO L'ALTO",
                        color = Color(0xFFFED34C),
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            VisualCueType.TILT_DOWN -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .offset(y = 40.dp)
                        .graphicsLayer { translationY = offsetAnim.dp.toPx() }
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Inclina fotocamera verso il basso",
                        tint = Color(0xFFFED34C),
                        modifier = Modifier.size(54.dp)
                    )
                    Text(
                        text = "ABBASSA ANGOLAZIONE",
                        color = Color(0xFFFED34C),
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            VisualCueType.MOVE_LEFT -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .offset(x = (-40).dp)
                        .graphicsLayer { translationX = offsetAnim.dp.toPx() }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Spostati a sinistra",
                        tint = Color(0xFFFED34C),
                        modifier = Modifier.size(46.dp)
                    )
                    Text(
                        text = "SPOSTATI A SINISTRA",
                        color = Color(0xFFFED34C),
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            VisualCueType.MOVE_RIGHT -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .offset(x = 40.dp)
                        .graphicsLayer { translationX = offsetAnim.dp.toPx() }
                ) {
                    Text(
                        text = "SPOSTATI A DESTRA",
                        color = Color(0xFFFED34C),
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Spostati a destra",
                        tint = Color(0xFFFED34C),
                        modifier = Modifier.size(46.dp)
                    )
                }
            }
            VisualCueType.EYE_LEVEL -> {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .height(30.dp)
                ) {
                    drawLine(
                        color = Color(0xFFFED34C).copy(alpha = 0.7f),
                        start = androidx.compose.ui.geometry.Offset(0f, size.height / 2),
                        end = androidx.compose.ui.geometry.Offset(size.width, size.height / 2),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(15f, 15f))
                    )
                }
            }
            VisualCueType.STEP_BACK -> {
                Text(
                    text = "↔ FAI UN PASSO INDIETRO",
                    color = Color(0xFFFED34C),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            VisualCueType.STEP_CLOSER -> {
                Text(
                    text = "🔍 AVVICINATI AL SOGGETTO",
                    color = Color(0xFFFED34C),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            VisualCueType.NONE -> {}
        }
    }
}

/**
 * Rich, polished card displaying AI Pose & Angle Director tips directly over the camera interface.
 */
@Composable
fun AiPoseAdviceCard(
    advice: AiPoseAdvice,
    onDismiss: () -> Unit,
    onReanalyze: () -> Unit,
    isReanalyzing: Boolean,
    modifier: Modifier = Modifier
) {
    var selectedSection by remember { mutableStateOf<String?>("pose") } // "angle", "pose", "light"

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xF518181A)
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.5.dp,
            Brush.verticalGradient(
                listOf(
                    Color(0xFFFED34C).copy(alpha = 0.9f),
                    Color(0xFFFED34C).copy(alpha = 0.25f)
                )
            )
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header: AI Badge, Subject Type, Score & Close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Mini yellow star badge
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(Color(0xFFFED34C), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    Column {
                        Text(
                            text = "AI POSE & ANGLE DIRECTOR",
                            color = Color(0xFFFED34C),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = advice.subjectType,
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Score chip
                    Box(
                        modifier = Modifier
                            .background(Color(0xFFFED34C).copy(alpha = 0.18f), RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0xFFFED34C).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "${advice.score}/100",
                            color = Color(0xFFFED34C),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Close button
                    BouncyIconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Chiudi consigli AI",
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Quick Tip Highlight Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.07f), RoundedCornerShape(14.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "💡",
                        fontSize = 18.sp
                    )
                    Column {
                        Text(
                            text = "Consiglio d'oro:",
                            color = Color(0xFFFED34C),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = advice.quickTip,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Category Chips (Angolazione, Posa, Luce)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val tabs = listOf(
                    Triple("angle", "📐 Angolo", advice.angleAdvice),
                    Triple("pose", "👤 Posa", advice.poseAdvice),
                    Triple("light", "✨ Luce", advice.lightingAdvice)
                )

                tabs.forEach { (key, label, _) ->
                    val isSelected = selectedSection == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .bounceClick {
                                selectedSection = if (selectedSection == key) null else key
                            }
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSelected) Color(0xFFFED34C) else Color.White.copy(alpha = 0.08f)
                            )
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) Color.Black else Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            // Expanded Detail Text based on selected category
            val detailText = when (selectedSection) {
                "angle" -> advice.angleAdvice
                "pose" -> advice.poseAdvice
                "light" -> advice.lightingAdvice
                else -> null
            }

            if (detailText != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = detailText,
                        color = Color.White.copy(alpha = 0.95f),
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Footer Action: Refresh button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .bounceClick(enabled = !isReanalyzing) { onReanalyze() }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    val btnTint = if (!isReanalyzing) Color(0xFFFED34C) else Color(0xFFFED34C).copy(alpha = 0.38f)
                    if (isReanalyzing) {
                        CircularProgressIndicator(
                            color = btnTint,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Analisi in corso...", fontSize = 12.sp, color = btnTint)
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Aggiorna analisi",
                            tint = btnTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Rianalizza inquadratura", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = btnTint)
                    }
                }
            }
        }
    }
}

/**
 * Compact AI Director Tip Bar displayed directly above the shutter button row.
 * Shows instantaneous, actionable framing and pose guidance in real time.
 */
@Composable
fun AiPoseTipBannerAboveShutter(
    advice: AiPoseAdvice?,
    isAnalyzing: Boolean,
    onOpenFullDirector: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = advice != null || isAnalyzing,
        enter = fadeIn(tween(250)) + expandVertically(tween(250)),
        exit = fadeOut(tween(200)) + shrinkVertically(tween(200)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp)
                .bounceClick { onOpenFullDirector() }
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xF01A1810),
                            Color(0xF524221A),
                            Color(0xF01A1810)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color(0xFFFED34C).copy(alpha = 0.8f),
                            Color(0xFFFFE082).copy(alpha = 0.3f),
                            Color(0xFFFED34C).copy(alpha = 0.8f)
                        )
                    ),
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isAnalyzing) {
                        CircularProgressIndicator(
                            color = Color(0xFFFED34C),
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .background(Color(0xFFFED34C), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "AI DIRECTOR",
                                color = Color(0xFFFED34C),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp
                            )
                            if (advice != null) {
                                Text(
                                    text = "• ${advice.subjectType}",
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        Text(
                            text = if (isAnalyzing) {
                                "Analisi fotogramma con Gemini Vision..."
                            } else {
                                advice?.quickTip ?: "Inquadra il soggetto per ricevere consigli di posa e angolo"
                            },
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            lineHeight = 16.sp
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    BouncyIconButton(
                        onClick = onOpenFullDirector,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = "Espandi scheda consigli",
                            tint = Color(0xFFFED34C),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    BouncyIconButton(
                        onClick = onClose,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Chiudi suggerimento",
                            tint = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Center shutter button component containing the physical shutter button
 * and the AI Pose & Angle Assistant yellow capsule directly beneath it.
 */
@Composable
fun CenterShutterControls(
    isVideoMode: Boolean,
    isTimelapseMode: Boolean,
    isSlowMoMode: Boolean,
    isLockMode: Boolean,
    isRecording: Boolean,
    isProcessingVideo: Boolean,
    animatedOuterBorderColor: Color,
    animatedShutterColor: Color,
    animatedPhotoShutterBg: Color,
    shutterInnerSize: androidx.compose.ui.unit.Dp,
    shutterCornerRadius: androidx.compose.ui.unit.Dp,
    onVideoClick: () -> Unit,
    onPhotoClick: () -> Unit,
    onAiPoseClick: () -> Unit,
    isAiPoseAnalyzing: Boolean,
    framingPhase: FramingPhase = FramingPhase.IDLE,
    modifier: Modifier = Modifier,
    isDocumentMode: Boolean = false,
    isQrMode: Boolean = false,
    is360Mode: Boolean = false,
    isCapturing360: Boolean = false,
    isProMode: Boolean = false,
    onExitProMode: () -> Unit = {},
    isChristmasTheme: Boolean = false
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(80.dp)
                .christmasSnowCap(
                    enabled = isChristmasTheme,
                    maxHeight = 8.5.dp,
                    cornerRadius = 38.dp,
                    horizontalInset = 14.dp,
                    contour = ButtonSnowContour.CIRCLE
                )
        ) {
            val outerBorderColor = animatedOuterBorderColor.copy(alpha = 0.4f)
            if (isProMode) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .border(3.dp, Color.White, CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .then(
                            if (isChristmasTheme) {
                                Modifier.christmasCandyCaneBorder(
                                    width = 3.dp,
                                    shape = CircleShape,
                                    stripePeriod = 12.dp
                                )
                            } else {
                                Modifier.border(
                                    width = 4.dp,
                                    color = outerBorderColor,
                                    shape = CircleShape
                                )
                            }
                        )
                )
            }

            if (isVideoMode || isTimelapseMode || isSlowMoMode || isLockMode) {
                IconButton(
                    enabled = !isProcessingVideo,
                    onClick = onVideoClick,
                    modifier = Modifier
                        .pulse(active = isRecording)
                        .size(shutterInnerSize)
                        .clip(RoundedCornerShape(shutterCornerRadius))
                        .background(animatedShutterColor)
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Videocam,
                        contentDescription = "Registra Video",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            } else {
                val shutterIcon = when {
                    is360Mode && isCapturing360 -> Icons.Default.Check
                    is360Mode -> Icons.Default.Vrpano
                    isDocumentMode -> Icons.Default.DocumentScanner
                    isQrMode -> Icons.Default.QrCodeScanner
                    else -> Icons.Default.CameraEnhance
                }
                val shutterTint = Color.Black
                val shutterBg = if (is360Mode && isCapturing360) Color(0xFF34D399) else animatedPhotoShutterBg
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .then(if (is360Mode && isCapturing360) Modifier.pulse(active = true) else Modifier)
                        .size(if (isProMode) 64.dp else 56.dp)
                        .clip(CircleShape)
                        .then(
                            if (isProMode) {
                                Modifier.background(Color.White)
                            } else {
                                Modifier.background(shutterBg)
                            }
                        )
                        .clickable(enabled = !isProcessingVideo) {
                            onPhotoClick()
                        }
                ) {
                    if (!isProMode) {
                        Icon(
                            imageVector = shutterIcon,
                            contentDescription = "Scatta",
                            tint = shutterTint,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }

        if (isProMode) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(32.dp)
                    .width(52.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1F1F1D))
                    .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                    .clickable(onClick = onExitProMode)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Esci da PRO",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            // Live AI Scene Framing Sparkle Button
            FramingSparkleButton(
                phase = framingPhase,
                onClick = onAiPoseClick
            )
        }
    }
}
