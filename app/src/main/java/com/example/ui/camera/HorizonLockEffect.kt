package com.example.ui.camera

import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.Matrix
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.util.Size
import android.view.Surface
import androidx.camera.core.CameraEffect
import androidx.camera.core.SurfaceOutput
import androidx.camera.core.SurfaceProcessor
import androidx.camera.core.SurfaceRequest
import androidx.core.util.Consumer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue

/**
 * Contenitore thread-safe per l'angolo di correzione corrente (in gradi, stessa
 * convenzione già usata in UI: valore da sottrarre per raddrizzare l'orizzonte).
 * Aggiornalo dal main thread (onAngleUpdate), viene letto dal thread GL.
 */
class HorizonAngleHolder {
    @Volatile
    var angleDegrees: Float = 0f

    /**
     * Margine di sicurezza (1.02 = 2%) sopra lo zoom MINIMO necessario ad evitare i bordi neri.
     * Lo zoom vero e' dinamico: dipende dall'angolo (vedi drawFrame), cosi' a 0 gradi
     * l'immagine non viene tagliata e piu' inclini il telefono piu' si ingrandisce.
     */
    @Volatile
    var extraZoom: Float = 1.02f
}

/**
 * Effetto CameraX che ruota realmente ogni fotogramma (preview + registrazione video)
 * in base a [HorizonAngleHolder], così sia quello che vedi sia quello che registri
 * risultano livellati - non solo l'anteprima a schermo.
 */
class HorizonLockCameraEffect(
    angleHolder: HorizonAngleHolder,
    targets: Int = CameraEffect.PREVIEW or CameraEffect.VIDEO_CAPTURE
) : CameraEffect(
    targets,
    HorizonGlThread.executor,
    HorizonSurfaceProcessor(angleHolder),
    Consumer<Throwable> { t -> Log.e("HorizonLockEffect", "Errore nell'effetto Horizon Lock", t) }
)

private object HorizonGlThread {
    private val thread = HandlerThread("HorizonLockGL").apply { start() }
    private val handler = Handler(thread.looper)
    val executor: Executor = Executor { command -> handler.post(command) }
}

/**
 * SurfaceProcessor che gira su un thread GL dedicato: riceve i fotogrammi in ingresso
 * come external OES texture (SurfaceTexture) e li ridisegna, ruotati dell'angolo corrente,
 * su ciascuna surface di output richiesta da CameraX (preview e/o video).
 */
