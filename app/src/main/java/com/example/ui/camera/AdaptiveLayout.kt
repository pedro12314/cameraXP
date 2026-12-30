package com.example.ui.camera

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.view.WindowManager
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.video.Recorder
import androidx.camera.video.VideoCapture
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker

enum class AdaptiveWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED
}

enum class AdaptiveHeightClass {
    COMPACT,
    MEDIUM,
    EXPANDED
}

enum class FoldPosture {
    FLAT,
    TABLETOP,
    BOOK
}

data class FoldState(
    val posture: FoldPosture = FoldPosture.FLAT,
    val hingeBoundsPx: Rect? = null,
    val isSeparating: Boolean = false
)

data class AdaptiveLayoutSpec(
    val maxWidth: Dp,
    val maxHeight: Dp,
    val widthClass: AdaptiveWidthClass,
    val heightClass: AdaptiveHeightClass,
    val foldState: FoldState,
    val isLandscape: Boolean,
    val isLargeScreen: Boolean,
    val hingeLeftDp: Dp,
    val hingeTopDp: Dp,
    val hingeRightDp: Dp,
    val hingeBottomDp: Dp,
    val useTabletopCameraSplit: Boolean,
    val useSideCameraSplit: Boolean,
    val cameraSideDeckWidthDp: Dp,
    val useTabletFloatingPod: Boolean = false
) {
    val isExpanded: Boolean get() = widthClass == AdaptiveWidthClass.EXPANDED
    val isMediumOrExpanded: Boolean get() = widthClass != AdaptiveWidthClass.COMPACT
}

fun computeAdaptiveLayoutSpec(
    maxWidth: Dp,
    maxHeight: Dp,
    density: Density,
    foldState: FoldState
): AdaptiveLayoutSpec {
    val widthClass = when {
        maxWidth >= 840.dp -> AdaptiveWidthClass.EXPANDED
        maxWidth >= 600.dp -> AdaptiveWidthClass.MEDIUM
        else -> AdaptiveWidthClass.COMPACT
    }
    val heightClass = when {
        maxHeight >= 900.dp -> AdaptiveHeightClass.EXPANDED
        maxHeight >= 480.dp -> AdaptiveHeightClass.MEDIUM
        else -> AdaptiveHeightClass.COMPACT
    }
    val isLandscape = maxWidth > maxHeight
    val isLargeScreen = widthClass != AdaptiveWidthClass.COMPACT

    val hinge = foldState.hingeBoundsPx
    val hingeLeftDp = if (hinge != null) with(density) { hinge.left.toDp() } else 0.dp
    val hingeTopDp = if (hinge != null) with(density) { hinge.top.toDp() } else 0.dp
    val hingeRightDp = if (hinge != null) with(density) { hinge.right.toDp() } else 0.dp
    val hingeBottomDp = if (hinge != null) with(density) { hinge.bottom.toDp() } else 0.dp

    val validTabletopHinge = foldState.posture == FoldPosture.TABLETOP &&
        hinge != null &&
        hingeTopDp > 140.dp &&
        (maxHeight - hingeBottomDp) > 130.dp

    val validBookHinge = foldState.posture == FoldPosture.BOOK &&
        hinge != null &&
        hingeLeftDp > 220.dp &&
        (maxWidth - hingeRightDp) > 220.dp

    val isTabletViewport = minOf(maxWidth, maxHeight) >= 580.dp
    val useTabletFloatingPod = !validTabletopHinge && !validBookHinge && isTabletViewport

    val useSideCameraSplit = !validTabletopHinge &&
        (validBookHinge || (isLandscape && maxWidth >= 660.dp))

    val cameraSideDeckWidthDp = when {
        validBookHinge -> (maxWidth - hingeRightDp).coerceIn(240.dp, 420.dp)
        useSideCameraSplit -> (maxWidth * 0.34f).coerceIn(280.dp, 370.dp)
        else -> 0.dp
    }

    return AdaptiveLayoutSpec(
        maxWidth = maxWidth,
        maxHeight = maxHeight,
        widthClass = widthClass,
        heightClass = heightClass,
        foldState = foldState,
        isLandscape = isLandscape,
        isLargeScreen = isLargeScreen,
        hingeLeftDp = hingeLeftDp,
        hingeTopDp = hingeTopDp,
        hingeRightDp = hingeRightDp,
        hingeBottomDp = hingeBottomDp,
        useTabletopCameraSplit = validTabletopHinge,
        useSideCameraSplit = useSideCameraSplit,
        cameraSideDeckWidthDp = cameraSideDeckWidthDp,
        useTabletFloatingPod = useTabletFloatingPod
    )
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun rememberFoldState(): FoldState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var foldState by remember { mutableStateOf(FoldState()) }

    LaunchedEffect(context, lifecycleOwner) {
        val activity = context.findActivity() ?: return@LaunchedEffect
        val tracker = WindowInfoTracker.getOrCreate(activity)
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            tracker.windowLayoutInfo(activity).collect { layoutInfo ->
                val feature = layoutInfo.displayFeatures
                    .filterIsInstance<FoldingFeature>()
                    .firstOrNull()
                if (feature == null) {
                    foldState = FoldState()
                } else {
                    val posture = when {
                        feature.state == FoldingFeature.State.HALF_OPENED &&
                            feature.orientation == FoldingFeature.Orientation.HORIZONTAL ->
                            FoldPosture.TABLETOP
                        feature.state == FoldingFeature.State.HALF_OPENED &&
                            feature.orientation == FoldingFeature.Orientation.VERTICAL ->
                            FoldPosture.BOOK
                        feature.isSeparating &&
                            feature.orientation == FoldingFeature.Orientation.VERTICAL ->
                            FoldPosture.BOOK
                        feature.isSeparating &&
                            feature.orientation == FoldingFeature.Orientation.HORIZONTAL ->
                            FoldPosture.TABLETOP
                        else -> FoldPosture.FLAT
                    }
                    foldState = FoldState(
                        posture = posture,
                        hingeBoundsPx = feature.bounds,
                        isSeparating = feature.isSeparating
                    )
                }
            }
        }
    }
    return foldState
}

@Suppress("DEPRECATION")
fun currentDisplayRotation(context: Context): Int {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.display?.rotation
                ?: context.findActivity()?.display?.rotation
                ?: Surface.ROTATION_0
        } else {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
        }
    } catch (_: Exception) {
        Surface.ROTATION_0
    }
}

@Composable
fun CameraDisplayRotationEffect(
    preview: Preview?,
    imageCapture: ImageCapture?,
    videoCapture: VideoCapture<Recorder>?
) {
    val context = LocalContext.current
    val applyRotation = remember(preview, imageCapture, videoCapture, context) {
        {
            val rotation = currentDisplayRotation(context)
            try {
                preview?.targetRotation = rotation
            } catch (_: Exception) {
            }
            try {
                imageCapture?.targetRotation = rotation
            } catch (_: Exception) {
            }
            try {
                videoCapture?.targetRotation = rotation
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(applyRotation) {
        applyRotation()
    }

    DisposableEffect(context, applyRotation) {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {}
            override fun onDisplayRemoved(displayId: Int) {}
            override fun onDisplayChanged(displayId: Int) {
                applyRotation()
            }
        }
        dm?.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        onDispose {
            dm?.unregisterDisplayListener(listener)
        }
    }
}
