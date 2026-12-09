package com.example.ui.camera

// =============================================================================
//  STABILIZZAZIONE VERA
//
//  Prima il tasto "OIS" faceva solo tre cose finte: ingrandiva l'anteprima del 15%
//  (senza ritagliare lo scatto), mostrava un mirino decorativo e scriveva
//  "hardware-forced-eis-ois" nella telemetria anche quando il telefono non l'aveva.
//
//  Ora, a seconda di cosa ha il telefono:
//   FOTO   → OIS hardware (se c'è) + "scatto a telefono fermo": lo scatto parte
//            nell'istante più stabile (max 400 ms) letto dal giroscopio
//   VIDEO  → 1) EIS hardware via CameraX (VideoCapture.setVideoStabilizationEnabled)
//            2) se manca: EIS SOFTWARE da giroscopio (effetto OpenGL su anteprima
//               e registrazione, con ritaglio ~10%), OIS spento per non
//               compensare due volte lo stesso movimento
//
//  Nessuna dipendenza nuova.
// =============================================================================

import android.content.Context
import android.graphics.SurfaceTexture
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.util.Size
import android.view.Surface
import androidx.camera.core.Camera
import androidx.camera.core.CameraEffect
import androidx.camera.core.CameraSelector
import androidx.camera.core.SurfaceOutput
import androidx.camera.core.SurfaceProcessor
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.UseCase
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.util.Consumer
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.delay
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.Executor
import kotlin.math.acos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * false = in video usiamo SEMPRE l'EIS software da giroscopio (si vede subito anche nell'anteprima).
 * true  = se il telefono ha l'EIS video hardware usa quello (stabilizza la registrazione, ma di norma
 *         NON l'anteprima: per questo sembrava che "non facesse nulla").
 */
const val PREFER_HARDWARE_EIS = false

// ─────────────────────────────────────────────────────────────────────────────
//  1. COSA SA FARE DAVVERO IL TELEFONO
// ─────────────────────────────────────────────────────────────────────────────

data class StabilizationCaps(
    val ois: Boolean,          // stabilizzazione ottica sulla lente
    val hwVideoEis: Boolean,   // stabilizzazione video elettronica hardware
    val hasGyro: Boolean,      // giroscopio / rotation vector disponibili (serve a EIS software e scatto fermo)
    val tyMain: Float          // tan(metà FOV lungo) della lente principale a zoom 1x
)

/** Testo onesto da mostrare quando l'utente tocca il tasto OIS. */
fun stabilizationStatusText(caps: StabilizationCaps, enabled: Boolean): String {
    if (!enabled) return "Stabilizzazione disattivata"
    val photo = when {
        caps.ois && caps.hasGyro -> "Foto: OIS + scatto a telefono fermo"
        caps.ois -> "Foto: OIS"
        caps.hasGyro -> "Foto: scatto a telefono fermo (questo telefono non ha OIS)"
        else -> "Foto: nessuna stabilizzazione disponibile"
    }
    val video = when {
        caps.hasGyro -> "Video: EIS da giroscopio"
        caps.hwVideoEis -> "Video: EIS hardware"
        else -> "Video: nessuna stabilizzazione disponibile"
    }
    return "$photo\n$video"
}

fun queryStabilizationCaps(context: Context, isFront: Boolean): StabilizationCaps {
    var ois = false
    var hwEis = false
    var tyMain = 0.62f // ≈ 63° di FOV sul lato lungo, valore tipico se non leggibile
    try {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val wanted = if (isFront) CameraMetadata.LENS_FACING_FRONT else CameraMetadata.LENS_FACING_BACK
        val id = manager.cameraIdList.firstOrNull { cid ->
            try {
                manager.getCameraCharacteristics(cid).get(CameraCharacteristics.LENS_FACING) == wanted
            } catch (_: Exception) { false }
        }
        if (id != null) {
            val ch = manager.getCameraCharacteristics(id)
            ois = ch.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
                ?.any { it == CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON } == true
            hwEis = ch.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)
                ?.any { it == CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON } == true
            val f = ch.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
            val size = ch.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
            if (f != null && f > 0f && size != null) {
                val longSide = max(size.width, size.height)
                tyMain = (longSide / 2f) / f
            }
        }
    } catch (e: Exception) {
        Log.w("Stabilization", "Impossibile leggere le capacità di stabilizzazione", e)
    }
    val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    val gyro = sm?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) != null
    return StabilizationCaps(ois, hwEis, gyro, tyMain)
}