private class HorizonSurfaceProcessor(
    private val angleHolder: HorizonAngleHolder
) : SurfaceProcessor {

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglConfig: EGLConfig? = null

    private var textureId = 0
    private var surfaceTexture: SurfaceTexture? = null
    private var inputSurface: Surface? = null
    private var program = 0
    private var initialized = false

    private data class OutputTarget(
        val surfaceOutput: SurfaceOutput,
        val eglSurface: EGLSurface,
        val size: Size
    )

    private val outputs = mutableListOf<OutputTarget>()
    private val frameAvailable = LinkedBlockingQueue<Boolean>(1)

    override fun onInputSurface(request: SurfaceRequest) {
        HorizonGlThread.executor.execute {
            ensureEgl()
            textureId = createExternalTexture()
            val st = SurfaceTexture(textureId)
            st.setDefaultBufferSize(request.resolution.width, request.resolution.height)
            st.setOnFrameAvailableListener {
                frameAvailable.offer(true)
                HorizonGlThread.executor.execute { drawFrame() }
            }
            surfaceTexture = st
            val surface = Surface(st)
            inputSurface = surface

            request.provideSurface(surface, HorizonGlThread.executor) {
                // La preview/registrazione è stata rilasciata: puliamo l'input.
                st.setOnFrameAvailableListener(null)
                st.release()
                surface.release()
                surfaceTexture = null
                inputSurface = null
            }
        }
    }

    override fun onOutputSurface(surfaceOutput: SurfaceOutput) {
        HorizonGlThread.executor.execute {
            ensureEgl()
            val surface = surfaceOutput.getSurface(HorizonGlThread.executor) { event ->
                // Output rimosso da CameraX: rilasciamo la relativa EGLSurface.
                HorizonGlThread.executor.execute {
                    outputs.removeAll { it.surfaceOutput == surfaceOutput }
                    surfaceOutput.close()
                }
            }
            val eglSurface = EGL14.eglCreateWindowSurface(
                eglDisplay, eglConfig, surface, intArrayOf(EGL14.EGL_NONE), 0
            )
            if (eglSurface == EGL14.EGL_NO_SURFACE) {
                Log.e("HorizonLockEffect", "eglCreateWindowSurface fallita per output ${surfaceOutput.size} (err=${EGL14.eglGetError()})")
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
        val numConfigs = IntArray(1)
        EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, numConfigs, 0)
        eglConfig = configs[0]

        val contextAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        eglContext = EGL14.eglCreateContext(eglDisplay, eglConfig, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)

        // Piccola surface pbuffer solo per poter creare il contesto prima di avere output reali.
        val pbufferAttribs = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
        val pbuffer = EGL14.eglCreatePbufferSurface(eglDisplay, eglConfig, pbufferAttribs, 0)
        EGL14.eglMakeCurrent(eglDisplay, pbuffer, pbuffer, eglContext)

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

    private val vertexShaderSrc = """
        attribute vec4 aPosition;
        attribute vec4 aTexCoord;
        uniform mat4 uMvpMatrix;
        uniform mat4 uTexMatrix;
        varying vec2 vTexCoord;
        void main() {
            gl_Position = uMvpMatrix * aPosition;
            vTexCoord = (uTexMatrix * aTexCoord).xy;
        }
    """.trimIndent()

    private val fragmentShaderSrc = """
        #extension GL_OES_EGL_image_external : require
        precision mediump float;
        varying vec2 vTexCoord;
        uniform samplerExternalOES sTexture;
        void main() {
            gl_FragColor = texture2D(sTexture, vTexCoord);
        }
    """.trimIndent()

    private fun buildProgram(): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexShaderSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentShaderSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("HorizonLockEffect", "Errore compilazione shader: ${GLES20.glGetShaderInfoLog(shader)}")
        }
        return shader
    }

    private val quadVertices = floatArrayOf(
        -1f, -1f, 0f, 1f,
        1f, -1f, 0f, 1f,
        -1f, 1f, 0f, 1f,
        1f, 1f, 0f, 1f
    )
    private val quadTexCoords = floatArrayOf(
        0f, 0f, 0f, 1f,
        1f, 0f, 0f, 1f,
        0f, 1f, 0f, 1f,
        1f, 1f, 0f, 1f
    )

    private val vertexBuffer: FloatBuffer = toBuffer(quadVertices)
    private val texCoordBuffer: FloatBuffer = toBuffer(quadTexCoords)

    private fun toBuffer(arr: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(arr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(arr); position(0)
        }

    private fun drawFrame() {
        val st = surfaceTexture ?: return
        if (!initialized || outputs.isEmpty()) return
        try {
            st.updateTexImage()
        } catch (e: Exception) {
            return
        }

        val stMatrix = FloatArray(16)
        st.getTransformMatrix(stMatrix)

        for (target in outputs) {
            val texMatrix = FloatArray(16)
            target.surfaceOutput.updateTransformMatrix(texMatrix, stMatrix)

            val aspect = target.size.width.toFloat() / target.size.height.toFloat()
            val rad = Math.toRadians(angleHolder.angleDegrees.toDouble())
            val cosA = kotlin.math.abs(kotlin.math.cos(rad)).toFloat()
            val sinA = kotlin.math.abs(kotlin.math.sin(rad)).toFloat()
            val maxAspect = kotlin.math.max(aspect, 1f / aspect)
            val dynamicZoom = (cosA + maxAspect * sinA) * angleHolder.extraZoom

            val mvpMatrix = FloatArray(16)
            Matrix.setIdentityM(mvpMatrix, 0)
            Matrix.scaleM(mvpMatrix, 0, dynamicZoom, dynamicZoom, 1f)
            Matrix.scaleM(mvpMatrix, 0, 1f / aspect, 1f, 1f)
            Matrix.rotateM(mvpMatrix, 0, -angleHolder.angleDegrees, 0f, 0f, 1f)
            Matrix.scaleM(mvpMatrix, 0, aspect, 1f, 1f)

            if (target.eglSurface == EGL14.EGL_NO_SURFACE) {
                Log.e("HorizonLockEffect", "eglSurface non valida per output ${target.size}, salto il frame")
                continue
            }
            val madeCurrent = EGL14.eglMakeCurrent(eglDisplay, target.eglSurface, target.eglSurface, eglContext)
            if (!madeCurrent) {
                Log.e("HorizonLockEffect", "eglMakeCurrent fallita (err=${EGL14.eglGetError()}), salto il frame")
                continue
            }
            GLES20.glViewport(0, 0, target.size.width, target.size.height)
            GLES20.glClearColor(0f, 0f, 0f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

            GLES20.glUseProgram(program)

            val posLoc = GLES20.glGetAttribLocation(program, "aPosition")
            val texLoc = GLES20.glGetAttribLocation(program, "aTexCoord")
            val mvpLoc = GLES20.glGetUniformLocation(program, "uMvpMatrix")
            val texMatrixLoc = GLES20.glGetUniformLocation(program, "uTexMatrix")

            vertexBuffer.position(0)
            texCoordBuffer.position(0)

            GLES20.glEnableVertexAttribArray(posLoc)
            GLES20.glVertexAttribPointer(posLoc, 4, GLES20.GL_FLOAT, false, 0, vertexBuffer)
            GLES20.glEnableVertexAttribArray(texLoc)
            GLES20.glVertexAttribPointer(texLoc, 4, GLES20.GL_FLOAT, false, 0, texCoordBuffer)
            GLES20.glUniformMatrix4fv(mvpLoc, 1, false, mvpMatrix, 0)
            GLES20.glUniformMatrix4fv(texMatrixLoc, 1, false, texMatrix, 0)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            val swapped = EGL14.eglSwapBuffers(eglDisplay, target.eglSurface)
            if (!swapped) {
                Log.e("HorizonLockEffect", "eglSwapBuffers fallita (err=${EGL14.eglGetError()})")
            }

            GLES20.glDisableVertexAttribArray(posLoc)
            GLES20.glDisableVertexAttribArray(texLoc)
        }
    }
}
