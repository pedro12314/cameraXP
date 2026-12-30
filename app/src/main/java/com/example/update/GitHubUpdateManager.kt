package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class GitHubReleaseInfo(
    val versionTag: String,
    val releaseName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String?,
    val htmlUrl: String
)

sealed class UpdateUiState {
    data object Idle : UpdateUiState()
    data object Checking : UpdateUiState()
    data class UpToDate(
        val currentVersion: String,
        val releaseNotes: String = ""
    ) : UpdateUiState()

    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateUiState()
    data class Downloading(
        val release: GitHubReleaseInfo,
        val progress: Float
    ) : UpdateUiState()

    data class ReadyToInstall(
        val release: GitHubReleaseInfo,
        val apkFile: File
    ) : UpdateUiState()

    data class Error(val message: String) : UpdateUiState()
}

sealed class UpdateCheckResult {
    data class UpToDate(
        val currentVersion: String,
        val latestRelease: GitHubReleaseInfo?
    ) : UpdateCheckResult()

    data class Available(val release: GitHubReleaseInfo) : UpdateCheckResult()
}

object GitHubUpdateManager {
    const val GITHUB_OWNER = "pedro12314"
    const val GITHUB_REPO = "cameraXP"
    const val REPOSITORY_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO"
    const val RELEASES_PAGE_URL = "$REPOSITORY_URL/releases"
    // Versione letta dal build: si aggiorna da sola quando cambi versionName in build.gradle.kts
    val CURRENT_VERSION: String = com.example.BuildConfig.VERSION_NAME

    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    suspend fun checkForUpdates(
        currentVersion: String = CURRENT_VERSION
    ): Result<UpdateCheckResult> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(LATEST_RELEASE_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "cameraXP-Android/$currentVersion")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    if (response.code == 404) {
                        return@use UpdateCheckResult.UpToDate(
                            currentVersion = currentVersion,
                            latestRelease = null
                        )
                    }
                    error("GitHub HTTP ${response.code}")
                }

                val bodyStr = response.body?.string().orEmpty()
                if (bodyStr.isBlank()) error("Risposta vuota da GitHub")

                val json = JSONObject(bodyStr)
                val tagName = json.optString("tag_name", "").ifBlank {
                    json.optString("name", currentVersion)
                }
                val releaseName = json.optString("name", tagName).ifBlank { tagName }
                val releaseNotes = json.optString("body", "").trim()
                val htmlUrl = json.optString("html_url", RELEASES_PAGE_URL).ifBlank {
                    RELEASES_PAGE_URL
                }

                var apkUrl: String? = null
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name", "")
                        val url = asset.optString("browser_download_url", "")
                        if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                            apkUrl = url
                            break
                        }
                    }
                }

                val info = GitHubReleaseInfo(
                    versionTag = tagName,
                    releaseName = releaseName,
                    releaseNotes = releaseNotes,
                    apkDownloadUrl = apkUrl,
                    htmlUrl = htmlUrl
                )

                if (compareVersions(tagName, currentVersion) > 0) {
                    UpdateCheckResult.Available(info)
                } else {
                    UpdateCheckResult.UpToDate(
                        currentVersion = currentVersion,
                        latestRelease = info
                    )
                }
            }
        }
    }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        versionTag: String,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val source = Uri.parse(downloadUrl)
            require(source.scheme == "https" && source.host == "github.com" &&
                source.path.orEmpty().startsWith("/$GITHUB_OWNER/$GITHUB_REPO/releases/download/")) { "Origine APK non valida" }
            val updatesDir = File(context.cacheDir, "updates").apply {
                if (!exists()) mkdirs()
            }
            val safeTag = versionTag.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val targetFile = File(updatesDir, "cameraXP-$safeTag.apk")
            updatesDir.listFiles()?.forEach { if (it.name.endsWith(".apk")) it.delete() }
            if (targetFile.exists()) targetFile.delete()

            val request = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "cameraXP-Android/$CURRENT_VERSION")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("Download fallito (HTTP ${response.code})")
                }
                val body = response.body ?: error("Nessun contenuto APK ricevuto")
                val totalBytes = body.contentLength()
                var downloaded = 0L
                var lastReportedPercent = -1

                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(8 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val fraction = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                val pct = (fraction * 100).toInt()
                                if (pct != lastReportedPercent) {
                                    lastReportedPercent = pct
                                    withContext(Dispatchers.Main) {
                                        onProgress(fraction)
                                    }
                                }
                            }
                        }
                        output.flush()
                    }
                }
            }
            withContext(Dispatchers.Main) { onProgress(1f) }
            targetFile
        }
    }

    fun installApk(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists()) return false
        if (!isTrustedApk(context, apkFile)) {
            apkFile.delete()
            android.widget.Toast.makeText(context, "Aggiornamento rifiutato: file non valido", android.widget.Toast.LENGTH_LONG).show()
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(permIntent)
            return false
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(installIntent)
        return true
    }

    /** Difesa in piu': stesso pacchetto, stessa firma, versione non piu' vecchia. */
    @Suppress("DEPRECATION")
    private fun isTrustedApk(context: Context, file: File): Boolean = runCatching {
        val pm = context.packageManager
        fun certs(info: android.content.pm.PackageInfo?): Set<String> {
            val sigs = if (Build.VERSION.SDK_INT >= 28) info?.signingInfo?.apkContentsSigners else null
            return (sigs ?: info?.signatures)?.map { it.toCharsString() }?.toSet().orEmpty()
        }
        val flags = android.content.pm.PackageManager.GET_SIGNATURES or
            (if (Build.VERSION.SDK_INT >= 28) android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES else 0)
        val apk = pm.getPackageArchiveInfo(file.absolutePath, flags) ?: return false
        val mine = pm.getPackageInfo(context.packageName, flags)
        if (apk.packageName != context.packageName) return false
        if (androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(apk) <
            androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(mine)) return false
        val a = certs(apk)
        // Alcune versioni Android non leggono la firma dei file: in quel caso la controlla comunque il sistema all'installazione.
        a.isEmpty() || a == certs(mine)
    }.getOrDefault(false)

    fun openReleasesPage(context: Context, url: String = RELEASES_PAGE_URL) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    internal fun compareVersions(remote: String, local: String): Int {
        val rParts = remote.trim().removePrefix("v").removePrefix("V")
            .split(Regex("[^0-9]+")).filter { it.isNotEmpty() }.mapNotNull { it.toIntOrNull() }
        val lParts = local.trim().removePrefix("v").removePrefix("V")
            .split(Regex("[^0-9]+")).filter { it.isNotEmpty() }.mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val rv = rParts.getOrElse(i) { 0 }
            val lv = lParts.getOrElse(i) { 0 }
            if (rv != lv) return rv.compareTo(lv)
        }
        return 0
    }
}
