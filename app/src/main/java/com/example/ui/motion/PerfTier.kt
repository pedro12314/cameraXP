package com.example.ui.motion

/*
 * PerfTier.kt - decide se il dispositivo e' di fascia bassa e riduce gli effetti costosi.
 * - vetro liquido (backdrop + lente) -> vetro semplificato (solo tinta e bordi)
 * - blur pesanti su immagini a schermo intero -> nessun blur (sfondo piu' nitido, ma fluido)
 * - ombre elevate dentro contenuti animati -> disabilitate su fascia bassa
 * - animazioni infinite -> messe in pausa quando l'app non e' visibile (Lifecycle-aware)
 * Il valore automatico si basa su memoria dell'app, numero di core e versione di Android.
 * [override] permette all'utente (o ai test) di forzare la modalita'.
 */

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.DefaultShadowColor
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

object PerfTier {
    private var _override by mutableStateOf<Boolean?>(null)

    /** null = automatico, true/false = forzato dall'utente. */
    var override: Boolean?
        get() = _override
        set(value) {
            _override = value
        }

    private val auto: Boolean by lazy {
        val heapMb = Runtime.getRuntime().maxMemory() / (1024L * 1024L)
        heapMb < 256L ||
            Runtime.getRuntime().availableProcessors() <= 4 ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
    }

    val lowEnd: Boolean get() = _override ?: auto
}

/** Blur solo se il dispositivo lo regge: altrimenti l'immagine resta nitida ma fluida. */
fun Modifier.perfBlur(radius: Dp): Modifier =
    if (PerfTier.lowEnd) this else this.blur(radius)

/** Ombra solo se il dispositivo lo regge: evita passaggi di elevation costosi su fascia bassa. */
fun Modifier.perfShadow(
    elevation: Dp,
    shape: Shape = RectangleShape,
    clip: Boolean = elevation > 0.dp,
    ambientColor: Color = DefaultShadowColor,
    spotColor: Color = DefaultShadowColor
): Modifier =
    if (PerfTier.lowEnd || elevation <= 0.dp) this
    else this.shadow(
        elevation = elevation,
        shape = shape,
        clip = clip,
        ambientColor = ambientColor,
        spotColor = spotColor
    )

/**
 * Restituisce true solo mentre il LifecycleOwner corrente è almeno STARTED.
 * Usato per mettere in pausa le animazioni infinite quando l'app è in background.
 */
@Composable
fun rememberIsLifecycleStarted(): Boolean {
    val lifecycleOwner = LocalLifecycleOwner.current
    var started by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            started = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return started
}
