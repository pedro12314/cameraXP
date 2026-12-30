package com.example.ui.camera

/*
 * PhotoEditorScreen.kt - editor foto a schermo intero, aperto dal viewer della galleria (pulsante "Modifica").
 * Schede: AI | Luce | Colore | Dettagli | Filtri | Ritaglio.
 * Salva SEMPRE una copia (EDIT_...) in Pictures/CAMERA_XP: l'originale non viene toccato.
 */

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import com.example.ui.motion.BouncyIconButton
import com.example.ui.motion.bounceClick
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

// Le dimensioni (bozza / anteprima / salvataggio) dipendono dal telefono: vedi EditPerf in PhotoEditEngine.kt

private fun Trans6.tr(en: String, itText: String): String = this(en, itText, en, en, en, en)

private fun scaleLong(b: Bitmap, side: Int): Bitmap {
    val m = max(b.width, b.height)
    if (m <= side) return b
    val s = side.toFloat() / m
    return Bitmap.createScaledBitmap(b, max(1, (b.width * s).roundToInt()), max(1, (b.height * s).roundToInt()), true)
}

internal val LocalEditCloseRequestHost = compositionLocalOf<MutableState<(() -> Boolean)?>> {
    mutableStateOf(null)
}

internal val LocalEditDrawerVisible = compositionLocalOf { true }

