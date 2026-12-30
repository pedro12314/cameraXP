package com.example.ui.camera

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import com.example.ui.motion.perfShadow
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.motion.SlidingSelector
import com.example.ui.motion.bounceClick
import com.example.ui.theme.XmasCard
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow

@Composable
fun VerticalLiquidGlassZoomSlider(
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
    val isClassic = visualStyleEffect == "classic"

    val minZ by rememberUpdatedState(minZoomRatio)
    val maxZ by rememberUpdatedState(maxZoomRatio)
    val onZoom by rememberUpdatedState(onZoomChange)
    val onDrag by rememberUpdatedState(onDraggingChange)

    fun toFraction(z: Float): Float {
        val lo = minZ
        val hi = maxZ.coerceAtLeast(lo + 0.01f)
        return (ln(z.coerceIn(lo, hi) / lo) / ln(hi / lo)).coerceIn(0f, 1f)
    }

    fun toZoom(f: Float): Float {
        val lo = minZ
        val hi = maxZ.coerceAtLeast(lo + 0.01f)
        return (lo * (hi / lo).toDouble().pow(f.toDouble()).toFloat()).coerceIn(lo, hi)
    }

    var pressed by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var stretchTarget by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(zoomRatio, pressed, minZoomRatio, maxZoomRatio) {
        if (!pressed) {
            dragFraction = toFraction(zoomRatio)
        }
    }

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 1.18f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f),
        label = "v_zoom_thumb_press"
    )
    val stretch by animateFloatAsState(
        targetValue = stretchTarget,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "v_zoom_thumb_stretch"
    )

    LaunchedEffect(dragFraction, pressed) {
        if (pressed) {
            kotlinx.coroutines.delay(90)
            stretchTarget = 0f
        }
    }

    val haptic = LocalHapticFeedback.current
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
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val trackW = 10.dp
    val thumbW = 44.dp
    val thumbH = 52.dp
    val pill = if (isClassic) RoundedCornerShape(10.dp) else RoundedCornerShape(percent = 50)

    BoxWithConstraints(
        modifier = modifier
            .width(48.dp)
            .testTag("tablet_vertical_zoom_slider")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val thumbPx = thumbH.toPx()
                    val span = (size.height - thumbPx).coerceAtLeast(1f)
                    // Top = max zoom (fraction 1f), Bottom = min zoom (fraction 0f)
                    fun fractionAt(y: Float) = (1f - ((y - thumbPx / 2f) / span)).coerceIn(0f, 1f)

                    pressed = true
                    onDrag?.invoke(true)
                    dragFraction = fractionAt(down.position.y)
                    val initialZ = toZoom(dragFraction)
                    triggerHapticMilestone(initialZ)
                    onZoom(initialZ)
                    drag(down.id) { change ->
                        change.consume()
                        stretchTarget = (abs(change.positionChange().y) / 14f).coerceIn(0f, 1f)
                        dragFraction = fractionAt(change.position.y)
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
        val heightPx = constraints.maxHeight.toFloat()
        val thumbPx = with(density) { thumbH.toPx() }
        val spanPx = (heightPx - thumbPx).coerceAtLeast(1f)
        val thumbTopPx = ((1f - dragFraction) * spanPx).coerceIn(0f, spanPx)
        val effectiveThumbW = thumbW * pressScale
        val effectiveThumbH = thumbH * (1f + stretch * 0.25f) * pressScale

        // Vertical track rising from bottom
        Box(
            modifier = Modifier
                .width(trackW)
                .fillMaxHeight()
                .align(Alignment.Center)
                .clip(pill)
                .background(Color.White.copy(alpha = 0.30f))
        ) {
            val fillFraction = dragFraction.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(fillFraction)
                    .align(Alignment.BottomCenter)
                    .background(accentColor)
            )
        }

        // Thumb capsule
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset {
                    IntOffset(
                        x = 0,
                        y = (thumbTopPx + (thumbPx - with(density) { effectiveThumbH.toPx() }) / 2f).toInt()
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
                        else -> Modifier
                            .clip(pill)
                            .background(Color.White.copy(alpha = 0.92f))
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${String.format(java.util.Locale.US, "%.1f", zoomRatio)}x",
                color = if (isOpaque || visualStyleEffect == "disabled") Color.Black else Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(
                    shadow = if (isOpaque || visualStyleEffect == "disabled") {
                        null
                    } else {
                        Shadow(
                            color = Color.Black.copy(alpha = 0.45f),
                            offset = Offset(0f, 1f),
                            blurRadius = 3f
                        )
                    }
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
fun BoxScope.TabletFloatingCameraDeck(
    deckOnLeft: Boolean,
    onToggleDeckSide: () -> Unit,
    isCompactHeight: Boolean,
    podModifier: Modifier,
    accentColor: Color,
    visualStyleEffect: String,
    isChristmasTheme: Boolean,
    isProMode: Boolean,
    hazeState: dev.chrisbanes.haze.HazeState?,
    isModeActive: Boolean,
    isFilterActive: Boolean,
    onModeAnchorPositioned: (Offset) -> Unit,
    onFilterAnchorPositioned: (Offset) -> Unit,
    onModeClick: () -> Unit,
    onFilterClick: () -> Unit,
    lensPills: List<Pair<String, Float>>,
    currentSelectedLensIdx: Int,
    onSelectLens: (Int, Float) -> Unit,
    zoomRatio: Float,
    minZoomRatio: Float,
    maxZoomRatio: Float,
    showZoomPresets: Boolean,
    onZoomChange: (Float) -> Unit,
    onZoomDraggingChange: (Boolean) -> Unit,
    onZoom15x: () -> Unit,
    onZoom50x: () -> Unit,
    canShowFrontCameraButton: Boolean,
    isFrontCamera: Boolean,
    isFlipEnabled: Boolean,
    onFlipCamera: () -> Unit,
    isSettingsActive: Boolean,
    isSettingsEnabled: Boolean,
    onSettingsClick: () -> Unit,
    settingsBadge: @Composable BoxScope.() -> Unit,
    lastCapturedPhoto: Bitmap?,
    isGalleryEnabled: Boolean,
    onGalleryClick: () -> Unit,
    onGalleryPositioned: (Offset) -> Unit,
    topBarContent: @Composable (Modifier) -> Unit,
    aboveTopBarBanner: @Composable () -> Unit,
    shutterContent: @Composable () -> Unit,
    trans: (String, String, String, String, String, String) -> String
) {
    val isClassic = visualStyleEffect == "classic" && !isProMode && !isChristmasTheme
    val deckWidth = 304.dp
    val zoomSliderHeight = if (isCompactHeight) 168.dp else 196.dp

    // 1. Floating Pod + TopControlsBar right above it (BottomEnd by default, BottomStart if swapped)
    Column(
        modifier = Modifier
            .align(if (deckOnLeft) Alignment.BottomStart else Alignment.BottomEnd)
            .navigationBarsPadding()
            .displayCutoutPadding()
            .padding(
                start = if (deckOnLeft) 16.dp else 0.dp,
                end = if (deckOnLeft) 0.dp else 16.dp,
                bottom = 16.dp
            )
            .width(deckWidth),
        horizontalAlignment = if (deckOnLeft) Alignment.Start else Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        aboveTopBarBanner()

        topBarContent(Modifier.fillMaxWidth())

        Box(
            modifier = podModifier
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Top row inside pod: Lens pills + Filters + Modes (Modalità at outer top corner)
                val lensSelectorBlock: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .then(
                                when {
                                    isClassic -> Modifier.nostalgiaLensContainer(enabled = true)
                                    else -> Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.04f))
                                            ),
                                            RoundedCornerShape(12.dp)
                                        )
                                        .then(
                                            if (isChristmasTheme) {
                                                Modifier.christmasCandyCaneBorder(
                                                    width = 1.5.dp,
                                                    shape = RoundedCornerShape(12.dp),
                                                    stripePeriod = 10.dp
                                                )
                                            } else {
                                                Modifier.border(
                                                    1.dp,
                                                    Brush.verticalGradient(
                                                        listOf(Color.White.copy(alpha = 0.40f), Color.White.copy(alpha = 0.10f))
                                                    ),
                                                    RoundedCornerShape(12.dp)
                                                )
                                            }
                                        )
                                }
                            )
                            .padding(if (isClassic) 3.dp else 2.dp)
                    ) {
                        SlidingSelector(
                            count = lensPills.size,
                            selectedIndex = currentSelectedLensIdx,
                            onSelect = { idx -> onSelectLens(idx, lensPills[idx].second) },
                            pillColor = if (isClassic) accentColor else accentColor.copy(alpha = 0.90f),
                            itemWidth = if (lensPills.any { it.first.length > 3 }) 42.dp else 34.dp,
                            itemHeight = 30.dp,
                            cornerRadius = 10.dp
                        ) { idx, isSelected ->
                            Text(
                                text = lensPills[idx].first,
                                maxLines = 1,
                                softWrap = false,
                                color = if (isSelected) NostalgiaStyle.PureBlack else Color.White,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = if (isProMode) FontFamily.Monospace else FontFamily.Default,
                                    fontSize = 11.sp
                                )
                            )
                        }
                    }
                }

                val filterCircleButton: @Composable () -> Unit = {
                    ShapedButtonSnowWrapper(
                        enabled = isChristmasTheme,
                        contour = ButtonSnowContour.CIRCLE,
                        maxSnowHeight = 6.5.dp,
                        seed = 102,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("tablet_filters_button")
                                .onGloballyPositioned { coords ->
                                    val pos = coords.positionInRoot()
                                    onFilterAnchorPositioned(
                                        Offset(pos.x + coords.size.width / 2f, pos.y + coords.size.height / 2f)
                                    )
                                }
                                .clip(CircleShape)
                                .clickable(onClick = onFilterClick)
                                .tabletCircleStyle(
                                    isActive = isFilterActive,
                                    accentColor = accentColor,
                                    visualStyleEffect = visualStyleEffect,
                                    isChristmasTheme = isChristmasTheme,
                                    isProMode = isProMode,
                                    hazeState = hazeState
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = trans("Color Filters", "Filtri Colore", "Filtres Couleur", "Farbfilter", "Filtros Color", "Цветовые фильтры"),
                                tint = when {
                                    isClassic && isFilterActive -> NostalgiaStyle.PureBlack
                                    isFilterActive -> accentColor
                                    else -> Color.White
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                val modeCircleButton: @Composable () -> Unit = {
                    ShapedButtonSnowWrapper(
                        enabled = isChristmasTheme,
                        contour = ButtonSnowContour.CIRCLE,
                        maxSnowHeight = 7.dp,
                        seed = 101,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("tablet_modes_button")
                                .onGloballyPositioned { coords ->
                                    val pos = coords.positionInRoot()
                                    onModeAnchorPositioned(
                                        Offset(pos.x + coords.size.width / 2f, pos.y + coords.size.height / 2f)
                                    )
                                }
                                .clip(CircleShape)
                                .clickable(onClick = onModeClick)
                                .tabletCircleStyle(
                                    isActive = isModeActive,
                                    accentColor = accentColor,
                                    visualStyleEffect = visualStyleEffect,
                                    isChristmasTheme = isChristmasTheme,
                                    isProMode = isProMode,
                                    hazeState = hazeState
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Camera,
                                contentDescription = trans("Modes", "Modalità", "Modes", "Modi", "Modos", "Режимы"),
                                tint = when {
                                    isClassic && isModeActive -> NostalgiaStyle.PureBlack
                                    isModeActive -> accentColor
                                    else -> Color.White
                                },
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (deckOnLeft) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            modeCircleButton()
                            filterCircleButton()
                        }
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                            lensSelectorBlock()
                        }
                    } else {
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            lensSelectorBlock()
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filterCircleButton()
                            modeCircleButton()
                        }
                    }
                }

                // Body 3-column grid: (Utility: Flip/Settings/Gallery) + (50x/15x/Shutter/AI) + (Vertical Zoom)
                val utilityColumn: @Composable () -> Unit = {
                    Column(
                        modifier = Modifier.height(zoomSliderHeight),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (canShowFrontCameraButton) {
                            ShapedButtonSnowWrapper(
                                enabled = isChristmasTheme,
                                contour = ButtonSnowContour.CIRCLE,
                                maxSnowHeight = 6.5.dp,
                                seed = 105,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("tablet_flip_camera_button")
                                        .bounceClick(enabled = isFlipEnabled, onClick = onFlipCamera)
                                        .tabletCircleStyle(
                                            isActive = isFrontCamera,
                                            accentColor = accentColor,
                                            visualStyleEffect = visualStyleEffect,
                                            isChristmasTheme = isChristmasTheme,
                                            isProMode = isProMode,
                                            hazeState = hazeState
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
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.size(44.dp))
                        }

                        // Settings ("imp")
                        Box(modifier = Modifier.size(46.dp)) {
                            ShapedButtonSnowWrapper(
                                enabled = isChristmasTheme,
                                contour = ButtonSnowContour.CIRCLE,
                                maxSnowHeight = 7.dp,
                                seed = 104,
                                modifier = Modifier.matchParentSize()
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("settings_button")
                                        .bounceClick(enabled = isSettingsEnabled, onClick = onSettingsClick)
                                        .tabletCircleStyle(
                                            isActive = isSettingsActive,
                                            accentColor = accentColor,
                                            visualStyleEffect = visualStyleEffect,
                                            isChristmasTheme = isChristmasTheme,
                                            isProMode = isProMode,
                                            hazeState = hazeState
                                        )
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = trans("Settings", "Impostazioni", "Paramètres", "Einstellungen", "Ajustes", "Настройки"),
                                        tint = when {
                                            isClassic && isSettingsActive -> NostalgiaStyle.PureBlack
                                            isSettingsActive -> accentColor
                                            else -> Color.White
                                        }
                                    )
                                }
                            }
                            settingsBadge()
                        }

                        // Gallery ("gallery")
                        if (lastCapturedPhoto != null) {
                            ShapedButtonSnowWrapper(
                                enabled = isChristmasTheme,
                                contour = ButtonSnowContour.CIRCLE,
                                maxSnowHeight = 7.dp,
                                seed = 103,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("tablet_gallery_button")
                                        .bounceClick(enabled = isGalleryEnabled, onClick = onGalleryClick)
                                        .clip(CircleShape)
                                        .then(
                                            if (isChristmasTheme) {
                                                Modifier.christmasCandyCaneBorder(width = 2.dp, shape = CircleShape, stripePeriod = 10.dp)
                                            } else {
                                                Modifier.border(2.dp, accentColor, CircleShape)
                                            }
                                        )
                                        .onGloballyPositioned { coordinates ->
                                            val p = coordinates.positionInRoot()
                                            val s = coordinates.size
                                            onGalleryPositioned(Offset(p.x + s.width / 2f, p.y + s.height / 2f))
                                        }
                                ) {
                                    Image(
                                        bitmap = lastCapturedPhoto.asImageBitmap(),
                                        contentDescription = trans("Open gallery preview", "Apri anteprima galleria", "Ouvrir l'aperçu", "Galerie öffnen", "Abrir galería", "Открыть галерею"),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        } else {
                            ShapedButtonSnowWrapper(
                                enabled = isChristmasTheme,
                                contour = ButtonSnowContour.CIRCLE,
                                maxSnowHeight = 7.dp,
                                seed = 103,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("tablet_gallery_button")
                                        .bounceClick(onClick = onGalleryClick)
                                        .tabletCircleStyle(
                                            isActive = false,
                                            accentColor = accentColor,
                                            visualStyleEffect = visualStyleEffect,
                                            isChristmasTheme = isChristmasTheme,
                                            isProMode = isProMode,
                                            hazeState = hazeState
                                        )
                                        .onGloballyPositioned { coordinates ->
                                            val p = coordinates.positionInRoot()
                                            val s = coordinates.size
                                            onGalleryPositioned(Offset(p.x + s.width / 2f, p.y + s.height / 2f))
                                        }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Collections,
                                        contentDescription = trans("Gallery", "Galleria", "Galerie", "Galerie", "Galería", "Галерея"),
                                        tint = Color.White.copy(alpha = 0.72f)
                                    )
                                }
                            }
                        }
                    }
                }

                val centerCaptureColumn: @Composable () -> Unit = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 4.dp else 6.dp)
                    ) {
                        if (showZoomPresets) {
                            TabletZoomPresetChip(
                                label = "50x",
                                isActive = abs(zoomRatio - 50f) < 1.5f,
                                accentColor = accentColor,
                                isClassic = isClassic,
                                isChristmasTheme = isChristmasTheme,
                                onClick = onZoom50x,
                                testTag = "tablet_zoom_50x"
                            )
                            TabletZoomPresetChip(
                                label = "15x",
                                isActive = abs(zoomRatio - 15f) < 0.8f,
                                accentColor = accentColor,
                                isClassic = isClassic,
                                isChristmasTheme = isChristmasTheme,
                                onClick = onZoom15x,
                                testTag = "tablet_zoom_15x"
                            )
                        }

                        shutterContent()
                    }
                }

                val verticalZoomColumn: @Composable () -> Unit = {
                    VerticalLiquidGlassZoomSlider(
                        zoomRatio = zoomRatio,
                        minZoomRatio = minZoomRatio,
                        maxZoomRatio = maxZoomRatio,
                        accentColor = accentColor,
                        visualStyleEffect = visualStyleEffect,
                        onZoomChange = onZoomChange,
                        onDraggingChange = onZoomDraggingChange,
                        modifier = Modifier.height(zoomSliderHeight)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    if (deckOnLeft) {
                        verticalZoomColumn()
                        centerCaptureColumn()
                        utilityColumn()
                    } else {
                        utilityColumn()
                        centerCaptureColumn()
                        verticalZoomColumn()
                    }
                }
            }
        }
    }

    // 2. "Cambio lato" switch-side button in the opposite bottom corner
    ShapedButtonSnowWrapper(
        enabled = isChristmasTheme,
        contour = ButtonSnowContour.CIRCLE,
        maxSnowHeight = 7.dp,
        seed = 112,
        modifier = Modifier
            .align(if (deckOnLeft) Alignment.BottomEnd else Alignment.BottomStart)
            .navigationBarsPadding()
            .displayCutoutPadding()
            .padding(
                start = if (deckOnLeft) 0.dp else 18.dp,
                end = if (deckOnLeft) 18.dp else 0.dp,
                bottom = 18.dp
            )
            .size(48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .testTag("tablet_swap_side_button")
                .bounceClick(onClick = onToggleDeckSide)
                .tabletCircleStyle(
                    isActive = deckOnLeft,
                    accentColor = accentColor,
                    visualStyleEffect = visualStyleEffect,
                    isChristmasTheme = isChristmasTheme,
                    isProMode = isProMode,
                    hazeState = hazeState
                )
        ) {
            Icon(
                imageVector = Icons.Default.SwapHoriz,
                contentDescription = trans(
                    "Switch control side",
                    "Cambio lato controlli",
                    "Changer de côté",
                    "Seite wechseln",
                    "Cambiar de lado",
                    "Сменить сторону"
                ),
                tint = when {
                    isClassic && deckOnLeft -> NostalgiaStyle.PureBlack
                    deckOnLeft -> accentColor
                    else -> Color.White
                },
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun TabletZoomPresetChip(
    label: String,
    isActive: Boolean,
    accentColor: Color,
    isClassic: Boolean,
    isChristmasTheme: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val shape = if (isClassic) RoundedCornerShape(10.dp) else RoundedCornerShape(12.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .widthIn(min = 54.dp)
            .height(28.dp)
            .testTag(testTag)
            .clip(shape)
            .clickable(onClick = onClick)
            .background(
                when {
                    isClassic && isActive -> Brush.verticalGradient(listOf(accentColor, accentColor))
                    isClassic -> Brush.verticalGradient(listOf(NostalgiaStyle.SurfaceDark, NostalgiaStyle.SurfaceDark))
                    isActive -> Brush.verticalGradient(listOf(accentColor.copy(alpha = 0.90f), accentColor.copy(alpha = 0.72f)))
                    else -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.06f)))
                },
                shape
            )
            .then(
                if (isChristmasTheme) {
                    Modifier.christmasCandyCaneBorder(width = 1.4.dp, shape = shape, stripePeriod = 10.dp)
                } else {
                    Modifier.border(
                        1.dp,
                        if (isActive) accentColor else Color.White.copy(alpha = 0.30f),
                        shape
                    )
                }
            )
            .padding(horizontal = 12.dp)
    ) {
        Text(
            text = label,
            color = if (isActive) NostalgiaStyle.PureBlack else Color.White,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )
        )
    }
}

