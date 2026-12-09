package com.example.ui.camera

import android.graphics.Bitmap
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.camera.view.PreviewView
import kotlin.math.roundToInt

/**
 * Grabs a downscaled frame directly from the PreviewView's underlying TextureView via GPU,
 * avoiding a full-resolution viewfinder copy (~10 MB) on the main thread.
 */
fun grabSmallFrame(previewView: PreviewView, targetWidth: Int): Bitmap? {
    val tv = findTextureView(previewView)
    if (tv == null) {
        return try {
            previewView.bitmap
        } catch (_: Throwable) {
            null
        }
    }
    if (!tv.isAvailable || tv.width <= 0 || tv.height <= 0) return null
    val w = minOf(tv.width, targetWidth.coerceAtLeast(16)).coerceAtLeast(16)
    val h = ((tv.height.toFloat() / tv.width.toFloat()) * w).roundToInt().coerceAtLeast(16)
    return try {
        tv.getBitmap(w, h)
    } catch (_: Throwable) {
        null
    }
}

private fun findTextureView(view: View): TextureView? {
    if (view is TextureView) return view
    if (view is ViewGroup) {
        for (i in 0 until view.childCount) {
            val found = findTextureView(view.getChildAt(i))
            if (found != null) return found
        }
    }
    return null
}
