package com.example.ui.update

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import com.example.ui.motion.perfShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.camera.CameraPreferences
import com.example.ui.camera.NostalgiaStyle
import com.example.ui.motion.bounceClick
import com.example.update.GitHubReleaseInfo
import com.example.update.GitHubUpdateManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

private val UpdateAccent = Color(0xFFFFD54F)

// Vetro opaco: superficie piena (alpha 1), con un leggero riflesso dall'alto
private val UpdateCard = Brush.verticalGradient(
    listOf(Color(0xFF26262D), Color(0xFF17171C), Color(0xFF111115))
)

/**
 * Notifica di aggiornamento: card di vetro opaco (o tema Nostalgia), icona, chip della versione,
 * barra di avanzamento animata e pulsanti a pillola.
 * "Installa" scarica l'APK (con percentuale) e poi apre l'installer di Android.
 */
@Composable
fun UpdateAvailableDialog(
    release: GitHubReleaseInfo,
    onDismiss: () -> Unit,
    visualStyleEffect: String? = null,
    trans: ((String, String, String, String, String, String) -> String)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val t = trans ?: remember(context) { defaultUpdateTrans(CameraPreferences.getLanguage(context)) }
    val activeStyle = visualStyleEffect ?: remember(context) { CameraPreferences.getVisualStyle(context) }
    val isClassic = activeStyle == "classic"
    val accent = if (isClassic) NostalgiaStyle.ClassicYellow else UpdateAccent
    val onAccent = if (isClassic) NostalgiaStyle.PureBlack else Color.Black

    var progress by remember { mutableStateOf<Float?>(null) }
    var apk by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }

    // entrata: la card sale con una molla
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 360f)) }
    val k = enter.value

    // interrompe in modo pulito un eventuale download se il dialog lascia la composizione
    DisposableEffect(release.versionTag) {
        onDispose {
            val active = downloadJob
            if (active != null && active.isActive) {
                active.cancel()
                deletePartialApk(context, release.versionTag)
            }
            downloadJob = null
        }
    }

    // barra di avanzamento animata (non scatta tra un valore e l'altro)
    val barValue by animateFloatAsState(
        targetValue = progress ?: 0f,
        animationSpec = tween(durationMillis = 280),
        label = "updateProgress"
    )

    val downloading = progress != null

    val cancelAndDismiss: () -> Unit = {
        val active = downloadJob
        if (active != null && active.isActive) {
            active.cancel()
            deletePartialApk(context, release.versionTag)
        }
        downloadJob = null
        progress = null
        onDismiss()
    }

    Dialog(
        onDismissRequest = cancelAndDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val shape = if (isClassic) NostalgiaStyle.PanelShape else RoundedCornerShape(28.dp)
        val surfaceModifier = if (isClassic) {
            Modifier
                .clip(shape)
                .background(NostalgiaStyle.CardDark, shape)
                .border(1.dp, NostalgiaStyle.SubtleBorder, shape)
        } else {
            Modifier
                .perfShadow(elevation = 24.dp, shape = shape)
                .clip(shape)
                .background(UpdateCard, shape)
                .border(
                    1.dp,
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.04f))
                    ),
                    shape
                )
        }

        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth(0.9f)
                .testTag("update_available_dialog")
                .graphicsLayer {
                    scaleX = 0.92f + 0.08f * k
                    scaleY = 0.92f + 0.08f * k
                    alpha = k.coerceIn(0f, 1f)
                }
                .then(surfaceModifier)
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // icona
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(
                        if (isClassic) NostalgiaStyle.SurfaceDark else accent.copy(alpha = 0.16f),
                        CircleShape
                    )
                    .border(
                        1.dp,
                        if (isClassic) NostalgiaStyle.SubtleBorder else accent.copy(alpha = 0.55f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(26.dp)
                )
            }

            Text(
                text = t(
                    "Update available",
                    "Aggiornamento disponibile",
                    "Mise à jour disponible",
                    "Update verfügbar",
                    "Actualización disponible",
                    "Доступно обновление"
                ),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.2).sp,
                textAlign = TextAlign.Center
            )

            // chip versione
            val chipShape = if (isClassic) NostalgiaStyle.LensItemShape else RoundedCornerShape(50)
            Box(
                modifier = Modifier
                    .clip(chipShape)
                    .background(accent, chipShape)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = release.versionTag,
                    color = onAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = t(
                    "Do you want to install it now?",
                    "Vuoi installarla ora?",
                    "Voulez-vous l'installer maintenant ?",
                    "Möchtest du es jetzt installieren?",
                    "¿Quieres instalarla ahora?",
                    "Установить сейчас?"
                ),
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )

            // avanzamento download
            progress?.let {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = t("Download", "Download", "Téléchargement", "Download", "Descarga", "Загрузка"),
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp
                        )
                        Text(
                            text = "${(it * 100).toInt()}%",
                            color = accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(
                                if (isClassic) NostalgiaStyle.SurfaceDark else Color.White.copy(alpha = 0.12f),
                                CircleShape
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(barValue.coerceIn(0.02f, 1f))
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(accent, CircleShape)
                        )
                    }
                }
            }

            error?.let {
                Text(
                    text = it,
                    color = Color(0xFFFF6B6B),
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    textAlign = TextAlign.Center
                )
            }

            // pulsanti a pillola
            val buttonShape = if (isClassic) NostalgiaStyle.LensContainerShape else RoundedCornerShape(50)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(buttonShape)
                        .background(
                            if (isClassic) NostalgiaStyle.SurfaceDark else Color.White.copy(alpha = 0.09f),
                            buttonShape
                        )
                        .border(
                            1.dp,
                            if (isClassic) NostalgiaStyle.SubtleBorder else Color.White.copy(alpha = 0.14f),
                            buttonShape
                        )
                        .testTag("update_later_cancel_button")
                        .bounceClick(onClick = cancelAndDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (downloading) {
                            t("Cancel", "Annulla", "Annuler", "Abbrechen", "Cancelar", "Отмена")
                        } else {
                            t("Later", "Più tardi", "Plus tard", "Später", "Más tarde", "Позже")
                        },
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                val installEnabled = !downloading
                Box(
                    modifier = Modifier
                        .weight(1.25f)
                        .height(46.dp)
                        .clip(buttonShape)
                        .background(
                            if (installEnabled) accent else accent.copy(alpha = 0.35f),
                            buttonShape
                        )
                        .testTag("update_install_button")
                        .then(
                            if (installEnabled) Modifier.bounceClick {
                                val ready = apk
                                if (ready != null && ready.exists()) {
                                    installOrAsk(context, ready, t) { error = it }
                                } else {
                                    apk = null
                                    val url = release.apkDownloadUrl
                                    if (url == null) {
                                        GitHubUpdateManager.openReleasesPage(context, release.htmlUrl)
                                        return@bounceClick
                                    }
                                    error = null
                                    progress = 0f
                                    downloadJob = scope.launch {
                                        try {
                                            val result = GitHubUpdateManager.downloadApk(
                                                context, url, release.versionTag
                                            ) { fraction ->
                                                if (isActive) {
                                                    progress = fraction
                                                }
                                            }
                                            val failure = result.exceptionOrNull()
                                            if (!isActive || failure is CancellationException) {
                                                progress = null
                                                deletePartialApk(context, release.versionTag)
                                                return@launch
                                            }
                                            progress = null
                                            result.fold(
                                                onSuccess = { file ->
                                                    apk = file
                                                    installOrAsk(context, file, t) { error = it }
                                                },
                                                onFailure = { err ->
                                                    deletePartialApk(context, release.versionTag)
                                                    error = formatDownloadError(err, t)
                                                }
                                            )
                                        } catch (c: CancellationException) {
                                            progress = null
                                            deletePartialApk(context, release.versionTag)
                                            throw c
                                        } finally {
                                            if (downloadJob === coroutineContext[Job]) {
                                                downloadJob = null
                                            }
                                        }
                                    }
                                }
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (apk != null && !downloading) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = onAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = when {
                                downloading -> t(
                                    "Downloading…",
                                    "Scaricamento…",
                                    "Téléchargement…",
                                    "Herunterladen…",
                                    "Descargando…",
                                    "Загрузка…"
                                )
                                apk == null -> t(
                                    "Install",
                                    "Installa",
                                    "Installer",
                                    "Installieren",
                                    "Instalar",
                                    "Установить"
                                )
                                else -> t(
                                    "Install now",
                                    "Installa ora",
                                    "Installer maintenant",
                                    "Jetzt installieren",
                                    "Instalar ahora",
                                    "Установить сейчас"
                                )
                            },
                            color = onAccent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

private fun defaultUpdateTrans(
    language: String
): (String, String, String, String, String, String) -> String = { en, it, fr, de, es, ru ->
    when (language) {
        "Italiano" -> it
        "Français" -> fr
        "Deutsch" -> de
        "Español" -> es
        "Русский" -> ru
        else -> en
    }
}

private fun formatDownloadError(
    error: Throwable,
    t: (String, String, String, String, String, String) -> String
): String {
    val prefix = t(
        "Download failed",
        "Download fallito",
        "Échec du téléchargement",
        "Download fehlgeschlagen",
        "Error de descarga",
        "Ошибка загрузки"
    )
    val detail = error.localizedMessage ?: error.message
    return if (!detail.isNullOrBlank()) "$prefix: $detail" else prefix
}

private fun deletePartialApk(context: Context, versionTag: String) {
    runCatching {
        val updatesDir = File(context.cacheDir, "updates")
        val safeTag = versionTag.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val targetFile = File(updatesDir, "cameraXP-$safeTag.apk")
        if (targetFile.exists()) targetFile.delete()
    }
}

private fun installOrAsk(
    context: Context,
    file: File,
    t: (String, String, String, String, String, String) -> String,
    onError: (String) -> Unit
) {
    val started = GitHubUpdateManager.installApk(context, file)
    if (!started) {
        onError(
            t(
                "Allow app installs from this source in Settings, then tap Install again.",
                "Consenti l'installazione da questa app nelle impostazioni, poi tocca di nuovo Installa.",
                "Autorisez l'installation depuis cette application dans les paramètres, puis appuyez à nouveau sur Installer.",
                "Erlaube App-Installationen aus dieser Quelle in den Einstellungen und tippe erneut auf Installieren.",
                "Permite instalar aplicaciones desde esta fuente en Ajustes y vuelve a tocar Instalar.",
                "Разрешите установку приложений из этого источника в настройках, затем снова нажмите «Установить»."
            )
        )
    }
}
