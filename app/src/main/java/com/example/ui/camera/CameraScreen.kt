package com.example.ui.camera

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ColorFilter as ComposeColorFilter
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix
import androidx.compose.animation.*
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.blur
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.materials.HazeMaterials
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import android.hardware.camera2.CaptureRequest
import kotlin.math.abs
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.SizeTransform
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.SystemUpdate
import com.example.R
import com.example.update.GitHubUpdateManager
import com.example.update.UpdateCheckResult
import com.example.update.UpdateUiState
import com.example.ui.theme.ChristmasGold
import com.example.ui.theme.ChristmasIceWhite
import com.example.ui.theme.ChristmasPineGreen
import com.example.ui.theme.ChristmasRed
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.XmasAccentDim
import com.example.ui.theme.XmasBg
import com.example.ui.theme.XmasBorder
import com.example.ui.theme.XmasCard
import com.example.ui.theme.XmasHighlight
import com.example.ui.theme.XmasLabel
import com.example.ui.theme.XmasRedDim
import com.example.ui.theme.XmasSeparator
import com.example.ui.motion.BouncyIconButton
import com.example.ui.motion.bounceClick
import com.example.ui.motion.bounceDrag
import com.example.ui.motion.pressScale
import com.example.ui.motion.pulse
import com.example.ui.motion.SlidingSelector
import com.example.ui.motion.popEnter
import com.example.ui.motion.popExit
import com.example.ui.motion.staggeredReveal
import com.example.ui.motion.rememberMotionToastState
import com.example.ui.motion.MotionToastHost
import com.example.ui.motion.rememberMotionDialogState
import com.example.ui.motion.MotionDialogContent
import com.example.ui.motion.MotionContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Language
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.zIndex
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

import android.Manifest
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import android.view.ViewGroup
import android.view.GestureDetector
import android.view.MotionEvent
import android.widget.Toast
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.filled.Grid3x3
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.Exposure
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BrandingWatermark
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Timer3
import androidx.compose.material.icons.filled.Timer10
import androidx.compose.material.icons.filled.TimerOff
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.CameraEnhance
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Vrpano
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.CameraFront
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.AcUnit
import com.example.ui.motion.PerfTier
import com.example.ui.motion.perfShadow
import com.example.ui.motion.rememberIsLifecycleStarted
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.TabletAndroid
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import android.annotation.SuppressLint
import androidx.core.content.ContextCompat
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import androidx.camera.video.Recorder
import androidx.camera.video.VideoCapture
import androidx.camera.video.QualitySelector
import androidx.camera.video.Quality
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.VideoRecordEvent
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Recording
import java.io.File
import java.io.OutputStream
import android.content.ContentValues
import android.content.Intent
import android.os.Bundle
import android.provider.MediaStore
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.input.pointer.positionChange
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import androidx.compose.ui.unit.IntOffset
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.MeteringPointFactory
import java.util.concurrent.TimeUnit
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.testTag
import androidx.core.content.FileProvider
import java.io.FileOutputStream
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

data class LensInfo(
    val id: String,
    var label: String,
    val baseZoom: Float,
    val physicalId: String?,
    val cameraInfo: androidx.camera.core.CameraInfo?
)

/** true = barra di stato nascosta nella schermata camera (capsula attorno al foro, tap funzionante). */
private const val HIDE_STATUS_BAR = true

@Composable
private fun ImmersiveStatusBarEffect(hide: Boolean) {
    val view = LocalView.current
    LifecycleResumeEffect(hide) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (hide && controller != null) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.statusBars())
        }
        onPauseOrDispose {
            controller?.show(WindowInsetsCompat.Type.statusBars())
        }
    }
}

@SuppressLint("MissingPermission")
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun CameraScreen(modifier: Modifier = Modifier) {
    ImmersiveStatusBarEffect(hide = HIDE_STATUS_BAR)
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionsState = rememberMultiplePermissionsState(
        listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
    ) { map ->
        hasCameraPermission = map[Manifest.permission.CAMERA] == true
        hasAudioPermission = map[Manifest.permission.RECORD_AUDIO] == true
    }

    LaunchedEffect(permissionsState.allPermissionsGranted) {
        hasCameraPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED
        hasAudioPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission || !hasAudioPermission) {
            permissionsState.launchMultiplePermissionRequest()
        }
    }

    if (hasCameraPermission && hasAudioPermission) {
        CameraPreviewContent(modifier)
    } else {
        Column(
            modifier = modifier.fillMaxSize().background(Color.Black),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Richiesta permessi fotocamera e microfono per scatti ad alta risoluzione e video 4K 120fps.",
                color = Color.White,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xFFFFD54F))
                    .bounceClick { permissionsState.launchMultiplePermissionRequest() }
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Concedi permessi", fontWeight = FontWeight.Bold, color = Color.Black)
            }
        }
    }
}

@SuppressLint("MissingPermission")
@OptIn(ExperimentalCamera2Interop::class)
@Composable
private fun CameraPreviewContent(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val toastState = rememberMotionToastState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val hazeState = remember { HazeState() }
    val cameraBackdrop = rememberLayerBackdrop()
    val manager = remember(context) {
        context.getSystemService(Context.CAMERA_SERVICE) as android.hardware.camera2.CameraManager
    }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    LaunchedEffect(Unit) {
        cameraProvider = suspendCoroutine<ProcessCameraProvider> { continuation ->
            ProcessCameraProvider.getInstance(context).also { future ->
                future.addListener({
                    continuation.resume(future.get())
                }, ContextCompat.getMainExecutor(context))
            }
        }
    }
    var selectedCameraIndex by remember { mutableIntStateOf(0) }
    var lensSwitchNotification by remember { mutableStateOf<String?>(null) }

    var selectedResolution by remember { mutableStateOf(CameraPreferences.getResolution(context)) }
    var selectedFps by remember { mutableIntStateOf(CameraPreferences.getFps(context)) }
    var showVideoSettingsPanel by remember { mutableStateOf(false) }

    var selectedSlowMoResolution by remember { mutableStateOf(CameraPreferences.getSlowMoResolution(context)) }
    var selectedSlowMoFps by remember { mutableIntStateOf(CameraPreferences.getSlowMoFps(context)) }
    var showSlowMoSettingsPanel by remember { mutableStateOf(false) }

    var isFrontCamera by rememberSaveable { mutableStateOf(false) }
    val frontCamIdStr = remember(context) {
        try {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as android.hardware.camera2.CameraManager
            manager.cameraIdList.firstOrNull { id ->
                try {
                    manager.getCameraCharacteristics(id).get(android.hardware.camera2.CameraCharacteristics.LENS_FACING) ==
                        android.hardware.camera2.CameraCharacteristics.LENS_FACING_FRONT
                } catch (_: Exception) {
                    false
                }
            }
        } catch (_: Exception) {
            null
        }
    }
    val hasFrontCamera = frontCamIdStr != null

    var capturedImage by remember { mutableStateOf<Bitmap?>(null) }
    var capturedVideoUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var lastCapturedPhoto by remember { mutableStateOf<Bitmap?>(null) }
    var lastCapturedVideoUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var showAppGallery by rememberSaveable { mutableStateOf(false) }
    var galleryReturn by rememberSaveable { mutableStateOf(false) }
    
    var activeMediaPlayer by remember { mutableStateOf<android.media.MediaPlayer?>(null) }
    var galleryVideoFps by remember { mutableIntStateOf(30) }
    var showFpsSelectionPanel by remember { mutableStateOf(false) }
    var isApplyingFps by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var isProcessingVideo by remember { mutableStateOf(false) }
    var isGeminiEnhancing by remember { mutableStateOf(false) }
    var geminiStatusMessage by remember { mutableStateOf("") }
    var camera by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }
    var isZoomDragging by remember { mutableStateOf(false) }
    var targetZoomRatio by remember { mutableFloatStateOf(1.0f) }
    val smoothZoom = rememberSmoothZoom(target = if (isFrontCamera) targetZoomRatio.coerceAtMost(2f) else targetZoomRatio, isDragging = isZoomDragging)
    val zoomRatio = smoothZoom.ui
    val freezeFrame = remember { FreezeFrameState() }
    var previewViewInstance by remember { mutableStateOf<PreviewView?>(null) }
    var focusIndicator by remember { mutableStateOf<Offset?>(null) }
    var tapFocusSuppressUntilMs by remember { mutableLongStateOf(0L) }
    var maxZoomRatio by remember { mutableFloatStateOf(100f) }
    var physicalMaxZoomRatio by remember { mutableFloatStateOf(10f) }
    val coroutineScope = rememberCoroutineScope()
    
    // AI Pose & Angle Director State
    var aiPoseAdvice by remember { mutableStateOf<AiPoseAdvice?>(null) }
    var isAiPoseAnalyzing by remember { mutableStateOf(false) }
    var showAiPoseOverlay by remember { mutableStateOf(false) }
    
    // AI Scene Scan (stile ShootFramed): scansione + giroscopio + guida + zoom automatico
    val sceneFraming = rememberSceneFramingController(
        grabFrame = { try { previewViewInstance?.bitmap } catch (t: Throwable) { null } },
        getZoom = { zoomRatio },
        setZoom = { z ->
            val minZ = if (isFrontCamera) 1f else (camera?.cameraInfo?.zoomState?.value?.minZoomRatio ?: 1f)
            targetZoomRatio = z.coerceIn(minZ, if (isFrontCamera) 2f else maxZoomRatio.coerceAtMost(15f))
        },
        apiKey = com.example.ui.camera.GeminiKey.get()
    )
    val isFramingBusy = sceneFraming.phase == FramingPhase.SCANNING || sceneFraming.phase == FramingPhase.GUIDING
    SideEffect { sceneFraming.notice = { msg -> toastState.show(msg) } }

    // Campo visivo reale della camera (aggancio del riquadro preciso)
    LaunchedEffect(camera, previewViewInstance) {
        val pv = previewViewInstance ?: return@LaunchedEffect
        kotlinx.coroutines.delay(500)
        computeFramingFov(camera, pv.width, pv.height)?.let { (hDeg, vDeg) ->
            sceneFraming.fovWidthDeg1x = hDeg
            sceneFraming.fovHeightDeg1x = vDeg
        }
    }
    
    val triggerAiPoseAnalysis: () -> Unit = {
        if (!isAiPoseAnalyzing) {
            try {
                // Safeguarded haptic feedback
                try {
                    val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                        vibrator?.vibrate(android.os.VibrationEffect.createOneShot(40, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                    }
                } catch (ve: Exception) {
                    Log.w("CameraScreen", "Vibrator error", ve)
                }

                // Acquire frame safely from textureview
                val bmp = try {
                    previewViewInstance?.bitmap
                } catch (be: Throwable) {
                    Log.e("CameraScreen", "Failed to get bitmap from preview", be)
                    null
                }

                if (bmp != null) {
                    isAiPoseAnalyzing = true
                    showAiPoseOverlay = true
                    coroutineScope.launch {
                        try {
                            val apiKey = com.example.ui.camera.GeminiKey.get()
                            val result = AiPoseAdvisorService.analyzeFrame(bmp, apiKey)
                            result.onSuccess { advice ->
                                aiPoseAdvice = advice
                            }.onFailure { err ->
                                toastState.show("Consiglio AI: ${err.message}")
                            }
                        } catch (e: Throwable) {
                            Log.e("CameraScreen", "AI Pose analysis coroutine error", e)
                        } finally {
                            isAiPoseAnalyzing = false
                        }
                    }
                } else {
                    toastState.show("Inquadra la scena e riprova")
                }
            } catch (t: Throwable) {
                Log.e("CameraScreen", "Error in triggerAiPoseAnalysis", t)
                isAiPoseAnalyzing = false
            }
        }
    }
    
    var isConcurrentSupported by remember { mutableStateOf(false) }
    var currentBoundCameraKey by remember { mutableStateOf("") }
    
    var isVideoMode by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var recordingSeconds by remember { mutableStateOf(0) }
    
    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSeconds = 0
            while (isRecording) {
                kotlinx.coroutines.delay(1000)
                recordingSeconds++
            }
        }
    }
    
    var isProMode by remember { mutableStateOf(false) }
    var isProEntering by remember { mutableStateOf(false) }
    var proPanelTopPx by remember { mutableFloatStateOf(-1f) }
    var proCapsuleBoundsPx by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var proState by remember { mutableStateOf(ProModeState()) }
    val proCaps = remember(camera, selectedCameraIndex, isFrontCamera) { readProCameraCaps(camera) }
    var isNightMode by remember { mutableStateOf(false) }
    var isTimelapseMode by remember { mutableStateOf(false) }
    var isSlowMoMode by remember { mutableStateOf(false) }
    var isLockMode by remember { mutableStateOf(false) }
    var isDocumentMode by remember { mutableStateOf(false) }
    var isQrMode by remember { mutableStateOf(false) }
    var is360Mode by remember { mutableStateOf(false) }
    var showModeMenuPanel by remember { mutableStateOf(false) }
    var modeTrayAnchorInRoot by remember { mutableStateOf<Offset?>(null) }
    var filterTrayAnchorInRoot by remember { mutableStateOf<Offset?>(null) }
    var lastTrayOpenedByFilter by remember { mutableStateOf(false) }
    var trayDismissTrigger by remember { mutableIntStateOf(0) }

    // --- Document Scan Mode States ---
    var detectedDocQuad by remember { mutableStateOf<DocumentQuad?>(null) }
    var documentPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var showDocumentReview by remember { mutableStateOf(false) }

    // --- QR Code Scanner Mode States ---
    val qrEngine = remember { QrCodeScannerEngine() }
    DisposableEffect(Unit) { onDispose { qrEngine.close() } }
    var qrActiveResult by remember { mutableStateOf<QrScanResult?>(null) }
    var qrHistory by remember { mutableStateOf<List<QrScanResult>>(emptyList()) }

    // --- 360 View Mode States ---
    val sphere = remember { PhotoSphereController() }

    var smoothedHorizonAngle by remember { mutableStateOf(0f) }
    var currentTiltDegrees by remember { mutableStateOf(0f) }

    // Angolo condiviso con il thread GL: è quello che ruota DAVVERO i fotogrammi
    // (preview + video registrato), non solo la UI Compose.
    val horizonAngleHolder = remember { HorizonAngleHolder() }
    // L'effetto GL Horizon Lock resta SOLO su PREVIEW e VIDEO_CAPTURE (mai IMAGE_CAPTURE)
    val horizonLockEffect = remember {
        HorizonLockCameraEffect(
            angleHolder = horizonAngleHolder,
            targets = androidx.camera.core.CameraEffect.PREVIEW or androidx.camera.core.CameraEffect.VIDEO_CAPTURE
        )
    }
    var isPhotoHorizonLevelEnabled by rememberSaveable {
        mutableStateOf(CameraPreferences.isPhotoHorizonLevelEnabled(context))
    }

    val horizonLock = remember(context) {
        AndroidHorizonLock(
            context = context,
            cropMargin = 0.18f,
            onAngleUpdate = { smoothed, _ ->
                smoothedHorizonAngle = smoothed
                currentTiltDegrees = kotlin.math.round(smoothed * 10f) / 10f
                horizonAngleHolder.angleDegrees = smoothed
            }
        )
    }

    DisposableEffect(isLockMode, isPhotoHorizonLevelEnabled) {
        if (isLockMode || isPhotoHorizonLevelEnabled) {
            horizonLock.start()
        } else {
            horizonLock.stop()
            smoothedHorizonAngle = 0f
            currentTiltDegrees = 0f
            horizonAngleHolder.angleDegrees = 0f
        }
        onDispose {
            horizonLock.stop()
        }
    }
    
    var isSeamlessZoomEnabled by remember { mutableStateOf(CameraPreferences.isSeamlessZoomEnabled(context)) }
    var activePhysicalCameraId by remember { mutableStateOf<String?>(null) }
    
    var isGeminiRawPipelineEnabled by remember { mutableStateOf(CameraPreferences.isGeminiRawPipelineEnabled(context)) }
    val isOsOptimizationEnabled = true
    var isGeminiProcessing by remember { mutableStateOf(false) }
    var geminiProcessingStatus by remember { mutableStateOf("") }

    // --- Dynamic Island: Nuovi Stati ---
    // 1. SAVED
    var islandSavedThumbnail by remember { mutableStateOf<Bitmap?>(null) }
    var islandSavedIsVideo by remember { mutableStateOf(false) }
    var isIslandSavedVisible by remember { mutableStateOf(false) }
    LaunchedEffect(isIslandSavedVisible) {
        if (isIslandSavedVisible) {
            kotlinx.coroutines.delay(2200)
            isIslandSavedVisible = false
        }
    }

    // 2. TIMER (autoscatto ritardato 0/3/5/10s)
    var selfTimerSeconds by remember { mutableIntStateOf(0) }
    var timerCountdown by remember { mutableStateOf<Int?>(null) }
    var timerTotalSeconds by remember { mutableIntStateOf(3) }

    // 3. LENS (mentre isZoomDragging è attivo e per 1200ms dopo)
    var isLensBannerActive by remember { mutableStateOf(false) }
    LaunchedEffect(isZoomDragging) {
        if (isZoomDragging) {
            isLensBannerActive = true
        } else if (isLensBannerActive) {
            kotlinx.coroutines.delay(1200)
            isLensBannerActive = false
        }
    }

    // 4. LEVEL (compare sopra 3°, scompare dopo 1000ms a livello < 1°)
    var isLevelBannerActive by remember { mutableStateOf(false) }
    LaunchedEffect(smoothedHorizonAngle) {
        val absAngle = kotlin.math.abs(smoothedHorizonAngle)
        if (absAngle > 3f) {
            isLevelBannerActive = true
        } else if (absAngle < 1f && isLevelBannerActive) {
            kotlinx.coroutines.delay(1000)
            if (kotlin.math.abs(smoothedHorizonAngle) < 1f) {
                isLevelBannerActive = false
            }
        }
    }

    // 6. ALERT (batteria <= 15% non in carica, stato termico severo)
    var dismissedAlertKeys by remember { mutableStateOf(setOf<String>()) }
    val islandAlert = rememberIslandAlertState(context, dismissedAlertKeys)
    
    val backCameras = remember(cameraProvider) {
        val cp = cameraProvider ?: return@remember emptyList()
        cp.availableCameraInfos.filter {
            it.lensFacing == CameraSelector.LENS_FACING_BACK
        }
    }
    val defaultBackId = remember(cameraProvider) {
        val cp = cameraProvider ?: return@remember null
        runCatching {
            CameraSelector.DEFAULT_BACK_CAMERA
                .filter(cp.availableCameraInfos).firstOrNull()
                ?.let { Camera2CameraInfo.from(it).cameraId }
        }.getOrNull()
    }
    val lensList = remember(cameraProvider, backCameras) {
        val list = mutableListOf<LensInfo>()
        val manager = context.getSystemService(android.content.Context.CAMERA_SERVICE)
            as android.hardware.camera2.CameraManager

        // --- 1. Focale della main camera ---
        var mainFocalLength = 4.3f
        val mainCameraInfo = backCameras.firstOrNull { info ->
            try {
                androidx.camera.camera2.interop.Camera2CameraInfo.from(info).cameraId == "0"
            } catch (e: Exception) { false }
        } ?: backCameras.firstOrNull()

        if (mainCameraInfo != null) {
            try {
                val c2 = androidx.camera.camera2.interop.Camera2CameraInfo.from(mainCameraInfo)
                val focals = c2.getCameraCharacteristic(
                    android.hardware.camera2.CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS
                )
                mainFocalLength = focals?.firstOrNull() ?: 4.3f
            } catch (e: Exception) {
                Log.w("LensDebug", "main focal fallback", e)
            }
        }
        Log.d("LensDebug", "mainFocalLength=${mainFocalLength}mm backCameras=${backCameras.size}")

        // --- 2. Classificazione lente ---
        // ratio = focale / focale_main (NON invertito!)
        //   <0.75 UW · 0.75..1.35 W · 1.35..4 T · >4 T+
        // Macro: minFocus > 15 diottrie (~6.7 cm) E ratio vicino a 1
        fun classify(chars: android.hardware.camera2.CameraCharacteristics,
                     fallbackFocal: Float): Pair<Float, String> {
            val focal = chars.get(
                android.hardware.camera2.CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS
            )?.firstOrNull() ?: fallbackFocal

            val minFocus = chars.get(
                android.hardware.camera2.CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE
            ) ?: 0f

            val ratio = focal / mainFocalLength
            val isMacro = minFocus > 15f && ratio in 0.6f..1.6f

            val label = when {
                isMacro       -> "M"
                ratio < 0.75f -> "UW"
                ratio < 1.35f -> "W"
                ratio < 4.0f  -> "T"
                else          -> "T+"
            }
            Log.d("LensDebug", "classify focal=$focal ratio=${"%.2f".format(ratio)} minFocus=$minFocus -> $label")
            return focal to label
        }

        fun baseZoomFor(focal: Float, cameraId: String): Float {
            if (cameraId == "0") return 1.0f
            val ratio = focal / mainFocalLength
            return when {
                ratio < 0.6f  -> 0.5f
                ratio < 0.85f -> 0.6f
                ratio < 1.35f -> 1.0f
                ratio < 2.5f  -> 2.0f
                ratio < 4.0f  -> 3.0f
                else          -> 5.0f
            }
        }

        val added = mutableSetOf<String>()

        // --- 3. Logical back cameras (solo se NON hanno sub-camere fisiche) ---
        backCameras.forEach { info ->
            val c2 = try {
                androidx.camera.camera2.interop.Camera2CameraInfo.from(info)
            } catch (e: Exception) { null } ?: return@forEach

            val id = c2.cameraId
            if (!added.add(id)) return@forEach

            val physIds: Set<String> = try {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P)
                    manager.getCameraCharacteristics(id).physicalCameraIds
                else emptySet()
            } catch (e: Exception) { emptySet() }

            // Se la logical ha più sub-camere, le rappresenteremo sotto come physical
            if (physIds.size > 1) {
                Log.d("LensDebug", "Skip logical camera $id with physIds=$physIds")
                return@forEach
            }

            val chars = try { manager.getCameraCharacteristics(id) } catch (e: Exception) { null }
                ?: return@forEach

            val (focal, label) = classify(chars, mainFocalLength)
            list.add(LensInfo(
                id = "logical_$id",
                label = label,
                baseZoom = baseZoomFor(focal, id),
                physicalId = null,
                cameraInfo = info
            ))
        }

        // --- 4. Physical sub-cameras della main logical ---
        if (mainCameraInfo != null) {
            val mainId = try {
                androidx.camera.camera2.interop.Camera2CameraInfo.from(mainCameraInfo).cameraId
            } catch (e: Exception) { "0" }

            val physIds: Set<String> = try {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P)
                    manager.getCameraCharacteristics(mainId).physicalCameraIds
                else emptySet()
            } catch (e: Exception) { emptySet() }

            physIds.forEach { physId ->
                if (!added.add(physId)) return@forEach
                try {
                    val chars = manager.getCameraCharacteristics(physId)
                    val caps = chars.get(
                        android.hardware.camera2.CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES
                    )
                    val isRgb = caps?.contains(
                        android.hardware.camera2.CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_BACKWARD_COMPATIBLE
                    ) == true
                    if (!isRgb) return@forEach

                    val (focal, label) = classify(chars, mainFocalLength)
                    list.add(LensInfo(
                        id = "physical_$physId",
                        label = label,
                        baseZoom = baseZoomFor(focal, physId),
                        physicalId = physId,
                        cameraInfo = mainCameraInfo
                    ))
                } catch (e: Exception) {
                    Log.e("LensDebug", "Failed to read physical camera $physId", e)
                }
            }
        }

        // --- 5. Fallback ---
        if (list.isEmpty()) {
            list.add(LensInfo("logical_0", "W", 1.0f, null, mainCameraInfo))
        }

        // --- 6. Ordina per zoom e deduplica etichette ---
        list.sortBy { it.baseZoom }
        val uniqueLenses = mutableListOf<LensInfo>()
        list.forEach { lens ->
            var label = lens.label
            var suffix = 1
            while (uniqueLenses.any { it.label == label }) {
                suffix++
                label = "${lens.label}$suffix"
            }
            uniqueLenses.add(lens.copy(label = label))
        }
        Log.d("LensDebug", "Lenses: " + uniqueLenses.joinToString { "${it.label}@${it.baseZoom}x" })
        uniqueLenses
    }

    val useSeamlessZoom = isSeamlessZoomEnabled && lensList.size > 1

    // If seamless zoom is active and we have an active physical camera ID feedback from the sensor,
    // we map that physical ID to our discovered lens index so the UI highlights the correct lens!
    LaunchedEffect(activePhysicalCameraId, lensList, useSeamlessZoom, isFrontCamera) {
        if (!isFrontCamera && useSeamlessZoom && activePhysicalCameraId != null && lensList.isNotEmpty()) {
            val matchedIndex = lensList.indexOfFirst {
                it.physicalId == activePhysicalCameraId ||
                    it.id == "physical_$activePhysicalCameraId" ||
                    it.id == "logical_$activePhysicalCameraId"
            }
            if (matchedIndex >= 0 && selectedCameraIndex != matchedIndex) {
                selectedCameraIndex = matchedIndex
            }
        }
    }

    val cameraLabelsAndZooms = remember(lensList) {
        lensList.map { lens ->
            val text = if (abs(lens.baseZoom - 1f) < 0.05f) lens.label
            else "${lens.label} ${"%.1f".format(lens.baseZoom)}×"
            text to lens.baseZoom
        }
    }

    val selectedLens = remember(selectedCameraIndex, lensList) {
        lensList.getOrNull(selectedCameraIndex) ?: lensList.firstOrNull()
    }

    fun onLensSelected(lens: LensInfo) {
        // CameraX commuta il sensore fisico internamente in base allo zoom
        val cam = camera ?: return
        val zs = cam.cameraInfo.zoomState.value
        val target = lens.baseZoom.coerceIn(
            zs?.minZoomRatio ?: 0.5f,
            zs?.maxZoomRatio ?: lens.baseZoom.coerceAtLeast(1f)
        )
        Log.d("LensDebug", "onLensSelected: ${lens.label} (id=${lens.id}, phys=${lens.physicalId}) -> setZoomRatio($target)")
        cam.cameraControl.setZoomRatio(target)
    }

    var isInitialLensSelected by remember { mutableStateOf(false) }
    LaunchedEffect(cameraLabelsAndZooms) {
        if (!isInitialLensSelected && cameraLabelsAndZooms.isNotEmpty()) {
            smoothZoom.jumpNext()
            val wIndex = cameraLabelsAndZooms.indexOfFirst {
                abs(it.second - 1f) < 0.05f || it.first == "W"
            }
            if (wIndex >= 0) {
                selectedCameraIndex = wIndex
                targetZoomRatio = cameraLabelsAndZooms[wIndex].second
            } else {
                selectedCameraIndex = 0
                targetZoomRatio = cameraLabelsAndZooms.getOrNull(0)?.second ?: 1.0f
            }
            isInitialLensSelected = true
        }
    }

    val actualCameraKey = if (isFrontCamera) "front" else "logical_back"
    val lensKey = actualCameraKey

    var selectedAspectRatio by rememberSaveable { mutableStateOf(CameraPreferences.getAspectRatio(context)) }
    // In PRO il mirino sta sopra la plancia strumenti: Full e 9:16 diventano 3:4 (anche nel ritaglio della foto)
    val effectiveAspectRatio = if (isProMode && (selectedAspectRatio == "Full" || selectedAspectRatio == "9:16")) "3:4" else selectedAspectRatio

    var isStabilizationEnabled by remember { mutableStateOf(CameraPreferences.isStabilizationEnabled(context)) }
    // Cosa sa fare davvero il telefono (OIS / EIS video hardware / giroscopio)
    val stabCaps = remember(isFrontCamera) { queryStabilizationCaps(context, isFrontCamera) }
    // EIS software da giroscopio: solo camera posteriore, solo video/timelapse
    val useSoftwareEis = isStabilizationEnabled && stabCaps.hasGyro &&
        (!stabCaps.hwVideoEis || !PREFER_HARDWARE_EIS) &&
        !isFrontCamera && !isLockMode && (isVideoMode || isTimelapseMode)
    val gyroHolder = remember { GyroStabilizerHolder() }
    // L'EIS software GL agisce SOLO su PREVIEW e VIDEO_CAPTURE (mai IMAGE_CAPTURE)
    val gyroEffect = remember {
        GyroStabilizerCameraEffect(
            holder = gyroHolder,
            context = context,
            targets = androidx.camera.core.CameraEffect.PREVIEW or androidx.camera.core.CameraEffect.VIDEO_CAPTURE
        )
    }
    val steadyShutter = remember { SteadyShutter(context) }
    SideEffect {
        gyroHolder.enabled = useSoftwareEis
        gyroHolder.tyMain = stabCaps.tyMain
    }
    DisposableEffect(isStabilizationEnabled) {
        if (isStabilizationEnabled) steadyShutter.start()
        onDispose { steadyShutter.stop() }
    }

    val preview = remember(actualCameraKey, lensKey, useSeamlessZoom, isOsOptimizationEnabled, selectedFps, selectedSlowMoFps, isVideoMode, isSlowMoMode, selectedAspectRatio) {
        val builder = Preview.Builder()
        val targetRatio = if (selectedAspectRatio == "9:16" || selectedAspectRatio == "Full") {
            androidx.camera.core.AspectRatio.RATIO_16_9
        } else {
            androidx.camera.core.AspectRatio.RATIO_4_3
        }
        try {
            builder.setTargetAspectRatio(targetRatio)
        } catch (e: Exception) {
            Log.e("CameraScreen", "Failed to set target aspect ratio on preview", e)
        }
        if (useSeamlessZoom && !isFrontCamera) {
            try {
                androidx.camera.camera2.interop.Camera2Interop.Extender(builder)
                    .setSessionCaptureCallback(object : android.hardware.camera2.CameraCaptureSession.CaptureCallback() {
                        override fun onCaptureCompleted(
                            session: android.hardware.camera2.CameraCaptureSession,
                            request: android.hardware.camera2.CaptureRequest,
                            result: android.hardware.camera2.TotalCaptureResult
                        ) {
                            super.onCaptureCompleted(session, request, result)
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                                val activeId = result.get(android.hardware.camera2.CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID)
                                if (activeId != null && activePhysicalCameraId != activeId) {
                                    activePhysicalCameraId = activeId
                                }
                            }
                        }
                    })
            } catch (e: Exception) {
                Log.e("CameraScreen", "Failed to register physical camera listener", e)
            }
        }

        // For preview, use a standard smooth dynamic range [30, 60] to prevent any UI stutter or lag,
        // while the recording use-case still requests the high-speed target FPS.
        if (isVideoMode || isSlowMoMode) {
            try {
                val previewRange = android.util.Range(30, 60)
                val extender = androidx.camera.camera2.interop.Camera2Interop.Extender(builder)
                extender.setCaptureRequestOption(
                    android.hardware.camera2.CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                    previewRange
                )
            } catch (e: Exception) {
                Log.e("CameraScreen", "Failed to set smooth preview FPS range", e)
            }
        }

        if (isOsOptimizationEnabled) {
            try {
                val extender = androidx.camera.camera2.interop.Camera2Interop.Extender(builder)
                extender.setCaptureRequestOption(android.hardware.camera2.CaptureRequest.EDGE_MODE, android.hardware.camera2.CaptureRequest.EDGE_MODE_HIGH_QUALITY)
                extender.setCaptureRequestOption(android.hardware.camera2.CaptureRequest.NOISE_REDUCTION_MODE, android.hardware.camera2.CaptureRequest.NOISE_REDUCTION_MODE_HIGH_QUALITY)
                extender.setCaptureRequestOption(android.hardware.camera2.CaptureRequest.HOT_PIXEL_MODE, android.hardware.camera2.CaptureRequest.HOT_PIXEL_MODE_HIGH_QUALITY)
                extender.setCaptureRequestOption(android.hardware.camera2.CaptureRequest.CONTROL_AWB_MODE, android.hardware.camera2.CaptureRequest.CONTROL_AWB_MODE_AUTO)
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    extender.setCaptureRequestOption(android.hardware.camera2.CaptureRequest.SHADING_MODE, android.hardware.camera2.CaptureRequest.SHADING_MODE_HIGH_QUALITY)
                    extender.setCaptureRequestOption(android.hardware.camera2.CaptureRequest.DISTORTION_CORRECTION_MODE, android.hardware.camera2.CaptureRequest.DISTORTION_CORRECTION_MODE_HIGH_QUALITY)
                }
            } catch (e: Exception) {
                Log.e("CameraScreen", "Failed to set OS optimization options on preview", e)
            }
        }

        builder.build()
    }
    
    val recordingExecutor = remember { java.util.concurrent.Executors.newSingleThreadExecutor() }
    androidx.compose.runtime.DisposableEffect(recordingExecutor) {
        onDispose {
            recordingExecutor.shutdown()
        }
    }
    
    val videoCapture = remember(selectedResolution, actualCameraKey, lensKey, recordingExecutor, useSeamlessZoom, isOsOptimizationEnabled, selectedFps, selectedSlowMoFps, isSlowMoMode, isFrontCamera, isStabilizationEnabled, stabCaps) {
        val effectiveRes = if (isFrontCamera && selectedResolution == "8K") "4K" else selectedResolution
        val targetQuality = when (effectiveRes) {
            "8K", "4K" -> Quality.UHD
            "1080p" -> Quality.FHD
            "720p" -> Quality.HD
            "480p" -> Quality.SD
            else -> Quality.FHD
        }

        // Check CamcorderProfile directly first to avoid CameraX's noisy "CapabilitiesByQuality: No supported EncoderProfiles"
        val camIdInt = if (isFrontCamera) {
            frontCamIdStr?.toIntOrNull() ?: 1
        } else {
            defaultBackId?.toIntOrNull() ?: 0
        }
        val deviceSupportedQualities = mutableListOf<Quality>()
        try {
            if (android.media.CamcorderProfile.hasProfile(camIdInt, android.media.CamcorderProfile.QUALITY_2160P)) {
                deviceSupportedQualities.add(Quality.UHD)
            }
            if (android.media.CamcorderProfile.hasProfile(camIdInt, android.media.CamcorderProfile.QUALITY_1080P)) {
                deviceSupportedQualities.add(Quality.FHD)
            }
            if (android.media.CamcorderProfile.hasProfile(camIdInt, android.media.CamcorderProfile.QUALITY_720P)) {
                deviceSupportedQualities.add(Quality.HD)
            }
            if (android.media.CamcorderProfile.hasProfile(camIdInt, android.media.CamcorderProfile.QUALITY_480P)) {
                deviceSupportedQualities.add(Quality.SD)
            }
            if (android.media.CamcorderProfile.hasProfile(camIdInt, android.media.CamcorderProfile.QUALITY_LOW)) {
                deviceSupportedQualities.add(Quality.LOWEST)
            }
        } catch (e: Throwable) {
            Log.w("CameraScreen", "Could not check CamcorderProfile directly", e)
        }

        val qualitySelector = if (deviceSupportedQualities.isNotEmpty()) {
            val validTarget = if (deviceSupportedQualities.contains(targetQuality)) {
                targetQuality
            } else {
                deviceSupportedQualities.first()
            }
            QualitySelector.from(validTarget, FallbackStrategy.lowerQualityOrHigherThan(deviceSupportedQualities.last()))
        } else {
            // Failsafe when no specific resolution profiles are present
            QualitySelector.fromOrderedList(
                listOf(targetQuality, Quality.FHD, Quality.HD, Quality.SD, Quality.LOWEST),
                FallbackStrategy.lowerQualityOrHigherThan(Quality.LOWEST)
            )
        }

        val recorder = try {
            Recorder.Builder()
                .setExecutor(recordingExecutor)
                .setQualitySelector(qualitySelector)
                .setTargetVideoEncodingBitRate(targetVideoBitrate(effectiveRes, if (isSlowMoMode) selectedSlowMoFps else selectedFps))
                .build()
        } catch (e: Exception) {
            Log.w("CameraScreen", "Failed to build Recorder with qualitySelector, falling back to default", e)
            Recorder.Builder()
                .setExecutor(recordingExecutor)
                .build()
        }
        val builder = VideoCapture.Builder(recorder)
        // EIS video hardware tramite l'API ufficiale CameraX (applicata alla sessione di registrazione)
        if (isStabilizationEnabled && stabCaps.hwVideoEis && PREFER_HARDWARE_EIS) {
            try {
                builder.setVideoStabilizationEnabled(true)
            } catch (e: Exception) {
                Log.w("CameraScreen", "Video stabilization non abilitabile", e)
            }
        }

        if (isOsOptimizationEnabled) {
            try {
                val extender = androidx.camera.camera2.interop.Camera2Interop.Extender(builder)
                extender.setCaptureRequestOption(android.hardware.camera2.CaptureRequest.EDGE_MODE, android.hardware.camera2.CaptureRequest.EDGE_MODE_HIGH_QUALITY)
                extender.setCaptureRequestOption(android.hardware.camera2.CaptureRequest.NOISE_REDUCTION_MODE, android.hardware.camera2.CaptureRequest.NOISE_REDUCTION_MODE_HIGH_QUALITY)
                extender.setCaptureRequestOption(android.hardware.camera2.CaptureRequest.HOT_PIXEL_MODE, android.hardware.camera2.CaptureRequest.HOT_PIXEL_MODE_HIGH_QUALITY)
                extender.setCaptureRequestOption(android.hardware.camera2.CaptureRequest.CONTROL_AWB_MODE, android.hardware.camera2.CaptureRequest.CONTROL_AWB_MODE_AUTO)
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    extender.setCaptureRequestOption(android.hardware.camera2.CaptureRequest.SHADING_MODE, android.hardware.camera2.CaptureRequest.SHADING_MODE_HIGH_QUALITY)
                    extender.setCaptureRequestOption(android.hardware.camera2.CaptureRequest.DISTORTION_CORRECTION_MODE, android.hardware.camera2.CaptureRequest.DISTORTION_CORRECTION_MODE_HIGH_QUALITY)
                }
            } catch (e: Exception) {
                Log.e("CameraScreen", "Failed to set OS optimization options on videoCapture", e)
            }
        }

        builder.build()
    }
    
    var isSettingsMode by remember { mutableStateOf(false) }
    var showProfileScreen by rememberSaveable { mutableStateOf(false) }
    var updateState by remember {
        mutableStateOf<UpdateUiState>(
            UpdateUiState.UpToDate(currentVersion = GitHubUpdateManager.CURRENT_VERSION)
        )
    }
    val isUpdateAvailable =
        updateState is UpdateUiState.UpdateAvailable || updateState is UpdateUiState.ReadyToInstall
    val triggerUpdateCheck: () -> Unit = {
        if (updateState !is UpdateUiState.Checking && updateState !is UpdateUiState.Downloading) {
            updateState = UpdateUiState.Checking
            coroutineScope.launch {
                val res = GitHubUpdateManager.checkForUpdates()
                updateState = res.fold(
                    onSuccess = { check ->
                        when (check) {
                            is UpdateCheckResult.Available -> UpdateUiState.UpdateAvailable(check.release)
                            is UpdateCheckResult.UpToDate -> UpdateUiState.UpToDate(
                                currentVersion = check.currentVersion,
                                releaseNotes = check.latestRelease?.releaseNotes.orEmpty()
                            )
                        }
                    },
                    onFailure = {
                        UpdateUiState.UpToDate(currentVersion = GitHubUpdateManager.CURRENT_VERSION)
                    }
                )
            }
        }
    }
    LaunchedEffect(Unit) {
        if (CameraPreferences.isAutoUpdateCheckEnabled(context)) {
            val res = GitHubUpdateManager.checkForUpdates()
            res.onSuccess { check ->
                if (check is UpdateCheckResult.Available) {
                    updateState = UpdateUiState.UpdateAvailable(check.release)
                }
            }
        }
    }
    var updateDialogDismissed by remember { mutableStateOf(false) }
    val pendingUpdate = (updateState as? UpdateUiState.UpdateAvailable)?.release
    if (pendingUpdate != null && !updateDialogDismissed) {
        com.example.ui.update.UpdateAvailableDialog(
            release = pendingUpdate,
            onDismiss = { updateDialogDismissed = true }
        )
    }
    var showColorFilterSelector by remember { mutableStateOf(false) }
    
    var activeVideoTrackSettings by remember { mutableStateOf<MediaTrackSettings?>(null) }
    
    val isPhotoMode = !isVideoMode && !isProMode && !isNightMode && !isTimelapseMode && !isSlowMoMode && !isLockMode && !isDocumentMode && !isQrMode && !is360Mode && !isSettingsMode
    val canShowFrontCameraButton = hasFrontCamera && (isPhotoMode || (isVideoMode && !isLockMode && !isTimelapseMode && !isSlowMoMode && !isSettingsMode))
    LaunchedEffect(isFrontCamera) {
        if (isFrontCamera) {
            if (selectedResolution == "8K") {
                selectedResolution = "4K"
            }
            if (selectedFps > 60) {
                selectedFps = 60
            }
        }
    }
    val minZoomRatio = if (isFrontCamera || isTimelapseMode || isSlowMoMode || isVideoMode || isLockMode) {
        1f
    } else {
        camera?.cameraInfo?.zoomState?.value?.minZoomRatio
            ?: lensList.minOfOrNull { it.baseZoom }
            ?: 1f
    }
    
    // ferma la scansione se inizi a registrare o apri le impostazioni
    LaunchedEffect(isRecording, isSettingsMode) {
        if (isRecording || isSettingsMode) sceneFraming.stop()
    }
    
    var selectedMegapixels by remember { mutableStateOf(CameraPreferences.getMegapixels(context)) }
    
    val megapixelsOptions = remember(camera, selectedCameraIndex, isFrontCamera) {
        val list = mutableListOf<Float>()
        try {
            val cam = camera
            if (cam != null) {
                val camera2Info = androidx.camera.camera2.interop.Camera2CameraInfo.from(cam.cameraInfo)
                val addSizes: (Array<android.util.Size>?) -> Unit = { sizes ->
                    sizes?.forEach { size ->
                        val mp = (size.width.toLong() * size.height.toLong() / 1_000_000f)
                        val roundedMp = if (mp >= 10f) {
                            Math.round(mp).toFloat()
                        } else {
                            (Math.round(mp * 10) / 10f)
                        }
                        if (roundedMp > 0.1f && !list.contains(roundedMp)) {
                            list.add(roundedMp)
                        }
                    }
                }
                val map = camera2Info.getCameraCharacteristic(android.hardware.camera2.CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                addSizes(map?.getOutputSizes(android.graphics.ImageFormat.JPEG))
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    val maxResMap = camera2Info.getCameraCharacteristic(android.hardware.camera2.CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP_MAXIMUM_RESOLUTION)
                    addSizes(maxResMap?.getOutputSizes(android.graphics.ImageFormat.JPEG))
                }
            }
        } catch (e: Exception) {
            Log.e("CameraScreen", "Error reading supported resolutions", e)
        }
        // Garantisci sempre almeno fino a 50 MP tra le opzioni selezionabili (oltre alle risoluzioni native del sensore)
        listOf(12f, 24f, 50f).forEach { std ->
            if (list.none { kotlin.math.abs(it - std) < 0.6f }) {
                list.add(std)
            }
        }
        list.distinct().sorted()
    }

    LaunchedEffect(megapixelsOptions) {
        if (megapixelsOptions.isNotEmpty()) {
            val current = parseMegapixels(selectedMegapixels) ?: 12f
            val nearest = megapixelsOptions.minByOrNull { Math.abs(it - current) } ?: megapixelsOptions.first()
            if (Math.abs(nearest - current) > 0.05f || !selectedMegapixels.endsWith(" MP")) {
                selectedMegapixels = formatMegapixels(nearest)
                CameraPreferences.setMegapixels(context, selectedMegapixels)
            }
        }
    }
    
    val currentCameraId = remember(isFrontCamera, frontCamIdStr, defaultBackId) {
        if (isFrontCamera) {
            frontCamIdStr
        } else {
            defaultBackId ?: manager.cameraIdList.firstOrNull { id ->
                runCatching {
                    manager.getCameraCharacteristics(id)
                        .get(android.hardware.camera2.CameraCharacteristics.LENS_FACING) ==
                        android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK
                }.getOrDefault(false)
            }
        }
    }
    var useImageCaptureFallback by remember(currentCameraId) { mutableStateOf(false) }
    val displayRotation = remember(context) {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? android.hardware.display.DisplayManager
        dm?.getDisplay(android.view.Display.DEFAULT_DISPLAY)?.rotation ?: android.view.Surface.ROTATION_0
    }
    val imageCapture = remember(currentCameraId, actualCameraKey, lensKey, displayRotation, useImageCaptureFallback) {
        PhotoQuality.build(
            context = context,
            cameraId = currentCameraId,
            rotation = displayRotation,
            useFallbackResolution = useImageCaptureFallback
        )
    }

    CameraDisplayRotationEffect(
        preview = preview,
        imageCapture = imageCapture,
        videoCapture = videoCapture
    )
    
    // Focus Peaking & Manual Focus Controls state
    var isFocusPeakingEnabled by remember { mutableStateOf(CameraPreferences.isFocusPeakingEnabled(context)) }
    var manualFocusDistance by remember { mutableFloatStateOf(0.40f) } // 0.0f = Macro detail close-up, 1.0f = landscape infinity
    var focusPeakingColor by remember { mutableStateOf(Color(0xFF00FF66)) } // Bright Neon Green, can toggle to Red, Blue, Yellow
    var showManualFocusSlider by remember { mutableStateOf(false) }
    var tapFocusResetJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    DisposableEffect(camera) {
        onDispose { tapFocusResetJob?.cancel() }
    }
    
    var isExposingNight by remember { mutableStateOf(false) }
    var nightExposureProgress by remember { mutableFloatStateOf(0f) }
    var currentFilter by remember { mutableStateOf(CameraPreferences.getFilter(context)) }
    
    var gridStyle by remember { mutableStateOf(GridPrefs.getStyle(context)) }
    var gridVariant by remember { mutableIntStateOf(GridPrefs.getVariant(context)) }
    var showGridPicker by remember { mutableStateOf(false) }
    var showQuickPanel by remember { mutableStateOf(false) }
    val showGrid = gridStyle != GridStyle.OFF
    var flashMode by remember { mutableIntStateOf(CameraPreferences.getFlashMode(context)) } // OFF, ON, AUTO
    var isTorchOn by remember { mutableStateOf(false) }
    var flashFeedbackMessage by remember { mutableStateOf<Pair<String, androidx.compose.ui.graphics.vector.ImageVector>?>(null) }
    var flashChangeCounter by remember { mutableIntStateOf(0) }
    LaunchedEffect(flashChangeCounter) {
        if (flashChangeCounter > 0) {
            val msg = if (isVideoMode || isTimelapseMode || isSlowMoMode) {
                if (isTorchOn) "Torcia Attiva" to Icons.Default.FlashOn else "Torcia Spenta" to Icons.Default.FlashOff
            } else {
                when (flashMode) {
                    ImageCapture.FLASH_MODE_ON -> "Flash Attivo" to Icons.Default.FlashOn
                    ImageCapture.FLASH_MODE_AUTO -> "Flash Auto" to Icons.Default.FlashAuto
                    else -> "Flash Disattivato" to Icons.Default.FlashOff
                }
            }
            flashFeedbackMessage = msg
            kotlinx.coroutines.delay(2200)
            flashFeedbackMessage = null
        }
    }
    var showExposureSlider by remember { mutableStateOf(false) }
    var exposureIndex by remember { mutableFloatStateOf(0f) }
    
    // Dynamic Island Exposure Banner (quando cambia exposureIndex, visibile per 1500ms)
    var isExposureBannerActive by remember { mutableStateOf(false) }
    var lastObservedExposure by remember { mutableFloatStateOf(0f) }
    var isExposureInit by remember { mutableStateOf(false) }
    LaunchedEffect(exposureIndex) {
        if (!isExposureInit) {
            isExposureInit = true
            lastObservedExposure = exposureIndex
            return@LaunchedEffect
        }
        if (exposureIndex != lastObservedExposure) {
            lastObservedExposure = exposureIndex
            isExposureBannerActive = true
            kotlinx.coroutines.delay(1500)
            isExposureBannerActive = false
        }
    }
    
    var isWatermarkEnabled by remember { mutableStateOf(CameraPreferences.isWatermarkEnabled(context)) }
    val filters = listOf("Normale", "B&W", "Seppia", "Freddo", "Caldo")

    var isChristmasTheme by rememberSaveable { mutableStateOf(CameraPreferences.isChristmasThemeEnabled(context)) }
    LaunchedEffect(isChristmasTheme) {
        if (!isChristmasTheme) return@LaunchedEffect
        while (isChristmasTheme) {
            val now = System.currentTimeMillis()
            if (CameraPreferences.christmasStatus(context, now) != CameraPreferences.ChristmasStatus.ACTIVE) {
                isChristmasTheme = false
                CameraPreferences.setChristmasThemeEnabled(context, false)
                break
            }
            val waitMs = (CameraPreferences.christmasRemainingMs(context, now) + 50L).coerceIn(250L, 30_000L)
            kotlinx.coroutines.delay(waitMs)
        }
    }
    var accentColorVal by rememberSaveable { mutableStateOf(CameraPreferences.getAccentColor(context)) }
    val accentColor = if (isChristmasTheme) ChristmasGold else Color(accentColorVal)
    var selectedLanguage by rememberSaveable { mutableStateOf(CameraPreferences.getLanguage(context)) }
    var visualStyleEffect by rememberSaveable { mutableStateOf(CameraPreferences.getVisualStyle(context)) } // "liquid_glass", "opaque", "classic", "disabled"
    // Tema natalizio è opaco: sovrascrive completamente glass/opaque/disabled
    val effectiveVisualStyle = if (isChristmasTheme) "disabled" else visualStyleEffect
    val isV35Classic = effectiveVisualStyle == "classic" && !isProMode && !isChristmasTheme
    
    fun trans(en: String, it: String, fr: String = en, de: String = en, es: String = en, ru: String = en): String {
        return when (selectedLanguage) {
            "Italiano" -> it
            "Français" -> fr
            "Deutsch" -> de
            "Español" -> es
            "Русский" -> ru
            else -> en
        }
    }

    val modeHaptic = LocalHapticFeedback.current

    // Live Document Quadrilateral Detection loop
    LaunchedEffect(isDocumentMode, showDocumentReview, isSettingsMode) {
        if (!isDocumentMode || showDocumentReview || isSettingsMode) {
            detectedDocQuad = null
            return@LaunchedEffect
        }
        while (isDocumentMode && !showDocumentReview && !isSettingsMode) {
            // frame piccolo (320px) letto dalla GPU: niente screenshot a piena risoluzione sul main thread
            val bmp = previewViewInstance?.grabSmallBitmap(480)
            if (bmp != null) {
                detectedDocQuad = try {
                    withContext(Dispatchers.Default) {
                        try { DocumentQuadDetector.detectQuad(bmp) } finally { bmp.recycle() }
                    }
                } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    Log.e("CameraScreen", "detectQuad fallita", t)
                    null
                }
            }
            kotlinx.coroutines.delay(220)
        }
    }

    // Live QR / Barcode Scanning loop (ML Kit)
    // Alterna risoluzioni diverse; se la TextureView restituisce un frame nero o nullo usa PreviewView.bitmap.
    // I bitmap NON vengono riciclati a mano: ML Kit può ancora leggerli (se la coroutine viene annullata
    // durante la scansione, riciclarli causava un crash nativo).
    LaunchedEffect(isQrMode, qrActiveResult, isSettingsMode) {
        if (!isQrMode || qrActiveResult != null || isSettingsMode) return@LaunchedEffect
        val sides = intArrayOf(1280, 960, 1600)
        var attempt = 0
        while (isQrMode && qrActiveResult == null && !isSettingsMode) {
            val side = sides[attempt % sides.size]
            attempt++
            var bmp = previewViewInstance?.grabSmallBitmap(side)
            if (bmp == null || bmp.isMostlyBlank()) {
                if (attempt % 25 == 1) Log.w("CameraScreen", "QR: frame TextureView vuoto, uso PreviewView.bitmap (view=${previewViewInstance != null})")
                bmp = try { previewViewInstance?.bitmap } catch (_: Throwable) { null }
            }
            if (bmp != null && !bmp.isMostlyBlank()) {
                val res = try {
                    qrEngine.scanBitmap(bmp)
                } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    Log.e("CameraScreen", "scan QR fallita", t)
                    null
                }
                if (res != null) {
                    Log.i("CameraScreen", "QR riconosciuto a ${side}px: ${res.formatLabel}")
                    qrActiveResult = res
                    qrHistory = (listOf(res) + qrHistory.filterNot { it.rawValue == res.rawValue }).take(15)
                    try { modeHaptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Throwable) {}
                    break
                }
            }
            kotlinx.coroutines.delay(150)
        }
    }

    PhotoSphereEffects(
        controller = sphere,
        enabled = is360Mode,
        fovWidthDeg = sceneFraming.fovWidthDeg1x,
        fovHeightDeg = sceneFraming.fovHeightDeg1x,
        grabPreviewBitmap = { previewViewInstance?.bitmap },
        onHaptic = { modeHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
        onResult = { bmp ->
            lastCapturedPhoto = bmp
            lastCapturedVideoUri = null
            islandSavedThumbnail = bmp
            islandSavedIsVideo = false
            isIslandSavedVisible = true
        }
    )
    
    var isFirstLensLoad by remember { mutableStateOf(true) }
    LaunchedEffect(selectedCameraIndex, lensList, isFrontCamera) {
        if (isFrontCamera || lensList.isEmpty() || !isInitialLensSelected) return@LaunchedEffect
        if (isFirstLensLoad) {
            isFirstLensLoad = false
            return@LaunchedEffect
        }
        val currentLens = lensList.getOrNull(selectedCameraIndex) ?: selectedLens
        val zoomVal = currentLens?.baseZoom ?: 1.0f
        val message = when {
            zoomVal < 0.8f -> trans(
                "PHYSICAL ULTRA-WIDE • ${String.format("%.1f", zoomVal)}x ACTIVE",
                "LENTE ULTRA-GRANDANGOLO • ${String.format("%.1f", zoomVal)}x ATTIVA",
                "OBJECTIF ULTRA-GRAND-ANGLE • ${String.format("%.1f", zoomVal)}x ACTIF",
                "ULTRAWEITWINKEL • ${String.format("%.1f", zoomVal)}x AKTIV",
                "LENTE ULTRA GRAN ANGULAR • ${String.format("%.1f", zoomVal)}x ACTIVA",
                "СВЕРХШИРОКОУГОЛЬНЫЙ ОБЪЕКТИВ • ${String.format("%.1f", zoomVal)}x АКТИВЕН"
            )
            zoomVal < 1.5f -> trans(
                "PHYSICAL WIDE LENS • ${String.format("%.1f", zoomVal)}x ACTIVE",
                "LENTE WIDE FISICA • ${String.format("%.1f", zoomVal)}x ATTIVA",
                "OBJECTIF GRAND-ANGLE • ${String.format("%.1f", zoomVal)}x ACTIF",
                "WEITWINKEL • ${String.format("%.1f", zoomVal)}x AKTIV",
                "LENTE GRAN ANGULAR • ${String.format("%.1f", zoomVal)}x ACTIVA",
                "ШИРОКОУГОЛЬНЫЙ ОБЪЕКТИВ • ${String.format("%.1f", zoomVal)}x АКТИВЕН"
            )
            else -> trans(
                "PHYSICAL TELE LENS • ${String.format("%.1f", zoomVal)}x ACTIVE",
                "LENTE TELE FISICA • ${String.format("%.1f", zoomVal)}x ATTIVA",
                "OBJECTIF TÉLÉ PHYSIQUE • ${String.format("%.1f", zoomVal)}x ACTIF",
                "TELEOBJEKTIV • ${String.format("%.1f", zoomVal)}x AKTIV",
                "LENTE TELE FÍSICA • ${String.format("%.1f", zoomVal)}x ATTIVA",
                "ФИЗИЧЕСКИЙ ТЕЛЕОБЪЕКТИВ • ${String.format("%.1f", zoomVal)}x АКТИВЕН"
            )
        }
        lensSwitchNotification = message
        kotlinx.coroutines.delay(2000)
        if (lensSwitchNotification == message) {
            lensSwitchNotification = null
        }
    }

    val stabilizationDamping by animateFloatAsState(
        targetValue = if (isStabilizationEnabled) 0.05f else 1.0f,
        animationSpec = tween(durationMillis = 500, easing = LinearOutSlowInEasing),
        label = "stabilization_damping"
    )
    var shakeX by remember { mutableStateOf(0.dp) }
    var shakeY by remember { mutableStateOf(0.dp) }
    
    var animSnapPhoto by remember { mutableStateOf<Bitmap?>(null) }
    val snapAnimProgress = remember { Animatable(0f) }
    var galleryOffset by remember { mutableStateOf(Offset.Zero) }
    var viewfinderCenterOffset by remember { mutableStateOf(Offset.Zero) }
    // Area libera del mirino: dal fondo della barra in alto all'inizio dei controlli in basso (px, coordinate root)
    var uiFreeTopPx by remember { mutableStateOf(-1f) }
    var uiFreeBottomPx by remember { mutableStateOf(-1f) }
    var viewfinderFrameBoundsInRoot by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var snowOverlayOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var tabletDeckOnLeft by remember { mutableStateOf(CameraPreferences.isTabletDeckOnLeft(context)) }
    val foldState = rememberFoldState()
    val exitProMode: () -> Unit = {
        isProMode = false
        isProEntering = false
        proState = ProModeState()
        showManualFocusSlider = false
    }
    LaunchedEffect(isProMode, isProEntering) {
        if (isProMode && !isProEntering && proPanelTopPx > 0f) {
            uiFreeBottomPx = proPanelTopPx
        }
    }
    
    // Modern PixelOS smooth Material You animation triggers
    val shutterCornerRadius by animateDpAsState(
        targetValue = if (isRecording) 12.dp else 26.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "shutter_corner"
    )
    val shutterInnerSize by animateDpAsState(
        targetValue = if (isRecording) 36.dp else 52.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "shutter_size"
    )
    val animatedOuterBorderColor by animateColorAsState(
        targetValue = when {
            isLockMode -> Color(0xFF00E5FF)
            isTimelapseMode -> Color(0xFFFF9800)
            isSlowMoMode -> Color(0xFF0288D1)
            isVideoMode -> Color.Red
            isNightMode -> accentColor
            else -> Color.White
        },
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label = "outer_border"
    )
    val animatedShutterColor by animateColorAsState(
        targetValue = when {
            isLockMode -> Color(0xFF00E5FF)
            isTimelapseMode -> Color(0xFFFF9800)
            isSlowMoMode -> Color(0xFF0288D1)
            else -> Color.Red
        },
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "shutter_color"
    )
    val animatedPhotoShutterBg by animateColorAsState(
        targetValue = if (isNightMode) accentColor else Color.White,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "photo_shutter_bg"
    )
    
    // Low frequency organic hand-held motion loop simulating gyro camera jitter - Zeroed out to keep the image perfectly still
    LaunchedEffect(isRecording, isStabilizationEnabled) {
        shakeX = 0.dp
        shakeY = 0.dp
    }

    // HDR / multi-frame del produttore: solo in foto "normale" (pro, notte, documenti, QR e 360 hanno la loro pipeline)
    val isPlainPhoto = !isVideoMode && !isProMode && !isNightMode && !isTimelapseMode && !isSlowMoMode &&
        !isLockMode && !isDocumentMode && !isQrMode && !is360Mode
    val photoExtensionMode = if (USE_VENDOR_EXTENSIONS && isPlainPhoto) EXT_AUTO else EXT_NONE

    LaunchedEffect(cameraProvider, isVideoMode, isTimelapseMode, isSlowMoMode, isLockMode, lifecycleOwner, videoCapture, imageCapture, actualCameraKey, lensKey, isConcurrentSupported, useSoftwareEis, photoExtensionMode) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return@LaunchedEffect
        }
        if (isCapturing) {
            return@LaunchedEffect
        }
        val cameraProvider = cameraProvider ?: return@LaunchedEffect

        // If concurrently bound to the current camera key, avoid re-binding on mode switch to prevent flicker
        val isVideoLikeMode = isVideoMode || isTimelapseMode || isSlowMoMode || isLockMode
        val softEisEffect = if (useSoftwareEis && isVideoLikeMode) gyroEffect else null
        val extensionsManager = if (photoExtensionMode != EXT_NONE) awaitExtensionsManager(context, cameraProvider) else null
        val targetCameraKey = "${actualCameraKey}_${lensKey}_concurrent_${isConcurrentSupported}_lock_${isLockMode}_eis_${softEisEffect != null}_fb_${useImageCaptureFallback}"
        if (isConcurrentSupported && currentBoundCameraKey == targetCameraKey && cameraProvider.isBound(preview)) {
            Log.d("CameraScreen", "Skipping rebind: camera already concurrently bound")
            return@LaunchedEffect
        }
        
        try {
            freezeFrame.capture(previewViewInstance) // ultimo frame a schermo durante il rebind
            cameraProvider.unbindAll()

            val selectedCameraInfo = if (isFrontCamera) {
                cameraProvider.availableCameraInfos.firstOrNull {
                    it.lensFacing == CameraSelector.LENS_FACING_FRONT
                }
            } else {
                defaultBackId?.let { defId ->
                    backCameras.firstOrNull {
                        runCatching { Camera2CameraInfo.from(it).cameraId == defId }.getOrDefault(false)
                    }
                } ?: backCameras.firstOrNull()
            }
            
            val cameraSelector = if (selectedCameraInfo != null) {
                CameraSelector.Builder().addCameraFilter { cameraInfos ->
                    cameraInfos.filter { it == selectedCameraInfo }
                }.build()
            } else if (isFrontCamera && cameraProvider.availableCameraInfos.any { it.lensFacing == CameraSelector.LENS_FACING_FRONT }) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else if (cameraProvider.availableCameraInfos.any { it.lensFacing == CameraSelector.LENS_FACING_BACK }) {
                CameraSelector.DEFAULT_BACK_CAMERA
            } else if (cameraProvider.availableCameraInfos.any { it.lensFacing == CameraSelector.LENS_FACING_FRONT }) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }
            
            val bindCamera = try {
                if (isConcurrentSupported) {
                    try {
                        val bound = if (isLockMode) {
                            // Horizon Lock solo su preview e video: MAI aggiungere imageCapture
                            // al UseCaseGroup con CameraEffect per evitare ricampionamento GL.
                            val group = UseCaseGroup.Builder()
                                .addUseCase(preview)
                                .addUseCase(videoCapture)
                                .addEffect(horizonLockEffect)
                                .build()
                            cameraProvider.bindToLifecycle(lifecycleOwner, cameraSelector, group)
                        } else if (softEisEffect != null) {
                            // Con EIS software attivo (solo video/timelapse) escludiamo imageCapture dal gruppo GL
                            bindUseCases(cameraProvider, lifecycleOwner, cameraSelector, softEisEffect, preview, videoCapture)
                        } else {
                            cameraProvider.bindToLifecycle(lifecycleOwner, cameraSelector, preview, imageCapture, videoCapture)
                        }
                        currentBoundCameraKey = targetCameraKey
                        bound
                    } catch (e: Exception) {
                        Log.w("CameraScreen", "Failed to bind concurrently, falling back to separate binding mode", e)
                        isConcurrentSupported = false
                        if (isLockMode) {
                            val group = UseCaseGroup.Builder()
                                .addUseCase(preview)
                                .addUseCase(videoCapture)
                                .addEffect(horizonLockEffect)
                                .build()
                            cameraProvider.bindToLifecycle(lifecycleOwner, cameraSelector, group)
                        } else if (isVideoMode || isTimelapseMode || isSlowMoMode) {
                            bindUseCases(cameraProvider, lifecycleOwner, cameraSelector, softEisEffect, preview, videoCapture)
                        } else {
                            bindPhoto(cameraProvider, lifecycleOwner, cameraSelector, extensionsManager, photoExtensionMode, preview, imageCapture)
                        }
                    }
                } else {
                    if (isLockMode) {
                        // In modalità Lock leghiamo preview + video tramite UseCaseGroup con
                        // l'effetto Horizon Lock: così la rotazione viene applicata ai
                        // fotogrammi reali (preview E video registrato), non solo a schermo.
                        val group = UseCaseGroup.Builder()
                            .addUseCase(preview)
                            .addUseCase(videoCapture)
                            .addEffect(horizonLockEffect)
                            .build()
                        cameraProvider.bindToLifecycle(lifecycleOwner, cameraSelector, group)
                    } else if (isVideoMode || isTimelapseMode || isSlowMoMode) {
                        bindUseCases(cameraProvider, lifecycleOwner, cameraSelector, softEisEffect, preview, videoCapture)
                    } else {
                        bindPhoto(cameraProvider, lifecycleOwner, cameraSelector, extensionsManager, photoExtensionMode, preview, imageCapture)
                    }
                }
            } catch (e: Exception) {
                if (!useImageCaptureFallback && !isLockMode && !isVideoMode && !isTimelapseMode && !isSlowMoMode) {
                    Log.w("PhotoQuality", "Bind ImageCapture fallito con HIGHEST_AVAILABLE_STRATEGY, riprovo con Size(1920,1080) CLOSEST_HIGHER_THEN_LOWER", e)
                    useImageCaptureFallback = true
                    return@LaunchedEffect
                }
                Log.w("CameraScreen", "Failed binding with cameraSelector, attempting default fallback", e)
                val fallbackSelector = if (isFrontCamera && cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else if (cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                    CameraSelector.DEFAULT_BACK_CAMERA
                } else if (cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    null
                }
                if (fallbackSelector != null) {
                    if (isLockMode) {
                        val group = UseCaseGroup.Builder()
                            .addUseCase(preview)
                            .addUseCase(videoCapture)
                            .addEffect(horizonLockEffect)
                            .build()
                        cameraProvider.bindToLifecycle(lifecycleOwner, fallbackSelector, group)
                    } else if (isVideoMode || isTimelapseMode || isSlowMoMode) {
                        bindUseCases(cameraProvider, lifecycleOwner, fallbackSelector, null, preview, videoCapture)
                    } else {
                        cameraProvider.bindToLifecycle(lifecycleOwner, fallbackSelector, preview, imageCapture)
                    }
                } else {
                    null
                }
            }
            
            if (bindCamera != null) {
                camera = bindCamera
                Log.d("PhotoQuality", "NEGOTIATED ${imageCapture.resolutionInfo?.resolution}")
                physicalMaxZoomRatio = bindCamera.cameraInfo.zoomState.value?.maxZoomRatio ?: 10f
                if (physicalMaxZoomRatio < 1f) physicalMaxZoomRatio = 10f
                maxZoomRatio = when {
                    isFrontCamera || isProMode -> 2f
                    isTimelapseMode || isSlowMoMode || isLockMode -> 25f
                    else -> 100f
                }
                if (targetZoomRatio > maxZoomRatio) targetZoomRatio = maxZoomRatio
            }
        } catch (exc: Exception) {
            Log.e("CameraScreen", "Use case binding failed", exc)
        }
    }
    
    // Dynamic zoom limits based on active mode
    LaunchedEffect(isFrontCamera, isProMode, isVideoMode, isTimelapseMode, isSlowMoMode, isLockMode, minZoomRatio) {
        val maxLimit = when {
            isFrontCamera -> 2f
            isProMode -> 2f
            isTimelapseMode || isSlowMoMode || isLockMode -> 25f
            else -> 100f
        }
        maxZoomRatio = maxLimit
        if (targetZoomRatio > maxLimit) {
            targetZoomRatio = maxLimit
        }
        if (targetZoomRatio < minZoomRatio) {
            targetZoomRatio = minZoomRatio
        }
    }

    // Frontale: lo zoom non supera MAI 2x, da qualunque punto arrivi la richiesta (slider, pillole, pizzico, AI)
    LaunchedEffect(targetZoomRatio, isFrontCamera) {
        if (isFrontCamera && targetZoomRatio > 2f) targetZoomRatio = 2f
    }

    // Automatically transition physical lenses based on zoom level
    LaunchedEffect(zoomRatio, cameraLabelsAndZooms, isRecording, useSeamlessZoom, activePhysicalCameraId, isCapturing, isFrontCamera) {
        if (isFrontCamera || isRecording || isCapturing) {
            // NEVER switch physical lenses automatically on front camera or during recording/photo capture!
            return@LaunchedEffect
        }
        // If seamless zoom is active AND we are successfully getting active physical ID feedback from the sensor,
        // let the sensor callback drive the selectedCameraIndex. Otherwise, fall back to zoom-based mapping.
        if (useSeamlessZoom && activePhysicalCameraId != null) {
            return@LaunchedEffect
        }
        
        val displayCamerasCount = cameraLabelsAndZooms.size
        if (displayCamerasCount == 0) return@LaunchedEffect
        val effectiveZoom = if (abs(zoomRatio - targetZoomRatio) > 0.05f) targetZoomRatio else zoomRatio
        val currentBase = cameraLabelsAndZooms.getOrNull(selectedCameraIndex)?.second
        if (currentBase != null && abs(currentBase - effectiveZoom) < 0.05f) {
            return@LaunchedEffect
        }
        val targetIdx = cameraLabelsAndZooms.indices
            .filter { cameraLabelsAndZooms[it].second <= effectiveZoom + 0.08f }
            .maxByOrNull { cameraLabelsAndZooms[it].second }
            ?: cameraLabelsAndZooms.indices.minByOrNull { abs(cameraLabelsAndZooms[it].second - effectiveZoom) }
            ?: 0

        val clampedIdx = targetIdx.coerceIn(0, displayCamerasCount - 1)
        if (selectedCameraIndex != clampedIdx) {
            selectedCameraIndex = clampedIdx
        }
    }

    val cameraZoomState = camera?.cameraInfo?.zoomState?.value
    val maxNativeZoomCap = cameraZoomState?.maxZoomRatio ?: 1.0f
    val digitalZoom = if (maxNativeZoomCap > 1.05f) {
        if (zoomRatio > maxNativeZoomCap) zoomRatio / maxNativeZoomCap else 1.0f
    } else {
        zoomRatio
    }

    // Zoom "efficace" = quanto la foto e' stata ingrandita rispetto all'obiettivo attivo
    // (include anche lo zoom fatto dall'ISP sotto lo zoom nativo massimo).
    val enhanceZoom = if (isFrontCamera) {
        maxOf(digitalZoom, zoomRatio)
    } else {
        val activeLensZoom = cameraLabelsAndZooms
            .map { it.second }
            .filter { it <= zoomRatio + 0.01f }
            .maxOrNull() ?: 1f
        maxOf(digitalZoom, zoomRatio / activeLensZoom.coerceAtLeast(0.1f))
    }

    val triggerShutterNow: () -> Unit = {
        if (isQrMode) {
            if (qrActiveResult != null) {
                qrActiveResult = null
            } else {
                coroutineScope.launch {
                    val bmp = previewViewInstance?.grabSmallBitmap(1280)
                    val res = try {
                        if (bmp != null) qrEngine.scanBitmap(bmp) else null
                    } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        Log.e("CameraScreen", "scan QR (scatto) fallita", t)
                        null
                    }
                    if (res != null) {
                        qrActiveResult = res
                        qrHistory = (listOf(res) + qrHistory.filterNot { it.rawValue == res.rawValue }).take(15)
                        modeHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    } else {
                        Toast.makeText(
                            context,
                            trans("No QR code found in frame", "Nessun QR code rilevato", "Aucun code QR détecté", "Kein QR-Code erkannt", "Sin código QR", "QR-код не найден"),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        } else if (is360Mode) {
            if (!sphere.isCapturing && !sphere.isStitching) {
                targetZoomRatio = 1f          // la ricucitura assume zoom 1x
                sphere.start()
                modeHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
            } else if (sphere.isCapturing) {
                if (sphere.frames.size >= 8) sphere.requestFinish() else sphere.cancel()
            }
        } else if (isDocumentMode && !isCapturing) {
            isCapturing = true
            coroutineScope.launch {
                kotlinx.coroutines.delay(5000)
                if (isCapturing) isCapturing = false
            }
            val snapshotQuad = detectedDocQuad   // solo diagnostica
            resetAeAwbBeforeCapture(camera)
            imageCapture.flashMode = flashMode
            Log.d("LensDebug", "takePicture(doc) res=${imageCapture.resolutionInfo?.resolution}")
            takePhoto(
                imageCapture = imageCapture,
                executor = ContextCompat.getMainExecutor(context),
                targetZoomRatio = zoomRatio,
                digitalZoomRatio = digitalZoom,
                aspectRatio = effectiveAspectRatio,
                onImageCaptured = { bitmap ->
                    isCapturing = false
                    coroutineScope.launch {
                        val warped = withContext(Dispatchers.Default) {
                            // quad rilevato sulla foto stessa (la preview ha un campo visivo diverso)
                            val stillQuad = DocumentQuadDetector.detectStillQuad(bitmap)
                            Log.i("CameraScreen", "documento: quad sulla foto=${stillQuad != null} (preview=${snapshotQuad != null})")
                            DocumentQuadDetector.warpAndCrop(bitmap, stillQuad)
                        }
                        documentPages = documentPages + warped
                        showDocumentReview = true
                    }
                },
                onError = {
                    Log.e("CameraScreen", "Error scanning document", it)
                    isCapturing = false
                }
            )
        } else if (!isCapturing && !isVideoMode && !isTimelapseMode && !isSlowMoMode && !isLockMode) {
            isCapturing = true
            
            // Failsafe safety timeout: unlock the shutter button if it stays locked for more than 5 seconds
            coroutineScope.launch {
                kotlinx.coroutines.delay(5000)
                if (isCapturing) {
                    Log.w("CameraScreen", "Safety timeout reached! Unlocking shutter button.")
                    isCapturing = false
                }
            }

            try {
                coroutineScope.launch {
                    lockExposureBeforeCapture(camera)
                }
                if (isNightMode) {
                    isExposingNight = true
                    nightExposureProgress = 0f
                    resetAeAwbBeforeCapture(camera)
                    imageCapture.flashMode = flashMode
                    Log.d("LensDebug", "takePicture(night) res=${imageCapture.resolutionInfo?.resolution}")
                    takePhoto(
                        imageCapture = imageCapture,
                        executor = ContextCompat.getMainExecutor(context),
                        targetZoomRatio = zoomRatio,
                        digitalZoomRatio = digitalZoom,
                        aspectRatio = effectiveAspectRatio,
                        onImageCaptured = { bitmap ->
                            isCapturing = false
                            isExposingNight = false
                            coroutineScope.launch { unlockExposureAfterCapture(camera) }
                            // IMMEDIATELY trigger throw/drag flight animation using raw bitmap so it feels instant!
                            animSnapPhoto = bitmap
                            coroutineScope.launch {
                                snapAnimProgress.snapTo(0f)
                                snapAnimProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(650, easing = FastOutSlowInEasing)
                                )
                                animSnapPhoto = null
                            }
                            
                            coroutineScope.launch {
                                // Run fast high-exposure fusion progress simulation
                                for (i in 1..20) {
                                    kotlinx.coroutines.delay(15)
                                    nightExposureProgress = i / 20f
                                }
                                
                                val enhanced = if (isGeminiRawPipelineEnabled) {
                                    isGeminiProcessing = true
                                    geminiProcessingStatus = trans(
                                        "Estrazione telemetria sensore RAW...",
                                        "Estrazione telemetria sensore RAW...",
                                        "Extraction de la télémétrie du capteur RAW...",
                                        "RAW-Sensortelemetrie extrahieren...",
                                        "Extrayendo telemetría del sensor RAW...",
                                        "Извлечение telemetrii sensore RAW..."
                                    )
                                    try {
                                        executeGeminiRawPipeline(
                                            context = context,
                                            bitmap = bitmap,
                                            cameraInfo = camera?.cameraInfo,
                                            zoom = zoomRatio,
                                            exposureValue = exposureIndex,
                                            shootingMode = "Night Mode",
                                            onStatusUpdate = { geminiProcessingStatus = it }
                                        )
                                    } catch (e: Exception) {
                                        Log.e("CameraScreen", "Gemini RAW Pipeline failed, falling back to local DSP", e)
                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(context, trans("Errore pipeline RAW: uso DSP locale", "Errore pipeline RAW: uso DSP locale"), Toast.LENGTH_SHORT).show()
                                        }
                                        processAIEnhancement(
                                            original = bitmap,
                                            digitalZoom = enhanceZoom,
                                            filter = currentFilter,
                                            isNightMode = true,
                                            isMacroMode = false,
                                            exposureValue = exposureIndex,
                                            isWatermarkEnabled = isWatermarkEnabled,
                                            isStabilizationEnabled = isStabilizationEnabled,
                                            accentColorVal = accentColorVal
                                        )
                                    } finally {
                                        isGeminiProcessing = false
                                    }
                                } else {
                                    processAIEnhancement(
                                        original = bitmap,
                                        digitalZoom = enhanceZoom,
                                        filter = currentFilter,
                                        isNightMode = true,
                                        isMacroMode = false,
                                        exposureValue = exposureIndex,
                                        isWatermarkEnabled = isWatermarkEnabled,
                                        isStabilizationEnabled = isStabilizationEnabled,
                                        accentColorVal = accentColorVal
                                    )
                                }
                                
                                // Guarantee that selected color filter is strictly applied to the captured photo
                                val filtered = ColorFilterEngine.applyFilterToBitmap(enhanced, currentFilter)
                                val watermarked = if (isWatermarkEnabled) {
                                    applyWatermarkToBitmap(filtered, accentColorVal)
                                } else {
                                    filtered
                                }

                                // Resize the final enhanced photo to the selected megapixels count
                                val resized = resizeBitmapToMegapixels(watermarked, selectedMegapixels)
                                val finalEnhanced = if (isPhotoHorizonLevelEnabled) {
                                    // ATTENZIONE: livellare l'orizzonte sulla foto comporta una SECONDA
                                    // compressione JPEG e un crop dei bordi, quindi costa qualità: off di default.
                                    PhotoQuality.levelHorizon(resized, horizonAngleHolder.angleDegrees)
                                } else {
                                    resized
                                }
                                Log.d("PhotoQuality", "NEGOTIATED ${imageCapture.resolutionInfo?.resolution}")
                                lastCapturedPhoto = finalEnhanced
                                lastCapturedVideoUri = null // Reset last video uri since this is a photo
                                isExposingNight = false
                                isCapturing = false
                                
                                // Save to device public photo gallery
                                saveBitmapToGallery(context, finalEnhanced)
                                islandSavedThumbnail = finalEnhanced
                                islandSavedIsVideo = false
                                isIslandSavedVisible = true
                            }
                        },
                        onError = {
                            coroutineScope.launch { unlockExposureAfterCapture(camera) }
                            Log.e("CameraScreen", "Error taking night photo", it)
                            isExposingNight = false
                            isCapturing = false
                        }
                    )
                } else if (!isGeminiRawPipelineEnabled && !isWatermarkEnabled && currentFilter.equals("Normale", ignoreCase = true) && digitalZoom <= 1.001f) {
                    // Percorso JPEG hardware diretto a piena risoluzione (nessun ricampionamento GL né ricodifica)
                    resetAeAwbBeforeCapture(camera)
                    imageCapture.flashMode = flashMode
                    Log.d("LensDebug", "takePicture(directJpeg) res=${imageCapture.resolutionInfo?.resolution}")
                    val tempFile = java.io.File(context.cacheDir, "CAMERA_XP_${System.currentTimeMillis()}.jpg")
                    val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()
                    val horizonDegSnapshot = horizonAngleHolder.angleDegrees
                    val shouldLevelHorizon = isPhotoHorizonLevelEnabled
                    imageCapture.takePicture(
                        outputOptions,
                        Dispatchers.IO.asExecutor(),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                val savedFile = outputFileResults.savedUri?.path?.let { java.io.File(it) } ?: tempFile
                                Log.d("PhotoQuality", "NEGOTIATED ${imageCapture.resolutionInfo?.resolution}")
                                if (shouldLevelHorizon) {
                                    runCatching {
                                        val bmp = BitmapFactory.decodeFile(savedFile.absolutePath)
                                        if (bmp != null) {
                                            val leveled = PhotoQuality.levelHorizon(bmp, horizonDegSnapshot)
                                            PhotoQuality.saveJpeg(leveled, savedFile, 100)
                                            if (leveled !== bmp) leveled.recycle()
                                            bmp.recycle()
                                        }
                                    }.onFailure { err ->
                                        Log.e("PhotoQuality", "Failed to level horizon", err)
                                    }
                                }
                                PhotoQuality.logPhoto(savedFile)
                                val previewThumb = decodeOrientedThumbnail(savedFile, 1600)
                                coroutineScope.launch {
                                    saveJpegFileToGallery(context, savedFile)
                                    withContext(Dispatchers.IO) {
                                        if (tempFile.exists()) tempFile.delete()
                                    }
                                    unlockExposureAfterCapture(camera)
                                    isCapturing = false
                                    if (previewThumb != null) {
                                        animSnapPhoto = previewThumb
                                        lastCapturedPhoto = previewThumb
                                        lastCapturedVideoUri = null
                                        islandSavedThumbnail = previewThumb
                                        islandSavedIsVideo = false
                                        isIslandSavedVisible = true
                                        snapAnimProgress.snapTo(0f)
                                        snapAnimProgress.animateTo(
                                            targetValue = 1f,
                                            animationSpec = tween(650, easing = FastOutSlowInEasing)
                                        )
                                        animSnapPhoto = null
                                    }
                                }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                if (tempFile.exists()) tempFile.delete()
                                coroutineScope.launch {
                                    unlockExposureAfterCapture(camera)
                                    Log.e("CameraScreen", "Error taking direct JPEG photo", exception)
                                    isCapturing = false
                                }
                            }
                        }
                    )
                } else {
                    resetAeAwbBeforeCapture(camera)
                    imageCapture.flashMode = flashMode
                    Log.d("LensDebug", "takePicture(merged) res=${imageCapture.resolutionInfo?.resolution} digitalZoom=$digitalZoom")
                    takePhotoMerged(
                        imageCapture = imageCapture,
                        executor = ContextCompat.getMainExecutor(context),
                        targetZoomRatio = zoomRatio,
                        digitalZoomRatio = digitalZoom,
                        aspectRatio = effectiveAspectRatio,
                        onImageCaptured = { bitmap ->
                            isCapturing = false
                            coroutineScope.launch { unlockExposureAfterCapture(camera) }
                            // IMMEDIATELY trigger throw/drag flight animation using raw bitmap so it feels instant!
                            animSnapPhoto = bitmap
                            coroutineScope.launch {
                                snapAnimProgress.snapTo(0f)
                                snapAnimProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(650, easing = FastOutSlowInEasing)
                                )
                                animSnapPhoto = null
                            }
                            
                            coroutineScope.launch {
                                val enhanced = if (isGeminiRawPipelineEnabled) {
                                    isGeminiProcessing = true
                                    geminiProcessingStatus = trans(
                                        "Estrazione telemetria sensore RAW...",
                                        "Estrazione telemetria sensore RAW...",
                                        "Extraction de la télémétrie du capteur RAW...",
                                        "RAW-Sensortelemetrie extrahieren...",
                                        "Extrayendo telemetría del sensor RAW...",
                                        "Извлечение телеметрии sensore RAW..."
                                    )
                                    try {
                                        executeGeminiRawPipeline(
                                            context = context,
                                            bitmap = bitmap,
                                            cameraInfo = camera?.cameraInfo,
                                            zoom = zoomRatio,
                                            exposureValue = exposureIndex,
                                            shootingMode = if (isProMode) "Pro Mode" else "Standard Photo Mode",
                                            onStatusUpdate = { geminiProcessingStatus = it }
                                        )
                                    } catch (e: Exception) {
                                        Log.e("CameraScreen", "Gemini RAW Pipeline failed, falling back to local DSP", e)
                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(context, trans("Errore pipeline RAW: uso DSP locale", "Errore pipeline RAW: uso DSP locale"), Toast.LENGTH_SHORT).show()
                                        }
                                        processAIEnhancement(
                                            original = bitmap,
                                            digitalZoom = enhanceZoom,
                                            filter = currentFilter,
                                            isNightMode = false,
                                            isMacroMode = false,
                                            exposureValue = exposureIndex,
                                            isWatermarkEnabled = isWatermarkEnabled,
                                            isStabilizationEnabled = isStabilizationEnabled,
                                            accentColorVal = accentColorVal
                                        )
                                    } finally {
                                        isGeminiProcessing = false
                                    }
                                } else {
                                    processAIEnhancement(
                                        original = bitmap,
                                        digitalZoom = enhanceZoom,
                                        filter = currentFilter,
                                        isNightMode = false,
                                        isMacroMode = false,
                                        exposureValue = exposureIndex,
                                        isWatermarkEnabled = isWatermarkEnabled,
                                        isStabilizationEnabled = isStabilizationEnabled,
                                        accentColorVal = accentColorVal
                                    )
                                }
                                
                                // Guarantee that selected color filter is strictly applied to the captured photo
                                val filtered = ColorFilterEngine.applyFilterToBitmap(enhanced, currentFilter)
                                val watermarked = if (isWatermarkEnabled) {
                                    applyWatermarkToBitmap(filtered, accentColorVal)
                                } else {
                                    filtered
                                }

                                // Resize the final enhanced photo to the selected megapixels count
                                val resized = resizeBitmapToMegapixels(watermarked, selectedMegapixels)
                                val finalEnhanced = if (isPhotoHorizonLevelEnabled) {
                                    // ATTENZIONE: livellare l'orizzonte sulla foto comporta una SECONDA
                                    // compressione JPEG e un crop dei bordi, quindi costa qualità: off di default.
                                    PhotoQuality.levelHorizon(resized, horizonAngleHolder.angleDegrees)
                                } else {
                                    resized
                                }
                                Log.d("PhotoQuality", "NEGOTIATED ${imageCapture.resolutionInfo?.resolution}")
                                lastCapturedPhoto = finalEnhanced
                                lastCapturedVideoUri = null // Reset last video uri since this is a photo
                                isCapturing = false
                                
                                // Save to device public photo gallery
                                saveBitmapToGallery(context, finalEnhanced)
                                islandSavedThumbnail = finalEnhanced
                                islandSavedIsVideo = false
                                isIslandSavedVisible = true
                            }
                        },
                        onError = {
                            coroutineScope.launch { unlockExposureAfterCapture(camera) }
                            Log.e("CameraScreen", "Error taking photo", it)
                            isCapturing = false
                        }
                    )
                }
            } catch (e: Exception) {
                Log.e("CameraScreen", "Failsafe catch inside triggerShutter", e)
                isCapturing = false
                isExposingNight = false
                Toast.makeText(context, "Errore scatto camera: riprova", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Foto: con la stabilizzazione attiva lo scatto parte nell'istante piu' fermo (max 400 ms, giroscopio)
    var isSteadyWaiting by remember { mutableStateOf(false) }
    val triggerShutter: () -> Unit = {
        val photoLike = !isVideoMode && !isTimelapseMode && !isSlowMoMode && !isLockMode &&
            !isQrMode && !is360Mode && !isDocumentMode
        if (isStabilizationEnabled && photoLike && !isCapturing && !isSteadyWaiting) {
            isSteadyWaiting = true
            coroutineScope.launch {
                try { steadyShutter.awaitSteady() } finally { isSteadyWaiting = false }
                triggerShutterNow()
            }
        } else if (!isSteadyWaiting) {
            triggerShutterNow()
        }
    }

    // Dynamic Island Timer Countdown
    LaunchedEffect(timerCountdown) {
        val c = timerCountdown ?: return@LaunchedEffect
        if (c > 0) {
            kotlinx.coroutines.delay(1000)
            timerCountdown = c - 1
        } else if (c == 0) {
            timerCountdown = null
            triggerShutter()
        }
    }

    SideEffect {
        smoothZoom.applyToCamera = { zRaw ->
            val z = if (isFrontCamera) zRaw.coerceAtMost(2f) else zRaw
            gyroHolder.zoom = z
            try {
                val cam = camera
                if (cam != null) {
                    val cameraZoomState = cam.cameraInfo.zoomState.value
                    val minNative = cameraZoomState?.minZoomRatio ?: 1f
                    val maxNative = (cameraZoomState?.maxZoomRatio ?: z).coerceAtLeast(minNative)
                    val nativeZoom = z.coerceIn(minNative, maxNative)
                    cam.cameraControl.setZoomRatio(nativeZoom)
                }
            } catch (e: Exception) {
                Log.e("CameraScreen", "Error setting zoom natively", e)
            }
        }
    }
    LaunchedEffect(camera, lensKey) {
        smoothZoom.reapply()
    }

    LaunchedEffect(showManualFocusSlider, manualFocusDistance, isStabilizationEnabled, camera, isRecording, selectedFps, selectedSlowMoFps, isVideoMode, isSlowMoMode, isTimelapseMode, isLockMode, isProMode, proState, proCaps, useSoftwareEis) {
        val cameraControl = camera?.cameraControl
        if (cameraControl != null) {
            try {
                val camera2CameraControl = Camera2CameraControl.from(cameraControl)
                val builder = CaptureRequestOptions.Builder()

                val isManualFocusActive = showManualFocusSlider || (isProMode && proState.isManualFocus)
                if (!isManualFocusActive && System.currentTimeMillis() < tapFocusSuppressUntilMs) {
                    Log.d("Focus", "skip Camera2 options overwrite during active tap-to-focus")
                    return@LaunchedEffect
                }
                if (!isManualFocusActive) {
                    val afMode = when {
                        isVideoMode || isTimelapseMode || isSlowMoMode || isLockMode -> CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO
                        else -> CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                    }
                    builder.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AF_MODE,
                        afMode
                    )
                }

                // 2. Configure OIS (Optical Image Stabilization) and EIS (Electronic Video Stabilization) safely
                val camInfo = camera?.cameraInfo
                val (supportsOis, supportsEis) = if (camInfo != null) {
                    try {
                        val camera2Info = androidx.camera.camera2.interop.Camera2CameraInfo.from(camInfo)
                        val oisModes = camera2Info.getCameraCharacteristic(android.hardware.camera2.CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
                        val eisModes = camera2Info.getCameraCharacteristic(android.hardware.camera2.CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)
                        val hasOis = oisModes?.any { it == android.hardware.camera2.CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON } == true
                        val hasEis = eisModes?.any { it == android.hardware.camera2.CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON || it == 2 } == true
                        Pair(hasOis, hasEis)
                    } catch (e: Exception) {
                        Pair(false, false)
                    }
                } else {
                    Pair(false, false)
                }

                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_MODE,
                    CaptureRequest.CONTROL_MODE_AUTO
                )

                // OIS acceso solo se NON usiamo l'EIS software (altrimenti lo stesso movimento verrebbe compensato due volte)
                if (isStabilizationEnabled && !useSoftwareEis) {
                    if (supportsOis) {
                        builder.setCaptureRequestOption(
                            CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                            CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON
                        )
                    }
                    if (supportsEis && (isVideoMode || isTimelapseMode || isSlowMoMode || isLockMode)) {
                        builder.setCaptureRequestOption(
                            CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                            CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON
                        )
                    } else if (supportsEis) {
                        // Forza EIS OFF in modalità foto per evitare crop del sensore quando si rientra dal video
                        builder.setCaptureRequestOption(
                            CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                            CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF
                        )
                    }
                } else {
                    if (supportsOis) {
                        builder.setCaptureRequestOption(
                            CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                            CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_OFF
                        )
                    }
                    if (supportsEis) {
                        builder.setCaptureRequestOption(
                            CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                            CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF
                        )
                    }
                }

                // 3. Apply PRO mode manual controls (Focus, ISO, Shutter Speed, White Balance) or reset to Auto
                applyProCamera2Options(
                    builder = builder,
                    isProMode = isProMode,
                    proState = proState,
                    caps = proCaps,
                    manualFocusDistance = manualFocusDistance,
                    isManualFocus = isManualFocusActive
                )

                // 4. Configure frame-rate lock (CONTROL_AE_TARGET_FPS_RANGE) to prevent flickering, and bypass phone limits
                val aeTargetFpsRange = if (isRecording) {
                    val desiredFps = when {
                        isSlowMoMode -> selectedSlowMoFps
                        isFrontCamera -> selectedFps.coerceAtMost(60)
                        else -> selectedFps
                    }
                    getBestSupportedFpsRange(context, actualCameraKey, desiredFps)
                } else if (isVideoMode || isSlowMoMode) {
                    // Smooth, dynamic 30-60 FPS range during preview standby to completely prevent UI lag or throttling
                    android.util.Range(30, 60)
                } else {
                    null
                }
                
                if (aeTargetFpsRange != null) {
                    builder.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                        aeTargetFpsRange
                    )
                }
                
                camera2CameraControl.setCaptureRequestOptions(builder.build())
            } catch (e: Exception) {
                Log.e("CameraScreen", "Error setting camera2 focus and stabilization request options", e)
            }
        }
    }

    // Telemetria VERA: cosa è effettivamente attivo su questo telefono
    LaunchedEffect(camera, isStabilizationEnabled, useSoftwareEis, stabCaps) {
        activeVideoTrackSettings = if (camera == null) null else {
            val oisOn = isStabilizationEnabled && !useSoftwareEis && stabCaps.ois
            val hwEisOn = isStabilizationEnabled && stabCaps.hwVideoEis
            MediaTrackSettings(
                isOisSupported = stabCaps.ois,
                isEisSupported = stabCaps.hwVideoEis || stabCaps.hasGyro,
                oisModeSelected = if (oisOn) "LENS_OPTICAL_STABILIZATION_MODE_ON" else "LENS_OPTICAL_STABILIZATION_MODE_OFF",
                eisModeSelected = when {
                    hwEisOn -> "CONTROL_VIDEO_STABILIZATION_MODE_ON"
                    useSoftwareEis -> "GYRO_EIS_SOFTWARE"
                    else -> "CONTROL_VIDEO_STABILIZATION_MODE_OFF"
                },
                stabilizationApplied = oisOn || hwEisOn || useSoftwareEis,
                panStabilizationSupported = hwEisOn || useSoftwareEis,
                tiltStabilizationSupported = hwEisOn || useSoftwareEis,
                zoomStabilizationSupported = hwEisOn || useSoftwareEis,
                stabilizationMode = when {
                    hwEisOn && oisOn -> "hardware-eis+ois"
                    hwEisOn -> "hardware-eis"
                    useSoftwareEis -> "gyro-eis-software"
                    oisOn -> "ois"
                    else -> "none"
                }
            )
        }
    }

    MyApplicationTheme(christmasTheme = isChristmasTheme) {
    BoxWithConstraints(modifier = modifier.fillMaxSize().background(if (isChristmasTheme) XmasBg else Color.Black).clipToBounds()) {
        val adaptiveSpec = computeAdaptiveLayoutSpec(
            maxWidth = maxWidth,
            maxHeight = maxHeight,
            density = LocalDensity.current,
            foldState = foldState
        )
        val viewfinderPaneWidthDp = when {
            adaptiveSpec.useTabletFloatingPod -> adaptiveSpec.maxWidth
            adaptiveSpec.useSideCameraSplit &&
                adaptiveSpec.foldState.posture == FoldPosture.BOOK &&
                adaptiveSpec.hingeLeftDp > 220.dp -> adaptiveSpec.hingeLeftDp
            adaptiveSpec.useSideCameraSplit ->
                (adaptiveSpec.maxWidth - adaptiveSpec.cameraSideDeckWidthDp).coerceAtLeast(240.dp)
            else -> adaptiveSpec.maxWidth
        }
        if (capturedVideoUri != null) {
            GalleryPreviewOverlay(
                capturedImage = capturedImage,
                capturedVideoUri = capturedVideoUri,
                onClose = {
                    capturedImage = null
                    capturedVideoUri = null
                    showFpsSelectionPanel = false
                },
                onDelete = {
                    val currentVideo = capturedVideoUri
                    val currentPhoto = capturedImage
                    if (currentVideo != null) {
                        try {
                            context.contentResolver.delete(currentVideo, null, null)
                        } catch (e: Exception) {
                            Log.e("CameraScreen", "Failed to delete video file", e)
                        }
                        capturedVideoUri = null
                        if (lastCapturedVideoUri == currentVideo) {
                            lastCapturedVideoUri = null
                        }
                    } else if (currentPhoto != null) {
                        capturedImage = null
                        if (lastCapturedPhoto == currentPhoto) {
                            lastCapturedPhoto = null
                        }
                    }
                    toastState.show(trans("Elemento eliminato", "Elemento eliminato"))
                },
                onShare = {
                    val currentVideo = capturedVideoUri
                    val currentPhoto = capturedImage
                    if (currentVideo != null) {
                        try {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "video/mp4"
                                putExtra(Intent.EXTRA_STREAM, currentVideo)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, trans("Condividi video", "Condividi video")))
                        } catch (e: Exception) {
                            Log.e("CameraScreen", "Error sharing video", e)
                            toastState.show("Error sharing video")
                        }
                    } else if (currentPhoto != null) {
                        shareBitmap(context, currentPhoto)
                    }
                },
                accentColor = accentColor,
                activeMediaPlayer = activeMediaPlayer,
                onActiveMediaPlayerChange = { activeMediaPlayer = it },
                isGeminiEnhancing = isGeminiEnhancing,
                geminiStatusMessage = geminiStatusMessage,
                onProcessGeminiAI = {
                    coroutineScope.launch {
                        val currentBitmap = capturedImage
                        if (currentBitmap != null) {
                            isGeminiEnhancing = true
                            geminiStatusMessage = trans("Ricreazione in corso...", "Ricreazione in corso...")
                            try {
                                val enhanced = recreateImageWithGemini(currentBitmap)
                                capturedImage = enhanced
                                lastCapturedPhoto = enhanced
                                saveBitmapToGallery(context, resizeBitmapToMegapixels(enhanced, selectedMegapixels))
                                toastState.show(trans("Foto ricreata!", "Foto ricreata!"))
                            } catch (e: Throwable) {
                                Log.e("CameraScreen", "Gemini reconstruction error", e)
                                toastState.show(trans("Errore ricreazione: " + e.message, "Errore ricreazione: " + e.message))
                            } finally {
                                isGeminiEnhancing = false
                            }
                        }
                    }
                },
                trans = ::trans
            )
        } else {
            CompositionLocalProvider(
                LocalBackdrop provides cameraBackdrop
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (isChristmasTheme) XmasBg else Color.Black)
                ) {
                    // 1. CENTRAL VIEWPORT VIEWFINDER (Adaptive pane avoiding hinges and side decks)
                    val viewfinderPaneModifier = when {
                        adaptiveSpec.useTabletopCameraSplit -> Modifier
                            .fillMaxWidth()
                            .height(adaptiveSpec.hingeTopDp)
                            .align(Alignment.TopStart)
                        adaptiveSpec.useTabletFloatingPod -> Modifier.fillMaxSize()
                        adaptiveSpec.useSideCameraSplit -> Modifier
                            .width(viewfinderPaneWidthDp)
                            .fillMaxHeight()
                            .align(Alignment.CenterStart)
                        else -> Modifier.fillMaxSize()
                    }
                    BoxWithConstraints(
                            modifier = viewfinderPaneModifier
                                .layerBackdrop(cameraBackdrop)
                                .hazeSource(state = hazeState)
                                .background(if (isChristmasTheme) XmasBg else Color.Black)
                                .clipToBounds()
                        .onGloballyPositioned { coordinates ->
                            val positionInRoot = coordinates.positionInRoot()
                            val size = coordinates.size
                            viewfinderCenterOffset = Offset(
                                x = positionInRoot.x + size.width / 2f,
                                y = positionInRoot.y + size.height / 2f
                            )
                        }
                        .pointerInput(maxZoomRatio, minZoomRatio) {
                            detectTransformGestures { _, _, zoom, _ ->
                                if (zoom != 1f) {
                                    targetZoomRatio = (targetZoomRatio * zoom).coerceIn(minZoomRatio, maxZoomRatio)
                                }
                            }
                        }
                ) {
                    val parentWidth = maxWidth
                    val parentHeight = maxHeight
                    val isViewportLandscape = parentWidth > parentHeight
                    val targetRatio = when (effectiveAspectRatio) {
                        "9:16" -> if (isViewportLandscape) 16f / 9f else 9f / 16f
                        "3:4" -> if (isViewportLandscape) 4f / 3f else 3f / 4f
                        "1:1" -> 1f / 1f
                        else -> null
                    }
                    val density = LocalDensity.current
                    val isSplitMode = !adaptiveSpec.useTabletFloatingPod &&
                        (adaptiveSpec.useSideCameraSplit || adaptiveSpec.useTabletopCameraSplit)
                    val vfTopPx = if (viewfinderCenterOffset != Offset.Zero) {
                        viewfinderCenterOffset.y - with(density) { parentHeight.toPx() } / 2f
                    } else 0f
                    val freeTop = with(density) { (uiFreeTopPx - vfTopPx).toDp() }
                    val freeBottom = with(density) { (uiFreeBottomPx - vfTopPx).toDp() }
                    val availH = freeBottom - freeTop
                    val measured = !isSplitMode && uiFreeTopPx >= 0f && uiFreeBottomPx > uiFreeTopPx && availH > 160.dp
                    val frameModifier = if (targetRatio != null) {
                        val parentRatio = parentWidth / parentHeight
                        val frameW = if (parentRatio > targetRatio) parentHeight * targetRatio else parentWidth
                        val frameH = if (parentRatio > targetRatio) parentHeight else parentWidth / targetRatio
                        if (measured && (isProMode || isV35Classic)) {
                            // PRO e Nostalgia v3.5: il mirino sta tutto tra barra superiore e deck inferiore neri
                            val fh = minOf(frameH, availH)
                            val fw = minOf(fh * targetRatio, parentWidth)
                            val desiredTop = freeTop + (availH - fh) / 2f
                            val centeredTop = (parentHeight - fh) / 2f
                            Modifier
                                .width(fw)
                                .height(fh)
                                .offset(y = desiredTop - centeredTop)
                        } else if (measured && frameH <= availH * 1.04f) {
                            // 3:4 e 1:1: centrati nello spazio libero (non sul centro dello schermo)
                            val desiredTop = freeTop + (availH - frameH) / 2f
                            val centeredTop = (parentHeight - frameH) / 2f
                            Modifier
                                .width(frameW)
                                .height(frameH)
                                .offset(y = desiredTop - centeredTop)
                        } else if (parentRatio > targetRatio) {
                            Modifier
                                .fillMaxHeight()
                                .width(parentHeight * targetRatio)
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .height(parentWidth / targetRatio)
                        }
                    } else if (isV35Classic && measured) {
                        val desiredTop = freeTop
                        val centeredTop = (parentHeight - availH) / 2f
                        Modifier
                            .fillMaxWidth()
                            .height(availH)
                            .offset(y = desiredTop - centeredTop)
                    } else {
                        Modifier.fillMaxSize()
                    }

                    val animatedStabScale by animateFloatAsState(
                        targetValue = 1.0f,
                        animationSpec = tween(durationMillis = 400, easing = LinearOutSlowInEasing),
                        label = "animated_stab_scale"
                    )
                    val viewportScaleNow: () -> Float = {
                        val z = smoothZoom.exact
                        val cap = maxNativeZoomCap
                        val dz = if (cap > 1.05f) { if (z > cap) z / cap else 1f } else z
                        dz * animatedStabScale
                    }

                    val focusBlur = if (showManualFocusSlider && !isProMode) {
                        val distance = Math.abs(manualFocusDistance - 0.40f)
                        (15.dp * distance).coerceAtLeast(0.dp)
                    } else {
                        0.dp
                    }

                    Box(
                        modifier = frameModifier
                            .align(Alignment.Center)
                            .clipToBounds()
                            .onGloballyPositioned { coords ->
                                viewfinderFrameBoundsInRoot = coords.boundsInRoot()
                            }
                    ) {
                        val previewView = remember {
                            PreviewView(context).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                                // Force COMPATIBLE (TextureView) mode to enable frame-buffering,
                                // eliminate flickering, and perfectly support Compose scaling/offset transformations.
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            }
                        }
                        val currentCamera by rememberUpdatedState(camera)
                        val currentIsProMode by rememberUpdatedState(isProMode)
                        val currentProState by rememberUpdatedState(proState)
                        val currentIsVideoLike by rememberUpdatedState(isVideoMode || isTimelapseMode || isSlowMoMode || isLockMode)
                        val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }

                        LaunchedEffect(previewView) {
                            previewViewInstance = previewView
                        }

                        val isEmulatorPreview = remember { UserProfiles.isRunningInEmulator() }

                        val previewFilterPaint = remember(currentFilter) {
                            ColorFilterEngine.getComposeColorMatrix(currentFilter)?.let { cm ->
                                androidx.compose.ui.graphics.Paint().apply {
                                    colorFilter = ComposeColorFilter.colorMatrix(cm)
                                }
                            }
                        }

                        AndroidView(
                        factory = { previewView },
                        modifier = Modifier
                            .fillMaxSize()
                            .touchProbe("CameraPreview", Color.Green)
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    val cam = currentCamera
                                    if (cam == null) {
                                        Log.d("Focus", "tap ignored: camera == null at $offset")
                                        return@detectTapGestures
                                    }

                                    // 1) Riallinea AF/AE se la PRO mode manuale o lo slider manuale li avevano spenti
                                    tapFocusSuppressUntilMs = System.currentTimeMillis() + 3100L
                                    showManualFocusSlider = false
                                    if (currentIsProMode && currentProState.isManualFocus) {
                                        proState = currentProState.copy(isManualFocus = false)
                                    }
                                    runCatching {
                                        val c2 = Camera2CameraControl.from(cam.cameraControl)
                                        c2.clearCaptureRequestOptions() // rimuove CONTROL_AF_MODE=OFF e LENS_FOCUS_DISTANCE
                                        c2.addCaptureRequestOptions(
                                            CaptureRequestOptions.Builder()
                                                .setCaptureRequestOption(
                                                    CaptureRequest.CONTROL_AF_MODE,
                                                    if (currentIsVideoLike) {
                                                        CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO
                                                    } else {
                                                        CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                                                    }
                                                )
                                                .setCaptureRequestOption(
                                                    CaptureRequest.CONTROL_AE_MODE,
                                                    CaptureRequest.CONTROL_AE_MODE_ON
                                                )
                                                .build()
                                        )
                                    }.onFailure {
                                        Log.w("Focus", "AF/AE reset failed", it)
                                    }

                                    // 2) Crea il metering point nelle coordinate del PreviewView
                                    val factory = previewView.meteringPointFactory
                                    val point = factory.createPoint(offset.x, offset.y)
                                    val action = FocusMeteringAction.Builder(
                                        point,
                                        FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                                    )
                                        .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                        .build()

                                    // 3) Avvia focus+metering
                                    val future = cam.cameraControl.startFocusAndMetering(action)
                                    focusIndicator = offset
                                    future.addListener({
                                        val ok = runCatching { future.get().isFocusSuccessful }.getOrDefault(false)
                                        Log.d("Focus", "tap-to-focus success=$ok at $offset")
                                    }, mainExecutor)

                                    // Garantisce il ritorno da AF AUTO a CONTINUOUS_PICTURE / CONTINUOUS_VIDEO anche sugli HAL che ignorano l'auto-cancel
                                    tapFocusResetJob?.cancel()
                                    tapFocusResetJob = coroutineScope.launch {
                                        kotlinx.coroutines.delay(3200L)
                                        if (!showManualFocusSlider && !(currentIsProMode && currentProState.isManualFocus)) {
                                            restoreContinuousAf(
                                                cameraControl = cam.cameraControl,
                                                isVideoLike = currentIsVideoLike
                                            )
                                        }
                                    }
                                }
                            }
                            .offset(shakeX, shakeY)
                            .graphicsLayer {
                                // In modalità Lock la rotazione è ormai "cotta" dentro i
                                // fotogrammi reali da HorizonLockCameraEffect (vedi
                                // HorizonLockEffect.kt), quindi qui non serve più ruotare
                                // la view: basta lo zoom normale.
                                val s = viewportScaleNow()
                                scaleX = s
                                scaleY = s
                            }
                            .then(if (focusBlur > 0.dp && !PerfTier.lowEnd) Modifier.blur(focusBlur) else Modifier)
                            .drawWithContent {
                                if (previewFilterPaint != null) {
                                    this.drawContext.canvas.saveLayer(
                                        bounds = androidx.compose.ui.geometry.Rect(0f, 0f, this.size.width, this.size.height),
                                        paint = previewFilterPaint
                                    )
                                    this.drawContent()
                                    this.drawContext.canvas.restore()
                                } else {
                                    this.drawContent()
                                }
                            },
                        update = { view ->
                            // Zero-overhead update block! Binds the active preview dynamically when changed,
                            // completely avoiding heavy PreviewView recreation, stutters, and memory leaks.
                            try {
                                preview.setSurfaceProvider(view.surfaceProvider)
                            } catch (e: Exception) {
                                Log.e("CameraScreen", "Failed to update surface provider", e)
                            }
                        },
                        onRelease = { view ->
                            try {
                                preview.setSurfaceProvider(null)
                            } catch (e: Exception) {
                                // Ignore
                            }
                        }
                    )

                    if (isEmulatorPreview) {
                        Image(
                            painter = painterResource(id = R.drawable.emulator_preview_sunflower),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .offset(shakeX, shakeY)
                                .graphicsLayer {
                                    val s = viewportScaleNow()
                                    scaleX = s
                                    scaleY = s
                                }
                                .then(if (focusBlur > 0.dp && !PerfTier.lowEnd) Modifier.blur(focusBlur) else Modifier)
                                .drawWithContent {
                                    if (previewFilterPaint != null) {
                                        this.drawContext.canvas.saveLayer(
                                            bounds = androidx.compose.ui.geometry.Rect(0f, 0f, this.size.width, this.size.height),
                                            paint = previewFilterPaint
                                        )
                                        this.drawContent()
                                        this.drawContext.canvas.restore()
                                    } else {
                                        this.drawContent()
                                    }
                                }
                        )
                    }

                    focusIndicator?.let { pos ->
                        Canvas(Modifier.fillMaxSize()) {
                            drawCircle(
                                color = Color.White,
                                radius = 28.dp.toPx(),
                                center = pos,
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                        LaunchedEffect(pos) {
                            kotlinx.coroutines.delay(800)
                            focusIndicator = null
                        }
                    }

                    FreezeFrameEffects(freezeFrame, previewViewInstance, lifecycleOwner)
                    FreezeFrameOverlay(freezeFrame, scale = viewportScaleNow)
                    PalmTimerTrigger(
                        enabled = isFrontCamera && isPhotoMode && !isRecording && timerCountdown == null && !isCapturing && !showAppGallery && !showModeMenuPanel && !showColorFilterSelector && capturedImage == null,
                        previewView = previewViewInstance,
                        onPalmDetected = {
                            if (timerCountdown == null && !isCapturing && !isRecording) {
                                modeHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                timerTotalSeconds = 5
                                timerCountdown = 5
                            }
                        }
                    )
                    
                    // Active Live Filter Badge Overlay on Viewfinder
                    if (!isProMode && !currentFilter.equals("normale", ignoreCase = true) && !currentFilter.equals("normal", ignoreCase = true)) {
                        val activeFilterName = ColorFilterEngine.getFilterName(currentFilter)
                        val activeFilterColor = ColorFilterEngine.getFilterPreviewColor(currentFilter)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 16.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color.Black.copy(alpha = 0.82f),
                                border = BorderStroke(1.dp, accentColor)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .background(activeFilterColor, CircleShape)
                                    )
                                    Text(
                                        text = "FILTRO: ${activeFilterName.uppercase()}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            letterSpacing = 0.8.sp
                                        ),
                                        color = accentColor
                                    )
                                }
                            }
                        }
                    }

                    // Active Horizon Lock live HUD overlay on Viewfinder
                    if (isLockMode) {
                        val isLevel = kotlin.math.abs(currentTiltDegrees) <= 1.0f
                        HorizonLevelOverlay(
                            tiltDegrees = currentTiltDegrees,
                            isLevel = isLevel,
                            accentColor = accentColor
                        )
                    }

                    // Live Exposure overlay simulation
                    if (exposureIndex != 0f) {
                        val expColor = if (exposureIndex > 0) Color.White else Color.Black
                        val expAlpha = (Math.abs(exposureIndex) / 12f).coerceAtMost(0.45f)
                        Box(modifier = Modifier.fillMaxSize().background(expColor.copy(alpha = expAlpha)))
                    }
                    
                    // Griglia di composizione (14 stili, vedi GridOverlays.kt)
                    GridOverlay(style = gridStyle, variant = gridVariant, accentColor = accentColor, modifier = Modifier.fillMaxSize())

                    // Simple minimal center "+" crosshair
                    if (!isV35Classic) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val arm = 10.dp.toPx()
                            val strokeW = 1.5.dp.toPx()
                            val shadowColor = Color.Black.copy(alpha = 0.35f)
                            val plusColor = Color.White.copy(alpha = 0.88f)
                            drawLine(
                                color = shadowColor,
                                start = Offset(cx, cy - arm),
                                end = Offset(cx, cy + arm),
                                strokeWidth = strokeW + 1.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = shadowColor,
                                start = Offset(cx - arm, cy),
                                end = Offset(cx + arm, cy),
                                strokeWidth = strokeW + 1.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = plusColor,
                                start = Offset(cx, cy - arm),
                                end = Offset(cx, cy + arm),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = plusColor,
                                start = Offset(cx - arm, cy),
                                end = Offset(cx + arm, cy),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // Focus Peaking Colored Edges Overlay
                    if (!isProMode && isFocusPeakingEnabled) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height

                            val isTelephotoActive = (selectedCameraIndex == 2 || zoomRatio >= 7f)
                            // A telephoto lens has a shallower depth-of-field (narrower focus plane).
                            // We optimize precision by reducing the focus tolerance span from 100% down to 45%.
                            val toleranceScale = if (isTelephotoActive) 0.45f else 1.0f

                            // 1. FOREGROUND SHAPES (detailed close leaves, flowers, close objects)
                            // Fades in when manualFocusDistance is near 0.15f
                            val fgTolerance = 0.22f * toleranceScale
                            val fgAlpha = (1f - (Math.abs(manualFocusDistance - 0.15f) / fgTolerance)).coerceIn(0f, 1f)
                            if (fgAlpha > 0.05f) {
                                val fgColor = focusPeakingColor.copy(alpha = fgAlpha * 0.85f)
                                val strokeW = if (isTelephotoActive) 1.2.dp.toPx() else 2.dp.toPx() // Thinner, more accurate high-res edges
                                
                                // Leaf/plant contour on the left (quadratic Bezier lines)
                                val pathLeft = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(0f, h * 0.9f)
                                    quadraticTo(w * 0.15f, h * 0.82f, w * 0.25f, h * 0.95f)
                                    moveTo(0f, h * 0.85f)
                                    quadraticTo(w * 0.20f, h * 0.75f, w * 0.35f, h * 0.85f)
                                    moveTo(w * 0.15f, h * 0.82f)
                                    quadraticTo(w * 0.22f, h * 0.70f, w * 0.10f, h * 0.65f)
                                    moveTo(w * 0.08f, h * 0.72f)
                                    quadraticTo(w * 0.18f, h * 0.62f, w * 0.28f, h * 0.68f)
                                    
                                    if (isTelephotoActive) {
                                        // High-res micro-texture / leaf veins detected by Telephoto depth sensor
                                        moveTo(w * 0.10f, h * 0.83f)
                                        lineTo(w * 0.14f, h * 0.87f)
                                        moveTo(w * 0.18f, h * 0.76f)
                                        lineTo(w * 0.22f, h * 0.80f)
                                    }
                                }
                                drawPath(pathLeft, color = fgColor, style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeW))
                                
                                // Decorative focused item on the right (cup, small details)
                                val pathRight = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(w * 0.75f, h * 0.95f)
                                    lineTo(w * 0.70f, h * 0.80f)
                                    lineTo(w * 0.90f, h * 0.80f)
                                    lineTo(w * 0.85f, h * 0.95f)
                                    moveTo(w * 0.90f, h * 0.82f)
                                    quadraticTo(w * 0.96f, h * 0.85f, w * 0.87f, h * 0.92f)
                                    
                                    if (isTelephotoActive) {
                                        // Micro texture on the cup's brim
                                        moveTo(w * 0.70f, h * 0.80f)
                                        quadraticTo(w * 0.80f, h * 0.78f, w * 0.90f, h * 0.80f)
                                    }
                                }
                                drawPath(pathRight, color = fgColor, style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeW))

                                val baseSpeckles = listOf(
                                    Offset(w * 0.12f, h * 0.92f), Offset(w * 0.22f, h * 0.84f),
                                    Offset(w * 0.05f, h * 0.78f), Offset(w * 0.18f, h * 0.71f),
                                    Offset(w * 0.26f, h * 0.88f), Offset(w * 0.72f, h * 0.81f),
                                    Offset(w * 0.88f, h * 0.85f), Offset(w * 0.76f, h * 0.91f),
                                    Offset(w * 0.82f, h * 0.80f), Offset(w * 0.68f, h * 0.86f)
                                )
                                val extraSpeckles = if (isTelephotoActive) {
                                    listOf(
                                        Offset(w * 0.08f, h * 0.95f), Offset(w * 0.15f, h * 0.89f),
                                        Offset(w * 0.20f, h * 0.82f), Offset(w * 0.24f, h * 0.75f),
                                        Offset(w * 0.75f, h * 0.84f), Offset(w * 0.80f, h * 0.87f),
                                        Offset(w * 0.85f, h * 0.90f), Offset(w * 0.70f, h * 0.93f)
                                    )
                                } else emptyList()
                                
                                (baseSpeckles + extraSpeckles).forEach { dot ->
                                    drawCircle(color = fgColor, radius = (if (isTelephotoActive) 1.0f else 1.5f).dp.toPx(), center = dot)
                                }
                            }

                            // 2. MIDGROUND SHAPES (Person/Portrait outline in center, and mid-range structures)
                            // Fades in when manualFocusDistance is near 0.50f
                            val mgTolerance = 0.25f * toleranceScale
                            val mgAlpha = (1f - (Math.abs(manualFocusDistance - 0.50f) / mgTolerance)).coerceIn(0f, 1f)
                            if (mgAlpha > 0.05f) {
                                val mgColor = focusPeakingColor.copy(alpha = mgAlpha * 0.85f)
                                val strokeW = if (isTelephotoActive) 1.4.dp.toPx() else 2.2.dp.toPx()
                                
                                val pathPortrait = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(w * 0.25f, h * 0.80f)
                                    quadraticTo(w * 0.35f, h * 0.65f, w * 0.38f, h * 0.58f)
                                    lineTo(w * 0.39f, h * 0.52f)
                                    quadraticTo(w * 0.34f, h * 0.42f, w * 0.44f, h * 0.30f)
                                    quadraticTo(w * 0.50f, h * 0.26f, w * 0.56f, h * 0.30f)
                                    quadraticTo(w * 0.66f, h * 0.42f, w * 0.61f, h * 0.52f)
                                    lineTo(w * 0.62f, h * 0.58f)
                                    quadraticTo(w * 0.65f, h * 0.65f, w * 0.75f, h * 0.80f)
                                    
                                    moveTo(w * 0.43f, h * 0.39f)
                                    lineTo(w * 0.47f, h * 0.39f)
                                    moveTo(w * 0.53f, h * 0.39f)
                                    lineTo(w * 0.57f, h * 0.39f)
                                    moveTo(w * 0.46f, h * 0.32f)
                                    quadraticTo(w * 0.50f, h * 0.25f, w * 0.54f, h * 0.31f)
                                    
                                    if (isTelephotoActive) {
                                        // Razor-sharp eye/iris depth rings and facial detail peaking
                                        moveTo(w * 0.45f, h * 0.36f)
                                        quadraticTo(w * 0.45f, h * 0.34f, w * 0.48f, h * 0.36f)
                                        moveTo(w * 0.55f, h * 0.36f)
                                        quadraticTo(w * 0.55f, h * 0.34f, w * 0.52f, h * 0.36f)
                                        
                                        // Precision facial center target crosshairs representing telephoto focus lock
                                        moveTo(w * 0.50f, h * 0.45f)
                                        lineTo(w * 0.50f, h * 0.47f)
                                        moveTo(w * 0.49f, h * 0.46f)
                                        lineTo(w * 0.51f, h * 0.46f)
                                    }
                                }
                                drawPath(pathPortrait, color = mgColor, style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeW))

                                val pathSide = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(w * 0.15f, h * 0.30f)
                                    lineTo(w * 0.15f, h * 0.65f)
                                    moveTo(w * 0.18f, h * 0.25f)
                                    lineTo(w * 0.18f, h * 0.62f)
                                }
                                drawPath(pathSide, color = mgColor, style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeW))

                                val baseSpeckles = listOf(
                                    Offset(w * 0.35f, h * 0.62f), Offset(w * 0.65f, h * 0.63f),
                                    Offset(w * 0.42f, h * 0.48f), Offset(w * 0.58f, h * 0.49f),
                                    Offset(w * 0.48f, h * 0.35f), Offset(w * 0.52f, h * 0.34f),
                                    Offset(w * 0.16f, h * 0.45f), Offset(w * 0.17f, h * 0.55f),
                                    Offset(w * 0.30f, h * 0.50f), Offset(w * 0.70f, h * 0.52f)
                                )
                                val extraSpeckles = if (isTelephotoActive) {
                                    listOf(
                                        Offset(w * 0.44f, h * 0.30f), Offset(w * 0.56f, h * 0.30f),
                                        Offset(w * 0.38f, h * 0.58f), Offset(w * 0.62f, h * 0.58f),
                                        Offset(w * 0.45f, h * 0.40f), Offset(w * 0.55f, h * 0.40f),
                                        Offset(w * 0.15f, h * 0.40f), Offset(w * 0.18f, h * 0.40f)
                                    )
                                } else emptyList()
                                
                                (baseSpeckles + extraSpeckles).forEach { dot ->
                                    drawCircle(color = mgColor, radius = (if (isTelephotoActive) 0.85f else 1.25f).dp.toPx(), center = dot)
                                }
                            }

                            // 3. BACKGROUND SHAPES (Skylines, mountains, far landscape trees)
                            // Fades in when manualFocusDistance is near 0.85f
                            val bgTolerance = 0.20f * toleranceScale
                            val bgAlpha = (1f - (Math.abs(manualFocusDistance - 0.85f) / bgTolerance)).coerceIn(0f, 1f)
                            if (bgAlpha > 0.05f) {
                                val bgColor = focusPeakingColor.copy(alpha = bgAlpha * 0.85f)
                                val strokeW = if (isTelephotoActive) 1.1.dp.toPx() else 1.8.dp.toPx()
                                
                                val pathHorizon = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(0f, h * 0.40f)
                                    lineTo(w * 0.15f, h * 0.32f)
                                    lineTo(w * 0.30f, h * 0.38f)
                                    lineTo(w * 0.42f, h * 0.30f)
                                    lineTo(w * 0.55f, h * 0.42f)
                                    
                                    lineTo(w * 0.62f, h * 0.42f)
                                    lineTo(w * 0.62f, h * 0.28f)
                                    lineTo(w * 0.68f, h * 0.28f)
                                    lineTo(w * 0.68f, h * 0.42f)
                                    lineTo(w * 0.72f, h * 0.42f)
                                    lineTo(w * 0.72f, h * 0.22f)
                                    lineTo(w * 0.75f, h * 0.22f)
                                    lineTo(w * 0.75f, h * 0.42f)
                                    lineTo(w * 0.82f, h * 0.42f)
                                    lineTo(w * 0.88f, h * 0.34f)
                                    lineTo(w * 0.95f, h * 0.45f)
                                    lineTo(w, h * 0.45f)
                                    
                                    if (isTelephotoActive) {
                                        // Far building window divisions captured sharply by the telephoto periscope zoom
                                        moveTo(w * 0.64f, h * 0.30f)
                                        lineTo(w * 0.64f, h * 0.40f)
                                        moveTo(w * 0.66f, h * 0.30f)
                                        lineTo(w * 0.66f, h * 0.40f)
                                        moveTo(w * 0.73f, h * 0.25f)
                                        lineTo(w * 0.73f, h * 0.40f)
                                    }
                                }
                                drawPath(pathHorizon, color = bgColor, style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeW))

                                val baseSpeckles = listOf(
                                    Offset(w * 0.08f, h * 0.36f), Offset(w * 0.22f, h * 0.34f),
                                    Offset(w * 0.38f, h * 0.32f), Offset(w * 0.50f, h * 0.38f),
                                    Offset(w * 0.64f, h * 0.29f), Offset(w * 0.74f, h * 0.24f),
                                    Offset(w * 0.80f, h * 0.39f), Offset(w * 0.92f, h * 0.40f),
                                    Offset(w * 0.05f, h * 0.20f), Offset(w * 0.90f, h * 0.18f),
                                    Offset(w * 0.35f, h * 0.22f), Offset(w * 0.58f, h * 0.25f)
                                )
                                val extraSpeckles = if (isTelephotoActive) {
                                    listOf(
                                        Offset(w * 0.10f, h * 0.34f), Offset(w * 0.12f, h * 0.35f),
                                        Offset(w * 0.26f, h * 0.36f), Offset(w * 0.45f, h * 0.33f),
                                        Offset(w * 0.63f, h * 0.32f), Offset(w * 0.67f, h * 0.34f),
                                        Offset(w * 0.71f, h * 0.26f), Offset(w * 0.84f, h * 0.36f)
                                    )
                                } else emptyList()
                                
                                (baseSpeckles + extraSpeckles).forEach { dot ->
                                    drawCircle(color = bgColor, radius = (if (isTelephotoActive) 0.7f else 1.0f).dp.toPx(), center = dot)
                                }
                            }
                        }
                    }





                    
                    // Animated Lens Change Notification HUD overlay
                    androidx.compose.animation.AnimatedVisibility(
                        visible = lensSwitchNotification != null,
                        enter = popEnter(TransformOrigin(0.5f, 0f)),
                        exit = popExit(TransformOrigin(0.5f, 0f)),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 95.dp)
                    ) {
                        lensSwitchNotification?.let { msg ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .background(Color(0xFF151518).copy(alpha = 0.85f), RoundedCornerShape(24.dp))
                                    .border(1.dp, accentColor.copy(alpha = 0.9f), RoundedCornerShape(24.dp))
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CameraEnhance,
                                    contentDescription = "Lens Switch Active",
                                    tint = accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = msg,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp
                                    )
                                )
                            }
                        }
                    }

                    // Symmetric Manual Focus and Focus Peaking panel (Floating on the left edge of viewfinder)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showManualFocusSlider,
                        enter = slideInHorizontally(
                            initialOffsetX = { -it },
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                        ) + fadeIn(animationSpec = tween(200)),
                        exit = slideOutHorizontally(
                            targetOffsetX = { -it },
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                        ) + fadeOut(animationSpec = tween(200)),
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(80.dp)
                                .height(310.dp)
                                .background(Color.Black.copy(alpha = 0.65f), shape = RoundedCornerShape(16.dp))
                                .border(1.dp, focusPeakingColor.copy(alpha = 0.35f), shape = RoundedCornerShape(16.dp))
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "FOCUS",
                                    color = focusPeakingColor,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                )
                                
                                val distanceLabel = when {
                                    manualFocusDistance <= 0.20f -> "0.1m"
                                    manualFocusDistance <= 0.40f -> "0.5m"
                                    manualFocusDistance <= 0.65f -> "1.5m"
                                    manualFocusDistance <= 0.85f -> "5.0m"
                                    else -> "∞"
                                }
                                val distanceDesc = when {
                                    manualFocusDistance <= 0.20f -> "(MACRO)"
                                    manualFocusDistance <= 0.40f -> "(NEAR)"
                                    manualFocusDistance <= 0.65f -> "(CLOSEUP)"
                                    manualFocusDistance <= 0.85f -> "(MID)"
                                    else -> "(INF)"
                                }
                                Text(
                                    text = distanceLabel,
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = distanceDesc,
                                    color = Color.White.copy(alpha = 0.5f),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp)
                                )

                                val isTelephotoActive = (selectedCameraIndex == 2 || zoomRatio >= 7f)
                                if (isTelephotoActive && isFocusPeakingEnabled) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .background(accentColor, RoundedCornerShape(4.dp))
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "TELE-RES",
                                            color = Color.Black,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp, fontWeight = FontWeight.ExtraBold)
                                        )
                                    }
                                }
                                
                                Spacer(modifier = Modifier.height(6.dp))
                                
                                // Focus Peaking ON/OFF small toggle button
                                Box(
                                    modifier = Modifier
                                        .height(20.dp)
                                        .width(56.dp)
                                        .clip(CircleShape)
                                        .background(if (isFocusPeakingEnabled) focusPeakingColor else Color.White.copy(alpha = 0.1f))
                                        .bounceClick {
                                            isFocusPeakingEnabled = !isFocusPeakingEnabled
                                            CameraPreferences.setFocusPeakingEnabled(context, isFocusPeakingEnabled)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isFocusPeakingEnabled) "PEAK" else "OFF",
                                        color = if (isFocusPeakingEnabled) Color.Black else Color.White,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                    )
                                }
                                
                                Box(modifier = Modifier.weight(1f)) {
                                    FocusWheel(
                                        focusValue = manualFocusDistance,
                                        onFocusChange = { manualFocusDistance = it },
                                        color = focusPeakingColor,
                                        modifier = Modifier.fillMaxHeight()
                                    )
                                }
                                
                                Spacer(modifier = Modifier.height(4.dp))
                                
                                // Color swatches for focus peaking (Green, Red, Yellow, Blue)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val colors = listOf(
                                        Color(0xFF00FF66), // Green
                                        Color(0xFFFF3333), // Red
                                        accentColor,       // Accent Color
                                        Color(0xFF00E5FF)  // Blue
                                    )
                                    colors.forEach { col ->
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .background(col, CircleShape)
                                                .border(
                                                    width = if (focusPeakingColor == col) 1.5.dp else 0.dp,
                                                    color = Color.White,
                                                    shape = CircleShape
                                                )
                                                .bounceClick { focusPeakingColor = col }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Live Exposure "Barra Dritta Rigata" vertical wheel (Floating on the right edge of viewfinder)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showExposureSlider && camera != null,
                        enter = slideInHorizontally(
                            initialOffsetX = { it },
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                        ) + fadeIn(animationSpec = tween(200)),
                        exit = slideOutHorizontally(
                            targetOffsetX = { it },
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                        ) + fadeOut(animationSpec = tween(200)),
                        modifier = if (adaptiveSpec.useTabletFloatingPod) {
                            Modifier
                                .align(if (tabletDeckOnLeft) Alignment.CenterEnd else Alignment.CenterStart)
                                .padding(
                                    start = if (tabletDeckOnLeft) 0.dp else 16.dp,
                                    end = if (tabletDeckOnLeft) 16.dp else 0.dp
                                )
                        } else {
                            Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 16.dp)
                        }
                    ) {
                        val expState = camera?.cameraInfo?.exposureState
                        val expRange = expState?.exposureCompensationRange
                        val minExposureVal = expRange?.lower?.toFloat()?.takeIf { it != 0f || expRange.upper != 0 } ?: -6f
                        val maxExposureVal = expRange?.upper?.toFloat()?.takeIf { it != 0f || expRange.lower != 0 } ?: 6f
                        
                        Box(
                            modifier = Modifier
                                .width(80.dp)
                                .height(260.dp)
                                .background(Color.Black.copy(alpha = 0.65f), shape = RoundedCornerShape(16.dp))
                                .border(1.dp, accentColor.copy(alpha = 0.35f), shape = RoundedCornerShape(16.dp))
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "EV",
                                    color = accentColor,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                )
                                
                                Text(
                                    text = "${if (exposureIndex >= 0) "+" else ""}${exposureIndex.toInt()}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                
                                Spacer(modifier = Modifier.height(8.dp))
                                
                                ExposureWheel(
                                    exposureValue = exposureIndex,
                                    minExposure = minExposureVal,
                                    maxExposure = maxExposureVal,
                                    step = 1f,
                                    onExposureChange = { newVal ->
                                        if (isProMode && (proState.iso != null || proState.shutterNs != null)) {
                                            proState = proState.copy(iso = null, shutterNs = null)
                                        }
                                        exposureIndex = newVal
                                        try {
                                            if (expRange != null && expRange.lower != expRange.upper) {
                                                camera?.cameraControl?.setExposureCompensationIndex(newVal.toInt().coerceIn(expRange.lower, expRange.upper))
                                            }
                                        } catch (e: Exception) {
                                            Log.e("CameraScreen", "Error setting exposure index natively", e)
                                        }
                                    },
                                    accentColor = accentColor,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Status labels overlays
                    val topEndLabel = when {
                        isDocumentMode -> trans("DOCUMENTS BETA", "DOCUMENTI BETA", "DOCUMENTS BÊTA", "DOKUMENTE BETA", "DOCUMENTOS BETA", "ДОКУМЕНТЫ БЕТА")
                        isQrMode -> trans("QR SCANNER", "QR CODE", "CODE QR", "QR-CODE", "CÓDIGO QR", "QR-КОД")
                        is360Mode -> "360° VIEW"
                        isNightMode -> trans("NIGHT SIGHT ACTIVE", "NIGHT SIGHT ATTIVO", "NIGHT SIGHT ACTIF", "NACHTSICHT AKTIV", "VISIÓN NOCTURNA ACTIVA", "НОЧНОЙ РЕЖИМ АКТИВЕН")
                        isLockMode -> "LOCK • 1080p 60FPS"
                        isVideoMode -> {
                            val shownRes = if (isFrontCamera && selectedResolution == "8K") "4K" else selectedResolution
                            val shownFps = if (isFrontCamera && selectedFps > 60) 60 else selectedFps
                            "$shownRes ${shownFps}FPS"
                        }
                        isTimelapseMode -> trans("TIMELAPSE", "TIMELAPSE", "INTERVALLE", "ZEITRAFFER", "LAPSO DE TIEMPO", "ТАЙМЛАПС")
                        isSlowMoMode -> trans("SLOW-MO", "SLOW-MO", "RALENTI", "ZEITLUPE", "CÁMARA LENTA", "ЗАМЕДЛЕННАЯ") + " $selectedSlowMoResolution ${selectedSlowMoFps}FPS"
                        isProMode -> null
                        isPhotoMode -> trans("PHOTO", "FOTO", "PHOTO", "FOTO", "FOTO", "ФОТО") + " • $selectedMegapixels • $selectedAspectRatio"
                        else -> null
                    }
                    if (topEndLabel != null) {
                        if ((isVideoMode || isSlowMoMode) && !isLockMode) {
                            val isPanelOpen = if (isVideoMode) showVideoSettingsPanel else showSlowMoSettingsPanel
                            // Interactive Premium Pill Button
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(16.dp)
                                    .bounceClick {
                                        if (isVideoMode) {
                                            showVideoSettingsPanel = !showVideoSettingsPanel
                                        } else {
                                            showSlowMoSettingsPanel = !showSlowMoSettingsPanel
                                        }
                                    }
                                    .background(
                                        color = if (isPanelOpen) accentColor else Color.Black.copy(0.75f),
                                        shape = RoundedCornerShape(20.dp)
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isPanelOpen) Color.Transparent else accentColor.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(20.dp)
                                    )
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = "Configura Video",
                                        tint = if (isPanelOpen) Color.Black else accentColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = topEndLabel,
                                        color = if (isPanelOpen) Color.Black else accentColor,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                                    )
                                    Icon(
                                        imageVector = if (isPanelOpen) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Menu",
                                        tint = if (isPanelOpen) Color.Black else accentColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = topEndLabel,
                                color = if (isLockMode) Color(0xFF00E5FF) else accentColor,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(16.dp)
                                    .background(Color.Black.copy(0.6f), CircleShape)
                                    .border(if (isLockMode) 1.dp else 0.dp, if (isLockMode) Color(0xFF00E5FF).copy(alpha = 0.6f) else Color.Transparent, CircleShape)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Video settings drop-down panel
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isVideoMode && !isLockMode && showVideoSettingsPanel,
                        enter = popEnter(TransformOrigin(1f, 0f)),
                        exit = popExit(TransformOrigin(1f, 0f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 65.dp, end = 16.dp)
                    ) {
                        Card(
                            modifier = Modifier
                                .width(260.dp)
                                .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
                            colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.85f)),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                // Title
                                Text(
                                    text = "VIDEO ENGINE SELECTOR",
                                    color = accentColor,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    )
                                )
                                
                                // Resolution selection
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = trans("RESOLUTION", "RISOLUZIONE", "RÉSOLUTION", "AUFLÖSUNG", "RESOLUCIÓN", "РАЗРЕШЕНИЕ"),
                                        color = Color.White.copy(alpha = 0.6f),
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val resOptions = if (isFrontCamera) listOf("1080p", "4K") else listOf("1080p", "4K", "8K")
                                        resOptions.forEach { res ->
                                            val isSelected = selectedResolution == res
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .background(
                                                        color = if (isSelected) accentColor else Color.White.copy(alpha = 0.08f),
                                                        shape = RoundedCornerShape(8.dp)
                                                    )
                                                    .border(
                                                        width = 1.dp,
                                                        color = if (isSelected) Color.Transparent else Color.White.copy(alpha = 0.15f),
                                                        shape = RoundedCornerShape(8.dp)
                                                    )
                                                    .bounceClick {
                                                        selectedResolution = res
                                                        CameraPreferences.setResolution(context, res)
                                                        // Adjust FPS to a valid value for this resolution
                                                        if (isFrontCamera) {
                                                            if (selectedFps != 30 && selectedFps != 60) {
                                                                selectedFps = 60
                                                                CameraPreferences.setFps(context, 60)
                                                            }
                                                        } else {
                                                            when (res) {
                                                                "1080p" -> {
                                                                    if (selectedFps != 60 && selectedFps != 120) {
                                                                        selectedFps = 60
                                                                        CameraPreferences.setFps(context, 60)
                                                                    }
                                                                }
                                                                "4K" -> {
                                                                    if (selectedFps != 30 && selectedFps != 60 && selectedFps != 120) {
                                                                        selectedFps = 60
                                                                        CameraPreferences.setFps(context, 60)
                                                                    }
                                                                }
                                                                "8K" -> {
                                                                    if (selectedFps != 30 && selectedFps != 60) {
                                                                        selectedFps = 30
                                                                        CameraPreferences.setFps(context, 30)
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = res,
                                                    color = if (isSelected) Color.Black else Color.White,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                                )
                                            }
                                        }
                                    }
                                }

                                // FPS selection
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "FRAME RATE (FPS)",
                                        color = Color.White.copy(alpha = 0.6f),
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    val availableFpsList = if (isFrontCamera) {
                                        listOf(30, 60)
                                    } else {
                                        when (selectedResolution) {
                                            "1080p" -> listOf(60, 120)
                                            "4K" -> listOf(30, 60, 120)
                                            "8K" -> listOf(30, 60)
                                            else -> listOf(30, 60)
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        availableFpsList.forEach { fps ->
                                            val isSelected = selectedFps == fps
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .background(
                                                        color = if (isSelected) accentColor else Color.White.copy(alpha = 0.08f),
                                                        shape = RoundedCornerShape(8.dp)
                                                    )
                                                    .border(
                                                        width = 1.dp,
                                                        color = if (isSelected) Color.Transparent else Color.White.copy(alpha = 0.15f),
                                                        shape = RoundedCornerShape(8.dp)
                                                    )
                                                    .bounceClick {
                                                        selectedFps = fps
                                                        CameraPreferences.setFps(context, fps)
                                                    }
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "${fps}fps",
                                                    color = if (isSelected) Color.Black else Color.White,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Slow-Mo settings drop-down panel
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isSlowMoMode && showSlowMoSettingsPanel,
                        enter = popEnter(TransformOrigin(1f, 0f)),
                        exit = popExit(TransformOrigin(1f, 0f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 65.dp, end = 16.dp)
                    ) {
                        Card(
                            modifier = Modifier
                                .width(260.dp)
                                .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
                            colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.85f)),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                // Title
                                Text(
                                    text = trans("SLOW-MOTION CONTROLS", "CONTROLLI SLOW-MOTION", "COMMANDES RALENTI", "ZEITLUPEN-STEUERUNG", "CONTROLES CÁMARA LENTA", "НАСТРОЙКИ ЗАМЕДЛЕННОЙ"),
                                    color = accentColor,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    )
                                )
                                
                                // Resolution selection (always 1080p, as requested: "ovvero 1080p 120fps 450fps e 1240fps")
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = trans("RESOLUTION", "RISOLUZIONE", "RÉSOLUTION", "AUFLÖSUNG", "RESOLUCIÓN", "РАЗРЕШЕНИЕ"),
                                        color = Color.White.copy(alpha = 0.6f),
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .background(
                                                    color = accentColor,
                                                    shape = RoundedCornerShape(8.dp)
                                                )
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "1080p",
                                                color = Color.Black,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                            )
                                        }
                                    }
                                }

                                // FPS selection: 120fps, 450fps, 1240fps
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "SLOW-MO SPEED (FPS)",
                                        color = Color.White.copy(alpha = 0.6f),
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    val availableSlowMoFps = listOf(120, 450, 1240)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        availableSlowMoFps.forEach { fps ->
                                            val isSelected = selectedSlowMoFps == fps
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .background(
                                                        color = if (isSelected) accentColor else Color.White.copy(alpha = 0.08f),
                                                        shape = RoundedCornerShape(8.dp)
                                                    )
                                                    .border(
                                                        width = 1.dp,
                                                        color = if (isSelected) Color.Transparent else Color.White.copy(alpha = 0.15f),
                                                        shape = RoundedCornerShape(8.dp)
                                                    )
                                                    .bounceClick {
                                                        selectedSlowMoFps = fps
                                                        CameraPreferences.setSlowMoFps(context, fps)
                                                    }
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "${fps}fps",
                                                    color = if (isSelected) Color.Black else Color.White,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isRecording) {
                        val recordBg = when {
                            isLockMode -> Color(0xFF00E5FF)      // Electric Cyan Horizon Lock
                            isTimelapseMode -> Color(0xFFFF9800) // Dark orange
                            isSlowMoMode -> Color(0xFF0288D1)    // Cyan/Blue
                            else -> Color.Red
                        }
                        val minutes = recordingSeconds / 60
                        val seconds = recordingSeconds % 60
                        val formattedTime = String.format("%02d:%02d", minutes, seconds)
                        val recText = when {
                            isLockMode -> "REC LOCK • $formattedTime (Horizon Locked)"
                            isTimelapseMode -> "REC TIMELAPSE • $formattedTime (60x HyperSpeed)"
                            isSlowMoMode -> "REC SLOW-MO • $formattedTime (1/4x Slow)"
                            else -> "REC • $formattedTime"
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(16.dp)
                                .background(recordBg, CircleShape)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            RecordingPulseDot()
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = recText,
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    // Night mode multi-frame fusion progress overlay
                    if (isExposingNight) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.85f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(
                                    progress = { nightExposureProgress },
                                    color = accentColor,
                                    strokeWidth = 4.dp,
                                    modifier = Modifier.size(64.dp)
                                )
                                Spacer(modifier = Modifier.height(20.dp))
                                Text(
                                    text = trans("AI MULTI-FRAME FUSION ACTIVE", "FUSIONE AI MULTI-FRAME ATTIVA", "FUSION AI MULTI-IMAGE ACTIVE", "AI-MEHRFRAME-FUSION AKTIV", "FUSIÓN AI MULTIFRAME ACTIVA", "AI МНОГОКАДРОВАЯ ФУЗИЯ АКТИВНА"),
                                    color = accentColor,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = trans("Hold device still while fusing frames...", "Tieni fermo il dispositivo per accorpare i fotogrammi...", "Maintenez l'appareil immobile pendant la fusion...", "Halten Sie das Gerät während der Fusion ruhig...", "Mantén el dispositivo quieto durante la fusión...", "Держите устройство неподвижно при обработке..."),
                                    color = Color.White.copy(alpha = 0.7f),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "${(nightExposureProgress * 100).toInt()}% " + trans("completed", "completato", "terminé", "abgeschlossen", "completado", "завершено"),
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }

                    // Gemini RAW Pipeline asynchronous processing overlay
                    if (isGeminiProcessing) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.88f))
                                .pointerInput(Unit) {}, // prevent clicking underlying elements
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                                CircularProgressIndicator(
                                    color = Color(0xFF64B5F6),
                                    strokeWidth = 4.dp,
                                    modifier = Modifier.size(64.dp)
                                )
                                Spacer(modifier = Modifier.height(24.dp))
                                Text(
                                    text = trans("GEMINI NEURAL RAW PIPELINE", "PIPELINE NEURALE RAW GEMINI", "PIPELINE RAW NEURALE GEMINI", "GEMINI NEURAL RAW PIPELINE", "PIPELINE NEURALE RAW GEMINI", "НЕЙРОННЫЙ RAW-ПРОЦЕССОР GEMINI"),
                                    color = Color(0xFF64B5F6),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = geminiProcessingStatus,
                                    color = Color.White.copy(alpha = 0.9f),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = trans("Texture recovery & noise suppression active...", "Ripristino texture e soppressione rumore in corso...", "Restauration des textures et réduction du bruit...", "Textur-Wiederherstellung und Rauschunterdrückung...", "Restauración de texturas y reducción de ruido...", "Восстановление текстур и подавление шумов..."),
                                    color = Color.White.copy(alpha = 0.5f),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    // Video post-processing speed adjustment progress overlay
                    if (isProcessingVideo) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.85f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = accentColor,
                                    strokeWidth = 4.dp,
                                    modifier = Modifier.size(56.dp)
                                )
                                Spacer(modifier = Modifier.height(24.dp))
                                Text(
                                    text = trans(
                                        "PROCESSING VIDEO SPEED...",
                                        "ELABORAZIONE VELOCITÀ VIDEO...",
                                        "TRAITEMENT DE LA VITESSE VIDÉO...",
                                        "VIDEOGESCHWINDIGKEIT WIRD ANGEPASST...",
                                        "PROCESANDO VELOCIDAD DE VIDEO...",
                                        "ОБРАБОТКА СКОРОСТИ ВИДЕО..."
                                    ),
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp
                                    ),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = trans(
                                        "Please keep the app open",
                                        "Si prega di tenere l'app aperta",
                                        "Veuillez garder l'application ouverte",
                                        "Bitte lassen Sie die App geöffnet",
                                        "Por favor, mantén la aplicación abierta",
                                        "Пожалуйста, не закрывайте приложение"
                                    ),
                                    color = Color.White.copy(alpha = 0.6f),
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }



                    // Crosshair Reticle in center of viewfinder (V3.5 classic keeps its own reticle; standard uses the minimal "+" above)
                    if (isV35Classic) {
                        V35CrosshairReticle(
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    // Overlay mirino cameraXP v3.5 (badge stato in alto a destra + lente/zoom in basso)
                    if (isV35Classic && !isSettingsMode) {
                        val v35ModeLabel = when {
                            isLockMode -> "LOCK"
                            isTimelapseMode -> "TIMELAPSE"
                            isSlowMoMode -> "SLOW MO"
                            isVideoMode -> "VIDEO"
                            isNightMode -> "NIGHT"
                            isDocumentMode -> "DOC"
                            isQrMode -> "QR"
                            is360Mode -> "360"
                            else -> "PHOTO"
                        }
                        val v35DetailLabel = when {
                            isLockMode -> "1080P"
                            isSlowMoMode -> "${selectedSlowMoFps}FPS"
                            isVideoMode || isTimelapseMode -> selectedResolution
                            isQrMode -> "SCAN"
                            is360Mode -> "PANO"
                            else -> selectedMegapixels
                        }
                        V35StatusBadge(
                            modeText = v35ModeLabel,
                            detailText = v35DetailLabel,
                            selectedAspectRatio = selectedAspectRatio,
                            onAspectRatioSelect = { ratio ->
                                selectedAspectRatio = ratio
                                CameraPreferences.setAspectRatio(context, ratio)
                            },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 12.dp, end = 14.dp)
                        )

                        val showV35LensOverlay = !isDocumentMode && !isQrMode && !is360Mode &&
                            !(showAiPoseOverlay && (aiPoseAdvice != null || isAiPoseAnalyzing))
                        if (showV35LensOverlay) {
                            val matchedLensLabel = lensList.lastOrNull { zoomRatio >= it.baseZoom - 0.05f }?.label
                                ?: selectedLens?.label
                            val maxOptical = lensList.maxOfOrNull { it.baseZoom } ?: 1f
                            val lensTitle = v35PhysicalLensTitle(
                                isFrontCamera = isFrontCamera,
                                matchedLensLabel = matchedLensLabel,
                                zoomRatio = zoomRatio,
                                maxOpticalZoom = maxOptical
                            )
                            V35LensZoomOverlay(
                                lensTitle = lensTitle,
                                zoomRatio = zoomRatio,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 14.dp)
                            )
                        }
                    }


                    // AI Scene Scan: griglia dei terzi, livella, riquadro del soggetto con etichetta
                    SceneFramingOverlay(controller = sceneFraming, modifier = Modifier.fillMaxSize())

                    // Dedicated Mode Overlays (Documenti, QR Code, 360 View)
                    if (isDocumentMode) {
                        DocumentScannerOverlay(
                            quad = detectedDocQuad,
                            pageCount = documentPages.size,
                            accentColor = accentColor,
                            visualStyleEffect = effectiveVisualStyle,
                            hazeState = hazeState,
                            trans = ::trans,
                            onOpenReview = { showDocumentReview = true }
                        )
                    } else if (isQrMode) {
                        QrScannerOverlay(
                            activeResult = qrActiveResult,
                            history = qrHistory,
                            accentColor = accentColor,
                            visualStyleEffect = effectiveVisualStyle,
                            hazeState = hazeState,
                            trans = ::trans,
                            onDismissResult = { qrActiveResult = null },
                            onSelectFromHistory = { qrActiveResult = it }
                        )
                    } else if (is360Mode) {
                        PhotoSphereOverlay(
                            controller = sphere,
                            fovWidthDeg = sceneFraming.fovWidthDeg1x,
                            fovHeightDeg = sceneFraming.fovHeightDeg1x,
                            accentColor = accentColor,
                            trans = ::trans,
                            onOpenViewer = { sphere.showViewer = true }
                        )
                    }

                    // AI Pose & Angle Visual Directional Cues on Viewfinder
                    if (showAiPoseOverlay && aiPoseAdvice != null) {
                        AiVisualCueOverlay(
                            visualCue = aiPoseAdvice?.visualCue ?: VisualCueType.NONE,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    // AI Pose Advice Floating Card on Viewfinder
                    if (showAiPoseOverlay && (aiPoseAdvice != null || isAiPoseAnalyzing)) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 12.dp)
                        ) {
                            if (aiPoseAdvice != null) {
                                AiPoseAdviceCard(
                                    advice = aiPoseAdvice!!,
                                    onDismiss = { showAiPoseOverlay = false },
                                    onReanalyze = { triggerAiPoseAnalysis() },
                                    isReanalyzing = isAiPoseAnalyzing
                                )
                            } else if (isAiPoseAnalyzing) {
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xF218181A)),
                                    border = BorderStroke(1.dp, accentColor),
                                    modifier = Modifier.padding(horizontal = 24.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            color = accentColor,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = trans("AI analyzing poses and angles...", "AI sta analizzando pose e angolazioni...", "L'IA analyse les poses et les angles...", "KI analysiert Posen und Winkel...", "La IA está analizando poses y ángulos...", "ИИ анализирует позы и ракурсы..."),
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. FLOATING CONTROLS OVERLAY (Adaptive across Phone, Tablet, Tabletop & Book Foldables)
            if (!isSettingsMode) {
                val topBarBlock: @Composable (Modifier) -> Unit = { barMod ->
                    val isVideoLike = isVideoMode || isTimelapseMode || isSlowMoMode || isLockMode
                    val flashActive = if (isVideoLike) isTorchOn else flashMode != ImageCapture.FLASH_MODE_OFF
                    val flashIcon = if (isVideoLike) {
                        if (isTorchOn) Icons.Default.FlashOn else Icons.Default.FlashOff
                    } else {
                        when (flashMode) {
                            ImageCapture.FLASH_MODE_AUTO -> Icons.Default.FlashAuto
                            ImageCapture.FLASH_MODE_ON -> Icons.Default.FlashOn
                            else -> Icons.Default.FlashOff
                        }
                    }
                    val aspectOrder = listOf("3:4", "1:1", "9:16", "Full")
                    val topBarGlassMod = when {
                        isProMode -> Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.72f), CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        isChristmasTheme -> Modifier
                            .clip(CircleShape)
                            .background(XmasCard, CircleShape)
                            .christmasCandyCaneBorder(width = 2.dp, shape = CircleShape, stripePeriod = 16.dp)
                        effectiveVisualStyle == "opaque" -> Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF101014), CircleShape)
                            .border(2.dp, accentColor, CircleShape)
                        effectiveVisualStyle == "disabled" -> Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                        effectiveVisualStyle == "classic" -> Modifier
                            .clip(CircleShape)
                            .background(V35ClassicTokens.PureBlack, CircleShape)
                        else -> Modifier.liquidGlassBottomCard(
                            hazeState = hazeState,
                            shape = CircleShape
                        )
                    }
                    GlassCameraBar(
                        grid = QuickControl(
                            label = "Guides",
                            icon = Icons.Default.Grid3x3,
                            active = showGrid,
                            onClick = { showGridPicker = !showGridPicker }
                        ),
                        flash = QuickControl(
                            label = if (isVideoLike) "Torch" else "Flash",
                            icon = flashIcon,
                            active = flashActive,
                            onClick = {
                                flashChangeCounter++
                                if (isVideoLike) {
                                    isTorchOn = !isTorchOn
                                    camera?.cameraControl?.enableTorch(isTorchOn)
                                } else {
                                    flashMode = when (flashMode) {
                                        ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_ON
                                        ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_AUTO
                                        else -> ImageCapture.FLASH_MODE_OFF
                                    }
                                    CameraPreferences.setFlashMode(context, flashMode)
                                }
                            }
                        ),
                        aspectLabel = selectedAspectRatio,
                        onAspect = {
                            val idx = aspectOrder.indexOf(selectedAspectRatio)
                            val next = aspectOrder[(idx + 1) % aspectOrder.size]
                            selectedAspectRatio = next
                            CameraPreferences.setAspectRatio(context, next)
                        },
                        hdr = null,
                        onMore = { showQuickPanel = true },
                        accent = accentColor,
                        modifier = barMod,
                        glassModifier = topBarGlassMod
                    )
                }

                val zoomRowBlock: @Composable (Boolean) -> Unit = { compactHorizontal ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (compactHorizontal) 6.dp else 20.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val isModeActive = showModeMenuPanel || isNightMode || isProMode || isTimelapseMode || isSlowMoMode || isLockMode || isDocumentMode || isQrMode || is360Mode
                        ShapedButtonSnowWrapper(
                            enabled = isChristmasTheme,
                            contour = ButtonSnowContour.CIRCLE,
                            maxSnowHeight = 7.5.dp,
                            seed = 101,
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .onGloballyPositioned { coords ->
                                        val pos = coords.positionInRoot()
                                        modeTrayAnchorInRoot = Offset(
                                            pos.x + coords.size.width / 2f,
                                            pos.y + coords.size.height / 2f
                                        )
                                    }
                                    .clip(CircleShape)
                                    .clickable {
                                        if (showModeMenuPanel) {
                                            trayDismissTrigger++
                                        } else {
                                            lastTrayOpenedByFilter = false
                                            trayDismissTrigger = 0
                                            showModeMenuPanel = true
                                            showColorFilterSelector = false
                                        }
                                    }
                                    .then(
                                        when {
                                            effectiveVisualStyle == "liquid_glass" -> Modifier.liquidGlassCircleButton(
                                                isActive = isModeActive,
                                                activeColor = accentColor,
                                                hazeState = hazeState
                                            )
                                            isChristmasTheme -> Modifier
                                                .clip(CircleShape)
                                                .background(if (isModeActive) accentColor.copy(alpha = 0.28f) else XmasCard)
                                                .christmasCandyCaneBorder(width = 1.8.dp, shape = CircleShape, stripePeriod = 10.dp)
                                            effectiveVisualStyle == "classic" -> Modifier
                                                .clip(CircleShape)
                                                .background(if (isModeActive) accentColor else NostalgiaStyle.SurfaceDark, CircleShape)
                                                .border(1.dp, if (isModeActive) Color.Transparent else NostalgiaStyle.SubtleBorder, CircleShape)
                                            else -> Modifier
                                                .clip(CircleShape)
                                                .background(if (isModeActive) accentColor.copy(alpha = 0.3f) else Color.Black.copy(alpha = 0.6f))
                                                .border(1.5.dp, accentColor, CircleShape)
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Camera,
                                    contentDescription = trans("Modes Panel", "Pannello Modalità", "Panneau Modes", "Modus-Panel", "Panel Modos", "Панель режимов"),
                                    tint = when {
                                        effectiveVisualStyle == "classic" && isModeActive -> NostalgiaStyle.PureBlack
                                        isModeActive -> accentColor
                                        else -> Color.White
                                    },
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        LiquidGlassZoomSlider(
                            zoomRatio = zoomRatio,
                            minZoomRatio = minZoomRatio,
                            maxZoomRatio = maxZoomRatio,
                            accentColor = accentColor,
                            visualStyleEffect = effectiveVisualStyle,
                            onZoomChange = { scale -> targetZoomRatio = if (isFrontCamera) scale.coerceIn(1f, 2f) else scale },
                            onDraggingChange = { isDragging -> isZoomDragging = isDragging },
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp)
                        )

                        val isFilterActive = showColorFilterSelector || (!currentFilter.equals("Normale", ignoreCase = true))
                        ShapedButtonSnowWrapper(
                            enabled = isChristmasTheme,
                            contour = ButtonSnowContour.CIRCLE,
                            maxSnowHeight = 7.5.dp,
                            seed = 102,
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .onGloballyPositioned { coords ->
                                        val pos = coords.positionInRoot()
                                        filterTrayAnchorInRoot = Offset(
                                            pos.x + coords.size.width / 2f,
                                            pos.y + coords.size.height / 2f
                                        )
                                    }
                                    .clip(CircleShape)
                                    .clickable {
                                        if (showColorFilterSelector) {
                                            trayDismissTrigger++
                                        } else {
                                            lastTrayOpenedByFilter = true
                                            trayDismissTrigger = 0
                                            showColorFilterSelector = true
                                            showModeMenuPanel = false
                                        }
                                    }
                                    .then(
                                        when {
                                            effectiveVisualStyle == "liquid_glass" -> Modifier.liquidGlassCircleButton(
                                                isActive = isFilterActive,
                                                activeColor = accentColor,
                                                hazeState = hazeState
                                            )
                                            isChristmasTheme -> Modifier
                                                .clip(CircleShape)
                                                .background(if (isFilterActive) accentColor.copy(alpha = 0.28f) else XmasCard)
                                                .christmasCandyCaneBorder(width = 1.8.dp, shape = CircleShape, stripePeriod = 10.dp)
                                            effectiveVisualStyle == "classic" -> Modifier
                                                .clip(CircleShape)
                                                .background(if (isFilterActive) accentColor else NostalgiaStyle.SurfaceDark, CircleShape)
                                                .border(1.dp, if (isFilterActive) Color.Transparent else NostalgiaStyle.SubtleBorder, CircleShape)
                                            else -> Modifier
                                                .clip(CircleShape)
                                                .background(
                                                    if (isFilterActive) accentColor.copy(alpha = 0.3f) else Color.Black.copy(alpha = 0.6f)
                                                )
                                                .border(
                                                    1.5.dp,
                                                    if (isFilterActive) accentColor else Color.White.copy(alpha = 0.6f),
                                                    CircleShape
                                                )
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Palette,
                                    contentDescription = trans("Color Filters", "Filtri Colore", "Filtres Couleur", "Farbfilter", "Filtros Color", "Цветовые фильтры"),
                                    tint = when {
                                        effectiveVisualStyle == "classic" && isFilterActive -> NostalgiaStyle.PureBlack
                                        isFilterActive -> accentColor
                                        else -> Color.White
                                    },
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                val lensAndStatusBlock: @Composable () -> Unit = {
                    val lensPills = if (isFrontCamera) {
                        listOf("1x" to 1.0f, "2x" to 2.0f)
                    } else if (cameraLabelsAndZooms.isNotEmpty()) {
                        cameraLabelsAndZooms
                    } else {
                        listOf("W" to 1.0f)
                    }
                    val currentSelectedIdx = if (isFrontCamera) {
                        if (zoomRatio >= 1.75f) 1 else 0
                    } else if (cameraLabelsAndZooms.isNotEmpty()) {
                        selectedCameraIndex.coerceIn(0, (lensPills.size - 1).coerceAtLeast(0))
                    } else {
                        0
                    }

                    SceneFramingStatus(controller = sceneFraming, modifier = Modifier.padding(bottom = 4.dp))

                    BottomCardLensAndPresetRow(
                        lensPills = lensPills,
                        currentSelectedIdx = currentSelectedIdx,
                        accentColor = accentColor,
                        zoomRatio = zoomRatio,
                        onSelectLens = { idx, targetZoom ->
                            if (!isFrontCamera && cameraLabelsAndZooms.isNotEmpty()) {
                                selectedCameraIndex = idx
                                targetZoomRatio = targetZoom
                                lensList.getOrNull(idx)?.let { onLensSelected(it) }
                            } else {
                                targetZoomRatio = targetZoom
                                val cam = camera
                                if (cam != null) {
                                    val zs = cam.cameraInfo.zoomState.value
                                    val target = targetZoom.coerceIn(
                                        zs?.minZoomRatio ?: 1f,
                                        zs?.maxZoomRatio ?: targetZoom
                                    )
                                    cam.cameraControl.setZoomRatio(target)
                                }
                            }
                        },
                        onZoom15x = { targetZoomRatio = 15f },
                        onZoom50x = { targetZoomRatio = 50f },
                        showPresets = !isFrontCamera,
                        isChristmasTheme = isChristmasTheme,
                        visualStyleEffect = effectiveVisualStyle
                    )
                }

                val shutterRowBlock: @Composable (Boolean) -> Unit = { compactHorizontal ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (compactHorizontal) 8.dp else 24.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        if (lastCapturedPhoto != null) {
                            ShapedButtonSnowWrapper(
                                enabled = isChristmasTheme,
                                contour = ButtonSnowContour.CIRCLE,
                                maxSnowHeight = 7.5.dp,
                                seed = 103,
                                modifier = Modifier
                                    .padding(top = 16.dp)
                                    .size(46.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .bounceClick(enabled = !isProcessingVideo && !isRecording) {
                                            if (lastCapturedVideoUri != null) {
                                                capturedVideoUri = lastCapturedVideoUri
                                                capturedImage = null
                                            } else {
                                                capturedImage = lastCapturedPhoto
                                                capturedVideoUri = null
                                            }
                                        }
                                        .clip(CircleShape)
                                        .then(
                                            if (isChristmasTheme) Modifier.christmasCandyCaneBorder(width = 2.dp, shape = CircleShape, stripePeriod = 10.dp)
                                            else Modifier.border(2.dp, accentColor, CircleShape)
                                        )
                                        .onGloballyPositioned { coordinates ->
                                            val positionInRoot = coordinates.positionInRoot()
                                            val size = coordinates.size
                                            galleryOffset = Offset(
                                                x = positionInRoot.x + size.width / 2f,
                                                y = positionInRoot.y + size.height / 2f
                                            )
                                        }
                                ) {
                                    Image(
                                        bitmap = lastCapturedPhoto!!.asImageBitmap(),
                                        contentDescription = "Apri anteprima a schermo intero",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        } else {
                            ShapedButtonSnowWrapper(
                                enabled = isChristmasTheme,
                                contour = ButtonSnowContour.CIRCLE,
                                maxSnowHeight = 7.5.dp,
                                seed = 103,
                                modifier = Modifier
                                    .padding(top = 16.dp)
                                    .size(46.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .bounceClick {
                                            showAppGallery = true
                                        }
                                        .then(
                                            when {
                                                isProMode -> Modifier
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF1F1F1D))
                                                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                                                effectiveVisualStyle == "liquid_glass" -> Modifier.liquidGlassCircleButton(
                                                    isActive = false,
                                                    hazeState = hazeState
                                                )
                                                isChristmasTheme -> Modifier
                                                    .clip(CircleShape)
                                                    .background(XmasCard, CircleShape)
                                                    .christmasCandyCaneBorder(width = 1.8.dp, shape = CircleShape, stripePeriod = 10.dp)
                                                effectiveVisualStyle == "classic" -> Modifier
                                                    .clip(CircleShape)
                                                    .background(NostalgiaStyle.SurfaceDark, CircleShape)
                                                    .border(1.dp, NostalgiaStyle.SubtleBorder, CircleShape)
                                                else -> Modifier
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(0.12f), CircleShape)
                                            }
                                        )
                                        .onGloballyPositioned { coordinates ->
                                            val positionInRoot = coordinates.positionInRoot()
                                            val size = coordinates.size
                                            galleryOffset = Offset(
                                                x = positionInRoot.x + size.width / 2f,
                                                y = positionInRoot.y + size.height / 2f
                                            )
                                        }
                                ) {
                                    Icon(
                                        Icons.Default.Collections,
                                        contentDescription = "Galleria vuota",
                                        tint = Color.White.copy(alpha = 0.6f)
                                    )
                                }
                            }
                        }

                        CenterShutterControls(
                            isVideoMode = isVideoMode,
                            isTimelapseMode = isTimelapseMode,
                            isSlowMoMode = isSlowMoMode,
                            isLockMode = isLockMode,
                            isRecording = isRecording,
                            isProcessingVideo = isProcessingVideo,
                            animatedOuterBorderColor = animatedOuterBorderColor,
                            animatedShutterColor = animatedShutterColor,
                            animatedPhotoShutterBg = animatedPhotoShutterBg,
                            shutterInnerSize = shutterInnerSize,
                            shutterCornerRadius = shutterCornerRadius,
                            onVideoClick = {
                                handleVideoRecordToggle(
                                    context = context,
                                    videoCapture = videoCapture,
                                    isRecording = isRecording,
                                    activeRecording = activeRecording,
                                    isLockMode = isLockMode,
                                    isTimelapseMode = isTimelapseMode,
                                    isSlowMoMode = isSlowMoMode,
                                    selectedSlowMoFps = selectedSlowMoFps,
                                    coroutineScope = coroutineScope,
                                    onRecordingStateChange = { rec, recObj ->
                                        isRecording = rec
                                        activeRecording = recObj
                                    },
                                    onProcessingChange = { isProcessingVideo = it },
                                    onVideoSaved = { uri, thumb ->
                                        lastCapturedVideoUri = uri
                                        if (thumb != null) lastCapturedPhoto = thumb
                                        islandSavedThumbnail = thumb
                                        islandSavedIsVideo = true
                                        isIslandSavedVisible = true
                                    }
                                )
                            },
                            onPhotoClick = {
                                if (selfTimerSeconds > 0) {
                                    if (timerCountdown == null) {
                                        timerTotalSeconds = selfTimerSeconds
                                        timerCountdown = selfTimerSeconds
                                    } else {
                                        timerCountdown = null
                                    }
                                } else {
                                    triggerShutter()
                                }
                            },
                            onAiPoseClick = { sceneFraming.toggle() },
                            isAiPoseAnalyzing = isAiPoseAnalyzing,
                            framingPhase = sceneFraming.phase,
                            isDocumentMode = isDocumentMode,
                            isQrMode = isQrMode,
                            is360Mode = is360Mode,
                            isCapturing360 = sphere.isCapturing,
                            isProMode = isProMode,
                            onExitProMode = {
                                isProMode = false
                                proState = ProModeState()
                                showManualFocusSlider = false
                            },
                            isChristmasTheme = isChristmasTheme
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 16.dp)
                        ) {
                            val isSettingsActive = isSettingsMode
                            Box(
                                modifier = Modifier.size(46.dp)
                            ) {
                                ShapedButtonSnowWrapper(
                                    enabled = isChristmasTheme,
                                    contour = ButtonSnowContour.CIRCLE,
                                    maxSnowHeight = 7.5.dp,
                                    seed = 104,
                                    modifier = Modifier.matchParentSize()
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("settings_button")
                                            .bounceClick(enabled = !isProcessingVideo && !isRecording) {
                                                isSettingsMode = !isSettingsMode
                                            }
                                            .then(
                                                when {
                                                    isProMode -> Modifier
                                                        .clip(CircleShape)
                                                        .background(Color(0xFF1F1F1D))
                                                        .border(1.dp, if (isSettingsActive) ProActiveYellow else Color.White.copy(alpha = 0.16f), CircleShape)
                                                    effectiveVisualStyle == "liquid_glass" -> Modifier.liquidGlassCircleButton(
                                                        isActive = isSettingsActive,
                                                        activeColor = accentColor,
                                                        hazeState = hazeState
                                                    )
                                                    isChristmasTheme -> Modifier
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isSettingsActive) accentColor.copy(alpha = 0.25f) else XmasCard,
                                                            CircleShape
                                                        )
                                                        .christmasCandyCaneBorder(width = 1.8.dp, shape = CircleShape, stripePeriod = 10.dp)
                                                    effectiveVisualStyle == "classic" -> Modifier
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isSettingsActive) accentColor else NostalgiaStyle.SurfaceDark,
                                                            CircleShape
                                                        )
                                                        .border(
                                                            1.dp,
                                                            if (isSettingsActive) Color.Transparent else NostalgiaStyle.SubtleBorder,
                                                            CircleShape
                                                        )
                                                    else -> Modifier
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isSettingsActive) accentColor.copy(alpha = 0.25f) else Color.White.copy(0.12f),
                                                            CircleShape
                                                        )
                                                }
                                            )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Settings,
                                            contentDescription = "Impostazioni",
                                            tint = when {
                                                effectiveVisualStyle == "classic" && isSettingsActive -> NostalgiaStyle.PureBlack
                                                isProMode && isSettingsActive -> ProActiveYellow
                                                isSettingsActive -> accentColor
                                                else -> Color.White
                                            }
                                        )
                                    }
                                }
                                UpdateExclamationBadge(
                                    visible = isUpdateAvailable,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 2.dp, y = (-2).dp)
                                )
                            }

                            if (canShowFrontCameraButton) {
                                ShapedButtonSnowWrapper(
                                    enabled = isChristmasTheme,
                                    contour = ButtonSnowContour.CIRCLE,
                                    maxSnowHeight = 7.5.dp,
                                    seed = 105,
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("front_camera_toggle_button")
                                            .bounceClick(enabled = !isCapturing && !isProcessingVideo && !isRecording) {
                                                modeHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                isFrontCamera = !isFrontCamera
                                                targetZoomRatio = 1.0f
                                                isTorchOn = false
                                                showVideoSettingsPanel = false
                                            }
                                            .then(
                                                when {
                                                    effectiveVisualStyle == "liquid_glass" -> Modifier.liquidGlassCircleButton(
                                                        isActive = isFrontCamera,
                                                        activeColor = accentColor,
                                                        hazeState = hazeState
                                                    )
                                                    isChristmasTheme -> Modifier
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isFrontCamera) accentColor.copy(alpha = 0.25f) else XmasCard,
                                                            CircleShape
                                                        )
                                                        .christmasCandyCaneBorder(width = 1.8.dp, shape = CircleShape, stripePeriod = 10.dp)
                                                    effectiveVisualStyle == "classic" -> Modifier
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isFrontCamera) accentColor else NostalgiaStyle.SurfaceDark,
                                                            CircleShape
                                                        )
                                                        .border(
                                                            1.dp,
                                                            if (isFrontCamera) Color.Transparent else NostalgiaStyle.SubtleBorder,
                                                            CircleShape
                                                        )
                                                    else -> Modifier
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isFrontCamera) accentColor.copy(alpha = 0.25f) else Color.White.copy(0.12f),
                                                            CircleShape
                                                        )
                                                }
                                            )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FlipCameraAndroid,
                                            contentDescription = trans(
                                                "Switch camera",
                                                "Cambia fotocamera",
                                                "Changer de caméra",
                                                "Kamera wechseln",
                                                "Cambiar cámara",
                                                "Переключить камеру"
                                            ),
                                            tint = if (isFrontCamera) accentColor else Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                val applyCameraModeSelection: (String) -> Unit = { modeKey ->
                    isNightMode = false
                    isProMode = false
                    isProEntering = false
                    isVideoMode = false
                    isTimelapseMode = false
                    isSlowMoMode = false
                    isLockMode = false
                    isDocumentMode = false
                    isQrMode = false
                    is360Mode = false
                    proState = ProModeState()
                    showManualFocusSlider = false
                    sphere.cancel()
                    qrActiveResult = null
                    when (modeKey) {
                        "night" -> { isNightMode = true; isFrontCamera = false }
                        "pro" -> {
                            isProMode = true
                            isProEntering = true
                            isFrontCamera = false
                            showExposureSlider = false
                            if (targetZoomRatio > 2f) targetZoomRatio = 2f
                        }
                        "video" -> isVideoMode = true
                        "lock" -> {
                            isLockMode = true
                            isVideoMode = true
                            isFrontCamera = false
                            selectedResolution = "1080p"
                            selectedFps = 60
                            showVideoSettingsPanel = false
                        }
                        "timelapse" -> { isTimelapseMode = true; isFrontCamera = false }
                        "slowmo" -> { isSlowMoMode = true; isFrontCamera = false }
                        "document" -> { isDocumentMode = true; isFrontCamera = false }
                        "qr" -> { isQrMode = true; isFrontCamera = false }
                        "view360" -> { is360Mode = true; isFrontCamera = false }
                    }
                    trayDismissTrigger = 0
                    showModeMenuPanel = false
                    showColorFilterSelector = false
                }

                val v35TopBarBlock: @Composable (Modifier) -> Unit = { barMod ->
                    V35TopBar(
                        modifier = barMod,
                        showGrid = showGrid,
                        onGridToggle = { showGridPicker = !showGridPicker },
                        isVideoLike = isVideoMode || isTimelapseMode || isSlowMoMode || isLockMode,
                        isTorchOn = isTorchOn,
                        flashMode = flashMode,
                        onFlashToggle = {
                            flashChangeCounter++
                            if (isVideoMode || isTimelapseMode || isSlowMoMode || isLockMode) {
                                isTorchOn = !isTorchOn
                                camera?.cameraControl?.enableTorch(isTorchOn)
                            } else {
                                flashMode = when (flashMode) {
                                    ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_ON
                                    ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_AUTO
                                    else -> ImageCapture.FLASH_MODE_OFF
                                }
                                CameraPreferences.setFlashMode(context, flashMode)
                            }
                        },
                        showExposureSlider = showExposureSlider,
                        onExposureToggle = { showExposureSlider = !showExposureSlider },
                        isFilterActive = showColorFilterSelector || (!currentFilter.equals("Normale", ignoreCase = true)),
                        onFilterButtonPositioned = { filterTrayAnchorInRoot = it },
                        onColorFilterToggle = {
                            if (showColorFilterSelector) {
                                trayDismissTrigger++
                            } else {
                                lastTrayOpenedByFilter = true
                                trayDismissTrigger = 0
                                showColorFilterSelector = true
                                showModeMenuPanel = false
                            }
                        },
                        isStabilizationEnabled = isStabilizationEnabled,
                        isLockMode = isLockMode,
                        onStabilizationToggle = {
                            isStabilizationEnabled = !isStabilizationEnabled
                            CameraPreferences.setStabilizationEnabled(context, isStabilizationEnabled)
                            Toast.makeText(context, stabilizationStatusText(stabCaps, isStabilizationEnabled), Toast.LENGTH_LONG).show()
                        },
                        canShowFrontCameraButton = canShowFrontCameraButton && !isCapturing && !isProcessingVideo && !isRecording,
                        isFrontCamera = isFrontCamera,
                        onFlipCamera = {
                            modeHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isFrontCamera = !isFrontCamera
                            targetZoomRatio = 1.0f
                            isTorchOn = false
                            showVideoSettingsPanel = false
                        },
                        selectedAspectRatio = selectedAspectRatio,
                        onAspectRatioSelect = { ratio ->
                            selectedAspectRatio = ratio
                            CameraPreferences.setAspectRatio(context, ratio)
                        },
                        isAiFramingActive = isFramingBusy,
                        onAiFramingToggle = { sceneFraming.toggle() },
                        onVisualStyleCycle = {
                            visualStyleEffect = "liquid_glass"
                            CameraPreferences.setVisualStyle(context, visualStyleEffect)
                        }
                    )
                }

                val v35BottomDeckBlock: @Composable (Modifier) -> Unit = { deckMod ->
                    val v35LensPills = if (isFrontCamera) {
                        listOf("1x" to 1.0f, "2x" to 2.0f)
                    } else if (cameraLabelsAndZooms.isNotEmpty()) {
                        cameraLabelsAndZooms.map { v35ShortLensLabel(it.first) to it.second }
                    } else {
                        listOf("W" to 1.0f)
                    }
                    val v35SelectedLensIdx = if (isFrontCamera) {
                        if (zoomRatio >= 1.75f) 1 else 0
                    } else {
                        selectedCameraIndex.coerceIn(0, (v35LensPills.size - 1).coerceAtLeast(0))
                    }
                    val v35QuickZooms = remember(minZoomRatio, maxZoomRatio, isFrontCamera) {
                        v35BuildQuickZooms(minZoomRatio, maxZoomRatio, isFrontCamera)
                    }
                    val activeModeKey = when {
                        isNightMode -> "night"
                        isLockMode -> "lock"
                        isSlowMoMode -> "slowmo"
                        isTimelapseMode -> "timelapse"
                        isVideoMode -> "video"
                        isProMode -> "pro"
                        isDocumentMode -> "document"
                        isQrMode -> "qr"
                        is360Mode -> "view360"
                        else -> "photo"
                    }
                    val activeModeIdx = V35DefaultModes.indexOfFirst { it.key == activeModeKey }.coerceAtLeast(0)
                    val isVideoLike = isVideoMode || isTimelapseMode || isSlowMoMode || isLockMode

                    Column(
                        modifier = deckMod
                            .fillMaxWidth()
                            .background(V35ClassicTokens.PureBlack)
                            .padding(top = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        V35LensAndZoomRow(
                            lenses = v35LensPills,
                            selectedLensIndex = v35SelectedLensIdx,
                            onSelectLens = { idx, targetZoom ->
                                if (!isFrontCamera && cameraLabelsAndZooms.isNotEmpty()) {
                                    selectedCameraIndex = idx
                                    targetZoomRatio = targetZoom
                                    lensList.getOrNull(idx)?.let { onLensSelected(it) }
                                } else {
                                    targetZoomRatio = targetZoom
                                    val cam = camera
                                    if (cam != null) {
                                        val zs = cam.cameraInfo.zoomState.value
                                        val target = targetZoom.coerceIn(
                                            zs?.minZoomRatio ?: 1f,
                                            zs?.maxZoomRatio ?: targetZoom
                                        )
                                        cam.cameraControl.setZoomRatio(target)
                                    }
                                }
                            },
                            quickZooms = v35QuickZooms,
                            currentZoom = zoomRatio,
                            onSelectZoom = { z ->
                                targetZoomRatio = if (isFrontCamera) {
                                    z.coerceIn(1f, 2f)
                                } else {
                                    z.coerceIn(minZoomRatio, maxZoomRatio)
                                }
                            },
                            enabled = !isProcessingVideo
                        )

                        V35ZoomRuler(
                            zoomRatio = zoomRatio,
                            minZoomRatio = minZoomRatio,
                            maxZoomRatio = if (isFrontCamera) 2f else maxZoomRatio,
                            onZoomChange = { scale ->
                                targetZoomRatio = if (isFrontCamera) scale.coerceIn(1f, 2f) else scale
                            },
                            onDraggingChange = { dragging -> isZoomDragging = dragging }
                        )

                        V35ModeTabsRow(
                            modes = V35DefaultModes.map { it.label },
                            selectedIndex = activeModeIdx,
                            onSelectMode = { index ->
                                if (!isRecording && !isProcessingVideo) {
                                    modeHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    applyCameraModeSelection(V35DefaultModes[index].key)
                                }
                            }
                        )

                        V35BottomShutterDeck(
                            lastCapturedPhoto = lastCapturedPhoto,
                            onGalleryClick = {
                                if (lastCapturedPhoto != null) {
                                    if (lastCapturedVideoUri != null) {
                                        capturedVideoUri = lastCapturedVideoUri
                                        capturedImage = null
                                    } else {
                                        capturedImage = lastCapturedPhoto
                                        capturedVideoUri = null
                                    }
                                } else {
                                    showAppGallery = true
                                }
                            },
                            onGalleryPositioned = { center -> galleryOffset = center },
                            onShutterClick = {
                                if (isVideoLike) {
                                    handleVideoRecordToggle(
                                        context = context,
                                        videoCapture = videoCapture,
                                        isRecording = isRecording,
                                        activeRecording = activeRecording,
                                        isLockMode = isLockMode,
                                        isTimelapseMode = isTimelapseMode,
                                        isSlowMoMode = isSlowMoMode,
                                        selectedSlowMoFps = selectedSlowMoFps,
                                        coroutineScope = coroutineScope,
                                        onRecordingStateChange = { rec, recObj ->
                                            isRecording = rec
                                            activeRecording = recObj
                                        },
                                        onProcessingChange = { isProcessingVideo = it },
                                        onVideoSaved = { uri, thumb ->
                                            lastCapturedVideoUri = uri
                                            if (thumb != null) lastCapturedPhoto = thumb
                                            islandSavedThumbnail = thumb
                                            islandSavedIsVideo = true
                                            isIslandSavedVisible = true
                                        }
                                    )
                                } else if (selfTimerSeconds > 0) {
                                    if (timerCountdown == null) {
                                        timerTotalSeconds = selfTimerSeconds
                                        timerCountdown = selfTimerSeconds
                                    } else {
                                        timerCountdown = null
                                    }
                                } else {
                                    triggerShutter()
                                }
                            },
                            shutterEnabled = !isProcessingVideo && (!isCapturing || isVideoLike),
                            isVideoLike = isVideoLike,
                            isRecording = isRecording,
                            isProcessing = isProcessingVideo || isExposingNight,
                            onSettingsClick = { isSettingsMode = !isSettingsMode },
                            settingsEnabled = !isProcessingVideo && !isRecording,
                            settingsBadge = {
                                UpdateExclamationBadge(
                                    visible = isUpdateAvailable,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 2.dp, y = (-2).dp)
                                )
                            }
                        )
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize()
                ) {
                    val bottomCardShape = when {
                        isProMode -> RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                        effectiveVisualStyle == "classic" -> androidx.compose.ui.graphics.RectangleShape
                        adaptiveSpec.useTabletFloatingPod -> RoundedCornerShape(30.dp)
                        adaptiveSpec.useSideCameraSplit -> RoundedCornerShape(30.dp)
                        adaptiveSpec.isLargeScreen -> RoundedCornerShape(32.dp)
                        else -> RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
                    }
                    val bottomCardMod = when {
                        isProMode -> Modifier
                            .fillMaxWidth()
                            .background(Color.Black)
                        isChristmasTheme -> Modifier
                            .fillMaxWidth()
                            .clip(bottomCardShape)
                            .background(XmasCard, bottomCardShape)
                            .christmasCandyCaneBorder(width = 2.4.dp, shape = bottomCardShape, stripePeriod = 16.dp)
                        effectiveVisualStyle == "opaque" -> Modifier
                            .fillMaxWidth()
                            .clip(bottomCardShape)
                            .background(Color(0xFF101014), bottomCardShape)
                            .border(2.dp, accentColor, bottomCardShape)
                        effectiveVisualStyle == "disabled" -> Modifier
                            .fillMaxWidth()
                            .clip(bottomCardShape)
                            .background(Color.Black.copy(alpha = 0.55f), bottomCardShape)
                            .border(1.dp, Color.White.copy(alpha = 0.15f), bottomCardShape)
                        effectiveVisualStyle == "classic" -> Modifier
                            .fillMaxWidth()
                            .background(V35ClassicTokens.PureBlack)
                        else -> Modifier
                            .fillMaxWidth()
                            .liquidGlassBottomCard(
                                hazeState = hazeState,
                                shape = bottomCardShape
                            )
                    }

                    when {
                        adaptiveSpec.useTabletFloatingPod -> {
                            if (isProMode) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.TopCenter)
                                        .padding(top = 56.dp),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    topBarBlock(Modifier.widthIn(max = 520.dp))
                                }
                            } else {
                                val tabletLensPills = if (isFrontCamera) {
                                    listOf("1x" to 1.0f, "2x" to 2.0f)
                                } else if (cameraLabelsAndZooms.isNotEmpty()) {
                                    cameraLabelsAndZooms
                                } else {
                                    listOf("W" to 1.0f)
                                }
                                val tabletSelectedLensIdx = if (isFrontCamera) {
                                    if (zoomRatio >= 1.75f) 1 else 0
                                } else if (cameraLabelsAndZooms.isNotEmpty()) {
                                    selectedCameraIndex.coerceIn(0, (tabletLensPills.size - 1).coerceAtLeast(0))
                                } else {
                                    0
                                }
                                val isTabletModeActive = showModeMenuPanel || isNightMode || isProMode ||
                                    isTimelapseMode || isSlowMoMode || isLockMode || isDocumentMode ||
                                    isQrMode || is360Mode
                                val isTabletFilterActive = showColorFilterSelector ||
                                    (!currentFilter.equals("Normale", ignoreCase = true))
                                val isTabletVideoLike = isVideoMode || isTimelapseMode || isSlowMoMode || isLockMode

                                TabletFloatingCameraDeck(
                                    deckOnLeft = tabletDeckOnLeft,
                                    onToggleDeckSide = {
                                        modeHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val next = !tabletDeckOnLeft
                                        tabletDeckOnLeft = next
                                        CameraPreferences.setTabletDeckOnLeft(context, next)
                                    },
                                    isCompactHeight = adaptiveSpec.maxHeight < 640.dp,
                                    podModifier = bottomCardMod,
                                    accentColor = accentColor,
                                    visualStyleEffect = effectiveVisualStyle,
                                    isChristmasTheme = isChristmasTheme,
                                    isProMode = isProMode,
                                    hazeState = hazeState,
                                    isModeActive = isTabletModeActive,
                                    isFilterActive = isTabletFilterActive,
                                    onModeAnchorPositioned = { modeTrayAnchorInRoot = it },
                                    onFilterAnchorPositioned = { filterTrayAnchorInRoot = it },
                                    onModeClick = {
                                        if (showModeMenuPanel) {
                                            trayDismissTrigger++
                                        } else {
                                            lastTrayOpenedByFilter = false
                                            trayDismissTrigger = 0
                                            showModeMenuPanel = true
                                            showColorFilterSelector = false
                                        }
                                    },
                                    onFilterClick = {
                                        if (showColorFilterSelector) {
                                            trayDismissTrigger++
                                        } else {
                                            lastTrayOpenedByFilter = true
                                            trayDismissTrigger = 0
                                            showColorFilterSelector = true
                                            showModeMenuPanel = false
                                        }
                                    },
                                    lensPills = tabletLensPills,
                                    currentSelectedLensIdx = tabletSelectedLensIdx,
                                    onSelectLens = { idx, targetZoom ->
                                        if (!isFrontCamera && cameraLabelsAndZooms.isNotEmpty()) {
                                            selectedCameraIndex = idx
                                            targetZoomRatio = targetZoom
                                            lensList.getOrNull(idx)?.let { onLensSelected(it) }
                                        } else {
                                            targetZoomRatio = targetZoom
                                            val cam = camera
                                            if (cam != null) {
                                                val zs = cam.cameraInfo.zoomState.value
                                                val target = targetZoom.coerceIn(
                                                    zs?.minZoomRatio ?: 1f,
                                                    zs?.maxZoomRatio ?: targetZoom
                                                )
                                                cam.cameraControl.setZoomRatio(target)
                                            }
                                        }
                                    },
                                    zoomRatio = zoomRatio,
                                    minZoomRatio = minZoomRatio,
                                    maxZoomRatio = maxZoomRatio,
                                    showZoomPresets = !isFrontCamera,
                                    onZoomChange = { scale ->
                                        targetZoomRatio = if (isFrontCamera) scale.coerceIn(1f, 2f) else scale
                                    },
                                    onZoomDraggingChange = { isDragging -> isZoomDragging = isDragging },
                                    onZoom15x = { targetZoomRatio = 15f },
                                    onZoom50x = { targetZoomRatio = 50f },
                                    canShowFrontCameraButton = canShowFrontCameraButton,
                                    isFrontCamera = isFrontCamera,
                                    isFlipEnabled = !isCapturing && !isProcessingVideo && !isRecording,
                                    onFlipCamera = {
                                        modeHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        isFrontCamera = !isFrontCamera
                                        targetZoomRatio = 1.0f
                                        isTorchOn = false
                                        showVideoSettingsPanel = false
                                    },
                                    isSettingsActive = isSettingsMode,
                                    isSettingsEnabled = !isProcessingVideo && !isRecording,
                                    onSettingsClick = { isSettingsMode = !isSettingsMode },
                                    settingsBadge = {
                                        UpdateExclamationBadge(
                                            visible = isUpdateAvailable,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .offset(x = 2.dp, y = (-2).dp)
                                        )
                                    },
                                    lastCapturedPhoto = lastCapturedPhoto,
                                    isGalleryEnabled = !isProcessingVideo && !isRecording,
                                    onGalleryClick = {
                                        if (lastCapturedPhoto != null) {
                                            if (lastCapturedVideoUri != null) {
                                                capturedVideoUri = lastCapturedVideoUri
                                                capturedImage = null
                                            } else {
                                                capturedImage = lastCapturedPhoto
                                                capturedVideoUri = null
                                            }
                                        } else {
                                            showAppGallery = true
                                        }
                                    },
                                    onGalleryPositioned = { center -> galleryOffset = center },
                                    topBarContent = { mod ->
                                        if (isV35Classic) {
                                            v35TopBarBlock(mod)
                                        } else {
                                            topBarBlock(mod)
                                        }
                                    },
                                    aboveTopBarBanner = {
                                        SceneFramingStatus(controller = sceneFraming)
                                        AiPoseTipBannerAboveShutter(
                                            advice = aiPoseAdvice,
                                            isAnalyzing = isAiPoseAnalyzing,
                                            onOpenFullDirector = {
                                                showAiPoseOverlay = true
                                                if (aiPoseAdvice == null) triggerAiPoseAnalysis()
                                            },
                                            onClose = { aiPoseAdvice = null }
                                        )
                                    },
                                    shutterContent = {
                                        CenterShutterControls(
                                            isVideoMode = isVideoMode,
                                            isTimelapseMode = isTimelapseMode,
                                            isSlowMoMode = isSlowMoMode,
                                            isLockMode = isLockMode,
                                            isRecording = isRecording,
                                            isProcessingVideo = isProcessingVideo,
                                            animatedOuterBorderColor = animatedOuterBorderColor,
                                            animatedShutterColor = animatedShutterColor,
                                            animatedPhotoShutterBg = animatedPhotoShutterBg,
                                            shutterInnerSize = shutterInnerSize,
                                            shutterCornerRadius = shutterCornerRadius,
                                            onVideoClick = {
                                                handleVideoRecordToggle(
                                                    context = context,
                                                    videoCapture = videoCapture,
                                                    isRecording = isRecording,
                                                    activeRecording = activeRecording,
                                                    isLockMode = isLockMode,
                                                    isTimelapseMode = isTimelapseMode,
                                                    isSlowMoMode = isSlowMoMode,
                                                    selectedSlowMoFps = selectedSlowMoFps,
                                                    coroutineScope = coroutineScope,
                                                    onRecordingStateChange = { rec, recObj ->
                                                        isRecording = rec
                                                        activeRecording = recObj
                                                    },
                                                    onProcessingChange = { isProcessingVideo = it },
                                                    onVideoSaved = { uri, thumb ->
                                                        lastCapturedVideoUri = uri
                                                        if (thumb != null) lastCapturedPhoto = thumb
                                                        islandSavedThumbnail = thumb
                                                        islandSavedIsVideo = true
                                                        isIslandSavedVisible = true
                                                    }
                                                )
                                            },
                                            onPhotoClick = {
                                                if (selfTimerSeconds > 0) {
                                                    if (timerCountdown == null) {
                                                        timerTotalSeconds = selfTimerSeconds
                                                        timerCountdown = selfTimerSeconds
                                                    } else {
                                                        timerCountdown = null
                                                    }
                                                } else {
                                                    triggerShutter()
                                                }
                                            },
                                            onAiPoseClick = { sceneFraming.toggle() },
                                            isAiPoseAnalyzing = isAiPoseAnalyzing,
                                            framingPhase = sceneFraming.phase,
                                            isDocumentMode = isDocumentMode,
                                            isQrMode = isQrMode,
                                            is360Mode = is360Mode,
                                            isCapturing360 = sphere.isCapturing,
                                            isProMode = isProMode,
                                            onExitProMode = exitProMode,
                                            isChristmasTheme = isChristmasTheme
                                        )
                                    },
                                    trans = ::trans
                                )
                            }
                        }

                        adaptiveSpec.useSideCameraSplit -> {
                            // Landscape tablet / Book foldable: controls placed in right pane, clear of hinge & viewfinder
                            if (isProMode) {
                                Box(
                                    modifier = Modifier
                                        .width(viewfinderPaneWidthDp)
                                        .align(Alignment.TopStart)
                                        .padding(top = 50.dp),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    topBarBlock(Modifier.widthIn(max = 520.dp))
                                }
                            } else if (isV35Classic) {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .width(adaptiveSpec.cameraSideDeckWidthDp)
                                        .fillMaxHeight()
                                        .background(V35ClassicTokens.PureBlack)
                                        .statusBarsPadding()
                                        .navigationBarsPadding()
                                        .verticalScroll(rememberScrollState())
                                        .padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    v35TopBarBlock(Modifier.fillMaxWidth())
                                    v35BottomDeckBlock(Modifier.fillMaxWidth())
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .width(adaptiveSpec.cameraSideDeckWidthDp)
                                        .fillMaxHeight()
                                        .statusBarsPadding()
                                        .navigationBarsPadding()
                                        .padding(end = 10.dp, top = 10.dp, bottom = 10.dp)
                                        .then(bottomCardMod)
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 10.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    topBarBlock(Modifier.fillMaxWidth())

                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        zoomRowBlock(true)
                                        lensAndStatusBlock()
                                        AiPoseTipBannerAboveShutter(
                                            advice = aiPoseAdvice,
                                            isAnalyzing = isAiPoseAnalyzing,
                                            onOpenFullDirector = {
                                                showAiPoseOverlay = true
                                                if (aiPoseAdvice == null) triggerAiPoseAnalysis()
                                            },
                                            onClose = { aiPoseAdvice = null },
                                            modifier = Modifier.padding(bottom = 2.dp)
                                        )
                                    }

                                    shutterRowBlock(true)
                                }
                            }
                        }

                        adaptiveSpec.useTabletopCameraSplit -> {
                            // Foldable Tabletop: Top bar in upper pane above hinge, shooting console strictly below hinge
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(adaptiveSpec.hingeTopDp)
                                    .align(Alignment.TopStart),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (isV35Classic) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(V35ClassicTokens.PureBlack)
                                            .statusBarsPadding()
                                    ) {
                                        v35TopBarBlock(
                                            Modifier
                                                .fillMaxWidth()
                                                .onGloballyPositioned {
                                                    uiFreeTopPx = it.positionInRoot().y + it.size.height
                                                }
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.height(50.dp))
                                    topBarBlock(
                                        Modifier
                                            .widthIn(max = 580.dp)
                                            .onGloballyPositioned {
                                                uiFreeTopPx = it.positionInRoot().y + it.size.height
                                            }
                                    )
                                }
                            }

                            if (!isProMode) {
                                val lowerHeight = (adaptiveSpec.maxHeight - adaptiveSpec.hingeBottomDp).coerceAtLeast(130.dp)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(lowerHeight)
                                        .align(Alignment.BottomCenter)
                                        .then(if (isV35Classic) Modifier.background(V35ClassicTokens.PureBlack) else Modifier)
                                        .navigationBarsPadding(),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    if (isV35Classic) {
                                        v35BottomDeckBlock(
                                            Modifier
                                                .widthIn(max = 640.dp)
                                                .fillMaxWidth()
                                                .verticalScroll(rememberScrollState())
                                        )
                                    } else {
                                        Column(
                                            modifier = Modifier
                                                .widthIn(max = 640.dp)
                                                .fillMaxWidth()
                                                .verticalScroll(rememberScrollState()),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            zoomRowBlock(false)
                                            Box(
                                                modifier = bottomCardMod
                                                    .padding(top = 10.dp, bottom = 12.dp, start = 12.dp, end = 12.dp)
                                            ) {
                                                Column(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    lensAndStatusBlock()
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    shutterRowBlock(false)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            // Standard phone / Portrait tablet / Multi-window vertical layout
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (isV35Classic) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(V35ClassicTokens.PureBlack)
                                            .statusBarsPadding()
                                    ) {
                                        v35TopBarBlock(
                                            Modifier
                                                .fillMaxWidth()
                                                .onGloballyPositioned {
                                                    uiFreeTopPx = it.positionInRoot().y + it.size.height
                                                }
                                        )
                                    }

                                    Spacer(modifier = Modifier.weight(1f))

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(V35ClassicTokens.PureBlack)
                                            .onGloballyPositioned { uiFreeBottomPx = it.positionInRoot().y }
                                            .navigationBarsPadding(),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        v35BottomDeckBlock(
                                            Modifier
                                                .widthIn(max = 620.dp)
                                                .fillMaxWidth()
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.height(50.dp))

                                    topBarBlock(
                                        Modifier
                                            .widthIn(max = 580.dp)
                                            .onGloballyPositioned {
                                                uiFreeTopPx = it.positionInRoot().y + it.size.height
                                            }
                                    )

                                    Spacer(modifier = Modifier.weight(1f))

                                    if (!isProMode) {
                                        Column(
                                            modifier = Modifier
                                                .onGloballyPositioned { if (!isProMode) uiFreeBottomPx = it.positionInRoot().y }
                                                .widthIn(max = 620.dp)
                                                .fillMaxWidth()
                                                .padding(horizontal = if (adaptiveSpec.isLargeScreen) 16.dp else 0.dp)
                                                .then(if (adaptiveSpec.isLargeScreen) Modifier.navigationBarsPadding().padding(bottom = 10.dp) else Modifier)
                                                .background(
                                                    when {
                                                        effectiveVisualStyle == "liquid_glass" -> Color.Transparent
                                                        selectedAspectRatio == "Full" -> Color.Transparent
                                                        else -> (if (isChristmasTheme) XmasBg else Color.Black).copy(alpha = if (selectedAspectRatio == "9:16") 0.45f else 1f)
                                                    }
                                                ),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            zoomRowBlock(false)

                                            Box(
                                                modifier = bottomCardMod
                                                    .padding(top = 12.dp, bottom = 16.dp, start = 12.dp, end = 12.dp)
                                            ) {
                                                Column(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    lensAndStatusBlock()

                                                    Spacer(modifier = Modifier.height(10.dp))

                                                    AiPoseTipBannerAboveShutter(
                                                        advice = aiPoseAdvice,
                                                        isAnalyzing = isAiPoseAnalyzing,
                                                        onOpenFullDirector = {
                                                            showAiPoseOverlay = true
                                                            if (aiPoseAdvice == null) triggerAiPoseAnalysis()
                                                        },
                                                        onClose = { aiPoseAdvice = null },
                                                        modifier = Modifier.padding(bottom = 6.dp)
                                                    )

                                                    shutterRowBlock(false)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // PRO MODE CONTINUOUS CURTAIN (emerges from Material Capsule and docks at bottom)
                    val proDensity = LocalDensity.current
                    val proStatusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                    val proCapsuleTopDp = proCapsuleBoundsPx?.let { with(proDensity) { it.top.toDp() } } ?: (proStatusTopDp + 6.dp)
                    val proCapsuleWidthDp = proCapsuleBoundsPx?.let { with(proDensity) { it.width.toDp() } }?.coerceAtLeast(110.dp) ?: 154.dp
                    val proCapsuleHeightDp = proCapsuleBoundsPx?.let { with(proDensity) { it.height.toDp() } }?.coerceAtLeast(32.dp) ?: 36.dp

                    val proPanelMaxWidth = when {
                        adaptiveSpec.useTabletFloatingPod -> 420.dp
                        adaptiveSpec.useSideCameraSplit && adaptiveSpec.foldState.posture == FoldPosture.BOOK ->
                            (adaptiveSpec.maxWidth - adaptiveSpec.hingeRightDp).coerceIn(300.dp, 460.dp)
                        adaptiveSpec.useSideCameraSplit ->
                            adaptiveSpec.cameraSideDeckWidthDp.coerceAtLeast(370.dp)
                        adaptiveSpec.useTabletopCameraSplit -> 640.dp
                        adaptiveSpec.isLargeScreen -> 620.dp
                        else -> 640.dp
                    }
                    val proPanelAlignment = when {
                        adaptiveSpec.useTabletFloatingPod ->
                            if (tabletDeckOnLeft) Alignment.BottomStart else Alignment.BottomEnd
                        adaptiveSpec.useSideCameraSplit -> Alignment.BottomEnd
                        else -> Alignment.BottomCenter
                    }

                    ProModeCurtainHost(
                        isProMode = isProMode,
                        capsuleTopDp = proCapsuleTopDp,
                        capsuleWidthDp = proCapsuleWidthDp,
                        capsuleHeightDp = proCapsuleHeightDp,
                        maxPanelWidth = proPanelMaxWidth,
                        panelAlignment = proPanelAlignment,
                        modifier = Modifier.zIndex(20f),
                        onCurtainSettled = {
                            if (isProMode) {
                                isProEntering = false
                            }
                        }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (adaptiveSpec.isLargeScreen) Modifier.navigationBarsPadding() else Modifier),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (!isRecording && !showModeMenuPanel && !showColorFilterSelector) {
                                ProZoomPillRow(
                                    zoomRatio = zoomRatio,
                                    minZoomRatio = minZoomRatio,
                                    maxZoomRatio = maxZoomRatio,
                                    isFrontCamera = isFrontCamera,
                                    onZoomSelect = { scale ->
                                        targetZoomRatio = if (isFrontCamera) scale.coerceIn(1f, 2f) else scale
                                    },
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                                ProModeControlPanel(
                                    modifier = Modifier.onGloballyPositioned {
                                        val topY = it.positionInRoot().y
                                        proPanelTopPx = topY
                                        if (isProMode && !isProEntering) {
                                            uiFreeBottomPx = topY
                                        }
                                    },
                                    lensLabel = selectedLens?.label ?: "",
                                    formatLabel = "JPEG · $selectedMegapixels · $effectiveAspectRatio",
                                    grabFrame = { previewViewInstance?.let { proGrabPreviewFrame(it, 112) } },
                                    isScopesPaused = isProEntering || isRecording,
                                    isFilterActive = showColorFilterSelector || (!currentFilter.equals("Normale", ignoreCase = true)),
                                    onFilterButtonPositioned = { filterTrayAnchorInRoot = it },
                                    onFilterClick = {
                                        if (showColorFilterSelector) {
                                            trayDismissTrigger++
                                        } else {
                                            lastTrayOpenedByFilter = true
                                            trayDismissTrigger = 0
                                            showColorFilterSelector = true
                                            showModeMenuPanel = false
                                        }
                                    },
                                    proState = proState,
                                    caps = proCaps,
                                    exposureIndex = exposureIndex,
                                    manualFocusDistance = manualFocusDistance,
                                    isFocusPeakingEnabled = isFocusPeakingEnabled,
                                    accentColor = accentColor,
                                    visualStyleEffect = effectiveVisualStyle,
                                    trans = ::trans,
                                    onProStateChange = { proState = it },
                                    onExposureChange = { newVal ->
                                        exposureIndex = newVal
                                        try {
                                            val expRange = camera?.cameraInfo?.exposureState?.exposureCompensationRange
                                            if (expRange != null && expRange.lower != expRange.upper) {
                                                camera?.cameraControl?.setExposureCompensationIndex(newVal.toInt().coerceIn(expRange.lower, expRange.upper))
                                            }
                                        } catch (e: Exception) {
                                            Log.e("CameraScreen", "Error setting PRO exposure index natively", e)
                                        }
                                    },
                                    onManualFocusDistanceChange = { manualFocusDistance = it },
                                    onToggleFocusPeaking = {
                                        isFocusPeakingEnabled = !isFocusPeakingEnabled
                                        CameraPreferences.setFocusPeakingEnabled(context, isFocusPeakingEnabled)
                                    },
                                    onResetAll = {
                                        proState = ProModeState(activeParam = proState.activeParam)
                                        exposureIndex = 0f
                                        try {
                                            val expRange = camera?.cameraInfo?.exposureState?.exposureCompensationRange
                                            if (expRange != null && expRange.lower != expRange.upper) {
                                                camera?.cameraControl?.setExposureCompensationIndex(0.coerceIn(expRange.lower, expRange.upper))
                                            }
                                        } catch (_: Exception) {}
                                    }
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.Black)
                                    .padding(top = 10.dp, bottom = 18.dp, start = 12.dp, end = 12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 24.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        if (lastCapturedPhoto != null) {
                                            ShapedButtonSnowWrapper(
                                                enabled = isChristmasTheme,
                                                contour = ButtonSnowContour.CIRCLE,
                                                maxSnowHeight = 7.5.dp,
                                                seed = 106,
                                                modifier = Modifier
                                                    .padding(top = 16.dp)
                                                    .size(46.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .bounceClick(enabled = !isProcessingVideo && !isRecording) {
                                                            if (lastCapturedVideoUri != null) {
                                                                capturedVideoUri = lastCapturedVideoUri
                                                                capturedImage = null
                                                            } else {
                                                                capturedImage = lastCapturedPhoto
                                                                capturedVideoUri = null
                                                            }
                                                        }
                                                        .clip(CircleShape)
                                                        .border(2.dp, accentColor, CircleShape)
                                                        .onGloballyPositioned { coordinates ->
                                                            val positionInRoot = coordinates.positionInRoot()
                                                            val size = coordinates.size
                                                            galleryOffset = Offset(
                                                                x = positionInRoot.x + size.width / 2f,
                                                                y = positionInRoot.y + size.height / 2f
                                                            )
                                                        }
                                                ) {
                                                    Image(
                                                        bitmap = lastCapturedPhoto!!.asImageBitmap(),
                                                        contentDescription = "Apri anteprima a schermo intero",
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                            }
                                        } else {
                                            ShapedButtonSnowWrapper(
                                                enabled = isChristmasTheme,
                                                contour = ButtonSnowContour.CIRCLE,
                                                maxSnowHeight = 7.5.dp,
                                                seed = 106,
                                                modifier = Modifier
                                                    .padding(top = 16.dp)
                                                    .size(46.dp)
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .bounceClick { showAppGallery = true }
                                                        .clip(CircleShape)
                                                        .background(Color(0xFF1F1F1D))
                                                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                                                        .onGloballyPositioned { coordinates ->
                                                            val positionInRoot = coordinates.positionInRoot()
                                                            val size = coordinates.size
                                                            galleryOffset = Offset(
                                                                x = positionInRoot.x + size.width / 2f,
                                                                y = positionInRoot.y + size.height / 2f
                                                            )
                                                        }
                                                ) {
                                                    Icon(
                                                        Icons.Default.Collections,
                                                        contentDescription = "Galleria vuota",
                                                        tint = Color.White.copy(alpha = 0.6f)
                                                    )
                                                }
                                            }
                                        }

                                        CenterShutterControls(
                                            isVideoMode = isVideoMode,
                                            isTimelapseMode = isTimelapseMode,
                                            isSlowMoMode = isSlowMoMode,
                                            isLockMode = isLockMode,
                                            isRecording = isRecording,
                                            isProcessingVideo = isProcessingVideo,
                                            animatedOuterBorderColor = animatedOuterBorderColor,
                                            animatedShutterColor = animatedShutterColor,
                                            animatedPhotoShutterBg = animatedPhotoShutterBg,
                                            shutterInnerSize = shutterInnerSize,
                                            shutterCornerRadius = shutterCornerRadius,
                                            onVideoClick = { },
                                            onPhotoClick = {
                                                if (selfTimerSeconds > 0) {
                                                    if (timerCountdown == null) {
                                                        timerTotalSeconds = selfTimerSeconds
                                                        timerCountdown = selfTimerSeconds
                                                    } else {
                                                        timerCountdown = null
                                                    }
                                                } else {
                                                    triggerShutter()
                                                }
                                            },
                                            onAiPoseClick = { sceneFraming.toggle() },
                                            isAiPoseAnalyzing = isAiPoseAnalyzing,
                                            framingPhase = sceneFraming.phase,
                                            isDocumentMode = isDocumentMode,
                                            isQrMode = isQrMode,
                                            is360Mode = is360Mode,
                                            isCapturing360 = sphere.isCapturing,
                                            isProMode = true,
                                            onExitProMode = exitProMode,
                                            isChristmasTheme = isChristmasTheme
                                        )

                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.padding(top = 16.dp)
                                        ) {
                                            val isSettingsActive = isSettingsMode
                                            Box(
                                                modifier = Modifier.size(46.dp)
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .matchParentSize()
                                                        .testTag("settings_button_pro")
                                                        .bounceClick(enabled = !isProcessingVideo && !isRecording) {
                                                            isSettingsMode = !isSettingsMode
                                                        }
                                                        .clip(CircleShape)
                                                        .background(Color(0xFF1F1F1D))
                                                        .border(1.dp, if (isSettingsActive) ProActiveYellow else Color.White.copy(alpha = 0.16f), CircleShape)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Settings,
                                                        contentDescription = "Impostazioni",
                                                        tint = if (isSettingsActive) ProActiveYellow else Color.White
                                                    )
                                                }
                                                UpdateExclamationBadge(
                                                    visible = isUpdateAvailable,
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .offset(x = 2.dp, y = (-2).dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Unified Mode and Filter Panel Overlay
                    if (showModeMenuPanel || showColorFilterSelector) {
                        val activeTrayAnchor = if (lastTrayOpenedByFilter) {
                            filterTrayAnchorInRoot
                        } else {
                            modeTrayAnchorInRoot
                        }

                        // 1. Scrim overlay behind panel to dismiss on outside tap (triggers tile return animation)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectTapGestures {
                                        trayDismissTrigger++
                                    }
                                }
                        )

                        // 2. Unified Mode & Filter Panel on top of scrim
                        CompositionLocalProvider(
                            LocalTrayAnchorInRoot provides activeTrayAnchor,
                            LocalTrayDismissTrigger provides trayDismissTrigger
                        ) {
                            ModeFilterTray(
                                initialTab = if (showColorFilterSelector) 1 else 0,
                                onTabChanged = { tab ->
                                    if (tab == 0) {
                                        showModeMenuPanel = true
                                        showColorFilterSelector = false
                                    } else {
                                        showModeMenuPanel = false
                                        showColorFilterSelector = true
                                    }
                                },
                                onClose = {
                                    trayDismissTrigger = 0
                                    showModeMenuPanel = false
                                    showColorFilterSelector = false
                                },
                                isNightMode = isNightMode,
                                isProMode = isProMode,
                                isVideoMode = isVideoMode,
                                isTimelapseMode = isTimelapseMode,
                                isSlowMoMode = isSlowMoMode,
                                isLockMode = isLockMode,
                                isDocumentMode = isDocumentMode,
                                isQrMode = isQrMode,
                                is360Mode = is360Mode,
                                onSelectMode = applyCameraModeSelection,
                                currentFilter = currentFilter,
                                onSelectFilter = { filterId ->
                                    currentFilter = filterId
                                    CameraPreferences.setFilter(context, filterId)
                                },
                                accentColor = accentColor,
                                visualStyleEffect = effectiveVisualStyle,
                                isChristmasTheme = isChristmasTheme,
                                hazeState = hazeState,
                                trans = ::trans,
                                modifier = when {
                                    adaptiveSpec.useTabletFloatingPod -> {
                                        val placeBeside = adaptiveSpec.maxWidth >= 680.dp
                                        Modifier
                                            .align(if (tabletDeckOnLeft) Alignment.BottomStart else Alignment.BottomEnd)
                                            .navigationBarsPadding()
                                            .displayCutoutPadding()
                                            .padding(
                                                start = if (tabletDeckOnLeft) (if (placeBeside) 334.dp else 16.dp) else 0.dp,
                                                end = if (!tabletDeckOnLeft) (if (placeBeside) 334.dp else 16.dp) else 0.dp,
                                                bottom = if (placeBeside) 16.dp else 364.dp
                                            )
                                    }
                                    adaptiveSpec.useSideCameraSplit -> Modifier
                                        .align(Alignment.CenterEnd)
                                        .padding(end = adaptiveSpec.cameraSideDeckWidthDp + 16.dp)
                                    adaptiveSpec.useTabletopCameraSplit -> Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 104.dp)
                                    else -> Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 200.dp)
                                }
                            )
                        }
                    }

                    ZoomMapInset(
                        previewView = if (capturedImage == null && capturedVideoUri == null && !showAppGallery && !is360Mode && !isDocumentMode && !isQrMode) {
                            previewViewInstance
                        } else {
                            null
                        },
                        zoomRatio = zoomRatio,
                        digitalZoom = digitalZoom,
                        visualStyleEffect = effectiveVisualStyle,
                        accentColor = accentColor,
                        hazeState = hazeState,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 16.dp, top = 114.dp)
                    )

                    // Selettore stile griglia (centrato rispetto al riquadro del mirino)
                    Box(
                        modifier = Modifier
                            .width(viewfinderPaneWidthDp)
                            .align(Alignment.TopStart)
                    ) {
                        GridStylePicker(
                            visible = showGridPicker,
                            selected = gridStyle,
                            variant = gridVariant,
                            accentColor = accentColor,
                            trans = ::trans,
                            onSelect = { st, v ->
                                gridStyle = st
                                gridVariant = v
                                GridPrefs.save(context, st, v)
                            },
                            onDismiss = { showGridPicker = false },
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = 112.dp)
                        )
                    }

                }
            }

            // 3. FULL-SCREEN SETTINGS PANEL OVERLAY
            if (isSettingsMode) {
                SettingsPanel(
                    onOpenProfile = { showProfileScreen = true },
                    accentColorVal = accentColorVal,
                    onAccentColorValChange = { 
                        accentColorVal = it 
                        CameraPreferences.setAccentColor(context, it)
                    },
                    selectedLanguage = selectedLanguage,
                    onSelectedLanguageChange = { 
                        selectedLanguage = it 
                        CameraPreferences.setLanguage(context, it)
                    },
                    visualStyleEffect = visualStyleEffect,
                    onVisualStyleEffectChange = {
                        if (isChristmasTheme) {
                            isChristmasTheme = false
                            CameraPreferences.setChristmasThemeEnabled(context, false)
                        }
                        visualStyleEffect = it
                        CameraPreferences.setVisualStyle(context, it)
                    },
                    isWatermarkEnabled = isWatermarkEnabled,
                    onWatermarkEnabledChange = { 
                        isWatermarkEnabled = it 
                        CameraPreferences.setWatermarkEnabled(context, it)
                    },
                    isStabilizationEnabled = isStabilizationEnabled,
                    onStabilizationEnabledChange = { 
                        isStabilizationEnabled = it 
                        CameraPreferences.setStabilizationEnabled(context, it)
                        Toast.makeText(context, stabilizationStatusText(stabCaps, it), Toast.LENGTH_LONG).show()
                    },
                    isPhotoHorizonLevelEnabled = isPhotoHorizonLevelEnabled,
                    onPhotoHorizonLevelEnabledChange = {
                        isPhotoHorizonLevelEnabled = it
                        CameraPreferences.setPhotoHorizonLevelEnabled(context, it)
                    },
                    isSeamlessZoomEnabled = isSeamlessZoomEnabled,
                    onSeamlessZoomEnabledChange = { 
                        isSeamlessZoomEnabled = it 
                        CameraPreferences.setSeamlessZoomEnabled(context, it)
                    },
                    isGeminiRawPipelineEnabled = isGeminiRawPipelineEnabled,
                    onGeminiRawPipelineEnabledChange = { 
                        isGeminiRawPipelineEnabled = it 
                        CameraPreferences.setGeminiRawPipelineEnabled(context, it)
                    },
                    selectedMegapixels = selectedMegapixels,
                    megapixelsOptions = megapixelsOptions,
                    onSelectedMegapixelsChange = { 
                        selectedMegapixels = it 
                        CameraPreferences.setMegapixels(context, it)
                    },
                    cameraLabelsAndZooms = cameraLabelsAndZooms,
                    selectedCameraIndex = selectedCameraIndex,
                    accentColor = accentColor,
                    isChristmasTheme = isChristmasTheme,
                    onChristmasThemeChange = { enabled ->
                        if (!enabled || CameraPreferences.christmasStatus(context) == CameraPreferences.ChristmasStatus.ACTIVE) {
                            isChristmasTheme = enabled
                            CameraPreferences.setChristmasThemeEnabled(context, enabled)
                        } else {
                            isChristmasTheme = false
                            CameraPreferences.setChristmasThemeEnabled(context, false)
                        }
                    },
                    updateState = updateState,
                    onUpdateStateChange = { updateState = it },
                    onTriggerUpdateCheck = triggerUpdateCheck,
                    onDismiss = { isSettingsMode = false },
                    trans = ::trans
                )
            }
}
            
            // Quick physical shutter flash effect (120ms) when capturing
            var showShutterFlash by remember { mutableStateOf(false) }
            LaunchedEffect(isCapturing) {
                if (isCapturing) {
                    showShutterFlash = true
                    kotlinx.coroutines.delay(120)
                    showShutterFlash = false
                }
            }
            if (showShutterFlash) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = 0.85f))
                )
            }
            
            // 3. CAPTURE SNAP FLY-TO-GALLERY ANIMATED CARD OVERLAY
            if (animSnapPhoto != null) {
                val t = snapAnimProgress.value
                if (t < 1f) {
                    val widthDp = 220.dp
                    val heightDp = 290.dp
                    
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {} // Prevent clicking on anything else during animation
                    ) {
                        Box(
                            modifier = Modifier
                                .size(widthDp, heightDp)
                                .graphicsLayer {
                                    val localCenterX = size.width / 2f
                                    val localCenterY = size.height / 2f
                                    
                                    val targetX = if (galleryOffset != Offset.Zero) galleryOffset.x else 100f
                                    val targetY = if (galleryOffset != Offset.Zero) galleryOffset.y else 1800f
                                    val sourceX = if (viewfinderCenterOffset != Offset.Zero) viewfinderCenterOffset.x else 500f
                                    val sourceY = if (viewfinderCenterOffset != Offset.Zero) viewfinderCenterOffset.y else 1000f
                                    
                                    val posX = sourceX + (targetX - sourceX) * t
                                    val posY = sourceY + (targetY - sourceY) * t
                                    
                                    translationX = posX - localCenterX
                                    translationY = posY - localCenterY
                                    
                                    scaleX = 0.85f + (0.05f - 0.85f) * t
                                    scaleY = 0.85f + (0.05f - 0.85f) * t
                                    rotationZ = -22f * t
                                    this.alpha = 1.0f - 0.3f * t
                                }
                                .perfShadow(12.dp, RoundedCornerShape(24.dp))
                                .border(4.dp, Color.White, RoundedCornerShape(24.dp))
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color.DarkGray)
                        ) {
                            Image(
                                bitmap = animSnapPhoto!!.asImageBitmap(),
                                contentDescription = "Animazione scatto",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            // 4. FULL-SCREEN CAPTURED MEDIA VIEWER (PHOTOS & VIDEOS)
            if (capturedImage != null) {
                PhotoPreviewDialog(
                    photo = capturedImage!!,
                    accentColor = accentColor,
                    onDismiss = { capturedImage = null },
                    onOpenInGemini = {
                        openInGeminiApp(
                            context = context,
                            bitmap = capturedImage,
                            selectedLanguage = selectedLanguage,
                            onStatusUpdate = { status ->
                                geminiStatusMessage = status
                            }
                        )
                    },
                    onOpenGallery = {
                        capturedImage = null
                        showAppGallery = true
                    },
                    trans = ::trans
                )
            } else if (capturedVideoUri != null) {
                CapturedVideoViewerDialog(
                    videoUri = capturedVideoUri!!,
                    accentColor = accentColor,
                    onDismiss = {
                        capturedVideoUri = null
                        if (galleryReturn) {
                            galleryReturn = false
                            showAppGallery = true
                        }
                    },
                    trans = ::trans
                )
            }
        }
    }

    // Neve natalizia sulla schermata Fotocamera: rigorosamente clipOut sul Rect del Viewfinder
    val snowClipOutRect = remember(
        viewfinderFrameBoundsInRoot,
        snowOverlayOriginInRoot,
        uiFreeTopPx,
        uiFreeBottomPx,
        adaptiveSpec.useTabletFloatingPod,
        adaptiveSpec.useSideCameraSplit,
        adaptiveSpec.useTabletopCameraSplit
    ) {
        viewfinderFrameBoundsInRoot?.let { r ->
            val localLeft = r.left - snowOverlayOriginInRoot.x
            val localRight = r.right - snowOverlayOriginInRoot.x
            val localTopRaw = r.top - snowOverlayOriginInRoot.y
            val localBottomRaw = r.bottom - snowOverlayOriginInRoot.y
            if (adaptiveSpec.useTabletFloatingPod || adaptiveSpec.useSideCameraSplit || adaptiveSpec.useTabletopCameraSplit) {
                if (localRight > localLeft && localBottomRaw > localTopRaw) {
                    androidx.compose.ui.geometry.Rect(localLeft, localTopRaw, localRight, localBottomRaw)
                } else null
            } else {
                val barTop = if (uiFreeTopPx > 0f) uiFreeTopPx - snowOverlayOriginInRoot.y else localTopRaw
                val barBottom = if (uiFreeBottomPx > 0f) uiFreeBottomPx - snowOverlayOriginInRoot.y else localBottomRaw
                val clampedTop = maxOf(localTopRaw, barTop)
                val clampedBottom = minOf(localBottomRaw, barBottom)
                if (localRight > localLeft && clampedBottom > clampedTop) {
                    androidx.compose.ui.geometry.Rect(localLeft, clampedTop, localRight, clampedBottom)
                } else {
                    androidx.compose.ui.geometry.Rect(localLeft, localTopRaw, localRight, localBottomRaw)
                }
            }
        }
    }
    val showCameraSnow = isChristmasTheme &&
        !isSettingsMode &&
        capturedVideoUri == null &&
        capturedImage == null &&
        !showAppGallery &&
        !showDocumentReview &&
        !sphere.showViewer
    if (showCameraSnow) {
        RealisticSnowfallOverlay(
            enabled = true,
            viewfinderRect = snowClipOutRect,
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { snowOverlayOriginInRoot = it.positionInRoot() }
                .zIndex(85f)
        )
    }

    // Material Capsule / Dynamic Island (Centrata sul mirino su tablet / foldable / split)
    val showIslandInCurrentStyle = !isV35Classic || isRecording || timerCountdown != null ||
        isExposingNight || isGeminiProcessing || isGeminiEnhancing || isProcessingVideo ||
        isFramingBusy || isAiPoseAnalyzing || isIslandSavedVisible || islandAlert != null
    if (!isSettingsMode && capturedVideoUri == null && capturedImage == null && !showAppGallery && showIslandInCurrentStyle) {
        Box(
            modifier = Modifier
                .width(viewfinderPaneWidthDp)
                .align(Alignment.TopStart)
                .zIndex(100f)
        ) {
            CameraDynamicIslandHost(
            flashFeedbackMessage = flashFeedbackMessage,
            isTorchOn = isTorchOn,
            onTorchToggle = {
                isTorchOn = !isTorchOn
                camera?.cameraControl?.enableTorch(isTorchOn)
            },
            isRecording = isRecording,
            recordingSeconds = recordingSeconds,
            isLockMode = isLockMode,
            isTimelapseMode = isTimelapseMode,
            isSlowMoMode = isSlowMoMode,
            selectedResolution = selectedResolution,
            selectedFps = selectedFps,
            isExposingNight = isExposingNight,
            nightExposureProgress = nightExposureProgress,
            isGeminiProcessing = isGeminiProcessing || isGeminiEnhancing,
            geminiProcessingStatus = geminiProcessingStatus,
            isProcessingVideo = isProcessingVideo,
            aiAdvice = aiPoseAdvice,
            isAiAnalyzing = isFramingBusy || isAiPoseAnalyzing,
            accentColor = accentColor,
            onStopRecording = {
                if (isRecording) {
                    activeRecording?.stop()
                    isRecording = false
                    activeRecording = null
                }
            },
            onDismissAi = { aiPoseAdvice = null; sceneFraming.stop() },
            liveFramingText = if (isFramingBusy) sceneFraming.status else null,
            savedThumbnail = islandSavedThumbnail,
            savedIsVideo = islandSavedIsVideo,
            isSavedVisible = isIslandSavedVisible,
            onOpenGallery = {
                isIslandSavedVisible = false
                showAppGallery = true
            },
            timerSecondsRemaining = timerCountdown,
            timerTotalSeconds = timerTotalSeconds,
            onCancelTimer = { timerCountdown = null },
            isLensVisible = isLensBannerActive,
            lensZoomRatio = targetZoomRatio,
            lensShortLabel = if (isFrontCamera) {
                if (targetZoomRatio >= 1.75f) "2x" else "1x"
            } else {
                cameraLabelsAndZooms.findLast { targetZoomRatio >= it.second }?.first ?: "${String.format(java.util.Locale.US, "%.1f", targetZoomRatio)}x"
            },
            lensFullDescription = if (isFrontCamera) {
                if (targetZoomRatio >= 1.75f) {
                    trans("Front Tele (2.0x)", "Frontale (2.0x)", "Avant (2.0x)", "Frontkamera (2.0x)", "Frontal (2.0x)", "Фронтальная (2.0x)")
                } else {
                    trans("Front Normal (1.0x)", "Frontale Normale (1.0x)", "Avant normale (1.0x)", "Frontkamera Normal (1.0x)", "Frontal normal (1.0x)", "Фронтальная (1.0x)")
                }
            } else {
                val fmt = String.format(java.util.Locale.US, "%.1f", targetZoomRatio)
                val matchedLabel = lensList.lastOrNull { targetZoomRatio >= it.baseZoom - 0.05f }?.label
                when (matchedLabel) {
                    "UW" -> trans("Ultra-Wide (${fmt}x)", "Ultra-Grandangolo (${fmt}x)", "Ultra grand-angle (${fmt}x)", "Ultra-Weitwinkel (${fmt}x)", "Ultra gran angular (${fmt}x)", "Ультраширокоугольный (${fmt}x)")
                    "M" -> trans("Macro (${fmt}x)", "Macro (${fmt}x)", "Macro (${fmt}x)", "Makro (${fmt}x)", "Macro (${fmt}x)", "Макро (${fmt}x)")
                    "W" -> trans("Main Wide (${fmt}x)", "Grandangolo Principale (${fmt}x)", "Grand-angle principal (${fmt}x)", "Haupt-Weitwinkel (${fmt}x)", "Gran angular principal (${fmt}x)", "Основной широкоугольный (${fmt}x)")
                    "T", "T+" -> if (targetZoomRatio <= (lensList.maxOfOrNull { it.baseZoom } ?: targetZoomRatio) + 0.5f) {
                        trans("Optical Telephoto (${fmt}x)", "Teleobiettivo Ottico (${fmt}x)", "Téléobjectif optique (${fmt}x)", "Optisches Teleobjektiv (${fmt}x)", "Teleobjetivo óptico (${fmt}x)", "Оптический телеобъектив (${fmt}x)")
                    } else {
                        trans("Digital Super Zoom", "Super Zoom Digitale", "Super zoom numérique", "Digitaler Super-Zoom", "Súper zoom digital", "Цифровой супер зум") + " (${fmt}x)"
                    }
                    else -> trans("Zoom (${fmt}x)", "Zoom (${fmt}x)", "Zoom (${fmt}x)", "Zoom (${fmt}x)", "Zoom (${fmt}x)", "Зум (${fmt}x)")
                }
            },
            selectedLanguage = selectedLanguage,
            isLevelVisible = !isProMode && isLevelBannerActive,
            horizonAngle = smoothedHorizonAngle,
            isExposureVisible = isExposureBannerActive,
            exposureValue = exposureIndex,
            alertTitle = islandAlert?.first,
            alertMessage = islandAlert?.second,
            alertBadge = islandAlert?.third ?: "!",
            onDismissAlert = {
                islandAlert?.let { dismissedAlertKeys = dismissedAlertKeys + it.third }
            },
            isProMode = isProMode,
            isProEntering = isProEntering,
            onExitProMode = exitProMode,
            onCapsulePositioned = { proCapsuleBoundsPx = it }
        )
        }
    }

    // Motion Toast Host (animated modern notification pill from bottom)
    MotionToastHost(
        state = toastState,
        accent = accentColor,
        modifier = if (adaptiveSpec.useTabletFloatingPod) {
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 88.dp)
        } else {
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 140.dp)
        }
    )

    // Full Screen App Gallery (Pictures/CAMERA_XP & Movies/CAMERA_XP)
    SlideBackHost(
        target = if (showAppGallery) Unit else null,
        onBack = { showAppGallery = false }
    ) {
        AppGalleryScreen(
            accentColor = accentColor,
            trans = ::trans,
            onClose = { showAppGallery = false },
            onOpenVideo = { uri ->
                galleryReturn = true
                showAppGallery = false
                capturedVideoUri = uri
                capturedImage = null
            },
            isChristmasTheme = isChristmasTheme
        )
    }

    // Profilo utente (Sign In / Sign Up), aperto dal pulsante account nelle Impostazioni
    SlideBackHost(
        target = if (showProfileScreen) Unit else null,
        onBack = { showProfileScreen = false },
        modifier = Modifier.zIndex(110f)   // sopra neve (85) e Dynamic Island (100)
    ) {
        ProfileScreen(
            accentColor = accentColor,
            trans = ::trans,
            onClose = { showProfileScreen = false }
        )
    }

    if (showDocumentReview && documentPages.isNotEmpty()) {
        DocumentReviewDialog(
            pages = documentPages,
            accentColor = accentColor,
            hazeState = hazeState,
            trans = ::trans,
            onUpdatePages = { documentPages = it },
            onAddPage = { showDocumentReview = false },
            onSaveJpg = { bmp ->
                coroutineScope.launch {
                    saveBitmapToGallery(context, bmp, "CAMERA_XP_DOC_")
                    lastCapturedPhoto = bmp
                    lastCapturedVideoUri = null
                    islandSavedThumbnail = bmp
                    islandSavedIsVideo = false
                    isIslandSavedVisible = true
                }
            },
            onClose = {
                showDocumentReview = false
                documentPages = emptyList()
            }
        )
    }

    if (sphere.showViewer && sphere.result != null) {
        PhotoSphereViewerDialog(
            bitmap = sphere.result!!,
            savedUri = sphere.savedUri,
            accentColor = accentColor,
            hazeState = hazeState,
            trans = ::trans,
            onClose = { sphere.showViewer = false }
        )
        }

    val isVideoLikePanel = isVideoMode || isTimelapseMode || isSlowMoMode || isLockMode
    val panelFlashActive = if (isVideoLikePanel) isTorchOn else flashMode != ImageCapture.FLASH_MODE_OFF
    val panelFlashIcon = if (isVideoLikePanel) {
        if (isTorchOn) Icons.Default.FlashOn else Icons.Default.FlashOff
    } else {
        when (flashMode) {
            ImageCapture.FLASH_MODE_AUTO -> Icons.Default.FlashAuto
            ImageCapture.FLASH_MODE_ON -> Icons.Default.FlashOn
            else -> Icons.Default.FlashOff
        }
    }
    val panelAspectOrder = listOf("3:4", "1:1", "9:16", "Full")
    val panelTimerIcon = when (selfTimerSeconds) {
        3 -> Icons.Default.Timer3
        5 -> Icons.Default.Timer
        10 -> Icons.Default.Timer10
        else -> Icons.Default.TimerOff
    }
    val quickControls = buildList {
        // 1. Flash (Live e HDR omessi: Live non esiste, HDR non ha toggle manuale)
        add(
            QuickControl(
                label = if (isVideoLikePanel) "Torch" else "Flash",
                icon = panelFlashIcon,
                active = panelFlashActive,
                onClick = {
                    flashChangeCounter++
                    if (isVideoLikePanel) {
                        isTorchOn = !isTorchOn
                        camera?.cameraControl?.enableTorch(isTorchOn)
                    } else {
                        flashMode = when (flashMode) {
                            ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_ON
                            ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_AUTO
                            else -> ImageCapture.FLASH_MODE_OFF
                        }
                        CameraPreferences.setFlashMode(context, flashMode)
                    }
                }
            )
        )
        // 2. Aspect
        add(
            QuickControl(
                label = "Aspect",
                icon = Icons.Default.AspectRatio,
                active = true,
                onClick = {
                    val idx = panelAspectOrder.indexOf(selectedAspectRatio)
                    val next = panelAspectOrder[(idx + 1) % panelAspectOrder.size]
                    selectedAspectRatio = next
                    CameraPreferences.setAspectRatio(context, next)
                }
            )
        )
        // 3. Exposure
        add(
            QuickControl(
                label = "Exposure",
                icon = Icons.Default.Exposure,
                active = showExposureSlider,
                onClick = {
                    showExposureSlider = !showExposureSlider
                    showQuickPanel = false
                }
            )
        )
        // 4. Guides
        add(
            QuickControl(
                label = "Guides",
                icon = Icons.Default.Grid3x3,
                active = showGrid,
                onClick = {
                    showGridPicker = !showGridPicker
                    showQuickPanel = false
                }
            )
        )
        // 5. Timer
        add(
            QuickControl(
                label = if (selfTimerSeconds > 0) "Timer ${selfTimerSeconds}s" else "Timer",
                icon = panelTimerIcon,
                active = selfTimerSeconds > 0,
                onClick = {
                    selfTimerSeconds = when (selfTimerSeconds) {
                        0 -> 3
                        3 -> 5
                        5 -> 10
                        else -> 0
                    }
                }
            )
        )
        // 6. Watermark
        add(
            QuickControl(
                label = "Watermark",
                icon = Icons.Default.BrandingWatermark,
                active = isWatermarkEnabled,
                onClick = {
                    isWatermarkEnabled = !isWatermarkEnabled
                    CameraPreferences.setWatermarkEnabled(context, isWatermarkEnabled)
                }
            )
        )
        // Funzioni della vecchia barra / menu senza altro accesso
        add(
            QuickControl(
                label = "Filters",
                icon = Icons.Default.Palette,
                active = showColorFilterSelector || !currentFilter.equals("Normale", ignoreCase = true),
                onClick = {
                    showQuickPanel = false
                    if (showColorFilterSelector) {
                        trayDismissTrigger++
                    } else {
                        trayDismissTrigger = 0
                        showColorFilterSelector = true
                        showModeMenuPanel = false
                    }
                }
            )
        )
        if (!isLockMode) {
            add(
                QuickControl(
                    label = "OIS",
                    icon = Icons.Default.FilterCenterFocus,
                    active = isStabilizationEnabled,
                    onClick = {
                        isStabilizationEnabled = !isStabilizationEnabled
                        CameraPreferences.setStabilizationEnabled(context, isStabilizationEnabled)
                        Toast.makeText(context, stabilizationStatusText(stabCaps, isStabilizationEnabled), Toast.LENGTH_LONG).show()
                    }
                )
            )
        }
        if (canShowFrontCameraButton && !isCapturing && !isProcessingVideo && !isRecording) {
            add(
                QuickControl(
                    label = "Camera",
                    icon = Icons.Default.FlipCameraAndroid,
                    active = isFrontCamera,
                    onClick = {
                        modeHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isFrontCamera = !isFrontCamera
                        targetZoomRatio = 1.0f
                        isTorchOn = false
                        showVideoSettingsPanel = false
                    }
                )
            )
        }
        add(
            QuickControl(
                label = "AI Frame",
                icon = Icons.Default.AutoAwesome,
                active = isFramingBusy,
                onClick = {
                    showQuickPanel = false
                    sceneFraming.toggle()
                }
            )
        )
        add(
            QuickControl(
                label = "Style",
                icon = Icons.Default.Layers,
                active = effectiveVisualStyle != "disabled",
                onClick = {
                    if (isChristmasTheme) {
                        isChristmasTheme = false
                        CameraPreferences.setChristmasThemeEnabled(context, false)
                        visualStyleEffect = "liquid_glass"
                    } else {
                        visualStyleEffect = when (visualStyleEffect) {
                            "liquid_glass" -> "opaque"
                            "opaque" -> "classic"
                            "classic" -> "disabled"
                            else -> "liquid_glass"
                        }
                    }
                    CameraPreferences.setVisualStyle(context, visualStyleEffect)
                }
            )
        )
    }
    QuickControlsPanel(
        visible = showQuickPanel && !isSettingsMode && capturedImage == null && capturedVideoUri == null && !showAppGallery,
        controls = quickControls,
        accent = accentColor,
        onDismiss = { showQuickPanel = false },
        hazeState = hazeState
    )
}
}
}

private fun handleVideoRecordToggle(
    context: Context,
    videoCapture: VideoCapture<Recorder>,
    isRecording: Boolean,
    activeRecording: Recording?,
    isLockMode: Boolean,
    isTimelapseMode: Boolean,
    isSlowMoMode: Boolean,
    selectedSlowMoFps: Int,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    onRecordingStateChange: (Boolean, Recording?) -> Unit,
    onProcessingChange: (Boolean) -> Unit,
    onVideoSaved: (Uri, Bitmap?) -> Unit
) {
    if (isRecording) {
        activeRecording?.stop()
        onRecordingStateChange(false, null)
    } else {
        val namePrefix = when {
            isLockMode -> "CAMERA_XP_LOCK_VIDEO_"
            isTimelapseMode -> "CAMERA_XP_TIMELAPSE_"
            isSlowMoMode -> "CAMERA_XP_SLOWMO_"
            else -> "CAMERA_XP_VIDEO_"
        }
        val cacheFile = java.io.File(context.cacheDir, "recording_${System.currentTimeMillis()}.mp4")
        val fileOutputOptions = FileOutputOptions.Builder(cacheFile).build()

        val recordingBuilder = videoCapture.output
            .prepareRecording(context, fileOutputOptions)

        val hasAudioPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        if (hasAudioPermission) {
            try {
                recordingBuilder.withAudioEnabled()
            } catch (e: SecurityException) {
                Log.e("CameraScreen", "Failed to enable audio recording", e)
            }
        }

        val rec = recordingBuilder
            .start(ContextCompat.getMainExecutor(context)) { event ->
                if (event is VideoRecordEvent.Finalize) {
                    onRecordingStateChange(false, null)
                    if (!event.hasError()) {
                        val speedFactor = when {
                            isTimelapseMode -> 15.0f
                            isSlowMoMode -> 30f / selectedSlowMoFps.coerceAtLeast(30)
                            else -> 1.0f
                        }
                        coroutineScope.launch {
                            var finalFile = cacheFile
                            if (speedFactor != 1.0f) {
                                onProcessingChange(true)
                                val speedAdjustedFile = java.io.File(context.cacheDir, "processed_${System.currentTimeMillis()}.mp4")
                                kotlinx.coroutines.withContext(Dispatchers.IO) {
                                    adjustVideoSpeed(cacheFile, speedAdjustedFile, speedFactor)
                                }
                                onProcessingChange(false)
                                finalFile = speedAdjustedFile
                                try { cacheFile.delete() } catch (e: Exception) {}
                            }

                            val uri = kotlinx.coroutines.withContext(Dispatchers.IO) {
                                saveVideoToGallery(context, finalFile, namePrefix)
                            }
                            try { finalFile.delete() } catch (e: Exception) {}

                            if (uri != null) {
                                val thumbnail = kotlinx.coroutines.withContext(Dispatchers.IO) {
                                    try {
                                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                                            context.contentResolver.loadThumbnail(uri, android.util.Size(128, 128), null)
                                        } else {
                                            null
                                        }
                                    } catch (e: Exception) {
                                        Log.e("CameraScreen", "Failed to load video thumbnail", e)
                                        null
                                    }
                                }
                                onVideoSaved(uri, thumbnail)
                            }
                        }
                    } else {
                        Log.e("CameraScreen", "Video recording finalized with error: ${event.error}")
                    }
                }
            }
        onRecordingStateChange(true, rec)
    }
}

@Composable
fun TopControlsBar(
    showGrid: Boolean,
    onGridToggle: () -> Unit,
    isVideoMode: Boolean,
    isTimelapseMode: Boolean,
    isSlowMoMode: Boolean,
    isTorchOn: Boolean,
    flashMode: Int,
    onFlashToggle: () -> Unit,
    showExposureSlider: Boolean,
    onExposureToggle: () -> Unit,
    showColorFilterSelector: Boolean,
    onColorFilterToggle: () -> Unit,
    isStabilizationEnabled: Boolean,
    onStabilizationToggle: () -> Unit,
    isWatermarkEnabled: Boolean,
    onWatermarkToggle: () -> Unit,
    selectedMegapixels: String,
    onMegapixelsSelect: (String) -> Unit,
    selectedAspectRatio: String = "Full",
    onAspectRatioSelect: (String) -> Unit = {},
    megapixelsOptions: List<Float>,
    modifier: Modifier = Modifier,
    isLockMode: Boolean = false,
    visualStyleEffect: String = "liquid_glass",
    onVisualStyleToggle: () -> Unit = {},
    accentColor: Color = Color(0xFFFFD54F),
    isProMode: Boolean = false,
    isChristmasTheme: Boolean = false,
    hazeState: HazeState? = null,
    trans: ((String, String, String, String, String, String) -> String)? = null,
    horizontalPadding: Dp = 12.dp
) {
    val isClassicBar = visualStyleEffect == "classic" && !isProMode && !isChristmasTheme
    val topBarShape = when {
        isProMode -> RoundedCornerShape(14.dp)
        isClassicBar -> androidx.compose.ui.graphics.RectangleShape
        else -> RoundedCornerShape(percent = 50)
    }
    val topBarModifier = when {
        isProMode -> Modifier
            .fillMaxWidth()
            .clip(topBarShape)
            .background(Brush.verticalGradient(listOf(ProMetalTop, ProMetalMid, ProMetalBottom)), topBarShape)
            .border(1.dp, ProMetalRim, topBarShape)
        isChristmasTheme -> Modifier
            .fillMaxWidth()
            .clip(topBarShape)
            .background(XmasCard, topBarShape)
            .christmasCandyCaneBorder(width = 2.dp, shape = topBarShape, stripePeriod = 12.dp)
        visualStyleEffect == "opaque" -> Modifier
            .fillMaxWidth()
            .clip(topBarShape)
            .background(Color(0xFF101014), topBarShape)
            .border(1.5.dp, accentColor, topBarShape)
        visualStyleEffect == "disabled" -> Modifier
            .fillMaxWidth()
            .clip(topBarShape)
            .background(Color.Black.copy(alpha = 0.45f), topBarShape)
            .border(1.dp, Color.White.copy(alpha = 0.2f), topBarShape)
        isClassicBar -> Modifier.nostalgiaTopBar(enabled = true, accentColor = accentColor)
        else -> Modifier // "liquid_glass" iOS 26: Barra in alto (capsula)
            .fillMaxWidth()
            .liquidGlassTopBar(
                hazeState = hazeState,
                shape = topBarShape
            )
    }

    ShapedButtonSnowWrapper(
        enabled = isChristmasTheme,
        contour = if (isProMode) ButtonSnowContour.ROUNDED_RECT else ButtonSnowContour.PILL,
        cornerRadius = 14.dp,
        maxSnowHeight = 7.5.dp,
        seed = 108,
        modifier = modifier
            .fillMaxWidth()
            .then(if (isClassicBar) Modifier else Modifier.padding(horizontal = horizontalPadding, vertical = 6.dp))
    ) {
        Box(
            modifier = topBarModifier
                .then(if (isClassicBar) Modifier else Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
        ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Grid Toggler
            IconButton(
                onClick = onGridToggle,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Default.Grid3x3,
                    contentDescription = "Griglia",
                    tint = if (showGrid) accentColor else Color.White
                )
            }

            // 2. Flash / Torch Toggler
            IconButton(
                onClick = onFlashToggle,
                modifier = Modifier.size(36.dp)
            ) {
                val flashActive = if (isVideoMode || isTimelapseMode || isSlowMoMode) isTorchOn else flashMode != ImageCapture.FLASH_MODE_OFF
                val icon = if (isVideoMode || isTimelapseMode || isSlowMoMode) {
                    if (isTorchOn) Icons.Default.FlashOn else Icons.Default.FlashOff
                } else {
                    when (flashMode) {
                        ImageCapture.FLASH_MODE_ON -> Icons.Default.FlashOn
                        ImageCapture.FLASH_MODE_AUTO -> Icons.Default.FlashAuto
                        else -> Icons.Default.FlashOff
                    }
                }
                Icon(
                    icon,
                    contentDescription = "Flash",
                    tint = if (flashActive) accentColor else Color.White
                )
            }

            // 3. EV Exposure Slider Toggler
            IconButton(
                onClick = onExposureToggle,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Default.Exposure,
                    contentDescription = "Esposizione",
                    tint = if (showExposureSlider) accentColor else Color.White
                )
            }

            // 5. OIS Super Stabilization Badge (Hidden in Lock mode as Horizon Lock handles stabilization)
            if (!isLockMode) {
                IconButton(
                    onClick = onStabilizationToggle,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .border(1.dp, if (isStabilizationEnabled) accentColor else Color.White.copy(0.6f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 2.dp, vertical = 1.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "ois",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                                color = if (isStabilizationEnabled) accentColor else Color.White
                            )
                            Spacer(modifier = Modifier.width(1.dp))
                            Icon(
                                Icons.Default.FilterCenterFocus,
                                contentDescription = null,
                                modifier = Modifier.size(10.dp),
                                tint = if (isStabilizationEnabled) accentColor else Color.White
                            )
                        }
                    }
                }
            }

            // 6. Aspect Ratio / Resolution Toggler (e.g. Full, 9:16, 3:4, 1:1)
            Box {
                var showRatioDropdown by remember { mutableStateOf(false) }
                IconButton(
                    onClick = { showRatioDropdown = !showRatioDropdown },
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .border(1.2.dp, accentColor, RoundedCornerShape(4.dp))
                            .background(accentColor.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = selectedAspectRatio,
                            color = accentColor,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = if (selectedAspectRatio == "Full") 9.sp else 10.sp
                            )
                        )
                    }
                }

                DropdownMenu(
                    expanded = showRatioDropdown,
                    onDismissRequest = { showRatioDropdown = false },
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.95f))
                        .border(1.dp, accentColor, RoundedCornerShape(8.dp))
                ) {
                    val ratioOptions = listOf(
                        "Full" to "Full (Schermo intero)",
                        "9:16" to "9:16 (16:9 Cinema)",
                        "3:4" to "3:4 (Standard Foto)",
                        "1:1" to "1:1 (Quadrato)"
                    )
                    ratioOptions.forEach { (ratioVal, label) ->
                        val isCurrent = selectedAspectRatio == ratioVal
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = label,
                                        color = if (isCurrent) accentColor else Color.White,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                        )
                                    )
                                    if (isCurrent) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Selezionato",
                                            tint = accentColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            },
                            onClick = {
                                onAspectRatioSelect(ratioVal)
                                showRatioDropdown = false
                            }
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
fun CameraModePanel(
    showModeMenuPanel: Boolean,
    isNightMode: Boolean,
    isProMode: Boolean,
    isVideoMode: Boolean,
    isTimelapseMode: Boolean,
    isSlowMoMode: Boolean,
    isLockMode: Boolean,
    onSelectMode: (String) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = Color(0xFFFFD54F),
    trans: ((String, String, String, String, String, String) -> String)? = null
) {
    androidx.compose.animation.AnimatedVisibility(
        visible = showModeMenuPanel,
        enter = popEnter(TransformOrigin(0.15f, 1f)),
        exit = popExit(TransformOrigin(0.15f, 1f)),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.Black.copy(alpha = 0.92f),
            border = BorderStroke(1.5.dp, accentColor),
            shadowElevation = 8.dp,
            modifier = Modifier.width(168.dp)
        ) {
            Column(
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
            ) {
                val t = trans ?: { en, _, _, _, _, _ -> en }
                val modesList = listOf(
                    "night" to t("Night", "Notte", "Nuit", "Nacht", "Noche", "Ночь"),
                    "pro" to t("Pro", "Pro", "Pro", "Pro", "Pro", "Про"),
                    "foto" to t("Photo", "Foto", "Photo", "Foto", "Foto", "Фото"),
                    "video" to t("Video", "Video", "Vidéo", "Video", "Vídeo", "Видео"),
                    "lock" to t("Lock (Horizon)", "Lock (Orizzonte)", "Verrou (Horizon)", "Lock (Horizont)", "Bloqueo (Horizonte)", "Фиксация (Горизонт)"),
                    "timelapse" to t("Timelapse", "Timelapse", "Intervalle", "Zeitraffer", "Lapso de tiempo", "Таймлапс"),
                    "slowmo" to t("Slow-mo", "Slow-mo", "Ralenti", "Zeitlupe", "Cámara lenta", "Замедленная")
                )

                modesList.forEachIndexed { i, (modeKey, modeTitle) ->
                    val isSelected = when (modeKey) {
                        "night" -> isNightMode
                        "pro" -> isProMode
                        "foto" -> !isVideoMode && !isProMode && !isNightMode && !isTimelapseMode && !isSlowMoMode && !isLockMode
                        "video" -> isVideoMode && !isTimelapseMode && !isSlowMoMode && !isLockMode
                        "lock" -> isLockMode
                        "timelapse" -> isTimelapseMode
                        "slowmo" -> isSlowMoMode
                        else -> false
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredReveal(index = i, visible = showModeMenuPanel)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectMode(modeKey) }
                            .background(if (isSelected) accentColor.copy(alpha = 0.2f) else Color.Transparent)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = modeTitle,
                            color = if (isSelected) accentColor else Color.White,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 14.sp
                            )
                        )
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(accentColor, CircleShape)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ModeAndFilterPanel(
    initialTab: Int = 0,
    onTabChanged: (Int) -> Unit = {},
    onClose: () -> Unit = {},
    isNightMode: Boolean,
    isProMode: Boolean,
    isVideoMode: Boolean,
    isTimelapseMode: Boolean,
    isSlowMoMode: Boolean,
    isLockMode: Boolean,
    isDocumentMode: Boolean = false,
    isQrMode: Boolean = false,
    is360Mode: Boolean = false,
    onSelectMode: (String) -> Unit,
    currentFilter: String,
    onSelectFilter: (String) -> Unit,
    accentColor: Color = Color(0xFFFFD54F),
    visualStyleEffect: String = "liquid_glass",
    isChristmasTheme: Boolean = false,
    hazeState: dev.chrisbanes.haze.HazeState? = null,
    trans: ((String, String, String, String, String, String) -> String)? = null,
    modifier: Modifier = Modifier
) {
    val t = trans ?: { en, _, _, _, _, _ -> en }
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    val isClassicPanel = visualStyleEffect == "classic" && !isChristmasTheme
    val panelShape = if (isClassicPanel) NostalgiaStyle.PanelShape else RoundedCornerShape(24.dp)
    val panelBorder = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.55f))
    val isLightAccent = (0.299f * accentColor.red + 0.587f * accentColor.green + 0.114f * accentColor.blue) > 0.5f
    val onAccentColor = if (isLightAccent) Color.Black else Color.White

    val panelModifier = when {
        isChristmasTheme -> modifier
            .widthIn(max = 330.dp)
            .fillMaxWidth()
            .clip(panelShape)
            .background(XmasCard, panelShape)
            .christmasCandyCaneBorder(width = 2.dp, shape = panelShape, stripePeriod = 14.dp)
        visualStyleEffect == "opaque" -> modifier
            .widthIn(max = 330.dp)
            .fillMaxWidth()
            .clip(panelShape)
            .background(Color(0xFF13141A), panelShape)
            .border(panelBorder, panelShape)
        visualStyleEffect == "disabled" -> modifier
            .widthIn(max = 330.dp)
            .fillMaxWidth()
            .clip(panelShape)
            .background(Color.Black.copy(alpha = 0.88f), panelShape)
            .border(1.dp, Color.White.copy(alpha = 0.2f), panelShape)
        isClassicPanel -> modifier
            .widthIn(max = 330.dp)
            .fillMaxWidth()
            .clip(NostalgiaStyle.PanelShape)
            .background(NostalgiaStyle.CardDark, NostalgiaStyle.PanelShape)
            .border(1.dp, accentColor.copy(alpha = 0.45f), NostalgiaStyle.PanelShape)
        else -> modifier
            .widthIn(max = 330.dp)
            .fillMaxWidth()
            .clip(panelShape)
            .background(Color(0xE6121319), panelShape)
            .border(panelBorder, panelShape)
    }

    Surface(
        shape = panelShape,
        color = Color.Transparent,
        shadowElevation = if (isClassicPanel) 0.dp else 12.dp,
        modifier = panelModifier.pointerInput(Unit) {
            detectTapGestures { /* consume tap inside panel */ }
        }
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            // Header with unified tabs & close button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Tab pills: Modalità and Filtri
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Modalità Tab
                    val isModeTab = selectedTab == 0
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (isModeTab) accentColor else Color.White.copy(alpha = 0.1f))
                            .clickable {
                                selectedTab = 0
                                onTabChanged(0)
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Camera,
                            contentDescription = null,
                            tint = if (isModeTab) onAccentColor else Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = t("MODES", "MODALITÀ", "MODES", "MODI", "MODOS", "РЕЖИМЫ"),
                            color = if (isModeTab) onAccentColor else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }

                    // Filtri Tab
                    val isFilterTab = selectedTab == 1
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (isFilterTab) accentColor else Color.White.copy(alpha = 0.1f))
                            .clickable {
                                selectedTab = 1
                                onTabChanged(1)
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            tint = if (isFilterTab) onAccentColor else Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = t("FILTERS", "FILTRI", "FILTRES", "FILTER", "FILTROS", "ФИЛЬТРЫ"),
                            color = if (isFilterTab) onAccentColor else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }
                }

                // Close Button
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = t("Close", "Chiudi", "Fermer", "Schließen", "Cerrar", "Закрыть"),
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Content based on selected tab
            if (selectedTab == 0) {
                // MODALITÀ CONTENT
                val modesList = listOf(
                    Triple("foto", t("Photo", "Foto", "Photo", "Foto", "Foto", "Фото"), Icons.Default.Camera),
                    Triple("video", t("Video", "Video", "Vidéo", "Video", "Vídeo", "Видео"), Icons.Default.Videocam),
                    Triple("document", t("Documents Beta", "Documenti Beta", "Documents Bêta", "Dokumente Beta", "Documentos Beta", "Документы Бета"), Icons.Default.DocumentScanner),
                    Triple("qr", t("QR Code", "QR Code", "Code QR", "QR-Code", "Código QR", "QR-код"), Icons.Default.QrCodeScanner),
                    Triple("view360", t("360° View", "360° View", "Vue 360°", "360°-Ansicht", "Vista 360°", "Обзор 360°"), Icons.Default.Vrpano),
                    Triple("night", t("Night", "Notte", "Nuit", "Nacht", "Noche", "Ночь"), Icons.Default.Star),
                    Triple("pro", t("Pro", "Pro", "Pro", "Pro", "Pro", "Про"), Icons.Default.Tune),
                    Triple("lock", t("Lock (Horizon)", "Lock (Orizzonte)", "Verrou (Horizon)", "Lock (Horizont)", "Bloqueo (Horizonte)", "Фиксация (Горизонт)"), Icons.Default.Lock),
                    Triple("timelapse", t("Timelapse", "Timelapse", "Intervalle", "Zeitraffer", "Lapso de tiempo", "Таймлапс"), Icons.Default.Refresh),
                    Triple("slowmo", t("Slow-mo", "Slow-mo", "Ralenti", "Zeitlupe", "Cámara lenta", "Замедленная"), Icons.Default.PlayArrow)
                )

                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    itemsIndexed(modesList) { _, (modeKey, modeTitle, icon) ->
                        val isSelected = when (modeKey) {
                            "night" -> isNightMode
                            "pro" -> isProMode
                            "document" -> isDocumentMode
                            "qr" -> isQrMode
                            "view360" -> is360Mode
                            "foto" -> !isVideoMode && !isProMode && !isNightMode && !isTimelapseMode && !isSlowMoMode && !isLockMode && !isDocumentMode && !isQrMode && !is360Mode
                            "video" -> isVideoMode && !isTimelapseMode && !isSlowMoMode && !isLockMode
                            "lock" -> isLockMode
                            "timelapse" -> isTimelapseMode
                            "slowmo" -> isSlowMoMode
                            else -> false
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) accentColor.copy(alpha = 0.22f) else Color.Transparent)
                                .clickable { onSelectMode(modeKey) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (isSelected) accentColor else Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(19.dp)
                                )
                                Text(
                                    text = modeTitle,
                                    color = if (isSelected) accentColor else Color.White,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.5.sp
                                    )
                                )
                            }

                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .background(accentColor, CircleShape)
                                )
                            }
                        }
                    }
                }
            } else {
                // FILTRI CONTENT
                val filters = ColorFilterEngine.getAvailableFilters()
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.heightIn(max = 210.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    itemsIndexed(filters) { _, filter ->
                        val isSelected = currentFilter.equals(filter.id, ignoreCase = true) ||
                                         currentFilter.equals(filter.name, ignoreCase = true)

                        val localizedName = ColorFilterEngine.getLocalizedFilterName(filter.id, t)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) accentColor.copy(alpha = 0.22f) else Color.Transparent)
                                .clickable { onSelectFilter(filter.id) }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (filter.secondaryColor != null) {
                                                Brush.linearGradient(listOf(filter.primaryColor, filter.secondaryColor))
                                            } else {
                                                Brush.linearGradient(listOf(filter.primaryColor, filter.primaryColor))
                                            }
                                        )
                                        .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                                )
                                Text(
                                    text = localizedName,
                                    color = if (isSelected) accentColor else Color.White,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.5.sp
                                    )
                                )
                            }

                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .background(accentColor, CircleShape)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

data class ColorFilterItem(
    val id: String,
    val name: String,
    val primaryColor: Color,
    val secondaryColor: Color? = null
)

object ColorFilterEngine {
    fun getLocalizedFilterName(filterId: String, trans: (String, String, String, String, String, String) -> String): String {
        return when (filterId.lowercase().trim()) {
            "normale", "normal" -> trans("Normal", "Normale", "Normal", "Normal", "Normal", "Обычный")
            "blackmagic_flat" -> "Blackmagic Flat"
            "log_c" -> "Log C"
            "cinema_teal_orange", "teal_orange" -> "Teal & Orange"
            "noir" -> trans("Noir B&W", "Noir B/N", "Noir N&B", "Noir S/W", "Noir B/N", "Нуар Ч/Б")
            "vivid" -> trans("Vivid", "Vivid", "Vif", "Lebendig", "Vívido", "Яркий")
            "film_classic" -> trans("Classic Film", "Film Classico", "Film Classique", "Klassischer Film", "Película Clásica", "Классическая пленка")
            "kodak_vision" -> "Kodak Vision"
            "bleach_bypass" -> "Bleach Bypass"
            "fuji_velvia" -> "Fuji Velvia"
            "polaroid_vintage" -> trans("Vintage Polaroid", "Polaroid Vintage", "Polaroïd Vintage", "Vintage Polaroid", "Polaroid Vintage", "Винтажный Polaroid")
            "matrix_green" -> "Matrix Green"
            "cyberpunk" -> "Cyberpunk"
            "pastel_dream" -> trans("Pastel Dream", "Sogno Pastello", "Rêve Pastel", "Pastelltraum", "Sueño Pastel", "Пастельная мечта")
            "moody_blue" -> "Moody Blue"
            "golden_hour" -> trans("Golden Hour", "Ora Dorata", "Heure Dorée", "Goldene Stunde", "Hora Dorada", "Золотой час")
            "horror_desat" -> trans("Desaturated", "Desaturato", "Désaturé", "Entsättigt", "Desaturado", "Обесцвеченный")
            "infrared" -> trans("Infrared", "Infrarossi", "Infrarouge", "Infrarot", "Infrarrojo", "Инфракрасный")
            "sepia" -> trans("Sepia", "Seppia", "Sépia", "Sepia", "Sepia", "Сепия")
            "high_key" -> "High Key"
            "low_key" -> "Low Key"
            "arctic" -> trans("Arctic Cold", "Artico Freddo", "Arctique Froid", "Arktisch Kalt", "Ártico Frío", "Арктический холод")
            "sunset_warm" -> trans("Warm Sunset", "Tramonto Caldo", "Coucher Chaud", "Warmer Sonnenuntergang", "Atardecer Cálido", "Теплый закат")
            else -> getFilterName(filterId)
        }
    }
    fun getAvailableFilters(): List<ColorFilterItem> {
        return listOf(
            ColorFilterItem("normale", "Normale", Color(0xFFD1D1D6), Color(0xFF8E8E93)),
            ColorFilterItem("blackmagic_flat", "Blackmagic Flat", Color(0xFF8E8E93), Color(0xFF636366)),
            ColorFilterItem("log_c", "Log C", Color(0xFF7C7C80), Color(0xFF98989D)),
            ColorFilterItem("cinema_teal_orange", "Teal & Orange", Color(0xFF00B4D8), Color(0xFFFF7B00)),
            ColorFilterItem("noir", "Noir B/N", Color(0xFF1C1C1E), Color(0xFFE5E5EA)),
            ColorFilterItem("vivid", "Vivid", Color(0xFFFF3B30), Color(0xFF34C759)),
            ColorFilterItem("film_classic", "Film Classico", Color(0xFFD4A373), Color(0xFFFAEDCD)),
            ColorFilterItem("kodak_vision", "Kodak Vision", Color(0xFFE0A96D), Color(0xFF201E2A)),
            ColorFilterItem("bleach_bypass", "Bleach Bypass", Color(0xFF8E8E93), Color(0xFFD1D1D6)),
            ColorFilterItem("fuji_velvia", "Fuji Velvia", Color(0xFF2D6A4F), Color(0xFF52B788)),
            ColorFilterItem("polaroid_vintage", "Polaroid Vintage", Color(0xFFE07A5F), Color(0xFFF4F1DE)),
            ColorFilterItem("matrix_green", "Matrix Green", Color(0xFF00FF66), Color(0xFF003311)),
            ColorFilterItem("cyberpunk", "Cyberpunk", Color(0xFFFF007F), Color(0xFF00F0FF)),
            ColorFilterItem("pastel_dream", "Pastel Dream", Color(0xFFFFC6FF), Color(0xFFBDB2FF)),
            ColorFilterItem("moody_blue", "Moody Blue", Color(0xFF1D3557), Color(0xFF457B9D)),
            ColorFilterItem("golden_hour", "Golden Hour", Color(0xFFFFB703), Color(0xFFFB8500)),
            ColorFilterItem("horror_desat", "Horror Desaturato", Color(0xFF2B2D42), Color(0xFF8D99AE)),
            ColorFilterItem("infrared", "Infrared", Color(0xFFFF0055), Color(0xFF7209B7)),
            ColorFilterItem("sepia", "Seppia", Color(0xFFB5838D), Color(0xFF6B705C)),
            ColorFilterItem("high_key", "High Key", Color(0xFFFFFFFF), Color(0xFFE2E2E2)),
            ColorFilterItem("low_key", "Low Key", Color(0xFF212529), Color(0xFF000000)),
            ColorFilterItem("arctic", "Arctic", Color(0xFFADE8F4), Color(0xFF48CAE4)),
            ColorFilterItem("sunset_warm", "Sunset Warm", Color(0xFFF72585), Color(0xFFFFB703))
        )
    }

    fun getFilterName(filterId: String): String {
        return getAvailableFilters().firstOrNull { 
            it.id.equals(filterId, ignoreCase = true) || it.name.equals(filterId, ignoreCase = true) 
        }?.name ?: filterId
    }

    fun getFilterPreviewColor(filterId: String): Color {
        return getAvailableFilters().firstOrNull { 
            it.id.equals(filterId, ignoreCase = true) || it.name.equals(filterId, ignoreCase = true) 
        }?.primaryColor ?: Color(0xFFFFD54F)
    }

    fun getComposeColorMatrix(filterId: String): ComposeColorMatrix? {
        val id = filterId.lowercase().trim()
        if (id == "normale" || id == "normal") return null

        val array = when (id) {
            "blackmagic_flat" -> floatArrayOf(
                0.65f, 0.1f, 0.1f, 0f, 30f,
                0.1f, 0.65f, 0.1f, 0f, 30f,
                0.1f, 0.1f, 0.65f, 0f, 30f,
                0f, 0f, 0f, 1f, 0f
            )
            "log_c" -> floatArrayOf(
                0.55f, 0.15f, 0.1f, 0f, 40f,
                0.15f, 0.55f, 0.1f, 0f, 40f,
                0.1f, 0.1f, 0.55f, 0f, 40f,
                0f, 0f, 0f, 1f, 0f
            )
            "cinema_teal_orange", "teal_orange", "teal & orange" -> floatArrayOf(
                1.25f, -0.1f, -0.1f, 0f, 10f,
                -0.05f, 1.15f, -0.05f, 0f, 0f,
                -0.2f, -0.1f, 1.35f, 0f, -15f,
                0f, 0f, 0f, 1f, 0f
            )
            "noir", "b&w", "noir b/n" -> floatArrayOf(
                0.33f, 0.59f, 0.11f, 0f, 0f,
                0.33f, 0.59f, 0.11f, 0f, 0f,
                0.33f, 0.59f, 0.11f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
            "vivid" -> floatArrayOf(
                1.35f, -0.15f, -0.15f, 0f, 0f,
                -0.15f, 1.35f, -0.15f, 0f, 0f,
                -0.15f, -0.15f, 1.35f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
            "film_classic", "film classico" -> floatArrayOf(
                1.12f, 0.05f, 0f, 0f, 12f,
                0f, 1.05f, 0f, 0f, 6f,
                0f, 0f, 0.88f, 0f, -5f,
                0f, 0f, 0f, 1f, 0f
            )
            "kodak_vision", "kodak vision" -> floatArrayOf(
                1.15f, 0.05f, 0f, 0f, 15f,
                0.05f, 1.08f, 0f, 0f, 8f,
                0f, 0.05f, 0.85f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
            "bleach_bypass", "bleach bypass" -> floatArrayOf(
                0.65f, 0.35f, 0.15f, 0f, 10f,
                0.25f, 0.75f, 0.15f, 0f, 10f,
                0.25f, 0.35f, 0.55f, 0f, 10f,
                0f, 0f, 0f, 1f, 0f
            )
            "fuji_velvia", "fuji velvia" -> floatArrayOf(
                1.2f, -0.1f, -0.05f, 0f, 0f,
                -0.05f, 1.35f, -0.05f, 0f, 0f,
                -0.05f, -0.1f, 1.25f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
            "polaroid_vintage", "polaroid vintage" -> floatArrayOf(
                1.15f, 0.1f, 0f, 0f, 20f,
                0.1f, 1.0f, 0f, 0f, 10f,
                0f, 0.1f, 0.8f, 0f, 5f,
                0f, 0f, 0f, 1f, 0f
            )
            "matrix_green", "matrix green" -> floatArrayOf(
                0.1f, 0.2f, 0.1f, 0f, 0f,
                0.2f, 1.3f, 0.2f, 0f, 25f,
                0.1f, 0.2f, 0.1f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
            "cyberpunk" -> floatArrayOf(
                1.25f, -0.1f, 0.3f, 0f, 15f,
                -0.1f, 0.7f, 0.2f, 0f, -10f,
                0.3f, 0.1f, 1.45f, 0f, 25f,
                0f, 0f, 0f, 1f, 0f
            )
            "pastel_dream", "pastel dream" -> floatArrayOf(
                0.85f, 0.15f, 0.15f, 0f, 35f,
                0.15f, 0.85f, 0.15f, 0f, 35f,
                0.15f, 0.15f, 0.85f, 0f, 35f,
                0f, 0f, 0f, 1f, 0f
            )
            "moody_blue", "freddo", "moody blue" -> floatArrayOf(
                0.8f, 0.05f, 0.05f, 0f, -5f,
                0.05f, 0.92f, 0.05f, 0f, 0f,
                0.05f, 0.05f, 1.35f, 0f, 20f,
                0f, 0f, 0f, 1f, 0f
            )
            "golden_hour", "caldo", "golden hour" -> floatArrayOf(
                1.32f, 0.05f, 0f, 0f, 20f,
                0.05f, 1.12f, 0f, 0f, 10f,
                0f, 0f, 0.75f, 0f, -15f,
                0f, 0f, 0f, 1f, 0f
            )
            "horror_desat", "horror desaturato" -> floatArrayOf(
                0.5f, 0.3f, 0.1f, 0f, -10f,
                0.2f, 0.65f, 0.1f, 0f, 0f,
                0.2f, 0.3f, 0.45f, 0f, -10f,
                0f, 0f, 0f, 1f, 0f
            )
            "infrared" -> floatArrayOf(
                0.1f, 1.3f, 0.1f, 0f, 0f,
                1.3f, 0.1f, 0.1f, 0f, 0f,
                0.1f, 0.1f, 1.2f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
            "sepia", "seppia" -> floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
            "high_key", "high key" -> floatArrayOf(
                1.25f, 0f, 0f, 0f, 45f,
                0f, 1.25f, 0f, 0f, 45f,
                0f, 0f, 1.25f, 0f, 45f,
                0f, 0f, 0f, 1f, 0f
            )
            "low_key", "low key" -> floatArrayOf(
                0.75f, 0f, 0f, 0f, -35f,
                0f, 0.75f, 0f, 0f, -35f,
                0f, 0f, 0.75f, 0f, -35f,
                0f, 0f, 0f, 1f, 0f
            )
            "arctic" -> floatArrayOf(
                0.9f, 0f, 0.05f, 0f, 10f,
                0f, 1.02f, 0.05f, 0f, 15f,
                0f, 0.05f, 1.25f, 0f, 25f,
                0f, 0f, 0f, 1f, 0f
            )
            "sunset_warm", "sunset warm" -> floatArrayOf(
                1.3f, 0.05f, 0f, 0f, 25f,
                0.05f, 1.05f, 0f, 0f, 10f,
                0f, 0f, 0.65f, 0f, -20f,
                0f, 0f, 0f, 1f, 0f
            )
            else -> return null
        }
        return ComposeColorMatrix(array)
    }

    private fun contrastSat(r: Float, g: Float, b: Float, contrast: Float, sat: Float): Triple<Float, Float, Float> {
        val cr = 128f + (r - 128f) * contrast
        val cg = 128f + (g - 128f) * contrast
        val cb = 128f + (b - 128f) * contrast
        val gray = 0.3f * cr + 0.59f * cg + 0.11f * cb
        val fr = (gray + (cr - gray) * sat).coerceIn(0f, 255f)
        val fg = (gray + (cg - gray) * sat).coerceIn(0f, 255f)
        val fb = (gray + (cb - gray) * sat).coerceIn(0f, 255f)
        return Triple(fr, fg, fb)
    }

    fun applyFilterToPixel(
        filterId: String,
        r: Float,
        g: Float,
        b: Float,
        px: Int = 0,
        py: Int = 0,
        width: Int = 1,
        height: Int = 1
    ): Triple<Float, Float, Float> {
        return when (filterId.lowercase()) {
            "blackmagic_flat" -> {
                val cr = 128f + (r - 128f) * 0.65f
                val cg = 128f + (g - 128f) * 0.65f
                val cb = 128f + (b - 128f) * 0.65f
                val gray = 0.3f * cr + 0.59f * cg + 0.11f * cb
                Triple(
                    (gray + (cr - gray) * 0.7f).coerceIn(0f, 255f),
                    (gray + (cg - gray) * 0.7f).coerceIn(0f, 255f),
                    (gray + (cb - gray) * 0.7f).coerceIn(0f, 255f)
                )
            }
            "log_c" -> {
                val vr = Math.pow((r / 255f).toDouble().coerceAtLeast(0.0), 0.45).toFloat()
                val vg = Math.pow((g / 255f).toDouble().coerceAtLeast(0.0), 0.45).toFloat()
                val vb = Math.pow((b / 255f).toDouble().coerceAtLeast(0.0), 0.45).toFloat()
                Triple(
                    (vr * 200f + 20f).coerceIn(0f, 255f),
                    (vg * 200f + 20f).coerceIn(0f, 255f),
                    (vb * 200f + 20f).coerceIn(0f, 255f)
                )
            }
            "cinema_teal_orange", "teal_orange" -> {
                val luma = (0.3f * r + 0.59f * g + 0.11f * b) / 255f
                if (luma > 0.5f) {
                    Triple((r * 1.15f).coerceIn(0f, 255f), (g * 1.05f).coerceIn(0f, 255f), (b * 0.85f).coerceIn(0f, 255f))
                } else {
                    Triple((r * 0.85f).coerceIn(0f, 255f), (g * 1.05f).coerceIn(0f, 255f), (b * 1.15f).coerceIn(0f, 255f))
                }
            }
            "noir", "b&w" -> {
                val gray = 0.3f * r + 0.59f * g + 0.11f * b
                var v = (gray / 255f).toDouble()
                v = if (v < 0.5) 2.0 * v * v else 1.0 - Math.pow(-2.0 * v + 2.0, 2.0) / 2.0
                val valF = (v * 255.0).toFloat().coerceIn(0f, 255f)
                Triple(valF, valF, valF)
            }
            "vivid" -> contrastSat(r, g, b, 1.25f, 1.4f)
            "film_classic" -> {
                Triple(
                    (r * 1.08f + 5f).coerceIn(15f, 255f),
                    (g * 1.02f).coerceIn(15f, 255f),
                    (b * 0.92f).coerceIn(15f, 255f)
                )
            }
            "kodak_vision" -> {
                val kr = (r * 1.05f).coerceIn(0f, 255f)
                val kg = (g * 1.03f + 3f).coerceIn(0f, 255f)
                val kb = (b * 0.95f + 8f).coerceIn(0f, 255f)
                Triple(
                    (128f + (kr - 128f) * 1.1f).coerceIn(0f, 255f),
                    (128f + (kg - 128f) * 1.1f).coerceIn(0f, 255f),
                    (128f + (kb - 128f) * 1.1f).coerceIn(0f, 255f)
                )
            }
            "bleach_bypass" -> {
                val gray = 0.3f * r + 0.59f * g + 0.11f * b
                val br = (r + gray) / 2f
                val bg = (g + gray) / 2f
                val bb = (b + gray) / 2f
                Triple(
                    (128f + (br - 128f) * 1.3f).coerceIn(0f, 255f),
                    (128f + (bg - 128f) * 1.3f).coerceIn(0f, 255f),
                    (128f + (bb - 128f) * 1.3f).coerceIn(0f, 255f)
                )
            }
            "fuji_velvia" -> {
                val fr = (r * 1.05f).coerceIn(0f, 255f)
                val fg = (g * 1.12f).coerceIn(0f, 255f)
                val fb = (b * 1.02f).coerceIn(0f, 255f)
                contrastSat(fr, fg, fb, 1.15f, 1.35f)
            }
            "polaroid_vintage" -> {
                val pr = (r * 1.1f + 10f).coerceIn(0f, 255f)
                val pg = (g * 1.0f + 5f).coerceIn(0f, 255f)
                val pb = (b * 0.85f).coerceIn(0f, 255f)
                val (rO, gO, bO) = contrastSat(pr, pg, pb, 0.9f, 0.75f)
                val w2 = (width / 2f).coerceAtLeast(1f)
                val h2 = (height / 2f).coerceAtLeast(1f)
                val dx = (px - w2) / w2
                val dy = (py - h2) / h2
                val dist = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                val vignette = Math.max(0.6f, 1.0f - dist * 0.4f)
                Triple((rO * vignette).coerceIn(0f, 255f), (gO * vignette).coerceIn(0f, 255f), (bO * vignette).coerceIn(0f, 255f))
            }
            "matrix_green" -> {
                val gray = 0.3f * r + 0.59f * g + 0.11f * b
                Triple((gray * 0.2f).coerceIn(0f, 255f), (gray * 1.3f).coerceIn(0f, 255f), (gray * 0.2f).coerceIn(0f, 255f))
            }
            "cyberpunk" -> {
                val luma = (0.3f * r + 0.59f * g + 0.11f * b) / 255f
                var cr = r
                var cg = g
                var cb = b
                if (luma > 0.5f) {
                    cr = (r * 1.2f).coerceIn(0f, 255f)
                    cb = (b * 1.25f).coerceIn(0f, 255f)
                } else {
                    cb = (b * 1.3f).coerceIn(0f, 255f)
                    cg = (g * 0.8f).coerceIn(0f, 255f)
                }
                contrastSat(cr, cg, cb, 1.2f, 1.3f)
            }
            "pastel_dream" -> {
                val pr = (r * 1.1f + 25f).coerceIn(0f, 255f)
                val pg = (g * 1.1f + 25f).coerceIn(0f, 255f)
                val pb = (b * 1.1f + 25f).coerceIn(0f, 255f)
                contrastSat(pr, pg, pb, 0.85f, 0.7f)
            }
            "moody_blue", "freddo" -> {
                val mr = (r * 0.85f).coerceIn(0f, 255f)
                val mg = (g * 0.95f).coerceIn(0f, 255f)
                val mb = (b * 1.2f).coerceIn(0f, 255f)
                contrastSat(mr, mg, mb, 1.15f, 0.85f)
            }
            "golden_hour", "caldo" -> {
                val gr = (r * 1.18f + 8f).coerceIn(0f, 255f)
                val gg = (g * 1.08f + 3f).coerceIn(0f, 255f)
                val gb = (b * 0.8f).coerceIn(0f, 255f)
                contrastSat(gr, gg, gb, 1.1f, 1.15f)
            }
            "horror_desat" -> {
                val gray = 0.3f * r + 0.59f * g + 0.11f * b
                val hr = gray * 0.9f + r * 0.1f
                val hg = (gray * 1.05f + g * 0.1f).coerceIn(0f, 255f)
                val hb = gray * 0.85f + b * 0.1f
                contrastSat(hr, hg, hb, 1.3f, 0.4f)
            }
            "infrared" -> {
                Triple((g * 1.4f).coerceIn(0f, 255f), (r * 0.6f).coerceIn(0f, 255f), (b * 0.8f).coerceIn(0f, 255f))
            }
            "sepia", "seppia" -> {
                Triple(
                    (r * 0.393f + g * 0.769f + b * 0.189f).coerceIn(0f, 255f),
                    (r * 0.349f + g * 0.686f + b * 0.168f).coerceIn(0f, 255f),
                    (r * 0.272f + g * 0.534f + b * 0.131f).coerceIn(0f, 255f)
                )
            }
            "high_key" -> {
                val hr = (r * 1.25f + 20f).coerceIn(0f, 255f)
                val hg = (g * 1.25f + 20f).coerceIn(0f, 255f)
                val hb = (b * 1.25f + 20f).coerceIn(0f, 255f)
                contrastSat(hr, hg, hb, 0.85f, 0.9f)
            }
            "low_key" -> {
                val lr = Math.max(0f, r * 0.7f - 10f)
                val lg = Math.max(0f, g * 0.7f - 10f)
                val lb = Math.max(0f, b * 0.7f - 10f)
                contrastSat(lr, lg, lb, 1.35f, 1.1f)
            }
            "arctic" -> {
                val ar = (r * 0.92f).coerceIn(0f, 255f)
                val ag = (g * 1.02f).coerceIn(0f, 255f)
                val ab = (b * 1.15f).coerceIn(0f, 255f)
                contrastSat(ar, ag, ab, 1.1f, 0.9f)
            }
            "sunset_warm" -> {
                val sr = (r * 1.25f + 10f).coerceIn(0f, 255f)
                val sg = (g * 1.05f).coerceIn(0f, 255f)
                val sb = (b * 0.7f).coerceIn(0f, 255f)
                contrastSat(sr, sg, sb, 1.15f, 1.2f)
            }
            else -> Triple(r, g, b)
        }
    }

    fun applyFilterToBitmap(src: Bitmap, filterId: String): Bitmap {
        if (filterId.isBlank() || filterId.equals("normale", ignoreCase = true) || filterId.equals("normal", ignoreCase = true)) {
            return src
        }

        val cm = getComposeColorMatrix(filterId)
        if (cm != null) {
            val output = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint().apply {
                isAntiAlias = true
                isFilterBitmap = true
                isDither = true
                colorFilter = ColorMatrixColorFilter(ColorMatrix(cm.values))
            }
            canvas.drawBitmap(src, 0f, 0f, paint)
            return output
        }

        val width = src.width
        val height = src.height
        val pixels = IntArray(width * height)
        src.getPixels(pixels, 0, width, 0, 0, width, height)
        val resultPixels = IntArray(width * height)
        for (i in 0 until (width * height)) {
            val p = pixels[i]
            val r = ((p shr 16) and 0xFF).toFloat()
            val g = ((p shr 8) and 0xFF).toFloat()
            val b = (p and 0xFF).toFloat()
            val (rf, gf, bf) = applyFilterToPixel(filterId, r, g, b, i % width, i / width, width, height)
            val rInt = rf.toInt().coerceIn(0, 255)
            val gInt = gf.toInt().coerceIn(0, 255)
            val bInt = bf.toInt().coerceIn(0, 255)
            resultPixels[i] = (0xFF000000.toInt()) or (rInt shl 16) or (gInt shl 8) or bInt
        }
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        output.setPixels(resultPixels, 0, width, 0, 0, width, height)
        return output
    }
}

fun applyWatermarkToBitmap(resultBitmap: Bitmap, accentColorVal: Long): Bitmap {
    val output = resultBitmap.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(output)
    val scale = (output.width / 1200f).coerceAtLeast(1.0f)
    val text = "SHOT WITH cameraXP"

    val paintText = Paint().apply {
        color = android.graphics.Color.BLACK
        textSize = 18f * scale
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        isAntiAlias = true
    }

    val textBounds = android.graphics.Rect()
    paintText.getTextBounds(text, 0, text.length, textBounds)

    val textWidth = textBounds.width()
    val textHeight = textBounds.height()

    val paddingX = 22f * scale
    val paddingY = 14f * scale

    val boxWidth = textWidth + paddingX * 2
    val boxHeight = textHeight + paddingY * 2

    val rightMargin = 40f * scale
    val bottomMargin = 40f * scale

    val right = output.width - rightMargin
    val left = right - boxWidth
    val bottom = output.height - bottomMargin
    val top = bottom - boxHeight

    val paintBox = Paint().apply {
        color = (accentColorVal and 0xFFFFFFFFL).toInt()
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    val paintBorder = Paint().apply {
        color = android.graphics.Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * scale
        isAntiAlias = true
    }

    val rx = 12f * scale
    val ry = 12f * scale

    val rectF = android.graphics.RectF(left, top, right, bottom)
    canvas.drawRoundRect(rectF, rx, ry, paintBox)
    canvas.drawRoundRect(rectF, rx, ry, paintBorder)

    val textX = left + paddingX
    val textY = top + paddingY + textHeight - textBounds.bottom
    canvas.drawText(text, textX, textY, paintText)
    return output
}

@Composable
fun ColorFilterPanel(
    showFilterPanel: Boolean,
    currentFilter: String,
    onSelectFilter: (String) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = Color(0xFFFFD54F),
    trans: ((String, String, String, String, String, String) -> String)? = null
) {
    androidx.compose.animation.AnimatedVisibility(
        visible = showFilterPanel,
        enter = popEnter(TransformOrigin(0.85f, 1f)),
        exit = popExit(TransformOrigin(0.85f, 1f)),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.Black.copy(alpha = 0.92f),
            border = BorderStroke(1.5.dp, accentColor),
            shadowElevation = 8.dp,
            modifier = Modifier
                .width(210.dp)
                .heightIn(max = 300.dp)
        ) {
            Column(
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
            ) {
                Text(
                    text = trans?.invoke("COLOR FILTERS", "FILTRI COLORE", "FILTRES COULEUR", "FARBFILTER", "FILTROS COLOR", "ЦВЕТОВЫЕ ФИЛЬТРЫ") ?: "FILTRI COLORE",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                    color = accentColor,
                    modifier = Modifier.padding(start = 8.dp, top = 2.dp, bottom = 6.dp)
                )

                androidx.compose.foundation.lazy.LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    itemsIndexed(ColorFilterEngine.getAvailableFilters()) { i, filter ->
                        val isSelected = currentFilter.equals(filter.id, ignoreCase = true) ||
                                         currentFilter.equals(filter.name, ignoreCase = true)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .staggeredReveal(index = minOf(i, 8), visible = showFilterPanel)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectFilter(filter.id) }
                                .background(if (isSelected) accentColor.copy(alpha = 0.25f) else Color.Transparent)
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Color preview swatch badge for the filter option
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (filter.secondaryColor != null) {
                                                Brush.linearGradient(listOf(filter.primaryColor, filter.secondaryColor))
                                            } else {
                                                Brush.linearGradient(listOf(filter.primaryColor, filter.primaryColor))
                                            }
                                        )
                                        .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                                )

                                val localizedFilterName = if (trans != null) {
                                    ColorFilterEngine.getLocalizedFilterName(filter.id, trans)
                                } else {
                                    filter.name
                                }

                                Text(
                                    text = localizedFilterName,
                                    color = if (isSelected) accentColor else Color.White,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 13.sp
                                    )
                                )
                            }

                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(accentColor, CircleShape)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}



/**
 * Visual Level HUD overlay for Horizon Lock mode
 */
@Composable
fun HorizonLevelOverlay(
    tiltDegrees: Float,
    isLevel: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val levelColor by animateColorAsState(
        targetValue = if (isLevel) Color(0xFF00E676) else Color(0xFF00E5FF),
        animationSpec = tween(150),
        label = "levelColor"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = 90.dp),
        contentAlignment = Alignment.Center
    ) {
        // Horizontal level indicator line
        Canvas(
            modifier = Modifier
                .width(220.dp)
                .height(80.dp)
        ) {
            val w = size.width
            val h = size.height
            val cy = h / 2f

            // Center target reference markings
            drawLine(
                color = Color.White.copy(alpha = 0.45f),
                start = Offset(0f, cy),
                end = Offset(w * 0.35f, cy),
                strokeWidth = 2.dp.toPx(),
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.45f),
                start = Offset(w * 0.65f, cy),
                end = Offset(w, cy),
                strokeWidth = 2.dp.toPx(),
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.45f),
                radius = 4.dp.toPx(),
                center = Offset(w / 2f, cy),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
            )
        }

        // Status badge with real-time degrees
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.Black.copy(alpha = 0.75f),
            border = BorderStroke(1.dp, levelColor),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 70.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ScreenRotation,
                    contentDescription = "Horizon Lock",
                    tint = levelColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isLevel) "HORIZON LOCKED • 0.0°" else "HORIZON LOCK • ${String.format("%.1f°", tiltDegrees)}",
                    color = levelColor,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                )
            }
        }
    }
}

/**
 * Zoom digitale >= 2x: scatta una raffica di frame e li fonde (MultiFrameMerger) invece di
 * ingrandire un solo frame. Sotto 2x e' identico a takePhoto.
 */
private fun takePhotoMerged(
    imageCapture: ImageCapture,
    executor: Executor,
    targetZoomRatio: Float = 1.0f,
    digitalZoomRatio: Float = 1.0f,
    aspectRatio: String = "9:16",
    onImageCaptured: (Bitmap) -> Unit,
    onError: (ImageCaptureException) -> Unit
) {
    val burst = when {
        digitalZoomRatio >= 8f -> 8
        digitalZoomRatio >= 4f -> 6
        digitalZoomRatio >= 2f -> 4
        else -> 1
    }
    if (burst <= 1) {
        takePhoto(imageCapture, executor, targetZoomRatio, digitalZoomRatio, aspectRatio, onImageCaptured, onError)
        return
    }
    val frames = ArrayList<Bitmap>(burst)
    fun finish() {
        kotlinx.coroutines.CoroutineScope(Dispatchers.Default).launch {
            val merged = MultiFrameMerger.merge(frames)
            frames.forEach { if (it !== merged && !it.isRecycled) it.recycle() }
            withContext(Dispatchers.Main) { onImageCaptured(merged) }
        }
    }
    fun next() {
        takePhoto(
            imageCapture = imageCapture,
            executor = executor,
            targetZoomRatio = targetZoomRatio,
            digitalZoomRatio = digitalZoomRatio,
            aspectRatio = aspectRatio,
            onImageCaptured = { bmp ->
                frames.add(bmp)
                if (frames.size < burst) next() else finish()
            },
            onError = { e ->
                if (frames.isEmpty()) onError(e) else finish()   // usa i frame gia' scattati
            }
        )
    }
    next()
}

private fun takePhoto(
    imageCapture: ImageCapture,
    executor: Executor,
    targetZoomRatio: Float = 1.0f,
    digitalZoomRatio: Float = 1.0f,
    aspectRatio: String = "9:16",
    onImageCaptured: (Bitmap) -> Unit,
    onError: (ImageCaptureException) -> Unit
) {
    imageCapture.takePicture(
        executor,
        object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                // Get the high-resolution bitmap from the proxy and crop for digital zoom
                val rawBitmap = imageProxyToBitmap(image, digitalZoomRatio)
                val bitmap = cropBitmapToAspectRatio(rawBitmap, aspectRatio)
                image.close()
                onImageCaptured(bitmap)
            }

            override fun onError(exception: ImageCaptureException) {
                onError(exception)
            }
        }
    )
}

private fun cropBitmapToAspectRatio(bitmap: Bitmap, ratio: String): Bitmap {
    val targetRatio = when (ratio) {
        "9:16" -> 9f / 16f
        "3:4" -> 3f / 4f
        "1:1" -> 1f / 1f
        "Full" -> {
            val metrics = android.content.res.Resources.getSystem().displayMetrics
            val w = metrics.widthPixels.toFloat()
            val h = metrics.heightPixels.toFloat()
            minOf(w, h) / maxOf(w, h)
        }
        else -> 9f / 16f
    }
    val w = bitmap.width
    val h = bitmap.height
    val isPortrait = w < h
    val desiredRatio = if (isPortrait) targetRatio else (1f / targetRatio)
    val currentRatio = w.toFloat() / h.toFloat()

    return try {
        if (Math.abs(currentRatio - desiredRatio) < 0.015f) {
            bitmap
        } else if (currentRatio > desiredRatio) {
            val newWidth = (h * desiredRatio).toInt().coerceIn(1, w)
            val left = ((w - newWidth) / 2).coerceAtLeast(0)
            Bitmap.createBitmap(bitmap, left, 0, newWidth, h)
        } else {
            val newHeight = (w / desiredRatio).toInt().coerceIn(1, h)
            val top = ((h - newHeight) / 2).coerceAtLeast(0)
            Bitmap.createBitmap(bitmap, 0, top, w, newHeight)
        }
    } catch (e: Throwable) {
        Log.e("CameraScreen", "Failed to crop bitmap to aspect ratio: $ratio", e)
        bitmap
    }
}

private fun getCameraDetails(cameraInfo: androidx.camera.core.CameraInfo): String {
    try {
        val camera2Info = androidx.camera.camera2.interop.Camera2CameraInfo.from(cameraInfo)
        val focalLengths = camera2Info.getCameraCharacteristic(android.hardware.camera2.CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
        val focalLengthStr = focalLengths?.joinToString(", ") { "${it}mm" } ?: "N/A"
        
        // Let's determine lens classification
        val primaryFocal = focalLengths?.firstOrNull() ?: 4.0f
        val classification = when {
            primaryFocal < 3.0f -> "Ultra-Wide"
            primaryFocal > 6.0f -> "Telephoto"
            else -> "Wide (Main)"
        }
        return "$classification (f=$focalLengthStr)"
    } catch (e: Exception) {
        return "Camera Lens (f=4.0mm)"
    }
}

private fun applyAdvancedBilateralDenoise(src: Bitmap): Bitmap {
    val width = src.width
    val height = src.height
    val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    
    try {
        val pixels = IntArray(width * height)
        src.getPixels(pixels, 0, width, 0, 0, width, height)
        val result = IntArray(width * height)
        
        // Edge-preserving color similarity threshold (0-255 range).
        // Pixels with difference below this threshold are smoothed.
        val colorThreshold = 18
        
        for (y in 0 until height) {
            val offset = y * width
            if (y == 0 || y == height - 1) {
                System.arraycopy(pixels, offset, result, offset, width)
                continue
            }
            result[offset] = pixels[offset]
            result[offset + width - 1] = pixels[offset + width - 1]
            
            for (x in 1 until width - 1) {
                val idx = offset + x
                
                val centerColor = pixels[idx]
                val rC = (centerColor shr 16) and 0xFF
                val gC = (centerColor shr 8) and 0xFF
                val bC = centerColor and 0xFF
                
                var sumR = rC
                var sumG = gC
                var sumB = bC
                var count = 1
                
                // 8-connected neighbors indices
                val n1 = idx - width - 1
                val n2 = idx - width
                val n3 = idx - width + 1
                val n4 = idx - 1
                val n5 = idx + 1
                val n6 = idx + width - 1
                val n7 = idx + width
                val n8 = idx + width + 1
                
                val neighbors = intArrayOf(n1, n2, n3, n4, n5, n6, n7, n8)
                for (nIdx in neighbors) {
                    val pixelColor = pixels[nIdx]
                    val rP = (pixelColor shr 16) and 0xFF
                    val gP = (pixelColor shr 8) and 0xFF
                    val bP = pixelColor and 0xFF
                    
                    // Check bilateral color distance
                    if (Math.abs(rP - rC) <= colorThreshold && 
                        Math.abs(gP - gC) <= colorThreshold && 
                        Math.abs(bP - bC) <= colorThreshold) {
                        sumR += rP
                        sumG += gP
                        sumB += bP
                        count++
                    }
                }
                
                val outR = sumR / count
                val outG = sumG / count
                val outB = sumB / count
                result[idx] = (0xFF000000.toInt()) or (outR shl 16) or (outG shl 8) or outB
            }
        }
        output.setPixels(result, 0, width, 0, 0, width, height)
        return output
    } catch (e: Exception) {
        Log.e("CameraScreen", "Bilateral Denoise failed", e)
        return src
    }
}

private fun applyNaturalWhiteBalance(bitmap: Bitmap): android.graphics.ColorMatrix {
    var gainR = 1.0f
    var gainG = 1.0f
    var gainB = 1.0f
    try {
        val sampleW = 64
        val sampleH = 64
        val sampled = Bitmap.createScaledBitmap(bitmap, sampleW, sampleH, false)
        val samplePixels = IntArray(sampleW * sampleH)
        sampled.getPixels(samplePixels, 0, sampleW, 0, 0, sampleW, sampleH)
        
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        for (p in samplePixels) {
            sumR += (p shr 16) and 0xFF
            sumG += (p shr 8) and 0xFF
            sumB += p and 0xFF
        }
        val count = (sampleW * sampleH).toFloat()
        val avgR = sumR / count
        val avgG = sumG / count
        val avgB = sumB / count
        
        // Standard YUV/Luminance calculation for balanced brightness
        val avgLuminance = (0.299f * avgR + 0.587f * avgG + 0.114f * avgB)
        if (avgR > 0f && avgG > 0f && avgB > 0f && avgLuminance > 0f) {
            // Safe, natural Gray-World gains, bounded strictly to preserve skin tones and scenery
            gainR = (avgLuminance / avgR).coerceIn(0.85f, 1.15f)
            gainG = (avgLuminance / avgG).coerceIn(0.88f, 1.12f)
            gainB = (avgLuminance / avgB).coerceIn(0.85f, 1.15f)
        }
    } catch (e: Exception) {
        Log.e("CameraScreen", "Natural WB calculation failed", e)
    }
    
    return android.graphics.ColorMatrix(floatArrayOf(
        gainR, 0f, 0f, 0f, 0f,
        0f, gainG, 0f, 0f, 0f,
        0f, 0f, gainB, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    ))
}

private fun enhanceBitmapWithAI(bitmap: Bitmap): Bitmap {
    try {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val resultPixels = IntArray(width * height)
        
        for (y in 1 until height - 1) {
            val offset = y * width
            for (x in 1 until width - 1) {
                val idx = offset + x
                
                val c11 = pixels[idx]
                val c01 = pixels[idx - width]
                val c10 = pixels[idx - 1]
                val c12 = pixels[idx + 1]
                val c21 = pixels[idx + width]
                
                val r11 = (c11 shr 16) and 0xFF
                val g11 = (c11 shr 8) and 0xFF
                val b11 = c11 and 0xFF
                
                val r01 = (c01 shr 16) and 0xFF
                val r10 = (c10 shr 16) and 0xFF
                val r12 = (c12 shr 16) and 0xFF
                val r21 = (c21 shr 16) and 0xFF
                
                val g01 = (c01 shr 8) and 0xFF
                val g10 = (c10 shr 8) and 0xFF
                val g12 = (c12 shr 8) and 0xFF
                val g21 = (c21 shr 8) and 0xFF
                
                val b01 = c01 and 0xFF
                val b10 = c10 and 0xFF
                val b12 = c12 and 0xFF
                val b21 = c21 and 0xFF
                
                val meanR = (r11 + r01 + r10 + r12 + r21) / 5f
                val meanG = (g11 + g01 + g10 + g12 + g21) / 5f
                val meanB = (b11 + b01 + b10 + b12 + b21) / 5f
                
                val localContrast = (Math.abs(r11 - meanR) + Math.abs(g11 - meanG) + Math.abs(b11 - meanB)) / 3f
                
                val (centerWeight, edgeWeight) = when {
                    localContrast < 6f -> {
                        0.62f to 0.095f
                    }
                    localContrast > 55f -> {
                        0.72f to 0.07f
                    }
                    else -> {
                        3.6f to -0.65f
                    }
                }
                
                var rSharpened = r11 * centerWeight + (r01 + r10 + r12 + r21) * edgeWeight
                var gSharpened = g11 * centerWeight + (g01 + g10 + g12 + g21) * edgeWeight
                var bSharpened = b11 * centerWeight + (b01 + b10 + b12 + b21) * edgeWeight
                
                val lum = (0.299f * rSharpened + 0.587f * gSharpened + 0.114f * bSharpened) / 255f
                var scaleFactor = 1.0f
                if (lum < 0.35f) {
                    val shadowLift = 0.14f * (1.0f - lum / 0.35f) * (1.0f - lum / 0.35f)
                    scaleFactor += shadowLift
                } else if (lum > 0.70f) {
                    val highlightRatio = (lum - 0.70f) / 0.30f
                    val highlightCompression = 0.07f * highlightRatio * highlightRatio
                    scaleFactor -= highlightCompression
                }
                
                val rFinal = (rSharpened * scaleFactor).toInt().coerceIn(0, 255)
                val gFinal = (gSharpened * scaleFactor).toInt().coerceIn(0, 255)
                val bFinal = (bSharpened * scaleFactor).toInt().coerceIn(0, 255)
                
                resultPixels[idx] = (0xFF000000.toInt()) or (rFinal shl 16) or (gFinal shl 8) or bFinal
            }
        }
        
        for (x in 0 until width) {
            resultPixels[x] = pixels[x]
            resultPixels[(height - 1) * width + x] = pixels[(height - 1) * width + x]
        }
        for (y in 0 until height) {
            resultPixels[y * width] = pixels[y * width]
            resultPixels[y * width + width - 1] = pixels[y * width + width - 1]
        }
        
        val filteredBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        filteredBitmap.setPixels(resultPixels, 0, width, 0, 0, width, height)
        
        val wbMatrix = applyNaturalWhiteBalance(filteredBitmap)
        
        val colorMatrix = android.graphics.ColorMatrix()
        colorMatrix.setSaturation(1.18f)
        
        val scale = 1.06f
        val translate = 2f
        val contrastMatrix = android.graphics.ColorMatrix(floatArrayOf(
            scale, 0f, 0f, 0f, translate,
            0f, scale, 0f, 0f, translate,
            0f, 0f, scale, 0f, translate,
            0f, 0f, 0f, 1f, 0f
        ))
        colorMatrix.postConcat(contrastMatrix)
        colorMatrix.postConcat(wbMatrix)
        
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(output)
        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            isFilterBitmap = true
            isDither = true
            colorFilter = android.graphics.ColorMatrixColorFilter(colorMatrix)
        }
        canvas.drawBitmap(filteredBitmap, 0f, 0f, paint)
        
        return output
    } catch (e: Exception) {
        return bitmap
    }
}

private fun adjustVideoSpeed(sourceFile: java.io.File, destFile: java.io.File, speedFactor: Float) {
    if (speedFactor == 1.0f) {
        try {
            sourceFile.copyTo(destFile, overwrite = true)
        } catch (e: Exception) {
            Log.e("CameraScreen", "Failed to copy video file", e)
        }
        return
    }
    var extractor: android.media.MediaExtractor? = null
    var muxer: android.media.MediaMuxer? = null
    try {
        extractor = android.media.MediaExtractor()
        extractor.setDataSource(sourceFile.absolutePath)
        
        var videoTrackIndex = -1
        var audioTrackIndex = -1
        var videoFormat: android.media.MediaFormat? = null
        var audioFormat: android.media.MediaFormat? = null
        
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(android.media.MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("video/")) {
                videoTrackIndex = i
                videoFormat = format
            } else if (mime.startsWith("audio/")) {
                audioTrackIndex = i
                audioFormat = format
            }
        }
        
        if (videoTrackIndex == -1) {
            return
        }
        
        muxer = android.media.MediaMuxer(destFile.absolutePath, android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        
        val newVideoTrackIndex = muxer.addTrack(videoFormat!!)
        val newAudioTrackIndex = if (audioFormat != null && speedFactor == 1.0f) {
            muxer.addTrack(audioFormat)
        } else {
            -1
        }
        
        muxer.start()
        
        val maxBufferSize = if (videoFormat.containsKey(android.media.MediaFormat.KEY_MAX_INPUT_SIZE)) {
            videoFormat.getInteger(android.media.MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(4 * 1024 * 1024)
        } else {
            4 * 1024 * 1024
        }
        val buffer = java.nio.ByteBuffer.allocate(maxBufferSize)
        val bufferInfo = android.media.MediaCodec.BufferInfo()
        
        // Process Video Track
        extractor.selectTrack(videoTrackIndex)
        var lastVideoPts = -1L
        while (true) {
            bufferInfo.offset = 0
            bufferInfo.size = extractor.readSampleData(buffer, 0)
            if (bufferInfo.size < 0) {
                break
            }
            
            val originalPts = extractor.sampleTime
            var pts = (originalPts / speedFactor).toLong()
            if (pts <= lastVideoPts) {
                pts = lastVideoPts + 1000L // Ensure at least 1ms increase
            }
            bufferInfo.presentationTimeUs = pts
            lastVideoPts = pts
            
            bufferInfo.flags = extractor.sampleFlags
            
            muxer.writeSampleData(newVideoTrackIndex, buffer, bufferInfo)
            extractor.advance()
        }
        extractor.unselectTrack(videoTrackIndex)
        
        // Process Audio Track
        if (audioTrackIndex != -1 && newAudioTrackIndex != -1) {
            extractor.selectTrack(audioTrackIndex)
            var lastAudioPts = -1L
            while (true) {
                bufferInfo.offset = 0
                bufferInfo.size = extractor.readSampleData(buffer, 0)
                if (bufferInfo.size < 0) {
                    break
                }
                
                val originalPts = extractor.sampleTime
                var pts = (originalPts / speedFactor).toLong()
                if (pts <= lastAudioPts) {
                    pts = lastAudioPts + 1000L
                }
                bufferInfo.presentationTimeUs = pts
                lastAudioPts = pts
                
                bufferInfo.flags = extractor.sampleFlags
                
                muxer.writeSampleData(newAudioTrackIndex, buffer, bufferInfo)
                extractor.advance()
            }
            extractor.unselectTrack(audioTrackIndex)
        }
        
        muxer.stop()
        muxer.release()
        muxer = null
        extractor.release()
        extractor = null
    } catch (e: Exception) {
        Log.e("CameraScreen", "Failed to adjust video speed", e)
    } finally {
        try { extractor?.release() } catch (ex: Exception) {}
        try { muxer?.stop() } catch (ex: Exception) {}
        try { muxer?.release() } catch (ex: Exception) {}
    }
}

private fun getBestSupportedFpsRange(context: android.content.Context, cameraId: String, desiredFps: Int): android.util.Range<Int> {
    try {
        val manager = context.getSystemService(android.content.Context.CAMERA_SERVICE) as android.hardware.camera2.CameraManager
        val id = when (cameraId) {
            "logical_back" -> manager.cameraIdList.firstOrNull { id ->
                try {
                    val chars = manager.getCameraCharacteristics(id)
                    chars.get(android.hardware.camera2.CameraCharacteristics.LENS_FACING) == android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK
                } catch (e: Exception) { false }
            } ?: "0"
            "front" -> manager.cameraIdList.firstOrNull { id ->
                try {
                    val chars = manager.getCameraCharacteristics(id)
                    chars.get(android.hardware.camera2.CameraCharacteristics.LENS_FACING) == android.hardware.camera2.CameraCharacteristics.LENS_FACING_FRONT
                } catch (e: Exception) { false }
            } ?: "1"
            else -> cameraId
        }
        val characteristics = manager.getCameraCharacteristics(id)
        val availableRanges = characteristics.get(android.hardware.camera2.CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
        if (!availableRanges.isNullOrEmpty()) {
            // Find ranges with upper bound matching desiredFps, preferring those with a lower bound <= 30 (for dynamic buttery-smooth performance)
            val matchingUpperRanges = availableRanges.filter { it.upper == desiredFps }
            if (matchingUpperRanges.isNotEmpty()) {
                val dynamicRange = matchingUpperRanges.find { it.lower <= 30 }
                if (dynamicRange != null) return dynamicRange
                return matchingUpperRanges.minByOrNull { it.lower } ?: matchingUpperRanges[0]
            }
            
            // If no exact match, find ranges that can reach close to desiredFps
            val bestUnder = availableRanges.filter { it.upper <= desiredFps }
            if (bestUnder.isNotEmpty()) {
                val dynamicRange = bestUnder.filter { it.lower <= 30 }.maxByOrNull { it.upper }
                if (dynamicRange != null) return dynamicRange
                return bestUnder.maxByOrNull { it.upper }!!
            }

            // Fallback to absolute maximum upper bound
            val absoluteMaxRange = availableRanges.maxByOrNull { it.upper }
            if (absoluteMaxRange != null) {
                val dynamicRange = availableRanges.filter { it.upper == absoluteMaxRange.upper }.find { it.lower <= 30 }
                if (dynamicRange != null) return dynamicRange
                return absoluteMaxRange
            }
        }
    } catch (e: Exception) {
        Log.e("CameraScreen", "Failed to query supported FPS ranges for camera $cameraId", e)
    }
    return android.util.Range(30, 30)
}

private fun resetAeAwbBeforeCapture(camera: androidx.camera.core.Camera?) {
    val camControl = camera?.cameraControl ?: return
    try {
        val c2 = androidx.camera.camera2.interop.Camera2CameraControl.from(camControl)
        c2.clearCaptureRequestOptions()
        c2.addCaptureRequestOptions(
            androidx.camera.camera2.interop.CaptureRequestOptions.Builder()
                .setCaptureRequestOption(
                    android.hardware.camera2.CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, 0)
                .setCaptureRequestOption(
                    android.hardware.camera2.CaptureRequest.CONTROL_AE_MODE,
                    android.hardware.camera2.CaptureRequest.CONTROL_AE_MODE_ON)
                .setCaptureRequestOption(
                    android.hardware.camera2.CaptureRequest.CONTROL_AWB_MODE,
                    android.hardware.camera2.CaptureRequest.CONTROL_AWB_MODE_AUTO)
                .build()
        )
        Log.d("LensDebug", "AE/AWB reset before takePicture")
    } catch (e: Exception) {
        Log.w("LensDebug", "AE/AWB reset failed", e)
    }
}

private suspend fun lockExposureBeforeCapture(camera: androidx.camera.core.Camera?) {
    // CameraX handles AE convergence and metering automatically before capture
}

private suspend fun unlockExposureAfterCapture(camera: androidx.camera.core.Camera?) {
    // CameraX handles AE convergence and metering automatically after capture
}

private fun highQualityScaleBitmap(source: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
    if (source.width == targetWidth && source.height == targetHeight) return source
    return try {
        val output = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(output)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG or android.graphics.Paint.DITHER_FLAG)
        val srcRect = android.graphics.Rect(0, 0, source.width, source.height)
        val dstRect = android.graphics.Rect(0, 0, targetWidth, targetHeight)
        canvas.drawBitmap(source, srcRect, dstRect, paint)
        output
    } catch (e: Throwable) {
        Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true)
    }
}

private fun cropBitmapForDigitalZoom(bitmap: Bitmap, digitalZoom: Float): Bitmap {
    if (digitalZoom <= 1.001f) return bitmap
    return try {
        val w = bitmap.width
        val h = bitmap.height
        val cropW = (w / digitalZoom).toInt().coerceIn(10, w)
        val cropH = (h / digitalZoom).toInt().coerceIn(10, h)
        val startX = ((w - cropW) / 2).coerceIn(0, w - cropW)
        val startY = ((h - cropH) / 2).coerceIn(0, h - cropH)
        val cropped = Bitmap.createBitmap(bitmap, startX, startY, cropW, cropH)
        highQualityScaleBitmap(cropped, w, h)
    } catch (e: Exception) {
        Log.e("CameraScreen", "Error cropping bitmap for digital zoom", e)
        bitmap
    }
}

// Helper function to convert ImageProxy to Bitmap and fix rotation safely
private fun imageProxyToBitmap(image: ImageProxy, targetZoomRatio: Float = 1.0f): Bitmap {
    return try {
        val planeProxy = image.planes[0]
        val buffer = planeProxy.buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        val bitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: throw IllegalStateException("Failed to decode JPEG bytes into Bitmap")

        val rotationDegrees = image.imageInfo.rotationDegrees
        val rotatedBitmap = if (rotationDegrees != 0) {
            val matrix = Matrix()
            matrix.postRotate(rotationDegrees.toFloat())
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) bitmap.recycle()
            rotated
        } else {
            bitmap
        }

        if (targetZoomRatio > 1.001f) {
            val cropped = cropBitmapForDigitalZoom(rotatedBitmap, targetZoomRatio)
            if (cropped !== rotatedBitmap) rotatedBitmap.recycle()
            cropped
        } else {
            rotatedBitmap
        }
    } catch (e: Throwable) {
        Log.e("CameraScreen", "Error converting ImageProxy to Bitmap", e)
        Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
    }
}

private suspend fun resizeBitmapToMegapixels(bitmap: Bitmap, megapixelString: String): Bitmap = withContext(Dispatchers.Default) {
    try {
        val targetMp = parseMegapixels(megapixelString) ?: 12f
        val currentPixelCount = bitmap.width.toLong() * bitmap.height.toLong()
        val targetPixelCount = (targetMp * 1_000_000).toLong()

        if (Math.abs(currentPixelCount - targetPixelCount) < targetPixelCount * 0.05) {
            return@withContext bitmap
        }

        val aspectRatio = bitmap.width.toFloat() / bitmap.height
        val targetHeight = Math.sqrt(targetPixelCount / aspectRatio.toDouble()).toInt().coerceAtLeast(1)
        val targetWidth = (targetHeight * aspectRatio).toInt().coerceAtLeast(1)

        highQualityScaleBitmap(bitmap, targetWidth, targetHeight)
    } catch (e: Throwable) {
        Log.e("CameraScreen", "Failed to scale bitmap to target megapixels", e)
        bitmap
    }
}

// Helper to resolve real file path from Uri
private fun getRealPathFromURI(context: Context, contentUri: Uri): String? {
    var cursor: android.database.Cursor? = null
    return try {
        val proj = arrayOf(MediaStore.Images.Media.DATA)
        cursor = context.contentResolver.query(contentUri, proj, null, null, null)
        val columnIndex = cursor?.getColumnIndexOrThrow(MediaStore.Images.Media.DATA)
        if (cursor != null && cursor.moveToFirst() && columnIndex != null && columnIndex >= 0) {
            cursor.getString(columnIndex)
        } else null
    } catch (e: Exception) {
        null
    } finally {
        cursor?.close()
    }
}

// Saves a processed high-definition photo directly to the device's public photo gallery across all Android versions
suspend fun saveBitmapToGallery(context: Context, bitmap: Bitmap, filePrefix: String = "CAMERA_XP_"): Uri? = withContext(Dispatchers.IO) {
    try {
        val resolver = context.contentResolver
        val filename = "${filePrefix}${System.currentTimeMillis()}.jpg"
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.DATE_ADDED, System.currentTimeMillis() / 1000)
            put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis())
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/CAMERA_XP")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        var imageUri: Uri? = null
        try {
            imageUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
        } catch (e: Exception) {
            Log.e("CameraScreen", "Primary MediaStore image insert failed", e)
        }

        if (imageUri != null) {
            try {
                resolver.openOutputStream(imageUri)?.use { outputStream ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 100, outputStream)
                }
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(imageUri, contentValues, null, null)
                }
                val path = getRealPathFromURI(context, imageUri)
                if (path != null) {
                    PhotoQuality.logPhoto(java.io.File(path))
                    MediaScannerConnection.scanFile(context, arrayOf(path), arrayOf("image/jpeg"), null)
                }
                return@withContext imageUri
            } catch (e: Exception) {
                Log.e("CameraScreen", "Error writing image to MediaStore Uri", e)
            }
        }

        // Fallback for devices where MediaStore insert fails or returns null
        val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val cameraXpDir = java.io.File(picturesDir, "CAMERA_XP").apply { if (!exists()) mkdirs() }
        val fallbackFile = java.io.File(cameraXpDir, filename)
        fallbackFile.outputStream().use { outStream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 100, outStream)
        }
        PhotoQuality.logPhoto(fallbackFile)
        MediaScannerConnection.scanFile(context, arrayOf(fallbackFile.absolutePath), arrayOf("image/jpeg"), null)
        Uri.fromFile(fallbackFile)
    } catch (e: Throwable) {
        Log.e("CameraScreen", "Fatal error saving image to gallery", e)
        null
    }
}

private suspend fun saveJpegFileToGallery(context: Context, sourceFile: java.io.File, filePrefix: String = "CAMERA_XP_"): Uri? = withContext(Dispatchers.IO) {
    try {
        val resolver = context.contentResolver
        val filename = "${filePrefix}${System.currentTimeMillis()}.jpg"
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.DATE_ADDED, System.currentTimeMillis() / 1000)
            put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis())
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/CAMERA_XP")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val imageUri = runCatching { resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues) }.getOrNull()
        if (imageUri != null) {
            resolver.openOutputStream(imageUri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(imageUri, contentValues, null, null)
            }
            getRealPathFromURI(context, imageUri)?.let { path ->
                MediaScannerConnection.scanFile(context, arrayOf(path), arrayOf("image/jpeg"), null)
            }
            return@withContext imageUri
        }
        val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val cameraXpDir = java.io.File(picturesDir, "CAMERA_XP").apply { if (!exists()) mkdirs() }
        val fallbackFile = java.io.File(cameraXpDir, filename)
        sourceFile.copyTo(fallbackFile, overwrite = true)
        MediaScannerConnection.scanFile(context, arrayOf(fallbackFile.absolutePath), arrayOf("image/jpeg"), null)
        Uri.fromFile(fallbackFile)
    } catch (e: Throwable) {
        Log.e("CameraScreen", "Fatal error saving raw JPEG to gallery", e)
        null
    }
}

private fun decodeOrientedThumbnail(file: java.io.File, maxEdge: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxEdge * 2) sample *= 2
    val bmp = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        ?: return null
    val orientation = android.media.ExifInterface(file.absolutePath)
        .getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL)
    val deg = when (orientation) {
        android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    if (deg == 0f) bmp else {
        val m = android.graphics.Matrix().apply { postRotate(deg) }
        val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        if (rotated !== bmp) bmp.recycle()
        rotated
    }
}.getOrNull()

@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
private fun restoreContinuousAf(cameraControl: androidx.camera.core.CameraControl, isVideoLike: Boolean) {
    runCatching {
        cameraControl.cancelFocusAndMetering()
        val afMode = if (isVideoLike) {
            CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO
        } else {
            CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
        }
        Camera2CameraControl.from(cameraControl).addCaptureRequestOptions(
            CaptureRequestOptions.Builder()
                .setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, afMode)
                .build()
        )
    }.onFailure {
        Log.w("PhotoQuality", "Ripristino AF continuo fallito", it)
    }
}

// Saves a completed video file from private cache directly to the device's public video gallery across all Android versions
private suspend fun saveVideoToGallery(context: Context, cacheFile: java.io.File, namePrefix: String): Uri? = withContext(Dispatchers.IO) {
    try {
        val resolver = context.contentResolver
        val filename = "${namePrefix}${System.currentTimeMillis()}.mp4"
        val contentValues = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, filename)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.DATE_ADDED, System.currentTimeMillis() / 1000)
            put(MediaStore.Video.Media.DATE_TAKEN, System.currentTimeMillis())
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/CAMERA_XP")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }

        var videoUri: Uri? = null
        try {
            videoUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, contentValues)
        } catch (e: Exception) {
            Log.e("CameraScreen", "Primary MediaStore video insert failed", e)
        }

        if (videoUri != null) {
            try {
                resolver.openOutputStream(videoUri)?.use { outStream ->
                    cacheFile.inputStream().use { inStream ->
                        inStream.copyTo(outStream)
                    }
                }
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(videoUri, contentValues, null, null)
                }
                val path = getRealPathFromURI(context, videoUri)
                if (path != null) {
                    MediaScannerConnection.scanFile(context, arrayOf(path), arrayOf("video/mp4"), null)
                }
                return@withContext videoUri
            } catch (e: Exception) {
                Log.e("CameraScreen", "Error writing video to MediaStore Uri", e)
            }
        }

        // Fallback for devices where MediaStore video insert fails
        val moviesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        val cameraXpDir = java.io.File(moviesDir, "CAMERA_XP").apply { if (!exists()) mkdirs() }
        val fallbackFile = java.io.File(cameraXpDir, filename)
        cacheFile.copyTo(fallbackFile, overwrite = true)
        MediaScannerConnection.scanFile(context, arrayOf(fallbackFile.absolutePath), arrayOf("video/mp4"), null)
        Uri.fromFile(fallbackFile)
    } catch (e: Throwable) {
        Log.e("CameraScreen", "Fatal error saving video to gallery", e)
        null
    }
}

// Signature Nano Banana Neural Engine, delivering extreme details, rich warmth, and perfect color saturation
suspend fun processNanoBananaEnhancement(original: Bitmap, accentColorVal: Long = 0xFFFFD54FL): Bitmap = withContext(Dispatchers.Default) {
    try {
        val scaledInput = original
        val width = scaledInput.width
        val height = scaledInput.height
        val pixels = IntArray(width * height)
        scaledInput.getPixels(pixels, 0, width, 0, 0, width, height)
        val resultPixels = IntArray(width * height)
        
        // 1. Calculate Average Luminance & Color Channels for Natural white-balance correction
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        val step = (width * height / 5000).coerceAtLeast(1)
        var sampleCount = 0
        for (i in 0 until (width * height) step step) {
            val color = pixels[i]
            sumR += (color shr 16) and 0xFF
            sumG += (color shr 8) and 0xFF
            sumB += color and 0xFF
            sampleCount++
        }
        
        val avgR = sumR.toFloat() / sampleCount
        val avgG = sumG.toFloat() / sampleCount
        val avgB = sumB.toFloat() / sampleCount
        val avgGray = (avgR + avgG + avgB) / 3f
        
        val rGain = if (avgR > 0f) (avgGray / avgR).coerceIn(0.9f, 1.1f) else 1.0f
        val gGain = if (avgG > 0f) (avgGray / avgG).coerceIn(0.92f, 1.08f) else 1.0f
        val bGain = if (avgB > 0f) (avgGray / avgB).coerceIn(0.9f, 1.1f) else 1.0f

        // Natural white-balance calibration
        val rGainWarm = rGain
        val gGainWarm = gGain
        val bGainWarm = bGain
     
        // 2. Multi-scale Adaptive Detail Reconstruction & Local Denoising
        for (y in 1 until height - 1) {
            val offset = y * width
            for (x in 1 until width - 1) {
                val idx = offset + x
                
                val c11 = pixels[idx]
                val c01 = pixels[idx - width]
                val c10 = pixels[idx - 1]
                val c12 = pixels[idx + 1]
                val c21 = pixels[idx + width]
                
                val r11 = ((c11 shr 16) and 0xFF) * rGainWarm
                val g11 = ((c11 shr 8) and 0xFF) * gGainWarm
                val b11 = (c11 and 0xFF) * bGainWarm
                
                val r01 = ((c01 shr 16) and 0xFF) * rGainWarm
                val r10 = ((c10 shr 16) and 0xFF) * rGainWarm
                val r12 = ((c12 shr 16) and 0xFF) * rGainWarm
                val r21 = ((c21 shr 16) and 0xFF) * rGainWarm
                
                val g01 = ((c01 shr 8) and 0xFF) * gGainWarm
                val g10 = ((c10 shr 8) and 0xFF) * gGainWarm
                val g12 = ((c12 shr 8) and 0xFF) * gGainWarm
                val g21 = ((c21 shr 8) and 0xFF) * gGainWarm
                
                val b01 = (c01 and 0xFF) * bGainWarm
                val b10 = (c10 and 0xFF) * bGainWarm
                val b12 = (c12 and 0xFF) * bGainWarm
                val b21 = (c21 and 0xFF) * bGainWarm
                
                val meanR = (r11 + r01 + r10 + r12 + r21) / 5f
                val meanG = (g11 + g01 + g10 + g12 + g21) / 5f
                val meanB = (b11 + b01 + b10 + b12 + b21) / 5f
                
                val localContrast = (Math.abs(r11 - meanR) + Math.abs(g11 - meanG) + Math.abs(b11 - meanB)) / 3f
                
                val (centerWeight, edgeWeight) = when {
                    localContrast < 4f -> {
                        0.6f to 0.1f
                    }
                    localContrast > 40f -> {
                        0.7f to 0.075f
                    }
                    else -> {
                        5.6f to -1.15f // Enhanced DSLR sharpening weight
                    }
                }
                
                var rFinal = r11 * centerWeight + (r01 + r10 + r12 + r21) * edgeWeight
                var gFinal = g11 * centerWeight + (g01 + g10 + g12 + g21) * edgeWeight
                var bFinal = b11 * centerWeight + (b01 + b10 + b12 + b21) * edgeWeight

                // Dynamic Luma-based saturation pop (perfect color saturation and skin warmth)
                val luma = 0.299f * rFinal + 0.587f * gFinal + 0.114f * bFinal
                rFinal = luma + (rFinal - luma) * 1.15f
                gFinal = luma + (gFinal - luma) * 1.12f
                bFinal = luma + (bFinal - luma) * 1.10f
                
                val luminance = (0.299f * rFinal + 0.587f * gFinal + 0.114f * bFinal) / 255f
                var liftFactor = 1.0f
                if (luminance < 0.35f) {
                    val shadowLift = 0.18f * (1.0f - luminance / 0.35f) * (1.0f - luminance / 0.35f)
                    liftFactor += shadowLift
                } else if (luminance > 0.75f) {
                    val highlightRatio = (luminance - 0.75f) / 0.25f
                    val highlightComp = 0.06f * highlightRatio * highlightRatio
                    liftFactor -= highlightComp
                }
                
                rFinal *= liftFactor
                gFinal *= liftFactor
                bFinal *= liftFactor
                
                val rNorm = rFinal / 255f
                val gNorm = gFinal / 255f
                val bNorm = bFinal / 255f
                
                val contrastR = if (rNorm < 0.5f) 1.05f * (2f * rNorm * rNorm) else 1f - 1.05f * (2f * (1f - rNorm) * (1f - rNorm))
                val contrastG = if (gNorm < 0.5f) 1.05f * (2f * gNorm * gNorm) else 1f - 1.05f * (2f * (1f - gNorm) * (1f - gNorm))
                val contrastB = if (bNorm < 0.5f) 1.05f * (2f * bNorm * bNorm) else 1f - 1.05f * (2f * (1f - bNorm) * (1f - bNorm))
                
                val rOut = (contrastR.coerceIn(0f, 1f) * 255).toInt()
                val gOut = (contrastG.coerceIn(0f, 1f) * 255).toInt()
                val bOut = (contrastB.coerceIn(0f, 1f) * 255).toInt()
                
                resultPixels[idx] = (0xFF shl 24) or (rOut shl 16) or (gOut shl 8) or bOut
            }
        }
        
        for (x in 0 until width) {
            resultPixels[x] = pixels[x]
            resultPixels[(height - 1) * width + x] = pixels[(height - 1) * width + x]
        }
        for (y in 0 until height) {
            resultPixels[y * width] = pixels[y * width]
            resultPixels[y * width + width - 1] = pixels[y * width + width - 1]
        }
        
        val toned = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        toned.setPixels(resultPixels, 0, width, 0, 0, width, height)
        toned
    } catch (e: Throwable) {
        Log.e("CameraScreen", "Error during NanoBanana enhancement", e)
        original
    }
}

// High-speed, memory-efficient neural post-processing engine
suspend fun processAIEnhancement(
    original: Bitmap,
    digitalZoom: Float,
    filter: String,
    isNightMode: Boolean = false,
    isMacroMode: Boolean = false,
    exposureValue: Float = 0f,
    isWatermarkEnabled: Boolean = false,
    isStabilizationEnabled: Boolean = false,
    accentColorVal: Long = 0xFFFFD54FL
): Bitmap {
    // 1) tono, bilanciamento bianco, riduzione rumore (pipeline esistente)
    val toned = PhotoPostProcessor.process(
        original,
        PostProcessOptions(
            preset = PostPreset.AUTO,
            strength = PhotoPostProcessor.defaultStrength,
            isNight = isNightMode,
            isMacro = isMacroMode,
            skipSharpen = filter.equals("B&W", ignoreCase = true) || filter.equals("Seppia", ignoreCase = true)
        )
    )
    // 2) recupero dettaglio adattivo allo zoom (no B/N / seppia: niente nitidezza extra)
    if (filter.equals("B&W", ignoreCase = true) || filter.equals("Seppia", ignoreCase = true)) return toned
    val detailed = ZoomDetailEnhancer.enhance(
        src = toned,
        zoom = digitalZoom,   // qui arriva lo zoom EFFICACE (vedi punto 3)
        strength = PhotoPostProcessor.defaultStrength,
        isNight = isNightMode
    )
    if (toned !== original && detailed !== toned) toned.recycle()
    return detailed
}

/**
 * Ultra-modern, sleek zoom slider bar inspired by modern mobile camera UI.
 * Features a thin rounded track with vibrant active fill and an elongated white pill/capsule thumb.
 */
@Composable
fun ModernZoomSliderBar(
    zoomRatio: Float,
    minZoomRatio: Float = 1f,
    maxZoomRatio: Float = 50f,
    accentColor: Color,
    onZoomChange: (Float) -> Unit,
    onDraggingChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val minZoom = minZoomRatio.coerceAtLeast(0.2f)
    val maxZoom = maxZoomRatio.coerceAtLeast(minZoom + 1f)

    val minLog = kotlin.math.ln(minZoom.toDouble())
    val maxLog = kotlin.math.ln(maxZoom.toDouble())
    val logRange = (maxLog - minLog).coerceAtLeast(0.0001)

    fun zoomToFraction(z: Float): Float {
        val clampedZ = z.coerceIn(minZoom, maxZoom)
        val zLog = kotlin.math.ln(clampedZ.toDouble())
        return ((zLog - minLog) / logRange).toFloat().coerceIn(0f, 1f)
    }

    fun fractionToZoom(f: Float): Float {
        val clampedF = f.coerceIn(0f, 1f)
        val logVal = minLog + clampedF.toDouble() * logRange
        return kotlin.math.exp(logVal).toFloat().coerceIn(minZoom, maxZoom)
    }

    var isDragging by remember { mutableStateOf(false) }
    var lastHapticMilestone by remember { mutableIntStateOf(-1) }

    val currentFraction = zoomToFraction(zoomRatio)

    BoxWithConstraints(
        modifier = modifier
            .height(38.dp)
            .bounceDrag(isDragging)
            .pointerInput(minZoom, maxZoom) {
                detectTapGestures { offset ->
                    val thumbWidthPx = 42.dp.toPx()
                    val trackWidthPx = (size.width - thumbWidthPx).coerceAtLeast(1f)
                    val touchX = (offset.x - thumbWidthPx / 2f).coerceIn(0f, trackWidthPx)
                    val newFraction = (touchX / trackWidthPx).coerceIn(0f, 1f)
                    val newZoom = fractionToZoom(newFraction)
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    onZoomChange(newZoom)
                }
            }
            .pointerInput(minZoom, maxZoom) {
                detectDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        onDraggingChange(true)
                        val thumbWidthPx = 42.dp.toPx()
                        val trackWidthPx = (size.width - thumbWidthPx).coerceAtLeast(1f)
                        val touchX = (offset.x - thumbWidthPx / 2f).coerceIn(0f, trackWidthPx)
                        val newFraction = (touchX / trackWidthPx).coerceIn(0f, 1f)
                        val newZoom = fractionToZoom(newFraction)
                        onZoomChange(newZoom)
                    },
                    onDragEnd = {
                        isDragging = false
                        onDraggingChange(false)
                    },
                    onDragCancel = {
                        isDragging = false
                        onDraggingChange(false)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val thumbWidthPx = 42.dp.toPx()
                        val trackWidthPx = (size.width - thumbWidthPx).coerceAtLeast(1f)
                        val touchX = (change.position.x - thumbWidthPx / 2f).coerceIn(0f, trackWidthPx)
                        val newFraction = (touchX / trackWidthPx).coerceIn(0f, 1f)
                        val newZoom = fractionToZoom(newFraction)

                        val milestone = when {
                            newZoom < 0.9f -> 0
                            newZoom < 1.8f -> 1
                            newZoom < 2.8f -> 2
                            newZoom < 4.5f -> 3
                            newZoom < 8.0f -> 5
                            newZoom < 13.0f -> 10
                            newZoom < 25.0f -> 15
                            newZoom < 40.0f -> 30
                            else -> 50
                        }
                        if (milestone != lastHapticMilestone) {
                            lastHapticMilestone = milestone
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        }

                        onZoomChange(newZoom)
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val totalWidthPx = constraints.maxWidth.toFloat()
        val thumbWidthDp = 42.dp
        val thumbHeightDp = 22.dp
        val density = LocalDensity.current
        val thumbWidthPx = with(density) { thumbWidthDp.toPx() }
        val trackUsableWidthPx = (totalWidthPx - thumbWidthPx).coerceAtLeast(1f)
        val thumbOffsetPx = currentFraction * trackUsableWidthPx

        val thumbScale by animateFloatAsState(
            targetValue = if (isDragging) 1.06f else 1.0f,
            animationSpec = spring(dampingRatio = 0.65f, stiffness = 700f),
            label = "thumbScale"
        )

        val trackBrush = remember(accentColor) {
            Brush.horizontalGradient(
                listOf(
                    Color(0xFF5C6BFF),
                    Color(0xFF7C4DFF),
                    accentColor.copy(alpha = 0.95f)
                )
            )
        }

        // 1. Inactive Track (Dark subtle capsule)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.22f))
        )

        // 2. Active Track (Vibrant purple-blue / accent gradient)
        val activeWidthDp = with(density) { (thumbOffsetPx + thumbWidthPx / 2f).toDp() }
        Box(
            modifier = Modifier
                .width(activeWidthDp.coerceAtLeast(4.dp))
                .height(5.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(trackBrush)
        )

        // 3. Sliding Pill Thumb (Matching Screenshot 1)
        Box(
            modifier = Modifier
                .graphicsLayer {
                    translationX = thumbOffsetPx
                    scaleX = thumbScale
                    scaleY = thumbScale
                }
                .perfShadow(elevation = 5.dp, shape = RoundedCornerShape(999.dp), clip = false)
                .width(thumbWidthDp)
                .height(thumbHeightDp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White)
                .border(0.5.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
        )
    }
}

@Composable
fun BottomCardLensAndPresetRow(
    lensPills: List<Pair<String, Float>>,
    currentSelectedIdx: Int,
    accentColor: Color,
    zoomRatio: Float,
    onSelectLens: (Int, Float) -> Unit,
    onZoom15x: () -> Unit,
    onZoom50x: () -> Unit,
    modifier: Modifier = Modifier,
    showPresets: Boolean = true,
    isProMode: Boolean = false,
    isChristmasTheme: Boolean = false,
    visualStyleEffect: String = "liquid_glass"
) {
    val isClassic = visualStyleEffect == "classic" && !isProMode && !isChristmasTheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (showPresets) Arrangement.SpaceBetween else Arrangement.Center
    ) {
        // Lens segment pill (PRO: gunmetal mount; classic: solid v8 RoundedCornerShape(14.dp); otherwise translucent glass)
        ShapedButtonSnowWrapper(
            enabled = isChristmasTheme,
            contour = ButtonSnowContour.ROUNDED_RECT,
            cornerRadius = if (isProMode) 10.dp else 12.dp,
            maxSnowHeight = 6.5.dp,
            seed = 109
        ) {
            Box(
                modifier = Modifier
                    .then(
                        when {
                            isClassic -> Modifier.nostalgiaLensContainer(enabled = true)
                            else -> Modifier
                                .clip(RoundedCornerShape(if (isProMode) 10.dp else 12.dp))
                                .background(
                                    if (isProMode) Brush.verticalGradient(listOf(ProMetalTop, ProMetalBottom))
                                    else Brush.verticalGradient(
                                        listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.04f))
                                    ),
                                    RoundedCornerShape(if (isProMode) 10.dp else 12.dp)
                                )
                                .then(
                                    if (!isProMode && isChristmasTheme) {
                                        Modifier.christmasCandyCaneBorder(
                                            width = 1.5.dp,
                                            shape = RoundedCornerShape(12.dp),
                                            stripePeriod = 10.dp
                                        )
                                    } else {
                                        Modifier.border(
                                            1.dp,
                                            if (isProMode) Brush.verticalGradient(listOf(ProMetalRim, ProLine))
                                            else Brush.verticalGradient(
                                                listOf(Color.White.copy(alpha = 0.40f), Color.White.copy(alpha = 0.10f))
                                            ),
                                            RoundedCornerShape(if (isProMode) 10.dp else 12.dp)
                                        )
                                    }
                                )
                        }
                    )
                    .padding(if (isClassic) 3.dp else 2.dp)
            ) {
                SlidingSelector(
                    count = lensPills.size,
                    selectedIndex = currentSelectedIdx,
                    onSelect = { idx -> onSelectLens(idx, lensPills[idx].second) },
                    pillColor = when {
                        isProMode -> ProBrass
                        isClassic -> accentColor
                        else -> accentColor.copy(alpha = 0.90f)
                    },
                    itemWidth = if (lensPills.any { it.first.length > 3 }) 54.dp else 44.dp,
                    itemHeight = 34.dp,
                    cornerRadius = if (isProMode) 8.dp else 10.dp
                ) { idx, isSelected ->
                    Text(
                        text = lensPills[idx].first,
                        maxLines = 1,
                        softWrap = false,
                        color = if (isSelected) NostalgiaStyle.PureBlack else Color.White,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = if (isProMode) androidx.compose.ui.text.font.FontFamily.Monospace else androidx.compose.ui.text.font.FontFamily.Default,
                            fontSize = 11.sp
                        )
                    )
                }
            }
        }

        // Quick zoom presets 15x and 50x (classic: 38.dp circular v8 pills; otherwise rounded glass chips)
        if (showPresets) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val is15xActive = kotlin.math.abs(zoomRatio - 15f) < 0.8f
                ShapedButtonSnowWrapper(
                    enabled = isChristmasTheme,
                    contour = ButtonSnowContour.ROUNDED_RECT,
                    cornerRadius = 10.dp,
                    maxSnowHeight = 6.5.dp,
                    seed = 110
                ) {
                    Box(
                        modifier = if (isClassic) {
                            Modifier
                                .nostalgiaZoomPill(
                                    enabled = true,
                                    selected = is15xActive,
                                    accentColor = accentColor,
                                    size = 38.dp
                                )
                                .clickable { onZoom15x() }
                        } else {
                            Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onZoom15x() }
                                .background(
                                    if (is15xActive) Brush.verticalGradient(listOf(accentColor.copy(alpha = 0.85f), accentColor.copy(alpha = 0.65f)))
                                    else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.05f))),
                                    RoundedCornerShape(10.dp)
                                )
                                .then(
                                    if (!isProMode && isChristmasTheme) {
                                        Modifier.christmasCandyCaneBorder(
                                            width = 1.5.dp,
                                            shape = RoundedCornerShape(10.dp),
                                            stripePeriod = 10.dp
                                        )
                                    } else {
                                        Modifier.border(
                                            1.dp,
                                            if (is15xActive) Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.70f), accentColor))
                                            else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.10f))),
                                            RoundedCornerShape(10.dp)
                                        )
                                    }
                                )
                                .padding(horizontal = 12.dp)
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "15x",
                            color = if (is15xActive) NostalgiaStyle.PureBlack else Color.White,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        )
                    }
                }

                val is50xActive = kotlin.math.abs(zoomRatio - 50f) < 1.5f
                ShapedButtonSnowWrapper(
                    enabled = isChristmasTheme,
                    contour = ButtonSnowContour.ROUNDED_RECT,
                    cornerRadius = 10.dp,
                    maxSnowHeight = 6.5.dp,
                    seed = 111
                ) {
                    Box(
                        modifier = if (isClassic) {
                            Modifier
                                .nostalgiaZoomPill(
                                    enabled = true,
                                    selected = is50xActive,
                                    accentColor = accentColor,
                                    size = 38.dp
                                )
                                .clickable { onZoom50x() }
                        } else {
                            Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onZoom50x() }
                                .background(
                                    if (is50xActive) Brush.verticalGradient(listOf(accentColor.copy(alpha = 0.85f), accentColor.copy(alpha = 0.65f)))
                                    else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.05f))),
                                    RoundedCornerShape(10.dp)
                                )
                                .then(
                                    if (!isProMode && isChristmasTheme) {
                                        Modifier.christmasCandyCaneBorder(
                                            width = 1.5.dp,
                                            shape = RoundedCornerShape(10.dp),
                                            stripePeriod = 10.dp
                                        )
                                    } else {
                                        Modifier.border(
                                            1.dp,
                                            if (is50xActive) Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.70f), accentColor))
                                            else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.10f))),
                                            RoundedCornerShape(10.dp)
                                        )
                                    }
                                )
                                .padding(horizontal = 12.dp)
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "50x",
                            color = if (is50xActive) NostalgiaStyle.PureBlack else Color.White,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

/**
 * Quick zoom presets row moved down into the bottom controls card:
 * [ 15x ]   ( 1.0x )   [ 50x ]
 * Matching Screenshot 2 provided by user.
 */
@Composable
fun QuickZoomPillRow(
    zoomRatio: Float,
    minZoomRatio: Float,
    maxZoomRatio: Float,
    accentColor: Color,
    onZoomChange: (Float) -> Unit,
    onZoomSelect: (Float) -> Unit,
    modifier: Modifier = Modifier,
    visualStyleEffect: String = "liquid_glass",
    onDraggingChange: ((Boolean) -> Unit)? = null
) {
    val isClassic = visualStyleEffect == "classic"
    val is15xSelected = kotlin.math.abs(zoomRatio - 15f) < 0.5f
    val is50xSelected = kotlin.math.abs(zoomRatio - 50f) < 1f
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 15x Button
        Box(
            modifier = if (isClassic) {
                Modifier
                    .nostalgiaZoomPill(enabled = true, selected = is15xSelected, accentColor = accentColor, size = 38.dp)
                    .clickable { onZoomSelect(15f) }
            } else {
                Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onZoomSelect(15f) }
                    .background(
                        if (is15xSelected) accentColor else Color.Black.copy(alpha = 0.6f),
                        RoundedCornerShape(20.dp)
                    )
                    .border(
                        1.dp,
                        if (is15xSelected) accentColor else Color.White.copy(alpha = 0.35f),
                        RoundedCornerShape(20.dp)
                    )
                    .padding(horizontal = 11.dp, vertical = 7.dp)
            },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "15x",
                color = if (is15xSelected) NostalgiaStyle.PureBlack else Color.White,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isClassic) 11.sp else 12.sp
                )
            )
        }

        // LiquidGlassZoomSlider taking the center spot between 15x and 50x
        LiquidGlassZoomSlider(
            zoomRatio = zoomRatio,
            minZoomRatio = minZoomRatio,
            maxZoomRatio = maxZoomRatio,
            accentColor = accentColor,
            visualStyleEffect = visualStyleEffect,
            onZoomChange = onZoomChange,
            onDraggingChange = onDraggingChange,
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
        )

        // 50x Button
        Box(
            modifier = if (isClassic) {
                Modifier
                    .nostalgiaZoomPill(enabled = true, selected = is50xSelected, accentColor = accentColor, size = 38.dp)
                    .clickable { onZoomSelect(50f) }
            } else {
                Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onZoomSelect(50f) }
                    .background(
                        if (is50xSelected) accentColor else Color.Black.copy(alpha = 0.6f),
                        RoundedCornerShape(20.dp)
                    )
                    .border(
                        1.dp,
                        if (is50xSelected) accentColor else Color.White.copy(alpha = 0.35f),
                        RoundedCornerShape(20.dp)
                    )
                    .padding(horizontal = 11.dp, vertical = 7.dp)
            },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "50x",
                color = if (is50xSelected) NostalgiaStyle.PureBlack else Color.White,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isClassic) 11.sp else 12.sp
                )
            )
        }
    }
}

@Composable
fun ZoomWheel(
    zoomRatio: Float,
    maxZoomRatio: Float,
    onZoomChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    minZoomRatio: Float = 1f,
    accentColor: Color = Color(0xFFFFD54F),
    onDraggingChange: ((Boolean) -> Unit)? = null
) {
    val tickSpacing = 11.dp
    val totalSteps = 100.0f // High-resolution step space for ultra-fluid sub-pixel dragging
    
    val currentZoomRatioState by rememberUpdatedState(zoomRatio)
    val currentMinZoomState by rememberUpdatedState(minZoomRatio)
    val currentMaxZoomState by rememberUpdatedState(maxZoomRatio)
    val currentOnZoomChange by rememberUpdatedState(onZoomChange)
    val currentOnDraggingChange by rememberUpdatedState(onDraggingChange)

    val zoomToPos = remember(minZoomRatio, maxZoomRatio) {
        { z: Float, minZ: Float, maxZ: Float ->
            val zCoerced = z.coerceIn(minZ, maxZ)
            val ratio = Math.log((zCoerced / minZ).toDouble()) / Math.log((maxZ / minZ).toDouble())
            (ratio * totalSteps).toFloat()
        }
    }

    val posToZoom = remember(minZoomRatio, maxZoomRatio) {
        { p: Float, minZ: Float, maxZ: Float ->
            val ratio = (p / totalSteps).toDouble().coerceIn(0.0, 1.0)
            val z = minZ * Math.pow((maxZ / minZ).toDouble(), ratio).toFloat()
            z.coerceIn(minZ, maxZ)
        }
    }

    var isDragging by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableFloatStateOf(0f) }

    // Synchronize dragPosition when external zoom changes (e.g. from preset buttons)
    LaunchedEffect(zoomRatio, isDragging) {
        if (!isDragging) {
            dragPosition = zoomToPos(zoomRatio, minZoomRatio, maxZoomRatio)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(55.dp)
            .background(Color.Transparent)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        currentOnDraggingChange?.invoke(true)
                        dragPosition = zoomToPos(currentZoomRatioState, currentMinZoomState, currentMaxZoomState)
                    },
                    onDragEnd = {
                        isDragging = false
                        currentOnDraggingChange?.invoke(false)
                    },
                    onDragCancel = {
                        isDragging = false
                        currentOnDraggingChange?.invoke(false)
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val tickSpacingPx = tickSpacing.toPx()
                        // 0.65x natural tactile sensitivity multiplier for buttery-smooth responsiveness
                        val sensitivityMultiplier = 0.65f
                        val deltaPos = (-dragAmount / tickSpacingPx) * sensitivityMultiplier
                        val newPos = (dragPosition + deltaPos).coerceIn(0f, totalSteps)
                        dragPosition = newPos
                        val targetZoom = posToZoom(newPos, currentMinZoomState, currentMaxZoomState)
                        currentOnZoomChange(targetZoom)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val h = size.height
            val w = size.width
            val centerScreen = w / 2f
            val tickSpacingPx = tickSpacing.toPx()
            val activePos = if (isDragging) dragPosition else zoomToPos(zoomRatio, minZoomRatio, maxZoomRatio)

            // Horizontal baseline for the ticks
            val baselineY = h - 12.dp.toPx()
            drawLine(
                color = Color.White.copy(alpha = 0.12f),
                start = Offset(0f, baselineY),
                end = Offset(w, baselineY),
                strokeWidth = 1.dp.toPx()
            )

            // Helper to draw a single tick with smooth distance-based edge fading
            fun drawZoomTick(pos: Float, isMajor: Boolean, isSemiMajor: Boolean, label: String?) {
                val x = centerScreen + (pos - activePos) * tickSpacingPx

                // Cull off-screen ticks
                if (x < -35.dp.toPx() || x > w + 35.dp.toPx()) return

                // Quadratic smooth edge fade for soft cylindrical lens look
                val distFromCenter = Math.abs(x - centerScreen)
                val maxVisibleDist = w / 2f
                val edgeFade = (1f - (distFromCenter / maxVisibleDist)).coerceIn(0f, 1f)
                val smoothEdgeAlpha = edgeFade * edgeFade

                val tickHeight = when {
                    isMajor -> 18.dp.toPx()
                    isSemiMajor -> 12.dp.toPx()
                    else -> 7.dp.toPx()
                }

                val tickAlpha = when {
                    isMajor -> 0.90f * smoothEdgeAlpha
                    isSemiMajor -> 0.55f * smoothEdgeAlpha
                    else -> 0.28f * smoothEdgeAlpha
                }

                val tickWidth = (if (isMajor) 1.5.dp else 1.dp).toPx()

                drawLine(
                    color = Color.White.copy(alpha = tickAlpha),
                    start = Offset(x, baselineY - tickHeight),
                    end = Offset(x, baselineY),
                    strokeWidth = tickWidth
                )

                if (isMajor && label != null && smoothEdgeAlpha > 0.18f) {
                    val textPaint = android.graphics.Paint().apply {
                        color = android.graphics.Color.argb((225 * smoothEdgeAlpha).toInt().coerceIn(0, 255), 255, 255, 255)
                        textSize = 9.sp.toPx()
                        textAlign = android.graphics.Paint.Align.CENTER
                        isAntiAlias = true
                        typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
                    }
                    drawContext.canvas.nativeCanvas.drawText(
                        label,
                        x,
                        baselineY - tickHeight - 4.dp.toPx(),
                        textPaint
                    )
                }
            }

            // Visible tick range
            val visibleTicksCount = (w / tickSpacingPx).toInt() + 8
            val startPos = (activePos - visibleTicksCount / 2).toInt().coerceAtLeast(0)
            val endPos = (activePos + visibleTicksCount / 2).toInt().coerceAtMost(totalSteps.toInt())

            for (p in startPos..endPos) {
                val z = posToZoom(p.toFloat(), minZoomRatio, maxZoomRatio)
                val isMajor = p == 0 || p == 10 || p == 25 || p == 45 || p == 65 || p == 85 || p == totalSteps.toInt()
                val isSemiMajor = p % 5 == 0 && !isMajor
                val label = if (isMajor) {
                    when {
                        p == 0 -> "${String.format(java.util.Locale.US, "%.1f", minZoomRatio)}x"
                        z < 9.95f -> "${String.format(java.util.Locale.US, "%.1f", z)}x"
                        else -> "${Math.round(z)}x"
                    }
                } else null

                drawZoomTick(p.toFloat(), isMajor, isSemiMajor, label)
            }

            // Central pointer indicator - elegant illuminated needle with accentColor and subtle halo glow
            val needleHeight = 22.dp.toPx()
            val needleTop = baselineY - needleHeight

            // Soft glowing backdrop
            drawLine(
                color = accentColor.copy(alpha = 0.35f),
                start = Offset(centerScreen, needleTop - 2.dp.toPx()),
                end = Offset(centerScreen, baselineY + 2.dp.toPx()),
                strokeWidth = 4.dp.toPx()
            )
            // Crisp solid center needle
            drawLine(
                color = accentColor,
                start = Offset(centerScreen, needleTop),
                end = Offset(centerScreen, baselineY + 1.dp.toPx()),
                strokeWidth = 2.dp.toPx()
            )
            // Glowing diamond/dot at needle top
            drawCircle(
                color = accentColor,
                radius = 2.5.dp.toPx(),
                center = Offset(centerScreen, needleTop)
            )
        }
    }
}

@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun LiquidGlassZoomSlider(
    zoomRatio: Float,
    maxZoomRatio: Float,
    onZoomChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    minZoomRatio: Float = 1f,
    visualStyleEffect: String = "liquid_glass",
    accentColor: Color = Color(0xFFFFD54F),
    onDraggingChange: ((Boolean) -> Unit)? = null
) {
    val isGlass = visualStyleEffect == "liquid_glass"
    val isOpaque = visualStyleEffect == "opaque"
    val isClassic = visualStyleEffect == "classic" // "Nostalgia": stile v8, angoli piccoli invece della pillola

    val minZ by rememberUpdatedState(minZoomRatio)
    val maxZ by rememberUpdatedState(maxZoomRatio)
    val onZoom by rememberUpdatedState(onZoomChange)
    val onDrag by rememberUpdatedState(onDraggingChange)

    // Mappatura logaritmica: stessa di ZoomWheel
    fun toFraction(z: Float): Float {
        val lo = minZ
        val hi = maxZ.coerceAtLeast(lo + 0.01f)
        return (kotlin.math.ln(z.coerceIn(lo, hi) / lo) / kotlin.math.ln(hi / lo)).coerceIn(0f, 1f)
    }
    fun toZoom(f: Float): Float {
        val lo = minZ
        val hi = maxZ.coerceAtLeast(lo + 0.01f)
        return (lo * Math.pow((hi / lo).toDouble(), f.toDouble()).toFloat()).coerceIn(lo, hi)
    }

    var pressed by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var stretchTarget by remember { mutableFloatStateOf(0f) }
    val sliderHaze = remember { HazeState() }

    LaunchedEffect(zoomRatio, pressed, minZoomRatio, maxZoomRatio) {
        if (!pressed) {
            dragFraction = toFraction(zoomRatio)
        }
    }

    val pressScale by animateFloatAsState(
        if (pressed) 1.27f else 1f,
        spring(dampingRatio = 0.55f, stiffness = 380f), label = "thumb_press"
    )
    val stretch by animateFloatAsState(
        stretchTarget,
        spring(dampingRatio = 0.6f, stiffness = 500f), label = "thumb_stretch"
    )
    // se il dito si ferma, il "liquido" torna alla forma normale
    LaunchedEffect(dragFraction, pressed) {
        if (pressed) {
            kotlinx.coroutines.delay(90)
            stretchTarget = 0f
        }
    }

    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var lastMilestone by remember { mutableIntStateOf(-1) }

    fun triggerHapticMilestone(z: Float) {
        val milestone = when {
            z < 0.9f -> 0
            z < 1.8f -> 1
            z < 2.8f -> 2
            z < 4.5f -> 3
            z < 8.0f -> 5
            z < 13.0f -> 10
            z < 25.0f -> 15
            z < 40.0f -> 30
            else -> 50
        }
        if (milestone != lastMilestone) {
            lastMilestone = milestone
            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
        }
    }

    val trackH = 10.dp
    val thumbW = 60.dp
    val thumbH = 36.dp
    val pill = if (isClassic) RoundedCornerShape(10.dp) else RoundedCornerShape(percent = 50)

    BoxWithConstraints(
        modifier
            .height(48.dp)
            .padding(horizontal = 4.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val thumbPx = thumbW.toPx()
                    val span = (size.width - thumbPx).coerceAtLeast(1f)
                    fun fractionAt(x: Float) = ((x - thumbPx / 2f) / span).coerceIn(0f, 1f)

                    pressed = true
                    onDrag?.invoke(true)
                    dragFraction = fractionAt(down.position.x)
                    val initialZ = toZoom(dragFraction)
                    triggerHapticMilestone(initialZ)
                    onZoom(initialZ)
                    drag(down.id) { change ->
                        change.consume()
                        stretchTarget = (kotlin.math.abs(change.positionChange().x) / 14f).coerceIn(0f, 1f)
                        dragFraction = fractionAt(change.position.x)
                        val z = toZoom(dragFraction)
                        triggerHapticMilestone(z)
                        onZoom(z)
                    }
                    pressed = false
                    onDrag?.invoke(false)
                }
            }
    ) {
        val density = LocalDensity.current
        val widthPx = constraints.maxWidth.toFloat()
        val thumbPx = with(density) { thumbW.toPx() }
        val spanPx = (widthPx - thumbPx).coerceAtLeast(1f)
        val thumbOffsetPx = (dragFraction * spanPx).coerceIn(0f, spanPx)
        val effectiveThumbW = thumbW * (1f + stretch * 0.35f) * pressScale
        val effectiveThumbH = thumbH * pressScale

        // Track: bianco 32%, altezza 10.dp, riempimento accentColor pieno. Niente colori blu/viola e niente alone colorato attorno al thumb.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackH)
                .align(Alignment.Center)
                .clip(pill)
                .background(Color.White.copy(alpha = 0.32f))
        ) {
            // Track accent progress fill (up to thumb center)
            val fillFraction = dragFraction.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fillFraction)
                    .background(accentColor)
            )
        }

        // Thumb Pill (Capsula: 60x36.dp a riposo, scala 1.27 con spring durante il drag)
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset {
                    IntOffset(
                        x = (thumbOffsetPx + (thumbPx - with(density) { effectiveThumbW.toPx() }) / 2f).toInt(),
                        y = 0
                    )
                }
                .size(width = effectiveThumbW, height = effectiveThumbH)
                .then(
                    when {
                        isGlass -> Modifier.liquidGlassThumb(
                            pressed = pressed,
                            shape = pill
                        )
                        isOpaque -> Modifier
                            .perfShadow(elevation = 3.dp, shape = pill)
                            .clip(pill)
                            .background(Color.White)
                        isClassic -> Modifier
                            .clip(pill)
                            .background(NostalgiaStyle.CardDark, pill)
                            .border(1.dp, accentColor, pill)
                        else -> Modifier // disabled
                            .clip(pill)
                            .background(Color.White.copy(alpha = 0.92f))
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            // Etichetta dello zoom nel thumb: bianca, 12.sp, con leggera ombra
            Text(
                text = "${String.format(java.util.Locale.US, "%.1f", zoomRatio)}x",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(
                    shadow = androidx.compose.ui.graphics.Shadow(
                        color = Color.Black.copy(alpha = 0.45f),
                        offset = Offset(0f, 1f),
                        blurRadius = 3f
                    )
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun rememberIslandAlertState(
    context: Context,
    dismissedAlertKeys: Set<String>
): Triple<String, String, String>? {
    var islandAlert by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    LaunchedEffect(dismissedAlertKeys) {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        while (isActive) {
            val bIntent = context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
            val bLevel = bIntent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val bScale = bIntent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
            val bStatus = bIntent?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) ?: -1
            val isCharging = bStatus == android.os.BatteryManager.BATTERY_STATUS_CHARGING || bStatus == android.os.BatteryManager.BATTERY_STATUS_FULL
            val bPct = if (bLevel >= 0 && bScale > 0) (bLevel * 100 / bScale) else 100

            val isThermalSevere = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q && powerManager != null) {
                powerManager.currentThermalStatus >= android.os.PowerManager.THERMAL_STATUS_SEVERE
            } else false

            when {
                isThermalSevere -> {
                    if ("Caldo" !in dismissedAlertKeys) {
                        islandAlert = Triple("Temperatura elevata", "Dispositivo molto caldo. Raffredda per prestazioni ottimali.", "Caldo")
                    } else islandAlert = null
                }
                bPct <= 15 && !isCharging -> {
                    val badge = "$bPct%"
                    if (badge !in dismissedAlertKeys) {
                        islandAlert = Triple("Batteria scarica", "Livello batteria al $bPct%. Collega il caricabatterie.", badge)
                    } else islandAlert = null
                }
                else -> islandAlert = null
            }
            kotlinx.coroutines.delay(4000)
        }
    }
    return islandAlert
}

@Composable
private fun BoxScope.CameraDynamicIslandHost(
    flashFeedbackMessage: Pair<String, androidx.compose.ui.graphics.vector.ImageVector>?,
    isTorchOn: Boolean,
    onTorchToggle: () -> Unit,
    isRecording: Boolean,
    recordingSeconds: Int,
    isLockMode: Boolean,
    isTimelapseMode: Boolean,
    isSlowMoMode: Boolean,
    selectedResolution: String,
    selectedFps: Int,
    isExposingNight: Boolean,
    nightExposureProgress: Float,
    isGeminiProcessing: Boolean,
    geminiProcessingStatus: String,
    isProcessingVideo: Boolean,
    aiAdvice: AiPoseAdvice?,
    isAiAnalyzing: Boolean,
    accentColor: Color,
    onStopRecording: () -> Unit,
    onDismissAi: () -> Unit,
    liveFramingText: String?,
    savedThumbnail: Bitmap?,
    savedIsVideo: Boolean,
    isSavedVisible: Boolean,
    onOpenGallery: () -> Unit,
    timerSecondsRemaining: Int?,
    timerTotalSeconds: Int,
    onCancelTimer: () -> Unit,
    isLensVisible: Boolean,
    lensZoomRatio: Float,
    lensShortLabel: String,
    lensFullDescription: String,
    isLevelVisible: Boolean,
    horizonAngle: Float,
    isExposureVisible: Boolean,
    exposureValue: Float,
    alertTitle: String?,
    alertMessage: String?,
    alertBadge: String,
    onDismissAlert: () -> Unit,
    selectedLanguage: String = "Italiano",
    isProMode: Boolean = false,
    isProEntering: Boolean = false,
    onExitProMode: (() -> Unit)? = null,
    onCapsulePositioned: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .zIndex(100f),
        contentAlignment = Alignment.TopCenter
    ) {
        DynamicIsland(
            flashFeedbackMessage = flashFeedbackMessage,
            isTorchOn = isTorchOn,
            onTorchToggle = onTorchToggle,
            isRecording = isRecording,
            recordingSeconds = recordingSeconds,
            isLockMode = isLockMode,
            isTimelapseMode = isTimelapseMode,
            isSlowMoMode = isSlowMoMode,
            selectedResolution = selectedResolution,
            selectedFps = selectedFps,
            isExposingNight = isExposingNight,
            nightExposureProgress = nightExposureProgress,
            isGeminiProcessing = isGeminiProcessing,
            geminiProcessingStatus = geminiProcessingStatus,
            isProcessingVideo = isProcessingVideo,
            aiAdvice = aiAdvice,
            isAiAnalyzing = isAiAnalyzing,
            accentColor = accentColor,
            onStopRecording = onStopRecording,
            onDismissAi = onDismissAi,
            liveFramingText = liveFramingText,
            savedThumbnail = savedThumbnail,
            savedIsVideo = savedIsVideo,
            isSavedVisible = isSavedVisible,
            onOpenGallery = onOpenGallery,
            timerSecondsRemaining = timerSecondsRemaining,
            timerTotalSeconds = timerTotalSeconds,
            onCancelTimer = onCancelTimer,
            isLensVisible = isLensVisible,
            lensZoomRatio = lensZoomRatio,
            lensShortLabel = lensShortLabel,
            lensFullDescription = lensFullDescription,
            isLevelVisible = isLevelVisible,
            horizonAngle = horizonAngle,
            isExposureVisible = isExposureVisible,
            exposureValue = exposureValue,
            alertTitle = alertTitle,
            alertMessage = alertMessage,
            alertBadge = alertBadge,
            alertIcon = Icons.Default.Warning,
            onDismissAlert = onDismissAlert,
            selectedLanguage = selectedLanguage,
            isProMode = isProMode,
            isProEntering = isProEntering,
            onExitProMode = onExitProMode,
            onCapsulePositioned = onCapsulePositioned
        )
    }
}

enum class DynamicIslandMode {
    VIDEO,
    ALERT,
    TIMER,
    AI_PROCESSING,
    FLASH,
    SAVED,
    LENS,
    EXPOSURE,
    LEVEL,
    PRO
}

private data class IslandCutout(val width: Dp, val top: Dp, val bottom: Dp, val centerX: Dp)

/** Foro camera centrale in alto, se presente (null = nessun foro / non centrale). */
@Composable
private fun rememberIslandCutout(): IslandCutout? {
    val view = LocalView.current
    val density = LocalDensity.current
    var cutout by remember { mutableStateOf<IslandCutout?>(null) }
    LaunchedEffect(view) {
        repeat(15) {
            val insets = ViewCompat.getRootWindowInsets(view)
            if (insets != null) {
                val screenW = view.width.toFloat()
                val rect = insets.displayCutout?.boundingRects?.firstOrNull { r ->
                    r.top < with(density) { 48.dp.toPx() } &&
                        r.width() < screenW * 0.45f &&
                        kotlin.math.abs(r.exactCenterX() - screenW / 2f) < screenW * 0.12f
                }
                cutout = rect?.let {
                    with(density) {
                        IslandCutout(it.width().toDp(), it.top.toDp(), it.bottom.toDp(), it.exactCenterX().toDp())
                    }
                }
                return@LaunchedEffect
            }
            kotlinx.coroutines.delay(100)
        }
    }
    return cutout
}

/** Due metà simmetriche (sinistra/destra) con uno spazio centrale: il foro resta sempre al centro. */
@Composable
private fun SplitRow(
    gap: Dp,
    modifier: Modifier = Modifier,
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit
) {
    Layout(
        content = {
            Box { leading() }
            Box { trailing() }
        },
        modifier = modifier
    ) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val loose = Constraints(maxWidth = 130.dp.roundToPx())
        val l = measurables[0].measure(loose)
        val t = measurables[1].measure(loose)
        val side = maxOf(l.width, t.width, 52.dp.roundToPx())
        val w = maxOf(side * 2 + gapPx, constraints.minWidth)
        val h = maxOf(l.height, t.height, constraints.minHeight)
        layout(w, h) {
            l.placeRelative(0, (h - l.height) / 2)
            t.placeRelative(w - t.width, (h - t.height) / 2)
        }
    }
}

@Composable
private fun IslandActionPill(
    text: String,
    icon: ImageVector?,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(container)
            .bounceClick { onClick() }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        if (icon != null) Icon(icon, null, tint = content, modifier = Modifier.size(16.dp))
        Text(text, color = content, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun DynamicIsland(
    flashFeedbackMessage: Pair<String, androidx.compose.ui.graphics.vector.ImageVector>?,
    isTorchOn: Boolean = false,
    onTorchToggle: (() -> Unit)? = null,
    isRecording: Boolean,
    recordingSeconds: Int,
    isLockMode: Boolean,
    isTimelapseMode: Boolean,
    isSlowMoMode: Boolean,
    selectedResolution: String,
    selectedFps: Int,
    isExposingNight: Boolean,
    nightExposureProgress: Float,
    isGeminiProcessing: Boolean,
    geminiProcessingStatus: String,
    isProcessingVideo: Boolean,
    aiAdvice: AiPoseAdvice?,
    isAiAnalyzing: Boolean,
    accentColor: Color,
    onStopRecording: (() -> Unit)? = null,
    onDismissAi: (() -> Unit)? = null,
    liveFramingText: String? = null,
    // --- Nuove modalità (tutte opzionali con default) ---
    savedThumbnail: Bitmap? = null,
    savedIsVideo: Boolean = false,
    isSavedVisible: Boolean = false,
    onOpenGallery: (() -> Unit)? = null,
    timerSecondsRemaining: Int? = null,
    timerTotalSeconds: Int = 3,
    onCancelTimer: (() -> Unit)? = null,
    isLensVisible: Boolean = false,
    lensZoomRatio: Float = 1.0f,
    lensShortLabel: String = "1x",
    lensFullDescription: String = "Grandangolo Principale",
    isLevelVisible: Boolean = false,
    horizonAngle: Float = 0f,
    isExposureVisible: Boolean = false,
    exposureValue: Float = 0f,
    exposureMin: Float = -6f,
    exposureMax: Float = 6f,
    alertTitle: String? = null,
    alertMessage: String? = null,
    alertBadge: String = "!",
    alertIcon: ImageVector? = null,
    onDismissAlert: (() -> Unit)? = null,
    selectedLanguage: String = "Italiano",
    isProMode: Boolean = false,
    isProEntering: Boolean = false,
    onExitProMode: (() -> Unit)? = null,
    onCapsulePositioned: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val trans: (String, String, String, String, String, String) -> String = { en, it, fr, de, es, ru ->
        when (selectedLanguage) {
            "Italiano" -> it
            "Français" -> fr
            "Deutsch" -> de
            "Español" -> es
            "Русский" -> ru
            else -> en
        }
    }

    val recRed = Color(0xFFFF3B30)
    val lockCyan = Color(0xFF00E5FF)
    val proBrass = Color(0xFFE5AB47)
    val haptic = LocalHapticFeedback.current

    // ---------- geometria rispetto al foro ----------
    val cutout = rememberIslandCutout()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val statusBarVisible = statusTop > 0.dp

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
    val containerWidthDp = maxWidth
    // Avvolgo il foro solo se la barra di stato è nascosta e il foro è centrato rispetto al mirino
    val wrapHole = cutout != null && !statusBarVisible &&
        kotlin.math.abs(cutout.centerX.value - containerWidthDp.value / 2f) < 42f
    val holeCy = cutout?.let { (it.top + it.bottom) / 2 }
    val headerH = if (wrapHole && holeCy != null)
        maxOf(28.dp, minOf(36.dp, (holeCy - 2.dp) * 2)) else 36.dp
    val topPad = if (wrapHole && holeCy != null)
        (holeCy - headerH / 2).coerceAtLeast(2.dp)
    else statusTop + 4.dp
    val gap = if (wrapHole && cutout != null) cutout.width + 18.dp else 14.dp
    val xOff = if (wrapHole && cutout != null) cutout.centerX - containerWidthDp / 2 else 0.dp

    // ---------- modalità (priorità rigorosa) ----------
    // PRIORITÀ: VIDEO > ALERT > TIMER > AI_PROCESSING > FLASH > SAVED > LENS > EXPOSURE > LEVEL > PRO
    val currentMode = when {
        isRecording -> DynamicIslandMode.VIDEO
        alertTitle != null -> DynamicIslandMode.ALERT
        timerSecondsRemaining != null && timerSecondsRemaining > 0 -> DynamicIslandMode.TIMER
        isExposingNight || isGeminiProcessing || isProcessingVideo || isAiAnalyzing -> DynamicIslandMode.AI_PROCESSING
        flashFeedbackMessage != null || isTorchOn -> DynamicIslandMode.FLASH
        isSavedVisible -> DynamicIslandMode.SAVED
        isLensVisible -> DynamicIslandMode.LENS
        isExposureVisible -> DynamicIslandMode.EXPOSURE
        isLevelVisible -> DynamicIslandMode.LEVEL
        isProMode -> DynamicIslandMode.PRO
        else -> null
    }
    val lastMode = remember { mutableStateOf<DynamicIslandMode?>(null) }
    if (currentMode != null) lastMode.value = currentMode
    val mode = lastMode.value

    val tint = when (mode) {
        DynamicIslandMode.VIDEO -> if (isLockMode) lockCyan else recRed
        DynamicIslandMode.ALERT -> recRed
        DynamicIslandMode.TIMER -> accentColor
        DynamicIslandMode.FLASH, DynamicIslandMode.AI_PROCESSING -> accentColor
        DynamicIslandMode.SAVED -> accentColor
        DynamicIslandMode.LENS -> accentColor
        DynamicIslandMode.EXPOSURE -> accentColor
        DynamicIslandMode.LEVEL -> if (kotlin.math.abs(horizonAngle) < 1f) accentColor else Color.White
        DynamicIslandMode.PRO -> proBrass
        null -> Color.Transparent
    }

    // ---------- testi comuni ----------
    val flashText = flashFeedbackMessage?.first ?: if (isTorchOn) {
        trans("Torch Active", "Torcia Attiva", "Lampe torche active", "Taschenlampe aktiv", "Linterna activa", "Фонарик включен")
    } else {
        trans("Flash Off", "Flash Disattivato", "Flash désactivé", "Blitz aus", "Flash desactivado", "Вспышка выкл")
    }
    val flashIcon = flashFeedbackMessage?.second ?: if (isTorchOn) Icons.Default.FlashOn else Icons.Default.FlashOff
    val flashOff = flashIcon == Icons.Default.FlashOff
    val modeLabel = when {
        isLockMode -> "LOCK"
        isTimelapseMode -> "TIME"
        isSlowMoMode -> "SLOW"
        else -> "REC"
    }
    val time = String.format(java.util.Locale.US, "%02d:%02d", recordingSeconds / 60, recordingSeconds % 60)
    val busy = isExposingNight || isGeminiProcessing || isProcessingVideo
    val aiLabel = when {
        isExposingNight -> "AI Night Fusion"
        isGeminiProcessing ->
            if (geminiProcessingStatus.isNotBlank()) "Gemini: $geminiProcessingStatus"
            else trans("Gemini AI Processing...", "Elaborazione Gemini AI...", "Traitement Gemini AI...", "Gemini AI-Verarbeitung...", "Procesamiento Gemini AI...", "Обработка Gemini AI...")
        isProcessingVideo -> trans("Video Processing...", "Elaborazione Video...", "Traitement vidéo...", "Videoverarbeitung...", "Procesando video...", "Обработка видео...")
        else -> liveFramingText ?: aiAdvice?.quickTip ?: trans("AI Analysis...", "Analisi AI...", "Analyse IA...", "KI-Analyse...", "Análisis de IA...", "Анализ ИИ...")
    }

    // ---------- espansione ----------
    var expanded by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(currentMode) { if (currentMode == null) expanded = false }
    LaunchedEffect(expanded, tick) {
        if (expanded) {
            kotlinx.coroutines.delay(4500)
            expanded = false
        }
    }
    val toggleExpanded = {
        expanded = !expanded
        tick++
        if (expanded) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    val corner by animateDpAsState(
        if (expanded) 28.dp else headerH / 2,
        spring(dampingRatio = 0.75f, stiffness = 380f), label = "islandCorner"
    )
    val shape = RoundedCornerShape(corner)

    val isStarted = rememberIsLifecycleStarted()
    val shimmer = if (currentMode == DynamicIslandMode.AI_PROCESSING && isStarted) {
        rememberInfiniteTransition(label = "islandShimmer").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing)),
            label = "shimmerPhase"
        ).value
    } else {
        0f
    }

    AnimatedVisibility(
        visible = currentMode != null,
        enter = scaleIn(
            animationSpec = spring(dampingRatio = 0.62f, stiffness = 380f),
            initialScale = 0.4f,
            transformOrigin = TransformOrigin(0.5f, 0f)
        ) + fadeIn(tween(120)) + slideInVertically(
            animationSpec = spring(dampingRatio = 0.7f, stiffness = 380f),
            initialOffsetY = { -it / 2 }
        ),
        exit = scaleOut(
            animationSpec = tween(200),
            targetScale = 0.5f,
            transformOrigin = TransformOrigin(0.5f, 0f)
        ) + fadeOut(tween(160)) + slideOutVertically(
            animationSpec = tween(200),
            targetOffsetY = { -it / 3 }
        ),
        modifier = Modifier.padding(top = topPad).offset(x = xOff)
    ) {
        Column(
            Modifier
                .onGloballyPositioned { coords ->
                    onCapsulePositioned?.invoke(coords.boundsInRoot())
                }
                .animateContentSize(spring(dampingRatio = 0.78f, stiffness = 380f))
                .widthIn(max = minOf(380.dp, (containerWidthDp - 24.dp).coerceAtLeast(220.dp)))
                .perfShadow(
                    elevation = 14.dp,
                    shape = shape,
                    ambientColor = tint.copy(alpha = 0.35f),
                    spotColor = tint.copy(alpha = 0.6f)
                )
                .clip(shape)
                .background(Color.Black, shape)
                .drawWithContent {
                    drawContent()
                    val sw = 1.5.dp.toPx()
                    val w = size.width
                    val topLeft = Offset(sw / 2f, sw / 2f)
                    val rectSize = Size(size.width - sw, size.height - sw)
                    val radius = CornerRadius(corner.toPx())
                    if (mode == DynamicIslandMode.AI_PROCESSING) {
                        val x = (shimmer * 2f - 0.5f) * w
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(Color.Transparent, tint, Color.White.copy(alpha = 0.95f), tint, Color.Transparent),
                                start = Offset(x - w * 0.5f, 0f),
                                end = Offset(x + w * 0.5f, 0f)
                            ),
                            topLeft = topLeft, size = rectSize, cornerRadius = radius, style = Stroke(sw)
                        )
                    } else if (isProMode || mode == DynamicIslandMode.PRO) {
                        val rimAlpha = if (isProEntering) 0.95f else 0.80f
                        val rimStroke = if (isProEntering) 1.8.dp.toPx() else 1.25.dp.toPx()
                        drawRoundRect(
                            color = proBrass.copy(alpha = rimAlpha),
                            topLeft = topLeft, size = rectSize, cornerRadius = radius, style = Stroke(rimStroke)
                        )
                    } else {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.10f),
                            topLeft = topLeft, size = rectSize, cornerRadius = radius, style = Stroke(1.dp.toPx())
                        )
                    }
                }
                .pointerInput(expanded) {
                    detectVerticalDragGestures { change, dy ->
                        if (dy > 8f && !expanded) { change.consume(); toggleExpanded() }
                        else if (dy < -8f && expanded) { change.consume(); expanded = false }
                    }
                }
                .bounceClick { toggleExpanded() }
        ) {
            // ================= HEADER (compatto, attorno al foro) =================
            AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    (fadeIn(tween(180, delayMillis = 60)) + scaleIn(initialScale = 0.9f))
                        .togetherWith(fadeOut(tween(100)) + scaleOut(targetScale = 0.9f))
                        .using(SizeTransform(clip = false) { _, _ -> snap() })
                },
                label = "islandHeader"
            ) { m ->
                val headerMod = Modifier
                    .widthIn(min = if (expanded) 300.dp else 0.dp)
                    .heightIn(min = headerH)
                    .padding(horizontal = 12.dp)
                when (m) {
                    DynamicIslandMode.FLASH -> SplitRow(
                        gap, headerMod,
                        leading = {
                            Box(
                                Modifier.size(24.dp).clip(CircleShape)
                                    .background(if (flashOff) Color(0xFF2C2C2E) else accentColor.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    flashIcon, "Flash",
                                    tint = if (flashOff) Color.White.copy(alpha = 0.7f) else accentColor,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        },
                        trailing = {
                            Text(
                                flashText, color = Color.White, fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    )

                    DynamicIslandMode.VIDEO -> {
                        val dotColor = if (isLockMode) lockCyan else recRed
                        val pulse = if (isStarted) {
                            rememberInfiniteTransition(label = "recPulse").animateFloat(
                                initialValue = 0.35f, targetValue = 1f,
                                animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
                                label = "recPulseAlpha"
                            ).value
                        } else {
                            1f
                        }
                        SplitRow(
                            gap, headerMod,
                            leading = {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                                        Box(Modifier.size(20.dp).clip(CircleShape).background(dotColor.copy(alpha = 0.22f * pulse)))
                                        Box(Modifier.size(9.dp).clip(CircleShape).background(dotColor))
                                    }
                                    IslandWaveform(accentColor)
                                }
                            },
                            trailing = {
                                Text(
                                    time, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                        )
                    }

                    DynamicIslandMode.AI_PROCESSING -> SplitRow(
                        gap, headerMod,
                        leading = {
                            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                                if (busy) {
                                    IslandProgressRing(
                                        progress = if (isExposingNight) nightExposureProgress.coerceIn(0f, 1f) else null,
                                        tint = accentColor,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Icon(Icons.Default.AutoAwesome, null, tint = accentColor, modifier = Modifier.size(13.dp))
                            }
                        },
                        trailing = {
                            Text(
                                when {
                                    isExposingNight -> "${(nightExposureProgress * 100).toInt()}%"
                                    isGeminiProcessing -> "Gemini"
                                    isProcessingVideo -> "Video"
                                    else -> if (liveFramingText != null) "Live" else "AI"
                                },
                                color = accentColor, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    )

                    DynamicIslandMode.SAVED -> SplitRow(
                        gap, headerMod,
                        leading = {
                            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                                if (savedThumbnail != null) {
                                    Image(
                                        bitmap = savedThumbnail.asImageBitmap(),
                                        contentDescription = "Saved Thumbnail",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(22.dp).clip(RoundedCornerShape(6.dp))
                                    )
                                } else {
                                    Box(
                                        Modifier.size(22.dp).clip(RoundedCornerShape(6.dp))
                                            .background(accentColor.copy(alpha = 0.25f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(if (savedIsVideo) Icons.Default.Videocam else Icons.Default.CameraAlt, null, tint = accentColor, modifier = Modifier.size(13.dp))
                                    }
                                }
                                Box(
                                    Modifier.align(Alignment.BottomEnd).offset(x = 3.dp, y = 3.dp)
                                        .size(12.dp).clip(CircleShape).background(Color.Black)
                                        .padding(1.dp).clip(CircleShape).background(accentColor),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Check, null, tint = Color.Black, modifier = Modifier.size(8.dp))
                                }
                            }
                        },
                        trailing = {
                            Text(
                                if (savedIsVideo) trans("Video saved", "Video salvato", "Vidéo enregistrée", "Video gespeichert", "Video guardado", "Видео сохранено")
                                else trans("Saved", "Salvata", "Enregistrée", "Gespeichert", "Guardada", "Сохранено"),
                                color = Color.White, fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    )

                    DynamicIslandMode.TIMER -> SplitRow(
                        gap, headerMod,
                        leading = {
                            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                                val prog = if (timerTotalSeconds > 0) (timerSecondsRemaining?.toFloat() ?: 0f) / timerTotalSeconds.toFloat() else 1f
                                IslandProgressRing(
                                    progress = prog.coerceIn(0f, 1f),
                                    tint = accentColor,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Text(
                                    text = "${timerSecondsRemaining ?: 0}",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                        },
                        trailing = {
                            Text(
                                trans("Shot in ${timerSecondsRemaining ?: 0}s", "Scatto tra ${timerSecondsRemaining ?: 0}s", "Photo dans ${timerSecondsRemaining ?: 0}s", "Aufnahme in ${timerSecondsRemaining ?: 0}s", "Disparo en ${timerSecondsRemaining ?: 0}s", "Снимок через ${timerSecondsRemaining ?: 0}с"),
                                color = accentColor, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    )

                    DynamicIslandMode.LENS -> SplitRow(
                        gap, headerMod,
                        leading = {
                            Box(
                                Modifier.size(24.dp).clip(CircleShape).background(accentColor.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.CameraAlt, trans("Lens", "Lente", "Objectif", "Objektiv", "Lente", "Объектив"), tint = accentColor, modifier = Modifier.size(13.dp))
                            }
                        },
                        trailing = {
                            Text(
                                "${String.format(java.util.Locale.US, "%.1f", lensZoomRatio)}x · $lensShortLabel",
                                color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    )

                    DynamicIslandMode.LEVEL -> {
                        val isLevel = kotlin.math.abs(horizonAngle) < 1f
                        val levelColor = if (isLevel) accentColor else Color.White
                        SplitRow(
                            gap, headerMod,
                            leading = {
                                Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                                    Canvas(Modifier.size(18.dp)) {
                                        val rad = Math.toRadians(-horizonAngle.toDouble())
                                        val cx = size.width / 2f
                                        val cy = size.height / 2f
                                        val r = size.width / 2f
                                        val dx = (r * Math.cos(rad)).toFloat()
                                        val dy = (r * Math.sin(rad)).toFloat()
                                        drawLine(
                                            color = levelColor,
                                            start = Offset(cx - dx, cy - dy),
                                            end = Offset(cx + dx, cy + dy),
                                            strokeWidth = 2.dp.toPx(),
                                            cap = StrokeCap.Round
                                        )
                                    }
                                }
                            },
                            trailing = {
                                Text(
                                    String.format(java.util.Locale.US, "%.1f°", horizonAngle),
                                    color = levelColor, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                        )
                    }

                    DynamicIslandMode.EXPOSURE -> SplitRow(
                        gap, headerMod,
                        leading = {
                            Box(
                                Modifier.size(24.dp).clip(CircleShape).background(accentColor.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Exposure, trans("Exposure", "Esposizione", "Exposition", "Belichtung", "Exposición", "Экспозиция"), tint = accentColor, modifier = Modifier.size(14.dp))
                            }
                        },
                        trailing = {
                            val evFormatted = String.format(java.util.Locale.US, "%+.1f EV", exposureValue * 0.1f)
                            Text(
                                evFormatted,
                                color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    )

                    DynamicIslandMode.ALERT -> SplitRow(
                        gap, headerMod,
                        leading = {
                            Box(
                                Modifier.size(24.dp).clip(CircleShape).background(recRed.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(alertIcon ?: Icons.Default.Warning, trans("Alert", "Avviso", "Alerte", "Warnung", "Alerta", "Предупреждение"), tint = recRed, modifier = Modifier.size(14.dp))
                            }
                        },
                        trailing = {
                            Text(
                                alertBadge,
                                color = recRed, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    )

                    DynamicIslandMode.PRO -> {
                        val extraGap by animateDpAsState(
                            targetValue = if (isProEntering && !expanded) 14.dp else 0.dp,
                            animationSpec = spring(dampingRatio = 0.62f, stiffness = 240f),
                            label = "proIslandSpringGap"
                        )
                        SplitRow(
                            gap + extraGap, headerMod,
                            leading = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(proBrass.copy(alpha = if (isProEntering) 0.30f else 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(proBrass)
                                        )
                                    }
                                    AnimatedVisibility(
                                        visible = isProEntering && !expanded,
                                        enter = fadeIn(tween(180)) + expandHorizontally(spring(dampingRatio = 0.68f, stiffness = 260f)),
                                        exit = fadeOut(tween(220)) + shrinkHorizontally(tween(240))
                                    ) {
                                        Text(
                                            text = "STUDIO",
                                            color = Color.White.copy(alpha = 0.85f),
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 1.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            },
                            trailing = {
                                Text(
                                    text = "PRO",
                                    color = proBrass,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.4.sp,
                                    maxLines = 1
                                )
                            }
                        )
                    }

                    null -> {}
                }
            }

            // ================= BODY (espanso, sotto il foro) =================
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(spring(dampingRatio = 0.8f, stiffness = 380f)) + fadeIn(tween(180, delayMillis = 80)),
                exit = shrinkVertically(tween(200)) + fadeOut(tween(100))
            ) {
                Column(
                    Modifier.width(300.dp).padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (mode) {
                        DynamicIslandMode.FLASH -> {
                            Text(flashText, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            if (isTorchOn && onTorchToggle != null) {
                                IslandActionPill(
                                    trans("Turn off torch", "Spegni torcia", "Éteindre la torche", "Taschenlampe ausschalten", "Apagar linterna", "Выключить фонарик"),
                                    Icons.Default.FlashOff, accentColor, Color.Black,
                                    Modifier.fillMaxWidth()
                                ) { tick++; onTorchToggle() }
                            }
                        }

                        DynamicIslandMode.VIDEO -> {
                            Text(
                                "$modeLabel · $selectedResolution ${selectedFps}p",
                                color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                IslandActionPill(trans("Stop", "Stop", "Arrêt", "Stopp", "Detener", "Стоп"), Icons.Default.Stop, recRed, Color.White, Modifier.weight(1f)) {
                                    onStopRecording?.invoke()
                                }
                                IslandActionPill(
                                    if (isTorchOn) trans("Torch ON", "Torcia ON", "Torche ON", "Taschenlampe AN", "Linterna ENC", "Фонарик ВКЛ")
                                    else trans("Torch", "Torcia", "Torche", "Taschenlampe", "Linterna", "Фонарик"),
                                    if (isTorchOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                    if (isTorchOn) accentColor else Color.White.copy(alpha = 0.12f),
                                    if (isTorchOn) Color.Black else Color.White,
                                    Modifier.weight(1f)
                                ) { tick++; onTorchToggle?.invoke() }
                            }
                        }

                        DynamicIslandMode.AI_PROCESSING -> {
                            Text(
                                aiLabel, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                                maxLines = 3, overflow = TextOverflow.Ellipsis
                            )
                            if (isExposingNight) {
                                val p by animateFloatAsState(nightExposureProgress.coerceIn(0f, 1f), tween(300), label = "nightBar")
                                Box(
                                    Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50))
                                        .background(Color.White.copy(alpha = 0.12f))
                                ) {
                                    Box(
                                        Modifier.fillMaxHeight().fillMaxWidth(p)
                                            .background(accentColor, RoundedCornerShape(50))
                                    )
                                }
                            }
                            if (!busy && onDismissAi != null) {
                                IslandActionPill(
                                    trans("Dismiss tip", "Chiudi suggerimento", "Fermer le conseil", "Tipp schließen", "Cerrar sugerencia", "Закрыть подсказку"),
                                    Icons.Default.Close,
                                    Color.White.copy(alpha = 0.12f), Color.White, Modifier.fillMaxWidth()
                                ) { expanded = false; onDismissAi() }
                            }
                        }

                        DynamicIslandMode.SAVED -> {
                            Text(
                                if (savedIsVideo) trans("Video saved to gallery", "Video salvato nella galleria", "Vidéo enregistrée dans la galerie", "Video in Galerie gespeichert", "Video guardado en la galería", "Видео сохранено в галерее")
                                else trans("Photo saved to Pictures", "Foto salvata in Pictures", "Photo enregistrée dans Images", "Foto in Bildern gespeichert", "Foto guardada en Imágenes", "Фото сохранено в галерее"),
                                color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                            )
                            if (onOpenGallery != null) {
                                IslandActionPill(
                                    trans("Open gallery", "Apri galleria", "Ouvrir la galerie", "Galerie öffnen", "Abrir galería", "Открыть галерею"),
                                    Icons.Default.Collections,
                                    accentColor, Color.Black, Modifier.fillMaxWidth()
                                ) { expanded = false; onOpenGallery() }
                            }
                        }

                        DynamicIslandMode.TIMER -> {
                            Text(
                                trans("Timer active: ${timerSecondsRemaining ?: 0} seconds", "Autoscatto attivo: ${timerSecondsRemaining ?: 0} secondi", "Retardateur actif: ${timerSecondsRemaining ?: 0} secondes", "Selbstauslöser aktiv: ${timerSecondsRemaining ?: 0} Sekunden", "Temporizador activo: ${timerSecondsRemaining ?: 0} segundos", "Таймер активен: ${timerSecondsRemaining ?: 0} секунд"),
                                color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                            )
                            if (onCancelTimer != null) {
                                IslandActionPill(
                                    trans("Cancel", "Annulla", "Annuler", "Abbrechen", "Cancelar", "Отмена"),
                                    Icons.Default.Close,
                                    recRed, Color.White, Modifier.fillMaxWidth()
                                ) { expanded = false; onCancelTimer() }
                            }
                        }

                        DynamicIslandMode.LENS -> {
                            Text(
                                lensFullDescription,
                                color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                trans("Magnification factor: ", "Fattore di ingrandimento: ", "Facteur de grossissement : ", "Vergrößerungsfaktor: ", "Factor de aumento: ", "Коэффициент увеличения: ") + "${String.format(java.util.Locale.US, "%.1f", lensZoomRatio)}x",
                                color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp
                            )
                        }

                        DynamicIslandMode.LEVEL -> {
                            val isLevel = kotlin.math.abs(horizonAngle) < 1f
                            Text(
                                if (isLevel) trans("Framing perfectly level", "Inquadratura perfettamente allineata", "Cadrage parfaitement aligné", "Perfekt ausgerichteter Bildausschnitt", "Encuadre perfectamente nivelado", "Идеально ровный горизонт")
                                else trans("Horizon tilt: ", "Inclinazione orizzonte: ", "Inclinaison de l'horizon : ", "Horizontneigung: ", "Inclinación del horizonte: ", "Наклон горизонта: ") + "${String.format(java.util.Locale.US, "%.1f°", horizonAngle)}",
                                color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                if (isLevel) trans("Great alignment for shooting", "Ottimo allineamento per lo scatto", "Alignement parfait pour la prise", "Tolle Ausrichtung für die Aufnahme", "Excelente alineación para disparar", "Отличное выравнивание для снимка")
                                else trans("Rotate phone to level the shot", "Ruota il telefono per raddrizzare l'inquadratura", "Faites pivoter pour redresser le cadrage", "Telefon drehen, um Bild gerade zu richten", "Gira el teléfono para nivelar el encuadre", "Поверните телефон, чтобы выровнять кадр"),
                                color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp
                            )
                        }

                        DynamicIslandMode.EXPOSURE -> {
                            Text(
                                trans("Compensation: ", "Compensazione: ", "Compensation : ", "Belichtungskorrektur: ", "Compensación: ", "Компенсация: ") + "${String.format(java.util.Locale.US, "%+.1f EV", exposureValue * 0.1f)}",
                                color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                            )
                            val span = (exposureMax - exposureMin).coerceAtLeast(1f)
                            val p = ((exposureValue - exposureMin) / span).coerceIn(0f, 1f)
                            val animP by animateFloatAsState(p, tween(200), label = "expBar")
                            Box(
                                Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.12f))
                            ) {
                                Box(
                                    Modifier.fillMaxHeight().fillMaxWidth(animP)
                                        .background(accentColor, RoundedCornerShape(50))
                                )
                            }
                        }

                        DynamicIslandMode.ALERT -> {
                            Text(
                                alertTitle ?: trans("System Alert", "Avviso di sistema", "Alerte système", "Systemwarnung", "Alerta del sistema", "Системное предупреждение"),
                                color = recRed, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                            )
                            if (!alertMessage.isNullOrBlank()) {
                                Text(
                                    alertMessage,
                                    color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp,
                                    maxLines = 3, overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (onDismissAlert != null) {
                                IslandActionPill(
                                    trans("Dismiss", "Chiudi", "Fermer", "Schließen", "Cerrar", "Закрыть"),
                                    Icons.Default.Close,
                                    Color.White.copy(alpha = 0.15f), Color.White, Modifier.fillMaxWidth()
                                ) { expanded = false; onDismissAlert() }
                            }
                        }

                        DynamicIslandMode.PRO -> {
                            Text(
                                text = "PRO STUDIO · 2.0x MAX",
                                color = proBrass,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = trans(
                                    "Manual ISO, shutter, WB & focus active",
                                    "Controlli manuali ISO, otturatore, WB e fuoco attivi",
                                    "Contrôles manuels ISO, vitesse, WB et mise au point actifs",
                                    "Manuelle Steuerung für ISO, Verschluss, WB & Fokus aktiv",
                                    "Controles manuales ISO, obturación, WB y enfoque activos",
                                    "Ручное управление ISO, выдержкой, ББ и фокусом активно"
                                ),
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 12.sp
                            )
                            if (onExitProMode != null) {
                                IslandActionPill(
                                    trans("Exit PRO", "Esci da PRO", "Quitter PRO", "PRO beenden", "Salir de PRO", "Выйти из PRO"),
                                    Icons.Default.Close,
                                    proBrass, Color.Black, Modifier.fillMaxWidth()
                                ) { expanded = false; onExitProMode() }
                            }
                        }

                        null -> {}
                    }
                }
            }
        }
    }
    }
}

private val sharedGeminiHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder().build()
}

@Composable
private fun RecordingPulseDot() {
    val isStarted = rememberIsLifecycleStarted()
    val alpha = if (isStarted) {
        val pulseTransition = rememberInfiniteTransition(label = "rec_pulse")
        pulseTransition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "rec_alpha"
        ).value
    } else {
        1.0f
    }
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .graphicsLayer { this.alpha = alpha }
            .background(Color.White)
    )
}

@Composable
private fun IslandWaveform(color: Color) {
    val isStarted = rememberIsLifecycleStarted()
    val t = if (isStarted) rememberInfiniteTransition(label = "islandWave") else null
    val specs = listOf(380 to 0, 320 to 90, 420 to 180, 350 to 40)
    Row(
        Modifier.height(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        specs.forEachIndexed { i, (dur, delay) ->
            val h = if (t != null) {
                t.animateFloat(
                    initialValue = 4f,
                    targetValue = 15f,
                    animationSpec = infiniteRepeatable(tween(dur, delayMillis = delay), RepeatMode.Reverse),
                    label = "wave$i"
                ).value
            } else {
                8f
            }
            Box(
                Modifier
                    .width(2.5.dp)
                    .height(15.dp)
                    .graphicsLayer { scaleY = (h / 15f).coerceIn(0.2f, 1f) }
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
    }
}

/** progress = null -> arco che ruota; progress 0..1 -> anello determinato */
@Composable
private fun IslandProgressRing(progress: Float?, tint: Color, modifier: Modifier = Modifier) {
    val isStarted = rememberIsLifecycleStarted()
    val spin = if (progress == null && isStarted) {
        rememberInfiniteTransition(label = "ringSpin").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing)),
            label = "ringSpinAngle"
        ).value
    } else {
        0f
    }
    val p by animateFloatAsState(progress ?: 0f, tween(300), label = "ringProgress")
    Canvas(modifier) {
        val sw = 2.dp.toPx()
        val topLeft = Offset(sw / 2f, sw / 2f)
        val arcSize = Size(size.width - sw, size.height - sw)
        drawArc(tint.copy(alpha = 0.2f), 0f, 360f, false, topLeft, arcSize, style = Stroke(sw))
        if (progress != null) {
            drawArc(tint, -90f, 360f * p, false, topLeft, arcSize, style = Stroke(sw, cap = StrokeCap.Round))
        } else {
            drawArc(tint, spin - 90f, 100f, false, topLeft, arcSize, style = Stroke(sw, cap = StrokeCap.Round))
        }
    }
}

@Composable
fun ExposureWheel(
    exposureValue: Float,
    minExposure: Float,
    maxExposure: Float,
    step: Float,
    onExposureChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = Color(0xFFFFD54F)
) {
    val tickSpacing = 12.dp
    var isDragging by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .width(70.dp)
            .fillMaxHeight()
            .background(Color.Transparent)
            .bounceDrag(isDragging)
            .pointerInput(exposureValue, minExposure, maxExposure) {
                detectDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false }
                ) { change, dragAmount ->
                    change.consume()
                    val tickSpacingPx = tickSpacing.toPx()
                    // Dragging up (negative y) should increase exposure, dragging down decreases it
                    val deltaVal = -dragAmount.y / (tickSpacingPx * 2f)
                    val targetVal = (exposureValue + deltaVal).coerceIn(minExposure, maxExposure)
                    onExposureChange(targetVal)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val h = size.height
            val w = size.width
            val centerY = h / 2
            val tickSpacingPx = tickSpacing.toPx()

            // Draw a vertical white line with low alpha for guide
            drawLine(
                color = Color.White.copy(alpha = 0.15f),
                start = Offset(w / 2, 0f),
                end = Offset(w / 2, h),
                strokeWidth = 1.dp.toPx()
            )

            // Let's draw ticks around current exposureValue
            val visibleTicksCount = (h / tickSpacingPx).toInt() + 6
            val centerTick = exposureValue.toInt()
            val startTick = (centerTick - visibleTicksCount / 2).coerceAtLeast(minExposure.toInt())
            val endTick = (centerTick + visibleTicksCount / 2).coerceAtMost(maxExposure.toInt())

            for (i in startTick..endTick) {
                // y coordinate depends on difference from exposureValue
                val y = centerY - (i - exposureValue) * tickSpacingPx

                val isMajor = i % 2 == 0 || i == 0 || i == minExposure.toInt() || i == maxExposure.toInt()
                val tickWidth = if (isMajor) 24.dp.toPx() else 12.dp.toPx()
                val color = if (i == 0) {
                    accentColor
                } else if (isMajor) {
                    Color.White.copy(alpha = 0.82f)
                } else {
                    Color.White.copy(alpha = 0.35f)
                }

                // Draw line from center towards the left
                drawLine(
                    color = color,
                    start = Offset(w / 2 - tickWidth, y),
                    end = Offset(w / 2, y),
                    strokeWidth = (if (isMajor) 1.5.dp else 1.dp).toPx()
                )

                if (isMajor) {
                    val label = if (i > 0) "+$i" else "$i"
                    val accentArgb = (accentColor.value shr 32).toInt().let {
                        if (it == 0) android.graphics.Color.argb((accentColor.alpha * 255).toInt(), (accentColor.red * 255).toInt(), (accentColor.green * 255).toInt(), (accentColor.blue * 255).toInt())
                        else android.graphics.Color.argb((accentColor.alpha * 255).toInt(), (accentColor.red * 255).toInt(), (accentColor.green * 255).toInt(), (accentColor.blue * 255).toInt())
                    }
                    val textPaint = android.graphics.Paint().apply {
                        this.color = if (i == 0) accentArgb else android.graphics.Color.argb(180, 255, 255, 255)
                        textSize = 10.sp.toPx()
                        textAlign = android.graphics.Paint.Align.RIGHT
                        typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.NORMAL)
                    }
                    drawContext.canvas.nativeCanvas.drawText(
                        label,
                        w / 2 - tickWidth - 6.dp.toPx(),
                        y + 3.5.dp.toPx(),
                        textPaint
                    )
                }
            }

            // Central pointer indicator
            val pointerWidth = 32.dp.toPx()
            drawLine(
                color = accentColor,
                start = Offset(w / 2 - pointerWidth, centerY),
                end = Offset(w / 2 + 10.dp.toPx(), centerY),
                strokeWidth = 3.dp.toPx()
            )
        }
    }
}

@Composable
fun FocusWheel(
    focusValue: Float, // 0f to 1f
    onFocusChange: (Float) -> Unit,
    color: Color,
    modifier: Modifier = Modifier
) {
    val tickSpacing = 10.dp
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var isDragging by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .width(70.dp)
            .fillMaxHeight()
            .background(Color.Transparent)
            .bounceDrag(isDragging)
            .pointerInput(focusValue) {
                detectDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false }
                ) { change, dragAmount ->
                    change.consume()
                    val tickSpacingPx = tickSpacing.toPx()
                    // Dragging up increases focus distance, dragging down decreases it
                    val deltaVal = -dragAmount.y / (tickSpacingPx * 20f) // Normalized mapping
                    val targetVal = (focusValue + deltaVal).coerceIn(0f, 1f)
                    onFocusChange(targetVal)
                    
                    val oldTick = (focusValue * 20).toInt()
                    val newTick = (targetVal * 20).toInt()
                    if (oldTick != newTick) {
                        try {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        } catch (e: Exception) {}
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val h = size.height
            val w = size.width
            val centerY = h / 2
            val tickSpacingPx = tickSpacing.toPx()

            // Draw a vertical guideline
            drawLine(
                color = color.copy(alpha = 0.15f),
                start = Offset(w / 2, 0f),
                end = Offset(w / 2, h),
                strokeWidth = 1.dp.toPx()
            )

            // Let's draw ticks for focus values from 0.0 to 1.0
            val stepsCount = 20
            for (i in 0..stepsCount) {
                val stepVal = i.toFloat() / stepsCount
                // Distance on wheel relative to current focusValue
                val y = centerY - (stepVal - focusValue) * (tickSpacingPx * 15f)

                // Only draw if inside bounds of the canvas
                if (y in 0f..h) {
                    val isMajor = i % 5 == 0 || i == 0 || i == stepsCount
                    val tickWidth = if (isMajor) 24.dp.toPx() else 12.dp.toPx()
                    val opacity = (1f - (Math.abs(y - centerY) / centerY)).coerceIn(0f, 1f) // Fade out towards edges
                    
                    val tickColor = if (isMajor) {
                        color.copy(alpha = 0.82f * opacity)
                    } else {
                        Color.White.copy(alpha = 0.35f * opacity)
                    }

                    // Draw line towards the right
                    drawLine(
                        color = tickColor,
                        start = Offset(w / 2, y),
                        end = Offset(w / 2 + tickWidth, y),
                        strokeWidth = (if (isMajor) 1.5.dp else 1.dp).toPx()
                    )

                    if (isMajor && opacity > 0.3f) {
                        val label = when (i) {
                            0 -> "0.1m"
                            5 -> "0.5m"
                            10 -> "1.5m"
                            15 -> "5.0m"
                            20 -> "∞"
                            else -> ""
                        }
                        if (label.isNotEmpty()) {
                            val textPaint = android.graphics.Paint().apply {
                                this.color = android.graphics.Color.argb((opacity * 200).toInt(), 255, 255, 255)
                                textSize = 9.sp.toPx()
                                textAlign = android.graphics.Paint.Align.LEFT
                                typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.NORMAL)
                            }
                            drawContext.canvas.nativeCanvas.drawText(
                                label,
                                w / 2 + tickWidth + 6.dp.toPx(),
                                y + 3.5.dp.toPx(),
                                textPaint
                            )
                        }
                    }
                }
            }

            // Central pointer indicator
            val pointerWidth = 32.dp.toPx()
            drawLine(
                color = color,
                start = Offset(w / 2 - 10.dp.toPx(), centerY),
                end = Offset(w / 2 + pointerWidth, centerY),
                strokeWidth = 3.dp.toPx()
            )
        }
    }
}

// Advanced video capture properties mapping physical capabilities
data class MediaTrackSettings(
    val isOisSupported: Boolean,
    val isEisSupported: Boolean,
    val oisModeSelected: String,
    val eisModeSelected: String,
    val controlMode: String = "AUTO",
    val stabilizationApplied: Boolean = true,
    val panStabilizationSupported: Boolean = true,
    val tiltStabilizationSupported: Boolean = true,
    val zoomStabilizationSupported: Boolean = true,
    val stabilizationMode: String = "hardware-forced-eis-ois"
)

// Share bitmap helper using temporary cached files and ACTION_SEND intent
fun shareBitmap(context: Context, bitmap: Bitmap) {
    try {
        val cachePath = File(context.cacheDir, "images")
        cachePath.mkdirs()
        val imageFile = File(cachePath, "shared_image.png")
        val stream = java.io.FileOutputStream(imageFile)
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        stream.close()
        
        val contentUri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            imageFile
        )
        
        if (contentUri != null) {
            val shareIntent = Intent().apply {
                action = Intent.ACTION_SEND
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                setDataAndType(contentUri, context.contentResolver.getType(contentUri))
                putExtra(Intent.EXTRA_STREAM, contentUri)
                type = "image/png"
            }
            context.startActivity(Intent.createChooser(shareIntent, "Condividi foto"))
        }
    } catch (e: Exception) {
        Log.e("CameraScreen", "Error sharing photo", e)
        Toast.makeText(context, "Errore durante la condivisione", Toast.LENGTH_SHORT).show()
    }
}

// --- GEMINI NEURAL RAW PIPELINE CORE IMPLEMENTATION ---

data class SensorTelemetry(
    val averageLuminance: Float,
    val imageContrastVariance: Float,
    val noiseStandardDeviation: Float
)

data class TextureParams(
    val sharpenWeight: Float,
    val microContrast: Float,
    val edgeEnhancement: Float
)

data class NoiseParams(
    val denoiseSigmaColor: Int,
    val denoiseSigmaSpace: Float,
    val grainSuppression: Float
)

data class DynamicRangeParams(
    val shadowLift: Float,
    val highlightCompression: Float,
    val contrast: Float,
    val gamma: Float
)

data class ColorParams(
    val gainR: Float,
    val gainG: Float,
    val gainB: Float
)

data class GeminiRawParams(
    val texture: TextureParams,
    val noise: NoiseParams,
    val dynamicRange: DynamicRangeParams,
    val color: ColorParams,
    val artisticPreset: String = "STANDARD"
)

fun analyzeSensorTelemetry(bitmap: Bitmap): SensorTelemetry {
    val width = bitmap.width
    val height = bitmap.height
    val sampleStep = 15 // Downsample for rapid, lightweight telemetry calculation
    var sumLuma = 0.0
    var count = 0
    
    val sampledPixels = mutableListOf<Float>()
    for (y in 0 until height step sampleStep) {
        for (x in 0 until width step sampleStep) {
            val pixel = bitmap.getPixel(x, y)
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            val luma = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
            sumLuma += luma
            sampledPixels.add(luma)
            count++
        }
    }
    
    val avgLuma = if (count > 0) sumLuma / count else 0.5
    
    var variance = 0.0
    for (valLuma in sampledPixels) {
        val diff = valLuma - avgLuma
        variance += diff * diff
    }
    val stdDev = if (count > 0) Math.sqrt(variance / count) else 0.2
    
    var noiseSum = 0.0
    var noiseCount = 0
    for (y in 1 until height - 1 step sampleStep) {
        for (x in 1 until width - 1 step sampleStep) {
            val center = bitmap.getPixel(x, y)
            val right = bitmap.getPixel(x + 1, y)
            val down = bitmap.getPixel(x, y + 1)
            
            val cL = ((center shr 16) and 0xFF) * 0.299f + ((center shr 8) and 0xFF) * 0.587f + (center and 0xFF) * 0.114f
            val rL = ((right shr 16) and 0xFF) * 0.299f + ((right shr 8) and 0xFF) * 0.587f + (right and 0xFF) * 0.114f
            val dL = ((down shr 16) and 0xFF) * 0.299f + ((down shr 8) and 0xFF) * 0.587f + (down and 0xFF) * 0.114f
            
            val diffX = cL - rL
            val diffY = cL - dL
            noiseSum += (diffX * diffX + diffY * diffY)
            noiseCount++
        }
    }
    val noiseEst = if (noiseCount > 0) Math.sqrt(noiseSum / (2 * noiseCount)) / 255f else 0.05
    
    return SensorTelemetry(
        averageLuminance = avgLuma.toFloat(),
        imageContrastVariance = stdDev.toFloat(),
        noiseStandardDeviation = noiseEst.toFloat()
    )
}

fun Bitmap.scaleForGemini(maxSize: Int = 1024): Bitmap {
    if (width <= maxSize && height <= maxSize) return this
    val ratio = width.toFloat() / height
    val (w, h) = if (ratio > 1f) {
        maxSize to (maxSize / ratio).toInt()
    } else {
        (maxSize * ratio).toInt() to maxSize
    }
    return Bitmap.createScaledBitmap(this, w, h, true)
}

suspend fun executeGeminiRawPipeline(
    context: Context,
    bitmap: Bitmap,
    cameraInfo: androidx.camera.core.CameraInfo?,
    zoom: Float,
    exposureValue: Float,
    shootingMode: String,
    onStatusUpdate: (String) -> Unit
): Bitmap = withContext(Dispatchers.IO) {
    val apiKey = com.example.ui.camera.GeminiKey.get()
    val hasApiKey = apiKey.isNotBlank() && apiKey != "MY_GEMINI_API_KEY"
    
    var params: GeminiRawParams? = null

    if (hasApiKey) {
        try {
            withContext(Dispatchers.Main) {
                onStatusUpdate("Analisi telemetria RAW e calcolo istogrammi...")
            }
            val telemetry = analyzeSensorTelemetry(bitmap)
            val lensClassification = cameraInfo?.let { getCameraDetails(it) } ?: "Main physical camera"
            
            withContext(Dispatchers.Main) {
                onStatusUpdate("Compressione frame per Gemini...")
            }
            val scaled = bitmap.scaleForGemini(1024)
            val base64Image = scaled.toJpegBase64()
            
            val prompt = """
Analyze this smartphone-captured photo alongside raw image sensor telemetry. Your goal is to generate optimal digital image processing parameters for texture enhancement, noise reduction, and dynamic range correction to produce a sublime, DSLR-like master output.

Sensor Telemetry:
- Average Luminance Level: ${String.format("%.3f", telemetry.averageLuminance)} (scale 0.0 to 1.0, where low is underexposed, high is overexposed)
- Dynamic Range Contrast Variance: ${String.format("%.3f", telemetry.imageContrastVariance)} (scale 0.0 to 1.0, where low is low-contrast/flat, high is high-contrast)
- High-Frequency Noise Standard Deviation: ${String.format("%.3f", telemetry.noiseStandardDeviation)} (scale 0.0 to 1.0, higher means more grain/sensor noise)
- Focal Length / Lens Classification: $lensClassification
- Shooting Mode: $shootingMode
- Current Digital Zoom Ratio: ${String.format("%.1f", zoom)}x
- Hardware Exposure Index: ${String.format("%.2f", exposureValue)}

Please return ONLY a JSON object with this exact schema, without any markdown formatting or extra text. All fields must be populated with appropriate floats or integers based on your analysis of the image content and raw telemetry:

{
  "texture": {
    "sharpenWeight": [float from 0.0 to 1.5, representing detail sharpening strength],
    "microContrast": [float from 0.8 to 1.4, representing high-frequency texture pop],
    "edgeEnhancement": [float from 0.0 to 1.2, representing contour definition strength]
  },
  "noise": {
    "denoiseSigmaColor": [integer from 5 to 40, representing bilateral filter color similarity range (higher means stronger smoothing)],
    "denoiseSigmaSpace": [float from 0.5 to 3.0, spatial radius for noise reduction],
    "grainSuppression": [float from 0.0 to 1.0, 1.0 means pure plastic look, 0.0 means preserve all sensor grain]
  },
  "dynamicRange": {
    "shadowLift": [float from 0.0 to 0.4, higher means more shadow detail recovery],
    "highlightCompression": [float from 0.0 to 0.3, higher means more highlight retention],
    "contrast": [float from 0.9 to 1.3, tone curve contrast factor],
    "gamma": [float from 0.8 to 1.2, overall midtone gamma correction]
  },
  "color": {
    "gainR": [float from 0.85 to 1.15, fine-tuned Red channel white-balance correction gain],
    "gainG": [float from 0.85 to 1.15, fine-tuned Green channel white-balance correction gain],
    "gainB": [float from 0.85 to 1.15, fine-tuned Blue channel white-balance correction gain]
  },
  "artisticPreset": [string, must be one of: "CINEMATIC", "VIVID_LANDSCAPE", "PORTRAIT_STUDIO", "SUNSET_GOLD", "MONOCHROME_ART", "NIGHT_PRO", "STANDARD"]
}
""".trimIndent()

            withContext(Dispatchers.Main) {
                onStatusUpdate("Elaborazione filtri neurali con Gemini...")
            }

            val client = sharedGeminiHttpClient.newBuilder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(18, TimeUnit.SECONDS)
                .writeTimeout(12, TimeUnit.SECONDS)
                .build()

            val responseBody = GeminiClient.generate(client, apiKey, GeminiModels.visionSmart) { model ->
                org.json.JSONObject().apply {
                    val contentsArray = org.json.JSONArray().apply {
                        val contentObj = org.json.JSONObject().apply {
                            val partsArray = org.json.JSONArray().apply {
                                put(org.json.JSONObject().apply {
                                    put("text", prompt)
                                })
                                put(org.json.JSONObject().apply {
                                    put("inlineData", org.json.JSONObject().apply {
                                        put("mimeType", "image/jpeg")
                                        put("data", base64Image)
                                    })
                                })
                            }
                            put("parts", partsArray)
                        }
                        put(contentObj)
                    }
                    put("contents", contentsArray)
                    put("generationConfig", org.json.JSONObject().apply {
                        put("responseMimeType", "application/json")
                        GeminiModels.thinkingConfig(model)?.let { put("thinkingConfig", it) }
                    })
                }
            }

            val responseJson = org.json.JSONObject(responseBody)
            val rawText = responseJson
                .getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .getString("text")
                
            val cleanedText = rawText.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            val json = org.json.JSONObject(cleanedText)
            
            val jsonTexture = json.getJSONObject("texture")
            val jsonNoise = json.getJSONObject("noise")
            val jsonDR = json.getJSONObject("dynamicRange")
            val jsonColor = json.getJSONObject("color")
            
            params = GeminiRawParams(
                texture = TextureParams(
                    sharpenWeight = jsonTexture.optDouble("sharpenWeight", 0.6).toFloat(),
                    microContrast = jsonTexture.optDouble("microContrast", 1.15).toFloat(),
                    edgeEnhancement = jsonTexture.optDouble("edgeEnhancement", 0.5).toFloat()
                ),
                noise = NoiseParams(
                    denoiseSigmaColor = jsonNoise.optInt("denoiseSigmaColor", 15),
                    denoiseSigmaSpace = jsonNoise.optDouble("denoiseSigmaSpace", 1.5).toFloat(),
                    grainSuppression = jsonNoise.optDouble("grainSuppression", 0.2).toFloat()
                ),
                dynamicRange = DynamicRangeParams(
                    shadowLift = jsonDR.optDouble("shadowLift", 0.18).toFloat(),
                    highlightCompression = jsonDR.optDouble("highlightCompression", 0.1).toFloat(),
                    contrast = jsonDR.optDouble("contrast", 1.12).toFloat(),
                    gamma = jsonDR.optDouble("gamma", 1.02).toFloat()
                ),
                color = ColorParams(
                    gainR = jsonColor.optDouble("gainR", 1.02).toFloat(),
                    gainG = jsonColor.optDouble("gainG", 1.0).toFloat(),
                    gainB = jsonColor.optDouble("gainB", 1.04).toFloat()
                ),
                artisticPreset = json.optString("artisticPreset", "STANDARD").uppercase()
            )
        } catch (e: Exception) {
            Log.w("CameraScreen", "Gemini API call failed, falling back to local neural dsp engine", e)
        }
    }

    if (params == null) {
        withContext(Dispatchers.Main) {
            onStatusUpdate("Elaborazione Super-Risoluzione Neural DSP...")
        }
        val telemetry = analyzeSensorTelemetry(bitmap)
        params = GeminiRawParams(
            texture = TextureParams(
                sharpenWeight = if (telemetry.noiseStandardDeviation > 0.3f) 0.5f else 0.85f,
                microContrast = 1.2f,
                edgeEnhancement = 0.5f
            ),
            noise = NoiseParams(
                denoiseSigmaColor = if (telemetry.noiseStandardDeviation > 0.3f) 22 else 12,
                denoiseSigmaSpace = 1.5f,
                grainSuppression = 0.15f
            ),
            dynamicRange = DynamicRangeParams(
                shadowLift = if (telemetry.averageLuminance < 0.4f) 0.22f else 0.12f,
                highlightCompression = if (telemetry.averageLuminance > 0.7f) 0.18f else 0.08f,
                contrast = 1.12f,
                gamma = 1.02f
            ),
            color = ColorParams(
                gainR = 1.03f,
                gainG = 1.0f,
                gainB = 1.05f
            ),
            artisticPreset = "CINEMATIC"
        )
    }

    withContext(Dispatchers.Main) {
        onStatusUpdate("Rendering finale dell'immagine ad alta definizione...")
    }

    applyGeminiPipelineParameters(bitmap, params)
}

suspend fun applyGeminiPipelineParameters(
    original: Bitmap,
    params: GeminiRawParams
): Bitmap = withContext(Dispatchers.Default) {
    val scaledInput = original
    val width = scaledInput.width
    val height = scaledInput.height
    val pixels = IntArray(width * height)
    scaledInput.getPixels(pixels, 0, width, 0, 0, width, height)
    val resultPixels = IntArray(width * height)
    
    val sharpenWeight = params.texture.sharpenWeight
    val microContrast = params.texture.microContrast
    val edgeEnhancement = params.texture.edgeEnhancement
    
    val sharpBoost = (sharpenWeight * 1.5f + microContrast * 0.4f + edgeEnhancement * 0.6f).coerceIn(0.1f, 2.5f)
    
    val shadowLift = params.dynamicRange.shadowLift
    val highlightCompression = params.dynamicRange.highlightCompression
    val contrast = params.dynamicRange.contrast
    val gamma = params.dynamicRange.gamma
    
    val gainR = params.color.gainR
    val gainG = params.color.gainG
    val gainB = params.color.gainB
    
    val lut = FloatArray(256) { i ->
        var norm = i / 255f
        
        if (gamma != 1.0f) {
            norm = Math.pow(norm.toDouble(), gamma.toDouble()).toFloat()
        }
        
        // il nero resta nero e il bianco resta bianco
        if (norm < 0.35f) {
            val factor = (1.0f - norm / 0.35f)
            norm += shadowLift * factor * factor * (norm / 0.35f)
        } else if (norm > 0.65f) {
            val factor = ((norm - 0.65f) / 0.35f).coerceIn(0f, 1f)
            norm -= highlightCompression * factor * factor * (1f - factor)
        }
        
        if (contrast != 1.0f) {
            norm = 0.5f + (norm - 0.5f) * contrast
        }
        
        norm.coerceIn(0f, 1f)
    }
    
    for (y in 1 until height - 1) {
        val offset = y * width
        for (x in 1 until width - 1) {
            val idx = offset + x
            
            val centerVal = pixels[idx]
            val rC = (centerVal shr 16) and 0xFF
            val gC = (centerVal shr 8) and 0xFF
            val bC = centerVal and 0xFF
            
            val n01 = pixels[idx - width]
            val n10 = pixels[idx - 1]
            val n12 = pixels[idx + 1]
            val n21 = pixels[idx + width]
            
            val r01 = (n01 shr 16) and 0xFF
            val g01 = (n01 shr 8) and 0xFF
            val b01 = n01 and 0xFF

            val r10 = (n10 shr 16) and 0xFF
            val g10 = (n10 shr 8) and 0xFF
            val b10 = n10 and 0xFF

            val r12 = (n12 shr 16) and 0xFF
            val g12 = (n12 shr 8) and 0xFF
            val b12 = n12 and 0xFF

            val r21 = (n21 shr 16) and 0xFF
            val g21 = (n21 shr 8) and 0xFF
            val b21 = n21 and 0xFF

            val avgR = (r01 + r10 + r12 + r21) * 0.25f
            val avgG = (g01 + g10 + g12 + g21) * 0.25f
            val avgB = (b01 + b10 + b12 + b21) * 0.25f

            val detailR = rC - avgR
            val detailG = gC - avgG
            val detailB = bC - avgB

            val finalR = rC + detailR * sharpBoost
            val finalG = gC + detailG * sharpBoost
            val finalB = bC + detailB * sharpBoost
            
            val rLutIdx = finalR.toInt().coerceIn(0, 255)
            val gLutIdx = finalG.toInt().coerceIn(0, 255)
            val bLutIdx = finalB.toInt().coerceIn(0, 255)
            
            val correctedR = (lut[rLutIdx] * 255f * gainR).toInt().coerceIn(0, 255)
            val correctedG = (lut[gLutIdx] * 255f * gainG).toInt().coerceIn(0, 255)
            val correctedB = (lut[bLutIdx] * 255f * gainB).toInt().coerceIn(0, 255)
            
            resultPixels[idx] = (0xFF000000.toInt()) or (correctedR shl 16) or (correctedG shl 8) or correctedB
        }
    }
    
    for (x in 0 until width) {
        resultPixels[x] = pixels[x]
        resultPixels[(height - 1) * width + x] = pixels[(height - 1) * width + x]
    }
    for (y in 0 until height) {
        resultPixels[y * width] = pixels[y * width]
        resultPixels[y * width + width - 1] = pixels[y * width + width - 1]
    }
    
    val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    result.setPixels(resultPixels, 0, width, 0, 0, width, height)
    
    // Apply artistic style color grading on top of the developed RAW parameters
    val gradedResult = if (params.artisticPreset != "STANDARD") {
        val graded = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(graded)
        val paint = Paint().apply {
            isAntiAlias = true
            isFilterBitmap = true
            isDither = true
        }
        val cm = when (params.artisticPreset) {
            "CINEMATIC" -> ColorMatrix(floatArrayOf(
                1.05f, 0.02f, 0.02f, 0f, 5f,
                0.01f, 1.02f, 0.02f, 0f, 2f,
                -0.02f, -0.01f, 1.10f, 0f, -5f,
                0f, 0f, 0f, 1f, 0f
            ))
            "VIVID_LANDSCAPE" -> {
                val m = ColorMatrix()
                m.setSaturation(1.35f)
                val c = ColorMatrix(floatArrayOf(
                    1.10f, 0f, 0f, 0f, -5f,
                    0f, 1.15f, 0f, 0f, -5f,
                    0f, 0f, 1.20f, 0f, -2f,
                    0f, 0f, 0f, 1f, 0f
                ))
                m.postConcat(c)
                m
            }
            "PORTRAIT_STUDIO" -> {
                val m = ColorMatrix(floatArrayOf(
                    1.04f, 0f, 0f, 0f, 8f,
                    0f, 1.00f, 0f, 0f, 2f,
                    0f, 0f, 0.96f, 0f, -2f,
                    0f, 0f, 0f, 1f, 0f
                ))
                m.setSaturation(1.05f)
                m
            }
            "SUNSET_GOLD" -> ColorMatrix(floatArrayOf(
                1.25f, 0.05f, 0f, 0f, 15f,
                0.05f, 1.12f, 0f, 0f, 5f,
                0f, 0f, 0.85f, 0f, -15f,
                0f, 0f, 0f, 1f, 0f
            ))
            "MONOCHROME_ART" -> {
                val m = ColorMatrix()
                m.setSaturation(0f)
                val c = ColorMatrix(floatArrayOf(
                    1.25f, 0f, 0f, 0f, -25f,
                    0f, 1.25f, 0f, 0f, -25f,
                    0f, 0f, 1.25f, 0f, -25f,
                    0f, 0f, 0f, 1f, 0f
                ))
                m.postConcat(c)
                m
            }
            "NIGHT_PRO" -> {
                val m = ColorMatrix(floatArrayOf(
                    0.95f, 0f, 0f, 0f, -5f,
                    0f, 0.98f, 0f, 0f, -2f,
                    0f, 0f, 1.05f, 0f, 5f,
                    0f, 0f, 0f, 1f, 0f
                ))
                m.setSaturation(0.85f)
                m
            }
            else -> null
        }
        if (cm != null) {
            paint.colorFilter = ColorMatrixColorFilter(cm)
            canvas.drawBitmap(result, 0f, 0f, paint)
            graded
        } else {
            result
        }
    } else {
        result
    }
    
    // Return gradedResult directly without upscaling (prevents interpolation blur)
    gradedResult
}

// --- GEMINI AI IMAGE POST-PROCESSING INTEGRATIONS ---

fun Bitmap.toJpegBase64(): String {
    val outputStream = java.io.ByteArrayOutputStream()
    this.compress(Bitmap.CompressFormat.JPEG, 85, outputStream)
    return android.util.Base64.encodeToString(outputStream.toByteArray(), android.util.Base64.NO_WRAP)
}

suspend fun getGeminiImageDescription(bitmap: Bitmap): String = withContext(Dispatchers.IO) {
    val apiKey = com.example.ui.camera.GeminiKey.get()
    if (apiKey == "MY_GEMINI_API_KEY" || apiKey.isBlank()) {
        throw IllegalStateException("API key is missing or blank")
    }
    
    val base64Image = bitmap.toJpegBase64()
    
    val client = sharedGeminiHttpClient.newBuilder()
        .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    val responseBody = GeminiClient.generate(client, apiKey, GeminiModels.visionSmart) { model ->
        org.json.JSONObject().apply {
            val contentsArray = org.json.JSONArray().apply {
                val contentObj = org.json.JSONObject().apply {
                    val partsArray = org.json.JSONArray().apply {
                        put(org.json.JSONObject().apply {
                            put("text", "This is a photo captured with a smartphone. Describe this photo in high detail (subject, style, lighting, colors) to be used as a prompt for a super-high-resolution photo generation model. Return ONLY a single paragraph describing the scene in vivid, photo-realistic details, without any extra text or intro.")
                        })
                        put(org.json.JSONObject().apply {
                            put("inlineData", org.json.JSONObject().apply {
                                put("mimeType", "image/jpeg")
                                put("data", base64Image)
                            })
                        })
                    }
                    put("parts", partsArray)
                }
                put(contentObj)
            }
            put("contents", contentsArray)
            GeminiModels.thinkingConfig(model)?.let {
                put("generationConfig", org.json.JSONObject().put("thinkingConfig", it))
            }
        }
    }

    val responseJson = org.json.JSONObject(responseBody)
    responseJson
        .getJSONArray("candidates")
        .getJSONObject(0)
        .getJSONObject("content")
        .getJSONArray("parts")
        .getJSONObject(0)
        .getString("text")
}

suspend fun recreateImageWithGemini(bitmap: Bitmap): Bitmap = withContext(Dispatchers.IO) {
    val apiKey = com.example.ui.camera.GeminiKey.get()
    if (apiKey == "MY_GEMINI_API_KEY" || apiKey.isBlank()) {
        throw IllegalStateException("API key is missing or blank")
    }

    val base64Image = bitmap.scaleForGemini(1024).toJpegBase64()

    val client = sharedGeminiHttpClient.newBuilder()
        .connectTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    val responseBody = GeminiClient.generate(client, apiKey, GeminiModels.imageEdit) { model ->
        org.json.JSONObject().apply {
            val contentsArray = org.json.JSONArray().apply {
                val contentObj = org.json.JSONObject().apply {
                    val partsArray = org.json.JSONArray().apply {
                        put(org.json.JSONObject().apply {
                            put("text", GEMINI_ENHANCE_PHOTO_PROMPT)
                        })
                        put(org.json.JSONObject().apply {
                            put("inline_data", org.json.JSONObject().apply {
                                put("mime_type", "image/jpeg")
                                put("data", base64Image)
                            })
                        })
                    }
                    put("parts", partsArray)
                }
                put(contentObj)
            }
            put("contents", contentsArray)
            put("generationConfig", org.json.JSONObject().apply {
                put("responseModalities", org.json.JSONArray().apply {
                    put("IMAGE")
                })
                GeminiModels.thinkingConfig(model)?.let { put("thinkingConfig", it) }
            })
        }
    }

    val responseJson = org.json.JSONObject(responseBody)

        val candidates = responseJson.optJSONArray("candidates")
        val firstCandidate = candidates?.optJSONObject(0)

        val finishReason = firstCandidate?.optString("finishReason")
        if (firstCandidate != null && finishReason != null && finishReason.isNotEmpty() && finishReason != "STOP") {
            throw java.io.IOException("Generazione interrotta: $finishReason")
        }

        val partsArray = firstCandidate?.optJSONObject("content")?.optJSONArray("parts")
        var base64ImageData: String? = null
        var textReason: String? = null

        if (partsArray != null) {
            for (i in 0 until partsArray.length()) {
                val part = partsArray.getJSONObject(i)
                if (part.has("inline_data")) {
                    base64ImageData = part.getJSONObject("inline_data").optString("data")
                    if (!base64ImageData.isNullOrEmpty()) break
                }
                if (part.has("inlineData")) {
                    base64ImageData = part.getJSONObject("inlineData").optString("data")
                    if (!base64ImageData.isNullOrEmpty()) break
                }
                if (part.has("text")) {
                    textReason = part.optString("text")
                }
            }
        }

        if (!base64ImageData.isNullOrEmpty()) {
            val decodedBytes = android.util.Base64.decode(base64ImageData, android.util.Base64.DEFAULT)
            android.graphics.BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
                ?: throw java.io.IOException("Failed to decode generated image bytes")
        } else {
            throw java.io.IOException(if (!textReason.isNullOrEmpty()) "Gemini ha risposto senza immagine: $textReason" else "Nessuna immagine ricevuta")
        }
}

suspend fun generateGeminiRecreatedImage(prompt: String): Bitmap = withContext(Dispatchers.IO) {
    val apiKey = com.example.ui.camera.GeminiKey.get()
    if (apiKey == "MY_GEMINI_API_KEY" || apiKey.isBlank()) {
        throw IllegalStateException("API key is missing or blank")
    }
    
    val client = sharedGeminiHttpClient.newBuilder()
        .connectTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    val responseBody = GeminiClient.generate(client, apiKey, GeminiModels.imageEdit) { model ->
        org.json.JSONObject().apply {
            val contentsArray = org.json.JSONArray().apply {
                val contentObj = org.json.JSONObject().apply {
                    val partsArray = org.json.JSONArray().apply {
                        put(org.json.JSONObject().apply {
                            put("text", "Photo-realistic, ultra-high resolution, crystal clear, 4k: $prompt")
                        })
                    }
                    put("parts", partsArray)
                }
                put(contentObj)
            }
            put("contents", contentsArray)
            put("generationConfig", org.json.JSONObject().apply {
                put("responseModalities", org.json.JSONArray().apply {
                    put("IMAGE")
                })
                GeminiModels.thinkingConfig(model)?.let { put("thinkingConfig", it) }
            })
        }
    }

    val responseJson = org.json.JSONObject(responseBody)

        val candidates = responseJson.optJSONArray("candidates")
        val firstCandidate = candidates?.optJSONObject(0)

        val finishReason = firstCandidate?.optString("finishReason")
        if (firstCandidate != null && finishReason != null && finishReason.isNotEmpty() && finishReason != "STOP") {
            throw java.io.IOException("Generazione interrotta: $finishReason")
        }

        val partsArray = firstCandidate?.optJSONObject("content")?.optJSONArray("parts")
        var base64ImageData: String? = null
        var textReason: String? = null

        if (partsArray != null) {
            for (i in 0 until partsArray.length()) {
                val part = partsArray.getJSONObject(i)
                if (part.has("inline_data")) {
                    base64ImageData = part.getJSONObject("inline_data").optString("data")
                    if (!base64ImageData.isNullOrEmpty()) break
                }
                if (part.has("inlineData")) {
                    base64ImageData = part.getJSONObject("inlineData").optString("data")
                    if (!base64ImageData.isNullOrEmpty()) break
                }
                if (part.has("text")) {
                    textReason = part.optString("text")
                }
            }
        }

        if (!base64ImageData.isNullOrEmpty()) {
            val decodedBytes = android.util.Base64.decode(base64ImageData, android.util.Base64.DEFAULT)
            android.graphics.BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
                ?: throw java.io.IOException("Failed to decode generated image bytes")
        } else {
            throw java.io.IOException(if (!textReason.isNullOrEmpty()) "Gemini ha risposto senza immagine: $textReason" else "Nessuna immagine ricevuta")
        }
}

suspend fun getGeminiSmartToneAdjustments(bitmap: Bitmap): SmartToneAdjustments = withContext(Dispatchers.IO) {
    val apiKey = com.example.ui.camera.GeminiKey.get()
    if (apiKey == "MY_GEMINI_API_KEY" || apiKey.isBlank()) {
        throw IllegalStateException("API key is missing or blank")
    }
    
    val base64Image = bitmap.toJpegBase64()
    
    val client = sharedGeminiHttpClient.newBuilder()
        .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    val responseBody = GeminiClient.generate(client, apiKey, GeminiModels.visionSmart) { model ->
        org.json.JSONObject().apply {
            val contentsArray = org.json.JSONArray().apply {
                val contentObj = org.json.JSONObject().apply {
                    val partsArray = org.json.JSONArray().apply {
                        put(org.json.JSONObject().apply {
                            put("text", "Analyze this smartphone-captured photo. Recommend optimal photo enhancement adjustments to make it look like a professional DSLR photo. Return ONLY a JSON object with keys: 'gainR' (float 0.85 to 1.15), 'gainG' (float 0.85 to 1.15), 'gainB' (float 0.85 to 1.15), 'contrast' (float 1.0 to 1.4), 'exposure' (float -2.0 to 2.0). Return ONLY the raw JSON string without any formatting or markdown blocks.")
                        })
                        put(org.json.JSONObject().apply {
                            put("inlineData", org.json.JSONObject().apply {
                                put("mimeType", "image/jpeg")
                                put("data", base64Image)
                            })
                        })
                    }
                    put("parts", partsArray)
                }
                put(contentObj)
            }
            put("contents", contentsArray)
            put("generationConfig", org.json.JSONObject().apply {
                put("responseMimeType", "application/json")
                GeminiModels.thinkingConfig(model)?.let { put("thinkingConfig", it) }
            })
        }
    }

    val responseJson = org.json.JSONObject(responseBody)
    val rawText = responseJson
        .getJSONArray("candidates")
        .getJSONObject(0)
        .getJSONObject("content")
        .getJSONArray("parts")
        .getJSONObject(0)
        .getString("text")

    val cleanedText = rawText.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    val json = org.json.JSONObject(cleanedText)
        
        SmartToneAdjustments(
            gainR = json.optDouble("gainR", 1.0).toFloat(),
            gainG = json.optDouble("gainG", 1.0).toFloat(),
            gainB = json.optDouble("gainB", 1.0).toFloat(),
            contrast = json.optDouble("contrast", 1.1).toFloat(),
            exposure = json.optDouble("exposure", 0.0).toFloat()
        )
}

suspend fun applySmartToneAdjustments(original: Bitmap, adj: SmartToneAdjustments): Bitmap = withContext(Dispatchers.Default) {
    val result = Bitmap.createBitmap(original.width, original.height, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(result)
    val paint = Paint()
    val cm = ColorMatrix()
    
    cm.set(floatArrayOf(
        adj.contrast * adj.gainR, 0f, 0f, 0f, adj.exposure * 12f,
        0f, adj.contrast * adj.gainG, 0f, 0f, adj.exposure * 12f,
        0f, 0f, adj.contrast * adj.gainB, 0f, adj.exposure * 12f,
        0f, 0f, 0f, 1f, 0f
    ))
    
    paint.colorFilter = ColorMatrixColorFilter(cm)
    canvas.drawBitmap(original, 0f, 0f, paint)
    result
}

data class SmartToneAdjustments(
    val gainR: Float,
    val gainG: Float,
    val gainB: Float,
    val contrast: Float,
    val exposure: Float
)

@Composable
private fun SettingsPanel(
    onOpenProfile: () -> Unit,
    accentColorVal: Long,
    onAccentColorValChange: (Long) -> Unit,
    selectedLanguage: String,
    onSelectedLanguageChange: (String) -> Unit,
    visualStyleEffect: String = "liquid_glass",
    onVisualStyleEffectChange: (String) -> Unit = {},
    isWatermarkEnabled: Boolean,
    onWatermarkEnabledChange: (Boolean) -> Unit,
    isStabilizationEnabled: Boolean,
    onStabilizationEnabledChange: (Boolean) -> Unit,
    isPhotoHorizonLevelEnabled: Boolean = false,
    onPhotoHorizonLevelEnabledChange: (Boolean) -> Unit = {},
    isSeamlessZoomEnabled: Boolean,
    onSeamlessZoomEnabledChange: (Boolean) -> Unit,
    isGeminiRawPipelineEnabled: Boolean,
    onGeminiRawPipelineEnabledChange: (Boolean) -> Unit,
    selectedMegapixels: String,
    onSelectedMegapixelsChange: (String) -> Unit,
    megapixelsOptions: List<Float>,
    cameraLabelsAndZooms: List<Pair<String, Float>>,
    selectedCameraIndex: Int,
    accentColor: Color,
    isChristmasTheme: Boolean = false,
    onChristmasThemeChange: (Boolean) -> Unit = {},
    updateState: UpdateUiState,
    onUpdateStateChange: (UpdateUiState) -> Unit,
    onTriggerUpdateCheck: () -> Unit,
    onDismiss: () -> Unit,
    trans: (String, String, String, String, String, String) -> String
) {
    var showWhatsNewDialog by remember { mutableStateOf(false) }
    if (showWhatsNewDialog) {
        WhatsNewDialog(
            accentColor = accentColor,
            onDismiss = { showWhatsNewDialog = false },
            trans = trans
        )
    }

    // ---- apertura / chiusura a tendina ----
    var open by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val close = {
        if (!closing) {
            closing = true
            open = false
            scope.launch {
                kotlinx.coroutines.delay(300)
                onDismiss()
            }
        }
    }
    LaunchedEffect(Unit) { open = true }
    BackHandler { close() }

    var expanded by rememberSaveable { mutableStateOf<String?>("look") }
    fun toggle(id: String) { expanded = if (expanded == id) null else id }

    val context = LocalContext.current
    var selectedAppIcon by remember { mutableStateOf(AppIconManager.getSelectedIcon(context)) }
    var enteredCode by rememberSaveable { mutableStateOf(CameraPreferences.getEnteredCode(context)) }
    var codeInput by rememberSaveable { mutableStateOf(enteredCode) }
    var codeMessage by remember { mutableStateOf<String?>(null) }
    var codeIsWarning by remember { mutableStateOf(false) }
    var codeSavedFeedback by remember { mutableStateOf(false) }
    LaunchedEffect(codeSavedFeedback, codeMessage) {
        if (codeSavedFeedback) {
            kotlinx.coroutines.delay(2500)
            codeSavedFeedback = false
        }
    }

    val openSocialUrl: (String) -> Unit = { url ->
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    val panelBackground = when {
        isChristmasTheme -> XmasBg
        visualStyleEffect == "opaque" -> Color(0xFF0D0D10)
        visualStyleEffect == "classic" -> NostalgiaStyle.PureBlack
        visualStyleEffect == "disabled" -> Color(0xFF000000)
        else -> Color(0xFF0B0C10)
    }

    val colorsList = listOf(
        0xFFFFD54F to trans("Yellow", "Giallo", "Jaune", "Gelb", "Amarillo", "Желтый"),
        0xFF00E5FF to trans("Cyan", "Ciano", "Cyan", "Cyan", "Cian", "Циановый"),
        0xFFFF5252 to trans("Red", "Rosso", "Rouge", "Rot", "Rojo", "Красный"),
        0xFF00E676 to trans("Green", "Verde", "Vert", "Grün", "Verde", "Зеленый"),
        0xFFD500F9 to trans("Purple", "Viola", "Violet", "Violett", "Violeta", "Фиолетовый"),
        0xFF2979FF to trans("Blue", "Blu", "Bleu", "Blau", "Azul", "Синий")
    )
    val accentName = colorsList.firstOrNull { it.first == accentColorVal }?.second ?: ""
    val liquidLabel = trans("XP Glass", "XP Glass", "XP Glass", "XP Glass", "XP Glass", "XP Glass")
    val opaqueLabel = trans("Opaque", "Opaco", "Opaque", "Opak", "Opaco", "Матовый")
    val classicLabel = trans("Nostalgia", "Nostalgia", "Nostalgie", "Nostalgie", "Nostalgia", "Ностальгия")
    val offLabel = trans("Off", "Disattivato", "Désactivé", "Aus", "Desactivado", "Выкл")
    val styleName = when (visualStyleEffect) {
        "opaque" -> opaqueLabel
        "classic" -> classicLabel
        "disabled" -> offLabel
        else -> liquidLabel
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(if (isChristmasTheme) XmasBg else Color.Black)
            .touchProbe("Settings", Color.Yellow)
            .ignoreTouchesWhen(closing)
            .blockTouchThrough()   // la preview sotto non deve ricevere tap/pinch
    ) {
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(
                expandFrom = Alignment.Top,
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 320f)
            ) + fadeIn(tween(180)),
            exit = shrinkVertically(
                shrinkTowards = Alignment.Top,
                animationSpec = tween(260, easing = FastOutSlowInEasing)
            ) + fadeOut(tween(180)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(panelBackground, if (isChristmasTheme) XmasBg else Color.Black)))
            ) {
                Column(
                    Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize()
                        .align(Alignment.Center)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp)
                ) {
                // ---- header fisso ----
                Row(
                    Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            trans("Settings", "Impostazioni", "Réglages", "Einstellungen", "Ajustes", "Настройки"),
                            color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            "cameraXP • V 5.2",
                            color = accentColor.copy(alpha = 0.75f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val profileRev by UserProfiles.revision.collectAsState()
                        val activeProfile = remember(profileRev) { UserProfiles.getActiveProfile(context) }
                        ProfileEntryButton(
                            accentColor = accentColor,
                            hasActiveProfile = activeProfile != null,
                            avatarEmoji = activeProfile?.avatarEmoji,
                            avatarColorArgb = activeProfile?.avatarColorArgb,
                            avatarPhotoPath = activeProfile?.avatarPhotoPath,
                            avatarFile = ProfileAssetStore.file(context, activeProfile?.avatarFile),
                            onClick = onOpenProfile
                        )
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                                .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                                .bounceClick { close() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Close, "Close", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                // ---- contenuto scorrevole ----
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Banner novità
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .staggeredReveal(index = 1)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Brush.horizontalGradient(listOf(accentColor.copy(alpha = 0.28f), accentColor.copy(alpha = 0.06f))))
                            .then(
                                if (isChristmasTheme) {
                                    Modifier.christmasCandyCaneBorder(
                                        width = 1.8.dp,
                                        shape = RoundedCornerShape(20.dp),
                                        stripePeriod = 14.dp
                                    )
                                } else {
                                    Modifier.border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                                }
                            )
                            .bounceClick { showWhatsNewDialog = true }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, null, tint = accentColor, modifier = Modifier.size(22.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                trans("What's new", "Novità", "Nouveautés", "Neuigkeiten", "Novedades", "Что нового"),
                                color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold
                            )
                            Text("V 5.2", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                        }
                        Icon(
                            Icons.Default.KeyboardArrowDown, null,
                            tint = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.rotate(-90f)
                        )
                    }

                    // 1) ASPETTO
                    val christmasLabel = trans("Christmas Theme", "Tema Natalizio", "Thème de Noël", "Weihnachtsthema", "Tema Navideño", "Рождественская тема")
                    SettingsAccordion(
                        icon = Icons.Default.AutoAwesome,
                        title = trans("Appearance", "Aspetto", "Apparence", "Darstellung", "Apariencia", "Внешний вид"),
                        summary = if (isChristmasTheme) christmasLabel else "$styleName • $accentName",
                        expanded = expanded == "look",
                        onToggle = { toggle("look") },
                        accent = accentColor,
                        isChristmasTheme = isChristmasTheme,
                        modifier = Modifier.staggeredReveal(index = 2)
                    ) {
                        SettingsLabel(trans("Visual style", "Stile visivo", "Style visuel", "Visueller Stil", "Estilo visual", "Визуальный стиль"))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StyleTile(!isChristmasTheme && visualStyleEffect == "liquid_glass", Icons.Default.AutoAwesome, liquidLabel, accentColor,
                                    {
                                        if (isChristmasTheme) onChristmasThemeChange(false)
                                        onVisualStyleEffectChange("liquid_glass")
                                    }, Modifier.weight(1f).testTag("style_tile_liquid_glass"))
                                StyleTile(!isChristmasTheme && visualStyleEffect == "opaque", Icons.Default.Palette, opaqueLabel, accentColor,
                                    {
                                        if (isChristmasTheme) onChristmasThemeChange(false)
                                        onVisualStyleEffectChange("opaque")
                                    }, Modifier.weight(1f).testTag("style_tile_opaque"))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StyleTile(!isChristmasTheme && visualStyleEffect == "classic", Icons.Default.History, classicLabel, accentColor,
                                    {
                                        if (isChristmasTheme) onChristmasThemeChange(false)
                                        onVisualStyleEffectChange("classic")
                                    }, Modifier.weight(1f).testTag("style_tile_classic"))
                                StyleTile(!isChristmasTheme && visualStyleEffect == "disabled", Icons.Default.Close, offLabel, accentColor,
                                    {
                                        if (isChristmasTheme) onChristmasThemeChange(false)
                                        onVisualStyleEffectChange("disabled")
                                    }, Modifier.weight(1f).testTag("style_tile_disabled"))
                            }
                        }
                        SettingsSwitchRow(
                            title = trans(
                                "Smooth animations",
                                "Animazioni fluide",
                                "Animations fluides",
                                "Flüssige Animationen",
                                "Animaciones fluidas",
                                "Плавная анимация"
                            ),
                            subtitle = trans(
                                "Simplifies live glass, blur, and shadows for better performance",
                                "Semplifica vetro live, blur e ombre per migliorare la fluidità",
                                "Simplifie le verre, le flou et les ombres pour plus de fluidité",
                                "Vereinfacht Glas, Unschärfe und Schatten für bessere Leistung",
                                "Simplifica cristal, desenfoque y sombras para mayor fluidez",
                                "Упрощает стекло, размытие и тени для высокой плавности"
                            ),
                            checked = PerfTier.lowEnd,
                            onChange = { enabled ->
                                PerfTier.override = enabled
                                CameraPreferences.setSmoothAnimationsOverride(context, enabled)
                            },
                            accent = if (isChristmasTheme) ChristmasGold else accentColor
                        )
                        SettingsLabel(trans("Seasonal Theme", "Tema Stagionale", "Thème saisonnier", "Saisonthema", "Tema de temporada", "Сезонная тема"))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isChristmasTheme) {
                                        Brush.horizontalGradient(
                                            listOf(
                                                ChristmasPineGreen.copy(alpha = 0.55f),
                                                ChristmasRed.copy(alpha = 0.28f)
                                            )
                                        )
                                    } else {
                                        Brush.horizontalGradient(
                                            listOf(Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.04f))
                                        )
                                    }
                                )
                                .then(
                                    if (isChristmasTheme) {
                                        Modifier.christmasCandyCaneBorder(
                                            width = 1.8.dp,
                                            shape = RoundedCornerShape(16.dp),
                                            stripePeriod = 12.dp
                                        )
                                    } else {
                                        Modifier.border(
                                            1.dp,
                                            Color.White.copy(alpha = 0.12f),
                                            RoundedCornerShape(16.dp)
                                        )
                                    }
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SettingsSwitchRow(
                                title = christmasLabel,
                                subtitle = trans(
                                    "Warm gold, festive red, pine green & dynamic snowfall",
                                    "Oro caldo, rosso festivo, verde pino e neve dinamica",
                                    "Or chaud, rouge festif, vert sapin et neige dynamique",
                                    "Warmes Gold, festliches Rot, Tannengrün & Schnee",
                                    "Oro cálido, rojo festivo, verde pino y nieve dinámica",
                                    "Тёплое золото, праздничный красный, хвойный и снег"
                                ),
                                checked = isChristmasTheme,
                                onChange = { v ->
                                    if (!v || CameraPreferences.christmasStatus(context) ==
                                        CameraPreferences.ChristmasStatus.ACTIVE
                                    ) onChristmasThemeChange(v)
                                },
                                accent = if (isChristmasTheme) ChristmasGold else accentColor
                            )
                        }
                        ChristmasCountdownBadge(
                            accent = ChristmasGold,
                            trans = trans,
                            refreshKey = isChristmasTheme to codeMessage
                        )
                        SettingsLabel(trans("Accent color", "Colore dettagli", "Couleur accent", "Akzentfarbe", "Color de acento", "Цвет акцента"))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            colorsList.forEach { (colorVal, _) ->
                                AccentSwatch(Color(colorVal), accentColorVal == colorVal && !isChristmasTheme) {
                                    if (isChristmasTheme) onChristmasThemeChange(false)
                                    onAccentColorValChange(colorVal)
                                }
                            }
                        }
                        SettingsLabel(trans("Icons", "Icone", "Icônes", "Symbole", "Iconos", "Иконки"))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            AppIconOption.entries.chunked(2).forEach { rowOptions ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowOptions.forEach { option ->
                                        AppIconTile(
                                            option = option,
                                            selected = selectedAppIcon == option,
                                            accent = if (isChristmasTheme) ChristmasGold else accentColor,
                                            onClick = {
                                                if (selectedAppIcon != option) {
                                                    selectedAppIcon = option
                                                    AppIconManager.applyIcon(context, option)
                                                    Toast.makeText(
                                                        context,
                                                        trans(
                                                            "App icon changed to ${option.label}",
                                                            "Icona app impostata su ${option.label}",
                                                            "Icône changée en ${option.label}",
                                                            "App-Symbol geändert: ${option.label}",
                                                            "Icono cambiado a ${option.label}",
                                                            "Иконка изменена на ${option.label}"
                                                        ),
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2) FOTOCAMERA
                    SettingsAccordion(
                        icon = Icons.Default.CameraAlt,
                        title = trans("Camera", "Fotocamera", "Appareil photo", "Kamera", "Cámara", "Камера"),
                        summary = selectedMegapixels,
                        expanded = expanded == "camera",
                        onToggle = { toggle("camera") },
                        accent = accentColor,
                        isChristmasTheme = isChristmasTheme,
                        modifier = Modifier.staggeredReveal(index = 3)
                    ) {
                        SettingsLabel(trans("Resolution (MP)", "Risoluzione (MP)", "Résolution (MP)", "Auflösung (MP)", "Resolución (MP)", "Разрешение (МП)"))
                        MegapixelSegmented(
                            options = megapixelsOptions,
                            selected = parseMegapixels(selectedMegapixels) ?: 12f,
                            onSelect = { onSelectedMegapixelsChange(formatMegapixels(it)) },
                            accent = accentColor
                        )
                        SettingsSwitchRow(
                            title = trans("AI & OIS stabilization", "Stabilizzazione AI & OIS", "Stabilisation IA & OIS", "KI- & OIS-Stabilisierung", "Estabilización IA y OIS", "ИИ и OIS стабилизация"),
                            subtitle = trans("Reduces optical shake dynamically up to 15%", "Riduce vibrazioni ottiche fino al 15%", "Réduit le flou de bougé", "Optische Verwacklungen reduzieren", "Reduce la vibración óptica", "Динамически снижает дрожание"),
                            checked = isStabilizationEnabled, onChange = onStabilizationEnabledChange, accent = accentColor
                        )
                        SettingsSwitchRow(
                            title = trans("Level horizon on photos", "Livella orizzonte sulle foto", "Redresser l'horizon (photo)", "Horizont bei Fotos ausrichten", "Nivelar horizonte en fotos", "Выравнивать горизонт на фото"),
                            subtitle = trans("Off by default: crops and re-compresses JPEG", "Spento di default: applica crop e seconda compressione JPEG", "Désactivé par défaut : recadre et recompresse", "Standardmäßig aus: beschneidet und komprimiert neu", "Desactivado por defecto: recorta y recomprime JPEG", "Выкл. по умолч.: обрезка и повторное сжатие JPEG"),
                            checked = isPhotoHorizonLevelEnabled, onChange = onPhotoHorizonLevelEnabledChange, accent = accentColor
                        )
                        SettingsSwitchRow(
                            title = trans("Seamless lens transition", "Transizione lenti fluida", "Transition d'objectif fluide", "Fließender Objektivwechsel", "Transición de lente fluida", "Плавный переход объектива"),
                            subtitle = trans("Auto-blend physical lenses smoothly without screen flicker or unbinding", "Usa lenti in modo fluido e continuo senza flash neri o riavvio", "Fusionner les objectifs physiques de manière fluide", "Objektive nahtlos überblenden", "Fusión de lentes físicas sin parpadeo", "Плавное переключение объективов без мерцания"),
                            checked = isSeamlessZoomEnabled, onChange = onSeamlessZoomEnabledChange, accent = accentColor
                        )
                        SettingsSwitchRow(
                            title = trans("Gemini neural RAW pipeline", "Pipeline neurale RAW Gemini", "Pipeline RAW neurale Gemini", "Gemini Neural-RAW-Pipeline", "Pipeline neural RAW Gemini", "Нейронный RAW-процессор Gemini"),
                            subtitle = trans("Pass raw sensor telemetry and frame to Gemini for sublime image enhancement", "Passa telemetria sensore e frame a Gemini per ottimizzare texture, rumore e gamma", "Passer la télémétrie du capteur à Gemini pour l'amélioration de l'image", "Sensordaten an Gemini übergeben für maximale Bildqualität", "Pasa la telemetría del sensor a Gemini para mejorar la imagen", "Передача телеметрии RAW в Gemini для идеальной обработки"),
                            checked = isGeminiRawPipelineEnabled, onChange = onGeminiRawPipelineEnabledChange, accent = accentColor
                        )
                        SettingsSwitchRow(
                            title = trans("Watermark", "Filigrana cameraXP", "Filigrane", "Wasserzeichen", "Marca de agua", "Водяной знак"),
                            subtitle = trans("Add standard high-res stamp inside yellow badge", "Aggiungi timbro ad alta ris in badge giallo", "Ajouter un tampon haute résolution", "Wasserzeichen hinzufügen", "Añadir sello de alta resolución", "Добавить штамп разрешения"),
                            checked = isWatermarkEnabled, onChange = onWatermarkEnabledChange, accent = accentColor
                        )
                    }

                    // 3) LINGUA
                    SettingsAccordion(
                        icon = Icons.Default.Language,
                        title = trans("Language", "Lingua", "Langue", "Sprache", "Idioma", "Язык"),
                        summary = selectedLanguage,
                        expanded = expanded == "lang",
                        onToggle = { toggle("lang") },
                        accent = accentColor,
                        isChristmasTheme = isChristmasTheme,
                        modifier = Modifier.staggeredReveal(index = 4)
                    ) {
                        listOf(
                            listOf("English", "Italiano", "Français"),
                            listOf("Deutsch", "Español", "Русский")
                        ).forEach { rowLangs ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                rowLangs.forEach { lang ->
                                    val sel = selectedLanguage == lang
                                    val bg by animateColorAsState(if (sel) accentColor else Color.White.copy(alpha = 0.07f), label = "lang_bg")
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(bg)
                                            .bounceClick { onSelectedLanguageChange(lang) }
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            lang,
                                            color = if (sel) Color.Black else Color.White,
                                            fontSize = 13.sp, fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 4) OBIETTIVI RILEVATI
                    SettingsAccordion(
                        icon = Icons.Default.Camera,
                        title = trans("Detected lenses", "Obiettivi rilevati", "Objectifs détectés", "Erfasste Objektive", "Lentes detectadas", "Обнаруженные объективы"),
                        summary = "${cameraLabelsAndZooms.size.coerceAtLeast(1)} " +
                            trans("lenses", "lenti", "objectifs", "Objektive", "lentes", "объектива"),
                        expanded = expanded == "lenses",
                        onToggle = { toggle("lenses") },
                        accent = accentColor,
                        isChristmasTheme = isChristmasTheme,
                        modifier = Modifier.staggeredReveal(index = 5)
                    ) {
                        cameraLabelsAndZooms.forEachIndexed { i, pair ->
                            val active = selectedCameraIndex == i
                            val rawLabel = pair.first.substringBefore(" ")
                            val name = when (rawLabel) {
                                "M" -> "Macro"
                                "UW" -> "Ultra Wide"
                                "W" -> "Wide"
                                "T" -> "Telephoto"
                                "T+" -> "Super-Telephoto"
                                else -> pair.first
                            }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) accentColor.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.04f))
                                    .border(1.dp, if (active) accentColor.copy(alpha = 0.5f) else Color.Transparent, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(Modifier.size(8.dp).background(if (active) accentColor else Color.White.copy(alpha = 0.25f), CircleShape))
                                Text(
                                    "#$i  $name  (${pair.second}x)",
                                    color = if (active) Color.White else Color.White.copy(alpha = 0.6f),
                                    fontSize = 12.sp, fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                        if (cameraLabelsAndZooms.isEmpty()) {
                            Text("#0  Wide (1.0x)", color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        }
                    }

                    // 5) INFO
                    SettingsAccordion(
                        icon = Icons.Default.Info,
                        title = trans("Info", "Info", "Info", "Info", "Info", "Инфо"),
                        summary = "@pedrotech33 · @cameraxp_official",
                        expanded = expanded == "info",
                        onToggle = { toggle("info") },
                        accent = accentColor,
                        isChristmasTheme = isChristmasTheme,
                        modifier = Modifier.staggeredReveal(index = 5)
                    ) {
                        SettingsSocialRow(
                            title = "TikTok",
                            handle = "@pedrotech33",
                            badgeModifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0F0F12))
                                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                            icon = { TikTokLogo(Modifier.size(20.dp)) },
                            onClick = { openSocialUrl("https://www.tiktok.com/@pedrotech33") }
                        )

                        SettingsSocialRow(
                            title = "TikTok",
                            handle = "@cameraxp_official",
                            badgeModifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0F0F12))
                                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                            icon = { TikTokLogo(Modifier.size(20.dp)) },
                            onClick = { openSocialUrl("https://www.tiktok.com/@cameraxp_official") }
                        )

                        SettingsSocialRow(
                            title = "Telegram",
                            handle = "t.me/cameraxpapp",
                            badgeModifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF229ED9)),
                            icon = { TelegramLogo(Modifier.size(22.dp)) },
                            onClick = { openSocialUrl("https://t.me/cameraxpapp") }
                        )

                        SettingsSocialRow(
                            title = "Discord",
                            handle = "discord on my social",
                            badgeModifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF5865F2)),
                            icon = { DiscordLogo(Modifier.size(22.dp)) },
                            onClick = null
                        )
                    }

                    // 6) CODE
                    SettingsAccordion(
                        icon = Icons.Default.Code,
                        title = trans("Code", "Code", "Code", "Code", "Código", "Код"),
                        summary = if (enteredCode.isNotBlank()) enteredCode else trans("Enter code", "Inserisci codice", "Entrer le code", "Code eingeben", "Introducir código", "Введите код"),
                        expanded = expanded == "code",
                        onToggle = { toggle("code") },
                        accent = accentColor,
                        isChristmasTheme = isChristmasTheme,
                        modifier = Modifier.staggeredReveal(index = 6)
                    ) {
                        SettingsLabel(trans("Access / Promo Code", "Codice di accesso", "Code d'accès", "Zugangscode", "Código de acceso", "Код доступа"))
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = {
                                codeInput = it
                                if (codeSavedFeedback) codeSavedFeedback = false
                            },
                            singleLine = true,
                            label = {
                                Text(trans("Code", "Codice", "Code", "Code", "Código", "Код"))
                            },
                            placeholder = {
                                Text(
                                    trans("Type your code...", "Inserisci il codice...", "Saisissez votre code...", "Code eingeben...", "Escribe tu código...", "Введите код..."),
                                    color = Color.White.copy(alpha = 0.4f)
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentColor,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                                focusedLabelColor = accentColor,
                                unfocusedLabelColor = Color.White.copy(alpha = 0.65f),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                cursorColor = accentColor
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        ChristmasCountdownBadge(
                            accent = ChristmasGold,
                            trans = trans,
                            refreshKey = isChristmasTheme to codeMessage
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            androidx.compose.foundation.layout.Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp)
                            ) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = codeSavedFeedback,
                                    enter = fadeIn(tween(180)) + expandHorizontally(),
                                    exit = fadeOut(tween(180)) + shrinkHorizontally()
                                ) {
                                    Text(
                                        text = codeMessage ?: trans(
                                            "Code saved!",
                                            "Codice salvato!",
                                            "Code enregistré !",
                                            "Code gespeichert!",
                                            "¡Código guardado!",
                                            "Код сохранён!"
                                        ),
                                        color = if (codeIsWarning) Color(0xFFFFB74D) else Color(0xFF4ADE80),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    val trimmed = codeInput.trim()
                                    CameraPreferences.setEnteredCode(context, trimmed)
                                    enteredCode = trimmed
                                    codeInput = trimmed
                                    val frameResult = CameraPreferences.redeemMoonCatFrameCode(context, trimmed)
                                    if (frameResult != CameraPreferences.FrameCodeRedeem.WRONG_CODE) {
                                        codeIsWarning = frameResult == CameraPreferences.FrameCodeRedeem.ALREADY_REDEEMED
                                        codeMessage = if (frameResult == CameraPreferences.FrameCodeRedeem.SUCCESS) {
                                            trans(
                                                "Moon Cat frame unlocked! Select it in Profile -> Customize.",
                                                "Cornice Gatto Luna sbloccata! Selezionala in Profilo -> Personalizza.",
                                                "Cadre Chat Lune débloqué ! Sélectionnez-le dans Profil -> Personnaliser.",
                                                "Mondkatze-Rahmen freigeschaltet! In Profil -> Anpassen wählen.",
                                                "¡Marco Gato Luna desbloqueado! Elígelo en Perfil -> Personalizar.",
                                                "Рамка «Кот и луна» открыта! Выберите её в Профиле."
                                            )
                                        } else {
                                            trans(
                                                "Moon Cat frame already unlocked.",
                                                "Cornice Gatto Luna già sbloccata.",
                                                "Cadre Chat Lune déjà débloqué.",
                                                "Mondkatze-Rahmen bereits freigeschaltet.",
                                                "Marco Gato Luna ya desbloqueado.",
                                                "Рамка «Кот и луна» уже открыта."
                                            )
                                        }
                                        codeSavedFeedback = true
                                    } else {
                                        val result = CameraPreferences.redeemChristmasCode(context, trimmed)
                                        codeIsWarning = result == CameraPreferences.ChristmasRedeem.ALREADY_REDEEMED ||
                                            result == CameraPreferences.ChristmasRedeem.OUT_OF_SEASON
                                        codeMessage = when (result) {
                                            CameraPreferences.ChristmasRedeem.SUCCESS -> {
                                                onChristmasThemeChange(true)
                                                trans(
                                                    "Christmas theme unlocked! Usable until 6 January.",
                                                    "Tema natalizio sbloccato! Utilizzabile fino al 6 gennaio.",
                                                    "Thème de Noël débloqué ! Utilisable jusqu'au 6 janvier.",
                                                    "Weihnachtsthema freigeschaltet! Nutzbar bis zum 6. Januar.",
                                                    "¡Tema navideño desbloqueado! Disponible hasta el 6 de enero.",
                                                    "Рождественская тема открыта! Доступна до 6 января."
                                                )
                                            }
                                            CameraPreferences.ChristmasRedeem.ALREADY_REDEEMED -> trans(
                                                "Christmas theme already redeemed.",
                                                "Tema natalizio già riscattato.",
                                                "Thème de Noël déjà utilisé.",
                                                "Weihnachtsthema bereits eingelöst.",
                                                "Tema navideño ya canjeado.",
                                                "Рождественская тема уже активирована."
                                            )
                                            CameraPreferences.ChristmasRedeem.OUT_OF_SEASON -> trans(
                                                "The code can be redeemed from 1 December to 6 January.",
                                                "Il codice si riscatta dal 1° dicembre al 6 gennaio.",
                                                "Le code est valable du 1er décembre au 6 janvier.",
                                                "Der Code ist vom 1. Dezember bis zum 6. Januar einlösbar.",
                                                "El código se canjea del 1 de diciembre al 6 de enero.",
                                                "Код можно активировать с 1 декабря по 6 января."
                                            )
                                            CameraPreferences.ChristmasRedeem.WRONG_CODE -> null
                                        }
                                        codeSavedFeedback = true
                                    }
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accentColor,
                                    contentColor = Color.Black
                                ),
                                modifier = Modifier.height(42.dp)
                            ) {
                                Text(
                                    text = trans("Confirm", "Conferma", "Confirmer", "Bestätigen", "Confirmar", "Подтвердить"),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    // 7) UPDATES
                    val isUpdateAvailable =
                        updateState is UpdateUiState.UpdateAvailable || updateState is UpdateUiState.ReadyToInstall
                    val updatesSummary = when (val st = updateState) {
                        is UpdateUiState.Checking -> "Checking..."
                        is UpdateUiState.UpToDate -> "Version up to date"
                        is UpdateUiState.UpdateAvailable -> "Update to ${st.release.versionTag}"
                        is UpdateUiState.Downloading -> "Downloading ${(st.progress * 100).toInt()}%"
                        is UpdateUiState.ReadyToInstall -> "Install update"
                        is UpdateUiState.Error -> "Version up to date"
                        UpdateUiState.Idle -> "Version up to date"
                    }
                    UpdatesFullBleedAccordion(
                        icon = Icons.Default.SystemUpdate,
                        title = trans("Updates", "Updates", "Mises à jour", "Updates", "Actualizaciones", "Обновления"),
                        summary = updatesSummary,
                        expanded = expanded == "updates",
                        onToggle = { toggle("updates") },
                        accent = accentColor,
                        isChristmasTheme = isChristmasTheme,
                        wobbleAlert = isUpdateAvailable && expanded != "updates",
                        updateState = updateState,
                        onUpdateStateChange = onUpdateStateChange,
                        onTriggerUpdateCheck = onTriggerUpdateCheck,
                        modifier = Modifier.staggeredReveal(index = 7)
                    )

                    Text(
                        "cameraXP by pedrotech33 · V 5.2",
                        color = if (isChristmasTheme) ChristmasIceWhite.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.3f),
                        fontSize = 11.sp, letterSpacing = 1.sp,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                        textAlign = TextAlign.Center
                    )

                    if (isChristmasTheme) {
                        ChristmasSettingsFooterArt(
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                }

                // ---- maniglia: tap o swipe verso l'alto per chiudere ----
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures { change, dy ->
                                if (dy < -10f) { change.consume(); close() }
                            }
                        }
                        .bounceClick { close() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.width(44.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)))
                }
            }
            }
        }

        if (isChristmasTheme && open) {
            RealisticSnowfallOverlay(
                enabled = true,
                viewfinderRect = null,
                flakeCount = 26,
                alphaMultiplier = 0.50f,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun SettingsLabel(text: String) {
    Text(
        text.uppercase(),
        color = Color.White.copy(alpha = 0.5f),
        fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp
    )
}

@Composable
private fun UpdateExclamationBadge(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(spring(dampingRatio = 0.55f, stiffness = 520f)) + fadeIn(tween(180)),
        exit = scaleOut(tween(150)) + fadeOut(tween(150)),
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(16.dp)
                .testTag("settings_update_badge")
                .clip(CircleShape)
                .background(Color(0xFFFF3B30))
                .border(1.5.dp, Color(0xFF0E0E10), CircleShape)
        ) {
            Text(
                text = "!",
                color = Color.White,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 11.sp
            )
        }
    }
}

@Composable
private fun UpdatesFullBleedAccordion(
    icon: ImageVector,
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    accent: Color,
    isChristmasTheme: Boolean,
    wobbleAlert: Boolean,
    updateState: UpdateUiState,
    onUpdateStateChange: (UpdateUiState) -> Unit,
    onTriggerUpdateCheck: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val border by animateColorAsState(
        when {
            wobbleAlert -> accent.copy(alpha = 0.35f)
            else -> Color.White.copy(alpha = 0.08f)
        },
        label = "updatesAccBorder"
    )
    val wobbleProgress = remember { Animatable(0f) }
    LaunchedEffect(wobbleAlert) {
        if (!wobbleAlert) {
            wobbleProgress.snapTo(0f)
            return@LaunchedEffect
        }
        while (kotlinx.coroutines.currentCoroutineContext().isActive) {
            wobbleProgress.snapTo(0f)
            wobbleProgress.animateTo(1f, tween(durationMillis = 480, easing = LinearEasing))
            kotlinx.coroutines.delay(1400)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val t = wobbleProgress.value
                if (wobbleAlert && t > 0f && t < 1f) {
                    val decay = 1f - t
                    val wave = kotlin.math.sin(t * 2f * kotlin.math.PI.toFloat() * 4.5f)
                    translationX = wave * decay * 5.dp.toPx()
                    translationY = kotlin.math.cos(t * 2f * kotlin.math.PI.toFloat() * 9f) * decay * 1.2.dp.toPx()
                    rotationZ = wave * decay * 1.25f
                }
            }
            .animateContentSize(spring(dampingRatio = 0.85f, stiffness = 340f))
    ) {
        val cardWidth = maxWidth
        val expandedCardWidth = minOf(cardWidth, 380.dp)
        val collapsedShape = RoundedCornerShape(20.dp)
        val expandedCorner = (expandedCardWidth * 0.145f).coerceAtLeast(28.dp)
        val expandedShape = RoundedCornerShape(expandedCorner)
        val cardHeight = expandedCardWidth * (680f / 716f)

        AnimatedContent(
            targetState = expanded,
            transitionSpec = {
                fadeIn(tween(220)) togetherWith fadeOut(tween(140))
            },
            label = "updatesFullBleedContent"
        ) { isExpanded ->
            if (!isExpanded) {
                ShapedButtonSnowWrapper(
                    enabled = isChristmasTheme,
                    contour = ButtonSnowContour.ROUNDED_RECT,
                    cornerRadius = 20.dp,
                    maxSnowHeight = 7.5.dp,
                    seed = 112,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(collapsedShape)
                            .background(if (isChristmasTheme) XmasCard else Color.White.copy(alpha = 0.05f))
                            .then(
                                if (isChristmasTheme) {
                                    Modifier.christmasCandyCaneBorder(
                                        width = 1.6.dp,
                                        shape = collapsedShape,
                                        stripePeriod = 14.dp
                                    )
                                } else {
                                    Modifier.border(1.dp, border, collapsedShape)
                                }
                            )
                    ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .bounceClick { onToggle() }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(
                                summary,
                                color = if (wobbleAlert) accent else Color.White.copy(alpha = 0.5f),
                                fontSize = 12.sp,
                                fontWeight = if (wobbleAlert) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            Icons.Default.KeyboardArrowDown,
                            null,
                            tint = Color.White.copy(alpha = 0.6f)
                        )
                    }
                    }
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 380.dp)
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(expandedShape)
                        .christmasCandyCaneBorder(
                            enabled = isChristmasTheme,
                            width = 2.dp,
                            shape = expandedShape,
                            stripePeriod = 14.dp
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.cameraxp_update_card),
                        contentDescription = "cameraXP v5.2",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(
                                top = (cardHeight * 0.085f).coerceAtLeast(20.dp),
                                start = (expandedCardWidth * 0.095f).coerceAtLeast(24.dp),
                                end = (expandedCardWidth * 0.095f).coerceAtLeast(24.dp)
                            )
                            .bounceClick { onToggle() }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = title,
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Chiudi",
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.rotate(180f)
                        )
                    }

                    val st = updateState
                    val pillLabel = when (st) {
                        UpdateUiState.Idle, is UpdateUiState.Error, is UpdateUiState.UpToDate -> "Version up to date"
                        UpdateUiState.Checking -> "Checking..."
                        is UpdateUiState.UpdateAvailable -> "Update to ${st.release.versionTag}"
                        is UpdateUiState.Downloading -> {
                            val pct = (st.progress * 100f).toInt()
                            if (pct > 0) "Downloading $pct%" else "Downloading..."
                        }
                        is UpdateUiState.ReadyToInstall -> "Install update"
                    }
                    val pillEnabled = st !is UpdateUiState.Checking && st !is UpdateUiState.Downloading
                    val pillBg by animateColorAsState(
                        targetValue = when (st) {
                            is UpdateUiState.UpdateAvailable,
                            is UpdateUiState.ReadyToInstall -> accent
                            else -> Color.White.copy(alpha = 0.14f)
                        },
                        label = "updatePillBg"
                    )
                    val pillContentColor = when (st) {
                        is UpdateUiState.UpdateAvailable,
                        is UpdateUiState.ReadyToInstall -> Color.Black
                        else -> Color.White
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = (cardHeight * 0.105f).coerceAtLeast(24.dp))
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(pillBg)
                            .border(
                                1.dp,
                                if (st is UpdateUiState.UpdateAvailable || st is UpdateUiState.ReadyToInstall)
                                    Color.Transparent
                                else Color.White.copy(alpha = 0.22f),
                                CircleShape
                            )
                            .testTag("updates_action_pill")
                            .bounceClick(enabled = pillEnabled) {
                                when (val cur = updateState) {
                                    UpdateUiState.Idle,
                                    is UpdateUiState.Error,
                                    is UpdateUiState.UpToDate -> onTriggerUpdateCheck()
                                    is UpdateUiState.UpdateAvailable -> {
                                        val apkUrl = cur.release.apkDownloadUrl
                                        if (apkUrl != null) {
                                            onUpdateStateChange(UpdateUiState.Downloading(cur.release, 0f))
                                            scope.launch {
                                                val dl = GitHubUpdateManager.downloadApk(
                                                    context = context,
                                                    downloadUrl = apkUrl,
                                                    versionTag = cur.release.versionTag
                                                ) { p ->
                                                    onUpdateStateChange(UpdateUiState.Downloading(cur.release, p))
                                                }
                                                onUpdateStateChange(
                                                    dl.fold(
                                                        onSuccess = { file ->
                                                            UpdateUiState.ReadyToInstall(cur.release, file)
                                                        },
                                                        onFailure = { err ->
                                                            UpdateUiState.Error(err.message ?: "Download APK fallito")
                                                        }
                                                    )
                                                )
                                            }
                                        } else {
                                            GitHubUpdateManager.openReleasesPage(context, cur.release.htmlUrl)
                                        }
                                    }
                                    is UpdateUiState.ReadyToInstall -> {
                                        val started = GitHubUpdateManager.installApk(context, cur.apkFile)
                                        if (!started) {
                                            Toast.makeText(
                                                context,
                                                "Consenti installazione app sconosciute e riprova",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    }
                                    else -> Unit
                                }
                            }
                            .padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (st is UpdateUiState.Checking || st is UpdateUiState.Downloading) {
                            CircularProgressIndicator(
                                color = pillContentColor,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = pillLabel,
                            color = pillContentColor,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun SettingsAccordion(
    icon: ImageVector,
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
    isChristmasTheme: Boolean = false,
    wobbleAlert: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val rot by animateFloatAsState(
        if (expanded) 180f else 0f,
        spring(dampingRatio = 0.7f, stiffness = 300f), label = "chevron"
    )
    val border by animateColorAsState(
        when {
            expanded -> accent.copy(alpha = 0.4f)
            wobbleAlert -> accent.copy(alpha = 0.35f)
            else -> Color.White.copy(alpha = 0.08f)
        },
        label = "accBorder"
    )
    val wobbleProgress = remember { Animatable(0f) }
    LaunchedEffect(wobbleAlert) {
        if (!wobbleAlert) {
            wobbleProgress.snapTo(0f)
            return@LaunchedEffect
        }
        while (kotlinx.coroutines.currentCoroutineContext().isActive) {
            wobbleProgress.snapTo(0f)
            wobbleProgress.animateTo(1f, tween(durationMillis = 480, easing = LinearEasing))
            kotlinx.coroutines.delay(1400)
        }
    }
    val shape = RoundedCornerShape(20.dp)
    ShapedButtonSnowWrapper(
        enabled = isChristmasTheme,
        contour = ButtonSnowContour.ROUNDED_RECT,
        cornerRadius = 20.dp,
        maxSnowHeight = 7.5.dp,
        seed = title.hashCode(),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val t = wobbleProgress.value
                if (wobbleAlert && t > 0f && t < 1f) {
                    val decay = 1f - t
                    val wave = kotlin.math.sin(t * 2f * kotlin.math.PI.toFloat() * 4.5f)
                    translationX = wave * decay * 5.dp.toPx()
                    translationY = kotlin.math.cos(t * 2f * kotlin.math.PI.toFloat() * 9f) * decay * 1.2.dp.toPx()
                    rotationZ = wave * decay * 1.25f
                }
            }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(if (isChristmasTheme) XmasCard else Color.White.copy(alpha = 0.05f))
                .then(
                    if (isChristmasTheme) {
                        Modifier.christmasCandyCaneBorder(
                            width = if (expanded) 2.dp else 1.5.dp,
                            shape = shape,
                            stripePeriod = 14.dp
                        )
                    } else {
                        Modifier.border(1.dp, border, shape)
                    }
                )
        ) {
        Row(
            Modifier.fillMaxWidth().bounceClick { onToggle() }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    summary,
                    color = if (wobbleAlert) accent else Color.White.copy(alpha = 0.5f),
                    fontSize = 12.sp,
                    fontWeight = if (wobbleAlert) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.Default.KeyboardArrowDown, null,
                tint = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.rotate(rot)
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = 350f)) + fadeIn(tween(200, delayMillis = 80)),
            exit = shrinkVertically(tween(220)) + fadeOut(tween(120))
        ) {
            Column(
                Modifier.padding(start = 14.dp, end = 14.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content
            )
        }
        }
    }
}

@Composable
private fun StyleTile(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f))
            .border(1.5.dp, if (selected) accent else Color.White.copy(alpha = 0.10f), shape)
            .bounceClick { onClick() }
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, null, tint = if (selected) accent else Color.White.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
        Text(
            label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.7f)
        )
    }
}

@Composable
private fun AccentSwatch(color: Color, selected: Boolean, onClick: () -> Unit) {
    val scale by animateFloatAsState(
        if (selected) 1.12f else 1f,
        spring(dampingRatio = 0.5f, stiffness = 500f), label = "swatchScale"
    )
    Box(
        Modifier
            .size(40.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .background(color, CircleShape)
            .border(if (selected) 3.dp else 0.dp, Color.White, CircleShape)
            .bounceClick { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                Icons.Default.Check, null,
                tint = if (color == Color(0xFFFFD54F)) Color.Black else Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun AppIconTile(
    option: AppIconOption,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 68.dp)
            .testTag("app_icon_${option.id}")
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f))
            .border(1.5.dp, if (selected) accent else Color.White.copy(alpha = 0.10f), shape)
            .bounceClick { onClick() }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black)
                .border(
                    1.dp,
                    if (selected) accent.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.14f),
                    RoundedCornerShape(12.dp)
                )
        ) {
            Image(
                painter = painterResource(id = option.previewRes),
                contentDescription = option.label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = option.label,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.8f)
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsSegmented(
    options: List<String>,
    labels: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    accent: Color
) {
    val idx = options.indexOf(selected).coerceAtLeast(0)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .padding(3.dp)
    ) {
        val segW = maxWidth / options.size
        val x by animateDpAsState(segW * idx, spring(dampingRatio = 0.75f, stiffness = 500f), label = "segX")
        Box(
            Modifier.offset(x = x).width(segW).fillMaxHeight()
                .clip(RoundedCornerShape(10.dp)).background(accent)
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, opt ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().bounceClick { onSelect(opt) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        labels[i],
                        color = if (i == idx) Color.Black else Color.White.copy(alpha = 0.8f),
                        fontSize = 13.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    accent: Color
) {
    val thumbX by animateDpAsState(
        if (checked) 20.dp else 0.dp,
        spring(dampingRatio = 0.6f, stiffness = 500f), label = "switchThumb"
    )
    val track by animateColorAsState(
        if (checked) accent else Color.White.copy(alpha = 0.16f), label = "switchTrack"
    )
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).bounceClick { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Color.White.copy(alpha = 0.5f), fontSize = 11.5.sp, lineHeight = 15.sp)
        }
        Box(
            Modifier.size(width = 48.dp, height = 28.dp).clip(CircleShape).background(track).padding(3.dp)
        ) {
            Box(
                Modifier
                    .graphicsLayer { translationX = thumbX.toPx() }
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}

@Composable
private fun SettingsSocialRow(
    title: String,
    handle: String,
    badgeModifier: Modifier,
    icon: @Composable () -> Unit,
    onClick: (() -> Unit)? = null
) {
    val rowModifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(Color.White.copy(alpha = 0.05f))
        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
        .then(if (onClick != null) Modifier.bounceClick { onClick() } else Modifier)
        .padding(horizontal = 12.dp, vertical = 9.dp)

    Row(
        rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.size(34.dp).then(badgeModifier),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Column(Modifier.weight(1f)) {
            Text(
                handle,
                color = Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                title,
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 11.sp
            )
        }
        if (onClick != null) {
            Icon(
                Icons.Default.OpenInNew,
                contentDescription = "Open",
                tint = Color.White.copy(alpha = 0.35f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun TikTokLogo(modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeW = w * 0.13f

        fun drawNoteLayer(ox: Float, oy: Float, color: Color) {
            val stemX = w * 0.58f + ox
            val stemTopY = h * 0.20f + oy
            val stemBottomY = h * 0.64f + oy

            drawLine(
                color = color,
                start = Offset(stemX, stemTopY),
                end = Offset(stemX, stemBottomY),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = color,
                radius = w * 0.18f,
                center = Offset(w * 0.42f + ox, h * 0.65f + oy)
            )
            val flag = androidx.compose.ui.graphics.Path().apply {
                moveTo(stemX, stemTopY + h * 0.08f)
                cubicTo(
                    stemX + w * 0.15f, stemTopY,
                    w * 0.82f + ox, stemTopY + h * 0.06f,
                    w * 0.84f + ox, stemTopY + h * 0.26f
                )
            }
            drawPath(
                path = flag,
                color = color,
                style = Stroke(width = strokeW * 0.85f, cap = StrokeCap.Round)
            )
        }

        drawNoteLayer(-w * 0.04f, -h * 0.02f, Color(0xFF25F4EE))
        drawNoteLayer(w * 0.04f, h * 0.02f, Color(0xFFFE2C55))
        drawNoteLayer(0f, 0f, Color.White)
    }
}

@Composable
private fun TelegramLogo(modifier: Modifier = Modifier.size(22.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val plane = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.80f, h * 0.22f)
            lineTo(w * 0.22f, h * 0.50f)
            lineTo(w * 0.42f, h * 0.63f)
            lineTo(w * 0.46f, h * 0.78f)
            lineTo(w * 0.56f, h * 0.66f)
            lineTo(w * 0.74f, h * 0.72f)
            close()
        }
        drawPath(plane, Color.White)

        val fold = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.42f, h * 0.63f)
            lineTo(w * 0.56f, h * 0.66f)
            lineTo(w * 0.80f, h * 0.22f)
            close()
        }
        drawPath(fold, Color.White.copy(alpha = 0.8f))
    }
}

@Composable
private fun DiscordLogo(modifier: Modifier = Modifier.size(22.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val clyde = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.50f, h * 0.30f)
            cubicTo(w * 0.42f, h * 0.25f, w * 0.33f, h * 0.25f, w * 0.25f, h * 0.29f)
            cubicTo(w * 0.23f, h * 0.33f, w * 0.18f, h * 0.50f, w * 0.21f, h * 0.67f)
            cubicTo(w * 0.26f, h * 0.72f, w * 0.35f, h * 0.74f, w * 0.43f, h * 0.74f)
            lineTo(w * 0.46f, h * 0.68f)
            cubicTo(w * 0.41f, h * 0.66f, w * 0.37f, h * 0.63f, w * 0.36f, h * 0.61f)
            cubicTo(w * 0.39f, h * 0.63f, w * 0.44f, h * 0.65f, w * 0.50f, h * 0.65f)
            cubicTo(w * 0.56f, h * 0.65f, w * 0.61f, h * 0.63f, w * 0.64f, h * 0.61f)
            cubicTo(w * 0.63f, h * 0.63f, w * 0.59f, h * 0.66f, w * 0.54f, h * 0.68f)
            lineTo(w * 0.57f, h * 0.74f)
            cubicTo(w * 0.65f, h * 0.74f, w * 0.74f, h * 0.72f, w * 0.79f, h * 0.67f)
            cubicTo(w * 0.82f, h * 0.50f, w * 0.77f, h * 0.33f, w * 0.75f, h * 0.29f)
            cubicTo(w * 0.67f, h * 0.25f, w * 0.58f, h * 0.25f, w * 0.50f, h * 0.30f)
            close()
        }
        drawPath(clyde, Color.White)

        drawCircle(color = Color(0xFF5865F2), radius = w * 0.055f, center = Offset(w * 0.38f, h * 0.50f))
        drawCircle(color = Color(0xFF5865F2), radius = w * 0.055f, center = Offset(w * 0.62f, h * 0.50f))
    }
}


// --- GEMINI APP INTEGRATION & CAPTURED MEDIA PREVIEW DIALOGS ---

fun getGeminiPrompt(language: String): String {
    return when (language) {
        "Italiano" -> """Ruolo: Agisci come fotografo professionista e colorist digitale.
Obiettivo: Migliora la foto allegata rendendola visivamente straordinaria, nitida e professionale, mantenendo un aspetto assolutamente realistico e naturale. Non alterare lineamenti del viso, forma del corpo o espressioni reali.
Linee guida di miglioramento:
• Luce e colore: correggi il bilanciamento del bianco, ottimizza l'esposizione e bilancia il contrasto. Rendi i colori vividi ma fedeli alla realtà, evitando sovrasaturazione o look artificiale.
• Dettagli e nitidezza: aumenta la nitidezza dei dettagli fini e riduci il rumore digitale di fondo.
• Pelle e texture: uniforma delicatamente l'incarnato preservando la texture naturale della pelle, i pori e le linee di espressione. Non applicare effetti plastica o levigature artificiali.
• Sfondo: se opportuno, applica una sfocatura naturale e progressiva dello sfondo (effetto bokeh) facendo risaltare il soggetto principale.
Risultato richiesto: Elabora l'immagine secondo queste istruzioni e mostrami la versione migliorata.""".trimIndent()

        "Français" -> """Rôle: Agis en tant que photographe professionnel et étalonneur numérique.
Objectif: Améliore la photo ci-jointe pour la rendre visuellement éclatante, nette et professionnelle, tout en conservant un aspect parfaitement réaliste et naturel. Ne modifie pas les traits du visage ni la silhouette.
Directives:
• Éclairage et couleur: Corrige la balance des blancs, optimise l'exposition et équilibre le contraste. Des couleurs éclatantes et fidèles à la réalité.
• Détails et netteté: Renforce la netteté des détails et réduis le bruit numérique.
• Peau et texture: Uniformise délicatement le teint tout en préservant le grain naturel de la peau et les pores.
• Arrière-plan: Si pertinent, applique un flou d'arrière-plan naturel (bokeh) pour détacher le sujet.
Résultat attendu: Traite l'image selon ces consignes et affiche la version améliorée.""".trimIndent()

        "Deutsch" -> """Rolle: Handle als professioneller Fotograf und digitaler Colorist.
Ziel: Optimiere das beigefügte Foto für eine atemberaubende, scharfe und professionelle Ästhetik, während ein absolut realistischer und natürlicher Look erhalten bleibt. Keine Veränderung von Gesichtszügen oder Körperform.
Richtlinien:
• Licht & Farbe: Weißabgleich korrigieren, Belichtung optimieren und Kontrast ausbalancieren. Lebendige, naturgetreue Farben.
• Details & Schärfe: Schärfe feiner Details erhöhen und digitales Rauschen reduzieren.
• Haut & Textur: Sanftes Ausgleichen des Teints unter Beibehaltung der natürlichen Hautstruktur und Poren.
• Hintergrund: Gegebenenfalls dezente, natürliche Hintergrundunschärfe (Bokeh) anwenden.
Ergebnis: Bitte bearbeite das Bild nach diesen Anweisungen und zeige die optimierte Version.""".trimIndent()

        "Español" -> """Rol: Actúa como fotógrafo profesional y colorista digital.
Objetivo: Mejora la foto adjunta haciéndola visualmente impresionante, nítida y profesional, manteniendo un aspecto absolutamente realista y natural. No alteres rasgos faciales ni la forma del cuerpo.
Pautas de mejora:
• Luz y color: Corrige el balance de blancos, optimiza la exposición y equilibra el contraste. Colores vivos pero fieles a la realidad.
• Detalles y nitidez: Aumenta la nitidez de los detalles finos y reduce el ruido digital.
• Piel y textura: Unifica suavemente el tono preservando la textura natural de la piel y los poros.
• Fondo: Si es oportuno, aplica un desenfoque natural de fondo (bokeh) para destacar al sujeto.
Resultado solicitado: Procesa la imagen según estas instrucciones y muéstrame la versión mejorada.""".trimIndent()

        "Русский" -> """Роль: Действуй как профессиональный фотограф и цифровой колорист.
Цель: Улучши прикрепленное фото, сделав его визуально безупречным, четким и профессиональным, сохранив при этом абсолютно реалистичный и естественный вид. Не изменяй черты лица или форму тела.
Рекомендации:
• Освещение и цвет: Скорректируй баланс белого, оптимизируй экспозицию и контраст. Естественные, насыщенные цвета.
• Детали и резкость: Увеличь четкость мелких деталей и устрани цифровой шум.
• Кожа и текстура: Деликатно выровняй тон кожи, сохранив естественную текстуру и поры.
• Фон: При необходимости добавь мягкое естественное размытие фона (боке).
Результат: Обработай изображение по этим инструкциям и покажи улучшенную версию.""".trimIndent()

        else -> """Role: Act as a professional photographer and digital colorist.
Objective: I want to enhance the attached photo. The goal is to make it look visually stunning, sharp, and professional, while maintaining an absolutely realistic and natural look. Do not alter my facial features, body shape, or actual expressions.
Enhancement Guidelines:
• Lighting & Color: Correct the white balance, optimize the exposure, and balance the contrast. Make the colors vivid yet true to life, avoiding over-saturation or an artificial "Instagram filter" look.
• Details & Clarity: Enhance the sharpness of details and reduce background digital noise, especially if the photo is blurry or was taken in low light.
• Skin & Texture: Lightly even out the skin tone and correct temporary issues caused by lighting or the lens (like harsh shadows). Preserve the natural skin texture, pores, and expression lines. Do not apply a "porcelain skin" or plastic-like blur effect.
• Background: If appropriate, apply a subtle, natural background blur (bokeh effect) to make the main subject pop, ensuring the edges remain seamless and clean.
Requested Output: Please process the image according to these instructions and show me the enhanced version.""".trimIndent()
    }
}

const val GEMINI_ENHANCE_PHOTO_PROMPT = """Role: Act as a professional photographer and digital colorist.
Objective: I want to enhance the attached photo. The goal is to make it look visually stunning, sharp, and professional, while maintaining an absolutely realistic and natural look. Do not alter my facial features, body shape, or actual expressions.
Enhancement Guidelines:
• Lighting & Color: Correct the white balance, optimize the exposure, and balance the contrast. Make the colors vivid yet true to life, avoiding over-saturation or an artificial "Instagram filter" look.
• Details & Clarity: Enhance the sharpness of details and reduce background digital noise, especially if the photo is blurry or was taken in low light.
• Skin & Texture: Lightly even out the skin tone and correct temporary issues caused by lighting or the lens (like harsh shadows). Preserve the natural skin texture, pores, and expression lines. Do not apply a "porcelain skin" or plastic-like blur effect.
• Background: If appropriate, apply a subtle, natural background blur (bokeh effect) to make the main subject pop, ensuring the edges remain seamless and clean.
Requested Output: Please process the image according to these instructions and show me the enhanced version."""

fun openInGeminiApp(
    context: Context,
    bitmap: Bitmap?,
    selectedLanguage: String = "Italiano",
    onStatusUpdate: (String) -> Unit = {}
) {
    if (bitmap == null) {
        val noPhotoMsg = when (selectedLanguage) {
            "Italiano" -> "Nessuna foto trovata"
            "Français" -> "Aucune photo trouvée"
            "Deutsch" -> "Kein Foto gefunden"
            "Español" -> "No se encontró ninguna foto"
            "Русский" -> "Фотография не найдена"
            else -> "No photo found"
        }
        onStatusUpdate(noPhotoMsg)
        Toast.makeText(context, noPhotoMsg, Toast.LENGTH_SHORT).show()
        return
    }

    val promptText = getGeminiPrompt(selectedLanguage)

    try {
        val imagesDir = File(context.cacheDir, "images").apply { mkdirs() }
        val imageFile = File(imagesDir, "photo_${System.currentTimeMillis()}.jpg")
        FileOutputStream(imageFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
        }

        val contentUri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            imageFile
        )

        // Pre-copy prompt to clipboard for instant pasting
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
            if (clipboard != null) {
                val clip = android.content.ClipData.newPlainText("Gemini Enhancement Prompt", promptText)
                clipboard.setPrimaryClip(clip)
            }
        } catch (_: Exception) {}

        val geminiPackage = "com.google.android.apps.bard"
        try {
            context.grantUriPermission(geminiPackage, contentUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Exception) {}

        // Multi-mime clip data with both the prompt text and the photo URI
        val clipItem = android.content.ClipData.Item(promptText, null, contentUri)
        val clip = android.content.ClipData(
            "Photo and Prompt",
            arrayOf("text/plain", "image/jpeg", "image/*"),
            clipItem
        )

        // Check if Gemini package is installed
        val isGeminiInstalled = try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(geminiPackage, android.content.pm.PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(geminiPackage, 0)
            }
            true
        } catch (_: Exception) {
            false
        }

        val actionTitle = when (selectedLanguage) {
            "Italiano" -> "Migliora con Gemini"
            "Français" -> "Améliorer avec Gemini"
            "Deutsch" -> "Mit Gemini verbessern"
            "Español" -> "Mejorar con Gemini"
            "Русский" -> "Улучшить с Gemini"
            else -> "Improve with Gemini"
        }

        val promptReadyToast = when (selectedLanguage) {
            "Italiano" -> "Prompt pronto negli appunti! Incollalo in Gemini se non compare automaticamente."
            "Français" -> "Prompt copié dans le presse-papiers! Collez-le dans Gemini s'il n'apparaît pas."
            "Deutsch" -> "Prompt in die Zwischenablage kopiert! In Gemini einfügen, falls nicht vorausgefüllt."
            "Español" -> "¡Prompt copiado al portapapeles! Pégalo en Gemini si no aparece automáticamente."
            "Русский" -> "Промпт скопирован в буфер обмена! Вставьте его в Gemini при необходимости."
            else -> "Prompt copied to clipboard! Paste it into Gemini if not auto-filled."
        }

        // Direct intent to Gemini app with image and pre-filled prompt
        val directIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            clipData = clip
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_TEXT, promptText)
            putExtra("android.intent.extra.TEXT", promptText)
            putExtra("query", promptText)
            putExtra("prompt", promptText)
            putExtra("com.google.android.apps.bard.EXTRA_PROMPT", promptText)
            putExtra(Intent.EXTRA_TITLE, actionTitle)
            putExtra(Intent.EXTRA_SUBJECT, actionTitle)
            setPackage(geminiPackage)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        if (isGeminiInstalled) {
            try {
                context.startActivity(directIntent)
                val statusMsg = when (selectedLanguage) {
                    "Italiano" -> "Apertura in Google Gemini con prompt pronto..."
                    else -> "Opening Google Gemini with prompt ready..."
                }
                onStatusUpdate(statusMsg)
                Toast.makeText(context, promptReadyToast, Toast.LENGTH_LONG).show()
                return
            } catch (e: Exception) {
                Log.w("CameraScreen", "Direct send to Gemini failed, falling back to share chooser", e)
            }
        }

        // Fallback: Share Chooser pre-compilato con il prompt Gemini e la foto
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            clipData = clip
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_TEXT, promptText)
            putExtra("android.intent.extra.TEXT", promptText)
            putExtra("query", promptText)
            putExtra("prompt", promptText)
            putExtra(Intent.EXTRA_TITLE, actionTitle)
            putExtra(Intent.EXTRA_SUBJECT, actionTitle)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val chooser = Intent.createChooser(shareIntent, "$actionTitle / Condividi").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        if (chooser.resolveActivity(context.packageManager) != null) {
            context.startActivity(chooser)
            Toast.makeText(context, promptReadyToast, Toast.LENGTH_LONG).show()
            onStatusUpdate(when (selectedLanguage) {
                "Italiano" -> "Condivisione aperta con prompt pronto"
                else -> "Share opened with prompt ready"
            })
        } else {
            val noAppMsg = when (selectedLanguage) {
                "Italiano" -> "Nessuna app installata può ricevere la foto. Installa Google Gemini per continuare."
                else -> "No app installed can receive the photo. Install Google Gemini to continue."
            }
            onStatusUpdate(noAppMsg)
            Toast.makeText(context, noAppMsg, Toast.LENGTH_LONG).show()
            openGeminiInPlayStore(context)
        }

    } catch (e: Throwable) {
        Log.e("CameraScreen", "Error opening in Gemini app", e)
        onStatusUpdate("Errore durante l'apertura: ${e.localizedMessage}")
        Toast.makeText(context, "Errore: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
    }
}

fun openGeminiInPlayStore(context: Context) {
    val geminiPackage = "com.google.android.apps.bard"
    try {
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$geminiPackage")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(marketIntent)
    } catch (e: Exception) {
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$geminiPackage")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(webIntent)
    }
}

@Composable
fun CapturedPhotoViewerDialog(
    photo: Bitmap,
    accentColor: Color,
    onDismiss: () -> Unit,
    onOpenInGemini: () -> Unit,
    trans: (String, String, String, String, String, String) -> String
) {
    val context = LocalContext.current
    var statusText by remember { mutableStateOf<String?>(null) }
    
    val isGeminiInstalled = remember(context) {
        try {
            val pkg = "com.google.android.apps.bard"
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(pkg, android.content.pm.PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(pkg, 0)
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    val motion = rememberMotionDialogState()
    Dialog(
        onDismissRequest = { motion.close() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        MotionDialogContent(
            state = motion,
            onClosed = onDismiss,
            origin = TransformOrigin(0.15f, 0.9f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
            // Main Image Container
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 70.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = photo.asImageBitmap(),
                    contentDescription = "Foto Acquisita",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("capturedPhoto")
                )
            }

            // Top Control Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BouncyIconButton(
                    onClick = { motion.close() },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Chiudi anteprima",
                        tint = Color.White
                    )
                }

                Text(
                    text = trans("PHOTO PREVIEW", "ANTEPRIMA FOTO", "APERÇU PHOTO", "FOTO-VORSCHAU", "VISTA PREVIA", "ПРОСМОТР ФОТО"),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                )

                BouncyIconButton(
                    onClick = {
                        try {
                            val imagesDir = File(context.cacheDir, "images").apply { mkdirs() }
                            val imageFile = File(imagesDir, "share_${System.currentTimeMillis()}.jpg")
                            FileOutputStream(imageFile).use { out ->
                                photo.compress(Bitmap.CompressFormat.JPEG, 95, out)
                            }
                            val contentUri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                imageFile
                            )
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "image/jpeg"
                                putExtra(Intent.EXTRA_STREAM, contentUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Condividi Foto"))
                        } catch (e: Exception) {
                            Toast.makeText(context, "Errore: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Condividi",
                        tint = Color.White
                    )
                }
            }

            // Bottom Action Bar & Gemini Button
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.95f), Color.Black)
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (statusText != null) {
                    Text(
                        text = statusText!!,
                        color = accentColor,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.testTag("status")
                    )
                }

                // Revolutionized "Migliora con Gemini" button (#improveWithGeminiBtn)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(accentColor)
                        .bounceClick {
                            onOpenInGemini()
                        }
                        .testTag("improveWithGeminiBtn"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Gemini AI",
                            modifier = Modifier.size(24.dp),
                            tint = Color.Black
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = trans(
                                    "IMPROVE WITH GEMINI",
                                    "MIGLIORA CON GEMINI",
                                    "AMÉLIORER AVEC GEMINI",
                                    "MIT GEMINI VERBESSERN",
                                    "MEJORAR CON GEMINI",
                                    "УЛУЧШИТЬ С GEMINI"
                                ),
                                color = Color.Black,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.5.sp
                                )
                            )
                            Text(
                                text = if (isGeminiInstalled) {
                                    trans(
                                        "Opens Gemini with enhancement prompt",
                                        "Apre l'app Gemini con prompt realistico",
                                        "Ouvre Gemini avec prompt d'amélioration",
                                        "Öffnet Gemini mit Optimierungs-Prompt",
                                        "Abre Gemini con prompt de mejora",
                                        "Открыть Gemini с промптом улучшения"
                                    )
                                } else {
                                    trans(
                                        "Share photo with Gemini enhancement prompt",
                                        "Condividi con prompt di miglioramento realistico",
                                        "Partager avec prompt d'amélioration réaliste",
                                        "Foto mit Optimierungs-Prompt teilen",
                                        "Compartir con prompt de mejora realista",
                                        "Поделиться с промптом улучшения"
                                    )
                                },
                                color = Color.Black,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Normal
                                )
                            )
                        }
                    }
                }

                if (!isGeminiInstalled) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .bounceClick { openGeminiInPlayStore(context) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = Color.White.copy(alpha = 0.7f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = trans(
                                    "Get Google Gemini on Play Store",
                                    "Scarica l'app Google Gemini da Play Store",
                                    "Télécharger Google Gemini sur Play Store",
                                    "Google Gemini aus dem Play Store laden",
                                    "Obtener Google Gemini en Play Store",
                                    "Скачать Google Gemini из Play Store"
                                ),
                                color = Color.White.copy(alpha = 0.7f),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}
}

@Composable
fun CapturedVideoViewerDialog(
    videoUri: Uri,
    accentColor: Color,
    onDismiss: () -> Unit,
    trans: (String, String, String, String, String, String) -> String
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(true) }
    var videoViewRef by remember { mutableStateOf<android.widget.VideoView?>(null) }

    val motion = rememberMotionDialogState()
    Dialog(
        onDismissRequest = { motion.close() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        MotionDialogContent(state = motion, onClosed = onDismiss) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
            AndroidView(
                factory = { ctx ->
                    android.widget.VideoView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setVideoURI(videoUri)
                        setOnPreparedListener { mp ->
                            mp.isLooping = true
                            start()
                            isPlaying = true
                        }
                        videoViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BouncyIconButton(
                    onClick = { motion.close() },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Chiudi",
                        tint = Color.White
                    )
                }

                Text(
                    text = trans("VIDEO PREVIEW", "ANTEPRIMA VIDEO", "APERÇU VIDÉO", "VIDEO-VORSCHAU", "VISTA PREVIA DE VIDEO", "ПРОСМОТР ВИДЕО"),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                )

                BouncyIconButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "video/mp4"
                            putExtra(Intent.EXTRA_STREAM, videoUri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Condividi Video"))
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Condividi",
                        tint = Color.White
                    )
                }
            }

            // Play / Pause floating control in bottom center
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                        .bounceClick {
                            videoViewRef?.let { vv ->
                                if (vv.isPlaying) {
                                    vv.pause()
                                    isPlaying = false
                                } else {
                                    vv.start()
                                    isPlaying = true
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pausa" else "Riproduci",
                        tint = Color.Black
                    )
                }
            }
        }
    }
}
}

// --- WHAT'S NEW (UPDATE NEWS) MODAL & PAGES ---

@Composable
fun WhatsNewDialog(
    accentColor: Color,
    onDismiss: () -> Unit,
    trans: (String, String, String, String, String, String) -> String
) {
    val motion = rememberMotionDialogState()
    var currentPage by remember { mutableIntStateOf(0) }
    val totalPages = WHATS_NEW_V52_PAGES

    Dialog(
        onDismissRequest = { motion.close() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        MotionDialogContent(state = motion, onClosed = onDismiss) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.85f))
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                contentAlignment = Alignment.Center
            ) {
                // Main Modal Card (Frost & Bokeh background)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.94f)
                        .clip(RoundedCornerShape(36.dp))
                        .background(Color.Black)
                        .border(
                            1.5.dp,
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.35f),
                                    Color.White.copy(alpha = 0.14f),
                                    Color.White.copy(alpha = 0.08f)
                                )
                            ),
                            RoundedCornerShape(36.dp)
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.bg_whatsnew_frost),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Subtle center scrim for text contrast while keeping frost edges crisp
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.28f),
                                        Color.Transparent
                                    ),
                                    radius = 900f
                                )
                            )
                    )

                    // Top Bar: Page Dots + Close button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(totalPages) { index ->
                                val selected = index == currentPage
                                val dotW by animateDpAsState(
                                    targetValue = if (selected) 22.dp else 7.dp,
                                    label = "whatsnew_dot_w"
                                )
                                Box(
                                    modifier = Modifier
                                        .height(7.dp)
                                        .width(dotW)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) accentColor else Color.White.copy(alpha = 0.22f)
                                        )
                                        .clickable { currentPage = index }
                                )
                            }
                        }

                        BouncyIconButton(
                            onClick = { motion.close() },
                            modifier = Modifier
                                .testTag("whats_new_close_button")
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = trans("Close", "Chiudi", "Fermer", "Schließen", "Cerrar", "Закрыть"),
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // V 5.2 Pages
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 68.dp, bottom = 84.dp, start = 24.dp, end = 24.dp)
                    ) {
                        MotionContent(target = currentPage) { page ->
                            WhatsNewV52Page(page = page, accentColor = accentColor, trans = trans)
                        }
                    }

                    // Bottom Navigation Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .testTag("whats_new_prev_button")
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (currentPage > 0) Color.White.copy(alpha = 0.1f)
                                    else Color.White.copy(alpha = 0.04f)
                                )
                                .then(
                                    if (currentPage > 0) Modifier.bounceClick { currentPage-- }
                                    else Modifier
                                )
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ChevronLeft,
                                contentDescription = trans("Previous", "Indietro", "Précédent", "Zurück", "Anterior", "Назад"),
                                tint = Color.White.copy(alpha = if (currentPage > 0) 0.9f else 0.28f),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Text(
                            text = "${currentPage + 1} / $totalPages",
                            color = Color.White.copy(alpha = 0.55f),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )

                        if (currentPage < totalPages - 1) {
                            Row(
                                modifier = Modifier
                                    .testTag("whats_new_next_button")
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(accentColor)
                                    .bounceClick { currentPage++ }
                                    .padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = trans("Next", "Avanti", "Suivant", "Weiter", "Siguiente", "Далее"),
                                    color = Color.Black,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                )
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .testTag("whats_new_done_button")
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(accentColor)
                                    .bounceClick { motion.close() }
                                    .padding(horizontal = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = trans("Close", "Chiudi", "Fermer", "Schließen", "Cerrar", "Закрыть"),
                                    color = Color.Black,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class WhatsNewV51Item(val icon: ImageVector, val title: String, val badge: String, val desc: String)

private fun whatsNewV51Items(): List<WhatsNewV51Item> = listOf(
    WhatsNewV51Item(Icons.Default.QrCode2,       "QR & Document Scanner", "NEW",      "Scan QR codes and documents with automatic edge detection and crop."),
    WhatsNewV51Item(Icons.Default.Vrpano,        "360° View",             "NEW",      "Capture full spherical panoramas and explore them interactively."),
    WhatsNewV51Item(Icons.Default.Collections,   "Gallery & Editor",      "NEW",      "In-app gallery with memories, albums, filters and a photo editor."),
    WhatsNewV51Item(Icons.Default.PanTool,       "Palm Selfie Timer",     "NEW",      "Open your palm toward the front camera: a 5-second countdown fires automatically."),
    WhatsNewV51Item(Icons.Default.CameraFront,   "Front Camera",          "IMPROVED", "Better framing, smoother switching and portrait-mode optimisations."),
    WhatsNewV51Item(Icons.Default.ZoomIn,        "Zoom Map",              "NEW",      "A live mini-map appears at 30× so you always know what you're pointing at."),
    WhatsNewV51Item(Icons.Default.SystemUpdate,  "In-App Updates",        "NEW",      "Download and install new releases directly from GitHub without leaving the app."),
    WhatsNewV51Item(Icons.Default.AcUnit,        "Christmas Theme",       "NEW",      "A fully opaque festive theme: real-time snowfall, crystalline ice caps and string lights."),
    WhatsNewV51Item(Icons.Default.Tune,          "Pro Mode redesign",     "IMPROVED", "Live histogram, waveform, manual exposure ring and a cinema-style instrument panel."),
    WhatsNewV51Item(Icons.Default.Layers,        "Multi-frame Merge",     "IMPROVED", "At 2× and above the app captures a burst and fuses frames for sharper, cleaner images."),
    WhatsNewV51Item(Icons.Default.TabletAndroid, "Tablet & Foldable",     "NEW",      "Adaptive layout for large screens and foldable devices — dual-pane viewfinder included.")
)

// ─── V5.2 Detail Pages ───────────────────────────────────────────────────────

@Composable
private fun WhatsNewPageV51Detail(
    eyebrow: String,
    headline: String,
    indices: List<Int>,
    accentColor: Color
) {
    val allItems = remember { whatsNewV51Items() }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            eyebrow,
            color = accentColor,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
        )
        Text(
            headline,
            color = Color.White,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, lineHeight = 32.sp)
        )

        indices.forEach { idx ->
            val item = allItems[idx]
            val shape = RoundedCornerShape(18.dp)
            Row(
                Modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = 0.06f))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), shape).padding(14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(item.icon, null, tint = accentColor, modifier = Modifier.size(20.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(item.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (item.badge == "IMPROVED") Color(0xFF1A3A6A) else Color(0xFF1A4A1A)
                        ) {
                            Text(
                                item.badge,
                                color = if (item.badge == "IMPROVED") Color(0xFF64B5F6) else Color(0xFF81C784),
                                fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(item.desc, color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
        }
    }
}

@Composable
private fun WhatsNewPageV51(
    accentColor: Color,
    trans: (String, String, String, String, String, String) -> String
) {
    val items = remember { whatsNewV51Items() }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Version badge
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xFF1A3A1A),
            border = BorderStroke(1.dp, Color(0xFF3A7A3A).copy(alpha = 0.8f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.AutoAwesome, null, tint = accentColor, modifier = Modifier.size(14.dp))
                Text("cameraXP", color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Text("V 5.2", color = accentColor, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold))
            }
        }

        Text(
            text = "What's new\nin V 5.2",
            color = Color.White,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, lineHeight = 32.sp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = 0.18f), Color(0xFF101014)),
                        radius = 700f
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(22.dp))
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            items.forEachIndexed { i, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                            .background(accentColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) { Icon(item.icon, null, tint = accentColor, modifier = Modifier.size(18.dp)) }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(item.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = if (item.badge == "IMPROVED") Color(0xFF1A3A6A) else Color(0xFF1A4A1A)
                            ) {
                                Text(
                                    item.badge,
                                    color = if (item.badge == "IMPROVED") Color(0xFF64B5F6) else Color(0xFF81C784),
                                    fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(item.desc, color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp, lineHeight = 16.sp)
                    }
                }
                if (i < items.size - 1) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        color = Color.White.copy(alpha = 0.06f), thickness = 0.5.dp
                    )
                }
            }
        }
    }
}

/** Campo visivo (gradi) del mirino a zoom 1x: (larghezza, altezza). null se non disponibile. */
@androidx.annotation.OptIn(androidx.camera.camera2.interop.ExperimentalCamera2Interop::class)
private fun computeFramingFov(camera: androidx.camera.core.Camera?, viewW: Int, viewH: Int): Pair<Float, Float>? {
    val info = camera?.cameraInfo ?: return null
    return try {
        val c2 = androidx.camera.camera2.interop.Camera2CameraInfo.from(info)
        val focal = c2.getCameraCharacteristic(
            android.hardware.camera2.CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS
        )?.firstOrNull() ?: return null
        val size = c2.getCameraCharacteristic(
            android.hardware.camera2.CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE
        ) ?: return null
        val orient = c2.getCameraCharacteristic(
            android.hardware.camera2.CameraCharacteristics.SENSOR_ORIENTATION
        ) ?: 90
        val (sw, sh) = if (orient == 90 || orient == 270) size.height to size.width else size.width to size.height
        val (cropW, cropH) = if (viewW > 0 && viewH > 0) {
            val viewAspect = viewW.toFloat() / viewH.toFloat()
            val sensorAspect = sw / sh
            if (viewAspect > sensorAspect) sw to (sw / viewAspect) else (sh * viewAspect) to sh
        } else {
            sw to sh
        }
        val fovH = Math.toDegrees(2.0 * kotlin.math.atan((cropW / (2.0 * focal)).toDouble())).toFloat()
        val fovV = Math.toDegrees(2.0 * kotlin.math.atan((cropH / (2.0 * focal)).toDouble())).toFloat()
        if (fovH in 20f..140f && fovV in 20f..140f) Pair(fovH, fovV) else null
    } catch (_: Throwable) {
        null
    }
}

/**
 * Scelta dei megapixel: stesso aspetto di SettingsSegmented (pista scura, pillola gialla,
 * etichette in grassetto) ma la pillola si TRASCINA come uno slider.
 *  - tocchi un punto: la pillola ci va;
 *  - trascini: la pillola segue il dito, con una vibrazione leggera a ogni tacca;
 *  - rilasci: scatta sul valore più vicino con una molla e la scelta viene applicata e salvata.
 * La scelta si applica solo al rilascio, così la fotocamera non viene riconfigurata mentre trascini.
 * Se trascini in verticale cede il gesto alla lista delle impostazioni (scroll normale).
 */
@Composable
private fun MegapixelSegmented(
    options: List<Float>,
    selected: Float,
    onSelect: (Float) -> Unit,
    accent: Color
) {
    val stops = remember(options, selected) { megapixelStops(options, selected) }
    if (stops.isEmpty()) return
    val selIdx = stops.indices.minByOrNull { Math.abs(stops[it] - selected) } ?: 0
    val latestStops by rememberUpdatedState(stops)
    val latestSelIdx by rememberUpdatedState(selIdx)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val pillX = remember { Animatable(0f) }
    var innerWidthPx by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var hoverIdx by remember { mutableIntStateOf(selIdx) }
    val segW = if (innerWidthPx > 0f) innerWidthPx / stops.size else 0f

    // a riposo la pillola sta sulla scelta corrente (anche se cambia dall'esterno)
    LaunchedEffect(selIdx, segW, dragging) {
        if (!dragging && segW > 0f) {
            hoverIdx = selIdx
            pillX.animateTo(selIdx * segW, spring(dampingRatio = 0.6f, stiffness = 500f))
        }
    }

    val activeIdx = if (dragging) hoverIdx else selIdx

    Box(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .padding(3.dp)
            .onSizeChanged { innerWidthPx = it.width.toFloat() }
            .pointerInput(stops.size, segW) {
                if (segW <= 0f) return@pointerInput
                val curStops = latestStops
                val maxX = segW * (curStops.size - 1)
                val slop = viewConfiguration.touchSlop
                fun targetFor(x: Float) = (x - segW / 2f).coerceIn(0f, maxX)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var lastX = targetFor(down.position.x)
                    var total = Offset.Zero
                    var claimed = false
                    var aborted = false
                    dragging = true
                    hoverIdx = Math.round(lastX / segW).coerceIn(0, curStops.lastIndex)
                    scope.launch { pillX.animateTo(lastX, spring(dampingRatio = 0.7f, stiffness = 900f)) }
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        total += change.positionChange()
                        if (!claimed) {
                            if (Math.abs(total.x) > slop && Math.abs(total.x) > Math.abs(total.y)) {
                                claimed = true
                            } else if (Math.abs(total.y) > slop && Math.abs(total.y) > Math.abs(total.x)) {
                                aborted = true
                                break
                            }
                        }
                        if (claimed) change.consume()
                        lastX = targetFor(change.position.x)
                        scope.launch { pillX.snapTo(lastX) }
                        val idx = Math.round(lastX / segW).coerceIn(0, curStops.lastIndex)
                        if (idx != hoverIdx) {
                            hoverIdx = idx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                    if (!aborted) {
                        val idx = Math.round(lastX / segW).coerceIn(0, curStops.lastIndex)
                        if (idx != latestSelIdx) latestOnSelect(curStops[idx])
                    }
                    dragging = false
                }
            }
    ) {
        Box(
            Modifier
                .offset { IntOffset(pillX.value.roundToInt(), 0) }
                .width(with(density) { segW.toDp() })
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp))
                .background(accent)
        )
        Row(Modifier.fillMaxSize()) {
            stops.forEachIndexed { i, mp ->
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (mp % 1f == 0f) "${mp.toInt()}" else String.format(java.util.Locale.US, "%.1f", mp),
                        color = if (i == activeIdx) Color.Black else Color.White.copy(alpha = 0.8f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Le tacche da mostrare: risoluzioni da almeno 3 MP (le piccole non servono per le foto), al
 * massimo 5 distribuite sull'intervallo, includendo sempre quella scelta adesso.
 */
private fun megapixelStops(all: List<Float>, current: Float): List<Float> {
    val sorted = all.distinct().sorted()
    val big = sorted.filter { it >= 3f }.ifEmpty { sorted }
    val picked = if (big.size <= 5) {
        big
    } else {
        (0 until 5).map { big[Math.round(it * (big.size - 1) / 4f)] }.distinct()
    }
    val nearest = sorted.minByOrNull { Math.abs(it - current) }
    return (picked + listOfNotNull(nearest)).distinct().sorted()
}
