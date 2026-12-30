package com.example.ui.camera

/*
 * ModeFilterTray.kt - tendina di Modalità e Filtri in stile "control tray":
 * vetro scuro (o tema Nostalgia / Opaco / Off / Natale), griglia 3 colonne di tasti tondi (60dp)
 * con etichetta maiuscola 9.5sp sotto.
 * Ha la STESSA firma di ModeAndFilterPanel, quindi la chiamata in CameraScreen resta compatibile.
 *  - all'apertura la tendina scala dal basso con spring e i tasti entrano in sequenza;
 *  - alla chiusura (X, gesto indietro, scelta modalità) scende con spring prima che il parent la rimuova;
 *  - ogni tasto ha il rimbalzo di bounceClick;
 *  - Modalità chiude la tendina scegliendo, Filtri la lascia aperta per provarne più d'uno.
 */

import android.animation.ValueAnimator
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Vrpano
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.example.ui.motion.perfShadow
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.motion.bounceClick
import com.example.ui.theme.XmasCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

val LocalTrayAnchorInRoot = compositionLocalOf<Offset?> { null }
val LocalTrayDismissTrigger = compositionLocalOf { 0 }

private const val TRAY_CASCADE_DELAY_MS = 45L
private const val TRAY_LOW_END_MAX_ANIMATED_TILES = 6

private fun isSystemReducedMotion(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ValueAnimator.areAnimatorsEnabled()) {
        return true
    }
    val scale = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    }.getOrDefault(1f)
    return scale <= 0f
}

private fun isLowEndDevice(context: Context): Boolean {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
    if (am.isLowRamDevice) return true
    val mi = ActivityManager.MemoryInfo()
    am.getMemoryInfo(mi)
    val totalMb = mi.totalMem / (1024L * 1024L)
    val cores = Runtime.getRuntime().availableProcessors()
    return totalMb in 1..3072 || (totalMb in 1..4096 && cores <= 4)
}

private data class TrayMode(val key: String, val label: String, val icon: ImageVector, val selected: Boolean)

private fun normalizeTrayFilterId(raw: String): String {
    val clean = raw.trim().lowercase()
    return when (clean) {
        "", "normale", "normal" -> "normale"
        "b&w", "noir", "noir b/n", "noir b&w" -> "noir"
        "seppia", "sepia" -> "sepia"
        "freddo", "cool", "moody blue", "moody_blue" -> "moody_blue"
        "caldo", "warm", "golden hour", "golden_hour" -> "golden_hour"
        "teal_orange", "teal & orange", "cinema_teal_orange" -> "cinema_teal_orange"
        "blackmagic flat", "blackmagic_flat" -> "blackmagic_flat"
        "log c", "log_c" -> "log_c"
        "film classico", "classic film", "film_classic" -> "film_classic"
        "kodak vision", "kodak_vision" -> "kodak_vision"
        "bleach bypass", "bleach_bypass" -> "bleach_bypass"
        "fuji velvia", "fuji_velvia" -> "fuji_velvia"
        "polaroid vintage", "vintage polaroid", "polaroid_vintage" -> "polaroid_vintage"
        "matrix green", "matrix_green" -> "matrix_green"
        "pastel dream", "pastel_dream" -> "pastel_dream"
        "horror desaturato", "desaturated", "horror_desat" -> "horror_desat"
        "high key", "high_key" -> "high_key"
        "low key", "low_key" -> "low_key"
        "sunset warm", "warm sunset", "sunset_warm" -> "sunset_warm"
        else -> clean.replace(' ', '_')
    }
}

