package com.example.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/** Poligono dell'area del rettangolo w x h che sta "prima" della diagonale x + y = c. */
private fun diagonalPath(w: Float, h: Float, c: Float): Path {
    val p = Path()
    if (c <= 0f) return p
    p.moveTo(0f, 0f)
    p.lineTo(minOf(w, c), 0f)
    if (c > w) p.lineTo(w, minOf(c - w, h))
    if (c > h) {
        p.lineTo(minOf(c - h, w), h)
        p.lineTo(0f, h)
    } else {
        p.lineTo(0f, c)
    }
    p.close()
    return p
}

/**
 * Copre lo schermo con [content] (la splash) e, quando [revealed] diventa true,
 * la "arrotola" via partendo dall'angolo in basso a destra verso l'alto a sinistra,
 * scoprendo quello che c'e' sotto (la UI vera). Alla fine chiama [onFinished].
 *
 * Mentre e' visibile blocca i tocchi, cosi' non si preme nulla sotto per sbaglio.
 */
@Composable
fun PeelReveal(
    revealed: Boolean,
    modifier: Modifier = Modifier,
    durationMillis: Int = 700,
    onFinished: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val progress = remember { Animatable(0f) }
    val latestFinished by rememberUpdatedState(onFinished)

    LaunchedEffect(revealed) {
        if (revealed) {
            progress.animateTo(
                1f,
                tween(durationMillis, easing = CubicBezierEasing(0.55f, 0.05f, 0.35f, 1f))
            )
            latestFinished()
        }
    }

    val density = LocalDensity.current
    val curl = with(density) { 46.dp.toPx() }     // spessore del rotolo
    val shadow = with(density) { 70.dp.toPx() }   // ombra proiettata sulla UI

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } }
            .drawWithContent {
                val w = size.width
                val h = size.height
                // c = posizione della piega: parte da w+h (angolo basso-destra) e va sotto zero
                val c = (w + h) - progress.value * (w + h + shadow)

                // 1) la splash, tagliata lungo la diagonale
                clipPath(diagonalPath(w, h, c - curl)) {
                    this@drawWithContent.drawContent()
                }

                if (c > 0f) {
                    val outer = diagonalPath(w, h, c)
                    val inner = diagonalPath(w, h, c - curl)

                    // 2) il rotolo (retro del foglio) con effetto cilindro
                    clipPath(outer) {
                        clipPath(inner, clipOp = ClipOp.Difference) {
                            drawRect(
                                brush = Brush.linearGradient(
                                    colorStops = arrayOf(
                                        0f to Color(0xFF050505),
                                        0.55f to Color(0xFF4A4A4A),
                                        0.85f to Color(0xFF1A1A1A),
                                        1f to Color(0xFF000000)
                                    ),
                                    start = Offset((c - curl) / 2f, (c - curl) / 2f),
                                    end = Offset(c / 2f, c / 2f)
                                )
                            )
                        }
                    }

                    // 3) ombra morbida sulla UI che si scopre
                    clipPath(diagonalPath(w, h, c + shadow)) {
                        clipPath(outer, clipOp = ClipOp.Difference) {
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent),
                                    start = Offset(c / 2f, c / 2f),
                                    end = Offset((c + shadow) / 2f, (c + shadow) / 2f)
                                )
                            )
                        }
                    }
                }
            }
    ) {
        content()
    }
}