@Composable
fun PhotoEditorScreen(
    media: AppMedia,
    accentColor: Color,
    trans: Trans6,
    onClose: () -> Unit,
    onSaved: (Uri) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // sorgenti: 0 originale, 1 Migliora AI locale, 2 Gemini (anteprime) + originale a piena risoluzione
    val perf = remember { EditPerf.forDevice(context) }
    val sessions = remember { EditSessions(perf.draftSide) }
    val shownState = remember { mutableStateOf<Bitmap?>(null) }   // letto SOLO da EditorPreviewBox
    val previews = remember { mutableStateListOf<Bitmap?>(null, null, null) }
    var geminiFull by remember { mutableStateOf<Bitmap?>(null) }

    var st by remember { mutableStateOf(EditState()) }
    var committed by remember { mutableStateOf(EditState()) }
    val undo = remember { mutableStateListOf<EditState>() }
    val redo = remember { mutableStateListOf<EditState>() }
    fun commit() { if (st != committed) { undo.add(committed); redo.clear(); committed = st } }
    fun apply(n: EditState) { st = n; commit() }

    var tab by remember { mutableIntStateOf(0) }
    var comparing by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    val dirty by remember { derivedStateOf { st != EditState() } }   // non ricompone la schermata ad ogni tick dello slider

    LaunchedEffect(media.uri) {
        // decodifica solo a risoluzione da anteprima: apertura veloce e poca RAM (prima 4096 px = ~64 MB)
        val f = GalleryThumbs.loadFull(context, media.uri, perf.fineSide * 5 / 4)
        if (f == null) { Toast.makeText(context, trans.tr("Cannot open photo", "Impossibile aprire la foto"), Toast.LENGTH_SHORT).show(); onClose(); return@LaunchedEffect }
        val small = withContext(Dispatchers.Default) { scaleLong(f, perf.fineSide) }
        if (small !== f) f.recycle()
        previews[0] = small
    }

    // Anteprima live a due fasi: BOZZA piccola subito (fluida anche su telefoni lenti) e, quando ti fermi,
    // versione FINALE nitida. Un nuovo movimento annulla il lavoro in corso (collectLatest).
    LaunchedEffect(Unit) {
        snapshotFlow { st to previews.toList() }.collectLatest { (s0, _) ->
            val idx = if (previews[s0.source] != null) s0.source else 0
            val base = previews[idx] ?: return@collectLatest
            val t0 = SystemClock.elapsedRealtime()
            shownState.value = sessions.draft(idx, base).render(s0)
            sessions.noteDraftTime(SystemClock.elapsedRealtime() - t0)
            delay(perf.idleMs)
            shownState.value = sessions.fine(idx, base).render(s0)
        }
    }

    val drawerVisible = LocalEditDrawerVisible.current
    val closeRequestHost = LocalEditCloseRequestHost.current
    val currentDirty by rememberUpdatedState(dirty)
    val currentOnClose by rememberUpdatedState(onClose)
    DisposableEffect(closeRequestHost) {
        closeRequestHost.value = {
            if (currentDirty) {
                confirmExit = true
                false
            } else {
                currentOnClose()
                true
            }
        }
        onDispose { closeRequestHost.value = null }
    }

    BackHandler(enabled = drawerVisible && !confirmExit) {
        if (dirty) confirmExit = true else onClose()
    }

    fun toastErr(e: Throwable) {
        val msg = when {
            e is java.net.UnknownHostException ||
                e is java.net.ConnectException ||
                e is java.net.NoRouteToHostException ||
                e is java.net.SocketTimeoutException ||
                e is javax.net.ssl.SSLException ||
                e is java.io.IOException ->
                trans.tr(
                    "No internet connection. Check your network and try again.",
                    "Connessione internet assente. Controlla la rete e riprova."
                )
            e.message?.contains("HTTP 429") == true ->
                trans.tr(
                    "Too many requests. Please wait a moment.",
                    "Troppe richieste. Riprova tra qualche istante."
                )
            else -> trans.tr("AI not available", "AI non disponibile") +
                (e.message?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: "")
        }
        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
    }

    suspend fun applyLocalAutoTone(base: Bitmap) {
        val a = withContext(Dispatchers.Default) { PhotoEditEngine.autoAdjust(base) }
        apply(
            st.copy(
                exposure = a.exposure,
                contrast = a.contrast,
                shadows = a.shadows,
                highlights = a.highlights,
                warmth = a.warmth,
                tint = a.tint,
                vibrance = a.vibrance,
                saturation = a.saturation,
                sharpness = a.sharpness,
                clarity = a.clarity
            )
        )
    }

    val foldState = rememberFoldState()
    val density = LocalDensity.current

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val adaptiveSpec = remember(maxWidth, maxHeight, foldState, density) {
            computeAdaptiveLayoutSpec(maxWidth, maxHeight, density, foldState)
        }
        val topBarContent: @Composable () -> Unit = {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EdIcon(Icons.Default.Close, accentColor) { if (dirty) confirmExit = true else onClose() }
                Spacer(Modifier.weight(1f))
                EdIcon(Icons.Default.Undo, accentColor, enabled = undo.isNotEmpty()) {
                    redo.add(st); val p = undo.removeAt(undo.lastIndex); st = p; committed = p
                }
                EdIcon(Icons.Default.Redo, accentColor, enabled = redo.isNotEmpty()) {
                    undo.add(st); val n = redo.removeAt(redo.lastIndex); st = n; committed = n
                }
                // tieni premuto = vedi l'originale
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(0.1f))
                        .pointerInput(Unit) { detectTapGestures(onPress = { comparing = true; tryAwaitRelease(); comparing = false }) },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.Compare, null, tint = if (comparing) accentColor else Color.White) }
                Spacer(Modifier.width(4.dp))
                val saveEnabled = dirty && !saving && previews[0] != null
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (saveEnabled) accentColor else Color.White.copy(0.12f))
                        .bounceClick(enabled = saveEnabled) {
                            scope.launch {
                                saving = true
                                val snapshot = st
                                var side = perf.exportSide
                                var uri: Uri? = null
                                for (attempt in 0..2) {
                                    try {
                                        uri = exportCopy(context, media.uri, snapshot, side, geminiFull)
                                        break
                                    } catch (c: CancellationException) {
                                        throw c
                                    } catch (oom: OutOfMemoryError) {
                                        // poca RAM: riprova con una copia piu' piccola invece di chiudere l'app
                                        side = (side * 0.7f).toInt()
                                        System.gc()
                                    } catch (e: Throwable) {
                                        break
                                    }
                                }
                                if (uri != null) {
                                    Toast.makeText(context, trans.tr("Saved a copy", "Copia salvata"), Toast.LENGTH_SHORT).show()
                                    onSaved(uri)
                                } else Toast.makeText(context, trans.tr("Save failed", "Salvataggio non riuscito"), Toast.LENGTH_SHORT).show()
                                saving = false
                            }
                        }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        trans.tr("Save", "Salva"),
                        fontWeight = FontWeight.Bold,
                        color = if (saveEnabled) Color.Black else Color.White.copy(0.38f)
                    )
                }
            }
        }

        val photoPreviewContent: @Composable (Modifier) -> Unit = { previewMod ->
            EditorPreviewBox(
                modifier = previewMod,
                shown = shownState,
                original = previews[0],
                comparing = comparing,
                accent = accentColor,
                originalLabel = trans.tr("Original", "Originale")
            )
        }

        val toolPanelContent: @Composable (Modifier) -> Unit = { panelMod ->
            Column(panelMod.verticalScroll(rememberScrollState()).padding(top = 6.dp)) {
                when (tab) {
                    0 -> AiPanel(st, busy, accentColor, trans,
                        onAuto = {
                            val base = previews[0] ?: return@AiPanel
                            scope.launch {
                                val a = withContext(Dispatchers.Default) { PhotoEditEngine.autoAdjust(base) }
                                apply(st.copy(exposure = a.exposure, contrast = a.contrast, shadows = a.shadows, highlights = a.highlights,
                                    warmth = a.warmth, tint = a.tint, vibrance = a.vibrance, saturation = a.saturation,
                                    sharpness = a.sharpness, clarity = a.clarity))
                            }
                        },
                        onLocalAi = {
                            val base = previews[0] ?: return@AiPanel
                            if (st.source == 1) { apply(st.copy(source = 0)); return@AiPanel }
                            scope.launch {
                                busy = "local"
                                try {
                                    previews[1] = withContext(Dispatchers.Default) { PhotoPostProcessor.process(base, PostProcessOptions()) }
                                    apply(st.copy(source = 1))
                                } catch (c: CancellationException) {
                                    throw c
                                } catch (e: Throwable) {
                                    toastErr(e)
                                } finally {
                                    busy = null
                                }
                            }
                        },
                        onGeminiTone = {
                            val base = previews[0] ?: return@AiPanel
                            scope.launch {
                                busy = "tone"
                                try {
                                    val launched = launchGeminiImageHandoff(
                                        context = context,
                                        bitmap = base,
                                        prompt = GEMINI_SMART_TONES_PROMPT,
                                        chooserTitle = trans.tr("Share with Gemini", "Condividi con Gemini")
                                    )
                                    if (!launched) {
                                        applyLocalAutoTone(base)
                                    }
                                } catch (c: CancellationException) {
                                    throw c
                                } catch (_: Throwable) {
                                    applyLocalAutoTone(base)
                                } finally {
                                    busy = null
                                }
                            }
                        },
                        onGeminiRecreate = {
                            val base = previews[0] ?: return@AiPanel
                            scope.launch {
                                busy = "gemini"
                                try {
                                    val launched = launchGeminiImageHandoff(
                                        context = context,
                                        bitmap = base,
                                        prompt = GEMINI_RECREATE_PROMPT,
                                        chooserTitle = trans.tr("Share with Gemini", "Condividi con Gemini")
                                    )
                                    if (!launched) {
                                        applyLocalAutoTone(base)
                                    }
                                } catch (c: CancellationException) {
                                    throw c
                                } catch (_: Throwable) {
                                    applyLocalAutoTone(base)
                                } finally {
                                    busy = null
                                }
                            }
                        })
                    1 -> {
                        EdSlider(trans.tr("Exposure", "Esposizione"), st.exposure, -1f, 1f, accentColor, { st = st.copy(exposure = it) }, ::commit)
                        EdSlider(trans.tr("Contrast", "Contrasto"), st.contrast, -1f, 1f, accentColor, { st = st.copy(contrast = it) }, ::commit)
                        EdSlider(trans.tr("Highlights", "Luci"), st.highlights, -1f, 1f, accentColor, { st = st.copy(highlights = it) }, ::commit)
                        EdSlider(trans.tr("Shadows", "Ombre"), st.shadows, -1f, 1f, accentColor, { st = st.copy(shadows = it) }, ::commit)
                    }
                    2 -> {
                        EdSlider(trans.tr("Saturation", "Saturazione"), st.saturation, -1f, 1f, accentColor, { st = st.copy(saturation = it) }, ::commit)
                        EdSlider(trans.tr("Vibrance", "Vividezza"), st.vibrance, -1f, 1f, accentColor, { st = st.copy(vibrance = it) }, ::commit)
                        EdSlider(trans.tr("Warmth", "Temperatura"), st.warmth, -1f, 1f, accentColor, { st = st.copy(warmth = it) }, ::commit)
                        EdSlider(trans.tr("Tint", "Tinta"), st.tint, -1f, 1f, accentColor, { st = st.copy(tint = it) }, ::commit)
                        EdSlider(trans.tr("Fade", "Dissolvenza"), st.fade, 0f, 1f, accentColor, { st = st.copy(fade = it) }, ::commit)
                    }
                    3 -> {
                        EdSlider(trans.tr("Sharpness", "Nitidezza"), st.sharpness, 0f, 1f, accentColor, { st = st.copy(sharpness = it) }, ::commit)
                        EdSlider(trans.tr("Clarity", "Chiarezza"), st.clarity, 0f, 1f, accentColor, { st = st.copy(clarity = it) }, ::commit)
                        EdSlider(trans.tr("Noise reduction", "Riduzione rumore"), st.denoise, 0f, 1f, accentColor, { st = st.copy(denoise = it) }, ::commit)
                        EdSlider(trans.tr("Vignette", "Vignettatura"), st.vignette, -1f, 1f, accentColor, { st = st.copy(vignette = it) }, ::commit)
                    }
                    4 -> {
                        val thumbBase = remember(previews[0]) { previews[0]?.let { scaleLong(it, 96) } }
                        val thumbs by produceState<List<Bitmap>>(emptyList(), thumbBase) {
                            value = thumbBase?.let { b -> EditFilters.all.indices.map { PhotoEditEngine.render(b, EditState(filter = it)) } } ?: emptyList()
                        }
                        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            itemsIndexed(EditFilters.all) { i, f ->
                                val sel = st.filter == i
                                Column(horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.bounceClick { apply(st.copy(filter = i, filterAmount = 1f)) }) {
                                    Box(Modifier.size(72.dp).clip(RoundedCornerShape(12.dp))
                                        .border(if (sel) BorderStroke(2.dp, accentColor) else BorderStroke(1.dp, Color.White.copy(0.15f)), RoundedCornerShape(12.dp))) {
                                        thumbs.getOrNull(i)?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                                    }
                                    Text(trans.tr(f.en, f.itName), color = if (sel) accentColor else Color.White.copy(0.8f), fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                        }
                        if (st.filter != 0) EdSlider(trans.tr("Intensity", "Intensità"), st.filterAmount, 0f, 1f, accentColor, { st = st.copy(filterAmount = it) }, ::commit, signed = false)
                    }
                    5 -> {
                        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(EditAspects.labels) { i, label ->
                                val sel = st.aspect == i
                                Text(label, color = if (sel) Color.Black else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(if (sel) accentColor else Color.White.copy(0.1f))
                                        .bounceClick { apply(st.copy(aspect = i)) }.padding(horizontal = 14.dp, vertical = 8.dp))
                            }
                        }
                        EdSlider(trans.tr("Straighten", "Raddrizza"), st.straighten, -30f, 30f, accentColor, { st = st.copy(straighten = it) }, ::commit, degrees = true)
                        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            EdChip(Icons.Default.RotateLeft, trans.tr("Rotate", "Ruota"), accentColor) { apply(st.copy(rotation = (st.rotation + 3) % 4)) }
                            EdChip(Icons.Default.Flip, trans.tr("Mirror", "Specchia"), accentColor) { apply(st.copy(flipH = !st.flipH)) }
                            EdChip(Icons.Default.Refresh, trans.tr("Reset", "Azzera"), accentColor) { apply(EditState()) }
                        }
                    }
                }
            }
        }

        val tabsBarContent: @Composable (Modifier) -> Unit = { barMod ->
            Row(barMod.padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                val tabs = listOf(
                    Icons.Default.AutoAwesome to trans.tr("AI", "AI"),
                    Icons.Default.WbSunny to trans.tr("Light", "Luce"),
                    Icons.Default.Palette to trans.tr("Color", "Colore"),
                    Icons.Default.Details to trans.tr("Detail", "Dettagli"),
                    Icons.Default.PhotoFilter to trans.tr("Filters", "Filtri"),
                    Icons.Default.Crop to trans.tr("Crop", "Ritaglio")
                )
                tabs.forEachIndexed { i, (icon, label) ->
                    Column(Modifier.clip(RoundedCornerShape(12.dp)).bounceClick { tab = i }.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(icon, label, tint = if (tab == i) accentColor else Color.White.copy(0.65f))
                        Text(label, fontSize = 10.sp, color = if (tab == i) accentColor else Color.White.copy(0.65f))
                    }
                }
            }
        }

        when {
            adaptiveSpec.useSideCameraSplit -> {
                val isBook = adaptiveSpec.foldState.posture == FoldPosture.BOOK && adaptiveSpec.hingeLeftDp > 0.dp
                val rightPaneWidth = if (isBook) {
                    (adaptiveSpec.maxWidth - adaptiveSpec.hingeRightDp).coerceAtLeast(240.dp)
                } else {
                    adaptiveSpec.cameraSideDeckWidthDp.coerceIn(300.dp, 400.dp)
                }
                Row(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                    val leftPaneModifier = if (isBook) {
                        Modifier.width(adaptiveSpec.hingeLeftDp).fillMaxHeight()
                    } else {
                        Modifier.weight(1f).fillMaxHeight()
                    }
                    Column(leftPaneModifier) {
                        topBarContent()
                        photoPreviewContent(Modifier.weight(1f).fillMaxWidth().padding(bottom = 8.dp))
                    }
                    if (isBook && adaptiveSpec.hingeRightDp > adaptiveSpec.hingeLeftDp) {
                        Spacer(Modifier.width(adaptiveSpec.hingeRightDp - adaptiveSpec.hingeLeftDp))
                    }
                    Column(
                        modifier = Modifier
                            .width(rightPaneWidth)
                            .fillMaxHeight()
                            .background(Color(0xFF0E0E12))
                            .padding(horizontal = 6.dp, vertical = 8.dp)
                    ) {
                        toolPanelContent(Modifier.weight(1f).fillMaxWidth())
                        tabsBarContent(Modifier.fillMaxWidth())
                    }
                }
            }
            adaptiveSpec.useTabletopCameraSplit -> {
                Column(Modifier.fillMaxSize()) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .height(adaptiveSpec.hingeTopDp)
                            .statusBarsPadding()
                    ) {
                        topBarContent()
                        photoPreviewContent(Modifier.weight(1f).fillMaxWidth().padding(bottom = 6.dp))
                    }
                    Spacer(Modifier.height((adaptiveSpec.hingeBottomDp - adaptiveSpec.hingeTopDp).coerceAtLeast(0.dp)))
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(Color(0xFF0E0E12))
                            .navigationBarsPadding()
                    ) {
                        toolPanelContent(Modifier.weight(1f).widthIn(max = 640.dp).fillMaxWidth().align(Alignment.CenterHorizontally))
                        tabsBarContent(Modifier.widthIn(max = 640.dp).fillMaxWidth().align(Alignment.CenterHorizontally))
                    }
                }
            }
            else -> {
                Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                    topBarContent()
                    photoPreviewContent(Modifier.weight(1f).fillMaxWidth())
                    toolPanelContent(
                        Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .align(Alignment.CenterHorizontally)
                            .heightIn(min = 150.dp, max = 250.dp)
                    )
                    tabsBarContent(
                        Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .align(Alignment.CenterHorizontally)
                    )
                }
            }
        }

        if (busy != null || saving) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(0.6f)).pointerInput(Unit) { detectTapGestures { } }, contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = accentColor)
                    Text(
                        if (saving) trans.tr("Saving…", "Salvataggio…") else trans.tr("AI is working…", "L'AI sta lavorando…"),
                        color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            containerColor = Color(0xFF1C1C1F),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(0.7f),
            title = { Text(trans.tr("Discard changes?", "Scartare le modifiche?")) },
            text = { Text(trans.tr("Your edits will be lost.", "Le modifiche andranno perse.")) },
            confirmButton = { Box(Modifier.clip(CircleShape).bounceClick { confirmExit = false; onClose() }.padding(horizontal = 12.dp, vertical = 8.dp)) { Text(trans.tr("Discard", "Scarta"), color = Color(0xFFFF5252), fontWeight = FontWeight.SemiBold) } },
            dismissButton = { Box(Modifier.clip(CircleShape).bounceClick { confirmExit = false }.padding(horizontal = 12.dp, vertical = 8.dp)) { Text(trans.tr("Keep editing", "Continua"), color = accentColor, fontWeight = FontWeight.SemiBold) } }
        )
    }
}

