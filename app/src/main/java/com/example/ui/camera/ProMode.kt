package com.example.ui.camera

import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.core.Camera
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.example.ui.motion.bounceClick
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp as floatLerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ProParam {
    ISO,
    SHUTTER,
    EV,
    FOCUS,
    WB
}

data class ProCameraCaps(
    val isoRange: IntRange = 50..3200,
    val exposureTimeNsRange: ClosedRange<Long> = 125_000L..1_000_000_000L,
    val minFocusDiopters: Float = 10f,
    val supportsManualFocus: Boolean = true,
    val evRange: IntRange = -6..6,
    val supportedAwbModes: Set<Int> = setOf(
        CaptureRequest.CONTROL_AWB_MODE_AUTO,
        CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT,
        CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT,
        CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT,
        CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT,
        CaptureRequest.CONTROL_AWB_MODE_SHADE
    ),
    val supportsManualSensor: Boolean = true
)

data class ProModeState(
    val activeParam: ProParam? = null,
    val iso: Int? = null,
    val shutterNs: Long? = null,
    val kelvin: Int? = null,
    val isManualFocus: Boolean = false
) {
    val hasManualOverrides: Boolean
        get() = iso != null || shutterNs != null || kelvin != null || isManualFocus
}

data class ProWbOption(
    val kelvin: Int,
    val label: String,
    val dotColor: Color,
    val awbMode: Int
)

private val STANDARD_ISO_STOPS = listOf(
    50, 64, 80, 100, 125, 160, 200, 250, 320, 400,
    500, 640, 800, 1000, 1250, 1600, 2000, 2500, 3200, 4000, 5000, 6400, 12800
)

private val STANDARD_SHUTTER_NS_STOPS = listOf(
    125_000L,        // 1/8000s
    250_000L,        // 1/4000s
    500_000L,        // 1/2000s
    1_000_000L,      // 1/1000s
    2_000_000L,      // 1/500s
    4_000_000L,      // 1/250s
    8_000_000L,      // 1/125s
    16_666_667L,     // 1/60s
    33_333_333L,     // 1/30s
    66_666_667L,     // 1/15s
    125_000_000L,    // 1/8s
    250_000_000L,    // 1/4s
    500_000_000L,    // 1/2s
    1_000_000_000L,  // 1s
    2_000_000_000L,  // 2s
    4_000_000_000L   // 4s
)

fun readProCameraCaps(camera: Camera?): ProCameraCaps {
    if (camera == null) return ProCameraCaps()
    return try {
        val c2Info = Camera2CameraInfo.from(camera.cameraInfo)
        val isoChar = c2Info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
        val isoRange = if (isoChar != null && isoChar.upper > isoChar.lower) {
            isoChar.lower.coerceAtLeast(25)..isoChar.upper
        } else {
            50..3200
        }

        val expChar = c2Info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
        val expRange = if (expChar != null && expChar.upper > expChar.lower) {
            expChar.lower..expChar.upper.coerceAtMost(8_000_000_000L)
        } else {
            125_000L..1_000_000_000L
        }

        val minFocus = c2Info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE)
        val supportsManualFocus = minFocus == null || minFocus > 0f
        val effectiveMinFocus = if (minFocus != null && minFocus > 0f) minFocus else 10f

        val evComp = camera.cameraInfo.exposureState.exposureCompensationRange
        val evRange = if (evComp.lower < evComp.upper) {
            evComp.lower..evComp.upper
        } else {
            -6..6
        }

        val awbModes = c2Info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES)
            ?.toSet()
            ?: setOf(CaptureRequest.CONTROL_AWB_MODE_AUTO)

        val aeModes = c2Info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AE_AVAILABLE_MODES)
        val caps = c2Info.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
        val hasManualSensor =
            (caps?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR) == true) ||
                (aeModes?.contains(CaptureRequest.CONTROL_AE_MODE_OFF) == true)

        ProCameraCaps(
            isoRange = isoRange,
            exposureTimeNsRange = expRange,
            minFocusDiopters = effectiveMinFocus,
            supportsManualFocus = supportsManualFocus,
            evRange = evRange,
            supportedAwbModes = awbModes,
            supportsManualSensor = hasManualSensor
        )
    } catch (_: Exception) {
        ProCameraCaps()
    }
}

fun buildIsoStops(caps: ProCameraCaps): List<Int> {
    val stops = STANDARD_ISO_STOPS.filter { it in caps.isoRange }.toMutableList()
    if (stops.isEmpty()) {
        stops.add(caps.isoRange.first)
        if (caps.isoRange.last != caps.isoRange.first) stops.add(caps.isoRange.last)
    }
    return stops
}

fun buildShutterStopsNs(caps: ProCameraCaps): List<Long> {
    val stops = STANDARD_SHUTTER_NS_STOPS.filter { it in caps.exposureTimeNsRange }.toMutableList()
    if (stops.isEmpty()) {
        stops.add(caps.exposureTimeNsRange.start)
        if (caps.exposureTimeNsRange.endInclusive != caps.exposureTimeNsRange.start) {
            stops.add(caps.exposureTimeNsRange.endInclusive)
        }
    }
    return stops
}

fun buildWbOptions(caps: ProCameraCaps): List<ProWbOption> {
    val candidates = listOf(
        ProWbOption(2800, "2800K", Color(0xFF7CC6FF), CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT),
        ProWbOption(3600, "3600K", Color(0xFFAAD8FF), CaptureRequest.CONTROL_AWB_MODE_WARM_FLUORESCENT),
        ProWbOption(4200, "4200K", Color(0xFFD9EEFF), CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT),
        ProWbOption(5500, "5500K", Color(0xFFFFFFFF), CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT),
        ProWbOption(6500, "6500K", Color(0xFFFFDDA1), CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT),
        ProWbOption(7500, "7500K", Color(0xFFFFB76B), CaptureRequest.CONTROL_AWB_MODE_SHADE)
    )
    val supported = candidates.filter { it.awbMode in caps.supportedAwbModes }
    return if (supported.isNotEmpty()) {
        supported
    } else {
        listOf(
            ProWbOption(2800, "2800K", Color(0xFF7CC6FF), CaptureRequest.CONTROL_AWB_MODE_AUTO),
            ProWbOption(5500, "5500K", Color(0xFFFFFFFF), CaptureRequest.CONTROL_AWB_MODE_AUTO),
            ProWbOption(7500, "7500K", Color(0xFFFFB76B), CaptureRequest.CONTROL_AWB_MODE_AUTO)
        )
    }
}

fun resolveAwbModeForKelvin(kelvin: Int, caps: ProCameraCaps): Int {
    val options = buildWbOptions(caps)
    return options.minByOrNull { abs(it.kelvin - kelvin) }?.awbMode
        ?: CaptureRequest.CONTROL_AWB_MODE_AUTO
}

fun formatProIso(iso: Int?): String = iso?.toString() ?: "AUTO"

fun formatProShutter(ns: Long?): String {
    if (ns == null) return "AUTO"
    val seconds = ns / 1_000_000_000.0
    return if (seconds >= 0.99) {
        if (seconds % 1.0 < 0.05) "${seconds.roundToInt()}\"" else String.format(java.util.Locale.US, "%.1f\"", seconds)
    } else if (seconds >= 0.3) {
        String.format(java.util.Locale.US, "%.1f\"", seconds)
    } else {
        val denom = (1.0 / seconds).roundToInt().coerceAtLeast(1)
        "1/$denom"
    }
}

fun formatProEv(evIndex: Float): String {
    val i = evIndex.roundToInt()
    return when {
        i > 0 -> "+$i"
        i < 0 -> "$i"
        else -> "0"
    }
}

