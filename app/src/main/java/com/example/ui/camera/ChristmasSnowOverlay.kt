package com.example.ui.camera

// =============================================================================
//  CHRISTMAS SNOW & CANDY-CANE OVERLAY — cameraXP v5.3
//  • RealisticSnowfallOverlay: fiocchi morbidi e naturali, clipOut sul viewfinder
//  • ShapedButtonSnowWrapper: neve aderente alla geometria (CIRCLE / PILL / ROUNDED_RECT),
//    si stacca al tap senza bloccare l'azione e si riaccumula in ~4,5s
//  • Bordi natalizi a strisce diagonali rosse e bianche (christmasCandyCaneBorder)
// =============================================================================

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.ui.theme.ChristmasGold
import com.example.ui.theme.ChristmasIceWhite
import com.example.ui.theme.ChristmasPineGreen
import com.example.ui.theme.ChristmasRed
import com.example.ui.theme.XmasBg
import com.example.ui.theme.XmasBorder
import com.example.ui.theme.XmasCard
import com.example.ui.theme.XmasSeparator
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// ─────────────────────────── Palette ───────────────────────────
object ChristmasPalette {
    val Gold = ChristmasGold
    val Red = ChristmasRed
    val PineGreen = ChristmasPineGreen
    val IceWhite = ChristmasIceWhite
    val GiftBlue = Color(0xFF1E88E5)
    val GiftBlueDark = Color(0xFF1565C0)
    val GiftRedDark = Color(0xFFB71C1C)
    val TrunkBrown = Color(0xFF6D4C41)
    val PineLight = Color(0xFF2E7D32)

    // Deep winter UI colours
    val NavyBg = XmasBg
    val PineDark = XmasCard
    val PineBorder = XmasBorder
    val PineMid = XmasSeparator
    val GoldDim = Color(0xFFBFA03A)

    // Candy Cane red for striped festive borders
    val CandyRed = Color(0xFFE02828)
}

/**
 * Bordo natalizio stile bastoncino di zucchero (rosso con strisce diagonali bianche).
 */
fun Modifier.christmasCandyCaneBorder(
    enabled: Boolean = true,
    width: Dp = 2.dp,
    shape: Shape = RoundedCornerShape(16.dp),
    stripePeriod: Dp = 14.dp,
    redColor: Color = ChristmasPalette.CandyRed,
    whiteColor: Color = ChristmasIceWhite
): Modifier = if (!enabled) this else composed {
    val density = LocalDensity.current
    val brush = remember(density.density, stripePeriod, redColor, whiteColor) {
        val periodPx = with(density) { stripePeriod.toPx().coerceAtLeast(4f) }
        Brush.linearGradient(
            0.00f to redColor,
            0.46f to redColor,
            0.50f to whiteColor,
            0.96f to whiteColor,
            1.00f to redColor,
            start = Offset.Zero,
            end = Offset(periodPx, periodPx),
            tileMode = TileMode.Repeated
        )
    }
    this.border(width = width, brush = brush, shape = shape)
}

enum class ButtonSnowContour {
    CIRCLE,
    PILL,
    ROUNDED_RECT
}

private data class SoftSnowflake(
    var x: Float,
    var y: Float,
    val radius: Float,
    val fallSpeed: Float,
    val swayAmp: Float,
    val swayFreq: Float,
    val swayPhase: Float,
    val alpha: Float,
    val isSoftFlake: Boolean
)

private data class FallingButtonSnowFlake(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    val phase: Float,
    var life: Float,
    val maxLife: Float
)

/**
 * Caduta di neve morbida e realistica (fiocchi soffici + micro-cristalli),
 * esclusa dal rettangolo del mirino [viewfinderRect] tramite clipOut.
 */
