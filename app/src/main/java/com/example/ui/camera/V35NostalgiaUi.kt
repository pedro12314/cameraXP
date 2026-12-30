package com.example.ui.camera

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.camera.core.ImageCapture
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Exposure
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Grid3x3
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object V35ClassicTokens {
    val PureBlack = Color(0xFF000000)
    val DeckBlack = Color(0xFF050505)
    val PillDeep = Color(0xFF121212)
    val PillDark = Color(0xFF1A1A1A)
    val PillBorder = Color(0xFF2E2E2E)
    val ZoomBorder = Color(0xFF3A3A3A)
    val ButtonCircleBg = Color(0xFF262626)
    val OverlayScrim = Color(0xCC161513)
    val ZoomBubbleScrim = Color(0x8E121212)
    val OverlayBorder = Color(0x38FFFFFF)
    val BadgeText = Color(0xFFEBD07A)
    val ActiveTabBg = Color(0xFF1E190C)
    val ActiveTabBorder = Color(0xFF604E1F)
    val InactiveTabBorder = Color(0xFF1B1B1B)
    val InactiveTabText = Color(0xFF7D7D7D)
    val StarPillBg = Color(0xFF221D0E)
    val StarPillBorder = Color(0xFF423617)
    val RulerBaseline = Color(0xFF232323)
    val RulerMinorTick = Color(0xFF444444)
    val RulerMajorTick = Color(0xFFD2D2D2)
    val ClassicYellow = Color(0xFFFFD54F)
    val ShutterRing = Color(0xFFB8B8B8)
    val DangerRed = Color(0xFFE53935)
}

data class V35ModeItem(
    val key: String,
    val label: String
)

val V35DefaultModes = listOf(
    V35ModeItem("night", "NIGHT"),
    V35ModeItem("photo", "PHOTO"),
    V35ModeItem("video", "VIDEO"),
    V35ModeItem("pro", "PRO"),
    V35ModeItem("lock", "LOCK"),
    V35ModeItem("slowmo", "SLOW MO"),
    V35ModeItem("timelapse", "TIMELAPSE"),
    V35ModeItem("document", "DOC"),
    V35ModeItem("qr", "QR"),
    V35ModeItem("view360", "360")
)

fun v35ShortLensLabel(raw: String): String {
    val token = raw.trim().substringBefore(' ').uppercase(Locale.US)
    return token.ifEmpty { "W" }
}

fun v35BuildQuickZooms(
    minZoom: Float,
    maxZoom: Float,
    isFrontCamera: Boolean
): List<Float> {
    if (isFrontCamera) {
        return listOf(1f, 2f).filter { it <= maxZoom + 0.05f }.ifEmpty { listOf(1f) }
    }
    val list = mutableListOf<Float>()
    if (minZoom < 0.92f) {
        val roundedMin = (minZoom * 10f).roundToInt() / 10f
        list.add(roundedMin)
    }
    list.add(1f)
    if (maxZoom >= 14.5f) {
        list.add(15f)
    } else if (maxZoom >= 4.5f) {
        list.add(5f)
    } else if (maxZoom >= 1.9f) {
        list.add(2f)
    }
    if (maxZoom >= 49.5f) {
        list.add(50f)
    } else if (maxZoom >= 9.5f && 15f !in list) {
        list.add(10f)
    } else if (maxZoom >= 29.5f) {
        list.add(30f)
    }
    return list.distinctBy { (it * 10f).roundToInt() }
}

fun v35FormatZoom(zoom: Float, alwaysShowDecimalUnderTen: Boolean = false): String {
    return when {
        zoom < 1f -> "${String.format(Locale.US, "%.1f", zoom)}x"
        alwaysShowDecimalUnderTen && zoom < 10f -> "${String.format(Locale.US, "%.1f", zoom)}x"
        zoom < 10f && abs(zoom - zoom.roundToInt()) >= 0.05f -> "${String.format(Locale.US, "%.1f", zoom)}x"
        else -> "${zoom.roundToInt()}x"
    }
}

