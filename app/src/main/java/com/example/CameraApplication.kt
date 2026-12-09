package com.example

import android.app.Application
import android.util.Log
import androidx.camera.camera2.Camera2Config
import androidx.camera.core.CameraXConfig

/**
 * Custom Application class that configures CameraX globally.
 * Sets the CameraX internal logging threshold to Log.ASSERT to suppress
 * harmless internal Capability/EncoderProfile warnings on devices or emulators
 * where certain higher video profiles (e.g. 4K/1080p) are not declared by the HAL.
 */
class CameraApplication : Application(), CameraXConfig.Provider {
    override fun onCreate() {
        super.onCreate()
        com.example.update.UpdateScheduler.schedule(this)
    }

    override fun getCameraXConfig(): CameraXConfig {
        return CameraXConfig.Builder.fromConfig(Camera2Config.defaultConfig())
            .setMinimumLoggingLevel(Log.ERROR)
            .build()
    }
}