// ─────────────────────────────────────────────────────────────────────────────
//  2. SCATTO A TELEFONO FERMO (foto)
// ─────────────────────────────────────────────────────────────────────────────

class SteadyShutter(context: Context) : SensorEventListener {
    private val sm = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val gyro: Sensor? = sm?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    @Volatile private var speed = 1f // rad/s, media mobile

    fun start() {
        speed = 1f
        gyro?.let { sm?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    fun stop() {
        sm?.unregisterListener(this)
    }

    override fun onSensorChanged(e: SensorEvent?) {
        val v = e?.values ?: return
        val mag = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
        speed = speed * 0.6f + mag * 0.4f
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    /** Aspetta (max [maxWaitMs]) che il telefono sia fermo per almeno 50 ms. Senza giroscopio ritorna subito. */
    suspend fun awaitSteady(maxWaitMs: Long = 400L, threshold: Float = 0.14f) {
        if (gyro == null) return
        val begin = SystemClock.elapsedRealtime()
        var steadySince = -1L
        while (true) {
            val now = SystemClock.elapsedRealtime()
            if (speed < threshold) {
                if (steadySince < 0) steadySince = now
                if (now - steadySince >= 50L) return
            } else {
                steadySince = -1L
            }
            if (now - begin >= maxWaitMs) return
            delay(12)
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  3. ORIENTAMENTO CON TIMESTAMP + MATEMATICA DEI QUATERNIONI
// ─────────────────────────────────────────────────────────────────────────────

private fun qMul(a: DoubleArray, b: DoubleArray) = doubleArrayOf(
    a[0] * b[0] - a[1] * b[1] - a[2] * b[2] - a[3] * b[3],
    a[0] * b[1] + a[1] * b[0] + a[2] * b[3] - a[3] * b[2],
    a[0] * b[2] - a[1] * b[3] + a[2] * b[0] + a[3] * b[1],
    a[0] * b[3] + a[1] * b[2] - a[2] * b[1] + a[3] * b[0]
)

private fun qConj(a: DoubleArray) = doubleArrayOf(a[0], -a[1], -a[2], -a[3])

private fun qNormalize(a: DoubleArray): DoubleArray {
    val n = sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2] + a[3] * a[3])
    return if (n < 1e-12) doubleArrayOf(1.0, 0.0, 0.0, 0.0) else doubleArrayOf(a[0] / n, a[1] / n, a[2] / n, a[3] / n)
}

private fun qSlerp(a: DoubleArray, bIn: DoubleArray, t: Double): DoubleArray {
    var b = bIn
    var dot = a[0] * b[0] + a[1] * b[1] + a[2] * b[2] + a[3] * b[3]
    if (dot < 0.0) { b = doubleArrayOf(-b[0], -b[1], -b[2], -b[3]); dot = -dot }
    if (dot > 0.9995) {
        return qNormalize(doubleArrayOf(
            a[0] + t * (b[0] - a[0]), a[1] + t * (b[1] - a[1]),
            a[2] + t * (b[2] - a[2]), a[3] + t * (b[3] - a[3])
        ))
    }
    val theta0 = acos(dot.coerceIn(-1.0, 1.0))
    val theta = theta0 * t
    val s0 = kotlin.math.cos(theta) - dot * sin(theta) / sin(theta0)
    val s1 = sin(theta) / sin(theta0)
    return doubleArrayOf(
        s0 * a[0] + s1 * b[0], s0 * a[1] + s1 * b[1],
        s0 * a[2] + s1 * b[2], s0 * a[3] + s1 * b[3]
    )
}

/** Quaternione → vettore di rotazione (asse * angolo), nel sistema del telefono. */
private fun qToRotVec(qIn: DoubleArray): DoubleArray {
    val q = if (qIn[0] < 0) doubleArrayOf(-qIn[0], -qIn[1], -qIn[2], -qIn[3]) else qIn
    val w = q[0].coerceIn(-1.0, 1.0)
    val s = sqrt(max(0.0, 1.0 - w * w))
    if (s < 1e-9) return doubleArrayOf(0.0, 0.0, 0.0)
    val angle = 2.0 * acos(w)
    return doubleArrayOf(q[1] / s * angle, q[2] / s * angle, q[3] / s * angle)
}

private fun rotVecToQ(v: DoubleArray): DoubleArray {
    val angle = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
    if (angle < 1e-9) return doubleArrayOf(1.0, 0.0, 0.0, 0.0)
    val h = angle / 2.0
    val s = sin(h) / angle
    return doubleArrayOf(kotlin.math.cos(h), v[0] * s, v[1] * s, v[2] * s)
}

/** Matrice 3x3 in ordine column-major, pronta per glUniformMatrix3fv. */
private fun qToMat3ColMajor(q: DoubleArray): FloatArray {
    val w = q[0]; val x = q[1]; val y = q[2]; val z = q[3]
    val r00 = 1 - 2 * (y * y + z * z); val r01 = 2 * (x * y - z * w); val r02 = 2 * (x * z + y * w)
    val r10 = 2 * (x * y + z * w); val r11 = 1 - 2 * (x * x + z * z); val r12 = 2 * (y * z - x * w)
    val r20 = 2 * (x * z - y * w); val r21 = 2 * (y * z + x * w); val r22 = 1 - 2 * (x * x + y * y)
    return floatArrayOf(
        r00.toFloat(), r10.toFloat(), r20.toFloat(),
        r01.toFloat(), r11.toFloat(), r21.toFloat(),
        r02.toFloat(), r12.toFloat(), r22.toFloat()
    )
}

/** Memorizza gli ultimi ~2.5 s di orientamento del telefono (quaternione + timestamp sensore). */
class GyroRotationBuffer(context: Context) : SensorEventListener {
    private val sm = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val sensor: Sensor? = sm?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)

    private val cap = 600
    private val ts = LongArray(cap)
    private val qs = DoubleArray(cap * 4)
    private var head = 0
    private var count = 0
    private val lock = Any()
    private val tmp = FloatArray(4)

    private var thread: HandlerThread? = null

    fun start() {
        if (thread != null || sensor == null) return
        synchronized(lock) { head = 0; count = 0 }
        val t = HandlerThread("GyroEisSensor").also { it.start() }
        thread = t
        sm?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_FASTEST, Handler(t.looper))
    }

    fun stop() {
        sm?.unregisterListener(this)
        thread?.quitSafely()
        thread = null
    }

    override fun onSensorChanged(e: SensorEvent?) {
        val ev = e ?: return
        val v = if (ev.values.size > 4) ev.values.copyOf(4) else ev.values
        SensorManager.getQuaternionFromVector(tmp, v)
        synchronized(lock) {
            ts[head] = ev.timestamp
            qs[head * 4] = tmp[0].toDouble()
            qs[head * 4 + 1] = tmp[1].toDouble()
            qs[head * 4 + 2] = tmp[2].toDouble()
            qs[head * 4 + 3] = tmp[3].toDouble()
            head = (head + 1) % cap
            if (count < cap) count++
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    /** Timestamp dell'ultimo campione (null se il sensore non ha ancora emesso nulla). */
    fun newestTimestamp(): Long? = synchronized(lock) {
        if (count == 0) null else ts[(head - 1 + cap) % cap]
    }

    /** Orientamento all'istante [tsNs] (stessa base dei timestamp della camera). null se non disponibile. */
    fun quatAt(tsNs: Long): DoubleArray? = synchronized(lock) {
        if (count < 2) return null
        val newestIdx = (head - 1 + cap) % cap
        val newestTs = ts[newestIdx]
        fun q(i: Int) = doubleArrayOf(qs[i * 4], qs[i * 4 + 1], qs[i * 4 + 2], qs[i * 4 + 3])
        if (tsNs >= newestTs) {
            return if (tsNs - newestTs <= 120_000_000L) q(newestIdx) else null
        }
        var idx = newestIdx
        var steps = 0
        while (steps < count - 1) {
            val prev = (idx - 1 + cap) % cap
            if (ts[prev] <= tsNs) {
                val t0 = ts[prev]
                val t1 = ts[idx]
                val f = if (t1 > t0) (tsNs - t0).toDouble() / (t1 - t0).toDouble() else 0.0
                return qSlerp(q(prev), q(idx), f.coerceIn(0.0, 1.0))
            }
            idx = prev
            steps++
        }
        null
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  4. EIS SOFTWARE (effetto CameraX OpenGL su anteprima + registrazione)
// ─────────────────────────────────────────────────────────────────────────────

class GyroStabilizerHolder {
    @Volatile var enabled: Boolean = false
    @Volatile var zoom: Float = 1f        // zoom nativo attuale (relativo alla lente principale)
    @Volatile var tyMain: Float = 0.62f   // vedi StabilizationCaps.tyMain
    @Volatile var crop: Float = 1.10f     // ritaglio fisso: più alto = più correzione, meno campo visivo
    @Volatile var timeConstantSec: Float = 0.30f // più alto = video più "fluido" ma segue più lentamente le panoramiche
}

private object GyroGlThread {
    private val thread = HandlerThread("GyroStabilizerGL").apply { start() }
    private val handler = Handler(thread.looper)
    val executor: Executor = Executor { command -> handler.post(command) }
}

class GyroStabilizerCameraEffect(
    holder: GyroStabilizerHolder,
    context: Context,
    targets: Int = CameraEffect.PREVIEW or CameraEffect.VIDEO_CAPTURE
) : CameraEffect(
    targets,
    GyroGlThread.executor,
    GyroSurfaceProcessor(holder, GyroRotationBuffer(context)),
    Consumer<Throwable> { t -> Log.e("GyroStabilizer", "Errore nell'effetto di stabilizzazione", t) }
)

private class GyroSurfaceProcessor(
    private val holder: GyroStabilizerHolder,
    private val buffer: GyroRotationBuffer
) : SurfaceProcessor {

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglConfig: EGLConfig? = null
    private var textureId = 0
    private var surfaceTexture: SurfaceTexture? = null
    private var program = 0
    private var initialized = false

    private data class OutputTarget(val surfaceOutput: SurfaceOutput, val eglSurface: EGLSurface, val size: Size)

    private val outputs = mutableListOf<OutputTarget>()

    // stato del filtro (solo thread GL)
    private var smoothQ: DoubleArray? = null
    private var lastTs = 0L
    private var tsOffset = 0L
    private var offsetReady = false

    override fun onInputSurface(request: SurfaceRequest) {
        GyroGlThread.executor.execute {
            ensureEgl()
            textureId = createExternalTexture()
            val st = SurfaceTexture(textureId)
            st.setDefaultBufferSize(request.resolution.width, request.resolution.height)
            st.setOnFrameAvailableListener { GyroGlThread.executor.execute { drawFrame() } }
            surfaceTexture = st
            val surface = Surface(st)
            buffer.start()
            smoothQ = null
            request.provideSurface(surface, GyroGlThread.executor) {
                buffer.stop()
                st.setOnFrameAvailableListener(null)
                st.release()
                surface.release()
                surfaceTexture = null
                smoothQ = null
                offsetReady = false
            }
        }
    }

    override fun onOutputSurface(surfaceOutput: SurfaceOutput) {
        GyroGlThread.executor.execute {
            ensureEgl()
            val surface = surfaceOutput.getSurface(GyroGlThread.executor) {
                GyroGlThread.executor.execute {
                    outputs.removeAll { it.surfaceOutput == surfaceOutput }
                    surfaceOutput.close()
                }
            }
            val eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, eglConfig, surface, intArrayOf(EGL14.EGL_NONE), 0)
            if (eglSurface == EGL14.EGL_NO_SURFACE) {
                Log.e("GyroStabilizer", "eglCreateWindowSurface fallita (err=${EGL14.eglGetError()})")
            }
            outputs.add(OutputTarget(surfaceOutput, eglSurface, surfaceOutput.size))
        }
    }

    private fun ensureEgl() {
        if (initialized) return
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        EGL14.eglInitialize(eglDisplay, version, 0, version, 1)
        val configAttribs = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val num = IntArray(1)
        EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, num, 0)
        eglConfig = configs[0]
        eglContext = EGL14.eglCreateContext(
            eglDisplay, eglConfig, EGL14.EGL_NO_CONTEXT,
            intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0
        )
        val pb = EGL14.eglCreatePbufferSurface(
            eglDisplay, eglConfig, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0
        )
        EGL14.eglMakeCurrent(eglDisplay, pb, pb, eglContext)
        program = buildProgram()
        initialized = true
    }

    private fun createExternalTexture(): Int {
        val tex = IntArray(1)
        GLES20.glGenTextures(1, tex, 0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, tex[0])
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        return tex[0]
    }

    // Per ogni pixel dell'immagine stabilizzata calcola il raggio 3D della camera "virtuale"
    // (orientamento smussato), lo porta nella camera reale con M = R_reale^T * R_smussata
    // e legge il pixel corrispondente. Ritaglio uInvCrop = 1/crop.
    private val vertexShaderSrc = """
        attribute vec4 aPosition;
        varying vec2 vNdc;
        void main() {
            gl_Position = aPosition;
            vNdc = aPosition.xy;
        }
    """.trimIndent()

    private val fragmentShaderSrc = """
        #extension GL_OES_EGL_image_external : require
        precision highp float;
        varying vec2 vNdc;
        uniform samplerExternalOES sTexture;
        uniform mat4 uTexMatrix;
        uniform mat3 uM;
        uniform vec2 uTan;
        uniform float uInvCrop;
        void main() {
            vec3 d = vec3(vNdc.x * uTan.x * uInvCrop, vNdc.y * uTan.y * uInvCrop, -1.0);
            vec3 c = uM * d;
            float k = -c.z;
            vec2 q = vec2(c.x / k / uTan.x, c.y / k / uTan.y);
            vec2 uv = q * 0.5 + 0.5;
            vec2 tc = (uTexMatrix * vec4(uv, 0.0, 1.0)).xy;
            gl_FragColor = texture2D(sTexture, tc);
        }
    """.trimIndent()

    private fun buildProgram(): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexShaderSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentShaderSrc)
        return GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vs)
            GLES20.glAttachShader(it, fs)
            GLES20.glLinkProgram(it)
        }
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        val status = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) Log.e("GyroStabilizer", "Errore shader: ${GLES20.glGetShaderInfoLog(s)}")
        return s
    }

    private val quad: FloatBuffer = ByteBuffer.allocateDirect(16 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
        put(floatArrayOf(-1f, -1f, 0f, 1f, 1f, -1f, 0f, 1f, -1f, 1f, 0f, 1f, 1f, 1f, 0f, 1f)); position(0)
    }

    private val identity3 = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)

    /** Aggiorna il filtro e restituisce la matrice M (column-major) o null se non si può stabilizzare. */
    private fun computeWarp(frameTs: Long, txMin: Float, tyMin: Float): FloatArray? {
        val qc = buffer.quatAt(frameTs)
        if (qc == null) { smoothQ = null; return null }
        val prev = smoothQ
        if (prev == null) {
            smoothQ = qc
            lastTs = frameTs
            return identity3
        }
        val dt = ((frameTs - lastTs) / 1e9).coerceIn(0.001, 0.2)
        lastTs = frameTs
        val alpha = 1.0 - exp(-dt / holder.timeConstantSec.toDouble().coerceAtLeast(0.05))
        var ns = qSlerp(prev, qc, alpha)

        // residuo massimo compensabile dal ritaglio (80% per sicurezza)
        val slack = (1.0 - 1.0 / holder.crop.toDouble()) * 0.8
        val limX = slack * tyMin          // rotazione attorno a x = spostamento verticale
        val limY = slack * txMin          // rotazione attorno a y = spostamento orizzontale
        val limZ = slack / 1.41           // rollio
        val rv = qToRotVec(qMul(qConj(qc), ns))
        rv[0] = rv[0].coerceIn(-limX, limX)
        rv[1] = rv[1].coerceIn(-limY, limY)
        rv[2] = rv[2].coerceIn(-limZ, limZ)
        val rel = rotVecToQ(rv)
        ns = qNormalize(qMul(qc, rel))
        smoothQ = ns
        return qToMat3ColMajor(rel)
    }

    private fun drawFrame() {
        val st = surfaceTexture ?: return
        if (!initialized || outputs.isEmpty()) return
        try { st.updateTexImage() } catch (e: Exception) { return }

        val stMatrix = FloatArray(16)
        st.getTransformMatrix(stMatrix)

        // un solo aggiornamento del filtro per frame in ingresso (valido per tutte le uscite)
        val zoom = holder.zoom.coerceAtLeast(0.3f)
        val tyFull = holder.tyMain / zoom
        val first = outputs.first().size
        val shortOverLong = min(first.width, first.height).toFloat() / max(first.width, first.height).toFloat()
        val frameTs = st.timestamp
        if (!offsetReady) {
            // Alcuni telefoni usano per la camera una base dei tempi diversa da quella dei sensori:
            // se all'inizio la differenza è enorme, la compensiamo (con ~40 ms di latenza tipica).
            val newest = buffer.newestTimestamp()
            if (newest != null) {
                val delta = newest - frameTs
                tsOffset = if (kotlin.math.abs(delta) > 2_000_000_000L) delta - 40_000_000L else 0L
                offsetReady = true
                Log.i("GyroStabilizer", "delta sensore-frame=${delta / 1_000_000} ms, offset applicato=${tsOffset / 1_000_000} ms")
            }
        }
        val warp = if (holder.enabled && offsetReady) computeWarp(frameTs + tsOffset, tyFull * shortOverLong, tyFull) else { smoothQ = null; null }
        val invCrop = if (warp != null) 1f / holder.crop else 1f
        val matrix = warp ?: identity3

        for (target in outputs) {
            if (target.eglSurface == EGL14.EGL_NO_SURFACE) continue
            val texMatrix = FloatArray(16)
            target.surfaceOutput.updateTransformMatrix(texMatrix, stMatrix)

            if (!EGL14.eglMakeCurrent(eglDisplay, target.eglSurface, target.eglSurface, eglContext)) {
                Log.e("GyroStabilizer", "eglMakeCurrent fallita (err=${EGL14.eglGetError()})")
                continue
            }
            val sh = min(target.size.width, target.size.height).toFloat() / max(target.size.width, target.size.height).toFloat()

            GLES20.glViewport(0, 0, target.size.width, target.size.height)
            GLES20.glClearColor(0f, 0f, 0f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            GLES20.glUseProgram(program)

            val posLoc = GLES20.glGetAttribLocation(program, "aPosition")
            quad.position(0)
            GLES20.glEnableVertexAttribArray(posLoc)
            GLES20.glVertexAttribPointer(posLoc, 4, GLES20.GL_FLOAT, false, 0, quad)

            GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uTexMatrix"), 1, false, texMatrix, 0)
            GLES20.glUniformMatrix3fv(GLES20.glGetUniformLocation(program, "uM"), 1, false, matrix, 0)
            GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "uTan"), tyFull * sh, tyFull)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uInvCrop"), invCrop)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            if (!EGL14.eglSwapBuffers(eglDisplay, target.eglSurface)) {
                Log.e("GyroStabilizer", "eglSwapBuffers fallita (err=${EGL14.eglGetError()})")
            }
            GLES20.glDisableVertexAttribArray(posLoc)
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  5. BIND CON EFFETTO OPZIONALE
// ─────────────────────────────────────────────────────────────────────────────

/** Come bindToLifecycle, ma se [effect] != null usa un UseCaseGroup (richiesto da CameraX per gli effetti). */
fun bindUseCases(
    provider: ProcessCameraProvider,
    owner: LifecycleOwner,
    selector: CameraSelector,
    effect: CameraEffect?,
    vararg useCases: UseCase
): Camera {
    return if (effect == null) {
        provider.bindToLifecycle(owner, selector, *useCases)
    } else {
        val group = UseCaseGroup.Builder().apply {
            useCases.forEach { addUseCase(it) }
            addEffect(effect)
        }.build()
        provider.bindToLifecycle(owner, selector, group)
    }
}
