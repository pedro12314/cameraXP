package com.example.ui.camera

// =============================================================================
//  PERSONALIZZAZIONE PROFILO: avatar da galleria, banner 3:1, cornici Canvas.
//  Gli asset vengono ritagliati/salvati in filesDir/profiles/<user>_*.jpg.
// =============================================================================

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.motion.bounceClick
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.math.min

enum class ProfileFrame(val key: String) {
    NONE("none"),
    SAKURA("sakura"),
    FROG_POND("frog_pond"),
    MOON_CAT("moon_cat"),
    COZY_CAFE("cozy_cafe"),
    VINYL_MUSIC("vinyl_music"),
    ICE_FROST("ice_frost"),
    CAT_PINK("cat_pink"),
    CAT_BLACK("cat_black"),
    CAT_BOW("cat_bow"),
    ANIME_RAGE("anime_rage"),
    ANGEL("angel"),
    WOLF("wolf"),
    ORANGE_CAT("orange_cat"),
    WHITE_ROSES("white_roses"),
    INK_SAKURA("ink_sakura"),
    XMAS("xmas"),
    CINNA_PLUSH("cinna_plush"),
    SHADOW_FLAME("shadow_flame"),
    GOTH_TIARA("goth_tiara"),
    PINK_HEARTS("pink_hearts"),
    SPIRIT_FLAME("spirit_flame"),
    MECHA_VISOR("mecha_visor"),
    BUNNY_01("bunny_01"),
    GOLD("gold"),
    NEON("neon"),
    OG("og"),
    STARS("stars");

    companion object {
        fun fromKey(k: String?): ProfileFrame = entries.firstOrNull { it.key == k } ?: NONE
    }
}

fun frameLabel(
    frame: ProfileFrame,
    trans: (String, String, String, String, String, String) -> String
): String = when (frame) {
    ProfileFrame.NONE -> trans("None", "Nessuna", "Aucune", "Keine", "Ninguna", "Нет")
    ProfileFrame.SAKURA -> trans("Sakura", "Sakura", "Sakura", "Sakura", "Sakura", "Сакура")
    ProfileFrame.FROG_POND -> trans("Frog Pond", "Stagno", "Étang", "Teich", "Estanque", "Пруд")
    ProfileFrame.MOON_CAT -> trans("Moon Cat", "Gatto Luna", "Chat Lune", "Mondkatze", "Gato Luna", "Кот и луна")
    ProfileFrame.COZY_CAFE -> trans("Cozy Study", "Caffè", "Café", "Gemütlich", "Café", "Уют")
    ProfileFrame.VINYL_MUSIC -> trans("Vinyl", "Vinile", "Vinyle", "Vinyl", "Vinilo", "Винил")
    ProfileFrame.ICE_FROST -> trans("Ice Frost", "Ghiaccio", "Glace", "Eis", "Hielo", "Лёд")
    ProfileFrame.CAT_PINK -> trans("Kawaii Cat", "Gatto Rosa", "Chat Rose", "Rosa Katze", "Gato Rosa", "Милый кот")
    ProfileFrame.CAT_BLACK -> trans("Black Cat", "Gatto Nero", "Chat Noir", "Schwarze Katze", "Gato Negro", "Чёрный кот")
    ProfileFrame.CAT_BOW -> trans("Bow Cat", "Gatto Fiocco", "Chat Nœud", "Schleifenkatze", "Gato Lazo", "Кот с бантом")
    ProfileFrame.ANIME_RAGE -> trans("Anime", "Anime", "Anime", "Anime", "Anime", "Аниме")
    ProfileFrame.ANGEL -> trans("Angel", "Angelo", "Ange", "Engel", "Ángel", "Ангел")
    ProfileFrame.WOLF -> trans("Wolf", "Lupo", "Loup", "Wolf", "Lobo", "Волк")
    ProfileFrame.ORANGE_CAT -> trans("Meme Cat", "Gatto Arancio", "Chat Roux", "Roter Kater", "Gato Naranja", "Рыжий кот")
    ProfileFrame.WHITE_ROSES -> trans("Roses", "Rose", "Roses", "Rosen", "Rosas", "Розы")
    ProfileFrame.INK_SAKURA -> trans("Ink Brush", "Inchiostro", "Encre", "Tusche", "Tinta", "Тушь")
    ProfileFrame.XMAS -> trans("Wreath", "Natale", "Noël", "Weihnachten", "Navidad", "Рождество")
    ProfileFrame.CINNA_PLUSH -> trans("Fluffy", "Peluche", "Peluche", "Plüsch", "Peluche", "Плюш")
    ProfileFrame.SHADOW_FLAME -> trans("Shadow", "Ombra", "Ombre", "Schatten", "Sombra", "Тень")
    ProfileFrame.GOTH_TIARA -> trans("Goth", "Goth", "Goth", "Goth", "Goth", "Готика")
    ProfileFrame.PINK_HEARTS -> trans("Love", "Cuori", "Cœurs", "Herzen", "Corazones", "Сердца")
    ProfileFrame.SPIRIT_FLAME -> trans("Spirit", "Fiamma", "Flamme", "Flamme", "Llama", "Пламя")
    ProfileFrame.MECHA_VISOR -> trans("Mecha", "Mecha", "Méca", "Mecha", "Mecha", "Меха")
    ProfileFrame.BUNNY_01 -> trans("Bunny 01", "Coniglio 01", "Lapin 01", "Hase 01", "Conejo 01", "Кролик 01")
    ProfileFrame.GOLD -> trans("Gold", "Oro", "Or", "Gold", "Oro", "Золото")
    ProfileFrame.NEON -> trans("Neon", "Neon", "Néon", "Neon", "Neón", "Неон")
    ProfileFrame.OG -> "OG"
    ProfileFrame.STARS -> trans("Stars", "Stelle", "Étoiles", "Sterne", "Estrellas", "Звёзды")
}

