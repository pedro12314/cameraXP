package com.example.ui.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object NostalgiaStyle {
    val PureBlack: Color = Color(0xFF000000)
    val SurfaceDark: Color = Color(0xFF121212)
    val CardDark: Color = Color(0xFF181818)
    val ClassicYellow: Color = Color(0xFFFFD54F)
    val SubtleBorder: Color = Color.White.copy(alpha = 0.22f)

    val TopDeckShape: Shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    val LensContainerShape: Shape = RoundedCornerShape(14.dp)
    val LensItemShape: Shape = RoundedCornerShape(10.dp)
    val ZoomCircleShape: Shape = CircleShape
    val PanelShape: Shape = RoundedCornerShape(16.dp)
}

fun Modifier.nostalgiaTopBar(
    enabled: Boolean,
    accentColor: Color
): Modifier = if (!enabled) this else {
    this
        .fillMaxWidth()
        .clip(RectangleShape)
        .background(NostalgiaStyle.PureBlack, RectangleShape)
        .border(width = 0.5.dp, color = accentColor.copy(alpha = 0.25f), shape = RectangleShape)
        .padding(horizontal = 16.dp, vertical = 10.dp)
}

fun Modifier.nostalgiaBottomDeck(
    enabled: Boolean,
    accentColor: Color,
    shape: Shape = NostalgiaStyle.TopDeckShape
): Modifier = if (!enabled) this else {
    this
        .fillMaxWidth()
        .clip(shape)
        .background(NostalgiaStyle.PureBlack, shape)
        .border(
            width = 1.dp,
            color = accentColor.copy(alpha = 0.35f),
            shape = shape
        )
}

fun Modifier.nostalgiaLensContainer(
    enabled: Boolean
): Modifier = if (!enabled) this else {
    this
        .clip(NostalgiaStyle.LensContainerShape)
        .background(NostalgiaStyle.SurfaceDark, NostalgiaStyle.LensContainerShape)
        .border(width = 1.dp, color = NostalgiaStyle.SubtleBorder, shape = NostalgiaStyle.LensContainerShape)
}

fun Modifier.nostalgiaZoomPill(
    enabled: Boolean,
    selected: Boolean,
    accentColor: Color,
    size: Dp = 38.dp
): Modifier = if (!enabled) this else {
    val bg = if (selected) accentColor else Color.White.copy(alpha = 0.12f)
    val borderColor = if (selected) Color.Transparent else Color.White.copy(alpha = 0.25f)
    this
        .size(size)
        .clip(NostalgiaStyle.ZoomCircleShape)
        .background(color = bg, shape = NostalgiaStyle.ZoomCircleShape)
        .border(width = 1.dp, color = borderColor, shape = NostalgiaStyle.ZoomCircleShape)
}
