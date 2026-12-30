package com.example.ui.camera

// =============================================================================
//  BACKUP DEL PROFILO
//  Un file .cxpb cifrato (AES-256-GCM, chiave derivata dalla password del profilo)
//  contiene: profilo (con hash, mai la password), impostazioni dell'app e tutte le
//  foto/video salvati in Pictures/CAMERA_XP e Movies/CAMERA_XP.
//  Il file vive fuori dall'app (scelto dall'utente): sopravvive a disinstallazioni,
//  reinstallazioni e cambi di firma.
//  Foto e video: richiedono Android 10 (API 29) o superiore, dove MediaStore usa RELATIVE_PATH.
// =============================================================================

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.annotation.RequiresApi
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.CipherOutputStream
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object ProfileBackup {
    private const val TAG = "ProfileBackup"
    private val MAGIC = "CXPB".toByteArray(Charsets.US_ASCII)
    private const val FORMAT_VERSION: Byte = 1
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val TAG_BITS = 128
    private const val MAX_JSON_ENTRY_BYTES = 1 * 1024 * 1024
    private const val BUFFER_SIZE = 16 * 1024
    private const val PREFS_NAME = "cameraxp_preferences"
    private val MEDIA_FOLDERS = listOf("Pictures/CAMERA_XP/", "Movies/CAMERA_XP/")

    sealed class Result {
        data class Ok(val mediaCount: Int, val settingsCount: Int) : Result()
        data class Error(val key: String) : Result()   // "wrong_password" | "not_a_backup" | "io" | "no_media_api" | "bad_password"
    }

    /** Crea il backup cifrato nello stream [out] (preso da SAF, es. CreateDocument). */
    fun createBackup(context: Context, out: OutputStream, username: String, password: String): Result {
        if (!UserProfiles.verifyPassword(context, username, password)) return Result.Error("wrong_password")
        val record = UserProfiles.exportRecord(context, username) ?: return Result.Error("wrong_password")
        val key = UserProfiles.newSalt().let { salt ->
            salt to UserProfiles.deriveBackupKey(password, salt)
        }
        val salt = key.first
        val rawKey = key.second
        return try {
            val iv = ByteArray(IV_LEN).also { SecureRandom().nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.ENCRYPT_MODE, SecretKeySpec(rawKey, "AES"), GCMParameterSpec(TAG_BITS, iv))
            }

            // intestazione in chiaro: magic, versione, sale, IV
            out.write(MAGIC)
            out.write(byteArrayOf(FORMAT_VERSION))
            out.write(salt)
            out.write(iv)

            var mediaCount = 0
            var settingsCount = 0
            CipherOutputStream(out, cipher).use { enc ->
                ZipOutputStream(enc).use { zip ->
                    zip.putNextEntry(ZipEntry("manifest.json"))
                    zip.write(
                        JSONObject()
                            .put("app", "cameraXP")
                            .put("format", FORMAT_VERSION.toInt())
                            .put("username", username.trim().lowercase())
                            .put("createdAtMs", System.currentTimeMillis())
                            .toString()
                            .toByteArray(Charsets.UTF_8)
                    )
                    zip.closeEntry()

                    zip.putNextEntry(ZipEntry("profile.json"))
                    zip.write(record.toString().toByteArray(Charsets.UTF_8))
                    zip.closeEntry()

                    UserProfiles.getAvatarFile(context, username)?.let { avatarFile ->
                        runCatching {
                            zip.putNextEntry(ZipEntry("avatar.jpg"))
                            FileInputStream(avatarFile).use { it.copyTo(zip) }
                            zip.closeEntry()
                        }
                    }

                    ProfileAssetStore.assetsFor(context, username).forEach { assetFile ->
                        var entryOpened = false
                        runCatching {
                            zip.putNextEntry(ZipEntry("assets/${assetFile.name}"))
                            entryOpened = true
                            FileInputStream(assetFile).use { it.copyTo(zip) }
                            zip.closeEntry()
                            entryOpened = false
                        }.onFailure {
                            if (entryOpened) runCatching { zip.closeEntry() }
                        }
                    }

                    zip.putNextEntry(ZipEntry("settings.json"))
                    val settings = exportSettings(context)
                    settingsCount = settings.length()
                    zip.write(settings.toString().toByteArray(Charsets.UTF_8))
                    zip.closeEntry()

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        mediaCount = writeMedia(context, zip)
                    }
                }
            }
            out.flush()
            Result.Ok(mediaCount, settingsCount)
        } catch (t: Throwable) {
            Log.e(TAG, "Backup fallito", t)
            Result.Error("io")
        } finally {
            rawKey.fill(0)
            try { out.close() } catch (_: IOException) {}
        }
    }

    /**
     * Ripristina un backup cifrato. Verifica prima per intero il tag di autenticazione AES-GCM
     * su un file temporaneo privato nella cache prima di importare profilo, impostazioni e media.
     */
    fun restoreBackup(context: Context, input: InputStream, password: String): Result {
        var rawKey: ByteArray? = null
        val tempZip = File.createTempFile("cxpb_restore_", ".zip", context.applicationContext.cacheDir)
        return try {
            val din = DataInputStream(input)
            val magic = ByteArray(MAGIC.size).also { din.readFully(it) }
            if (!magic.contentEquals(MAGIC)) return Result.Error("not_a_backup")
            val version = din.readByte()
            if (version != FORMAT_VERSION) return Result.Error("not_a_backup")
            val salt = ByteArray(SALT_LEN).also { din.readFully(it) }
            val iv = ByteArray(IV_LEN).also { din.readFully(it) }
            rawKey = UserProfiles.deriveBackupKey(password, salt)

            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, SecretKeySpec(rawKey, "AES"), GCMParameterSpec(TAG_BITS, iv))
            }

            // Decifra e verifica integralmente il tag GCM prima di applicare modifiche locali
            FileOutputStream(tempZip).use { tempOut ->
                val buf = ByteArray(BUFFER_SIZE)
                while (true) {
                    val read = din.read(buf)
                    if (read == -1) break
                    val plain = cipher.update(buf, 0, read)
                    if (plain != null && plain.isNotEmpty()) tempOut.write(plain)
                }
                val finalBlock = cipher.doFinal()
                if (finalBlock != null && finalBlock.isNotEmpty()) tempOut.write(finalBlock)
            }

            var mediaCount = 0
            var settingsCount = 0
            var username: String? = null
            var restoredAvatarBytes: ByteArray? = null
            ZipInputStream(FileInputStream(tempZip)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        when {
                            entry.name == "manifest.json" -> {
                                val raw = readBoundedUtf8(zip) ?: return Result.Error("not_a_backup")
                                username = JSONObject(raw).optString("username", "").trim().lowercase().takeIf { it.isNotEmpty() }
                            }
                            entry.name == "profile.json" -> {
                                val raw = readBoundedUtf8(zip) ?: return Result.Error("not_a_backup")
                                val rec = JSONObject(raw)
                                UserProfiles.importRecord(context, rec) // no-op se il profilo esiste già
                            }
                            entry.name == "avatar.jpg" -> {
                                restoredAvatarBytes = readBoundedBytes(zip, 4 * 1024 * 1024)
                            }
                            entry.name.startsWith("assets/") -> {
                                val assetName = entry.name.removePrefix("assets/")
                                ProfileAssetStore.writeRaw(context, assetName, zip)
                            }
                            entry.name == "settings.json" -> {
                                val raw = readBoundedUtf8(zip) ?: return Result.Error("not_a_backup")
                                settingsCount = importSettings(context, JSONObject(raw))
                            }
                            entry.name.startsWith("media/") && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                                if (restoreMediaEntry(context, entry.name.removePrefix("media/"), zip)) mediaCount++
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            username?.let { u ->
                restoredAvatarBytes?.let { bytes -> UserProfiles.setAvatarFromBytes(context, u, bytes) }
                UserProfiles.setActive(context, u)
            }
            Result.Ok(mediaCount, settingsCount)
        } catch (e: EOFException) {
            Log.e(TAG, "Intestazione backup incompleta", e)
            Result.Error("not_a_backup")
        } catch (e: AEADBadTagException) {
            Log.e(TAG, "Tag GCM non valido (password errata o file alterato)")
            Result.Error("bad_password")
        } catch (e: IOException) {
            Log.e(TAG, "Ripristino fallito", e)
            if (e.cause is AEADBadTagException) Result.Error("bad_password") else Result.Error("io")
        } catch (t: Throwable) {
            Log.e(TAG, "Ripristino fallito", t)
            Result.Error("io")
        } finally {
            rawKey?.fill(0)
            tempZip.delete()
            try { input.close() } catch (_: IOException) {}
        }
    }

    private fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read == -1) break
            total += read
            if (total > maxBytes) return null
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    private fun readBoundedUtf8(input: InputStream, maxBytes: Int = MAX_JSON_ENTRY_BYTES): String? =
        readBoundedBytes(input, maxBytes)?.toString(Charsets.UTF_8)

    // ── Impostazioni ─────────────────────────────────────────────────────────

    private fun exportSettings(context: Context): JSONObject {
        val all = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).all
        val out = JSONObject()
        for ((k, v) in all) {
            val typed = JSONObject()
            when (v) {
                is Boolean -> typed.put("t", "b").put("v", v)
                is Int -> typed.put("t", "i").put("v", v)
                is Long -> typed.put("t", "l").put("v", v)
                is Float -> typed.put("t", "f").put("v", v.toDouble())
                is String -> typed.put("t", "s").put("v", v)
                is Set<*> -> typed.put("t", "ss").put("v", JSONArray(v.map { it.toString() }))
                else -> continue
            }
            out.put(k, typed)
        }
        return out
    }

    private fun importSettings(context: Context, json: JSONObject): Int {
        val editor = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        var n = 0
        val keys = json.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val t = json.optJSONObject(k) ?: continue
            when (t.optString("t")) {
                "b" -> editor.putBoolean(k, t.getBoolean("v"))
                "i" -> editor.putInt(k, t.getInt("v"))
                "l" -> editor.putLong(k, t.getLong("v"))
                "f" -> editor.putFloat(k, t.getDouble("v").toFloat())
                "s" -> editor.putString(k, t.getString("v"))
                "ss" -> {
                    val arr = t.getJSONArray("v")
                    editor.putStringSet(k, (0 until arr.length()).map { arr.getString(it) }.toSet())
                }
                else -> continue
            }
            n++
        }
        editor.apply()
        return n
    }

    // ── Foto e video (Android 10+) ───────────────────────────────────────────

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun writeMedia(context: Context, zip: ZipOutputStream): Int {
        var count = 0
        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH
        )
        for (folder in MEDIA_FOLDERS) {
            context.contentResolver.query(
                collection, projection,
                "${MediaStore.MediaColumns.RELATIVE_PATH} = ?", arrayOf(folder), null
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val pathCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
                while (c.moveToNext()) {
                    val displayName = c.getString(nameCol)?.takeIf { isSafeFileName(it) } ?: continue
                    val relPath = c.getString(pathCol)?.takeIf { it == folder } ?: continue
                    val uri = Uri.withAppendedPath(collection, c.getLong(idCol).toString())
                    val entryName = "media/$relPath$displayName"
                    var entryOpened = false
                    try {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            zip.putNextEntry(ZipEntry(entryName))
                            entryOpened = true
                            stream.copyTo(zip)
                            zip.closeEntry()
                            entryOpened = false
                            count++
                        }
                    } catch (e: Exception) {
                        if (entryOpened) runCatching { zip.closeEntry() }
                        Log.w(TAG, "Salto $entryName: ${e.message}")
                    }
                }
            }
        }
        return count
    }

    private fun isSafeFileName(name: String): Boolean =
        name.isNotBlank() &&
            !name.contains('/') &&
            !name.contains('\\') &&
            !name.contains("..") &&
            !name.contains('\u0000')

    /** Reinserisce un file nella cartella giusta. Salta i file già presenti (nessun duplicato). */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun restoreMediaEntry(context: Context, relative: String, zip: ZipInputStream): Boolean {
        if (relative.contains("..") || relative.contains('\\')) return false
        val slash = relative.lastIndexOf('/')
        if (slash < 0) return false
        val dir = relative.substring(0, slash + 1)
        val name = relative.substring(slash + 1)
        if (MEDIA_FOLDERS.none { it == dir } || !isSafeFileName(name)) return false

        val ext = name.substringAfterLast('.', "").lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: return false
        val isVideo = mime.startsWith("video/")
        val isImage = mime.startsWith("image/")
        if (!isVideo && !isImage) return false

        val files = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        context.contentResolver.query(
            files, arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
            arrayOf(name, dir), null
        )?.use { if (it.moveToFirst()) return false }

        val collection = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                         else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, dir)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(collection, values) ?: return false
        return try {
            context.contentResolver.openOutputStream(uri)?.use { zip.copyTo(it) } ?: run {
                context.contentResolver.delete(uri, null, null)
                return false
            }
            context.contentResolver.update(
                uri,
                ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                null,
                null
            )
            true
        } catch (e: Exception) {
            Log.w(TAG, "Ripristino di $name fallito: ${e.message}")
            context.contentResolver.delete(uri, null, null)
            false
        }
    }
}
