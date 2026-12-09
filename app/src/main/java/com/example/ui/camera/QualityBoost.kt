package com.example.ui.camera

// =============================================================================
//  QUALITÀ FOTO E VIDEO
//
//  VIDEO  → bitrate di codifica molto più alto (prima: quello di default del profilo
//           del telefono, pensato per risparmiare spazio). Il codec lo limita da solo al
//           massimo che supporta, quindi non può dare errori.
//
//  FOTO   → HDR / elaborazione multi-frame del PRODUTTORE (le "extensions" di CameraX:
//           su Pixel, Samsung, Xiaomi, Oppo, OnePlus... scatta più frame e li fonde
//           come fa l'app fotocamera di sistema). Se il telefono non le ha, o il bind
//           fallisce, si torna in automatico alla modalità normale.
//
//  Per spegnere le extensions: USE_VENDOR_EXTENSIONS = false.
// =============================================================================

import android.content.Context
import android.util.Log
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

// ─────────────────────────────────────────────────────────────────────────────
//  1. VIDEO: BITRATE
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Bitrate di codifica target in bit/s. Valori a 30 fps (Mbps): 4K 90, 1080p 36, 720p 18, 480p 8.
 * A più fps cresce (60 fps ×1.5, 120 fps ×2.2, 240 fps ×3). CameraX lo riporta da solo
 * dentro i limiti dell'encoder del telefono.
 */
fun targetVideoBitrate(resolution: String, fps: Int): Int {
    val baseMbps = when (resolution) {
        "8K", "4K" -> 90.0
        "1080p" -> 36.0
        "720p" -> 18.0
        "480p" -> 8.0
        else -> 36.0
    }
    val fpsFactor = when {
        fps <= 30 -> 1.0
        fps <= 60 -> 1.5
        fps <= 120 -> 2.2
        else -> 3.0
    }
    return (baseMbps * fpsFactor * 1_000_000).toInt()
}

// ─────────────────────────────────────────────────────────────────────────────
//  2. FOTO: EXTENSIONS DEL PRODUTTORE (HDR / multi-frame)
// ─────────────────────────────────────────────────────────────────────────────

const val USE_VENDOR_EXTENSIONS = true

const val EXT_NONE = ExtensionMode.NONE
const val EXT_AUTO = ExtensionMode.AUTO

private object ExtensionsCache {
    @Volatile var manager: ExtensionsManager? = null
    /** Se un bind con extension fallisce una volta, non ci riproviamo più fino al riavvio dell'app. */
    @Volatile var disabledAfterFailure = false
}

/** Ottiene (e memorizza) l'ExtensionsManager. null se il telefono non supporta le extensions. */
suspend fun awaitExtensionsManager(context: Context, provider: ProcessCameraProvider): ExtensionsManager? {
    ExtensionsCache.manager?.let { return it }
    return try {
        val m = suspendCoroutine<ExtensionsManager?> { cont ->
            val future = ExtensionsManager.getInstanceAsync(context, provider)
            future.addListener({
                cont.resume(try { future.get() } catch (e: Exception) { null })
            }, ContextCompat.getMainExecutor(context))
        }
        ExtensionsCache.manager = m
        m
    } catch (e: Throwable) {
        Log.w("QualityBoost", "Extensions non disponibili", e)
        null
    }
}

/**
 * Lega Preview + ImageCapture. Se possibile con HDR/multi-frame del produttore, altrimenti
 * (non supportato, errore di bind, ecc.) con il normale bindToLifecycle.
 */
fun bindPhoto(
    provider: ProcessCameraProvider,
    owner: LifecycleOwner,
    selector: CameraSelector,
    extensionsManager: ExtensionsManager?,
    extensionMode: Int,
    preview: Preview,
    imageCapture: ImageCapture
): Camera {
    if (USE_VENDOR_EXTENSIONS && extensionsManager != null && extensionMode != EXT_NONE &&
        !ExtensionsCache.disabledAfterFailure
    ) {
        // AUTO sceglie da solo tra HDR / notte; se non c'è, proviamo HDR esplicito
        val candidates = if (extensionMode == EXT_AUTO) listOf(ExtensionMode.AUTO, ExtensionMode.HDR) else listOf(extensionMode)
        for (mode in candidates) {
            try {
                if (extensionsManager.isExtensionAvailable(selector, mode)) {
                    val extSelector = extensionsManager.getExtensionEnabledCameraSelector(selector, mode)
                    val cam = provider.bindToLifecycle(owner, extSelector, preview, imageCapture)
                    Log.i("QualityBoost", "Foto con extension del produttore, modo=$mode")
                    return cam
                }
            } catch (e: Exception) {
                Log.w("QualityBoost", "Bind con extension (modo=$mode) fallito, torno al normale", e)
                ExtensionsCache.disabledAfterFailure = true
                try { provider.unbindAll() } catch (_: Exception) { }
                break
            }
        }
    }
    return provider.bindToLifecycle(owner, selector, preview, imageCapture)
}