fun v35PhysicalLensTitle(
    isFrontCamera: Boolean,
    matchedLensLabel: String?,
    zoomRatio: Float,
    maxOpticalZoom: Float
): String {
    if (isFrontCamera) return "FRONT LENS"
    if (zoomRatio > maxOpticalZoom + 1.5f && zoomRatio >= 5f) return "DIGITAL ZOOM"
    return when (matchedLensLabel?.uppercase(Locale.US)) {
        "UW" -> "PHYSICAL ULTRA-WIDE LENS"
        "M" -> "PHYSICAL MACRO LENS"
        "T", "T+" -> "PHYSICAL TELEPHOTO LENS"
        "W" -> "PHYSICAL WIDE LENS"
        else -> if (zoomRatio < 0.92f) "PHYSICAL ULTRA-WIDE LENS" else "PHYSICAL WIDE LENS"
    }
}

@Composable
fun V35TopBar(
    showGrid: Boolean,
    onGridToggle: () -> Unit,
    isVideoLike: Boolean,
    isTorchOn: Boolean,
    flashMode: Int,
    onFlashToggle: () -> Unit,
    showExposureSlider: Boolean,
    onExposureToggle: () -> Unit,
    isFilterActive: Boolean,
    onColorFilterToggle: () -> Unit,
    isStabilizationEnabled: Boolean,
    isLockMode: Boolean,
    onStabilizationToggle: () -> Unit,
    canShowFrontCameraButton: Boolean,
    isFrontCamera: Boolean,
    onFlipCamera: () -> Unit,
    selectedAspectRatio: String,
    onAspectRatioSelect: (String) -> Unit,
    isAiFramingActive: Boolean,
    onAiFramingToggle: () -> Unit,
    onVisualStyleCycle: () -> Unit,
    accentColor: Color = V35ClassicTokens.ClassicYellow,
    onFilterButtonPositioned: (Offset) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showQuickMenu by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(V35ClassicTokens.PureBlack)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onGridToggle,
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .testTag("v35_grid_button")
        ) {
            Icon(
                imageVector = Icons.Default.Grid3x3,
                contentDescription = "Grid",
                tint = if (showGrid) accentColor else Color.White,
                modifier = Modifier.size(23.dp)
            )
        }

        val flashActive = if (isVideoLike) isTorchOn else flashMode != ImageCapture.FLASH_MODE_OFF
        val flashIcon = if (isVideoLike) {
            if (isTorchOn) Icons.Default.FlashOn else Icons.Default.FlashOff
        } else {
            when (flashMode) {
                ImageCapture.FLASH_MODE_ON -> Icons.Default.FlashOn
                ImageCapture.FLASH_MODE_AUTO -> Icons.Default.FlashAuto
                else -> Icons.Default.FlashOff
            }
        }
        IconButton(
            onClick = onFlashToggle,
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .testTag("v35_flash_button")
        ) {
            Icon(
                imageVector = flashIcon,
                contentDescription = "Flash",
                tint = if (flashActive) accentColor else Color.White,
                modifier = Modifier.size(22.dp)
            )
        }

        IconButton(
            onClick = onExposureToggle,
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .testTag("v35_exposure_button")
        ) {
            Icon(
                imageVector = Icons.Default.Exposure,
                contentDescription = "Exposure",
                tint = if (showExposureSlider) accentColor else Color.White,
                modifier = Modifier.size(22.dp)
            )
        }

        IconButton(
            onClick = onColorFilterToggle,
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInRoot()
                    onFilterButtonPositioned(
                        Offset(pos.x + coords.size.width / 2f, pos.y + coords.size.height / 2f)
                    )
                }
                .testTag("v35_filters_button")
        ) {
            Icon(
                imageVector = Icons.Default.BlurOn,
                contentDescription = "Filters",
                tint = if (isFilterActive) accentColor else Color.White,
                modifier = Modifier.size(24.dp)
            )
        }

        if (!isLockMode) {
            IconButton(
                onClick = onStabilizationToggle,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("v35_stabilization_button")
            ) {
                Icon(
                    imageVector = Icons.Default.FilterCenterFocus,
                    contentDescription = "Stabilization",
                    tint = if (isStabilizationEnabled) Color.White else Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 54.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(V35ClassicTokens.StarPillBg)
                    .border(1.dp, V35ClassicTokens.StarPillBorder, RoundedCornerShape(percent = 50))
                    .clickable { showQuickMenu = !showQuickMenu }
                    .padding(horizontal = 15.dp, vertical = 10.dp)
                    .testTag("v35_star_menu_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = "Quick options",
                    tint = accentColor,
                    modifier = Modifier.size(21.dp)
                )
            }

            DropdownMenu(
                expanded = showQuickMenu,
                onDismissRequest = { showQuickMenu = false },
                modifier = Modifier
                    .background(V35ClassicTokens.PillDeep)
                    .border(1.dp, V35ClassicTokens.PillBorder, RoundedCornerShape(10.dp))
            ) {
                if (canShowFrontCameraButton) {
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.FlipCameraAndroid,
                                contentDescription = null,
                                tint = if (isFrontCamera) accentColor else Color.White
                            )
                        },
                        text = {
                            Text(
                                text = if (isFrontCamera) "Rear camera" else "Front camera",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        },
                        onClick = {
                            showQuickMenu = false
                            onFlipCamera()
                        }
                    )
                }

                DropdownMenuItem(
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = if (isAiFramingActive) accentColor else Color.White
                        )
                    },
                    text = {
                        Text(
                            text = if (isAiFramingActive) "Stop AI Framing" else "AI Framing",
                            color = if (isAiFramingActive) accentColor else Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    },
                    onClick = {
                        showQuickMenu = false
                        onAiFramingToggle()
                    }
                )

                HorizontalDivider(color = V35ClassicTokens.PillBorder)

                listOf("3:4", "1:1", "9:16", "Full").forEach { ratio ->
                    val current = selectedAspectRatio == ratio
                    DropdownMenuItem(
                        text = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Ratio $ratio",
                                    color = if (current) accentColor else Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = if (current) FontWeight.Bold else FontWeight.Normal
                                )
                                if (current) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        onClick = {
                            showQuickMenu = false
                            onAspectRatioSelect(ratio)
                        }
                    )
                }

                HorizontalDivider(color = V35ClassicTokens.PillBorder)

                DropdownMenuItem(
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            tint = Color.White
                        )
                    },
                    text = {
                        Text(
                            text = "Switch UI style",
                            color = Color.White,
                            fontSize = 13.sp
                        )
                    },
                    onClick = {
                        showQuickMenu = false
                        onVisualStyleCycle()
                    }
                )
            }
        }
    }
}