fun formatProFocus(manualFocusDistance: Float, isManual: Boolean): String {
    if (!isManual) return "AF"
    return when {
        manualFocusDistance <= 0.15f -> "0.1m"
        manualFocusDistance <= 0.35f -> "0.3m"
        manualFocusDistance <= 0.55f -> "0.8m"
        manualFocusDistance <= 0.78f -> "2.5m"
        manualFocusDistance <= 0.92f -> "6.0m"
        else -> "∞"
    }
}

fun formatProWb(kelvin: Int?): String = if (kelvin == null) "AUTO" else "${kelvin}K"

fun applyProCamera2Options(
    builder: CaptureRequestOptions.Builder,
    isProMode: Boolean,
    proState: ProModeState,
    caps: ProCameraCaps,
    manualFocusDistance: Float,
    isManualFocus: Boolean
) {
    // Focus
    if (isManualFocus) {
        builder.setCaptureRequestOption(
            CaptureRequest.CONTROL_AF_MODE,
            CaptureRequest.CONTROL_AF_MODE_OFF
        )
        val maxDiopters = if (isProMode) caps.minFocusDiopters.coerceAtLeast(1f) else 10f
        val lensDistance = (1f - manualFocusDistance.coerceIn(0f, 1f)) * maxDiopters
        builder.setCaptureRequestOption(
            CaptureRequest.LENS_FOCUS_DISTANCE,
            lensDistance
        )
    }

    // Manual ISO / Shutter (only in PRO mode)
    if (isProMode && (proState.iso != null || proState.shutterNs != null)) {
        builder.setCaptureRequestOption(
            CaptureRequest.CONTROL_AE_MODE,
            CaptureRequest.CONTROL_AE_MODE_OFF
        )
        val isoVal = (proState.iso ?: 200).coerceIn(caps.isoRange.first, caps.isoRange.last)
        val shutterVal = (proState.shutterNs ?: 16_666_667L)
            .coerceIn(caps.exposureTimeNsRange.start, caps.exposureTimeNsRange.endInclusive)
        builder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, isoVal)
        builder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, shutterVal)
    } else {
        builder.setCaptureRequestOption(
            CaptureRequest.CONTROL_AE_MODE,
            CaptureRequest.CONTROL_AE_MODE_ON
        )
    }

    // White Balance
    val awbMode = if (isProMode && proState.kelvin != null) {
        resolveAwbModeForKelvin(proState.kelvin, caps)
    } else {
        CaptureRequest.CONTROL_AWB_MODE_AUTO
    }
    builder.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, awbMode)
}

