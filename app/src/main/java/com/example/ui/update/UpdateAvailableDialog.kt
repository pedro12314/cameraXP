package com.example.ui.update

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.update.GitHubReleaseInfo
import com.example.update.GitHubUpdateManager
import kotlinx.coroutines.launch
import java.io.File

/**
 * Dialog mostrato all'apertura dell'app quando c'è una versione nuova.
 * "Installa" scarica l'APK (con percentuale) e poi apre l'installer di Android.
 */
@Composable
fun UpdateAvailableDialog(release: GitHubReleaseInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var progress by remember { mutableStateOf<Float?>(null) }
    var apk by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (progress == null) onDismiss() },
        title = { Text("Aggiornamento disponibile") },
        text = {
            Column {
                Text("È uscita la versione ${release.versionTag}. Vuoi installarla ora?", fontSize = 15.sp)
                if (release.releaseNotes.isNotBlank()) {
                    Text(
                        release.releaseNotes.take(400),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
                progress?.let {
                    Text(
                        "Download ${(it * 100).toInt()}%",
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
                error?.let {
                    Text(it, color = Color(0xFFFF6B6B), fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = progress == null,
                onClick = {
                    val ready = apk
                    if (ready != null) {
                        installOrAsk(context, ready) { error = it }
                    } else {
                        val url = release.apkDownloadUrl
                        if (url == null) {
                            GitHubUpdateManager.openReleasesPage(context, release.htmlUrl)
                            return@TextButton
                        }
                        error = null
                        progress = 0f
                        scope.launch {
                            val result = GitHubUpdateManager.downloadApk(context, url, release.versionTag) {
                                progress = it
                            }
                            progress = null
                            result.fold(
                                onSuccess = { file ->
                                    apk = file
                                    installOrAsk(context, file) { error = it }
                                },
                                onFailure = { error = "Download fallito: ${it.message}" }
                            )
                        }
                    }
                }
            ) {
                Text(if (apk == null) "Installa" else "Installa ora")
            }
        },
        dismissButton = {
            TextButton(enabled = progress == null, onClick = onDismiss) { Text("Più tardi") }
        }
    )
}

private fun installOrAsk(context: Context, file: File, onError: (String) -> Unit) {
    val started = GitHubUpdateManager.installApk(context, file)
    if (!started) {
        onError("Consenti l'installazione da questa app nelle impostazioni, poi tocca di nuovo Installa.")
    }
}