@Composable
private fun AiPanel(
    st: EditState, busy: String?, accent: Color, trans: Trans6,
    onAuto: () -> Unit, onLocalAi: () -> Unit, onGeminiTone: () -> Unit, onGeminiRecreate: () -> Unit
) {
    @Composable
    fun card(icon: ImageVector, title: String, sub: String, active: Boolean, onClick: () -> Unit) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(if (active) 0.14f else 0.07f))
                .border(if (active) BorderStroke(1.5.dp, accent) else BorderStroke(0.dp, Color.Transparent), RoundedCornerShape(16.dp))
                .bounceClick(enabled = busy == null) { onClick() }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, null, tint = accent)
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(sub, color = Color.White.copy(0.6f), fontSize = 11.sp)
            }
            if (active) Icon(Icons.Default.Check, null, tint = accent)
        }
    }
    card(Icons.Default.AutoFixHigh, trans.tr("Auto enhance", "Migliora in automatico"),
        trans.tr("Analyzes the photo and sets light & color. Instant, offline.", "Analizza la foto e regola luce e colore. Istantaneo, offline."), false, onAuto)
    card(Icons.Default.Hd, trans.tr("Detail & noise AI", "Dettagli e rumore AI"),
        trans.tr("Cleans noise and recovers detail on the device.", "Pulisce il rumore e recupera dettaglio sul telefono."), st.source == 1, onLocalAi)
    card(Icons.Default.Tune, trans.tr("Smart tones (Gemini)", "Toni intelligenti (Gemini)"),
        trans.tr("Copies a prompt and opens the photo in Gemini.", "Copia il prompt e apre la foto in Gemini."), false, onGeminiTone)
    card(Icons.Default.AutoAwesome, trans.tr("Recreate with Gemini", "Ricrea con Gemini"),
        trans.tr("Copies a prompt and shares the photo with Gemini.", "Copia il prompt e invia la foto a Gemini."), false, onGeminiRecreate)
}

