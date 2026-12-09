package com.example.test

import androidx.camera.video.QualitySelector
import androidx.camera.core.CameraInfo
import androidx.camera.video.Quality

fun test(cameraInfo: CameraInfo?) {
    val supportedQualities = cameraInfo?.let {
        QualitySelector.getSupportedQualities(it)
    } ?: emptyList()
    val validFallbackList = listOf(Quality.FHD).filter { it in supportedQualities }
}
