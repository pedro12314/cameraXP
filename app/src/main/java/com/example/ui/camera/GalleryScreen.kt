package com.example.ui.camera

/*
 * GalleryScreen.kt  (v2 - Liquid Glass + Album)
 *
 *  - AppGalleryScreen   : galleria completa di tutte le foto/video scattati nell'app
 *                         (Pictures/PixelAI e Movies/PixelAI). Tre schede in una tab bar di vetro:
 *                         Foto (griglia per giorno, filtri, selezione multipla), Album (album
 *                         smart + album personali) e Preferiti.
 *  - GalleryViewer      : viewer a pagine con pinch-zoom, doppio tap, swipe-giu' per chiudere,
 *                         info, preferiti, aggiungi ad album, presentazione, condividi, elimina.
 *  - PhotoPreviewDialog : preview dopo lo scatto (sostituisce CapturedPhotoViewerDialog).
 *
 * Il vetro usa gli helper gia' presenti in LiquidGlass.kt del progetto (liquidGlass,
 * liquidGlassCircleButton, liquidGlassThumb) con un Backdrop dedicato alla galleria: le foto scorrono SOTTO
 * barre e pulsanti, che rifrangono il contenuto come il Liquid Glass di iOS 26.
 *
 * Nessuna nuova dipendenza. Preferiti e album sono salvati in SharedPreferences.
 */

import android.Manifest
import android.app.Activity
import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.text.format.Formatter
import android.util.LruCache
import android.util.Size
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import kotlin.coroutines.cancellation.CancellationException
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContent
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoAlbum
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.ui.motion.MotionDialogContent
import com.example.ui.motion.MotionSpecs
import com.example.ui.motion.PerfTier
import com.example.ui.motion.bounceClick
import com.example.ui.motion.elasticPull
import com.example.ui.motion.perfBlur
import com.example.ui.motion.rememberMotionDialogState
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** Stessa firma di trans() in CameraScreen: (en, it, fr, de, es, ru). */
typealias Trans6 = (String, String, String, String, String, String) -> String

private fun Trans6.t(en: String, itText: String): String = this(en, itText, en, en, en, en)

private val GalleryBg = Color(0xFF000000)
private val GalleryCell = Color(0xFF16161A)
private val DangerRed = Color(0xFFFF5252)

// ---------------------------------------------------------------------------
// Dati: foto e video salvati dall'app
// ---------------------------------------------------------------------------

data class AppMedia(
    val id: Long,
    val uri: Uri,
    val isVideo: Boolean,
    val takenMs: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val name: String
) {
    /** Foto 360 salvata dall'app: si apre nel visualizzatore sferico, non come foto piatta. */
    val isSphere: Boolean get() = !isVideo && isSphereFileName(name)
}

object AppGalleryRepository {
    private const val IMG_PATH = "Pictures/CAMERA_XP/"
    private const val VID_PATH = "Movies/CAMERA_XP/"
    private const val LEGACY_IMG_PATH = "Pictures/PixelAI/"
    private const val LEGACY_VID_PATH = "Movies/PixelAI/"

    suspend fun load(context: Context): List<AppMedia> = withContext(Dispatchers.IO) {
        (query(context, false) + query(context, true)).sortedByDescending { it.takenMs }
    }

    @Suppress("DEPRECATION")
    private fun query(context: Context, video: Boolean): List<AppMedia> {
        val collection =
            if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val taken =
            if (video) MediaStore.Video.Media.DATE_TAKEN else MediaStore.Images.Media.DATE_TAKEN

        val projection = arrayListOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.WIDTH,
            MediaStore.MediaColumns.HEIGHT,
            taken
        )
        if (video) projection += MediaStore.Video.Media.DURATION

        val selection: String
        val args: Array<String>
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? OR ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
            args = arrayOf(
                (if (video) VID_PATH else IMG_PATH) + "%",
                (if (video) LEGACY_VID_PATH else LEGACY_IMG_PATH) + "%"
            )
        } else {
            selection = "${MediaStore.MediaColumns.DATA} LIKE ? OR ${MediaStore.MediaColumns.DATA} LIKE ?"
            args = arrayOf("%/CAMERA_XP/%", "%/PixelAI/%")
        }

        val out = ArrayList<AppMedia>()
        try {
            context.contentResolver.query(
                collection, projection.toTypedArray(), selection, args, "$taken DESC"
            )?.use { c ->
                val iId = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val iName = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val iAdded = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                val iSize = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val iW = c.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH)
                val iH = c.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT)
                val iTaken = c.getColumnIndexOrThrow(taken)
                val iDur = if (video) c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION) else -1
                while (c.moveToNext()) {
                    val id = c.getLong(iId)
                    val added = c.getLong(iAdded) * 1000L
                    val t = c.getLong(iTaken).takeIf { it > 0L } ?: added
                    out += AppMedia(
                        id = id,
                        uri = ContentUris.withAppendedId(collection, id),
                        isVideo = video,
                        takenMs = t,
                        durationMs = if (iDur >= 0) c.getLong(iDur) else 0L,
                        width = c.getInt(iW),
                        height = c.getInt(iH),
                        sizeBytes = c.getLong(iSize),
                        name = c.getString(iName) ?: ""
                    )
                }
            }
        } catch (e: Exception) {
            // permesso negato o provider non disponibile: lista vuota
        }
        return out
    }
}

// ---------------------------------------------------------------------------
// Miniature e decodifica a schermo intero
// ---------------------------------------------------------------------------

object GalleryThumbs {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private fun key(m: AppMedia, px: Int) = "${m.id}_${m.isVideo}_$px"

    fun peek(m: AppMedia, px: Int): Bitmap? = cache.get(key(m, px))

    suspend fun load(context: Context, m: AppMedia, px: Int): Bitmap? =
        withContext(Dispatchers.IO) {
            cache.get(key(m, px))?.let { return@withContext it }
            val bmp = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    context.contentResolver.loadThumbnail(m.uri, Size(px, px), null)
                } else legacyThumb(context, m)
            } catch (e: Exception) {
                null
            }
            if (bmp != null) cache.put(key(m, px), bmp)
            bmp
        }

    @Suppress("DEPRECATION")
    private fun legacyThumb(context: Context, m: AppMedia): Bitmap? =
        if (m.isVideo) MediaStore.Video.Thumbnails.getThumbnail(
            context.contentResolver, m.id, MediaStore.Video.Thumbnails.MINI_KIND, null
        ) else MediaStore.Images.Thumbnails.getThumbnail(
            context.contentResolver, m.id, MediaStore.Images.Thumbnails.MINI_KIND, null
        )

    /** Decodifica a risoluzione da schermo (lato lungo <= maxSide) rispettando l'EXIF. */
    suspend fun loadFull(context: Context, uri: Uri, maxSide: Int = 2400): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val cr = context.contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (max(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val raw = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                    ?: return@withContext null
                val orientation = cr.openInputStream(uri)?.use {
                    ExifInterface(it).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
                applyExif(raw, orientation)
            } catch (e: Throwable) {
                null
            }
        }

    private fun applyExif(src: Bitmap, orientation: Int): Bitmap {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            else -> return src
        }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }
}

// ---------------------------------------------------------------------------
// Utilità
// ---------------------------------------------------------------------------

private fun dayStart(ms: Long): Long = Calendar.getInstance().apply {
    timeInMillis = ms
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun dayLabel(day: Long, trans: Trans6): String {
    val today = dayStart(System.currentTimeMillis())
    return when (day) {
        today -> trans.t("Today", "Oggi")
        dayStart(today - 1L) -> trans.t("Yesterday", "Ieri")
        else -> SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(day)
    }
}

private fun formatDuration(ms: Long): String {
    val s = (ms / 1000L).toInt()
    return String.format(Locale.US, "%d:%02d", s / 60, s % 60)
}

private fun galleryPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 33 ->
        arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
    Build.VERSION.SDK_INT >= 23 -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    else -> emptyArray()
}

private var permissionAsked = false

private fun shareMedia(context: Context, m: AppMedia) {
    try {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = if (m.isVideo) "video/mp4" else "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, m.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, null))
    } catch (e: Exception) {
        Toast.makeText(context, e.message ?: "Errore", Toast.LENGTH_SHORT).show()
    }
}

// ---------------------------------------------------------------------------
// Immagine con pinch-zoom, doppio tap, pan e swipe-giù per chiudere
// ---------------------------------------------------------------------------

@Composable
fun ZoomableImage(
    bitmap: Bitmap,
    modifier: Modifier = Modifier,
    onZoomedChange: (Boolean) -> Unit = {},
    onTap: () -> Unit = {},
    onVerticalDrag: (Float) -> Unit = {},
    onVerticalDragEnd: (Float) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    val slop = LocalViewConfiguration.current.touchSlop
    val tapCb by rememberUpdatedState(onTap)
    val dragCb by rememberUpdatedState(onVerticalDrag)
    val dragEndCb by rememberUpdatedState(onVerticalDragEnd)

    val zoomed by remember { derivedStateOf { scale > 1.02f } }
    LaunchedEffect(zoomed) { onZoomedChange(zoomed) }

    fun clampOffset(o: Offset, s: Float): Offset {
        val mx = box.width * (s - 1f) / 2f
        val my = box.height * (s - 1f) / 2f
        return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
    }

    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .onSizeChanged { box = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { tapCb() },
                    onDoubleTap = { tap ->
                        scope.launch {
                            val target = if (scale > 1.05f) 1f else 2.5f
                            val startS = scale
                            val startO = offset
                            val center = Offset(box.width / 2f, box.height / 2f)
                            val endO = if (target == 1f) Offset.Zero
                            else clampOffset((center - tap) * (target - 1f), target)
                            animate(0f, 1f, animationSpec = tween(220)) { f, _ ->
                                scale = startS + (target - startS) * f
                                offset = startO + (endO - startO) * f
                            }
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var total = Offset.Zero
                    var dismissing = false
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        val zoom = event.calculateZoom()
                        val pan = event.calculatePan()
                        if (pressed >= 2 || scale > 1.02f) {
                            val ns = (scale * zoom).coerceIn(1f, 5f)
                            scale = ns
                            offset = if (ns <= 1.001f) Offset.Zero else clampOffset(offset + pan, ns)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } else if (pressed == 1) {
                            total += pan
                            if (!dismissing && abs(total.y) > slop && abs(total.y) > abs(total.x) * 1.4f) {
                                dismissing = true
                            }
                            if (dismissing) {
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                                dragCb(total.y)
                            }
                        }
                    } while (event.changes.any { it.pressed })
                    if (dismissing) dragEndCb(total.y)
                }
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            }
    )
}