@Composable
fun RealisticSnowfallOverlay(
    enabled: Boolean,
    viewfinderRect: Rect?,
    modifier: Modifier = Modifier,
    flakeCount: Int = 46,
    alphaMultiplier: Float = 1f
) {
    if (!enabled) return

    val density = LocalDensity.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val sizeHolder = remember { floatArrayOf(0f, 0f) }
    val tick = remember { mutableLongStateOf(0L) }
    val windAmpPx = remember(density) { with(density) { 10.dp.toPx() } }

    val flakes = remember(flakeCount) {
        val rng = Random(20261208)
        List(flakeCount) { i ->
            val depth = (i.toFloat() / flakeCount).let { (rng.nextFloat() * 0.5f + it * 0.5f).coerceIn(0f, 1f) }
            val rPx = with(density) { (1.4.dp.toPx() + depth * 2.8.dp.toPx()) }
            SoftSnowflake(
                x = rng.nextFloat() * 1080f,
                y = rng.nextFloat() * 2400f,
                radius = rPx,
                fallSpeed = with(density) { (28.dp.toPx() + depth * 64.dp.toPx()) },
                swayAmp = with(density) { (4.dp.toPx() + depth * 12.dp.toPx()) },
                swayFreq = 0.8f + rng.nextFloat() * 1.4f,
                swayPhase = rng.nextFloat() * 2f * PI.toFloat(),
                alpha = 0.35f + depth * 0.55f,
                isSoftFlake = depth > 0.45f
            )
        }
    }

    LaunchedEffect(enabled, flakeCount, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var lastNanos = 0L
            var elapsed = 0f
            while (isActive) {
                withFrameNanos { now ->
                    if (lastNanos == 0L) {
                        lastNanos = now
                        return@withFrameNanos
                    }
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.04f)
                    lastNanos = now
                    elapsed += dt

                    val w = if (sizeHolder[0] > 1f) sizeHolder[0] else 1080f
                    val h = if (sizeHolder[1] > 1f) sizeHolder[1] else 2400f
                    val globalWindX = sin(elapsed * 0.35f) * windAmpPx

                    for (i in flakes.indices) {
                        val f = flakes[i]
                        val swayVx = cos(elapsed * f.swayFreq + f.swayPhase) * f.swayAmp * f.swayFreq
                        f.x += (globalWindX + swayVx) * dt
                        f.y += f.fallSpeed * dt

                        if (f.x < -f.radius * 2f) f.x = w + f.radius * 2f
                        if (f.x > w + f.radius * 2f) f.x = -f.radius * 2f
                        if (f.y > h + f.radius * 3f) {
                            f.y = -f.radius * 3f
                            f.x = ((f.x + w * 0.29f * (i % 7 + 1)) % w).let { if (it < 0f) it + w else it }
                        }
                    }
                    tick.longValue = now
                }
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        sizeHolder[0] = size.width
        sizeHolder[1] = size.height
        tick.longValue

        fun DrawScope.drawFlakes() {
            for (f in flakes) {
                val a = (f.alpha * alphaMultiplier).coerceIn(0f, 1f)
                val center = Offset(f.x, f.y)
                if (f.isSoftFlake) {
                    drawCircle(
                        color = ChristmasIceWhite.copy(alpha = a * 0.22f),
                        radius = f.radius * 1.6f,
                        center = center
                    )
                    drawCircle(
                        color = ChristmasIceWhite.copy(alpha = a * 0.45f),
                        radius = f.radius * 1.1f,
                        center = center
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = a * 0.92f),
                        radius = f.radius * 0.65f,
                        center = center
                    )
                } else {
                    drawCircle(
                        color = ChristmasIceWhite.copy(alpha = a * 0.85f),
                        radius = f.radius * 0.85f,
                        center = center
                    )
                }
            }
        }

        if (viewfinderRect != null && !viewfinderRect.isEmpty) {
            clipRect(
                left = viewfinderRect.left,
                top = viewfinderRect.top,
                right = viewfinderRect.right,
                bottom = viewfinderRect.bottom,
                clipOp = ClipOp.Difference
            ) {
                drawFlakes()
            }
        } else {
            drawFlakes()
        }
    }
}

/**
 * Alias di compatibilità per schermi secondari (Impostazioni / Galleria).
 */
@Composable
fun SnowFallLayer(
    enabled: Boolean,
    clipOutRect: Rect?,
    modifier: Modifier = Modifier,
    flakeCount: Int = 46,
    alphaMultiplier: Float = 1f
) {
    RealisticSnowfallOverlay(
        enabled = enabled,
        viewfinderRect = clipOutRect,
        modifier = modifier,
        flakeCount = flakeCount,
        alphaMultiplier = alphaMultiplier
    )
}