private const val GEMINI_PACKAGE_NAME = "com.google.android.apps.bard"
private const val GEMINI_HANDOFF_TOAST = "Prompt copiato: incollalo in Gemini"
private const val GEMINI_HANDOFF_PREFIX = "gemini_handoff_"
private const val GEMINI_HANDOFF_MAX_AGE_MS = 60L * 60L * 1000L // 1 ora

private const val GEMINI_SMART_TONES_PROMPT =
    "Analizza questa foto e dammi i valori numerici consigliati per sistemarla in modo naturale (esposizione, contrasto, alte luci, ombre, bilanciamento del bianco, saturazione e nitidezza). Spiega in 2 righe cosa correggere e perché, senza stravolgere la scena."

private const val GEMINI_RECREATE_PROMPT =
    "Ricrea questa foto mantenendo soggetto, composizione e prospettiva riconoscibili, ma migliora luce, pulizia e qualità generale. Specifica se preferisci uno stile realistico/editoriale o più cinematografico, evitando artefatti evidenti sul testo o sui bordi."

private suspend fun launchGeminiImageHandoff(
    context: Context,
    bitmap: Bitmap,
    prompt: String,
    chooserTitle: String
): Boolean {
    val contentUri = withContext(Dispatchers.IO) {
        runCatching {
            val imagesDir = File(context.cacheDir, "images").apply { mkdirs() }
            val cutoff = System.currentTimeMillis() - GEMINI_HANDOFF_MAX_AGE_MS
            imagesDir.listFiles()?.forEach { f ->
                if (f.name.startsWith(GEMINI_HANDOFF_PREFIX) && f.lastModified() < cutoff) {
                    runCatching { f.delete() }
                }
            }
            val tempFile = File(imagesDir, "${GEMINI_HANDOFF_PREFIX}${System.currentTimeMillis()}.jpg")
            FileOutputStream(tempFile).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)) {
                    return@runCatching null
                }
            }
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempFile
            )
        }.getOrNull()
    } ?: return false

    // Copia negli appunti il prompt esatto prima dell'handoff
    runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Gemini Prompt", prompt))
    }

    val isGeminiInstalled = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                GEMINI_PACKAGE_NAME,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(GEMINI_PACKAGE_NAME, 0)
        }
        true
    }.getOrDefault(false)

    val baseIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/jpeg"
        putExtra(Intent.EXTRA_STREAM, contentUri)
        putExtra(Intent.EXTRA_TEXT, prompt)
        clipData = ClipData(
            "Photo and Prompt",
            arrayOf("image/jpeg", "text/plain"),
            ClipData.Item(prompt, null, contentUri)
        )
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (context !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    val launchedDirect = if (isGeminiInstalled) {
        val directIntent = Intent(baseIntent).apply {
            setPackage(GEMINI_PACKAGE_NAME)
        }
        if (directIntent.resolveActivity(context.packageManager) != null) {
            runCatching {
                context.grantUriPermission(
                    GEMINI_PACKAGE_NAME,
                    contentUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            runCatching {
                Toast.makeText(context, GEMINI_HANDOFF_TOAST, Toast.LENGTH_SHORT).show()
                context.startActivity(directIntent)
                true
            }.getOrDefault(false)
        } else {
            false
        }
    } else {
        false
    }

    if (launchedDirect) return true

    val chooser = Intent.createChooser(baseIntent, chooserTitle).apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (context !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    return runCatching {
        if (baseIntent.resolveActivity(context.packageManager) != null) {
            Toast.makeText(context, GEMINI_HANDOFF_TOAST, Toast.LENGTH_SHORT).show()
            context.startActivity(chooser)
            true
        } else {
            false
        }
    }.getOrDefault(false)
}

@Composable
private fun EdSlider(
    label: String, value: Float, min: Float, max: Float, accent: Color,
    onChange: (Float) -> Unit, onCommit: () -> Unit, signed: Boolean = true, degrees: Boolean = false
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().pointerInput(Unit) { detectTapGestures(onDoubleTap = { onChange(0f); onCommit() }) },
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = Color.White.copy(0.85f), fontSize = 13.sp)
            val txt = if (degrees) "%.1f°".format(value) else "${(value * 100).roundToInt()}"
            Text(txt, color = if (abs(value) > 0.001f) accent else Color.White.copy(0.5f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value, onValueChange = onChange, onValueChangeFinished = onCommit, valueRange = min..max,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = Color.White.copy(0.18f))
        )
    }
}

@Composable
private fun EdIcon(icon: ImageVector, accent: Color, enabled: Boolean = true, onClick: () -> Unit) {
    BouncyIconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(0.1f))) {
        Icon(icon, null, tint = if (enabled) Color.White else Color.White.copy(0.3f))
    }
}

