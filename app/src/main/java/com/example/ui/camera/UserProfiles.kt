package com.example.ui.camera

// =============================================================================
//  PROFILI UTENTE — storage locale sul dispositivo (nessun server).
//  Le password non sono mai salvate in chiaro: PBKDF2-HMAC-SHA256 con un sale
//  casuale per profilo, 120.000 iterazioni. Più profili possono coesistere sul
//  telefono; uno solo alla volta è "attivo".
// =============================================================================

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.math.min

const val OG_CUTOFF_MS = 1_800_057_600_000L // 2027-01-16T00:00:00Z (fino al 15 gennaio 2027 incluso)

data class UserProfile(
    val username: String,       // identificatore univoco, minuscolo
    val displayName: String,
    val avatarEmoji: String,
    val avatarColorArgb: Long,
    val createdAtMs: Long,
    val bio: String = "",
    val avatarPhotoPath: String? = null,
    val avatarFile: String = "",
    val bannerFile: String = "",
    val frame: String = "none",
    val badge: String = "auto"
) {
    fun isOg(): Boolean = createdAtMs < OG_CUTOFF_MS
}

object UserProfiles {
    private const val PREFS_NAME = "cameraxp_profiles_secure"
    private const val KEY_PROFILES = "profiles_json"      // array di profili + hash/sale (mai la password)
    private const val KEY_ACTIVE = "active_username"
    private const val KEY_EMULATOR_SEEDED = "emulator_account_seeded"
    private const val KEY_EMULATOR_PEDRO_MIGRATED = "emulator_pedro_tester_v1"
    private const val KEY_EMULATOR_FRAME_SEEDED = "emulator_frame_seeded_v1"
    private const val AVATAR_DIR = "profile_avatars"
    private const val AVATAR_MAX_PX = 512
    private const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256

    @Volatile private var cached: SharedPreferences? = null

    private val _revision = MutableStateFlow(0)
    internal val revision: StateFlow<Int> = _revision.asStateFlow()

    /** Preferenze cifrate (Jetpack Security). Se la cifratura non è disponibile, ripiega su storage normale:
     *  il profilo resta solo locale e funziona comunque, ma senza la cifratura aggiuntiva del file. */
    @Suppress("DEPRECATION")
    private fun prefs(context: Context): SharedPreferences {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val p = try {
                val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
                EncryptedSharedPreferences.create(
                    PREFS_NAME,
                    masterKeyAlias,
                    context.applicationContext,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
            } catch (t: Throwable) {
                android.util.Log.e("UserProfiles", "EncryptedSharedPreferences non disponibile, uso storage normale", t)
                context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            }
            cached = p
            return p
        }
    }