@Composable
fun ProModeControlPanel(
    proState: ProModeState,
    caps: ProCameraCaps,
    exposureIndex: Float,
    manualFocusDistance: Float,
    isFocusPeakingEnabled: Boolean,
    accentColor: Color,
    visualStyleEffect: String,
    trans: (String, String, String, String, String, String) -> String,
    onProStateChange: (ProModeState) -> Unit,
    onExposureChange: (Float) -> Unit,
    onManualFocusDistanceChange: (Float) -> Unit,
    onToggleFocusPeaking: () -> Unit,
    onResetAll: () -> Unit,
    modifier: Modifier = Modifier,
    lensLabel: String = "",
    formatLabel: String = "JPEG",
    grabFrame: () -> Bitmap? = { null },
    isScopesPaused: Boolean = false,
    isFilterActive: Boolean = false,
    onFilterClick: () -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    val isoStops = remember(caps.isoRange) { buildIsoStops(caps) }
    val shutterStops = remember(caps.exposureTimeNsRange) { buildShutterStopsNs(caps) }
    val wbOptions = remember(caps.supportedAwbModes) { buildWbOptions(caps) }

    Column(
        modifier = modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth()
            .cameraLeatherSurface(showTopBezel = true, showStitching = true)
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1) Scopes: istogramma Rec.709 | tasto circolare filtri | waveform
        ProScopesRow(
            grabFrame = grabFrame,
            isFilterActive = isFilterActive,
            accent = accentColor,
            filterContentDescription = trans("Color Filters", "Filtri Colore", "Filtres Couleur", "Farbfilter", "Filtros Color", "Цветовые фильтры"),
            onFilterClick = onFilterClick,
            isPaused = isScopesPaused
        )

        // 2) Plancia strumenti in titanio spazzolato: LENS, SHUTTER, ISO, WB, FOCUS, EV
        ProParamStrip(
            proState = proState,
            exposureIndex = exposureIndex,
            manualFocusDistance = manualFocusDistance,
            lensLabel = lensLabel,
            accentColor = accentColor,
            trans = trans,
            onParam = { param ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val next = if (proState.activeParam == param) null else param
                onProStateChange(proState.copy(activeParam = next))
            }
        )

        // 3) Vano meccanico apribile per il parametro selezionato (ghiere & slider dedicati)
        AnimatedVisibility(
            visible = proState.activeParam != null,
            enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut()
        ) {
            val active = proState.activeParam ?: ProParam.ISO
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ProMetalMid,
                border = BorderStroke(1.dp, ProMetalRim),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(4.dp, RoundedCornerShape(10.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(ProMetalTop, ProMetalMid, ProMetalBottom)))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Header: nome inciso, valore live, interruttori metallici PEAK / AUTO
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val (title, valueText, isAuto) = when (active) {
                            ProParam.ISO -> Triple(
                                "ISO",
                                formatProIso(proState.iso),
                                proState.iso == null
                            )
                            ProParam.SHUTTER -> Triple(
                                trans("SHUTTER", "OTTURATORE", "OBTURATEUR", "VERSCHLUSS", "OBTURADOR", "ВЫДЕРЖКА"),
                                formatProShutter(proState.shutterNs),
                                proState.shutterNs == null
                            )
                            ProParam.EV -> Triple(
                                "EV",
                                if (proState.iso != null || proState.shutterNs != null) "MANUAL" else formatProEv(exposureIndex),
                                exposureIndex.roundToInt() == 0 && proState.iso == null && proState.shutterNs == null
                            )
                            ProParam.FOCUS -> Triple(
                                trans("FOCUS", "MESSA A FUOCO", "MISE AU POINT", "FOKUS", "ENFOQUE", "ФОКУС"),
                                formatProFocus(manualFocusDistance, proState.isManualFocus),
                                !proState.isManualFocus
                            )
                            ProParam.WB -> Triple(
                                trans("WHITE BALANCE", "BIL. BIANCO", "BAL. BLANCS", "WEISSABGLEICH", "BAL. BLANCOS", "БАЛАНС БЕЛОГО"),
                                formatProWb(proState.kelvin),
                                proState.kelvin == null
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = title,
                                color = ProLabel,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.0.sp
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(ProCard)
                                    .border(1.dp, ProLine, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = valueText,
                                    color = if (isAuto) Color(0xFFEBE7DF) else accentColor,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        if (active != ProParam.FOCUS) {
                            ProToolChip(
                                text = "AUTO",
                                active = isAuto,
                                accent = accentColor,
                                modifier = Modifier.testTag("pro_param_auto_button"),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    when (active) {
                                        ProParam.ISO -> onProStateChange(proState.copy(iso = null))
                                        ProParam.SHUTTER -> onProStateChange(proState.copy(shutterNs = null))
                                        ProParam.EV -> {
                                            onProStateChange(proState.copy(iso = null, shutterNs = null))
                                            onExposureChange(0f)
                                        }
                                        ProParam.FOCUS -> Unit
                                        ProParam.WB -> onProStateChange(proState.copy(kelvin = null))
                                    }
                                }
                            )
                        }
                    }

                    // Active control body: ghiere meccaniche & slider helicoid
                    when (active) {
                        ProParam.ISO -> {
                            val currentIdx = proState.iso?.let { v ->
                                isoStops.indices.minByOrNull { abs(isoStops[it] - v) }
                            } ?: (isoStops.indexOfFirst { it >= 200 }.takeIf { it >= 0 } ?: 0)

                            ProDiscreteRuler(
                                items = isoStops.map { it.toString() },
                                selectedIndex = currentIdx,
                                isAuto = proState.iso == null,
                                accentColor = accentColor,
                                onSelectIndex = { idx ->
                                    val chosen = isoStops[idx]
                                    onProStateChange(proState.copy(iso = chosen))
                                }
                            )
                        }

                        ProParam.SHUTTER -> {
                            val currentIdx = proState.shutterNs?.let { v ->
                                shutterStops.indices.minByOrNull { abs(shutterStops[it] - v) }
                            } ?: (shutterStops.indexOfFirst { it >= 16_000_000L }.takeIf { it >= 0 } ?: (shutterStops.size / 2))

                            ProDiscreteRuler(
                                items = shutterStops.map { formatProShutter(it) },
                                selectedIndex = currentIdx,
                                isAuto = proState.shutterNs == null,
                                accentColor = accentColor,
                                onSelectIndex = { idx ->
                                    val chosen = shutterStops[idx]
                                    onProStateChange(proState.copy(shutterNs = chosen))
                                }
                            )
                        }

                        ProParam.EV -> {
                            val evList = remember(caps.evRange) { (caps.evRange.first..caps.evRange.last).toList() }
                            val currentIdx = evList.indices.minByOrNull { abs(evList[it] - exposureIndex.roundToInt()) } ?: (evList.size / 2)

                            ProDiscreteRuler(
                                items = evList.map { if (it > 0) "+$it" else "$it" },
                                selectedIndex = currentIdx,
                                isAuto = exposureIndex.roundToInt() == 0 && proState.iso == null && proState.shutterNs == null,
                                accentColor = accentColor,
                                onSelectIndex = { idx ->
                                    if (proState.iso != null || proState.shutterNs != null) {
                                        onProStateChange(proState.copy(iso = null, shutterNs = null))
                                    }
                                    onExposureChange(evList[idx].toFloat())
                                }
                            )
                        }

                        ProParam.FOCUS -> {
                            ProFocusRingSlider(
                                value = manualFocusDistance.coerceIn(0f, 1f),
                                isManual = proState.isManualFocus,
                                accentColor = accentColor,
                                onValueChange = { v ->
                                    if (!proState.isManualFocus) {
                                        onProStateChange(proState.copy(isManualFocus = true))
                                    }
                                    onManualFocusDistanceChange(v)
                                }
                            )
                        }

                        ProParam.WB -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                wbOptions.forEach { opt ->
                                    val selected = proState.kelvin == opt.kelvin
                                    val tabShape = RoundedCornerShape(8.dp)
                                    Box(
                                        modifier = Modifier
                                            .clip(tabShape)
                                            .background(
                                                if (selected) Brush.verticalGradient(listOf(accentColor.copy(alpha = 0.28f), accentColor.copy(alpha = 0.14f)))
                                                else Brush.verticalGradient(listOf(ProMetalTop, ProCard))
                                            )
                                            .border(
                                                1.dp,
                                                if (selected) accentColor else ProLine,
                                                tabShape
                                            )
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onProStateChange(proState.copy(kelvin = opt.kelvin))
                                            }
                                            .padding(horizontal = 10.dp, vertical = 7.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .background(opt.dotColor, CircleShape)
                                                    .border(0.5.dp, Color.Black.copy(alpha = 0.5f), CircleShape)
                                            )
                                            Text(
                                                text = opt.label,
                                                color = if (selected) accentColor else Color(0xFFEAE6DE),
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4) Strumenti: solo RESET quando ci sono parametri manuali attivi
        if (proState.hasManualOverrides || exposureIndex.roundToInt() != 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProToolChip(
                    text = "RESET",
                    active = false,
                    accent = accentColor,
                    modifier = Modifier.testTag("pro_auto_reset_button"),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onResetAll()
                    }
                )
            }
        }
    }
}

/**
 * Ghiera meccanica godronata a scatti discreti per ISO, SHUTTER ed EV.
 * Sostituisce il righello piatto con un selettore a tamburo metallico inciso.
 */
@Composable
private fun ProDiscreteRuler(
    items: List<String>,
    selectedIndex: Int,
    isAuto: Boolean,
    accentColor: Color,
    onSelectIndex: (Int) -> Unit
) {
    if (items.isEmpty()) return
    val haptic = LocalHapticFeedback.current
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)
    var lastHapticIdx by remember { mutableIntStateOf(safeIndex) }
    val activePos by animateFloatAsState(
        targetValue = safeIndex.toFloat(),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 900f),
        label = "pro_knurled_dial_pos"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF0B0C0F), ProCard, Color(0xFF0E1014))))
                .border(1.dp, ProLine, RoundedCornerShape(8.dp))
                .pointerInput(items.size) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val idx = (frac * items.lastIndex).roundToInt().coerceIn(0, items.lastIndex)
                        if (idx != lastHapticIdx) {
                            lastHapticIdx = idx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSelectIndex(idx)
                    }
                }
                .pointerInput(items.size) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val idx = (frac * items.lastIndex).roundToInt().coerceIn(0, items.lastIndex)
                        if (idx != lastHapticIdx) {
                            lastHapticIdx = idx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSelectIndex(idx)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val count = items.size
                val w = size.width
                val h = size.height
                val gripW = 14.dp.toPx()
                val padX = gripW + 10.dp.toPx()
                val usableW = (w - padX * 2f).coerceAtLeast(1f)

                // Godronatura laterale metallica (sinistra e destra)
                for (side in 0..1) {
                    val startX = if (side == 0) 0f else w - gripW
                    drawRect(
                        brush = Brush.verticalGradient(listOf(ProMetalTop, ProMetalBottom)),
                        topLeft = Offset(startX, 0f),
                        size = Size(gripW, h)
                    )
                    val ridgeCount = 5
                    for (r in 1 until ridgeCount) {
                        val rx = startX + (gripW * r / ridgeCount)
                        drawLine(
                            color = Color.Black.copy(alpha = 0.55f),
                            start = Offset(rx, 4.dp.toPx()),
                            end = Offset(rx, h - 4.dp.toPx()),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                    val borderX = if (side == 0) gripW else startX
                    drawLine(ProLine, Offset(borderX, 0f), Offset(borderX, h), strokeWidth = 1.dp.toPx())
                }

                // Scanalatura centrale della ghiera
                val grooveY = h * 0.56f
                drawLine(
                    color = Color.White.copy(alpha = 0.08f),
                    start = Offset(padX, grooveY),
                    end = Offset(padX + usableW, grooveY),
                    strokeWidth = 1.5.dp.toPx()
                )

                // Tacche incise
                for (i in 0 until count) {
                    val f = if (count == 1) 0.5f else i.toFloat() / (count - 1).toFloat()
                    val x = padX + f * usableW
                    val isSelected = !isAuto && i == safeIndex
                    val isMajor = i % 3 == 0 || i == 0 || i == count - 1
                    val tickH = when {
                        isSelected -> 18.dp.toPx()
                        isMajor -> 12.dp.toPx()
                        else -> 7.dp.toPx()
                    }
                    drawLine(
                        color = if (isSelected) accentColor else ProLabel.copy(alpha = if (isMajor) 0.78f else 0.35f),
                        start = Offset(x, grooveY - tickH * 0.55f),
                        end = Offset(x, grooveY + tickH * 0.45f),
                        strokeWidth = if (isSelected) 2.2.dp.toPx() else 1.2.dp.toPx(),
                        cap = StrokeCap.Square
                    )
                }

                // Cursore meccanico in titanio con indice inciso
                val activeF = if (count == 1) 0.5f else (activePos / (count - 1).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                val thumbX = padX + activeF * usableW
                val tabW = 16.dp.toPx()
                val tabH = 26.dp.toPx()
                val tabTop = grooveY - tabH / 2f
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFF42464F), Color(0xFF21242A))),
                    topLeft = Offset(thumbX - tabW / 2f, tabTop),
                    size = Size(tabW, tabH),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
                drawRoundRect(
                    color = if (isAuto) Color.White.copy(alpha = 0.35f) else accentColor,
                    topLeft = Offset(thumbX - tabW / 2f, tabTop),
                    size = Size(tabW, tabH),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    style = Stroke(1.2.dp.toPx())
                )
                // Tacca centrale luminosa sul cursore
                drawLine(
                    color = if (isAuto) Color.White.copy(alpha = 0.75f) else accentColor,
                    start = Offset(thumbX, tabTop + 3.dp.toPx()),
                    end = Offset(thumbX, tabTop + tabH - 3.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // Indice triangolare superiore
                val notch = Path().apply {
                    moveTo(thumbX - 4.dp.toPx(), 2.dp.toPx())
                    lineTo(thumbX + 4.dp.toPx(), 2.dp.toPx())
                    lineTo(thumbX, 7.dp.toPx())
                    close()
                }
                drawPath(notch, color = if (isAuto) Color.White.copy(alpha = 0.6f) else accentColor)
            }
        }

        // Letture incise min / centro / max
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(items.first(), color = ProLabel, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
            if (items.size >= 3) {
                Text(items[items.size / 2], color = ProLabel, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
            }
            Text(items.last(), color = ProLabel, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

/**
 * Slider elicoidale personalizzato per la messa a fuoco manuale (sostituisce lo Slider Material generico).
 */
@Composable
private fun ProFocusRingSlider(
    value: Float,
    isManual: Boolean,
    accentColor: Color,
    onValueChange: (Float) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var lastDetent by remember { mutableIntStateOf(-1) }
    val clamped = value.coerceIn(0f, 1f)

    fun fireDetentHaptic(v: Float) {
        val step = (v * 10f).roundToInt()
        if (step != lastDetent) {
            lastDetent = step
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF0A0B0D), ProCard, Color(0xFF0F1115))))
                .border(1.dp, ProLine, RoundedCornerShape(8.dp))
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val pad = 22.dp.toPx()
                        val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                        val v = ((offset.x - pad) / usable).coerceIn(0f, 1f)
                        fireDetentHaptic(v)
                        onValueChange(v)
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val pad = 22.dp.toPx()
                        val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                        val v = ((change.position.x - pad) / usable).coerceIn(0f, 1f)
                        fireDetentHaptic(v)
                        onValueChange(v)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val pad = 22.dp.toPx()
                val usable = (w - pad * 2f).coerceAtLeast(1f)
                val cy = h / 2f

                // Scala millimetrica elicoidale sullo sfondo
                val ticks = 24
                for (i in 0..ticks) {
                    val tx = pad + usable * (i / ticks.toFloat())
                    val major = i % 4 == 0
                    val th = if (major) 14.dp.toPx() else 7.dp.toPx()
                    drawLine(
                        color = if (major) ProLabel.copy(alpha = 0.65f) else ProLabel.copy(alpha = 0.25f),
                        start = Offset(tx, cy - th / 2f),
                        end = Offset(tx, cy + th / 2f),
                        strokeWidth = if (major) 1.4.dp.toPx() else 1.dp.toPx()
                    )
                }

                val activeX = pad + usable * clamped
                // Linea attiva dalla distanza macro fino al collarino
                drawLine(
                    color = (if (isManual) accentColor else Color.White.copy(alpha = 0.5f)).copy(alpha = 0.75f),
                    start = Offset(pad, cy),
                    end = Offset(activeX, cy),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Collarino godronato in metallo spazzolato
                val collarW = 34.dp.toPx()
                val collarH = 30.dp.toPx()
                val collarLeft = (activeX - collarW / 2f).coerceIn(4.dp.toPx(), w - collarW - 4.dp.toPx())
                val collarTop = (h - collarH) / 2f
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFF4B4F58), Color(0xFF272A31), Color(0xFF191B20))),
                    topLeft = Offset(collarLeft, collarTop),
                    size = Size(collarW, collarH),
                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                )
                drawRoundRect(
                    color = if (isManual) accentColor else ProMetalRim,
                    topLeft = Offset(collarLeft, collarTop),
                    size = Size(collarW, collarH),
                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                    style = Stroke(1.2.dp.toPx())
                )
                // 4 scanalature verticali da presa meccanica
                for (g in -2..2) {
                    if (g == 0) continue
                    val gx = collarLeft + collarW / 2f + g * 5.dp.toPx()
                    drawLine(
                        color = Color.Black.copy(alpha = 0.55f),
                        start = Offset(gx, collarTop + 5.dp.toPx()),
                        end = Offset(gx, collarTop + collarH - 5.dp.toPx()),
                        strokeWidth = 1.2.dp.toPx()
                    )
                }
                // Linea centrale luminosa di riferimento
                drawLine(
                    color = if (isManual) accentColor else Color.White,
                    start = Offset(collarLeft + collarW / 2f, collarTop + 3.dp.toPx()),
                    end = Offset(collarLeft + collarW / 2f, collarTop + collarH - 3.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("0.1m MACRO", color = ProLabel, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
            Text("0.8m", color = ProLabel, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
            Text("2.5m", color = ProLabel, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
            Text("∞ INF", color = ProLabel, fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Slider ottico professionale 0.6x–2.0x in stile barilotto obiettivo con scala focale incisa.
 * Posizionato nella card in pelle al posto dei tasti W-2x in modalità PRO.
 */
@Composable
fun ProFocalZoomSlider(
    zoomRatio: Float,
    minZoomRatio: Float,
    maxZoomRatio: Float,
    accentColor: Color,
    onZoomChange: (Float) -> Unit,
    onDraggingChange: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val lo = minZoomRatio.coerceIn(0.5f, 1.0f)
    val hi = maxZoomRatio.coerceAtLeast(lo + 0.1f)
    val currentOnZoom by rememberUpdatedState(onZoomChange)
    val currentOnDrag by rememberUpdatedState(onDraggingChange)

    fun zoomToFrac(z: Float): Float = ((z.coerceIn(lo, hi) - lo) / (hi - lo)).coerceIn(0f, 1f)
    fun fracToZoom(f: Float): Float = (lo + f.coerceIn(0f, 1f) * (hi - lo)).coerceIn(lo, hi)

    var pressed by remember { mutableStateOf(false) }
    var lastDetent by remember { mutableIntStateOf(-1) }
    val thumbFrac = zoomToFrac(zoomRatio)

    fun checkDetent(z: Float) {
        val d = when {
            z < 0.8f -> 0
            z < 1.25f -> 1
            z < 1.75f -> 2
            else -> 3
        }
        if (d != lastDetent) {
            lastDetent = d
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val thumbW = 64.dp
    val thumbH = 34.dp

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .shadow(3.dp, RoundedCornerShape(10.dp))
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.verticalGradient(listOf(ProMetalTop, Color(0xFF111215), Color(0xFF0A0B0D))))
                .border(1.2.dp, if (pressed) accentColor else ProMetalRim, RoundedCornerShape(10.dp))
                .pointerInput(lo, hi) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val thumbPx = thumbW.toPx()
                        val span = (size.width - thumbPx).coerceAtLeast(1f)
                        fun fracAt(x: Float) = ((x - thumbPx / 2f) / span).coerceIn(0f, 1f)

                        pressed = true
                        currentOnDrag?.invoke(true)
                        val z0 = fracToZoom(fracAt(down.position.x))
                        checkDetent(z0)
                        currentOnZoom(z0)
                        drag(down.id) { change ->
                            change.consume()
                            val z = fracToZoom(fracAt(change.position.x))
                            checkDetent(z)
                            currentOnZoom(z)
                        }
                        pressed = false
                        currentOnDrag?.invoke(false)
                    }
                }
        ) {
            val density = LocalDensity.current
            val widthPx = constraints.maxWidth.toFloat()
            val thumbPx = with(density) { thumbW.toPx() }
            val spanPx = (widthPx - thumbPx).coerceAtLeast(1f)
            val thumbOffsetPx = (thumbFrac * spanPx).coerceIn(0f, spanPx)

            // Scala incisa delle lunghezze focali sul fondo + godronatura laterale
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val gripW = 8.dp.toPx()
                val pad = thumbPx / 2f
                val usable = (w - pad * 2f).coerceAtLeast(1f)
                val cy = h / 2f

                // Estremità godronate metalliche
                for (side in 0..1) {
                    val sx = if (side == 0) 0f else w - gripW
                    drawRect(
                        brush = Brush.verticalGradient(listOf(ProMetalTop, ProMetalBottom)),
                        topLeft = Offset(sx, 0f),
                        size = Size(gripW, h)
                    )
                    drawLine(ProLine, Offset(if (side == 0) gripW else sx, 0f), Offset(if (side == 0) gripW else sx, h), 1.dp.toPx())
                }

                // Linea guida centrale incisa
                drawLine(
                    color = ProLine.copy(alpha = 0.75f),
                    start = Offset(pad, cy),
                    end = Offset(pad + usable, cy),
                    strokeWidth = 1.2.dp.toPx()
                )

                // Tacche graduate tra lo e 2.0x
                val tickCount = 16
                for (i in 0..tickCount) {
                    val tx = pad + usable * (i / tickCount.toFloat())
                    val isMajor = i == 0 || i == tickCount || i % 4 == 0
                    val th = if (isMajor) 15.dp.toPx() else 7.dp.toPx()
                    drawLine(
                        color = if (isMajor) ProLabel.copy(alpha = 0.85f) else ProLabel.copy(alpha = 0.35f),
                        start = Offset(tx, cy - th / 2f),
                        end = Offset(tx, cy + th / 2f),
                        strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx()
                    )
                }

                // Tacca ottica 1.0x evidenziata in ottone
                if (1.0f in lo..hi) {
                    val oneX = pad + usable * zoomToFrac(1.0f)
                    drawLine(
                        color = ProBrass,
                        start = Offset(oneX, 4.dp.toPx()),
                        end = Offset(oneX, h - 4.dp.toPx()),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }

            // Cursore godronato in metallo spazzolato con finestra focale
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset(x = thumbOffsetPx.roundToInt(), y = 0) }
                    .size(width = thumbW, height = thumbH)
                    .shadow(5.dp, RoundedCornerShape(7.dp))
                    .clip(RoundedCornerShape(7.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF555963), Color(0xFF2D3038), Color(0xFF1A1C21))))
                    .border(1.2.dp, if (pressed) accentColor else ProBrass.copy(alpha = 0.85f), RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(Modifier.width(1.5.dp).height(14.dp).background(Color.Black.copy(alpha = 0.6f)))
                    Text(
                        text = "${String.format(java.util.Locale.US, "%.1f", zoomRatio)}x",
                        color = if (pressed) accentColor else Color(0xFFF5F1E8),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                    Box(Modifier.width(1.5.dp).height(14.dp).background(Color.Black.copy(alpha = 0.6f)))
                }
            }
        }

        // Scala focale incisa sotto il barilotto (al posto dei vecchi pulsanti W - 2x)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (lo < 0.9f) "${String.format(java.util.Locale.US, "%.1f", lo)}x UW" else "1.0x W",
                color = ProLabel,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold
            )
            if (lo < 0.9f) {
                Text(
                    text = "1.0x W",
                    color = ProBrass.copy(alpha = 0.9f),
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "1.5x",
                color = ProLabel,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "${String.format(java.util.Locale.US, "%.1f", hi)}x MAX",
                color = ProLabel,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

// ───────────────────────── Stile "pelle / fotocamera professionale" ─────────────────────────
val ProLeatherBase = Color(0xFF1D1612)
val ProNavy = ProLeatherBase
val ProDeckColor = ProLeatherBase
private val ProLeatherLight = Color(0xFF2B211B)
private val ProLeatherShadow = Color(0xFF0E0A08)
val ProMetalTop = Color(0xFF3E424B)
val ProMetalMid = Color(0xFF25282F)
val ProMetalBottom = Color(0xFF14161B)
val ProMetalRim = Color(0xFF606572)
private val ProCard = Color(0xFF141519)
val ProLine = Color(0xFF42464F)
val ProStitch = Color(0xFFD9A75E)
private val ProLabel = Color(0xFFB3ACA0)
val ProBrass = Color(0xFFE5AB47)

private object ProLeatherTileCache {
    @Volatile
    private var cachedStepPx: Int = 0
    @Volatile
    private var cachedTile: ImageBitmap? = null

    fun getOrCreateTile(stepPxFloat: Float, pebbleRadiusPx: Float): ImageBitmap {
        val tileSide = (stepPxFloat * 8f).roundToInt().coerceIn(64, 192)
        cachedTile?.let { existing ->
            if (cachedStepPx == tileSide) return existing
        }
        val bmp = Bitmap.createBitmap(tileSide, tileSide, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        val step = tileSide / 8f
        for (ry in 0 until 8) {
            val baseY = ry * step
            for (cx in 0 until 8) {
                val hash = (cx * 73856093) xor (ry * 19349663)
                val jx = ((hash and 0xFF) / 255f - 0.5f) * step * 0.58f
                val jy = (((hash ushr 8) and 0xFF) / 255f - 0.5f) * step * 0.58f
                val px = ((cx * step + jx + (if (ry % 2 == 1) step * 0.5f else 0f)) % tileSide + tileSide) % tileSide
                val py = ((baseY + jy) % tileSide + tileSide) % tileSide
                val shade = ((hash ushr 16) and 0xFF) / 255f
                val rScale = 0.85f + (((hash ushr 24) and 0x0F) / 15f) * 0.35f

                for (ox in -1..1) {
                    val drawX = px + ox * tileSide
                    if (drawX < -pebbleRadiusPx * 2f || drawX > tileSide + pebbleRadiusPx * 2f) continue
                    for (oy in -1..1) {
                        val drawY = py + oy * tileSide
                        if (drawY < -pebbleRadiusPx * 2f || drawY > tileSide + pebbleRadiusPx * 2f) continue

                        paint.color = android.graphics.Color.argb(((0.28f + shade * 0.16f) * 255f).toInt(), 0, 0, 0)
                        canvas.drawCircle(drawX + 1.1f, drawY + 1.2f, pebbleRadiusPx * rScale * 1.18f, paint)

                        paint.color = android.graphics.Color.argb(((0.18f + shade * 0.14f) * 255f).toInt(), 0x4A, 0x38, 0x2E)
                        canvas.drawCircle(drawX, drawY, pebbleRadiusPx * rScale * 0.88f, paint)

                        paint.color = android.graphics.Color.argb(((0.032f + shade * 0.042f) * 255f).toInt(), 255, 255, 255)
                        canvas.drawCircle(drawX - 0.6f, drawY - 0.6f, pebbleRadiusPx * rScale * 0.42f, paint)
                    }
                }
            }
        }
        val img = bmp.asImageBitmap()
        cachedStepPx = tileSide
        cachedTile = img
        return img
    }
}

/**
 * Texture procedurale in pelle martellata calda (pre-renderizzata su tile ShaderBrush) +
 * cornice superiore in metallo spazzolato, cuciture a vista color cuoio e borchie metalliche.
 */
fun Modifier.cameraLeatherSurface(
    showTopBezel: Boolean = true,
    showStitching: Boolean = true,
    showBottomStitching: Boolean = false
): Modifier = this.drawWithCache {
    val w = size.width
    val h = size.height
    val stepPx = 8.5.dp.toPx().coerceAtLeast(7f)
    val pebbleRadius = 2.4.dp.toPx()
    val tile = ProLeatherTileCache.getOrCreateTile(stepPx, pebbleRadius)
    val leatherBrush = ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
    val baseGradient = Brush.verticalGradient(
        colors = listOf(ProLeatherLight, ProLeatherBase, ProLeatherShadow)
    )
    val bezelGradient = Brush.verticalGradient(listOf(ProMetalRim, ProMetalMid, ProLeatherShadow))
    val stitchDash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f)
    val bezelH = 3.5.dp.toPx()
    val stitchY = if (showTopBezel) 8.5.dp.toPx() else 5.5.dp.toPx()
    val bottomStitchY = h - 5.5.dp.toPx()

    onDrawBehind {
        // 1. Base in pelle scura espresso-nero + grana martellata ripetuta via shader GPU
        drawRect(brush = baseGradient)
        drawRect(brush = leatherBrush)

        // 2. Cornice superiore in titanio spazzolato con bisello luminoso
        if (showTopBezel) {
            drawRect(
                brush = bezelGradient,
                topLeft = Offset(0f, 0f),
                size = Size(w, bezelH)
            )
            drawLine(
                color = Color.White.copy(alpha = 0.30f),
                start = Offset(0f, 0.7f),
                end = Offset(w, 0.7f),
                strokeWidth = 1.dp.toPx()
            )
        }

        // 3. Cuciture a vista color cuoio/oro con solco d'ago
        if (showStitching && w > 28.dp.toPx()) {
            val inset = 12.dp.toPx()
            drawLine(
                color = Color.Black.copy(alpha = 0.7f),
                start = Offset(inset, stitchY + 1.1f),
                end = Offset(w - inset, stitchY + 1.1f),
                strokeWidth = 1.6.dp.toPx(),
                pathEffect = stitchDash
            )
            drawLine(
                color = ProStitch.copy(alpha = 0.72f),
                start = Offset(inset, stitchY),
                end = Offset(w - inset, stitchY),
                strokeWidth = 1.3.dp.toPx(),
                pathEffect = stitchDash
            )
            for (rx in listOf(7.dp.toPx(), w - 7.dp.toPx())) {
                drawCircle(Color.Black.copy(alpha = 0.65f), radius = 2.6.dp.toPx(), center = Offset(rx, stitchY))
                drawCircle(ProMetalRim, radius = 2.dp.toPx(), center = Offset(rx, stitchY))
                drawCircle(Color.White.copy(alpha = 0.45f), radius = 0.8.dp.toPx(), center = Offset(rx - 0.4f, stitchY - 0.4f))
            }
        }

        if (showBottomStitching && w > 28.dp.toPx() && h > 24.dp.toPx()) {
            val inset = 12.dp.toPx()
            drawLine(
                color = Color.Black.copy(alpha = 0.7f),
                start = Offset(inset, bottomStitchY + 1.1f),
                end = Offset(w - inset, bottomStitchY + 1.1f),
                strokeWidth = 1.6.dp.toPx(),
                pathEffect = stitchDash
            )
            drawLine(
                color = ProStitch.copy(alpha = 0.68f),
                start = Offset(inset, bottomStitchY),
                end = Offset(w - inset, bottomStitchY),
                strokeWidth = 1.3.dp.toPx(),
                pathEffect = stitchDash
            )
        }
    }
}

private const val SCOPE_BINS = 64
private const val WAVE_COLS = 48
private const val WAVE_ROWS = 24

private class ProScopeData(val hist: Array<FloatArray>, val wave: FloatArray)

/** Frame della preview gia' ridotto dalla GPU. Chiamare dal main thread; il chiamante ricicla il Bitmap. */
fun proGrabPreviewFrame(pv: androidx.camera.view.PreviewView, maxSide: Int): Bitmap? {
    val tv = (0 until pv.childCount).map { pv.getChildAt(it) }
        .firstOrNull { it is android.view.TextureView } as? android.view.TextureView
        ?: return null
    if (!tv.isAvailable || tv.width <= 0 || tv.height <= 0) return null
    val sc = (maxSide.toFloat() / maxOf(tv.width, tv.height)).coerceAtMost(1f)
    val w = (tv.width * sc).roundToInt().coerceAtLeast(16)
    val h = (tv.height * sc).roundToInt().coerceAtLeast(16)
    return try { tv.getBitmap(w, h) } catch (_: Throwable) { null }
}

private fun computeScopes(bmp: Bitmap): ProScopeData {
    val w = bmp.width
    val h = bmp.height
    val px = IntArray(w * h)
    bmp.getPixels(px, 0, w, 0, 0, w, h)
    val hist = Array(4) { FloatArray(SCOPE_BINS) }
    val wave = FloatArray(WAVE_COLS * WAVE_ROWS)
    for (y in 0 until h) {
        val row = y * w
        for (x in 0 until w) {
            val p = px[row + x]
            val r = (p shr 16) and 255
            val g = (p shr 8) and 255
            val b = p and 255
            val l = (r * 299 + g * 587 + b * 114) / 1000
            hist[0][r shr 2]++; hist[1][g shr 2]++; hist[2][b shr 2]++; hist[3][l shr 2]++
            val c = x * WAVE_COLS / w
            val rr = ((255 - l) * WAVE_ROWS / 256).coerceIn(0, WAVE_ROWS - 1)
            wave[rr * WAVE_COLS + c]++
        }
    }
    var hMax = 1f
    for (c in 0..3) for (i in 1 until SCOPE_BINS - 1) if (hist[c][i] > hMax) hMax = hist[c][i]
    for (c in 0..3) for (i in 0 until SCOPE_BINS) hist[c][i] = kotlin.math.sqrt((hist[c][i] / hMax).coerceAtMost(1f))
    var wMax = 1f
    for (v in wave) if (v > wMax) wMax = v
    for (i in wave.indices) wave[i] = kotlin.math.sqrt(wave[i] / wMax)
    return ProScopeData(hist, wave)
}

@Composable
private fun ProScopesRow(
    grabFrame: () -> Bitmap?,
    isFilterActive: Boolean,
    accent: Color,
    filterContentDescription: String,
    onFilterClick: () -> Unit,
    isPaused: Boolean = false
) {
    var data by remember { mutableStateOf<ProScopeData?>(null) }
    val grab by rememberUpdatedState(grabFrame)
    LaunchedEffect(isPaused) {
        if (isPaused) return@LaunchedEffect
        while (true) {
            val bmp = try { grab() } catch (_: Throwable) { null }
            if (bmp != null) {
                data = try {
                    withContext(Dispatchers.Default) { try { computeScopes(bmp) } finally { bmp.recycle() } }
                } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                    throw e
                } catch (_: Throwable) { null }
            }
            delay(700)
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().height(66.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProScopeCard("Rec.709", Modifier.weight(1f).fillMaxHeight()) { ProHistogram(data) }
        ProFilterDialButton(
            isActive = isFilterActive,
            accent = accent,
            contentDescription = filterContentDescription,
            onClick = onFilterClick
        )
        ProScopeCard("Waveform", Modifier.weight(1f).fillMaxHeight()) { ProWaveform(data) }
    }
}

@Composable
private fun ProScopeCard(title: String, modifier: Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ProCard)
            .border(
                1.dp,
                Brush.verticalGradient(listOf(ProMetalRim, ProLine, Color(0xFF1F2126))),
                RoundedCornerShape(8.dp)
            )
    ) {
        Box(Modifier.fillMaxSize().padding(start = 4.dp, end = 4.dp, top = 13.dp, bottom = 4.dp)) { content() }
        Text(
            text = title,
            color = ProLabel,
            fontSize = 8.sp,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.6.sp,
            modifier = Modifier.padding(start = 7.dp, top = 3.dp)
        )
    }
}

@Composable
private fun ProHistogram(data: ProScopeData?) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        for (i in 1..3) drawLine(ProLine.copy(alpha = 0.6f), Offset(w * i / 4f, 0f), Offset(w * i / 4f, h), 1f)
        val d = data ?: return@Canvas
        val bw = w / SCOPE_BINS
        val colors = listOf(Color(0xFFFF5252), Color(0xFF47E08A), Color(0xFF5C9CFF), Color(0xFFF3EFE6))
        for (c in 0..3) {
            val a = if (c == 3) 0.85f else 0.5f
            for (i in 0 until SCOPE_BINS) {
                val v = d.hist[c][i]
                if (v <= 0.01f) continue
                val x = i * bw + bw / 2f
                drawLine(colors[c].copy(alpha = a), Offset(x, h), Offset(x, h - v * h), strokeWidth = if (c == 3) bw * 0.55f else bw * 0.95f)
            }
        }
    }
}

@Composable
private fun ProWaveform(data: ProScopeData?) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        for (i in 1..3) drawLine(ProLine.copy(alpha = 0.6f), Offset(0f, h * i / 4f), Offset(w, h * i / 4f), 1f)
        val d = data ?: return@Canvas
        val cw = w / WAVE_COLS
        val ch = h / WAVE_ROWS
        val green = Color(0xFF47E08A)
        for (r in 0 until WAVE_ROWS) for (c in 0 until WAVE_COLS) {
            val v = d.wave[r * WAVE_COLS + c]
            if (v < 0.06f) continue
            drawRect(green.copy(alpha = (v * 0.95f).coerceAtMost(1f)), Offset(c * cw, r * ch), Size(cw + 0.5f, ch + 0.5f))
        }
    }
}