/**
 * Costruisce e disegna lo strato di neve superiore modellato sulla geometria del componente.
 */
private fun DrawScope.drawShapedButtonSnow(
    contour: ButtonSnowContour,
    cornerPx: Float,
    maxSnowPx: Float,
    acc: Float,
    profileSeeds: FloatArray
) {
    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f || acc <= 0.01f) return

    val shapeRadius = when (contour) {
        ButtonSnowContour.CIRCLE -> minOf(w, h) / 2f
        ButtonSnowContour.PILL -> minOf(w, h) / 2f
        ButtonSnowContour.ROUNDED_RECT -> minOf(cornerPx, minOf(w, h) / 2f)
    }

    val steps = 36
    val topEdge = ArrayList<Offset>(steps + 1)
    val bottomEdge = ArrayList<Offset>(steps + 1)

    val horizontalStart = when (contour) {
        ButtonSnowContour.CIRCLE -> (w / 2f) - shapeRadius * 0.93f
        ButtonSnowContour.PILL -> shapeRadius * 0.16f
        ButtonSnowContour.ROUNDED_RECT -> shapeRadius * 0.14f
    }
    val horizontalEnd = w - horizontalStart
    val spanW = (horizontalEnd - horizontalStart).coerceAtLeast(1f)

    for (i in 0..steps) {
        val u = i.toFloat() / steps // 0..1
        val x = horizontalStart + u * spanW
        val distFromCenter = abs(u * 2f - 1f) // 0 al centro, 1 ai lati

        // Curva superiore aderente alla forma reale del bottone (inclusi angoli/spalle arrotondate)
        val (anchorTopY, sideTaper) = when (contour) {
            ButtonSnowContour.CIRCLE -> {
                val cx = w / 2f
                val cy = h / 2f
                val dx = x - cx
                val yArc = cy - sqrt((shapeRadius * shapeRadius - dx * dx).coerceAtLeast(0f))
                val taper = (1f - distFromCenter * distFromCenter).coerceIn(0f, 1f)
                yArc to taper
            }
            ButtonSnowContour.PILL -> {
                val yArc = when {
                    x < shapeRadius -> {
                        val dx = shapeRadius - x
                        shapeRadius - sqrt((shapeRadius * shapeRadius - dx * dx).coerceAtLeast(0f))
                    }
                    x > w - shapeRadius -> {
                        val dx = x - (w - shapeRadius)
                        shapeRadius - sqrt((shapeRadius * shapeRadius - dx * dx).coerceAtLeast(0f))
                    }
                    else -> 0f
                }
                val taper = if (distFromCenter > 0.68f) {
                    val t = (distFromCenter - 0.68f) / 0.32f
                    (1f - t * t).coerceIn(0f, 1f)
                } else {
                    1f
                }
                yArc to taper
            }
            ButtonSnowContour.ROUNDED_RECT -> {
                val yArc = when {
                    x < shapeRadius -> {
                        val dx = shapeRadius - x
                        shapeRadius - sqrt((shapeRadius * shapeRadius - dx * dx).coerceAtLeast(0f))
                    }
                    x > w - shapeRadius -> {
                        val dx = x - (w - shapeRadius)
                        shapeRadius - sqrt((shapeRadius * shapeRadius - dx * dx).coerceAtLeast(0f))
                    }
                    else -> 0f
                }
                val taper = if (distFromCenter > 0.80f) {
                    val t = (distFromCenter - 0.80f) / 0.20f
                    (1f - t * t).coerceIn(0f, 1f)
                } else {
                    1f
                }
                yArc to taper
            }
        }

        val topWave = (
            0.88f +
                sin((u * 2.6f + profileSeeds[0]) * PI).toFloat() * 0.14f +
                cos((u * 5.2f + profileSeeds[1]) * PI).toFloat() * 0.08f
            ).coerceIn(0.62f, 1.18f)

        val botWave = (
            0.90f +
                sin((u * 3.4f + profileSeeds[2]) * PI).toFloat() * 0.18f +
                cos((u * 6.8f + profileSeeds[3]) * PI).toFloat() * 0.10f
            ).coerceIn(0.58f, 1.24f)

        val topPuff = maxSnowPx * 0.36f * acc * sideTaper * topWave
        val bottomDrape = maxSnowPx * 0.92f * acc * sideTaper * botWave

        val yTop = anchorTopY - topPuff
        val yBot = (anchorTopY + bottomDrape).coerceAtMost(h * 0.44f)

        topEdge.add(Offset(x, yTop))
        bottomEdge.add(Offset(x, yBot))
    }

    val snowCapPath = Path().apply {
        moveTo(topEdge.first().x, topEdge.first().y)
        for (i in 1 until topEdge.size) {
            val prev = topEdge[i - 1]
            val curr = topEdge[i]
            val mid = Offset((prev.x + curr.x) / 2f, (prev.y + curr.y) / 2f)
            quadraticTo(prev.x, prev.y, mid.x, mid.y)
        }
        lineTo(topEdge.last().x, topEdge.last().y)

        for (i in bottomEdge.lastIndex downTo 0) {
            val curr = bottomEdge[i]
            if (i < bottomEdge.lastIndex) {
                val next = bottomEdge[i + 1]
                val mid = Offset((next.x + curr.x) / 2f, (next.y + curr.y) / 2f)
                quadraticTo(next.x, next.y, mid.x, mid.y)
            } else {
                lineTo(curr.x, curr.y)
            }
        }
        close()
    }

    // Sottile ombra di profondità sotto lo strato di neve per farlo risaltare
    for (i in 1 until bottomEdge.lastIndex - 1) {
        val p0 = bottomEdge[i]
        val p1 = bottomEdge[i + 1]
        val shadowOffset = 1.1.dp.toPx()
        drawLine(
            color = Color.Black.copy(alpha = 0.24f),
            start = Offset(p0.x, p0.y + shadowOffset),
            end = Offset(p1.x, p1.y + shadowOffset),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    drawPath(
        path = snowCapPath,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White,
                ChristmasIceWhite.copy(alpha = 0.96f),
                Color(0xFFD2EAF8).copy(alpha = 0.90f)
            ),
            startY = -maxSnowPx * 0.4f,
            endY = maxSnowPx * 1.15f
        )
    )

    // Riflesso morbido sulla cresta superiore della neve
    for (idx in listOf(steps / 4, steps / 2, (steps * 3) / 4)) {
        if (idx in topEdge.indices && acc > 0.45f) {
            val pt = topEdge[idx]
            drawCircle(
                color = Color.White.copy(alpha = 0.72f * acc),
                radius = 1.2.dp.toPx(),
                center = Offset(pt.x, pt.y + 1.2.dp.toPx())
            )
        }
    }
}

