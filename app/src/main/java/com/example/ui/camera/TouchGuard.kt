package com.example.ui.camera

// =============================================================================
//  Isolamento del touch tra pannelli sovrapposti + sonda di debug delle hit-box.
//  In Compose `background` NON ferma i tocchi: se il pannello in alto non ha nodi
//  pointer sotto il dito, l'evento arriva al fratello disegnato sotto.
// =============================================================================

import android.util.Log
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/** Superficie opaca al tocco: i fratelli sotto non ricevono nulla. Non consuma, scroll e swipe interni restano. */
fun Modifier.blockTouchThrough(): Modifier = pointerInput(Unit) {}

/** Quando [disabled] è true (pannello in uscita) consuma i tocchi prima che arrivino ai figli. */
fun Modifier.ignoreTouchesWhen(disabled: Boolean): Modifier = pointerInput(disabled) {
    if (!disabled) return@pointerInput
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}

/** Pagina di un AnimatedContent: non lascia passare tocchi e, mentre esce, non reagisce. */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun AnimatedVisibilityScope.PageGuard(content: @Composable () -> Unit) {
    val exiting = transition.targetState == EnterExitState.PostExit
    Box(
        Modifier.ignoreTouchesWhen(exiting).blockTouchThrough(),
        propagateMinConstraints = true
    ) { content() }
}

// ─────────────────────────── Debug hit-box ───────────────────────────

/** true SOLO in sviluppo: disegna i bordi e logga i tocchi (logcat: TouchProbe). */
const val TOUCH_DEBUG = false

fun Modifier.touchProbe(tag: String, color: Color): Modifier =
    if (TOUCH_DEBUG) this.then(ProbeElement(tag, color)) else this

private data class ProbeElement(val tag: String, val color: Color) : ModifierNodeElement<ProbeNode>() {
    override fun create() = ProbeNode(tag, color)
    override fun update(node: ProbeNode) { node.tag = tag; node.color = color }
}

private class ProbeNode(var tag: String, var color: Color) :
    Modifier.Node(), PointerInputModifierNode, DrawModifierNode {

    // La sonda non deve cambiare l'hit-test, altrimenti nasconderebbe il bug che misura.
    override fun sharePointerInputWithSiblings() = true

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pass != PointerEventPass.Initial || pointerEvent.type != PointerEventType.Press) return
        pointerEvent.changes.forEach {
            Log.d("TouchProbe", "$tag x=${it.position.x.toInt()} y=${it.position.y.toInt()} box=${bounds.width}x${bounds.height}")
        }
    }

    override fun onCancelPointerInput() {}

    override fun ContentDrawScope.draw() {
        drawContent()
        drawRect(color, style = Stroke(2.dp.toPx()))
    }
}