// ---------------------------------------------------------------------------
// Libreria: preferiti e album personali (SharedPreferences)
// ---------------------------------------------------------------------------

data class MediaAlbum(val id: String, val name: String, val keys: List<String>)

@Stable
class GalleryLibrary(context: Context) {
    private val prefs =
        context.applicationContext.getSharedPreferences("pixelai_gallery", Context.MODE_PRIVATE)

    var favorites: Set<String> by mutableStateOf(prefs.getStringSet("favorites", emptySet())?.toSet() ?: emptySet())
        private set
    var albums: List<MediaAlbum> by mutableStateOf(readAlbums())
        private set

    fun key(m: AppMedia): String = (if (m.isVideo) "v" else "i") + m.id
    fun isFavorite(m: AppMedia): Boolean = key(m) in favorites

    /** Se sono tutti preferiti li toglie, altrimenti li aggiunge tutti. */
    fun toggleFavorite(list: List<AppMedia>) {
        val keys = list.map { key(it) }.toSet()
        favorites = if (keys.isNotEmpty() && keys.all { it in favorites }) favorites - keys else favorites + keys
        prefs.edit().putStringSet("favorites", HashSet(favorites)).apply()
    }

    fun createAlbum(name: String, list: List<AppMedia>): MediaAlbum {
        val album = MediaAlbum(UUID.randomUUID().toString(), name.trim().ifBlank { "Album" }, list.map { key(it) }.distinct())
        albums = albums + album
        saveAlbums()
        return album
    }

    fun addToAlbum(id: String, list: List<AppMedia>) {
        val add = list.map { key(it) }
        albums = albums.map { a -> if (a.id == id) a.copy(keys = (a.keys + add).distinct()) else a }
        saveAlbums()
    }

    fun removeFromAlbum(id: String, list: List<AppMedia>) {
        val remove = list.map { key(it) }.toSet()
        albums = albums.map { a -> if (a.id == id) a.copy(keys = a.keys.filterNot { k -> k in remove }) else a }
        saveAlbums()
    }

    fun renameAlbum(id: String, name: String) {
        albums = albums.map { a -> if (a.id == id) a.copy(name = name.trim().ifBlank { a.name }) else a }
        saveAlbums()
    }

    fun deleteAlbum(id: String) {
        albums = albums.filterNot { it.id == id }
        saveAlbums()
    }

    /** Da chiamare quando dei file vengono eliminati. */
    fun forget(list: List<AppMedia>) {
        val gone = list.map { key(it) }.toSet()
        favorites = favorites - gone
        albums = albums.map { a -> a.copy(keys = a.keys.filterNot { k -> k in gone }) }
        prefs.edit().putStringSet("favorites", HashSet(favorites)).apply()
        saveAlbums()
    }

    private fun saveAlbums() {
        val arr = JSONArray()
        albums.forEach { a ->
            arr.put(JSONObject().put("id", a.id).put("name", a.name).put("keys", JSONArray(a.keys)))
        }
        prefs.edit().putString("albums", arr.toString()).apply()
    }

    private fun readAlbums(): List<MediaAlbum> = try {
        val arr = JSONArray(prefs.getString("albums", "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val ks = o.getJSONArray("keys")
            MediaAlbum(o.getString("id"), o.getString("name"), (0 until ks.length()).map { ks.getString(it) })
        }
    } catch (e: Exception) {
        emptyList()
    }
}

@Composable
fun rememberGalleryLibrary(): GalleryLibrary {
    val ctx = LocalContext.current
    return remember { GalleryLibrary(ctx) }
}

private enum class GalleryTab { PHOTOS, ALBUMS, FAVORITES }

// ───────────── Animazioni stile Telegram ─────────────
private val SlideEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Livello a schermo intero con la transizione di Telegram:
 *  - entra scorrendo da destra, esce scorrendo a destra;
 *  - col gesto "indietro" segue il dito (predictive back) e rivela la schermata sotto;
 *  - [progress] (0 = chiuso, 1 = aperto) serve alla schermata sotto per fare la parallasse.
 * [target] = null chiude il livello (con animazione). [onBack] deve mettere target a null.
 */
@Composable
fun <T : Any> SlideBackHost(
    target: T?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    progress: Animatable<Float, AnimationVector1D> = remember { Animatable(0f) },
    content: @Composable (T) -> Unit
) {
    var shown by remember { mutableStateOf<T?>(null) }
    LaunchedEffect(target) {
        if (target != null) {
            shown = target
            progress.animateTo(1f, tween(320, easing = SlideEase))
        } else if (shown != null) {
            progress.animateTo(0f, tween(260, easing = SlideEase))
            shown = null
        }
    }
    PredictiveBackHandler(enabled = target != null) { events ->
        try {
            events.collect { e -> progress.snapTo((1f - e.progress).coerceIn(0f, 1f)) }
            onBack()
        } catch (_: CancellationException) {
            progress.animateTo(1f, tween(200, easing = SlideEase)) // gesto annullato: torna su
        }
    }
    val current = shown ?: return
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .touchProbe("SlideBackHost", Color.Red)
            .ignoreTouchesWhen(target == null)   // in chiusura: niente doppi tocchi
            .blockTouchThrough()                 // niente click-through sotto il pannello
    ) {
        val w = constraints.maxWidth.toFloat()
        // oscuramento della schermata sotto
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = progress.value * 0.45f }
                .background(Color.Black)
        )
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { translationX = (1f - progress.value) * w }
        ) { content(current) }
    }
}

/** Cambio scheda / filtro = dissolvenza + leggero scale; apri album = push; chiudi album = pop. */
private fun AnimatedContentTransitionScope<Triple<GalleryTab, String?, Int>>.galleryPageTransition(): ContentTransform {
    val opening = initialState.second == null && targetState.second != null
    val closing = initialState.second != null && targetState.second == null
    return when {
        opening -> (slideInHorizontally(tween(320, easing = SlideEase)) { it } togetherWith
            (slideOutHorizontally(tween(320, easing = SlideEase)) { -it / 4 } +
                fadeOut(tween(320), targetAlpha = 0.4f)))
        closing -> ((slideInHorizontally(tween(320, easing = SlideEase)) { -it / 4 } + fadeIn(tween(320))) togetherWith
            slideOutHorizontally(tween(320, easing = SlideEase)) { it })
            .apply { targetContentZIndex = -1f }
        else -> ((fadeIn(tween(220, delayMillis = 60)) +
            scaleIn(initialScale = 0.96f, animationSpec = tween(260, easing = SlideEase))) togetherWith
            fadeOut(tween(120)))
    }.using(null)
}

private data class AlbumDef(val id: String, val title: String, val custom: Boolean, val items: List<AppMedia>)

private class NameDialogState(val title: String, val initial: String, val onConfirm: (String) -> Unit)

private fun smartAlbums(all: List<AppMedia>, lib: GalleryLibrary, trans: Trans6): List<AlbumDef> {
    val now = System.currentTimeMillis()
    val monthStart = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    return listOf(
        AlbumDef("smart:recent", trans.t("Recent", "Recenti"), false, all.filter { now - it.takenMs < 7 * 24 * 3600 * 1000L }),
        AlbumDef("smart:fav", trans.t("Favorites", "Preferiti"), false, all.filter { lib.isFavorite(it) }),
        AlbumDef("smart:video", "Video", false, all.filter { it.isVideo }),
        AlbumDef("smart:month", trans.t("This month", "Questo mese"), false, all.filter { it.takenMs >= monthStart })
    )
}

private fun customAlbums(all: List<AppMedia>, lib: GalleryLibrary): List<AlbumDef> =
    lib.albums.map { a ->
        val set = a.keys.toSet()
        AlbumDef(a.id, a.name, true, all.filter { lib.key(it) in set })
    }

private fun albumIcon(id: String): ImageVector = when (id) {
    "smart:fav" -> Icons.Default.Favorite
    "smart:video" -> Icons.Default.Videocam
    "smart:recent", "smart:month" -> Icons.Default.PhotoLibrary
    else -> Icons.Default.PhotoAlbum
}

private fun statsText(context: Context, list: List<AppMedia>, trans: Trans6): String {
    val photos = list.count { !it.isVideo }
    val videos = list.count { it.isVideo }
    if (photos == 0 && videos == 0) return trans.t("Empty", "Vuoto")
    val parts = ArrayList<String>()
    if (photos > 0) parts += "$photos " + trans.t("photos", "foto")
    if (videos > 0) parts += "$videos video"
    parts += Formatter.formatShortFileSize(context, list.sumOf { it.sizeBytes })
    return parts.joinToString(" · ")
}

private fun shareMany(context: Context, list: List<AppMedia>) {
    if (list.isEmpty()) return
    if (list.size == 1) {
        shareMedia(context, list[0])
        return
    }
    try {
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(list.map { it.uri }))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, null))
    } catch (e: Exception) {
        Toast.makeText(context, e.message ?: "Errore", Toast.LENGTH_SHORT).show()
    }
}