@Composable
fun ModeFilterTray(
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
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    var isClosing by remember { mutableStateOf(false) }
    LaunchedEffect(initialTab) {
        if (!isClosing) selectedTab = initialTab
    }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val anchorInRoot = LocalTrayAnchorInRoot.current
    val dismissTrigger = LocalTrayDismissTrigger.current
    val initialDismissTrigger = remember { dismissTrigger }

    val reduceMotion = remember(context) { isSystemReducedMotion(context) }
    val isLowEnd = remember(context) { isLowEndDevice(context) }

    var trayHostPosInRoot by remember { mutableStateOf(Offset.Zero) }
    var trayHostSize by remember { mutableStateOf(IntSize.Zero) }
    var trayInnerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val originLocalInTray = remember(anchorInRoot, trayHostPosInRoot, trayHostSize) {
        when {
            anchorInRoot != null && trayHostSize.width > 0 -> Offset(
                x = anchorInRoot.x - trayHostPosInRoot.x,
                y = anchorInRoot.y - trayHostPosInRoot.y
            )
            trayHostSize.width > 0 -> Offset(trayHostSize.width * 0.12f, 0f)
            else -> Offset.Zero
        }
    }

    val trayOrigin = remember(originLocalInTray, trayHostSize) {
        if (trayHostSize.width > 0 && trayHostSize.height > 0) {
            TransformOrigin(
                pivotFractionX = (originLocalInTray.x / trayHostSize.width).coerceIn(-0.35f, 1.35f),
                pivotFractionY = (originLocalInTray.y / trayHostSize.height).coerceIn(-0.35f, 1.35f)
            )
        } else {
            TransformOrigin(0.12f, 0f)
        }
    }

    // Entrata sicura: non resta mai bloccata a alpha = 0f se le dimensioni ritardano
    val trayIn = remember(reduceMotion) { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            trayIn.snapTo(1f)
        } else {
            withTimeoutOrNull(120L) {
                snapshotFlow { trayHostSize.width > 0 }.first { it }
            }
            trayIn.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 380f))
        }
    }

    val closeWithSpring: ((() -> Unit)?) -> Unit = { afterClose ->
        if (!isClosing) {
            isClosing = true
            scope.launch {
                if (reduceMotion) {
                    trayIn.snapTo(0f)
                } else {
                    delay(140L)
                    trayIn.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 420f))
                }
                afterClose?.invoke()
                onClose()
            }
        }
    }

    // Chiudi solo su UN NUOVO trigger di chiusura successivo all'apertura
    LaunchedEffect(dismissTrigger) {
        if (dismissTrigger > initialDismissTrigger) {
            closeWithSpring(null)
        }
    }

    BackHandler(enabled = !isClosing) {
        closeWithSpring(null)
    }

    val k = trayIn.value

    val modes = listOf(
        TrayMode(
            "foto",
            t("Photo", "Foto", "Photo", "Foto", "Foto", "Фото"),
            Icons.Default.Camera,
            !isVideoMode && !isProMode && !isNightMode && !isTimelapseMode && !isSlowMoMode && !isLockMode &&
                !isDocumentMode && !isQrMode && !is360Mode
        ),
        TrayMode(
            "video",
            t("Video", "Video", "Vidéo", "Video", "Vídeo", "Видео"),
            Icons.Default.Videocam,
            isVideoMode && !isLockMode
        ),
        TrayMode(
            "document",
            t("Documents", "Documenti", "Documents", "Dokumente", "Documentos", "Документы"),
            Icons.Default.DocumentScanner,
            isDocumentMode
        ),
        TrayMode(
            "qr",
            t("QR Code", "QR Code", "Code QR", "QR-Code", "Código QR", "QR-код"),
            Icons.Default.QrCodeScanner,
            isQrMode
        ),
        TrayMode(
            "view360",
            t("360° View", "360° View", "Vue 360°", "360°-Ansicht", "Vista 360°", "Обзор 360°"),
            Icons.Default.Vrpano,
            is360Mode
        ),
        TrayMode(
            "night",
            t("Night", "Notte", "Nuit", "Nacht", "Noche", "Ночь"),
            Icons.Default.Star,
            isNightMode
        ),
        TrayMode(
            "pro",
            t("Pro", "Pro", "Pro", "Pro", "Pro", "Про"),
            Icons.Default.Tune,
            isProMode
        ),
        TrayMode(
            "lock",
            t("Lock (Horizon)", "Lock (Orizzonte)", "Verrou", "Lock (Horizont)", "Bloqueo", "Фиксация"),
            Icons.Default.Lock,
            isLockMode
        ),
        TrayMode(
            "timelapse",
            t("Timelapse", "Timelapse", "Intervalle", "Zeitraffer", "Lapso", "Таймлапс"),
            Icons.Default.Refresh,
            isTimelapseMode
        ),
        TrayMode(
            "slowmo",
            t("Slow-mo", "Slow-mo", "Ralenti", "Zeitlupe", "Cámara lenta", "Замедленная"),
            Icons.Default.PlayArrow,
            isSlowMoMode
        )
    )

    val filters = ColorFilterEngine.getAvailableFilters()
    val normalizedCurrentFilter = normalizeTrayFilterId(currentFilter)

    val isClassic = visualStyleEffect == "classic" && !isChristmasTheme
    val shape = if (isClassic) NostalgiaStyle.PanelShape else RoundedCornerShape(30.dp)
    val borderBrush = Brush.linearGradient(
        listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.18f))
    )

    val surfaceStyleModifier = when {
        isChristmasTheme && !isClassic -> Modifier
            .perfShadow(elevation = 18.dp, shape = shape)
            .clip(shape)
            .background(XmasCard, shape)
            .christmasCandyCaneBorder(width = 2.dp, shape = shape, stripePeriod = 14.dp)

        isClassic -> Modifier
            .clip(shape)
            .background(NostalgiaStyle.CardDark, shape)
            .border(1.dp, accentColor.copy(alpha = 0.45f), shape)

        visualStyleEffect == "liquid_glass" -> Modifier
            .perfShadow(elevation = 18.dp, shape = shape)
            .liquidGlass(
                shape = shape,
                refractionHeight = 10.dp,
                refractionAmount = 14.dp,
                blurRadius = 16.dp,
                tint = Color(0xFF0E1016).copy(alpha = 0.46f),
                hasDepthEffect = true,
                hazeState = hazeState
            )
            .border(1.dp, borderBrush, shape)

        visualStyleEffect == "opaque" -> Modifier
            .perfShadow(elevation = 18.dp, shape = shape)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF2A2A30), Color(0xFF0C0C10))
                ),
                shape
            )
            .border(1.dp, borderBrush, shape)

        else -> Modifier // "disabled" / off
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF2A2A30).copy(alpha = 0.86f), Color(0xFF0C0C10).copy(alpha = 0.94f))
                ),
                shape
            )
            .border(1.dp, Color.White.copy(alpha = 0.20f), shape)
    }

    val segmentContainerShape = if (isClassic) NostalgiaStyle.LensContainerShape else CircleShape
    val segmentItemShape = if (isClassic) NostalgiaStyle.LensItemShape else CircleShape

    Box(
        modifier = modifier
            .widthIn(max = 340.dp)
            .fillMaxWidth(0.94f)
            .onGloballyPositioned { coords ->
                trayHostPosInRoot = coords.positionInRoot()
                trayHostSize = coords.size
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("mode_filter_tray")
                .graphicsLayer {
                    transformOrigin = trayOrigin
                    val s = if (reduceMotion) 1f else (0.55f + 0.45f * k)
                    scaleX = s
                    scaleY = s
                    alpha = k.coerceIn(0f, 1f)
                }
                .onGloballyPositioned { trayInnerCoords = it }
                .then(surfaceStyleModifier)
                .pointerInput(Unit) {
                    detectTapGestures { /* consuma i tocchi dentro la tendina */ }
                }
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp)
        ) {
        // intestazione: schede Modalità / Filtri + chiudi
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ModeFilterSlider(
                selectedTab = selectedTab,
                modesLabel = t("MODES", "MODALITÀ", "MODES", "MODI", "MODOS", "РЕЖИМЫ"),
                filtersLabel = t("FILTERS", "FILTRI", "FILTRES", "FILTER", "FILTROS", "ФИЛЬТРЫ"),
                accent = accentColor,
                isClassic = isClassic,
                containerShape = segmentContainerShape,
                itemShape = segmentItemShape,
                enabled = !isClosing,
                reduceMotion = reduceMotion,
                onSelect = { tab ->
                    if (!isClosing && tab != selectedTab) {
                        selectedTab = tab
                        onTabChanged(tab)
                    }
                }
            )
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(
                        if (isClassic) NostalgiaStyle.SurfaceDark else Color.White.copy(alpha = 0.10f),
                        CircleShape
                    )
                    .then(
                        if (isClassic) Modifier.border(1.dp, NostalgiaStyle.SubtleBorder, CircleShape) else Modifier
                    )
                    .testTag("tray_close_button")
                    .clickable(enabled = !isClosing) { closeWithSpring(null) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = t("Close", "Chiudi", "Fermer", "Schließen", "Cerrar", "Закрыть"),
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 330.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (selectedTab == 0) {
                modes.chunked(3).forEachIndexed { row, items ->
                    Row(Modifier.fillMaxWidth()) {
                        for (col in 0 until 3) {
                            val m = items.getOrNull(col)
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                if (m != null) {
                                    key(m.key) {
                                        TrayTile(
                                            index = row * 3 + col,
                                            tileKey = "mode_${m.key}",
                                            label = m.label,
                                            selected = m.selected,
                                            accent = accentColor,
                                            isClassic = isClassic,
                                            enabled = !isClosing,
                                            isClosing = isClosing,
                                            reduceMotion = reduceMotion,
                                            isLowEnd = isLowEnd,
                                            originLocalInTray = originLocalInTray,
                                            trayInnerCoords = trayInnerCoords,
                                            trayReady = trayHostSize.width > 0,
                                            modifier = Modifier.testTag("tray_mode_${m.key}"),
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                closeWithSpring { onSelectMode(m.key) }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = m.icon,
                                                contentDescription = m.label,
                                                tint = if (m.selected) accentColor else Color.White.copy(alpha = 0.9f),
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                filters.chunked(3).forEachIndexed { row, items ->
                    Row(Modifier.fillMaxWidth()) {
                        for (col in 0 until 3) {
                            val f = items.getOrNull(col)
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                if (f != null) {
                                    val selected = normalizedCurrentFilter == f.id.lowercase() ||
                                        normalizedCurrentFilter == normalizeTrayFilterId(f.name)
                                    val localizedName = ColorFilterEngine.getLocalizedFilterName(f.id, t)
                                    val swatchBrush = if (f.secondaryColor != null) {
                                        Brush.linearGradient(listOf(f.primaryColor, f.secondaryColor))
                                    } else {
                                        Brush.linearGradient(listOf(f.primaryColor, f.primaryColor))
                                    }
                                    key(f.id) {
                                        TrayTile(
                                            index = row * 3 + col,
                                            tileKey = "filter_${f.id}",
                                            label = localizedName,
                                            selected = selected,
                                            accent = accentColor,
                                            isClassic = isClassic,
                                            enabled = !isClosing,
                                            isClosing = isClosing,
                                            reduceMotion = reduceMotion,
                                            isLowEnd = isLowEnd,
                                            originLocalInTray = originLocalInTray,
                                            trayInnerCoords = trayInnerCoords,
                                            trayReady = trayHostSize.width > 0,
                                            modifier = Modifier.testTag("tray_filter_${f.id}"),
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onSelectFilter(f.id)
                                            }
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .background(swatchBrush)
                                                    .border(
                                                        width = if (selected) 2.dp else 1.dp,
                                                        color = if (selected) accentColor else Color.White.copy(alpha = 0.5f),
                                                        shape = CircleShape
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
        }
        }
    }
}

@Composable
private fun ModeFilterSlider(
    selectedTab: Int,
    modesLabel: String,
    filtersLabel: String,
    accent: Color,
    isClassic: Boolean,
    containerShape: androidx.compose.ui.graphics.Shape,
    itemShape: androidx.compose.ui.graphics.Shape,
    enabled: Boolean,
    reduceMotion: Boolean,
    onSelect: (Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isLight = (0.299f * accent.red + 0.587f * accent.green + 0.114f * accent.blue) > 0.5f
    val selectedTextColor = if (isClassic || isLight) NostalgiaStyle.PureBlack else Color.White
    val unselectedTextColor = Color.White.copy(alpha = 0.75f)

    var dragFraction by remember { mutableStateOf<Float?>(null) }
    var lastHapticTab by remember { mutableIntStateOf(selectedTab) }
    var slotWidthPx by remember { mutableStateOf(0f) }

    val enabledNow by rememberUpdatedState(enabled)
    val selectedNow by rememberUpdatedState(selectedTab)
    val onSelectNow by rememberUpdatedState(onSelect)

    val animatedFraction by animateFloatAsState(
        targetValue = selectedTab.toFloat().coerceIn(0f, 1f),
        animationSpec = if (reduceMotion) spring(stiffness = 10_000f) else spring(dampingRatio = 0.76f, stiffness = 460f),
        label = "mode_filter_slider_thumb"
    )
    val displayFraction = (dragFraction ?: animatedFraction).coerceIn(0f, 1f)

    val itemWidth = 92.dp
    val itemHeight = 28.dp
    val inset = 3.dp

    Box(
        modifier = Modifier
            .clip(containerShape)
            .background(
                if (isClassic) NostalgiaStyle.SurfaceDark else Color.White.copy(alpha = 0.08f),
                containerShape
            )
            .border(
                1.dp,
                if (isClassic) NostalgiaStyle.SubtleBorder else Color.White.copy(alpha = 0.14f),
                containerShape
            )
            .pointerInput(itemWidth, inset) {
                fun fractionAt(xPx: Float): Float {
                    val insetPx = inset.toPx()
                    val halfThumb = (slotWidthPx.takeIf { it > 0f } ?: itemWidth.toPx()) / 2f
                    val travel = (slotWidthPx.takeIf { it > 0f } ?: itemWidth.toPx()).coerceAtLeast(1f)
                    return ((xPx - insetPx - halfThumb) / travel).coerceIn(0f, 1f)
                }
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        if (!enabledNow) return@detectHorizontalDragGestures
                        val f = fractionAt(offset.x)
                        dragFraction = f
                        lastHapticTab = selectedNow
                        val idx = if (f >= 0.5f) 1 else 0
                        if (idx != lastHapticTab) {
                            lastHapticTab = idx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectNow(idx)
                        }
                    },
                    onHorizontalDrag = { change, _ ->
                        if (!enabledNow) return@detectHorizontalDragGestures
                        change.consume()
                        val f = fractionAt(change.position.x)
                        dragFraction = f
                        val idx = if (f >= 0.5f) 1 else 0
                        if (idx != lastHapticTab) {
                            lastHapticTab = idx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectNow(idx)
                        }
                    },
                    onDragEnd = {
                        val f = dragFraction ?: selectedNow.toFloat()
                        val finalIdx = if (f >= 0.5f) 1 else 0
                        dragFraction = null
                        if (enabledNow) onSelectNow(finalIdx)
                    },
                    onDragCancel = {
                        dragFraction = null
                    }
                )
            }
            .padding(inset)
    ) {
        Box(
            modifier = Modifier
                .width(itemWidth * 2)
                .height(itemHeight)
                .onSizeChanged { slotWidthPx = it.width / 2f }
        ) {
            Box(
                modifier = Modifier
                    .width(itemWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = displayFraction * (slotWidthPx.takeIf { it > 0f } ?: itemWidth.toPx())
                    }
                    .background(accent, itemShape)
            )
            Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(itemShape)
                        .testTag("tray_tab_modes")
                        .clickable(
                            enabled = enabled,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(0) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = modesLabel,
                        color = lerp(selectedTextColor, unselectedTextColor, displayFraction),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(itemShape)
                        .testTag("tray_tab_filters")
                        .clickable(
                            enabled = enabled,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(1) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = filtersLabel,
                        color = lerp(unselectedTextColor, selectedTextColor, displayFraction),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun TrayTile(
    index: Int,
    tileKey: String,
    label: String,
    selected: Boolean,
    accent: Color,
    isClassic: Boolean,
    enabled: Boolean,
    isClosing: Boolean,
    reduceMotion: Boolean,
    isLowEnd: Boolean,
    originLocalInTray: Offset,
    trayInnerCoords: LayoutCoordinates?,
    trayReady: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    // Su fascia bassa al massimo 6 tasti animano con ritardo; con animazione ridotta nessun movimento
    val shouldAnimate = !reduceMotion && (!isLowEnd || index < TRAY_LOW_END_MAX_ANIMATED_TILES)
    val p = remember(tileKey, reduceMotion, shouldAnimate) {
        Animatable(if (reduceMotion || !shouldAnimate) 1f else 0f)
    }
    var tileHostCoords by remember(tileKey) { mutableStateOf<LayoutCoordinates?>(null) }

    LaunchedEffect(isClosing, tileKey, reduceMotion, shouldAnimate) {
        if (reduceMotion || !shouldAnimate) {
            if (!isClosing) p.snapTo(1f)
            return@LaunchedEffect
        }
        if (isClosing) {
            if (p.value > 0.01f) {
                p.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 340f))
            } else {
                p.snapTo(0f)
            }
        } else {
            withTimeoutOrNull(150L) {
                snapshotFlow {
                    trayReady && trayInnerCoords?.isAttached == true && tileHostCoords?.isAttached == true
                }.first { it }
            }
            val cappedIndex = index.coerceAtMost(8)
            delay(cappedIndex * 28L)
            p.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 380f))
        }
    }

    val tileBg = when {
        selected -> accent.copy(alpha = 0.24f)
        isClassic -> NostalgiaStyle.SurfaceDark
        else -> Color.White.copy(alpha = 0.08f)
    }
    val tileBorder = when {
        selected -> accent
        isClassic -> NostalgiaStyle.SubtleBorder
        else -> Color.White.copy(alpha = 0.16f)
    }

    Box(
        modifier = modifier
            .width(92.dp)
            .onGloballyPositioned { tileHostCoords = it }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    if (reduceMotion || !shouldAnimate) {
                        scaleX = 1f
                        scaleY = 1f
                        alpha = 1f
                    } else {
                        val tray = trayInnerCoords
                        val tile = tileHostCoords
                        val restCenter = if (
                            tray != null && tile != null &&
                            tray.isAttached && tile.isAttached && tile.size.width > 0
                        ) {
                            runCatching {
                                val topLeft = tray.localPositionOf(tile, Offset.Zero)
                                Offset(topLeft.x + tile.size.width / 2f, topLeft.y + tile.size.height / 2f)
                            }.getOrNull()
                        } else null

                        val t = p.value
                        if (restCenter != null) {
                            val fromX = originLocalInTray.x - restCenter.x
                            val fromY = originLocalInTray.y - restCenter.y
                            translationX = fromX * (1f - t)
                            translationY = fromY * (1f - t)
                        } else {
                            translationX = 0f
                            translationY = 0f
                        }
                        val s = 0.35f + 0.65f * t
                        scaleX = s
                        scaleY = s
                        alpha = t.coerceIn(0f, 1f)
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(tileBg, CircleShape)
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = tileBorder,
                        shape = CircleShape
                    )
                    .bounceClick(enabled = enabled, onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                content()
            }
            Text(
                text = label.uppercase(),
                color = if (selected) accent else Color.White.copy(alpha = 0.85f),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
                lineHeight = 11.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
