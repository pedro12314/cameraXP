package com.example.ui.motion

/*
 * Motion.kt  -  libreria di animazioni "moderne" per SuperCam
 *
 * - Nessuna dipendenza nuova: usa solo Compose (animation / foundation / material3).
 * - Ispirata alle animazioni di ClasseViva e Telegram:
 *     bounceClick      -> pulsanti che si schiacciano e rimbalzano (con vibrazione leggera)
 *     pressScale       -> stesso effetto, ma per componenti con click proprio (IconButton...)
 *     SlidingSelector  -> pillola che scorre e si "stira" come un elastico tra le opzioni
 *     popEnter/popExit -> menu che esplodono dal punto da cui partono (scale + fade a molla)
 *     staggeredReveal  -> elementi di una lista che entrano uno dopo l'altro
 *     animatedBlur     -> sfocatura animata dello sfondo
 *     MotionToast      -> notifica che salta su dal basso (al posto del Toast di sistema)
 *     MotionDialog     -> dialog con entrata/uscita a molla
 *     MotionContent    -> cambio schermata con dissolvenza + zoom morbido
 *     pulse / shake    -> pulsazione (registrazione) e scossa (errore)
 */

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick as semanticsOnClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt
import kotlin.math.tanh

// ---------------------------------------------------------------------------
// 0. MOLLE (spring) condivise: cambiando questi numeri cambia "il feeling" di tutta l'app
// ---------------------------------------------------------------------------

object MotionSpecs {
    /** Pressione: rapida e reattiva. */
    fun <T> pressDown(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.65f, stiffness = 1800f)

    /** Rilascio: rimbalzo morbido (quello che fa sembrare il tasto "vivo"). */
    fun <T> release(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.42f, stiffness = 420f)

    /** Ritorno elastico dopo trascinamento o rilascio. */
    fun <T> bounceBack(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.48f, stiffness = 380f)

    /** Movimenti generici fluidi. */
    fun <T> smooth(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.82f, stiffness = 380f)

    /** Comparsa di pannelli/menu: leggero overshoot. */
    fun <T> pop(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.70f, stiffness = 520f)
}

// ---------------------------------------------------------------------------
// 1. PULSANTI & ELASTICITÀ
// ---------------------------------------------------------------------------

private class OffsetHolder(var value: Offset = Offset.Zero)

private fun rubber(delta: Float, maxDelta: Float = 18f): Float {
    if (maxDelta <= 0f) return 0f
    return maxDelta * tanh(delta / (maxDelta * 1.6f))
}

private fun invRubber(value: Float, maxDelta: Float): Float {
    if (maxDelta <= 0f || value == 0f) return 0f
    val r = (value / maxDelta).coerceIn(-0.98f, 0.98f)
    return maxDelta * 1.6f * 0.5f * ln((1f + r) / (1f - r))
}

fun Modifier.elasticStretch(
    offset: Offset,
    pressed: Boolean = false,
    pressedScale: Float = 0.92f
): Modifier = this.graphicsLayer {
    val mag = sqrt(offset.x * offset.x + offset.y * offset.y)
    // Ancorato dal lato opposto rispetto alla direzione del tiro (al centro a riposo)
    val pivotX = (0.5f - 0.5f * tanh(offset.x / 10f)).coerceIn(0f, 1f)
    val pivotY = (0.5f - 0.5f * tanh(offset.y / 10f)).coerceIn(0f, 1f)
    transformOrigin = TransformOrigin(pivotX, pivotY)

    val w = size.width.coerceAtLeast(1f)
    val h = size.height.coerceAtLeast(1f)
    val stretchX = (abs(offset.x) / w).coerceIn(0f, 0.28f)
    val stretchY = (abs(offset.y) / h).coerceIn(0f, 0.28f)
    val squashX = (stretchY * 0.35f).coerceAtMost(0.12f)
    val squashY = (stretchX * 0.35f).coerceAtMost(0.12f)

    val dragRelax = (mag / 18f).coerceIn(0f, 1f)
    val base = if (pressed) pressedScale + (1f - pressedScale) * dragRelax else 1f

    scaleX = (base + stretchX - squashX).coerceAtLeast(0.75f)
    scaleY = (base + stretchY - squashY).coerceAtLeast(0.75f)
}

