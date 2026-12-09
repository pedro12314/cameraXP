package com.example.ui.motion

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

data class ElasticBarItem<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null
)

object ElasticSpecs {
    fun <T> pillGlide(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.62f, stiffness = 460f)

    fun <T> pillFastEdge(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.72f, stiffness = 780f)

    fun <T> pillSlowEdge(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.78f, stiffness = 310f)

    fun <T> pressScale(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.50f, stiffness = 520f)
}

@Composable
fun rememberElasticPressed(): MutableState<Boolean> =
    remember { mutableStateOf(false) }

@Composable
fun <T> ElasticPillBar(
    items: List<ElasticBarItem<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    pillColor: Color = Color(0xFFFFD54F),
    containerColor: Color = Color.Black.copy(alpha = 0.55f),
    borderColor: Color = Color.White.copy(alpha = 0.16f),
    selectedContentColor: Color = Color.Black,
    unselectedContentColor: Color = Color.White.copy(alpha = 0.85f),
    height: Dp = 44.dp,
    inset: Dp = 4.dp,
    content: (@Composable BoxScope.(item: ElasticBarItem<T>, isSelected: Boolean) -> Unit)? = null
) {
    if (items.isEmpty()) return

    val selectedIndex = items.indexOfFirst { it.value == selected }.coerceAtLeast(0)
    val left = remember { Animatable(selectedIndex.toFloat()) }
    val right = remember { Animatable(selectedIndex + 1f) }
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    var barWidthPx by remember { mutableFloatStateOf(0f) }

    val haptic = LocalHapticFeedback.current
    val latestItems by rememberUpdatedState(items)
    val latestSelectedIndex by rememberUpdatedState(selectedIndex)
    val latestOnSelect by rememberUpdatedState(onSelect)

    val stretchScale by animateFloatAsState(
        targetValue = if (dragFraction != null) 1.03f else 1f,
        animationSpec = ElasticSpecs.pressScale(),
        label = "elasticBarStretch"
    )

    LaunchedEffect(selectedIndex, items.size) {
        val targetLeft = selectedIndex.toFloat()
        val targetRight = selectedIndex + 1f
        val movingRight = targetLeft > left.value
        launch {
            left.animateTo(
                targetLeft,
                if (movingRight) ElasticSpecs.pillSlowEdge() else ElasticSpecs.pillFastEdge()
            )
        }
        launch {
            right.animateTo(
                targetRight,
                if (movingRight) ElasticSpecs.pillFastEdge() else ElasticSpecs.pillSlowEdge()
            )
        }
    }

    Box(
        modifier = modifier
            .height(height)
            .elasticPull()
            .graphicsLayer {
                scaleX = stretchScale
                scaleY = if (dragFraction != null) 0.98f else 1f
            }
            .clip(CircleShape)
            .background(containerColor)
            .border(1.dp, borderColor, CircleShape)
            .onSizeChanged { barWidthPx = it.width.toFloat() }
            .pointerInput(items.size) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val count = latestItems.size.coerceAtLeast(1)
                        val w = barWidthPx.coerceAtLeast(1f)
                        val idx = ((offset.x / w) * count).toInt().coerceIn(0, count - 1)
                        dragFraction = idx.toFloat()
                        if (idx != latestSelectedIndex) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnSelect(latestItems[idx].value)
                        }
                    },
                    onDragEnd = { dragFraction = null },
                    onDragCancel = { dragFraction = null },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val count = latestItems.size.coerceAtLeast(1)
                        val w = barWidthPx.coerceAtLeast(1f)
                        val rawIdx = ((change.position.x / w) * count).coerceIn(0f, (count - 1).toFloat())
                        dragFraction = rawIdx
                        val idx = rawIdx.toInt().coerceIn(0, count - 1)
                        if (idx != latestSelectedIndex) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnSelect(latestItems[idx].value)
                        }
                    }
                )
            }
            .padding(inset)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    val count = items.size.coerceAtLeast(1)
                    val cellW = size.width / count
                    val l = (dragFraction ?: left.value) * cellW
                    val r = ((dragFraction?.plus(1f)) ?: right.value) * cellW
                    drawRoundRect(
                        color = pillColor,
                        topLeft = Offset(l, 0f),
                        size = Size((r - l).coerceAtLeast(0f), size.height),
                        cornerRadius = CornerRadius(size.height / 2f)
                    )
                }
        )

        Row(
            modifier = Modifier.matchParentSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val isSelected = item.value == selected
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) selectedContentColor else unselectedContentColor,
                    animationSpec = ElasticSpecs.pillGlide(),
                    label = "elasticItemColor"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .bounceClick(pressedScale = 0.92f) { onSelect(item.value) },
                    contentAlignment = Alignment.Center
                ) {
                    if (content != null) {
                        content(item, isSelected)
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            if (item.icon != null) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = textColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                            }
                            Text(
                                text = item.label,
                                color = textColor,
                                fontSize = 12.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ElasticBarButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    containerColor: Color = Color(0xFFFFD54F),
    contentColor: Color = Color.Black,
    enabled: Boolean = true
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(if (enabled) containerColor else containerColor.copy(alpha = 0.45f))
            .bounceClick(enabled = enabled, pressedScale = 0.91f, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            color = contentColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