// ---------------------------------------------------------------------------
// Atomi di vetro (usano gli helper di LiquidGlass.kt)
// ---------------------------------------------------------------------------

/** Bordo luminoso in diagonale come il Liquid Glass Apple: si accendono angolo alto-sinistra e basso-destra. */
private fun glassRim(): Brush = Brush.linearGradient(
    listOf(
        Color.White.copy(alpha = 0.60f),
        Color.White.copy(alpha = 0.08f),
        Color.White.copy(alpha = 0.03f),
        Color.White.copy(alpha = 0.28f)
    )
)

/**
 * Vetro Apple: niente sfocatura, tinta quasi nulla, rifrazione forte lungo il bordo (lens) con
 * effetto profondita'. Il contenuto sotto resta nitido al centro e si "piega" ai lati.
 */
@Composable
private fun Modifier.glassCapsule(backdrop: Backdrop?, shape: Shape = CircleShape): Modifier =
    this
        .liquidGlass(
            shape = shape,
            refractionHeight = 20.dp,
            refractionAmount = 36.dp,
            blurRadius = 0.dp,
            tint = Color.White.copy(alpha = 0.04f),
            hasDepthEffect = true,
            backdrop = backdrop
        )
        .border(1.dp, glassRim(), shape)

@Composable
private fun GlassCircleButton(
    icon: ImageVector,
    description: String,
    backdrop: Backdrop?,
    accent: Color,
    active: Boolean = false,
    tint: Color = Color.White,
    size: Dp = 44.dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .liquidGlassCircleButton(isActive = active, activeColor = accent, backdrop = backdrop)
            .border(1.dp, glassRim(), CircleShape)
            .bounceClick(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (active) accent else tint,
            modifier = Modifier.size(size * 0.5f)
        )
    }
}

@Composable
private fun GlassPill(
    text: String,
    backdrop: Backdrop?,
    accent: Color,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(40.dp)
            .liquidGlass(
                shape = CircleShape,
                refractionHeight = 14.dp,
                refractionAmount = 22.dp,
                tint = if (selected) accent.copy(alpha = 0.32f) else Color.White.copy(alpha = 0.05f),
                hasDepthEffect = true,
                backdrop = backdrop
            )
            .border(1.dp, glassRim(), CircleShape)
            .bounceClick(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.92f),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/** Icona senza sfondo, da mettere dentro una capsula di vetro. */
@Composable
private fun CapsuleIconButton(
    icon: ImageVector,
    description: String,
    tint: Color = Color.White,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .bounceClick(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint.copy(alpha = if (enabled) 1f else 0.35f),
            modifier = Modifier.size(24.dp)
        )
    }
}

private val TabW = 92.dp
private val TabH = 52.dp

/**
 * Rende una barra a capsula "a slider": trascinando il dito si cambia voce
 * (onIndex) e la lente segue il dito (onDragDp). Al rilascio resta sulla voce.
 */
private fun Modifier.glassSliderDrag(
    count: Int,
    itemW: Dp,
    inset: Dp,
    current: () -> Int,
    onIndex: (Int) -> Unit,
    onDragDp: (Dp?) -> Unit
): Modifier = this.pointerInput(count, itemW, inset) {
    fun indexAt(xPx: Float): Int {
        val x = xPx.toDp() - inset
        return (x / itemW).toInt().coerceIn(0, count - 1)
    }
    detectHorizontalDragGestures(
        onDragStart = { off ->
            onDragDp(off.x.toDp())
            val i = indexAt(off.x)
            if (i != current()) onIndex(i)
        },
        onDragEnd = { onDragDp(null) },
        onDragCancel = { onDragDp(null) },
        onHorizontalDrag = { change, _ ->
            change.consume()
            onDragDp(change.position.x.toDp())
            val i = indexAt(change.position.x)
            if (i != current()) onIndex(i)
        }
    )
}