@Composable
fun V35CrosshairReticle(
    color: Color = V35ClassicTokens.ClassicYellow.copy(alpha = 0.72f),
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(48.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.25f
        val innerGap = size.minDimension * 0.11f
        val outerExtent = size.minDimension * 0.48f
        val strokePx = 1.dp.toPx()

        drawCircle(
            color = color.copy(alpha = color.alpha * 0.75f),
            radius = radius,
            center = center,
            style = Stroke(width = strokePx)
        )
        drawLine(color, Offset(center.x, center.y - outerExtent), Offset(center.x, center.y - innerGap), strokePx)
        drawLine(color, Offset(center.x, center.y + innerGap), Offset(center.x, center.y + outerExtent), strokePx)
        drawLine(color, Offset(center.x - outerExtent, center.y), Offset(center.x - innerGap, center.y), strokePx)
        drawLine(color, Offset(center.x + innerGap, center.y), Offset(center.x + outerExtent, center.y), strokePx)
        drawCircle(
            color = color,
            radius = 1.6.dp.toPx(),
            center = center
        )
    }
}

@Composable
fun V35StatusBadge(
    modeText: String,
    detailText: String,
    selectedAspectRatio: String,
    onAspectRatioSelect: (String) -> Unit,
    accentColor: Color = V35ClassicTokens.ClassicYellow,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(percent = 50))
                .background(V35ClassicTokens.OverlayScrim)
                .border(0.8.dp, V35ClassicTokens.OverlayBorder, RoundedCornerShape(percent = 50))
                .clickable { expanded = !expanded }
                .padding(horizontal = 13.dp, vertical = 6.dp)
                .testTag("v35_status_badge"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = modeText.uppercase(Locale.US),
                color = V35ClassicTokens.BadgeText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(4.5.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = detailText.uppercase(Locale.US),
                color = V35ClassicTokens.BadgeText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .background(V35ClassicTokens.PillDeep)
                .border(1.dp, V35ClassicTokens.PillBorder, RoundedCornerShape(10.dp))
        ) {
            listOf("3:4", "1:1", "9:16", "Full").forEach { ratio ->
                val current = selectedAspectRatio == ratio
                DropdownMenuItem(
                    text = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ratio,
                                color = if (current) accentColor else Color.White,
                                fontSize = 13.sp,
                                fontWeight = if (current) FontWeight.Bold else FontWeight.Normal
                            )
                            if (current) {
                                Spacer(modifier = Modifier.width(12.dp))
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    onClick = {
                        expanded = false
                        onAspectRatioSelect(ratio)
                    }
                )
            }
        }
    }
}