@Composable
private fun ProFilterDialButton(
    isActive: Boolean,
    accent: Color,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(60.dp)
            .clip(CircleShape)
            .testTag("pro_filter_button")
            .bounceClick(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val rOuter = size.minDimension / 2f
            // Anello esterno godronato in metallo
            drawCircle(
                brush = Brush.verticalGradient(listOf(ProMetalTop, ProMetalBottom)),
                radius = rOuter
            )
            // 24 tacche radiali sulla corona della ghiera
            val ticks = 24
            for (i in 0 until ticks) {
                val angle = (i * 2.0 * Math.PI / ticks)
                val r0 = rOuter - 4.dp.toPx()
                val r1 = rOuter - 0.8.dp.toPx()
                drawLine(
                    color = if (i % 6 == 0) ProBrass.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.25f),
                    start = Offset(cx + (r0 * cos(angle)).toFloat(), cy + (r0 * sin(angle)).toFloat()),
                    end = Offset(cx + (r1 * cos(angle)).toFloat(), cy + (r1 * sin(angle)).toFloat()),
                    strokeWidth = if (i % 6 == 0) 1.5.dp.toPx() else 1.dp.toPx()
                )
            }
            // Quadrante interno
            drawCircle(
                color = if (isActive) accent.copy(alpha = 0.20f) else ProCard,
                radius = rOuter - 5.dp.toPx()
            )
            drawCircle(
                color = if (isActive) accent else ProMetalRim,
                radius = rOuter - 5.dp.toPx(),
                style = Stroke(1.5.dp.toPx())
            )
        }
        Icon(
            imageVector = Icons.Default.Palette,
            contentDescription = contentDescription,
            tint = if (isActive) accent else Color(0xFFF3EFE6),
            modifier = Modifier.size(22.dp)
        )
    }
}

