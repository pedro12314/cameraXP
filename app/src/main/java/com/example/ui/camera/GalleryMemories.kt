package com.example.ui.camera

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import com.example.ui.motion.BouncyIconButton
import com.example.ui.motion.bounceClick
import com.example.ui.motion.perfBlur
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class GalleryMemory(
    val id: String,
    val title: String,
    val subtitle: String,
    val items: List<AppMedia>,
    val pastelColor: Color,
    val waveVariant: Int
)

private val MemoryPastels = listOf(
    Color(0xFF7BE8D8), // Menta / Turchese chiaro
    Color(0xFF63B9FF), // Blu cielo
    Color(0xFFE09EE8), // Lilla / Orchidea
    Color(0xFFFFC978), // Pesca / Ambra
    Color(0xFFFF96A8)  // Corallo morbido
)

private fun memoryDayStart(ms: Long): Long = Calendar.getInstance().apply {
    timeInMillis = ms
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun memoryYearLabel(items: List<AppMedia>): String {
    if (items.isEmpty()) return ""
    val fmt = SimpleDateFormat("yyyy", Locale.getDefault())
    val minY = fmt.format(items.minOf { it.takenMs })
    val maxY = fmt.format(items.maxOf { it.takenMs })
    return if (minY == maxY) maxY else "$minY – $maxY"
}

/**
 * Genera i "Ricordi" reali partendo esclusivamente dai file presenti in MediaStore e dalla libreria.
 */
fun buildGalleryMemories(
    all: List<AppMedia>,
    lib: GalleryLibrary,
    trans: Trans6
): List<GalleryMemory> {
    if (all.isEmpty()) return emptyList()

    val candidates = ArrayList<Triple<String, String, List<AppMedia>>>()
    val now = System.currentTimeMillis()
    val today = memoryDayStart(now)
    val yesterday = memoryDayStart(today - 24L * 3600L * 1000L)

    // 1. Ricordi recenti (ultimi 7 giorni, privilegiando foto)
    val recentAll = all.filter { now - it.takenMs < 7L * 24L * 3600L * 1000L }
    val recentPhotos = recentAll.filter { !it.isVideo }.ifEmpty { recentAll }
    if (recentPhotos.isNotEmpty()) {
        val monthYear = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
            .format(recentPhotos.first().takenMs)
            .replaceFirstChar { it.uppercase() }
        candidates += Triple(
            trans("Recent Highlights", "Ricordi recenti", "Souvenirs récents", "Letzte Erinnerungen", "Recuerdos recientes", "Недавние"),
            monthYear,
            recentPhotos.take(12)
        )
    }

    // 2. Preferiti
    val favs = all.filter { lib.isFavorite(it) }
    if (favs.isNotEmpty()) {
        candidates += Triple(
            trans("Best Moments", "I tuoi preferiti", "Meilleurs moments", "Favoriten", "Mejores momentos", "Избранное"),
            memoryYearLabel(favs),
            favs.take(15)
        )
    }

    // 3. Album personali come ricordi
    lib.albums.forEach { album ->
        val set = album.keys.toSet()
        val items = all.filter { lib.key(it) in set }
        if (items.isNotEmpty()) {
            candidates += Triple(album.name, memoryYearLabel(items), items.take(15))
        }
    }

    // 4. Foto modificate con l'editor o panoramiche 360
    val edited = all.filter { it.name.startsWith("EDIT_") }
    if (edited.isNotEmpty()) {
        candidates += Triple(
            trans("Edited Creations", "Creazioni modificate", "Créations retouchées", "Bearbeitete Fotos", "Creaciones editadas", "Обработанные"),
            memoryYearLabel(edited),
            edited.take(12)
        )
    }

    // 5. Giornate speciali (raggruppate per giorno)
    val byDay = all.groupBy { memoryDayStart(it.takenMs) }
        .entries
        .sortedWith(compareByDescending<Map.Entry<Long, List<AppMedia>>> { it.value.size >= 2 }.thenByDescending { it.key })
    byDay.take(4).forEach { (day, dayItems) ->
        val preferred = dayItems.filter { !it.isVideo }.ifEmpty { dayItems }
        val title = when (day) {
            today -> trans("Today's Story", "Oggi in foto", "Aujourd'hui", "Heute", "Hoy", "Сегодня")
            yesterday -> trans("Yesterday", "Ieri in foto", "Hier", "Gestern", "Ayer", "Вчера")
            else -> SimpleDateFormat("d MMMM", Locale.getDefault()).format(day)
        }
        val year = SimpleDateFormat("yyyy", Locale.getDefault()).format(day)
        candidates += Triple(title, year, preferred.take(12))
    }

    // 6. Riepilogo generale / Negli anni
    if (all.size >= 3) {
        val photosOnly = all.filter { !it.isVideo }.ifEmpty { all }
        candidates += Triple(
            trans("Through the Years", "Negli anni", "Au fil des ans", "Über die Jahre", "A lo largo de los años", "Сквозь года"),
            memoryYearLabel(photosOnly),
            photosOnly.take(18)
        )
    }

    // Deduplica insiemi identici mantenendo l'ordine di priorità
    val seenSets = HashSet<Set<String>>()
    val result = ArrayList<GalleryMemory>()
    candidates.forEach { (title, sub, list) ->
        val keySet = list.map { lib.key(it) }.toSet()
        if (seenSets.add(keySet)) {
            val idx = result.size
            result += GalleryMemory(
                id = "mem_${idx}_${title.hashCode()}",
                title = title,
                subtitle = sub,
                items = list,
                pastelColor = MemoryPastels[idx % MemoryPastels.size],
                waveVariant = idx % 3
            )
        }
    }
    return result.take(8)
}

/**
 * Sagoma organica ondulata sul bordo superiore, ispirata alle card Ricordi di Google Foto:
 * lascia intravedere gli angoli/bordo superiore color pastello sopra alla foto a pieno campo.
 */
private fun memoryPhotoWaveShape(variant: Int): Shape = GenericShape { size: Size, _ ->
    val w = size.width
    val h = size.height
    val topPeak = h * 0.018f
    val edgeDip = h * 0.115f
    when (variant % 3) {
        0 -> {
            // Onda asimmetrica (cupola morbida a sinistra, onda ampia a destra)
            moveTo(0f, edgeDip * 0.92f)
            cubicTo(
                w * 0.28f, topPeak,
                w * 0.62f, topPeak,
                w, edgeDip * 1.15f
            )
        }
        1 -> {
            // Arco centrale simmetrico con angoli pastello
            moveTo(0f, edgeDip * 1.12f)
            cubicTo(
                w * 0.25f, topPeak * 0.8f,
                w * 0.75f, topPeak * 0.8f,
                w, edgeDip * 1.12f
            )
        }
        else -> {
            // Onda crescente verso destra
            moveTo(0f, edgeDip * 1.18f)
            cubicTo(
                w * 0.36f, topPeak,
                w * 0.74f, topPeak,
                w, edgeDip * 0.88f
            )
        }
    }
    lineTo(w, h)
    lineTo(0f, h)
    close()
}

@Composable
fun MemoriesCarousel(
    memories: List<GalleryMemory>,
    onSelectMemory: (GalleryMemory) -> Unit,
    modifier: Modifier = Modifier
) {
    if (memories.isEmpty()) return
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(memories, key = { it.id }) { mem ->
            MemoryCard(
                memory = mem,
                onClick = { onSelectMemory(mem) }
            )
        }
    }
}