/**
 * Strato di neve aderente alla sagoma del pulsante (cerchio, pillola o card arrotondata).
 * Al tap la neve si stacca e cade verso il basso in fiocchi senza bloccare l'azione del tasto,
 * poi si riaccumula gradualmente in ~4,5 secondi.
 */
@Composable
fun ShapedButtonSnowWrapper(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    contour: ButtonSnowContour = ButtonSnowContour.PILL,
    cornerRadius: Dp = 16.dp,
    maxSnowHeight: Dp = 8.dp,
    regrowDurationMs: Int = 4500,
    seed: Int = 1,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val maxSnowPx = with(density) { maxSnowHeight.toPx() }
    val cornerPx = with(density) { cornerRadius.toPx() }
    val scope = rememberCoroutineScope()

    val accumulation = remember { Animatable(1f) }
    val fallingFlakes = remember { mutableListOf<FallingButtonSnowFlake>() }
    val animTick = remember { mutableLongStateOf(0L) }
    var boxSize by remember { mutableStateOf(Offset.Zero) }
    var shedJob by remember { mutableStateOf<Job?>(null) }

    val profileSeeds = remember(seed) {
        val rng = Random(seed * 977 + 13)
        FloatArray(16) { rng.nextFloat() }
    }

    LaunchedEffect(enabled) {
        shedJob?.cancel()
        if (enabled) {
            accumulation.snapTo(0.25f)
            accumulation.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = regrowDurationMs, easing = FastOutSlowInEasing)
            )
        } else {
            accumulation.snapTo(0f)
            fallingFlakes.clear()
        }
    }

    fun shedSnowOnTap() {
        if (!enabled || boxSize.x <= 4f || boxSize.y <= 4f) return
        val w = boxSize.x
        val h = boxSize.y
        val currentAcc = accumulation.value.coerceAtLeast(0.2f)
        val rng = Random(System.nanoTime())

        fallingFlakes.clear()
        val count = if (w > 180f) 24 else 14
        for (i in 0 until count) {
            val ratio = (i + 0.5f) / count
            val sx = w * (0.10f + 0.80f * ratio) + (rng.nextFloat() - 0.5f) * 8f
            val sy = maxSnowPx * currentAcc * rng.nextFloat() * 0.6f
            fallingFlakes += FallingButtonSnowFlake(
                x = sx,
                y = sy,
                vx = (rng.nextFloat() - 0.5f) * with(density) { 48.dp.toPx() },
                vy = with(density) { (35.dp.toPx() + rng.nextFloat() * 58.dp.toPx()) },
                radius = with(density) { (1.8.dp.toPx() + rng.nextFloat() * 2.1.dp.toPx()) },
                phase = rng.nextFloat() * 2f * PI.toFloat(),
                life = 0f,
                maxLife = 0.58f + rng.nextFloat() * 0.35f
            )
        }

        shedJob?.cancel()
        shedJob = scope.launch {
            accumulation.snapTo(0f)
            var lastNanos = 0L
            while (isActive && fallingFlakes.isNotEmpty()) {
                withFrameNanos { now ->
                    if (lastNanos != 0L) {
                        val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.04f)
                        val it = fallingFlakes.listIterator()
                        while (it.hasNext()) {
                            val flake = it.next()
                            flake.life += dt
                            val extraY = with(density) { 24.dp.toPx() }
                            if (flake.life >= flake.maxLife || flake.y > h + extraY) {
                                it.remove()
                                continue
                            }
                            flake.vy += with(density) { 190.dp.toPx() } * dt
                            val sway = sin(flake.life * 9f + flake.phase) * with(density) { 26.dp.toPx() }
                            flake.x += (flake.vx + sway) * dt
                            flake.y += flake.vy * dt
                        }
                    }
                    lastNanos = now
                    animTick.longValue = now
                }
            }
            animTick.longValue = System.nanoTime()
            accumulation.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = regrowDurationMs, easing = FastOutSlowInEasing)
            )
        }
    }

    Box(
        modifier = modifier.pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitPointerEventScope {
                var trackingTap = false
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    val anyDown = ev.changes.any { it.changedToDown() }
                    val anyUp = ev.changes.any { it.changedToUp() }
                    if (anyDown) {
                        trackingTap = true
                    } else if (anyUp && trackingTap) {
                        trackingTap = false
                        shedSnowOnTap()
                    } else if (ev.changes.none { it.pressed }) {
                        trackingTap = false
                    }
                }
            }
        }
    ) {
        content()

        if (enabled) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                if (w <= 2f || h <= 2f) return@Canvas
                boxSize = Offset(w, h)
                animTick.longValue

                drawShapedButtonSnow(
                    contour = contour,
                    cornerPx = cornerPx,
                    maxSnowPx = maxSnowPx,
                    acc = accumulation.value,
                    profileSeeds = profileSeeds
                )

                // Fiocchi che cadono lungo il tasto dopo il tap
                for (flake in fallingFlakes) {
                    val alpha = (1f - flake.life / flake.maxLife).coerceIn(0f, 1f)
                    drawCircle(
                        color = Color.White.copy(alpha = alpha * 0.9f),
                        radius = flake.radius * (0.6f + 0.4f * alpha),
                        center = Offset(flake.x, flake.y)
                    )
                }
            }
        }
    }
}