    // ── Hashing password ────────────────────────────────────────────────────
    private fun randomSalt(): ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }

    private fun pbkdf2(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            password.fill('\u0000')
        }
    }

    private fun verifyPassword(obj: JSONObject, password: String): Boolean {
        val salt = obj.optString("salt", "").fromHex() ?: return false
        val expected = obj.optString("hash", "").fromHex() ?: return false
        if (salt.isEmpty() || expected.isEmpty()) return false
        val actual = pbkdf2(password.toCharArray(), salt)
        return MessageDigest.isEqual(actual, expected)
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
    private fun String.fromHex(): ByteArray? {
        if (length % 2 != 0) return null
        return runCatching {
            ByteArray(length / 2) { i ->
                ((this[i * 2].digitToInt(16) shl 4) + this[i * 2 + 1].digitToInt(16)).toByte()
            }
        }.getOrNull()
    }

    // ── Gestione foto avatar locale ──────────────────────────────────────────

    private fun avatarDirectory(context: Context): File =
        File(context.applicationContext.filesDir, AVATAR_DIR).apply { mkdirs() }

    private fun deleteAvatarFile(context: Context, path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val dir = avatarDirectory(context).canonicalFile
            val f = File(path).canonicalFile
            if (f.parentFile == dir && f.exists()) f.delete()
        }
    }

    fun decodeAvatarPreviewFromUri(context: Context, uri: Uri, maxSidePx: Int = AVATAR_MAX_PX): Bitmap? {
        return try {
            val resolver = context.applicationContext.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            val targetDecode = maxSidePx * 2
            while (bounds.outWidth / sampleSize > targetDecode || bounds.outHeight / sampleSize > targetDecode) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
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

            val cropped = centerCropAndScaleSquare(oriented, maxSidePx)
            if (cropped !== oriented) oriented.recycle()
            cropped
        } catch (t: Throwable) {
            android.util.Log.w("UserProfiles", "Impossibile decodificare foto profilo: ${t.message}")
            null
        }
    }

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

    private fun centerCropAndScaleSquare(src: Bitmap, maxSidePx: Int): Bitmap {
        val side = min(src.width, src.height)
        val x = (src.width - side) / 2
        val y = (src.height - side) / 2
        val square = if (x != 0 || y != 0 || src.width != src.height) {
            Bitmap.createBitmap(src, x, y, side, side)
        } else {
            src
        }
        if (side <= maxSidePx) return square
        val scaled = Bitmap.createScaledBitmap(square, maxSidePx, maxSidePx, true)
        if (square !== src && scaled !== square) square.recycle()
        return scaled
    }

    private fun saveAvatarBitmap(context: Context, username: String, bitmap: Bitmap): String? {
        return try {
            val safeName = username.replace(Regex("[^a-z0-9._-]"), "_")
            val file = File(avatarDirectory(context), "${safeName}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            file.absolutePath
        } catch (t: Throwable) {
            android.util.Log.e("UserProfiles", "Salvataggio avatar fallito", t)
            null
        }
    }

    private fun saveAvatarFromUri(context: Context, username: String, uri: Uri): String? {
        val bmp = decodeAvatarPreviewFromUri(context, uri, AVATAR_MAX_PX) ?: return null
        return try {
            saveAvatarBitmap(context, username, bmp)
        } finally {
            bmp.recycle()
        }
    }

    fun getAvatarFile(context: Context, username: String): File? {
        val uname = username.trim().lowercase()
        val arr = readAll(context)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.getString("username") == uname) {
                val p = obj.optString("avatarPhotoPath", "")
                if (p.isBlank()) return null
                val f = File(p)
                return f.takeIf { it.exists() && it.isFile }
            }
        }
        return null
    }

    // ── Lettura / scrittura JSON ─────────────────────────────────────────────
    private fun readAll(context: Context): JSONArray {
        val raw = prefs(context).getString(KEY_PROFILES, null) ?: return JSONArray()
        return try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
    }

    private fun writeAll(context: Context, arr: JSONArray) {
        prefs(context).edit().putString(KEY_PROFILES, arr.toString()).apply()
    }

    private fun JSONObject.toProfile() = UserProfile(
        username = getString("username"),
        displayName = optString("displayName", getString("username")),
        avatarEmoji = optString("avatarEmoji", ""),
        avatarColorArgb = optLong("avatarColorArgb", 0xFF42A5F5),
        createdAtMs = optLong("createdAtMs", System.currentTimeMillis()),
        bio = optString("bio", ""),
        avatarPhotoPath = optString("avatarPhotoPath", "").takeIf { it.isNotBlank() },
        avatarFile = optString("avatarFile", ""),
        bannerFile = optString("bannerFile", ""),
        frame = optString("frame", "none"),
        badge = optString("badge", "auto")
    )

    // ── API pubblica ─────────────────────────────────────────────────────────

    fun listProfiles(context: Context): List<UserProfile> {
        val arr = readAll(context)
        return (0 until arr.length()).map { arr.getJSONObject(it).toProfile() }
    }

    fun getActiveUsername(context: Context): String? =
        prefs(context).getString(KEY_ACTIVE, null)

    fun getActiveProfile(context: Context): UserProfile? {
        val u = getActiveUsername(context) ?: return null
        return listProfiles(context).firstOrNull { it.username == u }
    }

    sealed class AuthResult {
        data class Success(val profile: UserProfile) : AuthResult()
        data class Error(val messageKey: String) : AuthResult()   // "exists" | "not_found" | "wrong_password" | "invalid"
    }

    /** Crea un nuovo profilo locale e lo rende subito attivo. */
    fun signUp(
        context: Context,
        username: String,
        password: String,
        displayName: String,
        avatarEmoji: String = "",
        avatarColorArgb: Long = 0xFF42A5F5,
        avatarPhotoUri: Uri? = null
    ): AuthResult {
        val uname = username.trim().lowercase()
        if (uname.length < 3 || password.length < 4) return AuthResult.Error("invalid")
        val normalizedDisplayName = displayName.ifBlank { uname }.trim().lowercase().replace(Regex("\\s+"), " ")
        val arr = readAll(context)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.getString("username") == uname) return AuthResult.Error("exists")
            val existingDisplay = obj.optString("displayName", "").trim().lowercase().replace(Regex("\\s+"), " ")
            if (existingDisplay.isNotBlank() && existingDisplay == normalizedDisplayName) {
                return AuthResult.Error("display_name_taken")
            }
        }
        val salt = randomSalt()
        val hash = pbkdf2(password.toCharArray(), salt)
        val savedAssetName = avatarPhotoUri?.let { ProfileAssetStore.saveImage(context, it, uname, "avatar") }
        val obj = JSONObject().apply {
            put("username", uname)
            put("displayName", displayName.ifBlank { uname })
            put("avatarEmoji", avatarEmoji)
            put("avatarColorArgb", avatarColorArgb)
            put("createdAtMs", System.currentTimeMillis())
            put("salt", salt.toHex())
            put("hash", hash.toHex())
            if (!savedAssetName.isNullOrBlank()) put("avatarFile", savedAssetName)
        }
        arr.put(obj)
        writeAll(context, arr)
        prefs(context).edit().putString(KEY_ACTIVE, uname).apply()
        _revision.update { it + 1 }
        return AuthResult.Success(obj.toProfile())
    }

    /** Aggiorna avatarFile, bannerFile, frame e/o badge (targhetta) del profilo (null = invariato, "" = rimuovi). */
    fun updateAppearance(
        context: Context,
        username: String,
        avatarFile: String? = null,
        bannerFile: String? = null,
        frame: String? = null,
        badge: String? = null
    ): UserProfile? {
        val uname = username.trim().lowercase()
        val arr = readAll(context)
        var updated: UserProfile? = null
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.getString("username") != uname) continue
            avatarFile?.let { name ->
                val oldLegacy = obj.optString("avatarPhotoPath", "").takeIf { it.isNotBlank() }
                if (oldLegacy != null) {
                    obj.remove("avatarPhotoPath")
                    deleteAvatarFile(context, oldLegacy)
                }
                if (name.isEmpty()) obj.remove("avatarFile") else obj.put("avatarFile", name)
            }
            bannerFile?.let { name ->
                if (name.isEmpty()) obj.remove("bannerFile") else obj.put("bannerFile", name)
            }
            frame?.let { f ->
                val resolved = ProfileFrame.fromKey(f)
                if (CameraPreferences.isFrameUnlocked(context, resolved)) {
                    obj.put("frame", resolved.key)
                }
            }
            badge?.let { b ->
                val currentProfile = obj.toProfile()
                val allowed = ProfileBadge.ownedFor(context, currentProfile)
                val target = ProfileBadge.fromKey(b)
                if (target in allowed) {
                    obj.put("badge", target.key)
                }
            }
            updated = obj.toProfile()
            break
        }
        if (updated != null) {
            writeAll(context, arr)
            _revision.update { it + 1 }
        }
        return updated
    }

    /** Aggiorna o rimuove la foto profilo scelta dalla galleria del dispositivo. */
    fun updateAvatarPhoto(context: Context, username: String, photoUri: Uri?): UserProfile? {
        val uname = username.trim().lowercase()
        val arr = readAll(context)
        var updated: UserProfile? = null
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.getString("username") != uname) continue
            val oldPath = obj.optString("avatarPhotoPath", "").takeIf { it.isNotBlank() }
            if (photoUri == null) {
                obj.remove("avatarPhotoPath")
                deleteAvatarFile(context, oldPath)
            } else {
                val newPath = saveAvatarFromUri(context, uname, photoUri) ?: return null
                obj.put("avatarPhotoPath", newPath)
                if (oldPath != newPath) deleteAvatarFile(context, oldPath)
            }
            updated = obj.toProfile()
            break
        }
        if (updated != null) {
            writeAll(context, arr)
            _revision.update { it + 1 }
        }
        return updated
    }

    /** Imposta l'avatar dai byte raw estratti da un backup .cxpb. */
    fun setAvatarFromBytes(context: Context, username: String, bytes: ByteArray): Boolean {
        val uname = username.trim().lowercase()
        val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return false
        val orientation = runCatching {
            ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
        val oriented = applyExifOrientation(raw, orientation)
        if (oriented !== raw) raw.recycle()
        val cropped = centerCropAndScaleSquare(oriented, AVATAR_MAX_PX)
        if (cropped !== oriented) oriented.recycle()
        val savedPath = try {
            saveAvatarBitmap(context, uname, cropped)
        } finally {
            cropped.recycle()
        } ?: return false

        val arr = readAll(context)
        var found = false
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.getString("username") == uname) {
                val oldPath = obj.optString("avatarPhotoPath", "").takeIf { it.isNotBlank() }
                obj.put("avatarPhotoPath", savedPath)
                if (oldPath != savedPath) deleteAvatarFile(context, oldPath)
                found = true
                break
            }
        }
        if (!found) {
            deleteAvatarFile(context, savedPath)
            return false
        }
        writeAll(context, arr)
        _revision.update { it + 1 }
        return true
    }

    /** Verifica le credenziali e rende il profilo attivo. */
    fun signIn(context: Context, username: String, password: String): AuthResult {
        val uname = username.trim().lowercase()
        val arr = readAll(context)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.getString("username") != uname) continue
            return if (verifyPassword(obj, password)) {
                prefs(context).edit().putString(KEY_ACTIVE, uname).apply()
                _revision.update { it + 1 }
                AuthResult.Success(obj.toProfile())
            } else AuthResult.Error("wrong_password")
        }
        return AuthResult.Error("not_found")
    }

    /** Disconnette senza cancellare il profilo: si potrà rientrare con la password. */
    fun signOut(context: Context) {
        prefs(context).edit().remove(KEY_ACTIVE).apply()
        _revision.update { it + 1 }
    }

    /** Cancella definitivamente il profilo (serve la password per confermare). */
    fun deleteProfile(context: Context, username: String, password: String): Boolean {
        val uname = username.trim().lowercase()
        val arr = readAll(context)
        var verified = false
        var oldAvatarPath: String? = null
        val kept = JSONArray()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.getString("username") == uname) {
                if (!verifyPassword(obj, password)) return false
                oldAvatarPath = obj.optString("avatarPhotoPath", "").takeIf { it.isNotBlank() }
                verified = true
            } else {
                kept.put(obj)
            }
        }
        if (!verified) return false
        deleteAvatarFile(context, oldAvatarPath)
        ProfileAssetStore.assetsFor(context, uname).forEach { runCatching { it.delete() } }
        writeAll(context, kept)
        if (getActiveUsername(context) == uname) {
            signOut(context)
        } else {
            _revision.update { it + 1 }
        }
        return true
    }

    /** Aggiorna i dati visibili del profilo (nome, bio, avatar). */
    fun updateProfile(
        context: Context,
        username: String,
        displayName: String,
        bio: String,
        avatarEmoji: String,
        avatarColorArgb: Long
    ) {
        val uname = username.trim().lowercase()
        val arr = readAll(context)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.getString("username") == uname) {
                obj.put("displayName", displayName.ifBlank { uname })
                obj.put("bio", bio.take(140))
                obj.put("avatarEmoji", avatarEmoji)
                obj.put("avatarColorArgb", avatarColorArgb)
            }
        }
        writeAll(context, arr)
        _revision.update { it + 1 }
    }

    fun updateDisplayName(context: Context, username: String, newName: String) {
        val uname = username.trim().lowercase()
        val arr = readAll(context)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.getString("username") == uname) obj.put("displayName", newName.ifBlank { uname })
        }
        writeAll(context, arr)
        _revision.update { it + 1 }
    }

    fun newSalt(): ByteArray = randomSalt()

    fun deriveBackupKey(password: String, salt: ByteArray): ByteArray =
        pbkdf2(password.toCharArray(), salt)

    fun verifyPassword(context: Context, username: String, password: String): Boolean {
        val uname = username.trim().lowercase()
        val arr = readAll(context)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.getString("username") == uname) {
                return verifyPassword(obj, password)
            }
        }
        return false
    }

    fun exportRecord(context: Context, username: String): JSONObject? {
        val uname = username.trim().lowercase()
        val arr = readAll(context)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.getString("username") == uname) {
                return JSONObject(obj.toString()).apply { remove("avatarPhotoPath") }
            }
        }
        return null
    }

    /** Importa un profilo dal backup solo se lo username non esiste già e i campi obbligatori sono validi. */
    fun importRecord(context: Context, record: JSONObject): Boolean {
        val uname = record.optString("username", "").trim().lowercase()
        val saltHex = record.optString("salt", "")
        val hashHex = record.optString("hash", "")
        val salt = saltHex.fromHex()
        val hash = hashHex.fromHex()
        if (uname.length < 3 || salt == null || salt.isEmpty() || hash == null || hash.isEmpty()) {
            return false
        }
        val arr = readAll(context)
        for (i in 0 until arr.length()) {
            if (arr.getJSONObject(i).getString("username") == uname) return false
        }
        val safeAvatarFile = record.optString("avatarFile", "")
            .takeIf { it.isNotBlank() && !it.contains('/') && !it.contains('\\') && !it.contains("..") && !it.contains('\u0000') }
        val safeBannerFile = record.optString("bannerFile", "")
            .takeIf { it.isNotBlank() && !it.contains('/') && !it.contains('\\') && !it.contains("..") && !it.contains('\u0000') }
        val safeFrame = ProfileFrame.fromKey(record.optString("frame", "none")).key
        val safeBadge = record.optString("badge", "auto").takeIf {
            it == "auto" || ProfileBadge.entries.any { b -> b.key == it }
        } ?: "auto"
        val sanitized = JSONObject().apply {
            put("username", uname)
            put("displayName", record.optString("displayName", uname).ifBlank { uname })
            put("avatarEmoji", record.optString("avatarEmoji", ""))
            put("avatarColorArgb", record.optLong("avatarColorArgb", 0xFF42A5F5))
            put("createdAtMs", record.optLong("createdAtMs", System.currentTimeMillis()))
            put("bio", record.optString("bio", "").take(140))
            if (safeAvatarFile != null) put("avatarFile", safeAvatarFile)
            if (safeBannerFile != null) put("bannerFile", safeBannerFile)
            put("frame", safeFrame)
            put("badge", safeBadge)
            put("salt", saltHex)
            put("hash", hashHex)
        }
        arr.put(sanitized)
        writeAll(context, arr)
        _revision.update { it + 1 }
        return true
    }

    fun setActive(context: Context, username: String) {
        val uname = username.trim().lowercase()
        if (listProfiles(context).none { it.username == uname }) return
        prefs(context).edit().putString(KEY_ACTIVE, uname).apply()
        _revision.update { it + 1 }
    }

    fun isRunningInEmulator(): Boolean {
        val fp = Build.FINGERPRINT
        val model = Build.MODEL
        val product = Build.PRODUCT
        val hardware = Build.HARDWARE
        val board = Build.BOARD
        val manufacturer = Build.MANUFACTURER
        val brand = Build.BRAND
        val device = Build.DEVICE
        return fp.startsWith("generic") ||
            fp.startsWith("unknown") ||
            fp.contains("vsoc", ignoreCase = true) ||
            fp.contains("emulator", ignoreCase = true) ||
            model.contains("google_sdk") ||
            model.contains("Emulator") ||
            model.contains("Android SDK built for") ||
            model.contains("Cuttlefish", ignoreCase = true) ||
            manufacturer.contains("Genymotion", ignoreCase = true) ||
            (brand.startsWith("generic") && device.startsWith("generic")) ||
            device.contains("vsoc", ignoreCase = true) ||
            product == "google_sdk" ||
            product == "sdk" ||
            product.startsWith("sdk_") ||
            product.startsWith("emulator") ||
            product.contains("cf_", ignoreCase = true) ||
            hardware.contains("goldfish", ignoreCase = true) ||
            hardware.contains("ranchu", ignoreCase = true) ||
            hardware.contains("cutf", ignoreCase = true) ||
            board.contains("goldfish", ignoreCase = true) ||
            board.contains("cutf", ignoreCase = true)
    }

    private fun ensureAuraTesterBanner(context: Context, username: String): String? {
        return try {
            val fileName = ProfileAssetStore.fileName(username, "banner")
            val outFile = File(ProfileAssetStore.dir(context), fileName)
            val width = 1200
            val height = 400
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bmp)
            canvas.drawColor(android.graphics.Color.BLACK)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = 96f
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
                textAlign = android.graphics.Paint.Align.CENTER
                letterSpacing = 0.14f
            }
            val fm = paint.fontMetrics
            val textY = (height / 2f) - ((fm.ascent + fm.descent) / 2f) - 24f
            canvas.drawText("AURA TESTER", width / 2f, textY, paint)
            FileOutputStream(outFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            bmp.recycle()
            fileName
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Solo nell'emulatore (mai su telefono fisico), crea una sola volta l'account
     * preconfigurato pedro.test / @pedro.tester (o migra il vecchio studio_user).
     */
    fun ensureEmulatorAccount(context: Context): UserProfile? {
        if (!isRunningInEmulator()) return null
        val p = prefs(context)
        if (p.getBoolean(KEY_EMULATOR_SEEDED, false) && p.getBoolean(KEY_EMULATOR_PEDRO_MIGRATED, false)) {
            val pedro = listProfiles(context).firstOrNull { it.username == "pedro.tester" }
            if (pedro != null && !CameraPreferences.isMoonCatFrameUnlocked(context) && pedro.frame == ProfileFrame.MOON_CAT.key) {
                updateAppearance(context, pedro.username, frame = ProfileFrame.NONE.key)
            }
            return getActiveProfile(context)
        }
        synchronized(this) {
            val bannerName = ensureAuraTesterBanner(context, "pedro.tester").orEmpty()
            val arr = readAll(context)
            var migrated = false
            var hasPedro = false
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val u = obj.optString("username", "")
                if (u == "studio_user") {
                    obj.put("username", "pedro.tester")
                    obj.put("displayName", "pedro.test")
                    obj.put("avatarEmoji", "📷")
                    obj.put("avatarColorArgb", 0xFF000000L)
                    obj.put("bio", "Emulator test account")
                    obj.remove("avatarPhotoPath")
                    obj.remove("avatarFile")
                    if (bannerName.isNotBlank()) obj.put("bannerFile", bannerName)
                    if (!CameraPreferences.isMoonCatFrameUnlocked(context) && obj.optString("frame") == ProfileFrame.MOON_CAT.key) {
                        obj.put("frame", ProfileFrame.NONE.key)
                    }
                    migrated = true
                    hasPedro = true
                } else if (u == "pedro.tester") {
                    obj.put("displayName", "pedro.test")
                    obj.put("avatarEmoji", "📷")
                    obj.put("avatarColorArgb", 0xFF000000L)
                    obj.remove("avatarPhotoPath")
                    obj.remove("avatarFile")
                    if (bannerName.isNotBlank()) obj.put("bannerFile", bannerName)
                    migrated = true
                    hasPedro = true
                }
            }
            if (migrated) {
                writeAll(context, arr)
                if (getActiveUsername(context) == "studio_user") {
                    p.edit().putString(KEY_ACTIVE, "pedro.tester").apply()
                }
                p.edit()
                    .putBoolean(KEY_EMULATOR_SEEDED, true)
                    .putBoolean(KEY_EMULATOR_PEDRO_MIGRATED, true)
                    .apply()
                _revision.update { it + 1 }
                return getActiveProfile(context)
            }
            if (hasPedro || arr.length() > 0) {
                p.edit()
                    .putBoolean(KEY_EMULATOR_SEEDED, true)
                    .putBoolean(KEY_EMULATOR_PEDRO_MIGRATED, true)
                    .apply()
                return getActiveProfile(context)
            }
            val res = signUp(
                context = context,
                username = "pedro.tester",
                password = "1234",
                displayName = "pedro.test",
                avatarEmoji = "📷",
                avatarColorArgb = 0xFF000000L,
                avatarPhotoUri = null
            )
            p.edit()
                .putBoolean(KEY_EMULATOR_SEEDED, true)
                .putBoolean(KEY_EMULATOR_PEDRO_MIGRATED, true)
                .apply()
            if (res is AuthResult.Success) {
                updateProfile(
                    context = context,
                    username = res.profile.username,
                    displayName = "pedro.test",
                    bio = "Emulator test account",
                    avatarEmoji = "📷",
                    avatarColorArgb = 0xFF000000L
                )
                if (bannerName.isNotBlank()) {
                    updateAppearance(context, res.profile.username, bannerFile = bannerName)
                }
                return getActiveProfile(context)
            }
            return null
        }
    }
}
