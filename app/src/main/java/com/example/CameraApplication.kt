package com.example

import android.app.Application
import android.util.Log
import androidx.camera.camera2.Camera2Config
import androidx.camera.core.CameraXConfig

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Custom Application class that configures CameraX globally.
 * Sets the CameraX internal logging threshold to Log.ASSERT to suppress
 * harmless internal Capability/EncoderProfile warnings on devices or emulators
 * where certain higher video profiles (e.g. 4K/1080p) are not declared by the HAL.
 */
class CameraApplication : Application(), CameraXConfig.Provider {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        com.example.ui.camera.GeminiKey.init(this)
        com.example.update.UpdateScheduler.schedule(this)
        appScope.launch {
            val seeded = com.example.ui.camera.UserProfiles.ensureEmulatorAccount(this@CameraApplication)
            if (seeded != null && com.example.ui.camera.ChatIdentity.isFirebaseConfigured()) {
                runCatching { com.example.ui.camera.ChatIdentity.onLocalSignIn(this@CameraApplication, seeded, "1234") }
            }
        }
    }

    override fun getCameraXConfig(): CameraXConfig {
        return CameraXConfig.Builder.fromConfig(Camera2Config.defaultConfig())
            .setMinimumLoggingLevel(Log.ERROR)
            .build()
    }
}
