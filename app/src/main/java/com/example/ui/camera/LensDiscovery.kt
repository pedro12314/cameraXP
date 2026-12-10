package com.example.ui.camera

import android.hardware.camera2.CameraCharacteristics as CC
import android.hardware.camera2.CameraManager
import android.os.Build
import android.util.Log
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraInfo
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class DiscoveredLens(
    val id: String, val label: String, val baseZoom: Float,
    val focalMm: Float, val equiv35mm: Float,
    val cameraInfo: CameraInfo?, val isRealSensor: Boolean
) {
    val buttonText: String
        get() = if (abs(baseZoom - 1f) < 0.05f) label else "$label ${"%.1f".format(baseZoom)}×"
}

@OptIn(ExperimentalCamera2Interop::class)
object LensDiscovery {
    private const val TAG = "LensDebug"

    private fun chars(m: CameraManager, id: String): CC? =
        runCatching { m.getCameraCharacteristics(id) }.getOrNull()

    private fun focal(c: CC): Float =
        c.get(CC.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()?.takeIf { it > 0f } ?: 0f

    private fun equiv35(c: CC, f: Float): Float {
        val s = c.get(CC.SENSOR_INFO_PHYSICAL_SIZE) ?: return 0f
        if (f <= 0f || s.width <= 0f || s.height <= 0f) return 0f
        return f * (43.27f / sqrt(s.width * s.width + s.height * s.height))
    }

    private fun isColor(c: CC): Boolean {
        val cfa = c.get(CC.SENSOR_INFO_COLOR_FILTER_ARRANGEMENT)
        if (cfa == 4 || cfa == 5) return false // 4=MONO, 5=NIR
        val caps = c.get(CC.REQUEST_AVAILABLE_CAPABILITIES) ?: return true
        return !(caps.contains(CC.REQUEST_AVAILABLE_CAPABILITIES_DEPTH_OUTPUT) &&
            !caps.contains(CC.REQUEST_AVAILABLE_CAPABILITIES_BACKWARD_COMPATIBLE))
    }

    private fun label(zoom: Float, c: CC): String {
        val mf = c.get(CC.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f
        return when {
            mf > 15f && zoom in 0.8f..1.4f -> "M"
            zoom < 0.85f -> "UW"
            zoom <= 1.3f -> "W"
            zoom < 3.5f -> "T"
            else -> "T+"
        }
    }

    fun discover(m: CameraManager, backs: List<CameraInfo>, defaultId: String?): List<DiscoveredLens> {
        m.cameraIdList.forEach { id ->
            val c = chars(m, id)
            val subs = if (c != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
                runCatching { c.physicalCameraIds.toList() }.getOrNull() ?: emptyList()
            else emptyList()
            Log.d(TAG, "ENUM id=$id facing=${c?.get(CC.LENS_FACING)} " +
                "focal=${c?.let { focal(it) }} subs=$subs")
        }

        data class Cand(val id: String, val c: CC, val owner: CameraInfo)
        val logicals = mutableListOf<Cand>()
        val physicals = mutableListOf<Cand>()

        backs.forEach { ci ->
            val id = runCatching { Camera2CameraInfo.from(ci).cameraId }.getOrNull() ?: return@forEach
            val c = chars(m, id) ?: return@forEach
            if (!isColor(c)) return@forEach
            logicals.add(Cand(id, c, ci))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                (runCatching { c.physicalCameraIds }.getOrNull() ?: emptySet()).forEach { pid ->
                    val pc = chars(m, pid)
                    if (pc != null && isColor(pc)) physicals.add(Cand(pid, pc, ci))
                    else Log.w(TAG, "SUB $pid parent=$id non leggibile")
                }
            }
        }

        val main = logicals.firstOrNull { it.id == defaultId } ?: logicals.firstOrNull()
        val mainF = main?.let { focal(it.c) }?.takeIf { it > 0f }
        if (main == null || mainF == null) {
            Log.w(TAG, "Nessuna focale affidabile: solo 1x")
            return listOf(DiscoveredLens("fallback_1x", "W", 1f, 0f, 0f, backs.firstOrNull(), false))
        }

        val out = mutableListOf<DiscoveredLens>()
        val seenId = mutableSetOf<String>()
        val seenOpt = mutableSetOf<String>()

        fun add(cand: Cand) {
            if (!seenId.add(cand.id)) return
            val f = focal(cand.c)
            if (f <= 0f) return
            val z = f / mainF
            if (z !in 0.2f..15f) return
            val eq = equiv35(cand.c, f)
            if (!seenOpt.add("${(f * 100f).roundToInt()}-${eq.roundToInt()}")) return
            out.add(DiscoveredLens(cand.id, label(z, cand.c),
                (z * 100f).roundToInt() / 100f, f, eq, cand.owner, true))
        }

        logicals.forEach { add(it) }
        physicals.forEach { add(it) }
        if (out.none { abs(it.baseZoom - 1f) < 0.08f }) {
            out.add(DiscoveredLens("main_1x", "W", 1f, mainF, equiv35(main.c, mainF), main.owner, false))
        }
        out.sortBy { it.baseZoom }
        Log.d(TAG, "LENSES FINAL: " + out.joinToString { "${it.label}@${it.baseZoom}x" })
        return out
    }
}