@Composable
fun V35LensZoomOverlay(
    lensTitle: String,
    zoomRatio: Float,
    accentColor: Color = V35ClassicTokens.ClassicYellow,
    modifier: Modifier = Modifier
) {
    val detailedZoom = v35FormatZoom(zoomRatio, alwaysShowDecimalUnderTen = true)
    val readoutZoom = v35FormatZoom(zoomRatio, alwaysShowDecimalUnderTen = true)

    Column(
        modifier = modifier.padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(percent = 50))
                .background(V35ClassicTokens.OverlayScrim)
                .border(0.8.dp, V35ClassicTokens.OverlayBorder, RoundedCornerShape(percent = 50))
                .padding(horizontal = 12.dp, vertical = 5.dp)
                .testTag("v35_lens_indicator_pill"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = "${lensTitle.uppercase(Locale.US)}  •  $detailedZoom",
                color = Color.White,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.45.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(percent = 50))
                .background(V35ClassicTokens.ZoomBubbleScrim)
                .padding(horizontal = 18.dp, vertical = 8.dp)
                .testTag("v35_zoom_value_pill"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = readoutZoom,
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = (-0.3).sp
            )
        }
    }
}

@Composable
fun V35LensAndZoomRow(
    lenses: List<Pair<String, Float>>,
    selectedLensIndex: Int,
    onSelectLens: (Int, Float) -> Unit,
    quickZooms: List<Float>,
    currentZoom: Float,
    onSelectZoom: (Float) -> Unit,
    accentColor: Color = V35ClassicTokens.ClassicYellow,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(V35ClassicTokens.PureBlack),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
        if (lenses.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(percent = 50))
                    .background(V35ClassicTokens.PillDeep)
                    .border(1.dp, V35ClassicTokens.PillBorder, RoundedCornerShape(percent = 50))
                    .padding(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                lenses.forEachIndexed { idx, (label, zoomVal) ->
                    val selected = idx == selectedLensIndex
                    val shortLabel = v35ShortLensLabel(label)
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 38.dp, minHeight = 32.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(if (selected) accentColor else Color.Transparent)
                            .clickable(enabled = enabled) { onSelectLens(idx, zoomVal) }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                            .testTag("v35_lens_chip_${shortLabel.lowercase(Locale.US)}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = shortLabel,
                            color = if (selected) Color.Black else Color.White.copy(alpha = 0.78f),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            quickZooms.forEach { z ->
                val tolerance = if (z < 2f) 0.08f else z * 0.08f
                val isSelected = abs(currentZoom - z) < tolerance
                val label = v35FormatZoom(z)
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) accentColor else V35ClassicTokens.PillDark)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) accentColor else V35ClassicTokens.ZoomBorder,
                            shape = CircleShape
                        )
                        .clickable(enabled = enabled) { onSelectZoom(z) }
                        .testTag("v35_quick_zoom_${label.replace('.', '_')}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) Color.Black else Color.White.copy(alpha = 0.9f),
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
        }
    }
}

private fun buildRulerStops(minZoom: Float, maxZoom: Float): List<Float> {
    val safeMin = minZoom.coerceAtLeast(0.4f)
    val safeMax = maxZoom.coerceAtLeast(safeMin + 0.5f)
    val anchors = listOf(0.5f, 0.6f, 1f, 2f, 5f, 10f, 15f, 30f, 50f, 100f)
    val stops = mutableListOf(safeMin)
    for (a in anchors) {
        if (a == 2f && safeMax >= 10f) continue // match v3.5 rhythm: 0.6x -> 1x -> 5 -> 10
        if (a > safeMin + 0.09f && a < safeMax - 0.1f) {
            stops.add(a)
        }
    }
    if (safeMax - stops.last() > 0.15f) {
        stops.add(safeMax)
    }
    return stops
}

