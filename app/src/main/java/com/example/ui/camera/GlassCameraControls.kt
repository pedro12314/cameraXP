package com.example.ui.camera

// Barra superiore a pillola di vetro + pannello opzioni con tasti tondi.

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import dev.chrisbanes.haze.HazeState

data class QuickControl(
    val label: String,
    val icon: ImageVector,
    val active: Boolean = false,
    val onClick: () -> Unit
)

private val rim = Brush.verticalGradient(
    listOf(
        Color.White.copy(alpha = 0.45f),
        Color.White.copy(alpha = 0.12f),
        Color.White.copy(alpha = 0.02f)
    )
)

private fun Modifier.frostedButtonGlass(active: Boolean, accent: Color) = this
    .clip(CircleShape)
    .background(
        if (active) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
        CircleShape
    )
    .then(
        if (active) Modifier.border(1.dp, accent.copy(alpha = 0.50f), CircleShape)
        else Modifier.border(1.dp, rim, CircleShape)
    )

/** grid · flash · formato · HDR · puntini. Passa hdr = null se l'app non lo supporta. */
@Composable
fun GlassCameraBar(
    grid: QuickControl,
    flash: QuickControl,
    aspectLabel: String,
    onAspect: () -> Unit,
    hdr: QuickControl?,
    onMore: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
    glassModifier: Modifier? = null
) {
    val barSurface = glassModifier ?: Modifier.liquidGlassBottomCard(shape = CircleShape)
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).height(52.dp)
            .then(barSurface).padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOfNotNull(grid, flash).forEach { BarIcon(it, accent) }
        Box(Modifier.size(48.dp).clickable(onClick = onAspect), contentAlignment = Alignment.Center) {
            Text(
                aspectLabel, color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.border(1.5.dp, accent, RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 4.dp)
            )
        }
        hdr?.let { BarIcon(it, accent) }
        Box(
            Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onMore)
                .testTag("camera_more_button").semantics { contentDescription = "Altre opzioni" },
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(22.dp, 14.dp)) {
                for (row in 0..1) for (col in 0..2) drawCircle(
                    Color.White, radius = 2.dp.toPx(),
                    center = Offset(2.dp.toPx() + col * 9.dp.toPx(), 2.dp.toPx() + row * 10.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun BarIcon(c: QuickControl, accent: Color) {
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = c.onClick), contentAlignment = Alignment.Center) {
        Icon(c.icon, c.label, tint = if (c.active) accent else Color.White, modifier = Modifier.size(24.dp))
    }
}

/** Da mettere come ULTIMO figlio del Box a tutto schermo della fotocamera. */
@Composable
fun QuickControlsPanel(
    visible: Boolean,
    controls: List<QuickControl>,
    accent: Color,
    onDismiss: () -> Unit,
    hazeState: HazeState? = null,
    backdrop: Backdrop? = null
) {
    BackHandler(enabled = visible, onBack = onDismiss)
    val panelShape = RoundedCornerShape(36.dp)
    Box(Modifier.fillMaxSize()) {
        if (visible) Box(
            Modifier.fillMaxSize().clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss
            )
        )
        AnimatedVisibility(
            visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it / 2 } + fadeIn(),
            exit = slideOutVertically { it / 2 } + fadeOut()
        ) {
            Column(
                Modifier.navigationBarsPadding().padding(12.dp).fillMaxWidth()
                    .liquidGlassBottomCard(
                        backdrop = backdrop,
                        hazeState = hazeState,
                        shape = panelShape
                    )
                    // assorbe i tocchi: non chiude toccando tra i tasti
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(vertical = 22.dp, horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                controls.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { c ->
                            val tint = if (c.active) accent else Color.White
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier.size(60.dp)
                                        .frostedButtonGlass(active = c.active, accent = accent)
                                        .clickable(onClick = c.onClick),
                                    contentAlignment = Alignment.Center
                                ) { Icon(c.icon, c.label, tint = tint, modifier = Modifier.size(26.dp)) }
                                Spacer(Modifier.height(8.dp))
                                Text(c.label.uppercase(), color = tint, fontSize = 12.sp, letterSpacing = 0.5.sp)
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}