private class ProCell(val label: String, val value: String, val param: ProParam?, val overridden: Boolean)

@Composable
private fun ProParamStrip(
    proState: ProModeState,
    exposureIndex: Float,
    manualFocusDistance: Float,
    lensLabel: String,
    accentColor: Color,
    trans: (String, String, String, String, String, String) -> String,
    onParam: (ProParam) -> Unit
) {
    val manual = proState.iso != null || proState.shutterNs != null
    val cells = listOf(
        ProCell(trans("LENS", "OBIETT.", "OBJECTIF", "OBJEKTIV", "OBJETIVO", "ОБЪЕКТИВ"), lensLabel.ifBlank { "—" }, null, false),
        ProCell(trans("SHUTTER", "OTTURAT.", "OBTURAT.", "VERSCHL.", "OBTUR.", "ВЫДЕРЖКА"), formatProShutter(proState.shutterNs), ProParam.SHUTTER, proState.shutterNs != null),
        ProCell("ISO", formatProIso(proState.iso), ProParam.ISO, proState.iso != null),
        ProCell("WB", formatProWb(proState.kelvin), ProParam.WB, proState.kelvin != null),
        ProCell(trans("FOCUS", "FUOCO", "M.A.P.", "FOKUS", "ENFOQUE", "ФОКУС"), formatProFocus(manualFocusDistance, proState.isManualFocus), ProParam.FOCUS, proState.isManualFocus),
        ProCell("EV", if (manual) "MAN" else formatProEv(exposureIndex), ProParam.EV, !manual && exposureIndex.roundToInt() != 0)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Brush.verticalGradient(listOf(ProMetalTop, ProMetalMid, ProMetalBottom)))
            .border(1.dp, ProMetalRim, RoundedCornerShape(8.dp))
            .padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        cells.forEach { c ->
            val selected = c.param != null && proState.activeParam == c.param
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .then(
                        if (selected) Modifier
                            .background(ProCard)
                            .border(1.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                        else Modifier
                    )
                    .then(if (c.param != null) Modifier.clickable { onParam(c.param) } else Modifier)
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        c.label,
                        color = ProLabel,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.4.sp,
                        maxLines = 1
                    )
                    if (c.overridden) {
                        Box(Modifier.padding(start = 3.dp).size(5.dp).background(accentColor, CircleShape))
                    }
                }
                Text(
                    text = c.value,
                    color = if (selected) accentColor else Color(0xFFF3EFE6),
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Box(
                    Modifier.padding(top = 2.dp).height(2.dp).width(18.dp)
                        .background(if (selected) accentColor else Color.Transparent, RoundedCornerShape(1.dp))
                )
            }
        }
    }
}

