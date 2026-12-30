package com.example.ui.camera

// =============================================================================
//  EDITOR INTERATTIVO DI RITAGLIO E CENTRATURA (avatar 1:1 circolare / banner 3:1)
//  Supporta pan, pinch-to-zoom e slider zoom per centrare con precisione su
//  telefono ed emulatore. Restituisce un RectF normalizzato [0..1] rispetto alla
//  bitmap sorgente orientata.
// =============================================================================

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.motion.bounceClick

@Composable
internal fun ProfileImageCropDialog(
    bitmap: Bitmap,
    isBanner: Boolean,
    accentColor: Color,
    busy: Boolean,
    trans: (String, String, String, String, String, String) -> String,
    onCancel: () -> Unit,
    onConfirm: (RectF) -> Unit
) {
    val imgW = bitmap.width.coerceAtLeast(1).toFloat()
    val imgH = bitmap.height.coerceAtLeast(1).toFloat()
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val targetAspect = if (isBanner) 3f else 1f
    val onAccent = if (accentColor.luminance() > 0.55f) Color.Black else Color.White

    var zoom by remember(bitmap, isBanner) { mutableFloatStateOf(1f) }
    var panX by remember(bitmap, isBanner) { mutableFloatStateOf(0f) }
    var panY by remember(bitmap, isBanner) { mutableFloatStateOf(0f) }

    Dialog(
        onDismissRequest = { if (!busy) onCancel() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("profile_crop_cancel_top")
                        .bounceClick(enabled = !busy, onClick = onCancel),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = trans("Cancel", "Annulla", "Annuler", "Abbrechen", "Cancelar", "Отмена"),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Text(
                    text = if (isBanner) {
                        trans(
                            "Crop banner",
                            "Ritaglia banner",
                            "Recadrer la bannière",
                            "Banner zuschneiden",
                            "Recortar banner",
                            "Кадрировать баннер"
                        )
                    } else {
                        trans(
                            "Crop photo",
                            "Ritaglia foto",
                            "Recadrer la photo",
                            "Foto zuschneiden",
                            "Recortar foto",
                            "Кадрировать фото"
                        )
                    },
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("profile_crop_reset_button")
                        .bounceClick(enabled = !busy) {
                            zoom = 1f
                            panX = 0f
                            panY = 0f
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = trans("Reset", "Reimposta", "Réinitialiser", "Zurücksetzen", "Restablecer", "Сбросить"),
                        tint = Color.White.copy(alpha = if (zoom != 1f || panX != 0f || panY != 0f) 0.92f else 0.42f),
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            // Interactive crop stage
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val density = LocalDensity.current
                val stageW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                val stageH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                val marginPx = with(density) { 24.dp.toPx() }

                val availW = (stageW - marginPx * 2f).coerceAtLeast(1f)
                val availH = (stageH - marginPx * 2f).coerceAtLeast(1f)
                val boxW: Float
                val boxH: Float
                if (availW / availH > targetAspect) {
                    boxH = availH
                    boxW = boxH * targetAspect
                } else {
                    boxW = availW
                    boxH = boxW / targetAspect
                }

                // Scale so the image tightly covers the crop box at zoom = 1f
                val baseScale = maxOf(boxW / imgW, boxH / imgH)
                val dispW = imgW * baseScale * zoom
                val dispH = imgH * baseScale * zoom
                val maxPanX = ((dispW - boxW) / 2f).coerceAtLeast(0f)
                val maxPanY = ((dispH - boxH) / 2f).coerceAtLeast(0f)

                val clampedPanX = panX.coerceIn(-maxPanX, maxPanX)
                val clampedPanY = panY.coerceIn(-maxPanY, maxPanY)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(0.dp))
                        .pointerInput(boxW, boxH, imgW, imgH) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                val nextZoom = (zoom * gestureZoom).coerceIn(1f, 5f)
                                val nextDispW = imgW * baseScale * nextZoom
                                val nextDispH = imgH * baseScale * nextZoom
                                val nextMaxX = ((nextDispW - boxW) / 2f).coerceAtLeast(0f)
                                val nextMaxY = ((nextDispH - boxH) / 2f).coerceAtLeast(0f)
                                zoom = nextZoom
                                panX = (panX + pan.x).coerceIn(-nextMaxX, nextMaxX)
                                panY = (panY + pan.y).coerceIn(-nextMaxY, nextMaxY)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val imgWdp = with(density) { (imgW * baseScale).toDp() }
                    val imgHdp = with(density) { (imgH * baseScale).toDp() }

                    Image(
                        bitmap = imageBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .size(imgWdp, imgHdp)
                            .graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                                translationX = clampedPanX
                                translationY = clampedPanY
                            }
                    )

                    // Dimmed mask with transparent cutout matching the saved crop shape
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val left = (size.width - boxW) / 2f
                        val top = (size.height - boxH) / 2f
                        val holeRect = Rect(left, top, left + boxW, top + boxH)
                        val corner = if (isBanner) 10.dp.toPx() else boxW / 2f

                        val overlayPath = Path().apply {
                            fillType = PathFillType.EvenOdd
                            addRect(Rect(0f, 0f, size.width, size.height))
                            if (isBanner) {
                                addRoundRect(
                                    RoundRect(
                                        rect = holeRect,
                                        cornerRadius = CornerRadius(corner, corner)
                                    )
                                )
                            } else {
                                addOval(holeRect)
                            }
                        }
                        drawPath(path = overlayPath, color = Color.Black.copy(alpha = 0.68f))

                        // Subtle framing guides for banner
                        if (isBanner) {
                            val guideColor = Color.White.copy(alpha = 0.22f)
                            val thirdW = boxW / 3f
                            val thirdH = boxH / 3f
                            for (i in 1..2) {
                                drawLine(
                                    color = guideColor,
                                    start = Offset(left + thirdW * i, top),
                                    end = Offset(left + thirdW * i, top + boxH),
                                    strokeWidth = 0.75.dp.toPx()
                                )
                                drawLine(
                                    color = guideColor,
                                    start = Offset(left, top + thirdH * i),
                                    end = Offset(left + boxW, top + thirdH * i),
                                    strokeWidth = 0.75.dp.toPx()
                                )
                            }
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.85f),
                                topLeft = Offset(left, top),
                                size = Size(boxW, boxH),
                                cornerRadius = CornerRadius(corner, corner),
                                style = Stroke(width = 1.4.dp.toPx())
                            )
                        } else {
                            drawOval(
                                color = Color.White.copy(alpha = 0.85f),
                                topLeft = Offset(left, top),
                                size = Size(boxW, boxH),
                                style = Stroke(width = 1.4.dp.toPx())
                            )
                        }
                    }
                }

                // Bottom helper + zoom slider & confirm controls anchored cleanly
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = trans(
                            "Drag to center · Pinch or slide to zoom",
                            "Trascina per centrare · Pizzica o scorri per zoom",
                            "Glisser pour centrer · Pincer pour zoomer",
                            "Ziehen zum Zentrieren · Zoomen per Geste",
                            "Arrastra para centrar · Pellizca para zoom",
                            "Двигайте для центра · Масштаб жестом"
                        ),
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomOut,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Slider(
                            value = zoom,
                            onValueChange = { nextZoom ->
                                val z = nextZoom.coerceIn(1f, 5f)
                                val nextDispW = imgW * baseScale * z
                                val nextDispH = imgH * baseScale * z
                                val nextMaxX = ((nextDispW - boxW) / 2f).coerceAtLeast(0f)
                                val nextMaxY = ((nextDispH - boxH) / 2f).coerceAtLeast(0f)
                                zoom = z
                                panX = panX.coerceIn(-nextMaxX, nextMaxX)
                                panY = panY.coerceIn(-nextMaxY, nextMaxY)
                            },
                            valueRange = 1f..5f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color.White,
                                inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_crop_zoom_slider")
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Default.ZoomIn,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1D1E23))
                                .testTag("profile_crop_cancel_button")
                                .bounceClick(enabled = !busy, onClick = onCancel),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = trans("Cancel", "Annulla", "Annuler", "Abbrechen", "Cancelar", "Отмена"),
                                color = Color.White,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                                .testTag("profile_crop_confirm_button")
                                .bounceClick(enabled = !busy) {
                                    val totalScale = (baseScale * zoom).coerceAtLeast(0.0001f)
                                    val srcCropW = (boxW / totalScale).coerceIn(1f, imgW)
                                    val srcCropH = (boxH / totalScale).coerceIn(1f, imgH)
                                    val srcCenterX = imgW / 2f - clampedPanX / totalScale
                                    val srcCenterY = imgH / 2f - clampedPanY / totalScale
                                    val srcLeft = (srcCenterX - srcCropW / 2f)
                                        .coerceIn(0f, (imgW - srcCropW).coerceAtLeast(0f))
                                    val srcTop = (srcCenterY - srcCropH / 2f)
                                        .coerceIn(0f, (imgH - srcCropH).coerceAtLeast(0f))
                                    val norm = RectF(
                                        (srcLeft / imgW).coerceIn(0f, 1f),
                                        (srcTop / imgH).coerceIn(0f, 1f),
                                        ((srcLeft + srcCropW) / imgW).coerceIn(0f, 1f),
                                        ((srcTop + srcCropH) / imgH).coerceIn(0f, 1f)
                                    )
                                    onConfirm(norm)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = trans("Apply", "Applica", "Appliquer", "Übernehmen", "Aplicar", "Готово"),
                                color = onAccent,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
