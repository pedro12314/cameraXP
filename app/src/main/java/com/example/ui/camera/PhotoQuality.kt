package com.example.ui.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.hardware.camera2.CameraCharacteristics as CC
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata as CM
import android.hardware.camera2.CaptureRequest as CR
import android.util.Log
import android.util.Size
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.ImageCapture
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object PhotoQuality {
    private const val TAG = "PhotoQuality"

    @OptIn(ExperimentalCamera2Interop::class)
    fun build(
        context: Context,
        cameraId: String?,
        rotation: Int,
        useFallbackResolution: Boolean = false
    ): ImageCapture {
        val resolutionStrategy = if (useFallbackResolution) {
            Log.w(TAG, "Fallback risoluzione ImageCapture: 1920x1080 (CLOSEST_HIGHER_THEN_LOWER)")
            ResolutionStrategy(
                Size(1920, 1080),
                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
            )
        } else {
            ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY
        }

        val b = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setJpegQuality(100)
            .setTargetRotation(rotation)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(resolutionStrategy)
                    .build()
            )

        val chars = cameraId?.let { id ->
            runCatching {
                (context.getSystemService(Context.CAMERA_SERVICE) as CameraManager)
                    .getCameraCharacteristics(id)
            }.getOrNull()
        }
        if (chars == null) {
            Log.w(TAG, "Caratteristiche non disponibili: nessun tuning Camera2")
            return b.build()
        }

        val ext = Camera2Interop.Extender(b)
        fun tune(req: CR.Key<Int>, avail: CC.Key<IntArray>, want: Int) {
            val a = chars.get(avail)
            if (a != null && a.contains(want)) {
                runCatching { ext.setCaptureRequestOption(req, want) }
                    .onFailure { Log.w(TAG, "${req.name} rifiutato", it) }
            } else Log.w(TAG, "${req.name}=$want non supportato")
        }

        tune(CR.NOISE_REDUCTION_MODE, CC.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES, CM.NOISE_REDUCTION_MODE_HIGH_QUALITY)
        tune(CR.EDGE_MODE, CC.EDGE_AVAILABLE_EDGE_MODES, CM.EDGE_MODE_HIGH_QUALITY)
        tune(CR.TONEMAP_MODE, CC.TONEMAP_AVAILABLE_TONE_MAP_MODES, CM.TONEMAP_MODE_HIGH_QUALITY)
        tune(CR.SHADING_MODE, CC.SHADING_AVAILABLE_MODES, CM.SHADING_MODE_HIGH_QUALITY)
        tune(CR.COLOR_CORRECTION_ABERRATION_MODE, CC.COLOR_CORRECTION_AVAILABLE_ABERRATION_MODES, CM.COLOR_CORRECTION_ABERRATION_MODE_HIGH_QUALITY)
        tune(CR.HOT_PIXEL_MODE, CC.HOT_PIXEL_AVAILABLE_HOT_PIXEL_MODES, CM.HOT_PIXEL_MODE_HIGH_QUALITY)
        tune(CR.LENS_OPTICAL_STABILIZATION_MODE, CC.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION, CM.LENS_OPTICAL_STABILIZATION_MODE_ON)
        // Non applicare la stabilizzazione video alle foto (evita crop del sensore)
        tune(CR.CONTROL_VIDEO_STABILIZATION_MODE, CC.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES, CM.CONTROL_VIDEO_STABILIZATION_MODE_OFF)
        tune(CR.CONTROL_AF_MODE, CC.CONTROL_AF_AVAILABLE_MODES, CM.CONTROL_AF_MODE_CONTINUOUS_PICTURE)

        runCatching {
            ext.setCaptureRequestOption(CR.CONTROL_AE_MODE, CM.CONTROL_AE_MODE_ON)
            ext.setCaptureRequestOption(CR.CONTROL_AWB_MODE, CM.CONTROL_AWB_MODE_AUTO)
        }
        Log.d(TAG, "ImageCapture config: MAX_QUALITY, jpeg100, ${if (useFallbackResolution) "fallback1080p" else "highestRes"}")
        return b.build()
    }

    fun logPhoto(f: File) {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, o)
        Log.d(TAG, "PHOTO ${o.outWidth}x${o.outHeight} ${f.length() / 1024}KB ${o.outMimeType}")
    }

    private fun maxInscribed(w: Int, h: Int, deg: Float): Pair<Int, Int> {
        val a = Math.toRadians(deg.toDouble())
        val s = abs(sin(a)); val c = abs(cos(a))
        val W = w.toDouble(); val H = h.toDouble()
        val long = maxOf(W, H); val short = minOf(W, H)
        val wr: Double; val hr: Double
        if (short <= 2.0 * s * c * long || abs(s - c) < 1e-10) {
            val x = 0.5 * short
            wr = if (s > 1e-10) x / s else W
            hr = if (c > 1e-10) x / c else H
        } else {
            val c2 = c * c - s * s
            wr = (W * c - H * s) / c2
            hr = (H * c - W * s) / c2
        }
        return wr.toInt().coerceIn(1, w) to hr.toInt().coerceIn(1, h)
    }

    fun levelHorizon(src: Bitmap, deg: Float): Bitmap {
        if (abs(deg) < 0.2f) return src
        val w = src.width; val h = src.height
        if (w.toLong() * h > 60_000_000L) {
            Log.w(TAG, "Bitmap enorme: rotazione saltata")
            return src
        }
        val rot = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(rot).apply {
            drawColor(Color.BLACK)
            drawBitmap(src, Matrix().apply { postRotate(deg, w / 2f, h / 2f) },
                Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        }
        val (cw, ch) = maxInscribed(w, h, deg)
        val out = Bitmap.createBitmap(rot, (w - cw) / 2, (h - ch) / 2, cw, ch)
        if (out !== rot) rot.recycle()
        return out
    }

    fun saveJpeg(b: Bitmap, f: File, q: Int = 100) {
        FileOutputStream(f).use { b.compress(Bitmap.CompressFormat.JPEG, q, it) }
    }
}