@Composable
private fun ProToolChip(
    text: String,
    active: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (active) Brush.verticalGradient(listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.14f)))
                else Brush.verticalGradient(listOf(ProMetalTop, ProMetalBottom))
            )
            .border(1.dp, if (active) accent else ProMetalRim, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (active) accent else Color(0xFFEAE6DE),
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp
        )
    }
}

// ───────────────────────── Transizioni ingresso/uscita PRO ─────────────────────────

/**
 * Tendina continua 100% GPU-driven: mantiene il pannello PRO ancorato in basso (misurato una volta sola)
 * ed esegue discesa dalla Material Capsule e risalita esclusivamente tramite `graphicsLayer`.
 */
@Composable
fun ProModeCurtainHost(
    isProMode: Boolean,
    capsuleTopDp: Dp,
    capsuleWidthDp: Dp = 154.dp,
    capsuleHeightDp: Dp = 36.dp,
    onCurtainSettled: () -> Unit,
    modifier: Modifier = Modifier,
    maxPanelWidth: Dp = 640.dp,
    panelAlignment: Alignment = Alignment.BottomCenter,
    content: @Composable () -> Unit
) {
    var keepMounted by remember { mutableStateOf(isProMode) }
    val progress = remember { Animatable(if (isProMode) 1f else 0f) }
    var hasInitialized by remember { mutableStateOf(false) }
    val currentOnSettled by rememberUpdatedState(onCurtainSettled)
    var panelWidthPx by remember { mutableFloatStateOf(0f) }
    var panelHeightPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current

    LaunchedEffect(isProMode) {
        if (!hasInitialized) {
            hasInitialized = true
            if (isProMode) {
                keepMounted = true
                progress.snapTo(1f)
            }
            return@LaunchedEffect
        }
        if (isProMode) {
            keepMounted = true
            // Fase 1: lascia 180ms alla Material Capsule per aprirsi in alto
            delay(180)
            // Fase 2: la tendina esce dalla capsule e scende fluidamente fino in basso
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 780,
                    easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                )
            )
            currentOnSettled()
        } else {
            if (keepMounted || progress.value > 0f) {
                progress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = 560,
                        easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
                    )
                )
                keepMounted = false
            }
        }
    }

    if (!keepMounted && !isProMode) return

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenHeightPx = with(density) { maxHeight.toPx() }
        val capTopPx = with(density) { capsuleTopDp.toPx() }
        val capWidthPx = with(density) { capsuleWidthDp.toPx() }
        val capHeightPx = with(density) { capsuleHeightDp.toPx() }
        val startCornerPx = with(density) { 24.dp.toPx() }

        Box(
            modifier = Modifier
                .align(panelAlignment)
                .widthIn(max = maxPanelWidth)
                .fillMaxWidth()
                .wrapContentHeight()
                .onSizeChanged { size ->
                    if (size.width > 0) panelWidthPx = size.width.toFloat()
                    if (size.height > 0) panelHeightPx = size.height.toFloat()
                }
                .graphicsLayer {
                    val p = progress.value.coerceIn(0f, 1f)
                    val settled = isProMode && p >= 0.999f
                    if (settled) {
                        alpha = 1f
                        scaleX = 1f
                        scaleY = 1f
                        translationY = 0f
                        clip = false
                    } else if (panelHeightPx <= 0f || panelWidthPx <= 0f) {
                        alpha = 0f
                    } else {
                        val panelTopY = screenHeightPx - panelHeightPx
                        val startTopY = capTopPx + capHeightPx * 0.35f
                        val startScaleX = (capWidthPx / panelWidthPx).coerceIn(0.22f, 1f)
                        val widthP = (p / 0.48f).coerceIn(0f, 1f)
                        val sx = floatLerp(startScaleX, 1f, widthP)
                        val sy = floatLerp(0.08f, 1f, p)

                        scaleX = sx
                        scaleY = sy
                        translationY = floatLerp(startTopY - panelTopY, 0f, p)
                        alpha = (p / 0.14f).coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        val r = floatLerp(startCornerPx, 0f, p)
                        shape = RoundedCornerShape(r)
                        clip = true
                    }
                }
        ) {
            content()
        }
    }
}