@Composable
private fun EdChip(icon: ImageVector, label: String, accent: Color, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(18.dp)).background(Color.White.copy(0.1f)).bounceClick { onClick() }.padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp))
        Text(label, color = Color.White, fontSize = 12.sp)
    }
}


// =====================================================================================================
//  Ottimizzazioni (fascia bassa)
// =====================================================================================================

/** Sessioni di rendering in cache: bozza piccola + finale, per ciascuna sorgente (0 originale, 1 AI, 2 Gemini). */
private class EditSessions(var draftSide: Int) {
    private val srcs = arrayOfNulls<Bitmap>(3)
    private val fines = arrayOfNulls<EditSession>(3)
    private val drafts = arrayOfNulls<EditSession>(3)
    private var ema = 0f

    fun fine(i: Int, bmp: Bitmap): EditSession {
        if (srcs[i] !== bmp) { srcs[i] = bmp; fines[i] = EditSession(bmp); drafts[i] = null }
        return fines[i]!!
    }

    fun draft(i: Int, bmp: Bitmap): EditSession {
        fine(i, bmp)
        var d = drafts[i]
        if (d == null) { d = EditSession(scaleLong(bmp, draftSide)); drafts[i] = d }
        return d
    }

    /** Se la bozza impiega troppo (>42 ms in media) la rimpicciolisce: l'app si adatta da sola al telefono. */
    fun noteDraftTime(ms: Long) {
        ema = if (ema == 0f) ms.toFloat() else ema * 0.7f + ms * 0.3f
        if (ema > 42f && draftSide > 320) {
            draftSide = (draftSide * 0.8f).toInt().coerceAtLeast(320)
            drafts.fill(null)
            ema = 0f
        }
    }
}