fun Modifier.elasticGesture(
    enabled: Boolean = true,
    maxOffsetPx: Float = 18f,
    onOffsetChange: (Offset) -> Unit
): Modifier = this.pointerInput(enabled, maxOffsetPx) {
    if (!enabled) return@pointerInput
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var total = Offset.Zero
        var dragAccum = Offset.Zero
        var prev = down.position
        var pulling = false
        while (true) {
            val mainEvent = awaitPointerEvent(PointerEventPass.Main)
            val mainChange = mainEvent.changes.firstOrNull { it.id == down.id } ?: break
            if (!mainChange.pressed || mainChange.isConsumed) break
            val finalEvent = awaitPointerEvent(PointerEventPass.Final)
            val change = finalEvent.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed || change.isConsumed) break
            val delta = change.position - prev
            prev = change.position
            total += delta
            if (!pulling) {
                if (total.getDistance() > touchSlop) {
                    pulling = true
                    dragAccum = Offset.Zero
                }
            } else {
                dragAccum += delta
                onOffsetChange(
                    Offset(
                        rubber(dragAccum.x, maxOffsetPx),
                        rubber(dragAccum.y, maxOffsetPx)
                    )
                )
            }
        }
        if (pulling) {
            onOffsetChange(Offset.Zero)
        }
    }
}

private class PullJobHolder {
    var job: Job? = null
    var pulling: Boolean = false
    var startResidual: Offset = Offset.Zero
}

fun Modifier.elasticPull(
    enabled: Boolean = true,
    maxOffsetDp: Dp = 10.dp
): Modifier = composed {
    val maxPx = with(LocalDensity.current) { maxOffsetDp.toPx() }
    val animOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val scope = rememberCoroutineScope()
    val holder = remember { PullJobHolder() }

    LaunchedEffect(enabled) {
        if (!enabled && animOffset.value != Offset.Zero) {
            holder.job?.cancel()
            holder.pulling = false
            animOffset.animateTo(Offset.Zero, MotionSpecs.bounceBack())
        }
    }

    this
        .elasticGesture(enabled = enabled, maxOffsetPx = maxPx) { target ->
            if (target == Offset.Zero) {
                holder.pulling = false
                holder.job?.cancel()
                holder.job = scope.launch {
                    animOffset.animateTo(Offset.Zero, MotionSpecs.bounceBack())
                }
            } else {
                if (!holder.pulling) {
                    holder.pulling = true
                    holder.startResidual = animOffset.value
                }
                val blend = (target.getDistance() / (maxPx * 0.45f).coerceAtLeast(1f)).coerceIn(0f, 1f)
                val blended = Offset(
                    (target.x + holder.startResidual.x * (1f - blend)).coerceIn(-maxPx, maxPx),
                    (target.y + holder.startResidual.y * (1f - blend)).coerceIn(-maxPx, maxPx)
                )
                holder.job?.cancel()
                holder.job = scope.launch {
                    animOffset.snapTo(blended)
                }
            }
        }
        .elasticStretch(animOffset.value)
}

/**
 * Sostituto di `.clickable { }`:
 *  - tap = schiacciamento e click con rimbalzo elastico (con vibrazione leggera);
 *  - trascinamento oltre `touchSlop` = allungamento verso il dito con resistenza da gomma,
 *    ancorato sul lato opposto (senza bloccare lo scroll dei genitori);
 *  - rilascio = oscillazione con molla sottosmorzata che non blocca il click successivo.
 */