private fun zoomToRulerUnit(zoom: Float, stops: List<Float>): Float {
    if (stops.size < 2) return 0f
    val clamped = zoom.coerceIn(stops.first(), stops.last())
    for (i in 0 until stops.lastIndex) {
        val a = stops[i]
        val b = stops[i + 1]
        if (clamped <= b || i == stops.lastIndex - 1) {
            val span = (b - a).coerceAtLeast(0.0001f)
            return i + ((clamped - a) / span).coerceIn(0f, 1f)
        }
    }
    return stops.lastIndex.toFloat()
}

private fun rulerUnitToZoom(unit: Float, stops: List<Float>): Float {
    if (stops.size < 2) return stops.firstOrNull() ?: 1f
    val clamped = unit.coerceIn(0f, stops.lastIndex.toFloat())
    val idx = clamped.toInt().coerceAtMost(stops.lastIndex - 1)
    val frac = clamped - idx
    return stops[idx] + (stops[idx + 1] - stops[idx]) * frac
}

private fun rulerStopLabel(value: Float): String {
    return when {
        value < 1f -> "${String.format(Locale.US, "%.1f", value)}x"
        abs(value - 1f) < 0.05f -> "1x"
        abs(value - value.roundToInt()) < 0.05f -> "${value.roundToInt()}"
        else -> String.format(Locale.US, "%.1f", value)
    }
}