private val OWNER_USERNAMES = setOf("pedrotech33", "pedrotech22")

fun isOwnerUsername(username: String?): Boolean =
    username?.trim()?.removePrefix("@")?.lowercase() in OWNER_USERNAMES

enum class ProfileBadge(val key: String) {
    NONE("none"),
    OWNER("owner"),
    OG("og"),
    MOON_CAT("moon_cat"),
    XMAS("xmas");

    companion object {
        fun fromKey(k: String?): ProfileBadge = entries.firstOrNull { it.key == k } ?: NONE

        fun ownedFor(context: Context, profile: UserProfile): List<ProfileBadge> = buildList {
            add(NONE)
            if (isOwnerUsername(profile.username)) add(OWNER)
            if (profile.isOg()) add(OG)
            if (CameraPreferences.isMoonCatFrameUnlocked(context)) add(MOON_CAT)
            if (CameraPreferences.christmasStatus(context) != CameraPreferences.ChristmasStatus.NOT_REDEEMED) add(XMAS)
        }

        fun resolve(context: Context, profile: UserProfile): ProfileBadge {
            val owned = ownedFor(context, profile)
            if (profile.badge == "auto" || profile.badge.isBlank()) {
                return when {
                    OWNER in owned -> OWNER
                    OG in owned -> OG
                    else -> NONE
                }
            }
            val parsed = fromKey(profile.badge)
            return if (parsed in owned) parsed else NONE
        }
    }
}

fun badgeLabel(
    badge: ProfileBadge,
    trans: (String, String, String, String, String, String) -> String
): String = when (badge) {
    ProfileBadge.NONE -> trans("None", "Nessuna", "Aucune", "Keine", "Ninguna", "Нет")
    ProfileBadge.OWNER -> "OWNER"
    ProfileBadge.OG -> "OG"
    ProfileBadge.MOON_CAT -> "MOON"
    ProfileBadge.XMAS -> "XMAS"
}

object ProfileAssetStore {
    private const val DIR_NAME = "profiles"
    private const val AVATAR_PX = 512
    private const val BANNER_W = 1200
    private const val BANNER_H = 400