@Composable
private fun TabItem(icon: ImageVector, label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    val color = if (selected) accent else Color.White.copy(alpha = 0.82f)
    Column(
        modifier = Modifier
            .width(TabW)
            .height(TabH)
            .clip(CircleShape)
            .bounceClick(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = color, modifier = Modifier.size(22.dp))
        Text(text = label, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * Tab bar come iOS 26: capsula di vetro con una LENTE di vetro che scorre sotto la scheda
 * selezionata. Mentre si muove la lente si ingrandisce e diventa piu' trasparente (pressed).
 */
@Composable
private fun GlassTabBar(
    tab: GalleryTab,
    onTab: (GalleryTab) -> Unit,
    backdrop: Backdrop?,
    accent: Color,
    trans: Trans6,
    modifier: Modifier = Modifier,
    isChristmasTheme: Boolean = false
) {
    val values = GalleryTab.values()
    var dragDp by remember { mutableStateOf<Dp?>(null) }
    val curIdx by rememberUpdatedState(tab.ordinal)
    val onTabNow by rememberUpdatedState(onTab)
    val lensTarget = dragDp
        ?.let { (it - 6.dp - TabW / 2).coerceIn(0.dp, TabW * (values.size - 1)) }
        ?: (TabW * tab.ordinal)
    val lensX by animateDpAsState(lensTarget, spring(dampingRatio = 0.72f, stiffness = 420f), label = "tabLens")
    val moving = lensX != lensTarget || dragDp != null
    val useGlass = !PerfTier.lowEnd
    val labelsBackdrop = rememberLayerBackdrop()
    Box(
        modifier = modifier
            .christmasSnowCap(
                enabled = isChristmasTheme,
                maxHeight = 7.5.dp,
                cornerRadius = 28.dp,
                horizontalInset = 18.dp,
                contour = ButtonSnowContour.PILL
            )
            .elasticPull()
            .christmasCandyCaneBorder(
                enabled = isChristmasTheme,
                width = 1.8.dp,
                shape = CircleShape,
                stripePeriod = 14.dp
            )
            .glassSliderDrag(
                count = values.size,
                itemW = TabW,
                inset = 6.dp,
                current = { curIdx },
                onIndex = { onTabNow(values[it]) },
                onDragDp = { dragDp = it }
            )
    ) {
        Box(
            modifier = Modifier
                .then(if (useGlass) Modifier.layerBackdrop(labelsBackdrop) else Modifier)
                .glassCapsule(backdrop)
                .padding(6.dp)
        ) {
            if (!useGlass) {
                Box(
                    Modifier
                        .graphicsLayer { translationX = lensX.toPx() }
                        .size(TabW, TabH)
                        .background(Color.White.copy(alpha = 0.14f), CircleShape)
                        .border(1.dp, glassRim(), CircleShape)
                )
            }
            Row {
                TabItem(Icons.Default.PhotoLibrary, trans.t("Photos", "Foto"), tab == GalleryTab.PHOTOS, accent) { onTab(GalleryTab.PHOTOS) }
                TabItem(Icons.Default.PhotoAlbum, trans.t("Albums", "Album"), tab == GalleryTab.ALBUMS, accent) { onTab(GalleryTab.ALBUMS) }
                TabItem(Icons.Default.Favorite, trans.t("Favorites", "Preferiti"), tab == GalleryTab.FAVORITES, accent) { onTab(GalleryTab.FAVORITES) }
            }
        }
        if (useGlass) {
            Box(
                Modifier
                    .padding(6.dp)
                    .graphicsLayer { translationX = lensX.toPx() }
                    .size(TabW, TabH)
                    .liquidGlassThumb(pressed = moving, backdrop = labelsBackdrop, shape = CircleShape)
                    .border(1.dp, glassRim(), CircleShape)
            )
        }
    }
}

private val RailItemW = 74.dp
private val RailItemH = 62.dp

@Composable
private fun GlassNavRail(
    tab: GalleryTab,
    onTab: (GalleryTab) -> Unit,
    backdrop: Backdrop?,
    accent: Color,
    trans: Trans6,
    modifier: Modifier = Modifier,
    isChristmasTheme: Boolean = false
) {
    val lensTarget = RailItemH * tab.ordinal
    val lensY by animateDpAsState(lensTarget, spring(dampingRatio = 0.72f, stiffness = 420f), label = "railLens")
    val moving = lensY != lensTarget
    val useGlass = !PerfTier.lowEnd
    val labelsBackdrop = rememberLayerBackdrop()
    val thumbShape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .christmasSnowCap(
                enabled = isChristmasTheme,
                maxHeight = 7.5.dp,
                cornerRadius = 28.dp,
                horizontalInset = 14.dp
            )
            .elasticPull()
            .christmasCandyCaneBorder(
                enabled = isChristmasTheme,
                width = 1.8.dp,
                shape = RoundedCornerShape(32.dp),
                stripePeriod = 14.dp
            )
    ) {
        Box(
            modifier = Modifier
                .then(if (useGlass) Modifier.layerBackdrop(labelsBackdrop) else Modifier)
                .glassCapsule(backdrop, shape = RoundedCornerShape(32.dp))
                .padding(6.dp)
        ) {
            if (!useGlass) {
                Box(
                    Modifier
                        .graphicsLayer { translationY = lensY.toPx() }
                        .size(RailItemW, RailItemH)
                        .background(Color.White.copy(alpha = 0.14f), thumbShape)
                        .border(1.dp, glassRim(), thumbShape)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                val entries = listOf(
                    Triple(GalleryTab.PHOTOS, Icons.Default.PhotoLibrary, trans.t("Photos", "Foto")),
                    Triple(GalleryTab.ALBUMS, Icons.Default.PhotoAlbum, trans.t("Albums", "Album")),
                    Triple(GalleryTab.FAVORITES, Icons.Default.Favorite, trans.t("Favorites", "Preferiti"))
                )
                entries.forEach { (itemTab, icon, label) ->
                    val selected = tab == itemTab
                    val color = if (selected) accent else Color.White.copy(alpha = 0.82f)
                    Column(
                        modifier = Modifier
                            .width(RailItemW)
                            .height(RailItemH)
                            .clip(thumbShape)
                            .bounceClick { onTab(itemTab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(imageVector = icon, contentDescription = label, tint = color, modifier = Modifier.size(22.dp))
                        Text(
                            text = label,
                            color = color,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        if (useGlass) {
            Box(
                Modifier
                    .padding(6.dp)
                    .graphicsLayer { translationY = lensY.toPx() }
                    .size(RailItemW, RailItemH)
                    .liquidGlassThumb(pressed = moving, backdrop = labelsBackdrop, shape = thumbShape)
                    .border(1.dp, glassRim(), thumbShape)
            )
        }
    }
}

/** Segmented control di vetro (Tutto / Foto / Video) con la stessa lente scorrevole. */
@Composable
private fun GlassSegmented(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop?
) {
    val segW = 84.dp
    val segH = 34.dp
    var dragDp by remember { mutableStateOf<Dp?>(null) }
    val curIdx by rememberUpdatedState(selected)
    val onSelectNow by rememberUpdatedState(onSelect)
    val lensTarget = dragDp
        ?.let { (it - 4.dp - segW / 2).coerceIn(0.dp, segW * (labels.size - 1)) }
        ?: (segW * selected)
    val lensX by animateDpAsState(lensTarget, spring(dampingRatio = 0.72f, stiffness = 420f), label = "segLens")
    val moving = lensX != lensTarget || dragDp != null
    val useGlass = !PerfTier.lowEnd
    val labelsBackdrop = rememberLayerBackdrop()
    val segRefractionHeight by animateDpAsState(
        targetValue = if (moving) 16.dp else 11.dp,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f),
        label = "seg_refraction_height"
    )
    val segRefractionAmount by animateDpAsState(
        targetValue = if (moving) 24.dp else 16.dp,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f),
        label = "seg_refraction_amount"
    )
    val segTintAlpha by animateFloatAsState(
        targetValue = if (moving) 0.015f else 0.04f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f),
        label = "seg_tint_alpha"
    )
    Box(
        Modifier
            .elasticPull()
            .glassSliderDrag(
                count = labels.size,
                itemW = segW,
                inset = 4.dp,
                current = { curIdx },
                onIndex = { onSelectNow(it) },
                onDragDp = { dragDp = it }
            )
    ) {
        Box(
            modifier = Modifier
                .then(if (useGlass) Modifier.layerBackdrop(labelsBackdrop) else Modifier)
                .glassCapsule(backdrop)
                .padding(4.dp)
        ) {
            if (!useGlass) {
                Box(
                    Modifier
                        .graphicsLayer { translationX = lensX.toPx() }
                        .size(segW, segH)
                        .background(Color.White.copy(alpha = 0.14f), CircleShape)
                        .border(1.dp, glassRim(), CircleShape)
                )
            }
            Row {
                labels.forEachIndexed { i, label ->
                    Box(
                        modifier = Modifier
                            .width(segW)
                            .height(segH)
                            .clip(CircleShape)
                            .bounceClick { onSelect(i) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (i == selected) Color.White else Color.White.copy(alpha = 0.7f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
        if (useGlass) {
            Box(
                Modifier
                    .padding(4.dp)
                    .graphicsLayer { translationX = lensX.toPx() }
                    .size(segW, segH)
                    .liquidGlass(
                        shape = CircleShape,
                        refractionHeight = segRefractionHeight,
                        refractionAmount = segRefractionAmount,
                        blurRadius = 0.dp,
                        tint = Color.White.copy(alpha = segTintAlpha),
                        hasDepthEffect = true,
                        chromaticAberration = true,
                        backdrop = labelsBackdrop
                    )
                    .border(1.dp, glassRim(), CircleShape)
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
        Spacer(Modifier.width(16.dp))
        Text(
            value,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

@Composable
private fun InfoCard(m: AppMedia, trans: Trans6, backdrop: Backdrop?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val date = remember(m) {
        SimpleDateFormat("d MMMM yyyy, HH:mm", Locale.getDefault()).format(m.takenMs)
    }
    Column(
        modifier = modifier
            .glassCapsule(backdrop, RoundedCornerShape(24.dp))
            .background(Color.Black.copy(alpha = 0.35f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        InfoRow(trans.t("Date", "Data"), date)
        if (m.width > 0 && m.height > 0) InfoRow(trans.t("Resolution", "Risoluzione"), "${m.width} × ${m.height}")
        InfoRow(trans.t("Size", "Peso"), Formatter.formatShortFileSize(context, m.sizeBytes))
        val folderName = if (m.name.startsWith("PIXEL_AI") || m.name.contains("PixelAI")) {
            if (m.isVideo) "Movies/PixelAI" else "Pictures/PixelAI"
        } else {
            if (m.isVideo) "Movies/CAMERA_XP" else "Pictures/CAMERA_XP"
        }
        InfoRow(trans.t("Folder", "Cartella"), folderName)
        InfoRow(trans.t("File", "File"), m.name)
    }
}

@Composable
private fun NameDialog(
    title: String,
    initial: String,
    accent: Color,
    trans: Trans6,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C1F),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = { Text(title) },
        text = {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                if (text.isEmpty()) {
                    Text(trans.t("Album name", "Nome album"), color = Color.White.copy(alpha = 0.4f))
                }
                BasicTextField(
                    value = text,
                    onValueChange = { text = it.take(40) },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                    cursorBrush = SolidColor(accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val canSave = text.isNotBlank()
            Box(
                Modifier
                    .clip(CircleShape)
                    .bounceClick(enabled = canSave) { if (canSave) onConfirm(text.trim()) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(trans.t("Save", "Salva"), color = if (canSave) accent else accent.copy(alpha = 0.38f), fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            Box(
                Modifier
                    .clip(CircleShape)
                    .bounceClick(onClick = onDismiss)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(trans.t("Cancel", "Annulla"), color = Color.White.copy(alpha = 0.7f), fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

// ---------------------------------------------------------------------------
// Griglia foto e schede album
// ---------------------------------------------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaCell(
    m: AppMedia,
    accent: Color,
    selecting: Boolean,
    selected: Boolean,
    favorite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    val bmp by produceState<Bitmap?>(GalleryThumbs.peek(m, 360), m) {
        if (value == null) value = GalleryThumbs.load(context, m, 360)
    }
    val fade by animateFloatAsState(if (bmp != null) 1f else 0f, tween(220), label = "cellFade")
    val cellScale by animateFloatAsState(if (selected) 0.86f else 1f, tween(150), label = "cellScale")
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .graphicsLayer {
                scaleX = cellScale
                scaleY = cellScale
            }
            .clip(RoundedCornerShape(if (selected) 14.dp else 8.dp))
            .background(GalleryCell)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        bmp?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(fade)
            )
        }
        if (m.isVideo) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))))
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.align(Alignment.BottomStart),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Text(formatDuration(m.durationMs), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (favorite && !selecting) {
            Icon(
                imageVector = Icons.Default.Favorite,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).size(14.dp)
            )
        }
        if (selecting) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (selected) accent else Color.Black.copy(alpha = 0.35f))
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (selected) Icon(Icons.Default.Check, null, tint = Color.Black, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun EmptyState(icon: ImageVector, title: String, subtitle: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = Color.White.copy(alpha = 0.35f), modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(14.dp))
        Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun MediaGridContent(
    items: List<AppMedia>,
    loading: Boolean,
    columns: Int,
    selecting: Boolean,
    selectedKeys: Set<String>,
    lib: GalleryLibrary,
    topPad: Dp,
    bottomPad: Dp,
    extraStartPad: Dp = 0.dp,
    accent: Color,
    trans: Trans6,
    emptyIcon: ImageVector,
    emptyTitle: String,
    emptySubtitle: String,
    onClick: (Int, AppMedia) -> Unit,
    onLongClick: (Int, AppMedia) -> Unit,
    topBanner: (@Composable () -> Unit)? = null
) {
    if (items.isEmpty()) {
        if (!loading) EmptyState(emptyIcon, emptyTitle, emptySubtitle)
        return
    }
    val groups = remember(items) { items.withIndex().groupBy { dayStart(it.value.takenMs) } }
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 3.dp + extraStartPad, end = 3.dp, top = topPad, bottom = bottomPad),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (topBanner != null) {
            item(key = "memories_carousel", span = { GridItemSpan(maxLineSpan) }) {
                topBanner()
            }
        }
        groups.forEach { (day, list) ->
            item(key = "h$day", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = dayLabel(day, trans),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(start = 10.dp, top = 16.dp, bottom = 8.dp)
                )
            }
            items(list, key = { it.value.uri.toString() }) { iv ->
                val m = iv.value
                MediaCell(
                    m = m,
                    accent = accent,
                    selecting = selecting,
                    selected = lib.key(m) in selectedKeys,
                    favorite = lib.isFavorite(m),
                    onClick = { onClick(iv.index, m) },
                    onLongClick = { onLongClick(iv.index, m) }
                )
            }
        }
    }
}

@Composable
private fun AlbumCard(def: AlbumDef, accent: Color, trans: Trans6, onClick: () -> Unit) {
    val context = LocalContext.current
    val cover = def.items.firstOrNull()
    val bmp by produceState<Bitmap?>(cover?.let { GalleryThumbs.peek(it, 360) }, cover) {
        if (value == null && cover != null) value = GalleryThumbs.load(context, cover, 360)
    }
    Column(Modifier.bounceClick(onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(GalleryCell)
        ) {
            val b = bmp
            if (b != null) {
                Image(
                    bitmap = b.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = albumIcon(def.id),
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.25f),
                    modifier = Modifier.align(Alignment.Center).size(44.dp)
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f))))
            )
            if (def.id == "smart:fav") {
                Icon(
                    Icons.Default.Favorite, null,
                    tint = Color(0xFFFF6B81),
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp).size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(def.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${def.items.size} " + trans.t("items", "elementi"), color = Color.White.copy(alpha = 0.55f), fontSize = 13.sp)
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = modifier)
}

@Composable
private fun AlbumsContent(
    smart: List<AlbumDef>,
    custom: List<AlbumDef>,
    topPad: Dp,
    bottomPad: Dp,
    extraStartPad: Dp = 0.dp,
    isLargeScreen: Boolean = false,
    backdrop: Backdrop?,
    accent: Color,
    trans: Trans6,
    onOpen: (AlbumDef) -> Unit,
    onNew: () -> Unit
) {
    LazyVerticalGrid(
        columns = if (isLargeScreen) GridCells.Adaptive(minSize = 185.dp) else GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp + extraStartPad, end = 16.dp, top = topPad, bottom = bottomPad),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            SectionTitle(trans.t("Smart albums", "Album smart"), Modifier.padding(top = 4.dp))
        }
        items(smart, key = { it.id }) { def -> AlbumCard(def, accent, trans) { onOpen(def) } }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionTitle(trans.t("My albums", "I miei album"))
                // Evita drawBackdrop(backdrop) dentro layerBackdrop(backdrop) per prevenire crash da ricorsione
                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, glassRim(), CircleShape)
                        .bounceClick(onClick = onNew)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+ " + trans.t("New", "Nuovo"),
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        if (custom.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .bounceClick(onClick = onNew)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.PhotoAlbum, null, tint = accent, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(trans.t("Create your first album", "Crea il tuo primo album"), color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text(
                        trans.t("Group the best shots of a trip or a day.", "Raggruppa gli scatti migliori di un viaggio o di un giorno."),
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            items(custom, key = { it.id }) { def -> AlbumCard(def, accent, trans) { onOpen(def) } }
        }
    }
}

@Composable
private fun AlbumPickerSheet(
    albums: List<AlbumDef>,
    backdrop: Backdrop?,
    accent: Color,
    trans: Trans6,
    onPick: (AlbumDef) -> Unit,
    onNew: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val sheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
    ) {
        AnimatedVisibility(
            visible = shown,
            enter = fadeIn(tween(160)) + slideInVertically(tween(260)) { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = sheetShape,
                        refractionHeight = 14.dp,
                        refractionAmount = 24.dp,
                        blurRadius = 14.dp,
                        tint = Color.Black.copy(alpha = 0.40f),
                        backdrop = backdrop
                    )
                    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.3f), Color.Transparent)), sheetShape)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .navigationBarsPadding()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(trans.t("Add to album", "Aggiungi ad album"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(accent.copy(alpha = 0.18f))
                        .bounceClick(onClick = onNew)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Add, null, tint = accent)
                    Text(trans.t("New album", "Nuovo album"), color = accent, fontWeight = FontWeight.SemiBold)
                }
                Column(
                    modifier = Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    albums.forEach { def ->
                        val cover = def.items.firstOrNull()
                        val bmp by produceState<Bitmap?>(cover?.let { GalleryThumbs.peek(it, 360) }, cover) {
                            if (value == null && cover != null) value = GalleryThumbs.load(context, cover, 360)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .bounceClick { onPick(def) }
                                .padding(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(GalleryCell)) {
                                val b = bmp
                                if (b != null) {
                                    Image(b.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    Icon(Icons.Default.PhotoAlbum, null, tint = Color.White.copy(alpha = 0.3f), modifier = Modifier.align(Alignment.Center))
                                }
                            }
                            Column {
                                Text(def.title, color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text("${def.items.size} " + trans.t("items", "elementi"), color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Viewer a pagine
// ---------------------------------------------------------------------------

@Composable
private fun ViewerPage(
    m: AppMedia,
    accent: Color,
    onZoomed: (Boolean) -> Unit,
    onTap: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: (Float) -> Unit,
    onPlay: () -> Unit
) {
    val context = LocalContext.current
    val thumb by produceState<Bitmap?>(GalleryThumbs.peek(m, 512), m) {
        if (value == null) value = GalleryThumbs.load(context, m, 512)
    }
    val full by produceState<Bitmap?>(null, m) {
        value = if (m.isVideo) null else GalleryThumbs.loadFull(context, m.uri)
    }
    val shown = full ?: thumb

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (shown != null) {
            ZoomableImage(
                bitmap = shown,
                modifier = Modifier.fillMaxSize(),
                onZoomedChange = onZoomed,
                onTap = onTap,
                onVerticalDrag = onDrag,
                onVerticalDragEnd = onDragEnd
            )
        } else {
            CircularProgressIndicator(color = accent, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
        }
        if (m.isVideo) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                    .bounceClick(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(40.dp))
            }
        }
    }
}

@Composable
fun GalleryViewer(
    items: List<AppMedia>,
    startIndex: Int,
    accentColor: Color,
    trans: Trans6,
    lib: GalleryLibrary,
    onClose: () -> Unit,
    onShare: (AppMedia) -> Unit,
    onDelete: (AppMedia) -> Unit,
    onPlayVideo: (AppMedia) -> Unit,
    onAddToAlbum: (AppMedia) -> Unit,
    onEdit: (AppMedia) -> Unit = {}
) {
    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backdrop = rememberLayerBackdrop()
    val pagerState = rememberPagerState(initialPage = startIndex.coerceIn(0, items.size - 1)) { items.size }
    var chrome by remember { mutableStateOf(true) }
    var zoomed by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var slideshow by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val progress = (abs(dragY) / 600f).coerceIn(0f, 1f)
    val current = items[pagerState.currentPage.coerceIn(0, items.size - 1)]
    val isFav = lib.isFavorite(current)

    val ambient by produceState<Bitmap?>(GalleryThumbs.peek(current, 360), current) {
        value = GalleryThumbs.peek(current, 360) ?: GalleryThumbs.load(context, current, 360)
    }
    val dateText = remember(current) {
        SimpleDateFormat("d MMM yyyy · HH:mm", Locale.getDefault()).format(current.takenMs)
    }

    // presentazione: avanza ogni 3 secondi
    LaunchedEffect(slideshow) {
        while (slideshow) {
            delay(3000)
            if (!zoomed && items.isNotEmpty()) {
                pagerState.animateScrollToPage((pagerState.currentPage + 1) % items.size)
            }
        }
    }

    val foldState = rememberFoldState()
    val density = LocalDensity.current

    BoxWithConstraints(Modifier.fillMaxSize().background(GalleryBg.copy(alpha = 1f - 0.65f * progress))) {
        val adaptiveSpec = remember(maxWidth, maxHeight, foldState, density) {
            computeAdaptiveLayoutSpec(maxWidth, maxHeight, density, foldState)
        }
        val isTabletopViewer = adaptiveSpec.useTabletopCameraSplit

        // contenuto = sorgente del vetro (le barre sono fratelli, non figli)
        Box(
            Modifier
                .then(
                    if (isTabletopViewer) {
                        Modifier.fillMaxWidth().height(adaptiveSpec.hingeTopDp).align(Alignment.TopCenter)
                    } else {
                        Modifier.fillMaxSize()
                    }
                )
                .layerBackdrop(backdrop)
        ) {
            ambient?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().perfBlur(56.dp).alpha(0.5f * (1f - progress))
                )
            }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f * (1f - progress))))
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !zoomed,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = dragY
                        val s = 1f - 0.12f * progress
                        scaleX = s
                        scaleY = s
                    }
            ) { page ->
                val m = items[page]
                ViewerPage(
                    m = m,
                    accent = accentColor,
                    onZoomed = { zoomed = it },
                    onTap = {
                        chrome = !chrome
                        if (slideshow && chrome) slideshow = false
                    },
                    onDrag = { dragY = it },
                    onDragEnd = { y ->
                        if (abs(y) > 220f) onClose()
                        else scope.launch {
                            animate(dragY, 0f, animationSpec = MotionSpecs.bounceBack()) { v, _ -> dragY = v }
                        }
                    },
                    onPlay = { onPlayVideo(m) }
                )
            }
        }

        val barsVisible = (chrome || isTabletopViewer) && progress < 0.05f

        // barra in alto
        AnimatedVisibility(
            visible = barsVisible,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 960.dp)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassCircleButton(Icons.AutoMirrored.Filled.ArrowBack, trans.t("Back", "Indietro"), backdrop, accentColor) { onClose() }
                Column(
                    modifier = Modifier.glassCapsule(backdrop).padding(horizontal = 18.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("${pagerState.currentPage + 1} / ${items.size}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(dateText, color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                }
                GlassCircleButton(Icons.Default.Info, trans.t("Info", "Info"), backdrop, accentColor, active = showInfo) {
                    showInfo = !showInfo
                }
            }
        }

        // barra in basso: info + azioni (capsula di vetro), sotto la cerniera in modalita' Tabletop
        AnimatedVisibility(
            visible = barsVisible,
            enter = fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 3 },
            exit = fadeOut(tween(160)) + slideOutVertically(tween(160)) { it / 3 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(
                    if (isTabletopViewer) {
                        Modifier.fillMaxWidth().height((adaptiveSpec.maxHeight - adaptiveSpec.hingeBottomDp).coerceAtLeast(120.dp))
                    } else {
                        Modifier
                    }
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isTabletopViewer) Modifier.fillMaxHeight().background(Color.Black.copy(alpha = 0.85f)) else Modifier),
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AnimatedVisibility(visible = showInfo) {
                        InfoCard(current, trans, backdrop, Modifier.widthIn(max = 480.dp).fillMaxWidth())
                    }
                    Row(
                        modifier = Modifier.glassCapsule(backdrop).padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CapsuleIconButton(Icons.Default.Share, trans.t("Share", "Condividi")) { onShare(current) }
                        if (!current.isVideo) {
                            CapsuleIconButton(Icons.Default.Tune, trans.t("Edit", "Modifica")) { onEdit(current) }
                        }
                        CapsuleIconButton(
                            icon = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            description = trans.t("Favorite", "Preferito"),
                            tint = if (isFav) Color(0xFFFF6B81) else Color.White
                        ) { lib.toggleFavorite(listOf(current)) }
                        CapsuleIconButton(Icons.Default.PhotoAlbum, trans.t("Add to album", "Aggiungi ad album")) { onAddToAlbum(current) }
                        CapsuleIconButton(
                            icon = if (slideshow) Icons.Default.Pause else Icons.Default.PlayArrow,
                            description = trans.t("Slideshow", "Presentazione"),
                            tint = if (slideshow) accentColor else Color.White
                        ) {
                            slideshow = !slideshow
                            if (slideshow) chrome = false
                        }
                        CapsuleIconButton(Icons.Default.Delete, trans.t("Delete", "Elimina"), tint = DangerRed) { confirmDelete = true }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Color(0xFF1C1C1F),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.7f),
            title = { Text(trans.t("Delete this item?", "Eliminare questo elemento?")) },
            text = { Text(trans.t("It will be removed from your device.", "Verrà rimosso dal dispositivo.")) },
            confirmButton = {
                Box(
                    Modifier
                        .clip(CircleShape)
                        .bounceClick { confirmDelete = false; onDelete(current) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(trans.t("Delete", "Elimina"), color = DangerRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                Box(
                    Modifier
                        .clip(CircleShape)
                        .bounceClick { confirmDelete = false }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(trans.t("Cancel", "Annulla"), color = Color.White.copy(alpha = 0.7f), fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

// ---------------------------------------------------------------------------
// Galleria completa
// ---------------------------------------------------------------------------

@Composable
fun AppGalleryScreen(
    accentColor: Color,
    trans: Trans6,
    onClose: () -> Unit,
    onOpenVideo: (Uri) -> Unit,
    isChristmasTheme: Boolean = false
) {
    val context = LocalContext.current
    val lib = rememberGalleryLibrary()
    val backdrop = rememberLayerBackdrop()

    var all by remember { mutableStateOf<List<AppMedia>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var tab by remember { mutableStateOf(GalleryTab.PHOTOS) }
    var filter by remember { mutableIntStateOf(0) } // 0 tutto, 1 foto, 2 video
    var userColumns by remember { mutableStateOf<Int?>(null) }
    var openAlbumId by remember { mutableStateOf<String?>(null) }
    var viewerIndex by remember { mutableStateOf<Int?>(null) }
    var sphereUri by remember { mutableStateOf<Uri?>(null) }
    val viewerProgress = remember { Animatable(0f) }
    val memoryProgress = remember { Animatable(0f) }
    val editorProgress = remember { Animatable(0f) }
    var editTarget by remember { mutableStateOf<AppMedia?>(null) }
    var activeMemory by remember { mutableStateOf<GalleryMemory?>(null) }
    var selectMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pickerTarget by remember { mutableStateOf<List<AppMedia>?>(null) }
    var confirmDelete by remember { mutableStateOf<List<AppMedia>?>(null) }
    var albumToDelete by remember { mutableStateOf<AlbumDef?>(null) }
    var nameDialog by remember { mutableStateOf<NameDialogState?>(null) }
    var pendingDelete by remember { mutableStateOf<List<AppMedia>>(emptyList()) }
    var headerPx by remember { mutableIntStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }

    // permessi di lettura (una sola richiesta per sessione)
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { reloadKey++ }
    LaunchedEffect(Unit) {
        if (!permissionAsked) {
            val missing = galleryPermissions().filter {
                ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
            }
            if (missing.isNotEmpty()) {
                permissionAsked = true
                permLauncher.launch(missing.toTypedArray())
            }
        }
    }
    LaunchedEffect(reloadKey) {
        loading = true
        all = AppGalleryRepository.load(context)
        loading = false
    }

    // liste derivate
    val smart = remember(all, lib.favorites) { smartAlbums(all, lib, trans) }
    val custom = remember(all, lib.albums) { customAlbums(all, lib) }
    val memories = remember(all, lib.favorites, lib.albums) { buildGalleryMemories(all, lib, trans) }
    val openDef = remember(openAlbumId, smart, custom) {
        openAlbumId?.let { id -> (smart + custom).firstOrNull { it.id == id } }
    }
    val inAlbum = openDef != null
    val photosList = remember(all, filter) {
        when (filter) {
            1 -> all.filter { !it.isVideo }
            2 -> all.filter { it.isVideo }
            else -> all
        }
    }
    val favItems = remember(all, lib.favorites) { all.filter { lib.isFavorite(it) } }
    val displayed: List<AppMedia> = when {
        openDef != null -> openDef.items
        tab == GalleryTab.PHOTOS -> photosList
        tab == GalleryTab.FAVORITES -> favItems
        else -> emptyList()
    }
    val selectedItems = remember(all, selected) { all.filter { lib.key(it) in selected } }

    fun exitSelect() {
        selectMode = false
        selected = emptySet()
    }

    // eliminazione (anche multipla) con conferma di sistema dove richiesta
    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        val p = pendingDelete
        pendingDelete = emptyList()
        if (res.resultCode == Activity.RESULT_OK && p.isNotEmpty()) {
            all = all.filterNot { a -> p.any { it.uri == a.uri } }
            lib.forget(p)
        }
    }

    fun deleteMedia(list: List<AppMedia>) {
        val resolver = context.contentResolver
        val done = ArrayList<AppMedia>()
        val failed = ArrayList<AppMedia>()
        var recoverable: RecoverableSecurityException? = null
        list.forEach { m ->
            try {
                if (resolver.delete(m.uri, null, null) > 0) done += m else failed += m
            } catch (e: SecurityException) {
                failed += m
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                    recoverable = e
                }
            }
        }
        if (done.isNotEmpty()) {
            all = all.filterNot { a -> done.any { it.uri == a.uri } }
            lib.forget(done)
        }
        if (failed.isNotEmpty()) {
            val rec = recoverable
            val sender = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                    MediaStore.createDeleteRequest(resolver, failed.map { it.uri }).intentSender
                Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && rec != null ->
                    rec.userAction.actionIntent.intentSender
                else -> null
            }
            if (sender != null) {
                pendingDelete = failed
                deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
            } else {
                Toast.makeText(context, trans.t("Could not delete", "Impossibile eliminare"), Toast.LENGTH_SHORT).show()
            }
        }
    }

    BackHandler(enabled = viewerIndex == null && pickerTarget != null) { pickerTarget = null }
    BackHandler(enabled = viewerIndex == null && pickerTarget == null && selectMode) { exitSelect() }
    BackHandler(enabled = viewerIndex == null && pickerTarget == null && !selectMode && inAlbum) { openAlbumId = null }

    val foldState = rememberFoldState()
    val density = LocalDensity.current

    BoxWithConstraints(Modifier.fillMaxSize().background(GalleryBg)) {
        val adaptiveSpec = remember(maxWidth, maxHeight, foldState, density) {
            computeAdaptiveLayoutSpec(maxWidth, maxHeight, density, foldState)
        }
        val defaultColumns = when (adaptiveSpec.widthClass) {
            AdaptiveWidthClass.EXPANDED -> 6
            AdaptiveWidthClass.MEDIUM -> 4
            AdaptiveWidthClass.COMPACT -> 3
        }
        val maxCycleColumns = if (adaptiveSpec.isLargeScreen) 7 else 5
        val columns = (userColumns ?: defaultColumns).coerceIn(3, maxCycleColumns)
        val showSideRail = adaptiveSpec.isExpanded && !selectMode && !inAlbum
        val railExtraStart = if (showSideRail) 104.dp else 0.dp

        val headerDp = with(LocalDensity.current) { headerPx.toDp() }
        val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val bottomPad = if (showSideRail) bottomInset + 28.dp else bottomInset + 120.dp

        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val p = maxOf(viewerProgress.value, memoryProgress.value, editorProgress.value)
                translationX = -size.width * 0.22f * p   // parallasse: la galleria scivola piano a sinistra
            }
        ) {
        // ---- contenuto: sorgente del vetro --------------------------------------------------
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(GalleryBg)) {
            AnimatedContent(
                targetState = Triple(tab, openAlbumId, filter),
                transitionSpec = { galleryPageTransition() },
                label = "galleryPage"
            ) { _ ->
            Box(Modifier.fillMaxSize().background(GalleryBg)) {
            if (!inAlbum && tab == GalleryTab.ALBUMS) {
                AlbumsContent(
                    smart = smart,
                    custom = custom,
                    topPad = headerDp,
                    bottomPad = bottomPad,
                    extraStartPad = railExtraStart,
                    isLargeScreen = adaptiveSpec.isLargeScreen,
                    backdrop = backdrop,
                    accent = accentColor,
                    trans = trans,
                    onOpen = { openAlbumId = it.id },
                    onNew = {
                        nameDialog = NameDialogState(trans.t("New album", "Nuovo album"), "") { name ->
                            lib.createAlbum(name, emptyList())
                        }
                    }
                )
            } else {
                MediaGridContent(
                    items = displayed,
                    loading = loading,
                    columns = columns,
                    selecting = selectMode,
                    selectedKeys = selected,
                    lib = lib,
                    topPad = headerDp,
                    bottomPad = bottomPad,
                    extraStartPad = railExtraStart,
                    accent = accentColor,
                    trans = trans,
                    emptyIcon = if (tab == GalleryTab.FAVORITES && !inAlbum) Icons.Default.Favorite else Icons.Default.PhotoLibrary,
                    emptyTitle = when {
                        inAlbum -> trans.t("Empty album", "Album vuoto")
                        tab == GalleryTab.FAVORITES -> trans.t("No favorites yet", "Ancora nessun preferito")
                        else -> trans.t("No photos yet", "Ancora nessuna foto")
                    },
                    emptySubtitle = when {
                        inAlbum -> trans.t("Add photos from the viewer or with Select.", "Aggiungi foto dal viewer o con Seleziona.")
                        tab == GalleryTab.FAVORITES -> trans.t("Tap the heart on a photo to keep it here.", "Tocca il cuore su una foto per tenerla qui.")
                        else -> trans.t("Photos and videos you capture in the app will appear here.", "Le foto e i video scattati nell'app compariranno qui.")
                    },
                    onClick = { index, m ->
                        if (selectMode) {
                            val k = lib.key(m)
                            selected = if (k in selected) selected - k else selected + k
                        } else if (m.isSphere) {
                            sphereUri = m.uri
                        } else viewerIndex = index
                    },
                    onLongClick = { _, m ->
                        selectMode = true
                        selected = selected + lib.key(m)
                    },
                    topBanner = if (tab == GalleryTab.PHOTOS && !inAlbum && !selectMode && filter == 0 && memories.isNotEmpty()) {
                        {
                            MemoriesCarousel(
                                memories = memories,
                                onSelectMemory = { activeMemory = it },
                                modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
                            )
                        }
                    } else null
                )
            }
            }
            }
        }

        // ---- intestazione di vetro ------------------------------------------------------------
        val title = when {
            openDef != null -> openDef.title
            tab == GalleryTab.PHOTOS -> trans.t("Gallery", "Galleria")
            tab == GalleryTab.ALBUMS -> trans.t("Albums", "Album")
            else -> trans.t("Favorites", "Preferiti")
        }
        val subtitle = if (!inAlbum && tab == GalleryTab.ALBUMS) {
            "${smart.size + custom.size} " + trans.t("albums", "album")
        } else if (loading) "…" else statsText(context, displayed, trans)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .onSizeChanged { headerPx = it.height }
                .background(Brush.verticalGradient(listOf(GalleryBg.copy(alpha = 0.72f), GalleryBg.copy(alpha = 0.34f), Color.Transparent)))
                .statusBarsPadding()
                .padding(start = 16.dp + railExtraStart, end = 16.dp, top = 8.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectMode) {
                    GlassPill(trans.t("Cancel", "Annulla"), backdrop, accentColor) { exitSelect() }
                } else {
                    GlassCircleButton(Icons.AutoMirrored.Filled.ArrowBack, trans.t("Back", "Indietro"), backdrop, accentColor) {
                        if (inAlbum) openAlbumId = null else onClose()
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (selectMode) {
                        GlassPill("${selected.size} " + trans.t("selected", "selezionati"), backdrop, accentColor, selected = true) {}
                    } else if (!inAlbum && tab == GalleryTab.ALBUMS) {
                        GlassCircleButton(Icons.Default.Add, trans.t("New album", "Nuovo album"), backdrop, accentColor) {
                            nameDialog = NameDialogState(trans.t("New album", "Nuovo album"), "") { name ->
                                lib.createAlbum(name, emptyList())
                            }
                        }
                    } else {
                        GlassCircleButton(Icons.Default.GridView, trans.t("Grid size", "Dimensione griglia"), backdrop, accentColor) {
                            userColumns = if (columns >= maxCycleColumns) 3 else columns + 1
                        }
                        GlassPill(trans.t("Select", "Seleziona"), backdrop, accentColor) { selectMode = true }
                        if (openDef?.custom == true) {
                            Box {
                                GlassCircleButton(Icons.Default.MoreVert, trans.t("More", "Altro"), backdrop, accentColor) { menuOpen = true }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text(trans.t("Rename album", "Rinomina album")) },
                                        leadingIcon = { Icon(Icons.Default.Edit, null) },
                                        onClick = {
                                            menuOpen = false
                                            openDef?.let { def ->
                                                nameDialog = NameDialogState(trans.t("Rename album", "Rinomina album"), def.title) { name ->
                                                    lib.renameAlbum(def.id, name)
                                                }
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(trans.t("Delete album", "Elimina album"), color = DangerRed) },
                                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = DangerRed) },
                                        onClick = {
                                            menuOpen = false
                                            albumToDelete = openDef
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Column {
                Text(title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp)
                Text(subtitle, color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
            }
            if (tab == GalleryTab.PHOTOS && !inAlbum && !selectMode) {
                GlassSegmented(
                    labels = listOf(trans.t("All", "Tutto"), trans.t("Photos", "Foto"), trans.t("Videos", "Video")),
                    selected = filter,
                    onSelect = { filter = it },
                    backdrop = backdrop
                )
            }
        }

        ChristmasGalleryBottomSnow(
            enabled = isChristmasTheme,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        // ---- navigation rail su tablet/schermi larghi ----------------------------------------
        AnimatedVisibility(
            visible = showSideRail,
            enter = fadeIn(tween(180)) + slideInHorizontally(tween(220)) { -it },
            exit = fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { -it },
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            GlassNavRail(
                tab = tab,
                onTab = { tab = it },
                backdrop = backdrop,
                accent = accentColor,
                trans = trans,
                isChristmasTheme = isChristmasTheme,
                modifier = Modifier
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(start = 14.dp)
            )
        }

        // ---- tab bar di vetro (scorre sotto le foto su telefoni e medi) ----------------------
        AnimatedVisibility(
            visible = !showSideRail && !selectMode && !inAlbum,
            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it },
            exit = fadeOut(tween(140)) + slideOutVertically(tween(180)) { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            GlassTabBar(
                tab = tab,
                onTab = { tab = it },
                backdrop = backdrop,
                accent = accentColor,
                trans = trans,
                isChristmasTheme = isChristmasTheme,
                modifier = Modifier.navigationBarsPadding().padding(bottom = 16.dp)
            )
        }

        // ---- barra azioni della selezione ---------------------------------------------------
        AnimatedVisibility(
            visible = selectMode,
            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it },
            exit = fadeOut(tween(140)) + slideOutVertically(tween(180)) { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val has = selectedItems.isNotEmpty()
            val allFav = has && selectedItems.all { lib.isFavorite(it) }
            Row(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
                    .glassCapsule(backdrop)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CapsuleIconButton(Icons.Default.Share, trans.t("Share", "Condividi"), enabled = has) {
                    shareMany(context, selectedItems)
                }
                CapsuleIconButton(
                    icon = if (allFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    description = trans.t("Favorite", "Preferito"),
                    tint = if (allFav) Color(0xFFFF6B81) else Color.White,
                    enabled = has
                ) { lib.toggleFavorite(selectedItems) }
                CapsuleIconButton(Icons.Default.PhotoAlbum, trans.t("Add to album", "Aggiungi ad album"), enabled = has) {
                    pickerTarget = selectedItems
                }
                if (openDef?.custom == true) {
                    CapsuleIconButton(Icons.Default.RemoveCircleOutline, trans.t("Remove from album", "Rimuovi dall'album"), enabled = has) {
                        openDef?.let { lib.removeFromAlbum(it.id, selectedItems) }
                        exitSelect()
                    }
                }
                CapsuleIconButton(Icons.Default.Delete, trans.t("Delete", "Elimina"), tint = DangerRed, enabled = has) {
                    confirmDelete = selectedItems
                }
            }
        }

        } // fine parallasse

        // ---- viewer a schermo intero ------------------------------------------------------
        sphereUri?.let { su ->
            PhotoSphereFileViewer(
                uri = su,
                accentColor = accentColor,
                hazeState = null,
                trans = trans,
                onClose = { sphereUri = null }
            )
        }

        SlideBackHost(target = viewerIndex, onBack = { viewerIndex = null }, progress = viewerProgress) { idx ->
            GalleryViewer(
                items = displayed,
                startIndex = idx,
                accentColor = accentColor,
                trans = trans,
                lib = lib,
                onClose = { viewerIndex = null },
                onShare = { shareMedia(context, it) },
                onDelete = { deleteMedia(listOf(it)) },
                onPlayVideo = { onOpenVideo(it.uri) },
                onAddToAlbum = { pickerTarget = listOf(it) },
                onEdit = { editTarget = it }
            )
        }

        SlideBackHost(target = activeMemory, onBack = { activeMemory = null }, progress = memoryProgress) { mem ->
            MemoryStoryViewer(
                memory = mem,
                lib = lib,
                accentColor = accentColor,
                trans = trans,
                onClose = { activeMemory = null },
                onShare = { shareMedia(context, it) },
                onEdit = { editTarget = it },
                onPlayVideo = { onOpenVideo(it.uri) }
            )
        }

        // Modifica come TENDINA dal basso (AI, Luce, Colore, Dettagli, Filtri, Ritaglio)
        EditDrawerHost(
            target = editTarget,
            accentColor = accentColor,
            onDismiss = { editTarget = null }
        ) { m ->
            PhotoEditorScreen(
                media = m,
                accentColor = accentColor,
                trans = trans,
                onClose = { editTarget = null },
                onSaved = { editTarget = null; viewerIndex = null; activeMemory = null; reloadKey++ }
            )
        }

        // ---- scelta album ---------------------------------------------------------------------
        pickerTarget?.let { target ->
            AlbumPickerSheet(
                albums = custom,
                backdrop = backdrop,
                accent = accentColor,
                trans = trans,
                onPick = { def ->
                    lib.addToAlbum(def.id, target)
                    Toast.makeText(context, trans.t("Added to ", "Aggiunto a ") + def.title, Toast.LENGTH_SHORT).show()
                    pickerTarget = null
                    exitSelect()
                },
                onNew = {
                    nameDialog = NameDialogState(trans.t("New album", "Nuovo album"), "") { name ->
                        lib.createAlbum(name, target)
                        Toast.makeText(context, trans.t("Added to ", "Aggiunto a ") + name, Toast.LENGTH_SHORT).show()
                        pickerTarget = null
                        exitSelect()
                    }
                },
                onDismiss = { pickerTarget = null }
            )
        }
    }

    // ---- dialoghi --------------------------------------------------------------------------------
    nameDialog?.let { d ->
        NameDialog(
            title = d.title,
            initial = d.initial,
            accent = accentColor,
            trans = trans,
            onConfirm = { name ->
                d.onConfirm(name)
                nameDialog = null
            },
            onDismiss = { nameDialog = null }
        )
    }

    confirmDelete?.let { list ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            containerColor = Color(0xFF1C1C1F),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.7f),
            title = { Text(trans.t("Delete ${list.size} item(s)?", "Eliminare ${list.size} element${if (list.size == 1) "o" else "i"}?")) },
            text = { Text(trans.t("They will be removed from your device.", "Verranno rimossi dal dispositivo.")) },
            confirmButton = {
                Box(
                    Modifier
                        .clip(CircleShape)
                        .bounceClick {
                            confirmDelete = null
                            deleteMedia(list)
                            exitSelect()
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) { Text(trans.t("Delete", "Elimina"), color = DangerRed, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                Box(
                    Modifier
                        .clip(CircleShape)
                        .bounceClick { confirmDelete = null }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(trans.t("Cancel", "Annulla"), color = Color.White.copy(alpha = 0.7f), fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    albumToDelete?.let { def ->
        AlertDialog(
            onDismissRequest = { albumToDelete = null },
            containerColor = Color(0xFF1C1C1F),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.7f),
            title = { Text(trans.t("Delete album \"${def.title}\"?", "Eliminare l'album \"${def.title}\"?")) },
            text = { Text(trans.t("Photos stay on your device.", "Le foto restano sul dispositivo.")) },
            confirmButton = {
                Box(
                    Modifier
                        .clip(CircleShape)
                        .bounceClick {
                            lib.deleteAlbum(def.id)
                            albumToDelete = null
                            openAlbumId = null
                            exitSelect()
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) { Text(trans.t("Delete", "Elimina"), color = DangerRed, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                Box(
                    Modifier
                        .clip(CircleShape)
                        .bounceClick { albumToDelete = null }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(trans.t("Cancel", "Annulla"), color = Color.White.copy(alpha = 0.7f), fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

// ---------------------------------------------------------------------------
// Preview dopo lo scatto (sostituisce CapturedPhotoViewerDialog)
// ---------------------------------------------------------------------------

@Composable
fun PhotoPreviewDialog(
    photo: Bitmap,
    accentColor: Color,
    onDismiss: () -> Unit,
    onOpenInGemini: () -> Unit,
    onOpenGallery: () -> Unit,
    trans: Trans6
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val motion = rememberMotionDialogState()
    val backdrop = rememberLayerBackdrop()
    var chrome by remember { mutableStateOf(true) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val progress = (abs(dragY) / 600f).coerceIn(0f, 1f)

    val isGeminiInstalled = remember(context) {
        try {
            val pkg = "com.google.android.apps.bard"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(pkg, 0)
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    Dialog(
        onDismissRequest = { motion.close() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        MotionDialogContent(
            state = motion,
            onClosed = onDismiss,
            origin = TransformOrigin(0.15f, 0.9f)
        ) {
            Box(Modifier.fillMaxSize().background(GalleryBg.copy(alpha = 1f - 0.6f * progress))) {
                // contenuto = sorgente del vetro
                Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                    Image(
                        bitmap = photo.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().perfBlur(56.dp).alpha(0.5f * (1f - progress))
                    )
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f * (1f - progress))))
                    Box(
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            translationY = dragY
                            val s = 1f - 0.12f * progress
                            scaleX = s
                            scaleY = s
                        }
                    ) {
                        ZoomableImage(
                            bitmap = photo,
                            modifier = Modifier.fillMaxSize(),
                            onTap = { chrome = !chrome },
                            onVerticalDrag = { dragY = it },
                            onVerticalDragEnd = { y ->
                                if (abs(y) > 220f) motion.close()
                                else scope.launch {
                                    animate(dragY, 0f, animationSpec = MotionSpecs.bounceBack()) { v, _ -> dragY = v }
                                }
                            }
                        )
                    }
                }

                val barsVisible = chrome && progress < 0.05f

                AnimatedVisibility(
                    visible = barsVisible,
                    enter = fadeIn(tween(160)),
                    exit = fadeOut(tween(160)),
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassCircleButton(Icons.Default.Close, trans.t("Close", "Chiudi"), backdrop, accentColor) { motion.close() }
                        Text(
                            text = "${photo.width} × ${photo.height}",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.glassCapsule(backdrop).padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassCircleButton(Icons.Default.GridView, trans.t("All photos", "Tutte le foto"), backdrop, accentColor, active = true) {
                                motion.close()
                                onOpenGallery()
                            }
                            GlassCircleButton(Icons.Default.Share, trans.t("Share", "Condividi"), backdrop, accentColor) {
                                shareBitmap(context, photo)
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = barsVisible,
                    enter = fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 3 },
                    exit = fadeOut(tween(160)) + slideOutVertically(tween(160)) { it / 3 },
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(start = 20.dp, end = 20.dp, bottom = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(accentColor)
                                .bounceClick { onOpenInGemini() }
                                .padding(horizontal = 22.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, null, tint = Color.Black, modifier = Modifier.size(22.dp))
                            Text(
                                trans("IMPROVE WITH GEMINI", "MIGLIORA CON GEMINI", "AMÉLIORER AVEC GEMINI", "MIT GEMINI VERBESSERN", "MEJORAR CON GEMINI", "УЛУЧШИТЬ С GEMINI"),
                                color = Color.Black,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                letterSpacing = 0.5.sp
                            )
                        }
                        if (!isGeminiInstalled) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .bounceClick { openGeminiInPlayStore(context) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    trans.t("Get Google Gemini on Play Store", "Scarica l'app Google Gemini da Play Store"),
                                    color = Color.White.copy(alpha = 0.7f),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tendina di modifica: sale dal basso sopra la galleria, con bordi superiori arrotondati
 * e maniglia. Il contenuto (PhotoEditorScreen) resta identico. Il velo NON chiude la tendina,
 * così non si perdono modifiche non salvate: si chiude con la X dell'editor, con Indietro
 * (rispettando la conferma di uscita se dirty) o trascinando la maniglia verso il basso.
 */
@Composable
fun EditDrawerHost(
    target: AppMedia?,
    accentColor: Color,
    onDismiss: () -> Unit,
    content: @Composable (AppMedia) -> Unit
) {
    // tiene l'ultimo file aperto mentre la tendina scende, così non sparisce di colpo
    var shown by remember { mutableStateOf<AppMedia?>(null) }
    if (target != null) shown = target
    val visible = target != null
    val topShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    val closeRequestRef = remember { mutableStateOf<(() -> Boolean)?>(null) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThresholdPx = remember(density) { with(density) { 160.dp.toPx() } }
    val dragOffsetY = remember { Animatable(0f) }

    LaunchedEffect(target) {
        if (target != null) {
            dragOffsetY.snapTo(0f)
        }
    }

    BackHandler(enabled = visible) {
        val handled = closeRequestRef.value?.invoke()
        if (handled == null) {
            onDismiss()
        }
    }

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = visible, enter = fadeIn(tween(200)), exit = fadeOut(tween(220))) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f),
                initialOffsetY = { it }
            ),
            exit = slideOutVertically(animationSpec = tween(260), targetOffsetY = { it })
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.94f)
                    .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
                    .clip(topShape)
                    .background(Color(0xFF0B0B0D))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), topShape)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .pointerInput(dismissThresholdPx) {
                            detectVerticalDragGestures(
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    scope.launch {
                                        dragOffsetY.snapTo((dragOffsetY.value + dragAmount).coerceAtLeast(0f))
                                    }
                                },
                                onDragEnd = {
                                    scope.launch {
                                        if (dragOffsetY.value >= dismissThresholdPx) {
                                            val closed = closeRequestRef.value?.invoke() ?: run {
                                                onDismiss()
                                                true
                                            }
                                            if (!closed) {
                                                dragOffsetY.animateTo(
                                                    0f,
                                                    spring(dampingRatio = 0.82f, stiffness = 360f)
                                                )
                                            }
                                        } else {
                                            dragOffsetY.animateTo(
                                                0f,
                                                spring(dampingRatio = 0.82f, stiffness = 360f)
                                            )
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch {
                                        dragOffsetY.animateTo(
                                            0f,
                                            spring(dampingRatio = 0.82f, stiffness = 360f)
                                        )
                                    }
                                }
                            )
                        }
                        .padding(top = 12.dp, bottom = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .width(42.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.3f))
                    )
                }
                shown?.let { m ->
                    CompositionLocalProvider(
                        LocalEditCloseRequestHost provides closeRequestRef,
                        LocalEditDrawerVisible provides visible
                    ) {
                        Box(Modifier.weight(1f).fillMaxWidth()) { content(m) }
                    }
                }
            }
        }
    }
}