fun Modifier.bounceClick(
    enabled: Boolean = true,
    pressedScale: Float = 0.90f,
    haptics: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val scale = remember { Animatable(1f) }
    val pullOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val maxPullPx = with(LocalDensity.current) { 12.dp.toPx() }
    val latestOnClick by rememberUpdatedState(onClick)
    val latestPressedScale by rememberUpdatedState(pressedScale)
    val latestHaptics by rememberUpdatedState(haptics)
    val jobHolder = remember {
        object {
            var scaleJob: Job? = null
            var pullJob: Job? = null
        }
    }

    LaunchedEffect(enabled) {
        if (!enabled) {
            jobHolder.scaleJob?.cancel()
            jobHolder.pullJob?.cancel()
            launch { scale.animateTo(1f, MotionSpecs.smooth()) }
            launch { pullOffset.animateTo(Offset.Zero, MotionSpecs.bounceBack()) }
        }
    }

    this
        .graphicsLayer {
            val ox = pullOffset.value.x
            val oy = pullOffset.value.y
            val pivotX = (0.5f - 0.5f * tanh(ox / 10f)).coerceIn(0f, 1f)
            val pivotY = (0.5f - 0.5f * tanh(oy / 10f)).coerceIn(0f, 1f)
            transformOrigin = TransformOrigin(pivotX, pivotY)

            val w = size.width.coerceAtLeast(1f)
            val h = size.height.coerceAtLeast(1f)
            val stretchX = (abs(ox) / w).coerceIn(0f, 0.28f)
            val stretchY = (abs(oy) / h).coerceIn(0f, 0.28f)
            val squashX = (stretchY * 0.35f).coerceAtMost(0.12f)
            val squashY = (stretchX * 0.35f).coerceAtMost(0.12f)

            val base = scale.value
            scaleX = (base + stretchX - squashX).coerceAtLeast(0.75f)
            scaleY = (base + stretchY - squashY).coerceAtLeast(0.75f)
        }
        .pointerInput(enabled, maxPullPx) {
            if (!enabled) return@pointerInput
            val touchSlop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = true)
                jobHolder.scaleJob?.cancel()
                jobHolder.scaleJob = scope.launch {
                    scale.animateTo(latestPressedScale, MotionSpecs.pressDown<Float>())
                }

                var prev = down.position
                var total = Offset.Zero
                var pulling = false
                var cancelledByParent = false
                var startUnrubbered = Offset.Zero
                var dragAccum = Offset.Zero
                var isTap = false

                while (true) {
                    val mainEvent = awaitPointerEvent(PointerEventPass.Main)
                    val mainChange = mainEvent.changes.firstOrNull { it.id == down.id }
                    if (mainChange == null) {
                        cancelledByParent = true
                        break
                    }
                    if (!mainChange.pressed) {
                        if (!pulling && !cancelledByParent && !mainChange.isConsumed) {
                            mainChange.consume()
                            isTap = true
                        }
                        break
                    }
                    if (mainChange.isConsumed) {
                        cancelledByParent = true
                        break
                    }

                    val finalEvent = awaitPointerEvent(PointerEventPass.Final)
                    val finalChange = finalEvent.changes.firstOrNull { it.id == down.id }
                    if (finalChange == null || !finalChange.pressed || finalChange.isConsumed) {
                        if (finalChange == null || finalChange.isConsumed) {
                            cancelledByParent = true
                        }
                        break
                    }

                    val delta = finalChange.position - prev
                    prev = finalChange.position
                    total += delta

                    if (!pulling) {
                        if (total.getDistance() > touchSlop) {
                            pulling = true
                            dragAccum = Offset.Zero
                            val cur = pullOffset.value
                            startUnrubbered = Offset(
                                invRubber(cur.x, maxPullPx),
                                invRubber(cur.y, maxPullPx)
                            )
                            jobHolder.scaleJob?.cancel()
                            jobHolder.scaleJob = scope.launch {
                                scale.animateTo(1f, MotionSpecs.smooth<Float>())
                            }
                        }
                    } else {
                        dragAccum += delta
                        val combined = dragAccum + startUnrubbered
                        val target = Offset(
                            rubber(combined.x, maxPullPx),
                            rubber(combined.y, maxPullPx)
                        )
                        jobHolder.pullJob?.cancel()
                        jobHolder.pullJob = scope.launch { pullOffset.snapTo(target) }
                    }
                }

                if (isTap) {
                    if (latestHaptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    latestOnClick()
                }
                jobHolder.scaleJob?.cancel()
                jobHolder.scaleJob = scope.launch {
                    scale.animateTo(1f, MotionSpecs.bounceBack<Float>())
                }
                if (pulling || (jobHolder.pullJob?.isActive != true && pullOffset.value != Offset.Zero)) {
                    jobHolder.pullJob?.cancel()
                    jobHolder.pullJob = scope.launch {
                        pullOffset.animateTo(Offset.Zero, MotionSpecs.bounceBack<Offset>())
                    }
                }
            }
        }
        .semantics(mergeDescendants = true) {
            role = Role.Button
            if (enabled) {
                semanticsOnClick {
                    latestOnClick()
                    true
                }
            }
        }
}

/**
 * Pulsante icona con rimbalzo elastico al tocco (sostituto diretto di IconButton).
 */