fun Modifier.shapedSnowCap(
    enabled: Boolean = true,
    contour: ButtonSnowContour = ButtonSnowContour.PILL,
    cornerRadius: Dp = 16.dp,
    maxSnowHeight: Dp = 8.dp,
    seed: Int = 1
): Modifier = if (!enabled) this else composed {
    val density = LocalDensity.current
    val maxSnowPx = with(density) { maxSnowHeight.toPx() }
    val cornerPx = with(density) { cornerRadius.toPx() }
    val scope = rememberCoroutineScope()

    val accumulation = remember { Animatable(1f) }
    val fallingFlakes = remember { mutableListOf<FallingButtonSnowFlake>() }
    val animTick = remember { mutableLongStateOf(0L) }
    val state = remember {
        object {
            var w = 0f
            var h = 0f
            var shedJob: Job? = null
        }
    }
    val profileSeeds = remember(seed) {
        val rng = Random(seed * 977 + 13)
        FloatArray(16) { rng.nextFloat() }
    }

    fun shedSnowOnTap() {
        val w = state.w
        val h = state.h
        if (w <= 4f || h <= 4f) return
        val currentAcc = accumulation.value.coerceAtLeast(0.2f)
        val rng = Random(System.nanoTime())
        fallingFlakes.clear()
        val count = if (w > 180f) 24 else 14
        for (i in 0 until count) {
            val ratio = (i + 0.5f) / count
            val sx = w * (0.10f + 0.80f * ratio) + (rng.nextFloat() - 0.5f) * 8f
            val sy = maxSnowPx * currentAcc * rng.nextFloat() * 0.6f
            fallingFlakes += FallingButtonSnowFlake(
                x = sx,
                y = sy,
                vx = (rng.nextFloat() - 0.5f) * with(density) { 48.dp.toPx() },
                vy = with(density) { (35.dp.toPx() + rng.nextFloat() * 58.dp.toPx()) },
                radius = with(density) { (1.8.dp.toPx() + rng.nextFloat() * 2.1.dp.toPx()) },
                phase = rng.nextFloat() * 2f * PI.toFloat(),
                life = 0f,
                maxLife = 0.58f + rng.nextFloat() * 0.35f
            )
        }
        state.shedJob?.cancel()
        state.shedJob = scope.launch {
            accumulation.snapTo(0f)
            var lastNanos = 0L
            while (isActive && fallingFlakes.isNotEmpty()) {
                withFrameNanos { now ->
                    if (lastNanos != 0L) {
                        val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.04f)
                        val it = fallingFlakes.listIterator()
                        while (it.hasNext()) {
                            val flake = it.next()
                            flake.life += dt
                            val extraY = with(density) { 24.dp.toPx() }
                            if (flake.life >= flake.maxLife || flake.y > h + extraY) {
                                it.remove()
                                continue
                            }
                            flake.vy += with(density) { 190.dp.toPx() } * dt
                            val sway = sin(flake.life * 9f + flake.phase) * with(density) { 26.dp.toPx() }
                            flake.x += (flake.vx + sway) * dt
                            flake.y += flake.vy * dt
                        }
                    }
                    lastNanos = now
                    animTick.longValue = now
                }
            }
            animTick.longValue = System.nanoTime()
            accumulation.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 4500, easing = FastOutSlowInEasing)
            )
        }
    }

    this
        .pointerInput(enabled) {
            awaitPointerEventScope {
                var trackingTap = false
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    val anyDown = ev.changes.any { it.changedToDown() }
                    val anyUp = ev.changes.any { it.changedToUp() }
                    if (anyDown) {
                        trackingTap = true
                    } else if (anyUp && trackingTap) {
                        trackingTap = false
                        shedSnowOnTap()
                    } else if (ev.changes.none { it.pressed }) {
                        trackingTap = false
                    }
                }
            }
        }
        .drawWithContent {
            state.w = size.width
            state.h = size.height
            drawContent()
            animTick.longValue

            drawShapedButtonSnow(
                contour = contour,
                cornerPx = cornerPx,
                maxSnowPx = maxSnowPx,
                acc = accumulation.value,
                profileSeeds = profileSeeds
            )

            for (flake in fallingFlakes) {
                val alpha = (1f - flake.life / flake.maxLife).coerceIn(0f, 1f)
                drawCircle(
                    color = Color.White.copy(alpha = alpha * 0.9f),
                    radius = flake.radius * (0.6f + 0.4f * alpha),
                    center = Offset(flake.x, flake.y)
                )
            }
        }
}

