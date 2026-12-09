package com.example.ui.camera

// =============================================================================
//  SMOOTH ZOOM + CAMBIO CAMERA SENZA LAG
//
//  1) SmoothZoomState / rememberSmoothZoom
//     - lo zoom HARDWARE viene animato frame per frame (prima saltava di colpo al valore finale)
//     - animazione in scala logaritmica: 0.6x→1x→3x→15x hanno la stessa "velocità percepita"
//     - pizzico / slider: segue il dito 1:1, senza molla che insegue (era la causa dello scatto)
//     - il valore letto dall'UI (ui) viene pubblicato a ~22 Hz: la CameraScreen (12k righe)
//       non si ricompone più a 60/120 fps durante lo zoom
//     - il valore per-frame (exact) va letto SOLO dentro graphicsLayer/draw: zero ricomposizioni
//
//  2) FreezeFrameState / FreezeFrameOverlay / FreezeFrameEffects
//     - quando un rebind è inevitabile (front/back, foto/video) mostra l'ultimo frame
//       e lo dissolve appena il nuovo stream parte: niente flash nero
//
//  3) queryBackPhysicalCameraIds
//     - calcola le lenti fisiche PRIMA del primo bind, così "seamless zoom" è attivo subito
//       ed evitiamo il doppio bind all'avvio
// =============================================================================

import android.content.Context
import android.graphics.Bitmap
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.os.Build
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max

// ─────────────────────────────────────────────────────────────────────────────
//  1. ZOOM FLUIDO
// ─────────────────────────────────────────────────────────────────────────────

@Stable
class SmoothZoomState(initial: Float) {
    internal val anim = Animatable(ln(max(initial, 0.1f)))
    private val uiState = mutableFloatStateOf(initial)

    internal var snapNext = false
    private var lastUiNs = 0L
    private var lastApplied = -1f

    /** Zoom "logico" (stessa scala di targetZoomRatio). Pubblicato a ~22 Hz: usalo per testi, slider, pillole. */
    val ui: Float get() = uiState.floatValue

    /** Zoom esatto per-frame. Leggilo SOLO in graphicsLayer { } / draw: non causa ricomposizioni. */
    val exact: Float get() = exp(anim.value)

    /** Assegnata da CameraScreen (SideEffect): applica lo zoom alla camera con la logica già esistente. */
    var applyToCamera: (Float) -> Unit = {}

    /** Chiamala PRIMA di cambiare targetZoomRatio quando il salto deve essere istantaneo (es. avvio). */
    fun jumpNext() { snapNext = true }

    /** Da chiamare dopo un nuovo bind della camera (la nuova istanza riparte da zoom 1x). */
    fun reapply() {
        lastApplied = -1f
        pushToCamera(exact)
    }

    internal fun pushToCamera(z: Float) {
        if (lastApplied > 0f && abs(z - lastApplied) / lastApplied < 0.002f) return
        lastApplied = z
        applyToCamera(z)
    }

    internal fun publishUi(z: Float, force: Boolean) {
        val now = System.nanoTime()
        if (force || (now - lastUiNs > 45_000_000L && abs(z - uiState.floatValue) >= 0.01f)) {
            uiState.floatValue = z
            lastUiNs = now
        }
    }
}

@Composable
fun rememberSmoothZoom(target: Float, isDragging: Boolean): SmoothZoomState {
    val state = remember { SmoothZoomState(target) }
    val dragging by rememberUpdatedState(isDragging)

    LaunchedEffect(target) {
        val t = ln(max(target, 0.1f))
        val delta = abs(t - state.anim.value)
        if (state.snapNext || dragging || delta < 0.08f) {
            // pizzico, slider o micro-spostamenti: 1:1 con il dito
            state.snapNext = false
            state.anim.snapTo(t)
            delay(60) // se arriva un nuovo evento questo viene annullato: pubblica solo il valore finale
            state.publishUi(exp(state.anim.value), force = true)
        } else {
            // tocco su UW / W / T / 15x...: transizione morbida in scala logaritmica
            val ms = (260 + 220 * delta).toInt().coerceIn(260, 900)
            state.anim.animateTo(t, tween(ms, easing = FastOutSlowInEasing))
            state.publishUi(exp(state.anim.value), force = true)
        }
    }

    LaunchedEffect(state) {
        snapshotFlow { state.anim.value }.collect { l ->
            val z = exp(l)
            state.pushToCamera(z)
            state.publishUi(z, force = false)
        }
    }
    return state
}

// ─────────────────────────────────────────────────────────────────────────────
//  2. FREEZE-FRAME (niente nero durante i rebind inevitabili)
// ─────────────────────────────────────────────────────────────────────────────

@Stable
class FreezeFrameState {
    var bitmap by mutableStateOf<Bitmap?>(null)
    val alpha = Animatable(0f)

    /** Da chiamare sul main thread subito prima di unbindAll(). */
    suspend fun capture(previewView: PreviewView?) {
        val b = try { previewView?.bitmap } catch (_: Throwable) { null } ?: return
        bitmap = b
        alpha.snapTo(1f)
    }

    suspend fun release() {
        if (bitmap == null) return
        alpha.animateTo(0f, tween(180))
        bitmap = null
    }
}

@Composable
fun FreezeFrameEffects(
    state: FreezeFrameState,
    previewView: PreviewView?,
    lifecycleOwner: LifecycleOwner
) {
    val scope = rememberCoroutineScope()

    DisposableEffect(previewView, lifecycleOwner) {
        if (previewView == null) {
            onDispose { }
        } else {
            val obs = Observer<PreviewView.StreamState> { s ->
                if (s == PreviewView.StreamState.STREAMING) {
                    scope.launch {
                        delay(80) // lascia assestare il primo frame
                        state.release()
                    }
                }
            }
            previewView.previewStreamState.observe(lifecycleOwner, obs)
            onDispose { previewView.previewStreamState.removeObserver(obs) }
        }
    }

    // sicurezza: se lo stato STREAMING non viene riemesso, dissolvi comunque
    LaunchedEffect(state.bitmap) {
        if (state.bitmap != null) {
            delay(900)
            state.release()
        }
    }
}

/** Mettilo subito dopo l'AndroidView del PreviewView, nello stesso Box. */
@Composable
fun FreezeFrameOverlay(state: FreezeFrameState, scale: () -> Float) {
    val bmp = state.bitmap ?: return
    val img = remember(bmp) { bmp.asImageBitmap() }
    Image(
        bitmap = img,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = state.alpha.value
                val s = scale()
                scaleX = s
                scaleY = s
            }
    )
}

// ─────────────────────────────────────────────────────────────────────────────
//  3. LENTI FISICHE CALCOLATE PRIMA DEL PRIMO BIND
// ─────────────────────────────────────────────────────────────────────────────

fun queryBackPhysicalCameraIds(context: Context): List<String> {
    return try {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val backIds = manager.cameraIdList.filter { id ->
            try {
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) ==
                    CameraMetadata.LENS_FACING_BACK
            } catch (_: Exception) { false }
        }
        val all = linkedSetOf<String>()
        backIds.forEach { id ->
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    all.addAll(manager.getCameraCharacteristics(id).physicalCameraIds)
                }
            } catch (_: Exception) { }
            all.add(id)
        }
        val raw = all.toList()
        if (raw.size > 1) {
            raw.sortedBy { id ->
                try {
                    manager.getCameraCharacteristics(id)
                        .get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull() ?: 4.0f
                } catch (_: Exception) { 4.0f }
            }
        } else raw
    } catch (_: Exception) {
        emptyList()
    }
}