    fun dir(context: Context): File =
        File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }

    private fun safeUser(username: String): String =
        username.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "_")

    private fun isSafeFileName(name: String): Boolean =
        name.isNotBlank() &&
            !name.contains('/') &&
            !name.contains('\\') &&
            !name.contains("..") &&
            !name.contains('\u0000')

    fun fileName(username: String, kind: String): String {
        val safeKind = if (kind == "banner") "banner" else "avatar"
        return "${safeUser(username)}_${safeKind}.jpg"
    }

    fun file(context: Context, name: String?): File? {
        if (name.isNullOrBlank() || !isSafeFileName(name)) return null
        return runCatching {
            val base = dir(context).canonicalFile
            val f = File(base, name).canonicalFile
            if (f.parentFile == base && f.exists() && f.isFile) f else null
        }.getOrNull()
    }

    fun decodeOrientedBitmap(context: Context, uri: Uri, kind: String): Bitmap? {
        return try {
            val targetW = if (kind == "banner") BANNER_W else AVATAR_PX
            val targetH = if (kind == "banner") BANNER_H else AVATAR_PX
            val resolver = context.applicationContext.contentResolver

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            val maxTarget = maxOf(targetW, targetH) * 2
            while (bounds.outWidth / sample > maxTarget || bounds.outHeight / sample > maxTarget) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
                ?: return null

            val orientation = runCatching {
                resolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }
            }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

            val oriented = applyExifOrientation(raw, orientation)
            if (oriented !== raw) raw.recycle()
            oriented
        } catch (t: Throwable) {
            android.util.Log.e("ProfileAssetStore", "decodeOrientedBitmap($kind) fallito", t)
            null
        }
    }

    fun saveCroppedBitmap(
        context: Context,
        oriented: Bitmap,
        username: String,
        kind: String,
        normRect: RectF
    ): String? {
        return try {
            val targetW = if (kind == "banner") BANNER_W else AVATAR_PX
            val targetH = if (kind == "banner") BANNER_H else AVATAR_PX
            val imgW = oriented.width
            val imgH = oriented.height
            if (imgW <= 0 || imgH <= 0) return null

            val left = (normRect.left * imgW).toInt().coerceIn(0, imgW - 1)
            val top = (normRect.top * imgH).toInt().coerceIn(0, imgH - 1)
            val right = (normRect.right * imgW).toInt().coerceIn(left + 1, imgW)
            val bottom = (normRect.bottom * imgH).toInt().coerceIn(top + 1, imgH)
            val cropW = (right - left).coerceAtLeast(1)
            val cropH = (bottom - top).coerceAtLeast(1)

            val cropped = if (left != 0 || top != 0 || cropW != imgW || cropH != imgH) {
                Bitmap.createBitmap(oriented, left, top, cropW, cropH)
            } else oriented

            val outW = min(cropW, targetW)
            val outH = min(cropH, targetH)
            val finalBitmap = if (cropW == outW && cropH == outH) {
                cropped
            } else {
                val scaled = Bitmap.createScaledBitmap(cropped, outW, outH, true)
                if (cropped !== oriented && scaled !== cropped) cropped.recycle()
                scaled
            }

            val name = fileName(username, kind)
            val dest = File(dir(context), name)
            try {
                FileOutputStream(dest).use { out ->
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
            } finally {
                if (finalBitmap !== oriented) finalBitmap.recycle()
            }
            name
        } catch (t: Throwable) {
            android.util.Log.e("ProfileAssetStore", "saveCroppedBitmap($kind) fallito", t)
            null
        }
    }

    fun saveImage(context: Context, uri: Uri, username: String, kind: String): String? {
        return try {
            val targetW = if (kind == "banner") BANNER_W else AVATAR_PX
            val targetH = if (kind == "banner") BANNER_H else AVATAR_PX
            val oriented = decodeOrientedBitmap(context, uri, kind) ?: return null

            val finalBitmap = if (kind == "banner") {
                cropAspectAndScale(oriented, targetW, targetH)
            } else {
                cropSquareAndScale(oriented, AVATAR_PX)
            }
            if (finalBitmap !== oriented) oriented.recycle()

            val name = fileName(username, kind)
            val dest = File(dir(context), name)
            try {
                FileOutputStream(dest).use { out ->
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
            } finally {
                finalBitmap.recycle()
            }
            name
        } catch (t: Throwable) {
            android.util.Log.e("ProfileAssetStore", "saveImage($kind) fallito", t)
            null
        }
    }

    fun delete(context: Context, name: String?) {
        file(context, name)?.let { f ->
            runCatching { f.delete() }
        }
    }

    fun writeRaw(context: Context, name: String, input: InputStream): String? {
        if (!isSafeFileName(name)) return null
        return runCatching {
            val base = dir(context).canonicalFile
            val dest = File(base, name).canonicalFile
            if (dest.parentFile != base) return null
            FileOutputStream(dest).use { out -> input.copyTo(out) }
            name
        }.getOrNull()
    }

    fun assetsFor(context: Context, username: String): List<File> =
        listOfNotNull(
            file(context, fileName(username, "avatar")),
            file(context, fileName(username, "banner"))
        )

    private fun applyExifOrientation(src: Bitmap, orientation: Int): Bitmap {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                m.postRotate(90f)
                m.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                m.postRotate(270f)
                m.postScale(-1f, 1f)
            }
            else -> return src
        }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    private fun cropSquareAndScale(src: Bitmap, targetPx: Int): Bitmap {
        val side = min(src.width, src.height)
        val x = (src.width - side) / 2
        val y = (src.height - side) / 2
        val square = if (x != 0 || y != 0 || src.width != src.height) {
            Bitmap.createBitmap(src, x, y, side, side)
        } else src
        if (side <= targetPx) return square
        val scaled = Bitmap.createScaledBitmap(square, targetPx, targetPx, true)
        if (square !== src && scaled !== square) square.recycle()
        return scaled
    }

    private fun cropAspectAndScale(src: Bitmap, targetW: Int, targetH: Int): Bitmap {
        val targetRatio = targetW.toFloat() / targetH.toFloat()
        val srcRatio = src.width.toFloat() / src.height.toFloat()
        val cropW: Int
        val cropH: Int
        if (srcRatio > targetRatio) {
            cropH = src.height
            cropW = (src.height * targetRatio).toInt().coerceIn(1, src.width)
        } else {
            cropW = src.width
            cropH = (src.width / targetRatio).toInt().coerceIn(1, src.height)
        }
        val x = (src.width - cropW) / 2
        val y = (src.height - cropH) / 2
        val cropped = if (x != 0 || y != 0 || cropW != src.width || cropH != src.height) {
            Bitmap.createBitmap(src, x, y, cropW, cropH)
        } else src
        val outW = min(cropW, targetW)
        val outH = min(cropH, targetH)
        if (cropW == outW && cropH == outH) return cropped
        val scaled = Bitmap.createScaledBitmap(cropped, outW, outH, true)
        if (cropped !== src && scaled !== cropped) cropped.recycle()
        return scaled
    }
}