/**
 * Modifier di compatibilità usato in Galleria e componenti secondari.
 */
fun Modifier.christmasSnowCap(
    enabled: Boolean = true,
    maxHeight: Dp = 8.dp,
    cornerRadius: Dp = 14.dp,
    horizontalInset: Dp = 3.dp,
    seed: Int = 0,
    contour: ButtonSnowContour = ButtonSnowContour.ROUNDED_RECT
): Modifier = shapedSnowCap(
    enabled = enabled,
    contour = contour,
    cornerRadius = cornerRadius,
    maxSnowHeight = maxHeight,
    seed = seed
)

// ─────────────────────────── Gallery bottom snow ───────────────────────────
@Composable
fun ChristmasGalleryBottomSnow(enabled: Boolean, modifier: Modifier = Modifier) {
    if (!enabled) return
    val p = remember { Path() }
    Canvas(modifier.fillMaxWidth().height(26.dp)) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        p.reset()
        p.moveTo(0f, h)
        p.lineTo(0f, h * 0.52f)
        p.cubicTo(w * .20f, h * .18f, w * .38f, h * .62f, w * .54f, h * .34f)
        p.cubicTo(w * .70f, h * .08f, w * .84f, h * .50f, w, h * .28f)
        p.lineTo(w, h)
        p.close()
        drawPath(
            p,
            Brush.verticalGradient(
                listOf(
                    ChristmasIceWhite.copy(alpha = 0.22f),
                    ChristmasIceWhite.copy(alpha = 0.56f)
                )
            )
        )
        repeat(8) { i ->
            drawCircle(
                ChristmasIceWhite.copy(alpha = 0.65f),
                1.8.dp.toPx(),
                Offset(w * (0.07f + i * 0.13f), h * (0.38f + (i % 2) * 0.16f))
            )
        }
    }
}

