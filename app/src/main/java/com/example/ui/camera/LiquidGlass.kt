package com.example.ui.camera

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials

/**
 * CompositionLocal per condividere l'istanza di [Backdrop] registrata sul layer della fotocamera.
 */
val LocalBackdrop = compositionLocalOf<Backdrop?> { null }

/**
 * Liquid Glass iOS 26: quasi trasparente con rifrazione forte al bordo e centro nitido,
 * basato su `com.kyant.backdrop.drawBackdrop` con shader `lens` e `vibrancy`.
 *
 * Il bordo luminoso (highlight) è disegnato automaticamente da drawBackdrop.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    refractionHeight: Dp = 12.dp,
    refractionAmount: Dp = 16.dp,
    blurRadius: Dp = 0.dp,
    tint: Color = Color.White.copy(alpha = 0.05f),
    hasDepthEffect: Boolean = true,
    chromaticAberration: Boolean = false,
    backdrop: Backdrop? = null,
    hazeState: HazeState? = null
): Modifier {
    val activeBackdrop = backdrop ?: LocalBackdrop.current
    // fascia bassa: niente rifrazione/blur live (costosi a ogni frame), solo tinta e bordi
    val lowEnd = com.example.ui.motion.PerfTier.lowEnd

    return this
        .clip(shape)
        .then(
            if (activeBackdrop != null && !lowEnd) {
                Modifier.drawBackdrop(
                    backdrop = activeBackdrop,
                    shape = { shape },
                    effects = {
                        vibrancy()
                        if (blurRadius > 0.dp) {
                            blur(blurRadius.toPx())
                        }
                        lens(
                            refractionHeight = refractionHeight.toPx(),
                            refractionAmount = refractionAmount.toPx(),
                            depthEffect = hasDepthEffect,
                            chromaticAberration = chromaticAberration
                        )
                    },
                    onDrawSurface = {
                        drawRect(tint)
                    }
                )
            } else if (hazeState != null && !lowEnd) {
                val hazeStyle = if (blurRadius > 0.dp) HazeMaterials.thin() else HazeMaterials.ultraThin()
                Modifier
                    .hazeEffect(
                        state = hazeState,
                        style = hazeStyle
                    )
                    .background(tint)
            } else {
                Modifier.background(tint.copy(alpha = (tint.alpha * 2f).coerceAtMost(0.25f)))
            }
        )
}

/**
 * Barra in alto (capsula):
 * blur 12.dp, refractionHeight 10.dp, refractionAmount 14.dp, tint White 6%, trasparente frosted glass.
 */
@Composable
fun Modifier.liquidGlassTopBar(
    backdrop: Backdrop? = null,
    hazeState: HazeState? = null,
    shape: Shape = RoundedCornerShape(percent = 50)
): Modifier = liquidGlass(
    shape = shape,
    refractionHeight = 10.dp,
    refractionAmount = 14.dp,
    blurRadius = 12.dp,
    tint = Color.White.copy(alpha = 0.06f),
    hasDepthEffect = true,
    chromaticAberration = false,
    backdrop = backdrop,
    hazeState = hazeState
)

/**
 * Card in basso (36.dp):
 * blur 16.dp, refractionHeight 8.dp, refractionAmount 10.dp, tint White 4%, trasparente frosted glass con highlight speculare.
 */
@Composable
fun Modifier.liquidGlassBottomCard(
    backdrop: Backdrop? = null,
    hazeState: HazeState? = null,
    shape: Shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
): Modifier = liquidGlass(
    shape = shape,
    refractionHeight = 8.dp,
    refractionAmount = 10.dp,
    blurRadius = 16.dp,
    tint = Color.White.copy(alpha = 0.04f),
    hasDepthEffect = false,
    chromaticAberration = false,
    backdrop = backdrop,
    hazeState = hazeState
).border(
    1.2.dp,
    Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = 0.45f),
            Color.White.copy(alpha = 0.12f),
            Color.White.copy(alpha = 0.02f)
        )
    ),
    shape
)

/**
 * Pulsanti circolari 46.dp:
 * blur 0.dp, refractionHeight 12.dp, refractionAmount 18.dp, tint White 6%
 * Quando attivo (modalità, filtri): vetro tinto con accentColor al 25–35% invece del bordo colorato.
 */
@Composable
fun Modifier.liquidGlassCircleButton(
    isActive: Boolean = false,
    activeColor: Color = Color.Unspecified,
    backdrop: Backdrop? = null,
    hazeState: HazeState? = null,
    shape: Shape = CircleShape
): Modifier {
    val effectiveTint = if (isActive && activeColor != Color.Unspecified) {
        activeColor.copy(alpha = 0.30f)
    } else {
        Color.White.copy(alpha = 0.06f)
    }

    return liquidGlass(
        shape = shape,
        refractionHeight = 12.dp,
        refractionAmount = 18.dp,
        blurRadius = 0.dp,
        tint = effectiveTint,
        hasDepthEffect = true,
        chromaticAberration = false,
        backdrop = backdrop,
        hazeState = hazeState
    )
}

/**
 * Thumb slider (capsula):
 * Misure: 60x36.dp a riposo.
 * A riposo: blur 0.dp, tint White 4%, refractionHeight 18, refractionAmount 24
 * Durante il drag (pressed): scala 1.27 con spring, refractionHeight 26, refractionAmount 38, tint White ~1.5%
 * Anima i parametri della lente con spring in base a pressed.
 * Aberrazione cromatica attiva sul thumb.
 */
@Composable
fun Modifier.liquidGlassThumb(
    pressed: Boolean,
    backdrop: Backdrop? = null,
    hazeState: HazeState? = null,
    shape: Shape = RoundedCornerShape(percent = 50)
): Modifier {
    val animatedRefractionHeight by animateDpAsState(
        targetValue = if (pressed) 26.dp else 18.dp,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f),
        label = "thumb_refraction_height"
    )
    val animatedRefractionAmount by animateDpAsState(
        targetValue = if (pressed) 38.dp else 24.dp,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f),
        label = "thumb_refraction_amount"
    )
    val animatedTint by animateColorAsState(
        targetValue = if (pressed) Color.White.copy(alpha = 0.015f) else Color.White.copy(alpha = 0.04f),
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f),
        label = "thumb_tint"
    )

    return liquidGlass(
        shape = shape,
        refractionHeight = animatedRefractionHeight,
        refractionAmount = animatedRefractionAmount,
        blurRadius = 0.dp,
        tint = animatedTint,
        hasDepthEffect = true,
        chromaticAberration = true,
        backdrop = backdrop,
        hazeState = hazeState
    )
}