/**
 * Wrapper attivato a fine discesa della tendina PRO (incrementando [triggerKey]).
 */
@Composable
fun ProModeWaveOverlay(
    triggerKey: Int,
    modifier: Modifier = Modifier
) {
    var activeKey by remember { mutableIntStateOf(0) }
    LaunchedEffect(triggerKey) {
        if (triggerKey > 0) {
            activeKey = triggerKey
        }
    }
    if (activeKey > 0) {
        androidx.compose.runtime.key(activeKey) {
            ProXpWaveOverlay(
                modifier = modifier,
                onFinished = {
                    if (activeKey == triggerKey) {
                        activeKey = 0
                    }
                }
            )
        }
    }
}

/**
 * Onda trasparente finale che sale dal basso verso l'alto portando la firma "proXP"
 * centrata sulla cresta e svanendo oltre il bordo superiore, senza allocazioni per-frame.
 */
@Composable
fun ProXpWaveOverlay(
    modifier: Modifier = Modifier,
    onFinished: () -> Unit = {}
) {
    val waveProgress = remember { Animatable(0f) }
    val currentOnFinished by rememberUpdatedState(onFinished)
    val fillPath = remember { Path() }
    val crestPath = remember { Path() }

    LaunchedEffect(Unit) {
        waveProgress.snapTo(0f)
        waveProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 1650,
                easing = CubicBezierEasing(0.22f, 0.85f, 0.36f, 1f)
            )
        )
        currentOnFinished()
    }

    val p = waveProgress.value.coerceIn(0f, 1f)
    val waveFade = when {
        p < 0.12f -> p / 0.12f
        p > 0.78f -> ((1f - p) / 0.22f).coerceIn(0f, 1f)
        else -> 1f
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val heightPx = with(density) { maxHeight.toPx() }
        val textOffsetPx = with(density) { 20.dp.toPx() }
        val crestCenterY = heightPx * (1.10f - p * 1.24f)

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val baseWaveY = h * (1.10f - p * 1.24f)
            val waveAmp = 22.dp.toPx()
            val bandHeight = h * 0.42f
            val steps = 40

            fillPath.reset()
            crestPath.reset()

            fillPath.moveTo(0f, baseWaveY)
            for (i in 0..steps) {
                val t = i / steps.toFloat()
                val x = t * w
                val y = baseWaveY + sin(t * 2.0 * PI + p * 8.0).toFloat() * waveAmp
                fillPath.lineTo(x, y)
                if (i == 0) crestPath.moveTo(x, y) else crestPath.lineTo(x, y)
            }
            val bottomY = (baseWaveY + bandHeight).coerceAtMost(h * 1.2f)
            fillPath.lineTo(w, bottomY)
            fillPath.lineTo(0f, bottomY)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.14f * waveFade),
                        Color.White.copy(alpha = 0.04f * waveFade),
                        Color.Transparent
                    ),
                    startY = baseWaveY - waveAmp,
                    endY = baseWaveY + bandHeight
                )
            )

            drawPath(
                path = crestPath,
                color = Color.White.copy(alpha = 0.42f * waveFade),
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        val textLiftPx = crestCenterY - heightPx * 0.5f - textOffsetPx
        Text(
            text = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        color = Color.White,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 0.5.sp
                    )
                ) {
                    append("pro")
                }
                withStyle(
                    SpanStyle(
                        color = Color(0xFFFFD54F),
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp
                    )
                ) {
                    append("XP")
                }
            },
            fontSize = 30.sp,
            style = TextStyle(
                shadow = Shadow(
                    color = Color(0xFFFFD54F).copy(alpha = 0.65f),
                    offset = Offset.Zero,
                    blurRadius = 22f
                )
            ),
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    translationY = textLiftPx
                }
                .alpha(waveFade)
        )
    }
}
