package com.example.ui.camera

// =============================================================================
//  SCHERMATA PROFILO: Sign In / Sign Up + vista profilo attivo + backup .cxpb.
//  Si apre dal pulsante account nell'header delle Impostazioni.
//  Lo storage è locale (UserProfiles.kt) e i backup cifrati vivono nel percorso
//  scelto dall'utente tramite Storage Access Framework (ProfileBackup.kt).
// =============================================================================

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.motion.PerfTier
import com.example.ui.motion.bounceClick
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ProfileAvatarPalette = listOf(
    0xFF42A5F5, 0xFFEF5350, 0xFF66BB6A, 0xFFFFCA28, 0xFFAB47BC, 0xFF26C6DA, 0xFFFF7043
)
private val ProfileAvatarEmojis = listOf("🙂", "😎", "🚀", "📷", "🐱", "🔥", "🌙", "⭐", "🎬", "🍀")

@Composable
private fun rememberProfileAvatarBitmap(photoPath: String?): ImageBitmap? {
    val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = photoPath) {
        value = if (photoPath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(photoPath)
                    if (file.exists() && file.isFile) {
                        BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                    } else null
                }.getOrNull()
            }
        }
    }
    return bmp
}

private fun backupErrorMessage(
    key: String,
    trans: (String, String, String, String, String, String) -> String
): String = when (key) {
    "wrong_password", "bad_password" -> trans(
        "Incorrect password or corrupted backup",
        "Password errata o backup danneggiato",
        "Mot de passe incorrect ou sauvegarde corrompue",
        "Falsches Passwort oder beschädigtes Backup",
        "Contraseña incorrecta o copia dañada",
        "Неверный пароль или повреждённая копия"
    )
    "not_a_backup" -> trans(
        "Selected file is not a valid .cxpb backup",
        "Il file selezionato non è un backup .cxpb valido",
        "Le fichier n'est pas une sauvegarde .cxpb valide",
        "Die Datei ist kein gültiges .cxpb-Backup",
        "El archivo no es una copia .cxpb válida",
        "Файл не является корректной копией .cxpb"
    )
    else -> trans(
        "Unable to read or write the backup file",
        "Impossibile leggere o scrivere il file di backup",
        "Impossible de lire ou d'écrire la sauvegarde",
        "Backup-Datei konnte nicht verarbeitet werden",
        "No se pudo leer o escribir la copia",
        "Не удалось обработать файл резервной копии"
    )
}

@Composable
fun ProfileEntryButton(
    accentColor: Color,
    hasActiveProfile: Boolean,
    avatarEmoji: String?,
    avatarColorArgb: Long?,
    avatarPhotoPath: String? = null,
    avatarFile: File? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val avatarBitmap = rememberProfileAvatarBitmap(avatarPhotoPath)
    val bg = if (hasActiveProfile && avatarColorArgb != null) Color(avatarColorArgb).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.10f)
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, if (hasActiveProfile) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.12f), CircleShape)
            .testTag("profile_entry_button")
            .bounceClick(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        when {
            hasActiveProfile && avatarFile != null -> {
                ProfileAvatar(
                    size = 40.dp,
                    colorArgb = avatarColorArgb ?: 0xFF42A5F5,
                    emoji = avatarEmoji.orEmpty(),
                    photo = avatarFile,
                    frame = ProfileFrame.NONE
                )
            }
            hasActiveProfile && avatarBitmap != null -> {
                Image(
                    bitmap = avatarBitmap,
                    contentDescription = "Profile photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            hasActiveProfile && !avatarEmoji.isNullOrBlank() -> {
                Text(avatarEmoji, fontSize = 18.sp)
            }
            hasActiveProfile -> {
                Icon(Icons.Default.Person, contentDescription = "Account", tint = Color.White, modifier = Modifier.size(22.dp))
            }
            else -> {
                Icon(Icons.Default.AccountCircle, contentDescription = "Account", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
fun ProfileScreen(
    accentColor: Color,
    trans: (String, String, String, String, String, String) -> String,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val profileScope = rememberCoroutineScope()
    val profileRev by UserProfiles.revision.collectAsState()
    var active by remember { mutableStateOf(UserProfiles.getActiveProfile(context)) }
    LaunchedEffect(profileRev) {
        active = UserProfiles.getActiveProfile(context)
    }
    var statusBanner by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // message to isError
    var selectedNavTab by remember { mutableIntStateOf(2) } // 0 = Chat, 2 = Profile
    var pendingChatFromProfile by remember { mutableStateOf<ChatSummary?>(null) }
    var showLegacyChatLinks by remember { mutableStateOf(false) }
    var openChatId by remember { mutableStateOf<String?>(null) }
    val chatOpen = selectedNavTab == 0 && openChatId != null
    var showChatSafetyNotice by remember { mutableStateOf(false) }
    LaunchedEffect(selectedNavTab, active?.username) {
        val uname = active?.username
        if (selectedNavTab == 0 && uname != null && ChatSafetyNoticeStore.isPending(context, uname)) {
            showChatSafetyNotice = true
        } else if (selectedNavTab != 0) {
            showChatSafetyNotice = false
        }
    }
    remember { ChatBackgroundSettings.load(context) }
    val activeNavAvatar = rememberProfileAvatarBitmap(active?.avatarPhotoPath)
    val activeNavAvatarFile = ProfileAssetStore.file(context, active?.avatarFile)

    BackHandler(enabled = selectedNavTab != 2 && !showChatSafetyNotice) {
        selectedNavTab = 2
    }

    val profileBackdrop = rememberLayerBackdrop()

    Box(modifier = Modifier.fillMaxSize().touchProbe("Profile", Color.Cyan)) {
        // Content layer recorded into profileBackdrop so the floating bottom bar refracts it live
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(profileBackdrop)
                .background(
                    when {
                        selectedNavTab == 0 &&
                            chatOpen &&
                            openChatId != com.example.data.forum.FORUM_CHANNEL_ID &&
                            ChatBackgroundSettings.styleFor(openChatId) == ChatBackgroundStyle.OFF ->
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF0A0C10),
                                    Color(0xFF131218),
                                    Color(0xFF0C0E14)
                                )
                            )
                        selectedNavTab == 0 -> Brush.verticalGradient(listOf(Color.Black, Color.Black))
                        else -> Brush.verticalGradient(listOf(Color(0xFF0E1016), Color(0xFF060709)))
                    }
                )
        ) {
            // Sfondo della conversazione, a tutto schermo (non si ridimensiona con la tastiera)
            val chatBg = ChatBackgroundSettings.styleFor(openChatId)
            if (chatOpen && chatBg != ChatBackgroundStyle.OFF) {
                AnimatedChatBackground(style = chatBg, accent = accentColor)
            }

            val fullProfile = selectedNavTab == 2 && active != null
            Column(
                Modifier
                    .fillMaxSize()
                    .then(if (fullProfile) Modifier else Modifier.statusBarsPadding().padding(horizontal = if (selectedNavTab == 0) 16.dp else 20.dp))
            ) {
                if (!fullProfile) Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            when {
                                selectedNavTab == 0 -> trans("Chats", "Chat", "Chats", "Chats", "Chats", "Чаты")
                                active != null -> trans("Profile", "Profilo", "Profil", "Profil", "Perfil", "Профиль")
                                else -> trans("Account", "Account", "Compte", "Konto", "Cuenta", "Аккаунт")
                            },
                            color = Color.White,
                            fontSize = if (selectedNavTab == 0) 30.sp else 26.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = if (selectedNavTab == 0) (-0.6).sp else 0.sp
                        )
                        if (selectedNavTab != 0) {
                            Text(
                                "cameraXP",
                                color = accentColor.copy(alpha = 0.80f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .testTag("profile_close_button")
                                .bounceClick(onClick = onClose),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                }

                AnimatedContent(
                targetState = selectedNavTab to active,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
                label = "profileState"
            ) { (tab, profile) ->
                PageGuard {
                if (tab == 0) {
                    ChatTabRoot(
                        accentColor = accentColor,
                        trans = trans,
                        onOpenLinks = { showLegacyChatLinks = true },
                        initialChat = pendingChatFromProfile,
                        onInitialChatConsumed = { pendingChatFromProfile = null },
                        onOpenThreadChange = { openChatId = it }
                    )
                } else if (profile != null) {
                    SignedInView(
                        profile = profile,
                        accentColor = accentColor,
                        trans = trans,
                        statusBanner = statusBanner,
                        onStatusBanner = { statusBanner = it },
                        onSignOut = {
                            UserProfiles.signOut(context)
                            ChatIdentity.signOutAsync(context)
                            statusBanner = null
                            active = null
                        },
                        onRestored = { restored ->
                            if (restored != null) active = restored
                        },
                        onProfileUpdated = { updated ->
                            active = updated
                        },
                        onDeleted = {
                            ChatIdentity.signOutAsync(context)
                            statusBanner = null
                            active = null
                        },
                        onOpenFriendChat = { chat ->
                            pendingChatFromProfile = chat
                            selectedNavTab = 0
                        },
                        onOpenChatTab = { selectedNavTab = 0 },
                        onClose = onClose
                    )
                } else {
                    AuthView(
                        accentColor = accentColor,
                        trans = trans,
                        onAuthed = { authed, linkPassword, banner ->
                            if (!linkPassword.isNullOrEmpty()) {
                                profileScope.launch(Dispatchers.IO) {
                                    runCatching { ChatIdentity.onLocalSignIn(context, authed, linkPassword) }
                                }
                            }
                            statusBanner = banner
                            active = authed
                        }
                    )
                }
                }
            }
            }
        }

        if (!chatOpen) {
            // Barra a slider Liquid Glass flottante stile cameraXP (rifrange il contenuto sotto)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                ProfileFloatingBottomBar(
                    selectedTab = selectedNavTab,
                    accentColor = accentColor,
                    profile = active,
                    avatarBitmap = activeNavAvatar,
                    avatarFile = activeNavAvatarFile,
                    backdrop = profileBackdrop,
                    trans = trans,
                    onChatClick = { selectedNavTab = 0 },
                    onSettingsClick = onClose,
                    onProfileClick = { selectedNavTab = 2 }
                )
            }
        }

        ChatSafetyNoticeOverlay(
            visible = showChatSafetyNotice,
            backdrop = profileBackdrop,
            onAcknowledge = {
                ChatSafetyNoticeStore.markAcknowledged(context, active?.username)
                showChatSafetyNotice = false
            }
        )

        if (showLegacyChatLinks) {
            BackHandler { showLegacyChatLinks = false }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF0E1016), Color(0xFF060709))))
                    .blockTouchThrough()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
            ) {
                Column(Modifier.fillMaxSize()) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = trans("Community", "Community", "Communauté", "Community", "Comunidad", "Сообщество"),
                                color = Color.White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "cameraXP",
                                color = accentColor.copy(alpha = 0.80f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.09f))
                                .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                                .testTag("profile_legacy_links_close_button")
                                .bounceClick { showLegacyChatLinks = false },
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White) }
                    }
                    ProfileChatView(
                        accentColor = accentColor,
                        trans = trans
                    )
                }
            }
        }
    }
}