// ─────────────────────────── Settings footer art ───────────────────────────
@Composable
fun ChristmasSettingsFooterArt(modifier: Modifier = Modifier) {
    val path = remember { Path() }
    Canvas(modifier.fillMaxWidth().height(104.dp)) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val groundY = h - 8.dp.toPx()

        // neve al suolo
        drawRoundRect(
            brush = Brush.horizontalGradient(
                listOf(
                    ChristmasIceWhite.copy(0.04f),
                    ChristmasIceWhite.copy(0.28f),
                    ChristmasIceWhite.copy(0.14f),
                    ChristmasIceWhite.copy(0.28f),
                    ChristmasIceWhite.copy(0.04f)
                )
            ),
            topLeft = Offset(12.dp.toPx(), groundY - 4.dp.toPx()),
            size = Size(w - 24.dp.toPx(), 8.dp.toPx()),
            cornerRadius = CornerRadius(4.dp.toPx())
        )

        // ---- ALBERO ----
        val cx = 66.dp.toPx()
        val trunkW = 11.dp.toPx()
        val trunkH = 13.dp.toPx()
        drawRoundRect(
            ChristmasPalette.TrunkBrown,
            Offset(cx - trunkW / 2f, groundY - trunkH),
            Size(trunkW, trunkH),
            CornerRadius(2.dp.toPx())
        )

        val tiers = listOf(
            Triple(groundY - trunkH + 2.dp.toPx(), 32.dp.toPx(), 28.dp.toPx()),
            Triple(groundY - trunkH - 18.dp.toPx(), 25.dp.toPx(), 25.dp.toPx()),
            Triple(groundY - trunkH - 37.dp.toPx(), 18.dp.toPx(), 22.dp.toPx())
        )
        tiers.forEach { (baseY, halfW, tierH) ->
            path.reset()
            path.moveTo(cx, baseY - tierH)
            path.lineTo(cx + halfW, baseY)
            path.lineTo(cx - halfW, baseY)
            path.close()
            drawPath(
                path,
                Brush.verticalGradient(listOf(ChristmasPalette.PineLight, ChristmasPineGreen), baseY - tierH, baseY)
            )
            drawLine(
                ChristmasIceWhite.copy(0.46f),
                Offset(cx, baseY - tierH),
                Offset(cx - halfW * 0.72f, baseY - tierH * 0.28f),
                1.6.dp.toPx(),
                StrokeCap.Round
            )
        }

        listOf(
            Triple(cx - 12.dp.toPx(), groundY - 22.dp.toPx(), ChristmasRed),
            Triple(cx + 10.dp.toPx(), groundY - 19.dp.toPx(), ChristmasGold),
            Triple(cx - 2.dp.toPx(), groundY - 32.dp.toPx(), ChristmasPalette.GiftBlue),
            Triple(cx + 9.dp.toPx(), groundY - 41.dp.toPx(), ChristmasRed),
            Triple(cx - 8.dp.toPx(), groundY - 47.dp.toPx(), ChristmasIceWhite),
            Triple(cx + 3.dp.toPx(), groundY - 58.dp.toPx(), ChristmasGold)
        ).forEach { (bx, by, col) ->
            drawCircle(Color.Black.copy(0.25f), 3.8.dp.toPx(), Offset(bx, by + 0.8.dp.toPx()))
            drawCircle(col, 3.3.dp.toPx(), Offset(bx, by))
            drawCircle(Color.White.copy(0.7f), 1.0.dp.toPx(), Offset(bx - 1.dp.toPx(), by - 1.dp.toPx()))
        }

        // Stella
        val starCy = groundY - trunkH - 61.dp.toPx()
        val outerR = 8.5.dp.toPx()
        val innerR = 3.8.dp.toPx()
        drawCircle(ChristmasGold.copy(0.26f), outerR * 1.55f, Offset(cx, starCy))
        path.reset()
        for (i in 0 until 10) {
            val angle = (-PI / 2.0) + i * (PI / 5.0)
            val rad = if (i % 2 == 0) outerR else innerR
            val sx = cx + (cos(angle) * rad).toFloat()
            val sy = starCy + (sin(angle) * rad).toFloat()
            if (i == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
        }
        path.close()
        drawPath(path, ChristmasGold)

        // ---- PACCHI ----
        fun giftBox(leftX: Float, bW: Float, bH: Float, top: Color, bot: Color) {
            val tY = groundY - bH
            val lidH = 7.dp.toPx()
            val lidO = 2.dp.toPx()
            drawRoundRect(
                Brush.verticalGradient(listOf(top, bot), tY, groundY),
                Offset(leftX, tY + lidH * 0.5f),
                Size(bW, bH - lidH * 0.5f),
                CornerRadius(4.dp.toPx())
            )
            drawRoundRect(
                top,
                Offset(leftX - lidO, tY),
                Size(bW + lidO * 2f, lidH),
                CornerRadius(3.dp.toPx())
            )
            val rcx = leftX + bW / 2f
            val rW = 5.5.dp.toPx()
            drawRect(ChristmasIceWhite, Offset(rcx - rW / 2f, tY), Size(rW, bH))
            drawRect(ChristmasIceWhite.copy(0.92f), Offset(leftX, tY + bH * 0.54f), Size(bW, 4.5.dp.toPx()))
            val bowR = 6.5.dp.toPx()
            drawOval(
                ChristmasIceWhite,
                Offset(rcx - bowR * 1.9f, tY - bowR * 1.15f),
                Size(bowR * 1.7f, bowR * 1.15f),
                style = Stroke(2.4.dp.toPx())
            )
            drawOval(
                ChristmasIceWhite,
                Offset(rcx + bowR * 0.2f, tY - bowR * 1.15f),
                Size(bowR * 1.7f, bowR * 1.15f),
                style = Stroke(2.4.dp.toPx())
            )
            drawCircle(ChristmasIceWhite, 2.6.dp.toPx(), Offset(rcx, tY - 1.dp.toPx()))
        }
        val redLeft = w - 28.dp.toPx() - 30.dp.toPx()
        val blueLeft = redLeft - 36.dp.toPx() - 10.dp.toPx()
        giftBox(blueLeft, 36.dp.toPx(), 38.dp.toPx(), ChristmasPalette.GiftBlue, ChristmasPalette.GiftBlueDark)
        giftBox(redLeft, 30.dp.toPx(), 29.dp.toPx(), ChristmasRed, ChristmasPalette.GiftRedDark)
    }
}