@Composable
fun BouncyIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    pressedScale: Float = 0.86f,
    haptics: Boolean = true,
    content: @Composable () -> Unit
) {
    val contentColor = if (enabled) LocalContentColor.current else LocalContentColor.current.copy(alpha = 0.38f)
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .bounceClick(
                enabled = enabled,
                pressedScale = pressedScale,
                haptics = haptics,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

/**
 * Leggero ingrandimento elastico mentre si trascina uno slider/rotella, con rimbalzo al rilascio.
 */
fun Modifier.bounceDrag(
    isDragging: Boolean,
    activeScale: Float = 1.04f
): Modifier = composed {
    val s by animateFloatAsState(
        targetValue = if (isDragging) activeScale else 1f,
        animationSpec = if (isDragging) MotionSpecs.pop<Float>() else MotionSpecs.bounceBack<Float>(),
        label = "bounceDrag"
    )
    this.graphicsLayer {
        scaleX = s
        scaleY = s
    }
}

/**
 * Solo l'effetto "schiaccia e rimbalza", senza gestire il click.
 * Serve per componenti che hanno già il loro click (es. IconButton):
 *
 *   val src = remember { MutableInteractionSource() }
 *   IconButton(onClick = ..., interactionSource = src, modifier = Modifier.pressScale(src)) { ... }
 */
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.90f
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val s by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = if (pressed) MotionSpecs.pressDown<Float>() else MotionSpecs.bounceBack<Float>(),
        label = "pressScale"
    )
    this.graphicsLayer {
        scaleX = s
        scaleY = s
    }
}

/** Pulsazione continua (es. pulsante di registrazione). `active = false` la ferma. */
fun Modifier.pulse(
    active: Boolean = true,
    minScale: Float = 0.94f,
    maxScale: Float = 1.07f,
    durationMillis: Int = 850
): Modifier = composed {
    val isStarted = rememberIsLifecycleStarted()
    if (!active || !isStarted) {
        this
    } else {
        val transition = rememberInfiniteTransition(label = "pulse")
        val s by transition.animateFloat(
            initialValue = minScale,
            targetValue = maxScale,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulseScale"
        )
        this.graphicsLayer {
            scaleX = s
            scaleY = s
        }
    }
}

/** Scossa orizzontale: incrementa `trigger` ogni volta che vuoi farla partire (es. errore). */
fun Modifier.shake(trigger: Int): Modifier = composed {
    val x = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger > 0) {
            for (v in listOf(-14f, 12f, -9f, 6f, -3f, 0f)) {
                x.animateTo(v, tween(45))
            }
        }
    }
    this.graphicsLayer { translationX = x.value }
}

// ---------------------------------------------------------------------------
// 2. PILLOLA CHE SCORRE (stile barra in basso di ClasseViva / Telegram)
// ---------------------------------------------------------------------------

/**
 * Selettore con pillola che scorre da una voce all'altra "stirandosi" come un elastico:
 * il bordo davanti corre veloce, quello dietro lo segue.
 *
 * `selectedIndex = -1` nasconde la pillola (nessuna voce selezionata).
 *
 * Esempio (lenti UW / W / T):
 *   SlidingSelector(count = 3, selectedIndex = idx, onSelect = { ... }, pillColor = accentColor) { i, selected ->
 *       Text(labels[i], color = if (selected) Color.Black else Color.White)
 *   }
 */