// ─────────────────────────── Sign In / Sign Up ───────────────────────────

@Composable
private fun AuthView(
    accentColor: Color,
    trans: (String, String, String, String, String, String) -> String,
    onAuthed: (UserProfile, String?, Pair<String, Boolean>?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSignUp by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var selectedColor by remember { mutableStateOf(ProfileAvatarPalette.first()) }
    var selectedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var selectedPhotoPreview by remember { mutableStateOf<ImageBitmap?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showCloudSignIn by remember { mutableStateOf(false) }

    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var restoreError by remember { mutableStateOf<String?>(null) }
    var restoring by remember { mutableStateOf(false) }

    LaunchedEffect(selectedPhotoUri) {
        val uri = selectedPhotoUri
        selectedPhotoPreview = if (uri == null) {
            null
        } else {
            withContext(Dispatchers.IO) {
                UserProfiles.decodeAvatarPreviewFromUri(context, uri)?.asImageBitmap()
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedPhotoUri = uri
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            restoreError = null
            pendingRestoreUri = uri
        }
    }

    fun errorMessage(key: String): String = when (key) {
        "exists", "username_taken" -> trans("That username is already taken", "Username già in uso", "Nom d'utilisateur déjà pris", "Benutzername bereits vergeben", "Nombre de usuario en uso", "Имя занято")
        "display_name_taken" -> trans(
            "That name is already taken",
            "Nome già in uso",
            "Ce nom est déjà pris",
            "Dieser Name ist bereits vergeben",
            "Ese nombre ya está en uso",
            "Это имя уже занято"
        )
        "email_in_use" -> trans("That email is already registered", "Email già registrata", "E-mail déjà utilisé", "E-Mail bereits registriert", "Correo ya registrado", "Эта почта уже занята")
        "not_found" -> trans("No account with that username", "Nessun account con questo username", "Aucun compte avec ce nom", "Kein Konto mit diesem Namen", "Sin cuenta con ese nombre", "Аккаунт не найден")
        "wrong_password" -> trans("Incorrect password", "Password errata", "Mot de passe incorrect", "Falsches Passwort", "Contraseña incorrecta", "Неверный пароль")
        "invalid_email" -> InputValidation.validationMessage("invalid_email", trans)
        "invalid_password" -> InputValidation.validationMessage("invalid_password", trans)
        "content_blocked" -> trans(
            "Photo blocked: 18+ or illegal content is not allowed",
            "Foto bloccata: contenuti 18+ o illegali non sono consentiti",
            "Photo bloquée : contenu 18+ ou illégal interdit",
            "Foto blockiert: 18+- oder illegale Inhalte sind nicht erlaubt",
            "Foto bloqueada: no se permite contenido +18 o ilegal",
            "Фото заблокировано: контент 18+ и незаконный контент запрещены"
        )
        "moderation_unavailable" -> trans(
            "Safety check unavailable, try again shortly",
            "Controllo sicurezza non disponibile, riprova tra poco",
            "Vérification indisponible, réessayez bientôt",
            "Sicherheitsprüfung nicht verfügbar, später erneut versuchen",
            "Verificación no disponible, inténtalo en breve",
            "Проверка безопасности недоступна, попробуйте позже"
        )
        "invalid_format" -> trans(
            "Unsupported format. Use JPEG, PNG, or WebP.",
            "Formato non supportato. Usa JPEG, PNG o WebP.",
            "Format non pris en charge. Utilisez JPEG, PNG ou WebP.",
            "Format nicht unterstützt. Bitte JPEG, PNG oder WebP nutzen.",
            "Formato no compatible. Usa JPEG, PNG o WebP.",
            "Неподдерживаемый формат. Используйте JPEG, PNG или WebP."
        )
        "image_too_large" -> trans(
            "Image is too large (max 10 MB).",
            "Immagine troppo pesante (max 10 MB).",
            "Image trop volumineuse (10 Mo max).",
            "Bild ist zu groß (max. 10 MB).",
            "La imagen es demasiado grande (máx. 10 MB).",
            "Изображение слишком большое (макс. 10 МБ)."
        )
        "invalid_dimensions" -> trans(
            "Image dimensions are not supported.",
            "Dimensioni dell'immagine non valide.",
            "Dimensions de l'image non valides.",
            "Bildabmessungen werden nicht unterstützt.",
            "Las dimensiones de la imagen no son válidas.",
            "Недопустимые размеры изображения."
        )
        "rate_limited" -> trans(
            "Please wait a moment before trying again.",
            "Attendi un attimo prima di riprovare.",
            "Patientez un instant avant de réessayer.",
            "Bitte warte kurz und versuche es erneut.",
            "Espera un momento antes de intentarlo de nuevo.",
            "Подождите немного перед следующей попыткой."
        )
        else -> InputValidation.validationMessage("invalid_username", trans)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 108.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(18.dp))

        // Selettore foto profilo dalle immagini sul telefono (solo in sign up)
        if (isSignUp) {
            Box(
                modifier = Modifier.size(92.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(Color(selectedColor).copy(alpha = 0.28f))
                        .border(1.5.dp, accentColor.copy(alpha = 0.7f), CircleShape)
                        .testTag("profile_signup_photo_avatar")
                        .bounceClick {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val preview = selectedPhotoPreview
                    if (preview != null) {
                        Image(
                            bitmap = preview,
                            contentDescription = "Selected profile photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.AddAPhoto,
                            contentDescription = "Choose photo from phone",
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                        .border(2.dp, Color(0xFF0B0C10), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.09f))
                        .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(50))
                        .testTag("profile_signup_pick_photo_button")
                        .bounceClick {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = if (selectedPhotoUri == null) {
                            trans(
                                "Choose photo from phone",
                                "Scegli foto dal telefono",
                                "Choisir une photo",
                                "Foto vom Handy wählen",
                                "Elegir foto del teléfono",
                                "Выбрать фото с телефона"
                            )
                        } else {
                            trans(
                                "Change photo",
                                "Cambia foto",
                                "Changer la photo",
                                "Foto ändern",
                                "Cambiar foto",
                                "Изменить фото"
                            )
                        },
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (selectedPhotoUri != null) {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .testTag("profile_signup_remove_photo_button")
                            .bounceClick { selectedPhotoUri = null },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = trans("Remove photo", "Rimuovi foto", "Supprimer la photo", "Foto entfernen", "Quitar foto", "Удалить фото"),
                            tint = Color(0xFFFF8A8A),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            if (selectedPhotoUri == null) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProfileAvatarPalette.forEach { c ->
                        Box(
                            Modifier.size(24.dp).clip(CircleShape).background(Color(c))
                                .border(if (c == selectedColor) 2.dp else 0.dp, Color.White, CircleShape)
                                .bounceClick { selectedColor = c }
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        } else {
            Box(
                Modifier.size(84.dp).clip(CircleShape).background(accentColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Person, contentDescription = null, tint = accentColor, modifier = Modifier.size(40.dp)) }
            Spacer(Modifier.height(22.dp))
        }

        Text(
            if (isSignUp) trans("Create your profile", "Crea il tuo profilo", "Créer ton profil", "Profil erstellen", "Crea tu perfil", "Создать профиль")
            else trans("Sign in to cameraXP", "Accedi a cameraXP", "Se connecter", "Bei cameraXP anmelden", "Inicia sesión", "Войти в cameraXP"),
            color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            trans("Stored only on this device — no cloud, no server.", "Salvato solo su questo dispositivo — nessun server.", "Stocké uniquement sur cet appareil.", "Nur auf diesem Gerät gespeichert.", "Guardado solo en este dispositivo.", "Хранится только на этом устройстве."),
            color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        )
        Spacer(Modifier.height(24.dp))

        if (isSignUp) {
            ProfileTextField(
                value = displayName,
                onValueChange = { displayName = it.take(InputValidation.DISPLAY_NAME_MAX) },
                label = trans("Display name", "Nome visualizzato", "Nom affiché", "Anzeigename", "Nombre visible", "Отображаемое имя"),
                icon = Icons.Default.Badge,
                modifier = Modifier.testTag("profile_display_name_input")
            )
            Spacer(Modifier.height(10.dp))
            ProfileTextField(
                value = email,
                onValueChange = { email = it.take(InputValidation.EMAIL_MAX) },
                label = trans("Email (for cloud & recovery)", "Email (per chat e recupero)", "E-mail (pour chat et récupération)", "E-Mail (für Chat & Wiederherstellung)", "Correo (para chat y recuperación)", "Эл. почта (для чата и сброса)"),
                icon = Icons.Default.Email,
                keyboardType = KeyboardType.Email,
                modifier = Modifier.testTag("profile_email_input")
            )
            Spacer(Modifier.height(10.dp))
        }
        ProfileTextField(
            value = username,
            onValueChange = { username = InputValidation.filterUsernameInput(it) },
            label = trans("Username", "Username", "Nom d'utilisateur", "Benutzername", "Usuario", "Имя пользователя"),
            icon = Icons.Default.AlternateEmail,
            modifier = Modifier.testTag("profile_username_input")
        )
        Spacer(Modifier.height(10.dp))
        ProfileTextField(
            value = password, onValueChange = { password = it.take(InputValidation.PASSWORD_MAX) },
            label = trans("Password", "Password", "Mot de passe", "Passwort", "Contraseña", "Пароль"),
            icon = Icons.Default.Lock,
            isPassword = true,
            modifier = Modifier.testTag("profile_password_input")
        )

        errorText?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, color = Color(0xFFFF6B6B), fontSize = 12.5.sp, textAlign = TextAlign.Center)
        }

        Spacer(Modifier.height(22.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(if (busy) accentColor.copy(alpha = 0.5f) else accentColor)
                .testTag("profile_auth_submit_button")
                .bounceClick(enabled = !busy) {
                    errorText = null
                    val currentSignUp = isSignUp
                    val u = username
                    val e = email
                    val p = password
                    val d = displayName
                    val c = selectedColor
                    val photoUri = selectedPhotoUri
                    val firebaseReady = ChatIdentity.isFirebaseConfigured()

                    if (currentSignUp) {
                        if (!InputValidation.isValidUsername(u)) {
                            errorText = errorMessage("invalid_username")
                            return@bounceClick
                        }
                        if ((firebaseReady || e.isNotBlank()) && !InputValidation.isValidRealEmail(e)) {
                            errorText = errorMessage("invalid_email")
                            return@bounceClick
                        }
                        val needStrongPassword = firebaseReady || e.isNotBlank()
                        if (!InputValidation.isValidPassword(p, legacyAllowed = !needStrongPassword)) {
                            errorText = errorMessage("invalid_password")
                            return@bounceClick
                        }
                    }

                    busy = true
                    scope.launch {
                        if (currentSignUp) {
                            val cleanName = InputValidation.sanitizeDisplayName(d, InputValidation.normalizeUsername(u))
                            val localResult = withContext(Dispatchers.IO) {
                                UserProfiles.signUp(
                                    context = context,
                                    username = u,
                                    password = p,
                                    displayName = cleanName,
                                    avatarEmoji = "",
                                    avatarColorArgb = c,
                                    avatarPhotoUri = photoUri
                                )
                            }
                            when (localResult) {
                                is UserProfiles.AuthResult.Error -> {
                                    busy = false
                                    errorText = errorMessage(localResult.messageKey)
                                }
                                is UserProfiles.AuthResult.Success -> {
                                    if (firebaseReady && InputValidation.isValidRealEmail(e)) {
                                        val cloudRes = withContext(Dispatchers.IO) {
                                            runCatching { ChatIdentity.signUpWithEmail(context, localResult.profile, e, p) }
                                        }
                                        busy = false
                                        cloudRes.fold(
                                            onSuccess = {
                                                password = ""
                                                ChatSafetyNoticeStore.markPending(context, localResult.profile.username)
                                                val infoMsg = trans(
                                                    "Profile created — verify your email from the link we sent.",
                                                    "Profilo creato — conferma la tua email dal link ricevuto.",
                                                    "Profil créé — confirmez votre e-mail via le lien reçu.",
                                                    "Profil erstellt — bitte bestätige deine E-Mail.",
                                                    "Perfil creado — confirma tu correo con el enlace enviado.",
                                                    "Профиль создан — подтвердите почту по ссылке из письма."
                                                )
                                                onAuthed(localResult.profile, null, infoMsg to false)
                                            },
                                            onFailure = { err ->
                                                withContext(Dispatchers.IO) {
                                                    UserProfiles.deleteProfile(context, localResult.profile.username, p)
                                                }
                                                val m = err.message.orEmpty().lowercase()
                                                errorText = when {
                                                    "username_taken" in m -> errorMessage("username_taken")
                                                    "display_name_taken" in m -> errorMessage("display_name_taken")
                                                    "content_blocked" in m -> errorMessage("content_blocked")
                                                    "moderation_unavailable" in m -> errorMessage("moderation_unavailable")
                                                    "invalid_format" in m -> errorMessage("invalid_format")
                                                    "image_too_large" in m -> errorMessage("image_too_large")
                                                    "invalid_dimensions" in m -> errorMessage("invalid_dimensions")
                                                    "rate_limited" in m -> errorMessage("rate_limited")
                                                    "email-already-in-use" in m || "already in use" in m -> errorMessage("email_in_use")
                                                    "weak-password" in m -> errorMessage("invalid_password")
                                                    else -> err.message ?: errorMessage("invalid")
                                                }
                                            }
                                        )
                                    } else {
                                        busy = false
                                        password = ""
                                        ChatSafetyNoticeStore.markPending(context, localResult.profile.username)
                                        onAuthed(localResult.profile, null, null)
                                    }
                                }
                            }
                        } else {
                            val result = withContext(Dispatchers.IO) {
                                UserProfiles.signIn(context, u, p)
                            }
                            busy = false
                            when (result) {
                                is UserProfiles.AuthResult.Success -> {
                                    val linkPassword = p
                                    password = ""
                                    onAuthed(result.profile, linkPassword, null)
                                }
                                is UserProfiles.AuthResult.Error -> errorText = errorMessage(result.messageKey)
                            }
                        }
                    }
                }
                .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                if (isSignUp) trans("Sign Up", "Registrati", "S'inscrire", "Registrieren", "Registrarse", "Зарегистрироваться")
                else trans("Sign In", "Accedi", "Se connecter", "Anmelden", "Iniciar sesión", "Войти"),
                color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(16.dp))
        Row(
            Modifier
                .testTag("profile_auth_mode_toggle")
                .clickable { isSignUp = !isSignUp; errorText = null }
        ) {
            Text(
                if (isSignUp) trans("Already have a profile? ", "Hai già un profilo? ", "Déjà un profil ? ", "Schon ein Profil? ", "¿Ya tienes perfil? ", "Уже есть профиль? ")
                else trans("No profile yet? ", "Non hai un profilo? ", "Pas encore de profil ? ", "Noch kein Profil? ", "¿Aún sin perfil? ", "Нет профиля? "),
                color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp
            )
            Text(
                if (isSignUp) trans("Sign In", "Accedi", "Se connecter", "Anmelden", "Iniciar sesión", "Войти")
                else trans("Sign Up", "Registrati", "S'inscrire", "Registrieren", "Registrarse", "Зарегистрироваться"),
                color = accentColor, fontSize = 13.sp, fontWeight = FontWeight.Bold
            )
        }

        if (!isSignUp) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = trans(
                    "Sign in with email / forgot password?",
                    "Accedi con email / password dimenticata?",
                    "Connexion par e-mail / mot de passe oublié ?",
                    "Mit E-Mail anmelden / Passwort vergessen?",
                    "¿Entrar con correo / olvidaste la contraseña?",
                    "Войти по почте / забыли пароль?"
                ),
                color = accentColor.copy(alpha = 0.9f),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .testTag("profile_cloud_signin_button")
                    .clickable(enabled = !busy) { showCloudSignIn = true }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }

        Spacer(Modifier.height(18.dp))
        Row(
            Modifier
                .fillMaxWidth(0.88f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.06f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                .testTag("profile_auth_restore_button")
                .bounceClick(enabled = !busy && !restoring) {
                    openBackupLauncher.launch(arrayOf("*/*"))
                }
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Restore, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                trans("Restore from backup (.cxpb)", "Ripristina da backup (.cxpb)", "Restaurer (.cxpb)", "Aus Backup wiederherstellen", "Restaurar copia (.cxpb)", "Восстановить (.cxpb)"),
                color = Color.White.copy(alpha = 0.9f), fontSize = 13.5.sp, fontWeight = FontWeight.Medium
            )
        }
    }

    if (showCloudSignIn) {
        CloudSignInDialog(
            accentColor = accentColor,
            trans = trans,
            onDismiss = { showCloudSignIn = false },
            onSignedIn = { profile, banner ->
                showCloudSignIn = false
                password = ""
                onAuthed(profile, null, banner)
            }
        )
    }

    pendingRestoreUri?.let { uri ->
        BackupPasswordDialog(
            title = trans("Restore backup", "Ripristina backup", "Restaurer la sauvegarde", "Backup wiederherstellen", "Restaurar copia", "Восстановить копию"),
            description = trans(
                "Enter the password of the profile inside this .cxpb file.",
                "Inserisci la password del profilo contenuto in questo file .cxpb.",
                "Entrez le mot de passe du profil contenu dans ce fichier .cxpb.",
                "Gib das Passwort des Profils in dieser .cxpb-Datei ein.",
                "Ingresa la contraseña del perfil de este archivo .cxpb.",
                "Введите пароль профиля из этого файла .cxpb."
            ),
            confirmLabel = trans("Restore", "Ripristina", "Restaurer", "Wiederherstellen", "Restaurar", "Восстановить"),
            accentColor = accentColor,
            busy = restoring,
            errorText = restoreError,
            trans = trans,
            onDismiss = {
                if (!restoring) {
                    pendingRestoreUri = null
                    restoreError = null
                }
            },
            onConfirm = { pw ->
                restoreError = null
                restoring = true
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        val stream = context.contentResolver.openInputStream(uri)
                            ?: return@withContext ProfileBackup.Result.Error("io")
                        ProfileBackup.restoreBackup(context, stream, pw)
                    }
                    restoring = false
                    when (res) {
                        is ProfileBackup.Result.Ok -> {
                            pendingRestoreUri = null
                            val restored = withContext(Dispatchers.IO) { UserProfiles.getActiveProfile(context) }
                            val msg = trans(
                                "Restored: ${res.mediaCount} media, ${res.settingsCount} settings",
                                "Ripristinati: ${res.mediaCount} media, ${res.settingsCount} impostazioni",
                                "Restauré : ${res.mediaCount} médias, ${res.settingsCount} réglages",
                                "Wiederhergestellt: ${res.mediaCount} Medien, ${res.settingsCount} Einstellungen",
                                "Restaurados: ${res.mediaCount} archivos, ${res.settingsCount} ajustes",
                                "Восстановлено: ${res.mediaCount} медиа, ${res.settingsCount} настроек"
                            )
                            if (restored != null) {
                                onAuthed(restored, pw, msg to false)
                            } else {
                                errorText = msg
                            }
                        }
                        is ProfileBackup.Result.Error -> {
                            restoreError = backupErrorMessage(res.key, trans)
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun ProfileTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    isPassword: Boolean = false,
    keyboardType: KeyboardType? = null,
    modifier: Modifier = Modifier
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = Color.White.copy(alpha = 0.5f)) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.6f)) },
        trailingIcon = if (isPassword) {
            {
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (visible) "Hide password" else "Show password",
                        tint = Color.White.copy(alpha = 0.6f)
                    )
                }
            }
        } else null,
        singleLine = true,
        visualTransformation = if (isPassword && !visible) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType ?: if (isPassword) KeyboardType.Password else KeyboardType.Text,
            imeAction = ImeAction.Next
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
            focusedBorderColor = Color.White.copy(alpha = 0.4f), unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
            cursorColor = Color.White
        ),
        modifier = modifier.fillMaxWidth(0.88f)
    )
}

@Composable
private fun BackupPasswordDialog(
    title: String,
    description: String,
    confirmLabel: String,
    accentColor: Color,
    busy: Boolean,
    errorText: String?,
    trans: (String, String, String, String, String, String) -> String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = {
            if (!busy) {
                password = ""
                onDismiss()
            }
        },
        containerColor = Color(0xFF17181D),
        title = { Text(title, color = Color.White) },
        text = {
            Column {
                Text(description, color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                ProfileTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = trans("Password", "Password", "Mot de passe", "Passwort", "Contraseña", "Пароль"),
                    icon = Icons.Default.Lock,
                    isPassword = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_backup_password_input")
                )
                if (busy) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        color = accentColor,
                        trackColor = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                    )
                }
                errorText?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = Color(0xFFFF6B6B), fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && password.isNotEmpty(),
                onClick = {
                    val pw = password
                    onConfirm(pw)
                },
                modifier = Modifier.testTag("profile_backup_confirm_button")
            ) {
                Text(confirmLabel, color = accentColor, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    password = ""
                    onDismiss()
                }
            ) {
                Text(
                    trans("Cancel", "Annulla", "Annuler", "Abbrechen", "Cancelar", "Отмена"),
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
        }
    )
}

// ─────────────────────────── Vista profilo attivo ───────────────────────────

@Composable
private fun SignedInView(
    profile: UserProfile,
    accentColor: Color,
    trans: (String, String, String, String, String, String) -> String,
    statusBanner: Pair<String, Boolean>?,
    onStatusBanner: (Pair<String, Boolean>?) -> Unit,
    onSignOut: () -> Unit,
    onRestored: (UserProfile?) -> Unit,
    onProfileUpdated: (UserProfile) -> Unit,
    onDeleted: () -> Unit,
    onOpenFriendChat: (ChatSummary) -> Unit = {},
    onOpenChatTab: () -> Unit = {},
    onClose: () -> Unit = {}
) {
    // follower = amici accettati: si aggiornano in tempo reale dal ChatListViewModel
    // (o dai dati demo solo su AI Studio / emulatore)
    val demoMode = remember { StudioDemoChat.isEnabled() }
    val demoSt by StudioDemoChat.state.collectAsState()
    LaunchedEffect(demoMode) {
        if (demoMode) StudioDemoChat.ensureSeeded()
    }
    val chatVm: ChatListViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val chatSt by chatVm.state.collectAsState()
    val authRevision by ChatIdentity.authRevision.collectAsState()
    LaunchedEffect(authRevision, profile.username) { chatVm.refreshAuth() }
    val acceptedFriends = remember(demoMode, demoSt.friends, demoSt.blockedUids, chatSt.friends, chatSt.blockedUids) {
        if (demoMode) {
            FollowersStats.acceptedFriends(demoSt.friends, demoSt.blockedUids)
        } else {
            FollowersStats.acceptedFriends(chatSt.friends, chatSt.blockedUids)
        }
    }
    val isOfficialAccount = remember(profile.username) { FollowersStats.isOfficialAccount(profile.username) }
    var officialTotalUsers by remember(profile.username, authRevision, demoMode) { mutableStateOf<Int?>(null) }
    LaunchedEffect(demoMode, authRevision, profile.username, isOfficialAccount) {
        if (isOfficialAccount && !demoMode && ChatIdentity.currentUid() != null) {
            officialTotalUsers = withContext(Dispatchers.IO) {
                FollowersStats.fetchTotalUsersCount()
            }
        } else {
            officialTotalUsers = null
        }
    }
    val followersCount = if (isOfficialAccount) {
        maxOf(acceptedFriends.size, officialTotalUsers ?: 0)
    } else {
        acceptedFriends.size
    }
    LaunchedEffect(demoMode, authRevision, followersCount, profile.username, isOfficialAccount, officialTotalUsers) {
        if (!demoMode && ChatIdentity.currentUid() != null && (!isOfficialAccount || officialTotalUsers != null)) {
            withContext(Dispatchers.IO) {
                ChatIdentity.syncFollowersCount(followersCount)
            }
        }
    }
    var showFollowersList by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf(false) }
    var deletePassword by remember { mutableStateOf("") }
    var deleteError by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    var askBackupPassword by remember { mutableStateOf(false) }
    var pendingBackupPassword by remember { mutableStateOf<String?>(null) }
    var backupDialogError by remember { mutableStateOf<String?>(null) }
    var backupBusy by remember { mutableStateOf(false) }

    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var restoreDialogError by remember { mutableStateOf<String?>(null) }
    var restoreBusy by remember { mutableStateOf(false) }

    val dateStr = remember(profile.createdAtMs) {
        SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(profile.createdAtMs))
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val pw = pendingBackupPassword
        pendingBackupPassword = null
        if (uri == null || pw == null) return@rememberLauncherForActivityResult
        backupBusy = true
        onStatusBanner(null)
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                val out = context.contentResolver.openOutputStream(uri)
                    ?: return@withContext ProfileBackup.Result.Error("io")
                val r = ProfileBackup.createBackup(context, out, profile.username, pw)
                if (r is ProfileBackup.Result.Error) {
                    runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
                }
                r
            }
            backupBusy = false
            when (res) {
                is ProfileBackup.Result.Ok -> {
                    val msg = trans(
                        "Backup saved: ${res.mediaCount} media, ${res.settingsCount} settings",
                        "Backup salvato: ${res.mediaCount} media, ${res.settingsCount} impostazioni",
                        "Sauvegarde créée : ${res.mediaCount} médias, ${res.settingsCount} réglages",
                        "Backup gespeichert: ${res.mediaCount} Medien, ${res.settingsCount} Einstellungen",
                        "Copia guardada: ${res.mediaCount} archivos, ${res.settingsCount} ajustes",
                        "Копия сохранена: ${res.mediaCount} медиа, ${res.settingsCount} настроек"
                    )
                    onStatusBanner(msg to false)
                }
                is ProfileBackup.Result.Error -> {
                    onStatusBanner(backupErrorMessage(res.key, trans) to true)
                }
            }
        }
    }

    val openRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            restoreDialogError = null
            pendingRestoreUri = uri
        }
    }

    val avatarFile = ProfileAssetStore.file(context, profile.avatarFile)
    val bannerFile = ProfileAssetStore.file(context, profile.bannerFile)
    val avatarFrame = ProfileFrame.fromKey(profile.frame)

    var showEditInfo by remember { mutableStateOf(false) }
    var showCustomize by remember { mutableStateOf(false) }
    var editName by remember(profile.username, profile.displayName) { mutableStateOf(profile.displayName) }
    var editBio by remember(profile.username, profile.bio) { mutableStateOf(profile.bio) }

    ProfileHome(
        profile = profile,
        avatarFile = avatarFile,
        bannerFile = bannerFile,
        frame = avatarFrame,
        followers = followersCount,
        joined = dateStr,
        accent = accentColor,
        trans = trans,
        busy = backupBusy || restoreBusy,
        status = statusBanner,
        onClose = onClose,
        onFollowers = { showFollowersList = true },
        onEdit = { editName = profile.displayName; editBio = profile.bio; showEditInfo = true },
        onPhotos = { showCustomize = true },
        onBackup = { backupDialogError = null; askBackupPassword = true },
        onRestore = { openRestoreLauncher.launch(arrayOf("*/*")) },
        onSignOut = onSignOut,
        onDelete = { deletePassword = ""; deleteError = false; confirmDelete = true }
    )

    // ── Dialog Edit Info ───────────────────────────────────────────────
    if (showEditInfo) {
        var editError by remember { mutableStateOf<String?>(null) }
        var savingEdit by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!savingEdit) showEditInfo = false },
            containerColor = Color(0xFF17181D),
            title = { Text(trans("Edit Info", "Modifica info", "Modifier", "Bearbeiten", "Editar", "Изменить"), color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProfileTextField(
                        value = editName,
                        onValueChange = { editName = it.take(40); editError = null },
                        label = trans("Name", "Nome", "Nom", "Name", "Nombre", "Имя"),
                        icon = Icons.Default.Badge,
                        modifier = Modifier.fillMaxWidth()
                    )
                    editError?.let { msg ->
                        Text(
                            text = msg,
                            color = Color(0xFFFF8A8A),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                    ProfileTextField(
                        value = editBio, onValueChange = { editBio = it.take(140) },
                        label = trans("Bio", "Bio", "Bio", "Bio", "Bio", "О себе"),
                        icon = Icons.Default.Notes,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !savingEdit,
                    onClick = {
                        val nextDisplay = editName.trim().ifBlank { profile.username }
                        val nextBio = editBio.take(140)
                        val nextKey = nextDisplay.lowercase().replace(Regex("\\s+"), " ")
                        val localTaken = UserProfiles.listProfiles(context).any {
                            it.username != profile.username &&
                                it.displayName.trim().lowercase().replace(Regex("\\s+"), " ") == nextKey
                        }
                        if (localTaken) {
                            editError = trans(
                                "That name is already taken",
                                "Nome già in uso",
                                "Ce nom est déjà pris",
                                "Dieser Name ist bereits vergeben",
                                "Ese nombre ya está en uso",
                                "Это имя уже занято"
                            )
                            return@TextButton
                        }
                        val previewUpdated = profile.copy(displayName = nextDisplay, bio = nextBio)
                        savingEdit = true
                        editError = null
                        scope.launch {
                            val syncRes = withContext(Dispatchers.IO) {
                                ChatIdentity.syncProfileFields(context, previewUpdated)
                            }
                            savingEdit = false
                            val err = syncRes.exceptionOrNull()
                            if (err != null && err.message.orEmpty().contains("display_name_taken", ignoreCase = true)) {
                                editError = trans(
                                    "That name is already taken",
                                    "Nome già in uso",
                                    "Ce nom est déjà pris",
                                    "Dieser Name ist bereits vergeben",
                                    "Ese nombre ya está en uso",
                                    "Это имя уже занято"
                                )
                                return@launch
                            }
                            UserProfiles.updateProfile(context, profile.username, nextDisplay, nextBio, profile.avatarEmoji, profile.avatarColorArgb)
                            showEditInfo = false
                            UserProfiles.getActiveProfile(context)?.let { updated ->
                                onProfileUpdated(updated)
                            }
                        }
                    }
                ) { Text(trans("Save", "Salva", "Enregistrer", "Speichern", "Guardar", "Сохранить"), color = accentColor, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(enabled = !savingEdit, onClick = { showEditInfo = false }) {
                    Text(trans("Cancel", "Annulla", "Annuler", "Abbrechen", "Cancelar", "Отмена"), color = Color.White.copy(alpha = 0.7f))
                }
            }
        )
    }

    // ── Dialog personalizzazione (foto, banner, cornice) ──────────────
    if (showCustomize) {
        ProfileCustomizeDialog(
            profile = profile,
            accentColor = accentColor,
            trans = trans,
            onDismiss = { showCustomize = false },
            onUpdated = { updated ->
                scope.launch(Dispatchers.IO) { runCatching { ChatIdentity.syncProfileFields(context, updated) } }
                onProfileUpdated(updated)
            }
        )
    }

    if (askBackupPassword) {
        BackupPasswordDialog(
            title = trans("Export backup", "Esporta backup", "Exporter la sauvegarde", "Backup exportieren", "Exportar copia", "Экспорт копии"),
            description = trans(
                "Confirm your password to encrypt the .cxpb archive, then choose where to save it.",
                "Conferma la tua password per cifrare l'archivio .cxpb, poi scegli dove salvarlo.",
                "Confirmez votre mot de passe pour chiffrer l'archive .cxpb, puis choisissez où l'enregistrer.",
                "Bestätige dein Passwort zum Verschlüsseln der .cxpb-Datei und wähle den Speicherort.",
                "Confirma tu contraseña para cifrar el archivo .cxpb y elige dónde guardarlo.",
                "Подтвердите пароль для шифрования файла .cxpb и выберите место сохранения."
            ),
            confirmLabel = trans("Continue", "Continua", "Continuer", "Weiter", "Continuar", "Продолжить"),
            accentColor = accentColor,
            busy = backupBusy,
            errorText = backupDialogError,
            trans = trans,
            onDismiss = {
                if (!backupBusy) {
                    askBackupPassword = false
                    backupDialogError = null
                }
            },
            onConfirm = { pw ->
                backupDialogError = null
                backupBusy = true
                scope.launch {
                    val valid = withContext(Dispatchers.Default) {
                        UserProfiles.verifyPassword(context, profile.username, pw)
                    }
                    backupBusy = false
                    if (valid) {
                        askBackupPassword = false
                        pendingBackupPassword = pw
                        createBackupLauncher.launch("cameraxp_${profile.username}.cxpb")
                    } else {
                        backupDialogError = trans(
                            "Incorrect password",
                            "Password errata",
                            "Mot de passe incorrect",
                            "Falsches Passwort",
                            "Contraseña incorrecta",
                            "Неверный пароль"
                        )
                    }
                }
            }
        )
    }

    pendingRestoreUri?.let { uri ->
        BackupPasswordDialog(
            title = trans("Restore backup", "Ripristina backup", "Restaurer la sauvegarde", "Backup wiederherstellen", "Restaurar copia", "Восстановить копию"),
            description = trans(
                "Enter the password used to protect this .cxpb backup.",
                "Inserisci la password usata per proteggere questo backup .cxpb.",
                "Entrez le mot de passe protégeant cette sauvegarde .cxpb.",
                "Gib das Passwort für dieses .cxpb-Backup ein.",
                "Ingresa la contraseña que protege esta copia .cxpb.",
                "Введите пароль от этой резервной копии .cxpb."
            ),
            confirmLabel = trans("Restore", "Ripristina", "Restaurer", "Wiederherstellen", "Restaurar", "Восстановить"),
            accentColor = accentColor,
            busy = restoreBusy,
            errorText = restoreDialogError,
            trans = trans,
            onDismiss = {
                if (!restoreBusy) {
                    pendingRestoreUri = null
                    restoreDialogError = null
                }
            },
            onConfirm = { pw ->
                restoreDialogError = null
                restoreBusy = true
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        val stream = context.contentResolver.openInputStream(uri)
                            ?: return@withContext ProfileBackup.Result.Error("io")
                        ProfileBackup.restoreBackup(context, stream, pw)
                    }
                    restoreBusy = false
                    when (res) {
                        is ProfileBackup.Result.Ok -> {
                            pendingRestoreUri = null
                            val restored = withContext(Dispatchers.IO) {
                                val local = UserProfiles.getActiveProfile(context)
                                if (local != null) {
                                    runCatching { ChatIdentity.onLocalSignIn(context, local, pw) }
                                }
                                local
                            }
                            val msg = trans(
                                "Restored: ${res.mediaCount} media, ${res.settingsCount} settings",
                                "Ripristinati: ${res.mediaCount} media, ${res.settingsCount} impostazioni",
                                "Restauré : ${res.mediaCount} médias, ${res.settingsCount} réglages",
                                "Wiederhergestellt: ${res.mediaCount} Medien, ${res.settingsCount} Einstellungen",
                                "Restaurados: ${res.mediaCount} archivos, ${res.settingsCount} ajustes",
                                "Восстановлено: ${res.mediaCount} медиа, ${res.settingsCount} настроек"
                            )
                            onStatusBanner(msg to false)
                            onRestored(restored)
                        }
                        is ProfileBackup.Result.Error -> {
                            restoreDialogError = backupErrorMessage(res.key, trans)
                        }
                    }
                }
            }
        )
    }

    if (showFollowersList) {
        ChatFriendsDialog(
            friends = acceptedFriends,
            accentColor = accentColor,
            trans = trans,
            onOpenFriend = { entry ->
                showFollowersList = false
                val targetChat = if (demoMode) {
                    StudioDemoChat.openChatWithFriend(entry)
                } else {
                    chatVm.openChatWithFriend(entry)
                }
                targetChat?.let(onOpenFriendChat)
            },
            onOpenChatTab = {
                showFollowersList = false
                onOpenChatTab()
            },
            onDismiss = { showFollowersList = false }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = {
                if (!deleting) {
                    confirmDelete = false
                    deletePassword = ""
                    deleteError = false
                }
            },
            containerColor = Color(0xFF17181D),
            title = { Text(trans("Delete profile?", "Eliminare il profilo?", "Supprimer le profil ?", "Profil löschen?", "¿Eliminar perfil?", "Удалить профиль?"), color = Color.White) },
            text = {
                Column {
                    Text(
                        trans("This can't be undone. Enter your password to confirm.", "Operazione irreversibile. Inserisci la password per confermare.", "Action irréversible. Entrez votre mot de passe.", "Nicht rückgängig zu machen. Passwort eingeben.", "No se puede deshacer. Ingresa tu contraseña.", "Необратимо. Введите пароль для подтверждения."),
                        color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    ProfileTextField(
                        value = deletePassword,
                        onValueChange = { deletePassword = it; deleteError = false },
                        label = trans("Password", "Password", "Mot de passe", "Passwort", "Contraseña", "Пароль"),
                        icon = Icons.Default.Lock,
                        isPassword = true,
                        modifier = Modifier.testTag("profile_delete_password_input")
                    )
                    if (deleteError) {
                        Spacer(Modifier.height(6.dp))
                        Text(trans("Incorrect password", "Password errata", "Mot de passe incorrect", "Falsches Passwort", "Contraseña incorrecta", "Неверный пароль"), color = Color(0xFFFF6B6B), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !deleting,
                    onClick = {
                        deleting = true
                        val pw = deletePassword
                        scope.launch {
                            val ok = withContext(Dispatchers.Default) {
                                UserProfiles.deleteProfile(context, profile.username, pw)
                            }
                            deleting = false
                            if (ok) {
                                deletePassword = ""
                                confirmDelete = false
                                onDeleted()
                            } else {
                                deleteError = true
                            }
                        }
                    },
                    modifier = Modifier.testTag("profile_delete_confirm_button")
                ) { Text(trans("Delete", "Elimina", "Supprimer", "Löschen", "Eliminar", "Удалить"), color = Color(0xFFFF6B6B), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(
                    enabled = !deleting,
                    onClick = {
                        confirmDelete = false
                        deletePassword = ""
                        deleteError = false
                    }
                ) {
                    Text(trans("Cancel", "Annulla", "Annuler", "Abbrechen", "Cancelar", "Отмена"), color = Color.White.copy(alpha = 0.7f))
                }
            }
        )
    }
}

// ─────────────────────────── Tab Chat Community ───────────────────────────

@Composable
private fun ProfileChatView(
    accentColor: Color,
    trans: (String, String, String, String, String, String) -> String
) {
    val context = LocalContext.current
    val isLightAccent = (0.299f * accentColor.red + 0.587f * accentColor.green + 0.114f * accentColor.blue) > 0.5f
    val onAccentColor = if (isLightAccent) Color.Black else Color.White

    fun openCommunityLink(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(
                context,
                trans(
                    "Unable to open link",
                    "Impossibile aprire il link",
                    "Impossible d'ouvrir le lien",
                    "Link konnte nicht geöffnet werden",
                    "No se pudo abrir el enlace",
                    "Не удалось открыть ссылку"
                ),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 8.dp, bottom = 108.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ProfileXpCard(Modifier.fillMaxWidth(0.94f)) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.15f), CircleShape)
                        .border(1.5.dp, accentColor.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ChatBubbleOutline,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Text(
                    text = trans(
                        "cameraXP Community Chat",
                        "Chat community cameraXP",
                        "Chat communauté cameraXP",
                        "cameraXP Community-Chat",
                        "Chat de la comunidad cameraXP",
                        "Чат сообщества cameraXP"
                    ),
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = trans(
                        "Join the official Telegram group to share shots, feedback and updates.",
                        "Unisciti al gruppo Telegram ufficiale per condividere scatti, feedback e novità.",
                        "Rejoignez le groupe Telegram officiel pour partager photos, avis et nouveautés.",
                        "Tritt der offiziellen Telegram-Gruppe bei, um Fotos, Feedback und Updates zu teilen.",
                        "Únete al grupo oficial de Telegram para compartir fotos, comentarios y novedades.",
                        "Присоединяйтесь к официальной группе Telegram, чтобы делиться фото, отзывами и новостями."
                    ),
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(50))
                        .background(accentColor, RoundedCornerShape(50))
                        .testTag("profile_chat_open_telegram_button")
                        .bounceClick { openCommunityLink("https://t.me/cameraxpapp") },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Send,
                            contentDescription = null,
                            tint = onAccentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = trans(
                                "Open Telegram Chat",
                                "Apri chat Telegram",
                                "Ouvrir le chat Telegram",
                                "Telegram-Chat öffnen",
                                "Abrir chat de Telegram",
                                "Открыть чат Telegram"
                            ),
                            color = onAccentColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        ProfileXpCard(Modifier.fillMaxWidth(0.94f)) {
            Column {
                Text(
                    text = trans(
                        "Official channels",
                        "Canali ufficiali",
                        "Chaînes officielles",
                        "Offizielle Kanäle",
                        "Canales oficiales",
                        "Официальные каналы"
                    ),
                    color = accentColor.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp)
                )
                ProfileMenuRow(
                    icon = Icons.Default.Send,
                    label = "Telegram • t.me/cameraxpapp",
                    accentColor = accentColor,
                    modifier = Modifier.testTag("profile_chat_telegram_row")
                ) {
                    openCommunityLink("https://t.me/cameraxpapp")
                }
                ProfileDivider()
                ProfileMenuRow(
                    icon = Icons.Default.Public,
                    label = "TikTok • @cameraxp_official",
                    accentColor = accentColor,
                    modifier = Modifier.testTag("profile_chat_tiktok_official_row")
                ) {
                    openCommunityLink("https://www.tiktok.com/@cameraxp_official")
                }
                ProfileDivider()
                ProfileMenuRow(
                    icon = Icons.Default.Public,
                    label = "TikTok • @pedrotech33",
                    accentColor = accentColor,
                    modifier = Modifier.testTag("profile_chat_tiktok_creator_row")
                ) {
                    openCommunityLink("https://www.tiktok.com/@pedrotech33")
                }
            }
        }
    }
}

// ─────────────────────────── Componenti stile cameraXP ───────────────────────────

private fun profileGlassRim(): Brush = Brush.linearGradient(
    listOf(
        Color.White.copy(alpha = 0.58f),
        Color.White.copy(alpha = 0.08f),
        Color.White.copy(alpha = 0.03f),
        Color.White.copy(alpha = 0.28f)
    )
)

@Composable
private fun ProfileFloatingBottomBar(
    selectedTab: Int,
    accentColor: Color,
    profile: UserProfile?,
    avatarBitmap: ImageBitmap?,
    avatarFile: File?,
    backdrop: Backdrop?,
    trans: (String, String, String, String, String, String) -> String,
    onChatClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onProfileClick: () -> Unit
) {
    val barShape = CircleShape
    val inset = 5.dp
    var dragDp by remember { mutableStateOf<Dp?>(null) }
    var dragIndex by remember { mutableStateOf<Int?>(null) }
    val curIdx by rememberUpdatedState(selectedTab.coerceIn(0, 2))
    val onChatNow by rememberUpdatedState(onChatClick)
    val onSettingsNow by rememberUpdatedState(onSettingsClick)
    val onProfileNow by rememberUpdatedState(onProfileClick)

    val activeIdx = dragIndex ?: curIdx

    val useGlass = !PerfTier.lowEnd
    val labelsBackdrop = rememberLayerBackdrop()

    BoxWithConstraints(
        modifier = Modifier
            .widthIn(max = 360.dp)
            .fillMaxWidth(0.92f)
            .height(64.dp)
    ) {
        val slotW = ((maxWidth - inset * 2) / 3f).coerceAtLeast(1.dp)
        val slotH = (maxHeight - inset * 2).coerceAtLeast(1.dp)
        val slotWNow by rememberUpdatedState(slotW)
        val targetX = dragDp
            ?.let { (it - inset - slotW / 2f).coerceIn(0.dp, slotW * 2) }
            ?: (slotW * activeIdx)
        val lensX by animateDpAsState(
            targetValue = targetX,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
            label = "profile_nav_lens_x"
        )
        val moving = lensX != targetX || dragDp != null
        val lensScale by animateFloatAsState(
            targetValue = if (dragDp != null) 1.08f else 1f,
            animationSpec = spring(dampingRatio = 0.62f, stiffness = 380f),
            label = "profile_nav_lens_scale"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    fun indexAt(xPx: Float): Int {
                        val rel = xPx.toDp() - inset
                        return (rel / slotWNow).toInt().coerceIn(0, 2)
                    }
                    detectHorizontalDragGestures(
                        onDragStart = { off ->
                            dragDp = off.x.toDp()
                            val idx = indexAt(off.x)
                            dragIndex = idx
                            if (idx == 0 && curIdx != 0) onChatNow()
                            if (idx == 2 && curIdx != 2) onProfileNow()
                        },
                        onDragCancel = {
                            dragDp = null
                            dragIndex = null
                        },
                        onDragEnd = {
                            val releaseIdx = dragIndex
                            dragDp = null
                            dragIndex = null
                            when (releaseIdx) {
                                0 -> onChatNow()
                                1 -> onSettingsNow()
                                2 -> onProfileNow()
                            }
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragDp = change.position.x.toDp()
                            val idx = indexAt(change.position.x)
                            if (idx != dragIndex) {
                                dragIndex = idx
                                // Switch Chat <-> Profile live; wait for release before closing to Settings
                                if (idx == 0 && curIdx != 0) onChatNow()
                                if (idx == 2 && curIdx != 2) onProfileNow()
                            }
                        }
                    )
                }
        ) {
            // Recorded layer: outer glass capsule (sampling screen backdrop) + nav items
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (useGlass) Modifier.layerBackdrop(labelsBackdrop) else Modifier)
                    .liquidGlass(
                        shape = barShape,
                        refractionHeight = 20.dp,
                        refractionAmount = 36.dp,
                        blurRadius = 0.dp,
                        tint = Color.White.copy(alpha = 0.05f),
                        hasDepthEffect = true,
                        backdrop = backdrop
                    )
                    .border(1.dp, profileGlassRim(), barShape)
                    .padding(inset)
            ) {
                if (!useGlass) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                translationX = lensX.toPx()
                                scaleX = lensScale
                                scaleY = lensScale
                            }
                            .size(slotW, slotH)
                            .background(Color.White.copy(alpha = 0.12f), CircleShape)
                            .border(1.dp, profileGlassRim(), CircleShape)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                // Tab 0: Chat
                ProfileBottomNavItem(
                    label = trans("Chat", "Chat", "Chat", "Chat", "Chat", "Чат"),
                    selected = activeIdx == 0,
                    accentColor = accentColor,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("profile_nav_chat"),
                    onClick = onChatClick
                ) {
                    Icon(
                        imageVector = Icons.Default.ChatBubbleOutline,
                        contentDescription = trans("Chat", "Chat", "Chat", "Chat", "Chat", "Чат"),
                        tint = if (activeIdx == 0) accentColor else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(21.dp)
                    )
                }

                // Tab 1: Settings
                ProfileBottomNavItem(
                    label = trans("Settings", "Impostazioni", "Réglages", "Einstellungen", "Ajustes", "Настройки"),
                    selected = activeIdx == 1,
                    accentColor = accentColor,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("profile_nav_settings"),
                    onClick = onSettingsClick
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = trans("Settings", "Impostazioni", "Réglages", "Einstellungen", "Ajustes", "Настройки"),
                        tint = if (activeIdx == 1) accentColor else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(21.dp)
                    )
                }

                // Tab 2: Profile
                ProfileBottomNavItem(
                    label = trans("Profile", "Profilo", "Profil", "Profil", "Perfil", "Профиль"),
                    selected = activeIdx == 2,
                    accentColor = accentColor,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("profile_nav_profile"),
                    onClick = onProfileClick
                ) {
                    Box(
                        modifier = Modifier
                            .size(23.dp)
                            .clip(CircleShape)
                            .background(
                                if (profile != null) Color(profile.avatarColorArgb) else accentColor.copy(alpha = 0.2f),
                                CircleShape
                            )
                            .border(
                                1.dp,
                                if (activeIdx == 2) accentColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.35f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            profile != null && avatarFile != null -> {
                                ProfileAvatar(
                                    size = 23.dp,
                                    colorArgb = profile.avatarColorArgb,
                                    emoji = profile.avatarEmoji,
                                    photo = avatarFile,
                                    frame = ProfileFrame.NONE
                                )
                            }
                            profile != null && avatarBitmap != null -> {
                                Image(
                                    bitmap = avatarBitmap,
                                    contentDescription = "Profile",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            profile != null && profile.avatarEmoji.isNotBlank() -> {
                                Text(profile.avatarEmoji, fontSize = 13.sp)
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = "Profile",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
            }

            if (useGlass) {
                // Refracting Liquid Glass lens ON TOP of capsule + icons/labels/avatar; no pointer modifiers so taps pass through
                Box(
                    modifier = Modifier
                        .padding(inset)
                        .graphicsLayer {
                            translationX = lensX.toPx()
                            scaleX = lensScale
                            scaleY = lensScale
                        }
                        .size(slotW, slotH)
                        .liquidGlassThumb(
                            pressed = moving,
                            backdrop = labelsBackdrop,
                            shape = CircleShape
                        )
                        .border(1.dp, profileGlassRim(), CircleShape)
                )
            }
        }
    }
}

@Composable
private fun ProfileBottomNavItem(
    label: String,
    selected: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .clip(CircleShape)
            .bounceClick(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        icon()
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = if (selected) accentColor else Color.White.copy(alpha = 0.80f),
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProfileXpCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF181B24), Color(0xFF101218))
                ),
                shape
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.05f))
                ),
                shape = shape
            ),
        content = content
    )
}