@Composable
private fun rememberAssetBitmap(file: File?, fallbackPath: String? = null): ImageBitmap? {
    val resolvedPath = file?.absolutePath ?: fallbackPath?.takeIf { it.isNotBlank() }
    val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = resolvedPath) {
        value = if (resolvedPath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val f = File(resolvedPath)
                    if (f.exists() && f.isFile) {
                        BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap()
                    } else null
                }.getOrNull()
            }
        }
    }
    return bmp
}

@Composable
fun ProfileAvatar(
    size: Dp,
    colorArgb: Long,
    emoji: String,
    photo: File?,
    frame: ProfileFrame,
    modifier: Modifier = Modifier,
    fallbackPhotoPath: String? = null,
    onClick: (() -> Unit)? = null
) {
    val bmp = rememberAssetBitmap(photo, fallbackPhotoPath)
    val baseModifier = modifier
        .size(size)
        .let { m -> if (onClick != null) m.bounceClick(onClick = onClick) else m }

    Box(
        modifier = baseModifier,
        contentAlignment = Alignment.Center
    ) {
        val innerPadding = if (frame == ProfileFrame.NONE) 2.dp else (size * 0.11f).coerceAtLeast(3.dp)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .clip(CircleShape)
                .background(Color(colorArgb)),
            contentAlignment = Alignment.Center
        ) {
            when {
                bmp != null -> {
                    Image(
                        bitmap = bmp,
                        contentDescription = "Profile photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                emoji.isNotBlank() -> {
                    Text(
                        text = emoji,
                        fontSize = (size.value * 0.38f).sp
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Profile photo",
                        tint = Color.White,
                        modifier = Modifier.size(size * 0.40f)
                    )
                }
            }
        }

        // Cornice disegnata in Canvas sopra il bordo dell'avatar
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawProfileFrameOverlay(frame)
        }
    }
}