@Composable
fun V35ZoomRuler(
    zoomRatio: Float,
    minZoomRatio: Float,
    maxZoomRatio: Float,
    onZoomChange: (Float) -> Unit,
    onDraggingChange: (Boolean) -> Unit,
    accentColor: Color = V35ClassicTokens.ClassicYellow,
    modifier: Modifier = Modifier
) {
    val stops = remember(minZoomRatio, maxZoomRatio) { buildRulerStops(minZoomRatio, maxZoomRatio) }
    val density = LocalDensity.current
    val segmentPx = with(density) { 64.dp.toPx() }
    val subdivisions = 5

    val currentZoomState by rememberUpdatedState(zoomRatio)
    val stopsState by rememberUpdatedState(stops)
    val onZoomChangeState by rememberUpdatedState(onZoomChange)
    val onDraggingChangeState by rememberUpdatedState(onDraggingChange)
    var dragUnit by remember { mutableFloatStateOf(0f) }

    val labelPaint = remember(density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = with(density) { 10.sp.toPx() }
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(V35ClassicTokens.PureBlack)
            .pointerInput(segmentPx) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        dragUnit = zoomToRulerUnit(currentZoomState, stopsState)
                        onDraggingChangeState(true)
                    },
                    onDragEnd = { onDraggingChangeState(false) },
                    onDragCancel = { onDraggingChangeState(false) },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val maxUnit = (stopsState.size - 1).coerceAtLeast(1).toFloat()
                        dragUnit = (dragUnit - dragAmount / segmentPx).coerceIn(0f, maxUnit)
                        onZoomChangeState(rulerUnitToZoom(dragUnit, stopsState))
                    }
                )
            }
            .testTag("v35_zoom_ruler")
    ) {
        val centerX = size.width / 2f
        val baselineY = size.height - 10.dp.toPx()
        val majorTickHeight = 19.dp.toPx()
        val minorTickHeight = 9.dp.toPx()
        val labelY = baselineY - majorTickHeight - 6.dp.toPx()
        val fadeZone = size.width * 0.14f
        val activeUnit = zoomToRulerUnit(zoomRatio, stops)

        drawLine(
            color = V35ClassicTokens.RulerBaseline,
            start = Offset(0f, baselineY),
            end = Offset(size.width, baselineY),
            strokeWidth = 1.dp.toPx()
        )

        val totalTicks = (stops.size - 1) * subdivisions
        for (tick in 0..totalTicks) {
            val unit = tick.toFloat() / subdivisions
            val x = centerX + (unit - activeUnit) * segmentPx
            if (x < -24f || x > size.width + 24f) continue

            val distFromEdge = minOf(x, size.width - x).coerceAtLeast(0f)
            val edgeAlpha = (distFromEdge / fadeZone.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val isMajor = tick % subdivisions == 0

            if (isMajor) {
                val nearCenter = abs(x - centerX) < 3.dp.toPx()
                if (!nearCenter) {
                    drawLine(
                        color = V35ClassicTokens.RulerMajorTick.copy(alpha = 0.85f * edgeAlpha),
                        start = Offset(x, baselineY),
                        end = Offset(x, baselineY - majorTickHeight),
                        strokeWidth = 1.15.dp.toPx()
                    )
                }
                val stopVal = stops[tick / subdivisions]
                labelPaint.color = android.graphics.Color.argb(
                    (205 * edgeAlpha).roundToInt(),
                    208,
                    208,
                    208
                )
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText(rulerStopLabel(stopVal), x, labelY, labelPaint)
                }
            } else {
                drawLine(
                    color = V35ClassicTokens.RulerMinorTick.copy(alpha = 0.9f * edgeAlpha),
                    start = Offset(x, baselineY),
                    end = Offset(x, baselineY - minorTickHeight),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }

        // Fixed center indicator needle
        drawLine(
            color = accentColor,
            start = Offset(centerX, baselineY + 6.dp.toPx()),
            end = Offset(centerX, baselineY - majorTickHeight - 2.dp.toPx()),
            strokeWidth = 2.2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun V35ModeTabsRow(
    modes: List<String>,
    selectedIndex: Int,
    onSelectMode: (Int) -> Unit,
    accentColor: Color = V35ClassicTokens.ClassicYellow,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (selectedIndex - 1).coerceAtLeast(0)
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(V35ClassicTokens.PureBlack)
            .padding(vertical = 8.dp)
    ) {
        val density = LocalDensity.current
        val sidePad = (maxWidth * 0.28f).coerceIn(32.dp, 180.dp)
        val estimatedHalfTabPx = with(density) { 46.dp.toPx().roundToInt() }
        val viewportHalfPx = with(density) { (maxWidth / 2f).toPx().roundToInt() }

        var hasCenteredOnce by remember { mutableStateOf(false) }
        LaunchedEffect(selectedIndex, modes.size) {
            if (selectedIndex in modes.indices) {
                val layoutInfo = listState.layoutInfo
                val visibleItem = layoutInfo.visibleItemsInfo.find { it.index == selectedIndex }
                val targetHalf = (visibleItem?.size ?: (estimatedHalfTabPx * 2)) / 2
                val offset = -(viewportHalfPx - with(density) { sidePad.toPx().roundToInt() } - targetHalf)
                if (!hasCenteredOnce) {
                    listState.scrollToItem(index = selectedIndex, scrollOffset = offset)
                    hasCenteredOnce = true
                } else {
                    listState.animateScrollToItem(index = selectedIndex, scrollOffset = offset)
                }
            }
        }

        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = sidePad),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("v35_mode_tabs_row")
        ) {
            itemsIndexed(modes) { index, mode ->
                val active = index == selectedIndex
                val shape = RoundedCornerShape(16.dp)
                Column(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .clip(shape)
                        .background(if (active) V35ClassicTokens.ActiveTabBg else Color.Transparent)
                        .border(
                            width = 1.dp,
                            color = if (active) accentColor.copy(alpha = 0.48f) else V35ClassicTokens.InactiveTabBorder,
                            shape = shape
                        )
                        .clickable { onSelectMode(index) }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("v35_mode_tab_${mode.lowercase(Locale.US).replace(' ', '_')}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = mode.uppercase(Locale.US),
                        color = if (active) accentColor else V35ClassicTokens.InactiveTabText,
                        fontSize = 13.5.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        letterSpacing = 0.6.sp,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .size(4.5.dp)
                            .clip(CircleShape)
                            .background(if (active) accentColor else Color.Transparent)
                    )
                }
            }
        }
    }
}

@Composable
fun V35ShutterButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    outerSize: Dp = 76.dp,
    innerSize: Dp = 56.dp,
    ringColor: Color = V35ClassicTokens.ShutterRing,
    isVideoLike: Boolean = false,
    isRecording: Boolean = false,
    isProcessing: Boolean = false,
    showCameraGlyph: Boolean = true,
    accentColor: Color = V35ClassicTokens.ClassicYellow,
    modifier: Modifier = Modifier
) {
    val animatedInnerSize by animateDpAsState(
        targetValue = if (isVideoLike && isRecording) 26.dp else innerSize,
        animationSpec = tween(durationMillis = 180),
        label = "v35_shutter_inner_size"
    )
    val animatedCorner by animateDpAsState(
        targetValue = if (isVideoLike && isRecording) 7.dp else innerSize / 2,
        animationSpec = tween(durationMillis = 180),
        label = "v35_shutter_inner_corner"
    )
    val animatedFill by animateColorAsState(
        targetValue = when {
            isVideoLike -> V35ClassicTokens.DangerRed
            else -> Color.White
        },
        animationSpec = tween(durationMillis = 180),
        label = "v35_shutter_fill"
    )
    val effectiveRing = if (isProcessing) accentColor else ringColor

    Box(
        modifier = modifier
            .size(outerSize)
            .clip(CircleShape)
            .border(width = 3.5.dp, color = effectiveRing, shape = CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("v35_shutter_button"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(animatedInnerSize)
                .clip(RoundedCornerShape(animatedCorner))
                .background(animatedFill),
            contentAlignment = Alignment.Center
        ) {
            if (!isVideoLike && showCameraGlyph) {
                V35ShutterCameraGlyph(modifier = Modifier.size(24.dp))
            }
        }
    }
}

@Composable
private fun V35ShutterCameraGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val bodyTop = h * 0.25f
        val bodyHeight = h * 0.62f

        // Camera viewfinder hump
        drawRoundRect(
            color = Color.Black,
            topLeft = Offset(w * 0.30f, h * 0.13f),
            size = Size(w * 0.40f, h * 0.22f),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
        )
        // Camera body
        drawRoundRect(
            color = Color.Black,
            topLeft = Offset(w * 0.08f, bodyTop),
            size = Size(w * 0.84f, bodyHeight),
            cornerRadius = CornerRadius(w * 0.15f, w * 0.15f)
        )
        // Center white lens ring dot with minimalist '+' matching cameraXP v3.5
        val lensCenter = Offset(w * 0.50f, bodyTop + bodyHeight * 0.52f)
        val lensRadius = h * 0.20f
        drawCircle(
            color = Color.White,
            radius = lensRadius,
            center = lensCenter
        )
        val plusHalf = lensRadius * 0.56f
        val plusStroke = (w * 0.08f).coerceAtLeast(1.4f)
        drawLine(
            color = Color.Black,
            start = Offset(lensCenter.x - plusHalf, lensCenter.y),
            end = Offset(lensCenter.x + plusHalf, lensCenter.y),
            strokeWidth = plusStroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.Black,
            start = Offset(lensCenter.x, lensCenter.y - plusHalf),
            end = Offset(lensCenter.x, lensCenter.y + plusHalf),
            strokeWidth = plusStroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun V35BottomShutterDeck(
    lastCapturedPhoto: Bitmap?,
    onGalleryClick: () -> Unit,
    onGalleryPositioned: (Offset) -> Unit,
    onShutterClick: () -> Unit,
    shutterEnabled: Boolean,
    isVideoLike: Boolean,
    isRecording: Boolean,
    isProcessing: Boolean,
    onSettingsClick: () -> Unit,
    settingsEnabled: Boolean,
    accentColor: Color = V35ClassicTokens.ClassicYellow,
    settingsBadge: @Composable BoxScope.() -> Unit = {},
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(V35ClassicTokens.PureBlack)
            .padding(horizontal = 36.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(V35ClassicTokens.ButtonCircleBg)
                .then(
                    if (lastCapturedPhoto != null) {
                        Modifier.border(2.dp, accentColor, CircleShape)
                    } else {
                        Modifier
                    }
                )
                .clickable(enabled = settingsEnabled, onClick = onGalleryClick)
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInRoot()
                    onGalleryPositioned(
                        Offset(
                            x = pos.x + coords.size.width / 2f,
                            y = pos.y + coords.size.height / 2f
                        )
                    )
                }
                .testTag("v35_gallery_button")
        ) {
            if (lastCapturedPhoto != null) {
                Image(
                    bitmap = lastCapturedPhoto.asImageBitmap(),
                    contentDescription = "Open gallery preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Collections,
                    contentDescription = "Gallery",
                    tint = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        V35ShutterButton(
            onClick = onShutterClick,
            enabled = shutterEnabled,
            isVideoLike = isVideoLike,
            isRecording = isRecording,
            isProcessing = isProcessing,
            accentColor = accentColor
        )

        Box(modifier = Modifier.size(48.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .matchParentSize()
                    .clip(CircleShape)
                    .background(V35ClassicTokens.ButtonCircleBg)
                    .clickable(enabled = settingsEnabled, onClick = onSettingsClick)
                    .testTag("settings_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            settingsBadge()
        }
    }
}