@Composable
fun SlidingSelector(
    count: Int,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    itemWidth: Dp = 52.dp,
    itemHeight: Dp = 36.dp,
    pillColor: Color = Color(0xFFFFD54F),
    cornerRadius: Dp = 12.dp,
    content: @Composable BoxScope.(index: Int, selected: Boolean) -> Unit
) {
    val safeIndex = selectedIndex.coerceIn(0, (count - 1).coerceAtLeast(0))
    val left = remember { Animatable(safeIndex.toFloat()) }
    val right = remember { Animatable(safeIndex + 1f) }
    val pillAlpha by animateFloatAsState(
        targetValue = if (selectedIndex in 0 until count) 1f else 0f,
        animationSpec = tween(180),
        label = "pillAlpha"
    )

    LaunchedEffect(safeIndex) {
        val targetLeft = safeIndex.toFloat()
        val targetRight = safeIndex + 1f
        val movingRight = targetLeft > left.value
        val fast = spring<Float>(dampingRatio = 0.78f, stiffness = 800f)
        val slow = spring<Float>(dampingRatio = 0.82f, stiffness = 280f)
        launch { left.animateTo(targetLeft, if (movingRight) slow else fast) }
        launch { right.animateTo(targetRight, if (movingRight) fast else slow) }
    }

    Box(modifier = modifier.size(width = itemWidth * count, height = itemHeight)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    val cell = size.width / count
                    val l = left.value * cell
                    val r = right.value * cell
                    drawRoundRect(
                        color = pillColor,
                        topLeft = Offset(l, 0f),
                        size = Size((r - l).coerceAtLeast(0f), size.height),
                        cornerRadius = CornerRadius(cornerRadius.toPx()),
                        alpha = pillAlpha
                    )
                }
        )
        Row(modifier = Modifier.matchParentSize()) {
            for (i in 0 until count) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .bounceClick(pressedScale = 0.92f) { onSelect(i) },
                    contentAlignment = Alignment.Center
                ) {
                    this.content(i, i == selectedIndex)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3. MENU / PANNELLI CHE "ESPLODONO" DAL PUNTO DI PARTENZA
// ---------------------------------------------------------------------------

/** Entrata a molla: parte piccolo dal punto `origin` (0..1, 0..1) e si apre. */
fun popEnter(origin: TransformOrigin = TransformOrigin.Center): EnterTransition =
    fadeIn(tween(140)) +
        scaleIn(
            animationSpec = MotionSpecs.pop<Float>(),
            initialScale = 0.55f,
            transformOrigin = origin
        )

/** Uscita rapida: si rimpicciolisce verso lo stesso punto. */
fun popExit(origin: TransformOrigin = TransformOrigin.Center): ExitTransition =
    fadeOut(tween(110)) +
        scaleOut(
            animationSpec = tween(130),
            targetScale = 0.70f,
            transformOrigin = origin
        )

/** Comodo wrapper: AnimatedVisibility già configurata con popEnter / popExit. */
@Composable
fun MotionPopup(
    visible: Boolean,
    modifier: Modifier = Modifier,
    origin: TransformOrigin = TransformOrigin(0.5f, 1f),
    content: @Composable AnimatedVisibilityScope.() -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = popEnter(origin),
        exit = popExit(origin),
        content = content
    )
}

/**
 * Le voci entrano una dopo l'altra (fade + salto dal basso con molla).
 * `index` = posizione nella lista, `visible` = quando parte l'animazione.
 */
fun Modifier.staggeredReveal(
    index: Int,
    visible: Boolean = true,
    stepMillis: Int = 40,
    offsetY: Dp = 14.dp
): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        if (visible) {
            delay(index.coerceAtLeast(0) * stepMillis.toLong())
            progress.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 380f))
        } else {
            progress.snapTo(0f)
        }
    }
    val offsetPx = with(LocalDensity.current) { offsetY.toPx() }
    this.graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = (1f - progress.value) * offsetPx
    }
}

// ---------------------------------------------------------------------------
// 4. SFOCATURA + SCRIM (sfondo che si sfuma quando si apre un menu)
// ---------------------------------------------------------------------------

/**
 * Sfocatura animata (da 0 a `radius`). Funziona da Android 12 (API 31) in su, prima non fa nulla.
 * NON applicarla all'anteprima della fotocamera (PreviewView): usa MotionScrim.
 */
fun Modifier.animatedBlur(active: Boolean, radius: Dp = 18.dp): Modifier = composed {
    if (PerfTier.lowEnd) return@composed this
    val r by animateDpAsState(
        targetValue = if (active) radius else 0.dp,
        animationSpec = tween(280),
        label = "animatedBlur"
    )
    if (r > 0.dp) this.blur(r) else this
}

/** Velo scuro che appare/scompare in dissolvenza; tocca per chiudere. */
@Composable
fun MotionScrim(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Color.Black,
    maxAlpha: Float = 0.55f
) {
    val a by animateFloatAsState(
        targetValue = if (visible) maxAlpha else 0f,
        animationSpec = tween(220),
        label = "scrim"
    )
    if (a > 0.001f) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(color.copy(alpha = a))
                .then(
                    if (visible) Modifier.pointerInput(Unit) { detectTapGestures { onDismiss() } }
                    else Modifier
                )
        )
    }
}

// ---------------------------------------------------------------------------
// 5. TOAST ANIMATO (al posto di Toast.makeText)
// ---------------------------------------------------------------------------

@Stable
class MotionToastState {
    var message by mutableStateOf<String?>(null)
        private set
    var token by mutableIntStateOf(0)
        private set

    /** Ultimo testo mostrato: resta disponibile durante l'animazione di uscita. */
    var lastMessage: String = ""
        private set