@Composable
private fun ProfileDivider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(Color.White.copy(alpha = 0.08f))
    )
}

@Composable
private fun ProfileActionTile(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1A1D26), Color(0xFF11131A))
                ),
                shape
            )
            .border(1.dp, accentColor.copy(alpha = 0.26f), shape)
            .bounceClick(enabled = enabled, onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(7.dp))
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier
            .fillMaxWidth()
            .bounceClick(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.30f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
internal fun OgBadge() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFFFFD54F), Color(0xFFFF8F00))
                )
            )
            .border(0.8.dp, Color(0xFFFFF3B0).copy(alpha = 0.7f), RoundedCornerShape(6.dp))
            .testTag("profile_og_badge")
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "OG",
            color = Color.Black,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp
        )
    }
}

@Composable
internal fun OwnerBadge() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFFE11D48), Color(0xFF9333EA), Color(0xFF4F46E5))
                )
            )
            .border(0.5.dp, Color(0xFFFDA4AF).copy(alpha = 0.62f), RoundedCornerShape(6.dp))
            .testTag("profile_badge_owner")
            .padding(horizontal = 6.dp, vertical = 1.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "OWNER",
            color = Color.White,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
internal fun ProfileBadgeChip(badge: ProfileBadge) {
    when (badge) {
        ProfileBadge.NONE -> Unit
        ProfileBadge.OWNER -> OwnerBadge()
        ProfileBadge.OG -> OgBadge()
        ProfileBadge.MOON_CAT -> {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF1F2436))
                    .border(0.8.dp, Color(0xFF9EA9D6).copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                    .testTag("profile_badge_moon_cat")
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "MOON",
                    color = Color(0xFFD7DDF7),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp
                )
            }
        }
        ProfileBadge.XMAS -> {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF2B1215))
                    .border(0.8.dp, Color(0xFFE05252).copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                    .testTag("profile_badge_xmas")
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "XMAS",
                    color = Color(0xFFFFC1C1),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp
                )
            }
        }
    }
}

// ─────────────────────────── Layout profilo: componenti ───────────────────────────

@Composable
private fun ProfileSectionLabel(text: String, tint: Color = Color.White.copy(alpha = 0.45f)) {
    Text(
        text = text.uppercase(),
        color = tint,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.1.sp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 6.dp, bottom = 8.dp)
    )
}

@Composable
private fun ProfileInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    accentColor: Color,
    muted: Boolean = false
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(accentColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = Color.White.copy(alpha = 0.50f), fontSize = 12.sp)
            Spacer(Modifier.height(2.dp))
            Text(
                value,
                color = if (muted) Color.White.copy(alpha = 0.35f) else Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ProfileQuickAction(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.09f), shape)
            .bounceClick(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