@Composable
private fun Modifier.tabletCircleStyle(
    isActive: Boolean,
    accentColor: Color,
    visualStyleEffect: String,
    isChristmasTheme: Boolean,
    isProMode: Boolean,
    hazeState: dev.chrisbanes.haze.HazeState?
): Modifier = when {
    isProMode -> this
        .clip(CircleShape)
        .background(Brush.verticalGradient(listOf(ProMetalTop, ProMetalBottom)))
        .border(1.dp, if (isActive) accentColor else ProMetalRim, CircleShape)
    visualStyleEffect == "liquid_glass" -> this.liquidGlassCircleButton(
        isActive = isActive,
        activeColor = accentColor,
        hazeState = hazeState
    )
    isChristmasTheme -> this
        .clip(CircleShape)
        .background(if (isActive) accentColor.copy(alpha = 0.28f) else XmasCard, CircleShape)
        .christmasCandyCaneBorder(width = 1.8.dp, shape = CircleShape, stripePeriod = 10.dp)
    visualStyleEffect == "classic" -> this
        .clip(CircleShape)
        .background(if (isActive) accentColor else NostalgiaStyle.SurfaceDark, CircleShape)
        .border(1.dp, if (isActive) Color.Transparent else NostalgiaStyle.SubtleBorder, CircleShape)
    else -> this
        .clip(CircleShape)
        .background(if (isActive) accentColor.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.14f), CircleShape)
        .border(1.dp, if (isActive) accentColor else Color.White.copy(alpha = 0.25f), CircleShape)
}