@Composable
private fun MemoryCard(
    memory: GalleryMemory,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val cover = memory.items.firstOrNull()
    val bmp by produceState<Bitmap?>(cover?.let { GalleryThumbs.peek(it, 512) }, cover) {
        if (value == null && cover != null) {
            value = GalleryThumbs.load(context, cover, 512)
        }
    }
    val cardShape = RoundedCornerShape(26.dp)
    val photoShape = remember(memory.waveVariant) { memoryPhotoWaveShape(memory.waveVariant) }

    Box(
        modifier = Modifier
            .width(164.dp)
            .height(222.dp)
            .clip(cardShape)
            .background(memory.pastelColor)
            .bounceClick(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(photoShape)
                .background(Color(0xFF1A1A1E))
        ) {
            bmp?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = memory.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            // Gradiente inferiore per leggibilita' del titolo bianco
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.55f)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.42f),
                                Color.Black.copy(alpha = 0.84f)
                            )
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = memory.title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (memory.subtitle.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = memory.subtitle,
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Story viewer a schermo intero quando si apre una card "Ricordi".
 */
@Composable
fun MemoryStoryViewer(
    memory: GalleryMemory,
    lib: GalleryLibrary,
    accentColor: Color,
    trans: Trans6,
    onClose: () -> Unit,
    onShare: (AppMedia) -> Unit,
    onEdit: (AppMedia) -> Unit,
    onPlayVideo: (AppMedia) -> Unit
) {
    val context = LocalContext.current
    val items = memory.items
    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    var page by remember(memory.id) { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    var holding by remember { mutableStateOf(false) }
    val slideProgress = remember(memory.id) { Animatable(0f) }

    val safePage = page.coerceIn(0, items.lastIndex)
    val current = items[safePage]
    val isFav = lib.isFavorite(current)

    val thumb by produceState<Bitmap?>(GalleryThumbs.peek(current, 512), current) {
        if (value == null) value = GalleryThumbs.load(context, current, 512)
    }
    val full by produceState<Bitmap?>(null, current) {
        value = if (current.isVideo) null else GalleryThumbs.loadFull(context, current.uri, 1920)
    }
    val shown = full ?: thumb

    val scaleAnim by animateFloatAsState(
        targetValue = if (!paused && !holding) 1.045f else 1f,
        animationSpec = tween(durationMillis = 3800, easing = LinearEasing),
        label = "storyKenBurns"
    )

    LaunchedEffect(safePage, memory.id) {
        slideProgress.snapTo(0f)
    }

    LaunchedEffect(safePage, paused, holding, memory.id) {
        if (paused || holding) return@LaunchedEffect
        val remainingMs = ((1f - slideProgress.value) * 3800f).toInt().coerceIn(80, 3800)
        slideProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing)
        )
        if (safePage < items.lastIndex) {
            page = safePage + 1
        } else {
            onClose()
        }
    }

    BackHandler(onBack = onClose)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(items.size, safePage) {
                detectTapGestures(
                    onPress = {
                        holding = true
                        tryAwaitRelease()
                        holding = false
                    },
                    onTap = { off ->
                        if (off.x < size.width * 0.32f) {
                            if (safePage > 0) page = safePage - 1
                        } else {
                            if (safePage < items.lastIndex) page = safePage + 1 else onClose()
                        }
                    }
                )
            }
    ) {
        shown?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .perfBlur(48.dp)
                    .alpha(0.45f)
            )
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = memory.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scaleAnim
                        scaleY = scaleAnim
                    }
            )
        } ?: CircularProgressIndicator(
            color = accentColor,
            modifier = Modifier.align(Alignment.Center)
        )

        if (current.isVideo) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.75f), CircleShape)
                    .bounceClick {
                        paused = true
                        onPlayVideo(current)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Play", tint = Color.White, modifier = Modifier.size(40.dp))
            }
        }

        // Barre superiori (progresso + intestazione) nascoste mentre si tiene premuto
        AnimatedVisibility(
            visible = !holding,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150)),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)))
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items.indices.forEach { idx ->
                        val frac = when {
                            idx < safePage -> 1f
                            idx == safePage -> slideProgress.value
                            else -> 0f
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.3f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac.coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .background(memory.pastelColor)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(memory.pastelColor)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = memory.title,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = listOf(memory.subtitle, "${safePage + 1} / ${items.size}")
                                .filter { it.isNotBlank() }
                                .joinToString(" · "),
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 12.sp
                        )
                    }
                    BouncyIconButton(onClick = { paused = !paused }) {
                        Icon(
                            imageVector = if (paused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = if (paused) "Play" else "Pause",
                            tint = Color.White
                        )
                    }
                    BouncyIconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = trans("Close", "Chiudi", "Fermer", "Schließen", "Cerrar", "Закрыть"),
                            tint = Color.White
                        )
                    }
                }
            }
        }

        // Barra inferiore azioni
        AnimatedVisibility(
            visible = !holding,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BouncyIconButton(onClick = { lib.toggleFavorite(listOf(current)) }) {
                    Icon(
                        imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = trans("Favorite", "Preferito", "Favori", "Favorit", "Favorito", "Избранное"),
                        tint = if (isFav) Color(0xFFFF6B81) else Color.White
                    )
                }
                BouncyIconButton(onClick = {
                    paused = true
                    onShare(current)
                }) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = trans("Share", "Condividi", "Partager", "Teilen", "Compartir", "Поделиться"),
                        tint = Color.White
                    )
                }
                if (!current.isVideo) {
                    BouncyIconButton(onClick = {
                        paused = true
                        onEdit(current)
                    }) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = trans("Edit", "Modifica", "Modifier", "Bearbeiten", "Editar", "Изменить"),
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}
