package com.example.ui.camera

// Profilo in stile social: banner a tutto schermo, identità a sinistra,
// avatar a destra, azioni a pillola e griglia degli scatti cameraXP.

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

private val Muted = Color(0xFF8B8D93)
private val Chip = Color(0xFF1C1D21)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileHome(
    profile: UserProfile,
    avatarFile: File?,
    bannerFile: File?,
    frame: ProfileFrame,
    followers: Int,
    joined: String,
    accent: Color,
    trans: Trans6,
    busy: Boolean,
    status: Pair<String, Boolean>?,
    onClose: () -> Unit,
    onFollowers: () -> Unit,
    onEdit: () -> Unit,
    onPhotos: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onSignOut: () -> Unit,
    onDelete: () -> Unit
) {
    var showSettings by remember { mutableStateOf(false) }
    var showShare by remember { mutableStateOf(false) }
    if (showShare) ShareProfileScreen(profile.username, profile.avatarEmoji) { showShare = false }

    LazyColumn(
        Modifier.fillMaxSize().background(Color.Black),
        contentPadding = PaddingValues(bottom = 108.dp)
    ) {
        item {
            Box(Modifier.fillMaxWidth()) {
                ProfileBanner(height = 230.dp, colorArgb = profile.avatarColorArgb, photo = bannerFile)
                // Il banner sfuma nel nero: niente riquadri
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black)
                    )
                )
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    RoundButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClose)
                    RoundButton(Icons.Default.Settings, "Settings") { showSettings = true }
                }
                Row(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            profile.displayName, color = Color.White, fontSize = 30.sp,
                            fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val context = LocalContext.current
                            val activeBadge = remember(profile.username, profile.badge, profile.createdAtMs) {
                                ProfileBadge.resolve(context, profile)
                            }
                            Text("@${profile.username}", color = Muted, fontSize = 14.sp)
                            if (activeBadge != ProfileBadge.NONE) {
                                Spacer(Modifier.width(8.dp))
                                ProfileBadgeChip(activeBadge)
                            }
                        }
                    }
                    ProfileAvatar(
                        size = 96.dp, colorArgb = profile.avatarColorArgb, emoji = profile.avatarEmoji,
                        photo = avatarFile, frame = frame, fallbackPhotoPath = profile.avatarPhotoPath,
                        onClick = if (busy) null else onPhotos
                    )
                }
            }
        }

        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    Stat(followers, "Follower", onFollowers)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(trans("Edit profile", "Modifica profilo", "Modifier", "Bearbeiten", "Editar perfil", "Изменить"), true, Modifier.weight(1f), !busy, onEdit)
                    Pill(trans("Photo & banner", "Foto e banner", "Photo & bannière", "Foto & Banner", "Foto y banner", "Фото и баннер"), false, Modifier.weight(1f), !busy, onPhotos)
                    RoundButton(Icons.Default.QrCode2, "QR") { showShare = true }
                }
                if (profile.bio.isNotBlank()) Text(profile.bio, color = Color.White, fontSize = 15.sp, lineHeight = 21.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CalendarToday, null, tint = Muted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(trans("Joined", "Iscritto il", "Inscrit le", "Beigetreten", "Se unió", "С нами с") + " " + joined, color = Muted, fontSize = 13.sp)
                }
                if (busy) LinearProgressIndicator(color = accent, modifier = Modifier.fillMaxWidth())
                status?.let { (msg, error) -> Text(msg, color = if (error) Color(0xFFFF8A8A) else accent, fontSize = 13.sp) }
            }
        }

        item {
            Row(Modifier.fillMaxWidth()) {
                ProfileTab(trans("Photos", "Foto", "Photos", "Fotos", "Fotos", "Фото"), true, accent, Modifier.weight(1f)) {}
            }
            HorizontalDivider(color = Chip)
        }

        item {
            LockedPhotosSection(accent = accent)
        }
    }

    if (showSettings) {
        ModalBottomSheet(onDismissRequest = { showSettings = false }, containerColor = Color(0xFF121316)) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp)) {
                fun run(action: () -> Unit) { showSettings = false; action() }
                SheetRow(Icons.Default.SaveAlt, trans("Export encrypted backup", "Esporta backup cifrato", "Exporter la sauvegarde", "Backup exportieren", "Exportar copia", "Экспорт копии"), !busy) { run(onBackup) }
                SheetRow(Icons.Default.Restore, trans("Restore backup", "Ripristina backup", "Restaurer", "Wiederherstellen", "Restaurar copia", "Восстановить"), !busy) { run(onRestore) }
                SheetRow(Icons.Default.Logout, trans("Sign out", "Esci", "Déconnexion", "Abmelden", "Cerrar sesión", "Выйти"), !busy) { run(onSignOut) }
                SheetRow(Icons.Default.DeleteOutline, trans("Delete profile", "Elimina profilo", "Supprimer le profil", "Profil löschen", "Eliminar perfil", "Удалить профиль"), !busy, Color(0xFFFF6B6B)) { run(onDelete) }
            }
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(CircleShape).background(Color.Black.copy(0.45f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, label, tint = Color.White, modifier = Modifier.size(20.dp)) }
}

@Composable
private fun Stat(value: Int, label: String, onClick: (() -> Unit)? = null) {
    Column(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier) {
        Text("$value", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Muted, fontSize = 13.sp)
    }
}

@Composable
private fun Pill(text: String, primary: Boolean, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier.height(42.dp).clip(CircleShape).background(if (primary) Color.White else Chip)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (primary) Color.Black else Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ProfileTab(text: String, selected: Boolean, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clickable(onClick = onClick).padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, color = if (selected) Color.White else Muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        Box(Modifier.size(44.dp, 3.dp).clip(CircleShape).background(if (selected) accent else Color.Transparent))
    }
}

@Composable
internal fun LockedPhotosSection(accent: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black)
            .padding(vertical = 88.dp)
            .semantics { contentDescription = "Coming soon" },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "COMING SOON",
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 5.5.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun SheetRow(icon: ImageVector, text: String, enabled: Boolean, tint: Color = Color.White, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = tint)
        Spacer(Modifier.width(16.dp))
        Text(text, color = tint, fontSize = 15.sp)
    }
}