@Composable
fun ProfileBanner(
    height: Dp,
    colorArgb: Long,
    photo: File?,
    modifier: Modifier = Modifier,
    bitmap: ImageBitmap? = null
) {
    val fileBmp = rememberAssetBitmap(if (bitmap == null) photo else null)
    val bmp = bitmap ?: fileBmp
    val baseColor = Color(colorArgb)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        baseColor.copy(alpha = 0.55f),
                        Color(0xFF141824),
                        baseColor.copy(alpha = 0.28f)
                    )
                )
            )
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = "Profile banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(baseColor.copy(alpha = 0.45f), Color.Transparent),
                        center = Offset(size.width * 0.25f, size.height * 0.35f),
                        radius = size.maxDimension * 0.55f
                    ),
                    radius = size.maxDimension * 0.55f,
                    center = Offset(size.width * 0.25f, size.height * 0.35f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.25f),
                        radius = size.maxDimension * 0.40f
                    ),
                    radius = size.maxDimension * 0.40f,
                    center = Offset(size.width * 0.85f, size.height * 0.25f)
                )
            }
        }
        // Leggera sfumatura inferiore per staccare avatar e contenuto
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFF060709).copy(alpha = 0.55f)
                        )
                    )
                )
        )
    }
}

@Composable
fun ProfileCustomizeDialog(
    profile: UserProfile,
    accentColor: Color,
    trans: (String, String, String, String, String, String) -> String,
    onDismiss: () -> Unit,
    onUpdated: (UserProfile) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var current by remember(profile) { mutableStateOf(profile) }
    var moonCatUnlocked by remember { mutableStateOf(CameraPreferences.isMoonCatFrameUnlocked(context)) }
    val ownedBadges = remember(current, moonCatUnlocked) { ProfileBadge.ownedFor(context, current) }
    var selectedBadge by remember(profile.username, profile.badge, moonCatUnlocked) {
        mutableStateOf(ProfileBadge.resolve(context, profile))
    }
    var selectedFrame by remember(profile.frame, moonCatUnlocked) {
        val parsed = ProfileFrame.fromKey(profile.frame)
        mutableStateOf(
            if (parsed == ProfileFrame.MOON_CAT && !moonCatUnlocked) ProfileFrame.NONE else parsed
        )
    }
    var showUnlockDialog by remember { mutableStateOf(false) }
    var unlockCodeInput by remember { mutableStateOf("") }
    var unlockCodeError by remember { mutableStateOf(false) }
    var pendingCrop by remember { mutableStateOf<Pair<String, Bitmap>?>(null) }

    val blockedMsg = trans(
        "Photo blocked: 18+ or illegal content is not allowed",
        "Foto bloccata: contenuti 18+ o illegali non sono consentiti",
        "Photo bloquée : contenu 18+ ou illégal interdit",
        "Foto blockiert: 18+- oder illegale Inhalte sind nicht erlaubt",
        "Foto bloqueada: no se permite contenido +18 o ilegal",
        "Фото заблокировано: контент 18+ и незаконный контент запрещены"
    )
    val modUnavailableMsg = trans(
        "Safety check unavailable, try again",
        "Controllo sicurezza non disponibile, riprova",
        "Vérification indisponible, réessayez",
        "Sicherheitsprüfung nicht verfügbar, erneut versuchen",
        "Verificación no disponible, intenta de nuevo",
        "Проверка безопасности недоступна, попробуйте снова"
    )

    val invalidFormatMsg = trans(
        "Unsupported format. Use JPEG, PNG, or WebP.",
        "Formato non supportato. Usa JPEG, PNG o WebP.",
        "Format non pris en charge. Utilisez JPEG, PNG ou WebP.",
        "Format nicht unterstützt. Bitte JPEG, PNG oder WebP nutzen.",
        "Formato no compatible. Usa JPEG, PNG o WebP.",
        "Неподдерживаемый формат. Используйте JPEG, PNG или WebP."
    )
    val tooLargeMsg = trans(
        "Image is too large (max 10 MB).",
        "Immagine troppo pesante (max 10 MB).",
        "Image trop volumineuse (10 Mo max).",
        "Bild ist zu groß (max. 10 MB).",
        "La imagen es demasiado grande (máx. 10 MB).",
        "Изображение слишком большое (макс. 10 МБ)."
    )
    val invalidDimsMsg = trans(
        "Image dimensions are not supported.",
        "Dimensioni dell'immagine non valide.",
        "Dimensions de l'image non valides.",
        "Bildabmessungen werden nicht unterstützt.",
        "Las dimensiones de la imagen no son válidas.",
        "Недопустимые размеры изображения."
    )
    val rateLimitedMsg = trans(
        "Please wait a moment before trying again.",
        "Attendi un attimo prima di riprovare.",
        "Patientez un instant avant de réessayer.",
        "Bitte warte kurz und versuche es erneut.",
        "Espera un momento antes de intentarlo de nuevo.",
        "Подождите немного перед следующей попыткой."
    )

    fun moderationToastMessage(mod: ModerationResult): String = when (mod) {
        is ModerationResult.Blocked -> blockedMsg
        is ModerationResult.Error -> when (mod.reason) {
            "invalid_format" -> invalidFormatMsg
            "image_too_large" -> tooLargeMsg
            "invalid_dimensions" -> invalidDimsMsg
            "rate_limited" -> rateLimitedMsg
            else -> modUnavailableMsg
        }
        is ModerationResult.Allowed -> ""
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val mod = withContext(Dispatchers.IO) { ImageModeration.checkUri(context, uri) }
            if (mod !is ModerationResult.Allowed) {
                busy = false
                Toast.makeText(context, moderationToastMessage(mod), Toast.LENGTH_LONG).show()
                return@launch
            }
            val bmp = withContext(Dispatchers.IO) {
                ProfileAssetStore.decodeOrientedBitmap(context, uri, "avatar")
            }
            busy = false
            if (bmp != null) {
                pendingCrop?.second?.takeIf { !it.isRecycled }?.recycle()
                pendingCrop = "avatar" to bmp
            }
        }
    }

    val bannerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val mod = withContext(Dispatchers.IO) { ImageModeration.checkUri(context, uri) }
            if (mod !is ModerationResult.Allowed) {
                busy = false
                Toast.makeText(context, moderationToastMessage(mod), Toast.LENGTH_LONG).show()
                return@launch
            }
            val bmp = withContext(Dispatchers.IO) {
                ProfileAssetStore.decodeOrientedBitmap(context, uri, "banner")
            }
            busy = false
            if (bmp != null) {
                pendingCrop?.second?.takeIf { !it.isRecycled }?.recycle()
                pendingCrop = "banner" to bmp
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingCrop?.second?.takeIf { !it.isRecycled }?.recycle()
        }
    }

    val avatarFile = ProfileAssetStore.file(context, current.avatarFile)
    val bannerFile = ProfileAssetStore.file(context, current.bannerFile)
    val hasCustomPhoto = avatarFile != null || !current.avatarPhotoPath.isNullOrBlank()
    val hasCustomBanner = bannerFile != null

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = Color(0xFF151821),
        title = {
            Text(
                text = trans(
                    "Customize profile",
                    "Personalizza profilo",
                    "Personnaliser le profil",
                    "Profil anpassen",
                    "Personalizar perfil",
                    "Настроить профиль"
                ),
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Anteprima live banner + avatar sovrapposto (senza ritagliare la parte inferiore dell'avatar)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 26.dp)
                ) {
                    ProfileBanner(
                        height = 104.dp,
                        colorArgb = current.avatarColorArgb,
                        photo = bannerFile,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                    )
                    ProfileAvatar(
                        size = 76.dp,
                        colorArgb = current.avatarColorArgb,
                        emoji = current.avatarEmoji,
                        photo = avatarFile,
                        frame = selectedFrame,
                        fallbackPhotoPath = current.avatarPhotoPath,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .offset(y = 26.dp)
                    )
                }

                // Pulsanti Foto / Banner
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CustomizeActionPill(
                        icon = Icons.Default.AddAPhoto,
                        label = trans("Photo", "Foto", "Photo", "Foto", "Foto", "Фото"),
                        accentColor = accentColor,
                        enabled = !busy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_customize_photo_button")
                    ) {
                        avatarPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    CustomizeActionPill(
                        icon = Icons.Default.Wallpaper,
                        label = trans("Banner", "Banner", "Bannière", "Banner", "Banner", "Баннер"),
                        accentColor = accentColor,
                        enabled = !busy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_customize_banner_button")
                    ) {
                        bannerPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                }

                // Rimozione foto / banner se presenti
                if (hasCustomPhoto || hasCustomBanner) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasCustomPhoto) {
                            CustomizeRemovePill(
                                label = trans("Remove photo", "Rimuovi foto", "Suppr. photo", "Foto entf.", "Quitar foto", "Убрать фото"),
                                enabled = !busy,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_customize_remove_photo_button")
                            ) {
                                busy = true
                                scope.launch {
                                    val updated = withContext(Dispatchers.IO) {
                                        ProfileAssetStore.delete(context, current.avatarFile)
                                        UserProfiles.updateAppearance(
                                            context = context,
                                            username = current.username,
                                            avatarFile = ""
                                        )
                                    }
                                    busy = false
                                    if (updated != null) {
                                        current = updated
                                        onUpdated(updated)
                                    }
                                }
                            }
                        }
                        if (hasCustomBanner) {
                            CustomizeRemovePill(
                                label = trans("Remove banner", "Rimuovi banner", "Suppr. bannière", "Banner entf.", "Quitar banner", "Убрать баннер"),
                                enabled = !busy,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_customize_remove_banner_button")
                            ) {
                                busy = true
                                scope.launch {
                                    val updated = withContext(Dispatchers.IO) {
                                        ProfileAssetStore.delete(context, current.bannerFile)
                                        UserProfiles.updateAppearance(
                                            context = context,
                                            username = current.username,
                                            bannerFile = ""
                                        )
                                    }
                                    busy = false
                                    if (updated != null) {
                                        current = updated
                                        onUpdated(updated)
                                    }
                                }
                            }
                        }
                    }
                }

                if (selectedBadge != ProfileBadge.NONE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "@${current.username}",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.width(6.dp))
                        ProfileBadgeChip(selectedBadge)
                    }
                }

                // Selettore targhetta profilo (solo tra quelle possedute)
                Text(
                    text = trans("Profile badge", "Targhetta profilo", "Badge de profil", "Profil-Abzeichen", "Insignia de perfil", "Значок профиля"),
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ownedBadges.forEach { b ->
                        val isSelected = b == selectedBadge
                        Row(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) accentColor.copy(alpha = 0.16f)
                                    else Color.White.copy(alpha = 0.05f)
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) accentColor else Color.White.copy(alpha = 0.10f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .testTag("profile_badge_option_${b.key}")
                                .bounceClick(enabled = !busy) { selectedBadge = b }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (b == ProfileBadge.NONE) {
                                Text(
                                    text = badgeLabel(b, trans),
                                    color = if (isSelected) accentColor else Color.White.copy(alpha = 0.85f),
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            } else {
                                ProfileBadgeChip(b)
                            }
                        }
                    }
                }

                Text(
                    text = trans("Frame", "Cornice", "Cadre", "Rahmen", "Marco", "Рамка"),
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )

                LazyHorizontalGrid(
                    rows = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                ) {
                    items(ProfileFrame.entries, key = { it.key }) { f ->
                        val isLocked = f == ProfileFrame.MOON_CAT && !moonCatUnlocked
                        val isSelected = f == selectedFrame && !isLocked
                        Box(
                            modifier = Modifier
                                .width(76.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isSelected) accentColor.copy(alpha = 0.16f)
                                    else Color.White.copy(alpha = 0.05f)
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) accentColor else Color.White.copy(alpha = 0.10f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .testTag("profile_frame_option_${f.key}")
                                .bounceClick(enabled = !busy) {
                                    if (isLocked) {
                                        unlockCodeInput = ""
                                        unlockCodeError = false
                                        showUnlockDialog = true
                                    } else {
                                        selectedFrame = f
                                    }
                                }
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(if (isLocked) 0.72f else 1f)
                                    .padding(horizontal = 6.dp, vertical = 6.dp)
                            ) {
                                ProfileAvatar(
                                    size = 46.dp,
                                    colorArgb = current.avatarColorArgb,
                                    emoji = current.avatarEmoji,
                                    photo = avatarFile,
                                    frame = f,
                                    fallbackPhotoPath = current.avatarPhotoPath
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = frameLabel(f, trans),
                                    color = if (isSelected) accentColor else Color.White.copy(alpha = 0.85f),
                                    fontSize = 10.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isLocked) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF0A0B0F).copy(alpha = 0.92f))
                                        .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = trans("Locked", "Bloccata", "Verrouillée", "Gesperrt", "Bloqueado", "Закрыта"),
                                        tint = Color.White,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    if (!CameraPreferences.isFrameUnlocked(context, selectedFrame)) return@TextButton
                    busy = true
                    scope.launch {
                        val updated = withContext(Dispatchers.IO) {
                            UserProfiles.updateAppearance(
                                context = context,
                                username = current.username,
                                frame = selectedFrame.key,
                                badge = selectedBadge.key
                            )
                        }
                        busy = false
                        if (updated != null) {
                            onUpdated(updated)
                        }
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("profile_customize_save_button")
            ) {
                Text(
                    trans("Save", "Salva", "Enregistrer", "Speichern", "Guardar", "Сохранить"),
                    color = accentColor,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !busy,
                onClick = onDismiss
            ) {
                Text(
                    trans("Close", "Chiudi", "Fermer", "Schließen", "Cerrar", "Закрыть"),
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
        }
    )

    if (showUnlockDialog) {
        AlertDialog(
            onDismissRequest = { showUnlockDialog = false },
            containerColor = Color(0xFF17181D),
            title = {
                Text(
                    text = trans(
                        "Unlock Moon Cat frame",
                        "Sblocca cornice Gatto Luna",
                        "Débloquer le cadre Chat Lune",
                        "Mondkatze-Rahmen freischalten",
                        "Desbloquear marco Gato Luna",
                        "Открыть рамку «Кот и луна»"
                    ),
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = trans(
                            "Enter the unlock code to get this frame.",
                            "Inserisci il codice segreto per ottenere questa cornice.",
                            "Entrez le code secret pour obtenir ce cadre.",
                            "Gib den Geheimcode ein, um diesen Rahmen zu erhalten.",
                            "Introduce el código para obtener este marco.",
                            "Введите код для получения этой рамки."
                        ),
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = unlockCodeInput,
                        onValueChange = {
                            unlockCodeInput = it.filter { c -> c.isDigit() }.take(8)
                            unlockCodeError = false
                        },
                        singleLine = true,
                        label = {
                            Text(
                                trans("Code", "Codice", "Code", "Code", "Código", "Код"),
                                color = Color.White.copy(alpha = 0.55f)
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = accentColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_frame_unlock_code_input")
                    )
                    if (unlockCodeError) {
                        Text(
                            text = trans(
                                "Incorrect code",
                                "Codice errato",
                                "Code incorrect",
                                "Falscher Code",
                                "Código incorrecto",
                                "Неверный код"
                            ),
                            color = Color(0xFFFF6B6B),
                            fontSize = 12.sp
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val res = CameraPreferences.redeemMoonCatFrameCode(context, unlockCodeInput)
                        if (res == CameraPreferences.FrameCodeRedeem.WRONG_CODE) {
                            unlockCodeError = true
                        } else {
                            moonCatUnlocked = true
                            selectedFrame = ProfileFrame.MOON_CAT
                            showUnlockDialog = false
                        }
                    },
                    modifier = Modifier.testTag("profile_frame_unlock_confirm_button")
                ) {
                    Text(
                        trans("Unlock", "Sblocca", "Débloquer", "Freischalten", "Desbloquear", "Открыть"),
                        color = accentColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showUnlockDialog = false }) {
                    Text(
                        trans("Cancel", "Annulla", "Annuler", "Abbrechen", "Cancelar", "Отмена"),
                        color = Color.White.copy(alpha = 0.7f)
                    )
                }
            }
        )
    }

    pendingCrop?.let { (kind, bmp) ->
        if (!bmp.isRecycled) {
            ProfileImageCropDialog(
                bitmap = bmp,
                isBanner = kind == "banner",
                accentColor = accentColor,
                busy = busy,
                trans = trans,
                onCancel = {
                    pendingCrop = null
                    bmp.takeIf { !it.isRecycled }?.recycle()
                },
                onConfirm = { normRect ->
                    busy = true
                    pendingCrop = null
                    scope.launch {
                        val savedName = withContext(Dispatchers.IO) {
                            ProfileAssetStore.saveCroppedBitmap(
                                context = context,
                                oriented = bmp,
                                username = current.username,
                                kind = kind,
                                normRect = normRect
                            )
                        }
                        bmp.takeIf { !it.isRecycled }?.recycle()
                        val updated = if (savedName != null) {
                            withContext(Dispatchers.IO) {
                                if (kind == "banner") {
                                    UserProfiles.updateAppearance(
                                        context = context,
                                        username = current.username,
                                        bannerFile = savedName
                                    )
                                } else {
                                    UserProfiles.updateAppearance(
                                        context = context,
                                        username = current.username,
                                        avatarFile = savedName
                                    )
                                }
                            }
                        } else null
                        busy = false
                        if (updated != null) {
                            current = updated
                            onUpdated(updated)
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun CustomizeActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accentColor: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, accentColor.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
            .bounceClick(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun CustomizeRemovePill(
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFFF6B6B).copy(alpha = 0.12f))
            .border(1.dp, Color(0xFFFF6B6B).copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .bounceClick(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.DeleteOutline,
            contentDescription = null,
            tint = Color(0xFFFF8A8A),
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = Color(0xFFFF9E9E),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}