/** Foto in anteprima: legge lo stato "shown" qui dentro, cosi' ad ogni fotogramma si ricompone solo questa funzione. */
@Composable
private fun EditorPreviewBox(
    modifier: Modifier,
    shown: State<Bitmap?>,
    original: Bitmap?,
    comparing: Boolean,
    accent: Color,
    originalLabel: String
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        val bmp = if (comparing) original else (shown.value ?: original)
        if (bmp != null) {
            val img = remember(bmp) { bmp.asImageBitmap() }
            Image(img, null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp))
        } else CircularProgressIndicator(color = accent)
        if (comparing) Text(
            originalLabel,
            color = Color.White,
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp).background(Color.Black.copy(0.6f), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 3.dp)
        )
    }
}

/**
 * Salvataggio a basso consumo di RAM: legge l'originale a risoluzione "side" SOLO ora, applica le modifiche
 * a strisce e libera ogni bitmap appena non serve piu'.
 */
private suspend fun exportCopy(context: Context, uri: Uri, st: EditState, side: Int, gemini: Bitmap?): Uri? {
    var src: Bitmap = (if (st.source == 2 && gemini != null) scaleLong(gemini, side) else GalleryThumbs.loadFull(context, uri, side))
        ?: return null
    if (st.source == 1) {
        val ai = PhotoPostProcessor.process(src, PostProcessOptions())
        if (ai !== src) { src.recycle(); src = ai }
    }
    val out = PhotoEditEngine.render(src, st)
    if (out !== src && st.source != 2) src.recycle()   // libera l'originale prima di comprimere il JPEG
    val saved = saveBitmapToGallery(context, out, "EDIT_")
    return saved
}