    fun show(text: String) {
        lastMessage = text
        message = text
        token += 1
    }

    fun dismiss() {
        message = null
    }
}

@Composable
fun rememberMotionToastState(): MotionToastState = remember { MotionToastState() }

/**
 * Mettilo UNA volta, in cima a tutto (ultimo figlio del Box principale), con un Modifier che
 * lo posiziona, es.  Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp)
 */
@Composable
fun MotionToastHost(
    state: MotionToastState,
    modifier: Modifier = Modifier,
    accent: Color = Color(0xFFFFD54F),
    textColor: Color = Color.Black,
    durationMillis: Long = 2400L
) {
    LaunchedEffect(state.token) {
        if (state.message != null) {
            delay(durationMillis)
            state.dismiss()
        }
    }

    Box(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = state.message != null,
            enter = slideInVertically(
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
                initialOffsetY = { it + 80 }
            ) + fadeIn(tween(160)) + scaleIn(initialScale = 0.92f),
            exit = slideOutVertically(
                animationSpec = tween(200),
                targetOffsetY = { it + 80 }
            ) + fadeOut(tween(160))
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(accent)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = state.lastMessage,
                    color = textColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Chiudi",
                    tint = textColor,
                    modifier = Modifier
                        .size(18.dp)
                        .bounceClick { state.dismiss() }
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 6. DIALOG CON ENTRATA / USCITA A MOLLA
// ---------------------------------------------------------------------------

@Stable
class MotionDialogState {
    internal val transition = MutableTransitionState(false).apply { targetState = true }

    /** Avvia l'animazione di uscita; a fine animazione viene chiamato `onClosed`. */
    fun close() {
        transition.targetState = false
    }
}

@Composable
fun rememberMotionDialogState(): MotionDialogState = remember { MotionDialogState() }

/**
 * Da usare DENTRO `Dialog(...) { }`:
 *
 *   val motion = rememberMotionDialogState()
 *   Dialog(onDismissRequest = { motion.close() }, properties = ...) {
 *       MotionDialogContent(state = motion, onClosed = onDismiss) {
 *           ... contenuto esistente (i bottoni "chiudi" chiamano motion.close()) ...
 *       }
 *   }
 *
 * `origin` = da dove "nasce" il dialog (0..1). Es. miniatura in basso a sinistra: TransformOrigin(0.15f, 0.9f)
 */
@Composable
fun MotionDialogContent(
    state: MotionDialogState,
    onClosed: () -> Unit,
    modifier: Modifier = Modifier,
    origin: TransformOrigin = TransformOrigin.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val t = state.transition
    val latestOnClosed by rememberUpdatedState(onClosed)

    LaunchedEffect(t.currentState, t.targetState) {
        if (!t.currentState && !t.targetState) latestOnClosed()
    }

    AnimatedVisibility(
        visibleState = t,
        modifier = modifier.fillMaxSize(),
        enter = fadeIn(tween(180)) + scaleIn(
            animationSpec = spring(dampingRatio = 0.74f, stiffness = 420f),
            initialScale = 0.86f,
            transformOrigin = origin
        ),
        exit = fadeOut(tween(150)) + scaleOut(
            animationSpec = tween(150),
            targetScale = 0.92f,
            transformOrigin = origin
        )
    ) {
        Box(modifier = Modifier.fillMaxSize(), content = content)
    }
}

// ---------------------------------------------------------------------------
// 7. CAMBIO SCHERMATA / CONTENUTO (dissolvenza + zoom morbido)
// ---------------------------------------------------------------------------

/**
 * Come AnimatedContent, ma con la transizione "morbida" dei video:
 * il vecchio contenuto sfuma e si ingrandisce un filo, il nuovo entra da 94% con dissolvenza.
 */
@Composable
fun <T> MotionContent(
    target: T,
    modifier: Modifier = Modifier,
    content: @Composable AnimatedContentScope.(T) -> Unit
) {
    AnimatedContent(
        targetState = target,
        modifier = modifier,
        transitionSpec = {
            (fadeIn(tween(240, delayMillis = 70)) +
                scaleIn(animationSpec = tween(260, delayMillis = 70), initialScale = 0.94f)) togetherWith
                (fadeOut(tween(110)) +
                    scaleOut(animationSpec = tween(160), targetScale = 1.04f))
        },
        label = "motionContent",
        content = content
    )
}
