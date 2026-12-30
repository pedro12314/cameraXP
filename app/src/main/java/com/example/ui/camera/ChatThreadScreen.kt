package com.example.ui.camera

// =============================================================================
//  SCHERMATA CONVERSAZIONE 1-A-1 SICURA (100% Firestore Base64):
//   - Foto normali lette da Firestore (JPEG Base64 compresso, cache volatile RAM)
//   - Foto "1 visual" con transazione claim-once, FLAG_SECURE, zero cache, zero
//     tasti salva/condividi e cancellazione Base64 da Firestore alla chiusura
//   - Menu blocco utente
// =============================================================================

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LooksOne
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.ui.motion.bounceClick
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatThreadScreen(
    chat: ChatSummary,
    accentColor: Color,
    trans: Trans6,
    onBack: () -> Unit,
    vm: ChatThreadViewModel = viewModel()
) {
    val context = LocalContext.current
    val demoMode = remember(chat.chatId) { StudioDemoChat.isDemoChatId(chat.chatId) }
    val demoSt by StudioDemoChat.state.collectAsState()
    val myUid = remember(demoMode) {
        if (demoMode) StudioDemoChat.MY_UID else ChatIdentity.currentUid().orEmpty()
    }
    val st by vm.state.collectAsState()
    val onAccent = if (accentColor.luminance() > 0.55f) Color.Black else Color.White

    val effectiveMessages = if (demoMode) demoSt.messagesByChat[chat.chatId].orEmpty() else st.messages
    val effectiveSharedFeed = remember(demoMode, effectiveMessages, st.sharedFeed) {
        if (demoMode) {
            effectiveMessages
                .filter { it.type == MessageType.PHOTO_NORMAL && (it.imageBase64.isNotBlank() || it.photoUrl.isNotBlank()) }
                .sortedByDescending { it.createdAtMs }
        } else {
            st.sharedFeed
        }
    }
    val effectiveOnce = if (demoMode) demoSt.once else st.once
    val effectiveUploading = if (demoMode) demoSt.uploadingPhoto else st.uploadingPhoto
    val effectiveCanWrite = demoMode || st.canWrite
    val effectiveError = if (demoMode) demoSt.error else st.error
    val effectiveInfoKey = if (demoMode) demoSt.threadInfoMessageKey else st.infoMessageKey

    var draftText by remember { mutableStateOf("") }
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var normalViewerMsg by remember { mutableStateOf<ChatMessage?>(null) }
    var showSharedFeed by remember { mutableStateOf(false) }
    var showCustomize by remember { mutableStateOf(false) }
    val bubbleStyle = rememberBubbleStyle(chat.chatId, accentColor)
    var showBlockConfirm by remember { mutableStateOf(false) }

    if (showCustomize) {
        ChatCustomizeSheet(chat.chatId, accentColor, trans) { showCustomize = false }
    }
    val listState = rememberLazyListState()
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    LaunchedEffect(chat.chatId, myUid, chat.peerUid, demoMode) {
        if (demoMode) {
            StudioDemoChat.ensureSeeded()
        } else {
            vm.bind(chat.chatId, myUid, chat.peerUid)
        }
    }

    LaunchedEffect(effectiveMessages.size) {
        if (effectiveMessages.isNotEmpty()) {
            listState.animateScrollToItem(effectiveMessages.lastIndex)
        }
    }

    val staleViewOnceIds by remember(effectiveMessages, myUid, demoMode) {
        derivedStateOf {
            if (demoMode || myUid.isBlank()) emptyList()
            else effectiveMessages.mapNotNull { msg ->
                if (msg.type == MessageType.PHOTO_VIEW_ONCE &&
                    msg.claimedBy == myUid &&
                    msg.imageBase64.isNotBlank()
                ) msg.id else null
            }
        }
    }

    LaunchedEffect(staleViewOnceIds, effectiveOnce) {
        if (staleViewOnceIds.isEmpty() || effectiveOnce !is OnceViewState.Hidden) return@LaunchedEffect
        staleViewOnceIds.forEach { msgId ->
            vm.wipeStaleViewOnce(chat.chatId, msgId, myUid)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingPhotoUri = uri
        }
    }

    val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomClearance = maxOf(imeBottom, navBottom) + 8.dp // niente più barra Chat/Impostazioni/Profilo

    val composerBackdrop = rememberLayerBackdrop()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = bottomClearance)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(composerBackdrop)
        ) {
        // Header conversazione compatto frosted glass (0.5dp rim, singolo rigo nome + badge)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 6.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xD6181B24),
                            Color(0xCC12151C)
                        )
                    )
                )
                .border(0.5.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("chat_thread_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = trans("Back", "Indietro", "Retour", "Zurück", "Atrás", "Назад"),
                        tint = Color(0xFFF8FAFC),
                        modifier = Modifier.size(20.dp)
                    )
                }
                // Avatar con pallino online + nome & badge OWNER su una sola riga
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .testTag("chat_thread_peer_profile")
                        .clickable {
                            chat.peer?.let { peer ->
                                ProfileLinks.open(
                                    ProfileRequest(
                                        user = peer,
                                        accent = accentColor,
                                        onShared = { showSharedFeed = true },
                                        onBlock = { showBlockConfirm = true }
                                    )
                                )
                            }
                        }
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(36.dp)) {
                        AvatarBubble(
                            user = chat.peer,
                            fallbackLabel = chat.peerUid,
                            size = 36.dp,
                            accentColor = accentColor,
                            openProfile = false
                        )
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(Color(0xFF22C55E))
                                .border(1.5.dp, Color(0xFF141720), CircleShape)
                        )
                    }
                    Spacer(Modifier.width(9.dp))
                    Column(Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = chat.peer?.displayName ?: chat.peerUid,
                                color = Color(0xFFF8FAFC),
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isOwnerUsername(chat.peer?.username)) {
                                ProfileBadgeChip(ProfileBadge.OWNER)
                            }
                        }
                        val handle = chat.peer?.let { "@${it.username}" }.orEmpty()
                        if (handle.isNotEmpty()) {
                            Text(
                                text = handle,
                                color = Color(0x99F8FAFC),
                                fontSize = 11.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                // Azioni essenziali: galleria condivisa, overflow
                IconButton(
                    onClick = { showSharedFeed = true },
                    modifier = Modifier.testTag("chat_shared_feed_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = trans("Shared feed", "Feed condiviso", "Album partagé", "Geteilter Feed", "Feed compartido", "Общий альбом"),
                            tint = if (effectiveSharedFeed.isNotEmpty()) accentColor else Color(0xCCF8FAFC),
                            modifier = Modifier.size(19.dp)
                        )
                        if (effectiveSharedFeed.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 6.dp, y = (-5).dp)
                                    .clip(CircleShape)
                                    .background(Color(0xD91E222B))
                                    .border(0.5.dp, accentColor.copy(alpha = 0.55f), CircleShape)
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = effectiveSharedFeed.size.toString(),
                                    color = accentColor,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
                IconButton(
                    onClick = { showCustomize = true },
                    modifier = Modifier.testTag("chat_thread_more_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = trans("Customize chat", "Personalizza chat", "Personnaliser", "Chat anpassen", "Personalizar chat", "Настроить чат"),
                        tint = Color(0xCCF8FAFC),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // Lista messaggi con clustering iMessage (4.dp nello stesso gruppo, 10.dp tra mittenti diversi)
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 6.dp, bottom = 74.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            itemsIndexed(effectiveMessages, key = { _, m -> m.id }) { idx, msg ->
                val isMine = msg.senderUid == myUid
                val prev = effectiveMessages.getOrNull(idx - 1)
                val next = effectiveMessages.getOrNull(idx + 1)
                val hasOpenedBreak = msg.type == MessageType.PHOTO_VIEW_ONCE &&
                    (msg.claimedAtMs > 0L || msg.openedBy.isNotEmpty())
                val nextHasOpenedBreak = next != null && next.type == MessageType.PHOTO_VIEW_ONCE &&
                    (next.claimedAtMs > 0L || next.openedBy.isNotEmpty())
                val isFirstInGroup = prev == null || prev.senderUid != msg.senderUid || hasOpenedBreak
                val isLastInGroup = next == null || next.senderUid != msg.senderUid || nextHasOpenedBreak

                MessageBubbleRow(
                    message = msg,
                    isMine = isMine,
                    isFirstInGroup = isFirstInGroup,
                    isLastInGroup = isLastInGroup,
                    addTopGroupGap = isFirstInGroup && idx > 0 && !hasOpenedBreak,
                    myUid = myUid,
                    accentColor = accentColor,
                    style = bubbleStyle,
                    timeFmt = timeFmt,
                    trans = trans,
                    onOpenNormalPhoto = { m -> normalViewerMsg = m },
                    onOpenViewOncePhoto = { m ->
                        if (demoMode) {
                            StudioDemoChat.openViewOnce(chat.chatId, m)
                        } else {
                            vm.openViewOncePhoto(chat.chatId, m, myUid)
                        }
                    }
                )
            }
        }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
        // Indicatore upload o messaggi stato/errore
        if (effectiveUploading) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    color = accentColor,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = trans("Sending photo...", "Invio foto...", "Envoi photo...", "Foto wird gesendet...", "Enviando foto...", "Отправка фото..."),
                    color = accentColor,
                    fontSize = 12.sp
                )
            }
        }
        if (effectiveError != null || effectiveInfoKey != null) {
            val isErr = effectiveError != null
            val bannerText = when {
                effectiveError == "rate_limited" -> trans(
                    "Slow down a moment before sending again",
                    "Attendi un attimo prima di inviare di nuovo",
                    "Patientez un instant avant de renvoyer",
                    "Bitte warte kurz vor dem nächsten Senden",
                    "Espera un momento antes de volver a enviar",
                    "Подождите немного перед следующей отправкой"
                )
                effectiveError == "content_blocked" -> trans(
                    "Photo blocked: 18+ or illegal content is not allowed.",
                    "Foto bloccata: contenuti 18+ o illegali non sono consentiti.",
                    "Photo bloquée : contenu 18+ ou illégal interdit.",
                    "Foto blockiert: 18+- oder illegale Inhalte sind nicht erlaubt.",
                    "Foto bloqueada: no se permite contenido +18 o ilegal.",
                    "Фото заблокировано: контент 18+ и незаконный контент запрещены."
                )
                effectiveError == "not_friends" -> trans(
                    "You must be friends to send messages.",
                    "Devi essere amico per scrivere in questa chat.",
                    "Vous devez être amis pour écrire.",
                    "Ihr müsst befreundet sein, um zu schreiben.",
                    "Debéis ser amigos para escribir.",
                    "Нужно быть друзьями, чтобы писать."
                )
                effectiveError == "moderation_unavailable" -> trans(
                    "Safety check unavailable. Try again later.",
                    "Controllo sicurezza non disponibile. Riprova tra poco.",
                    "Vérification indisponible. Réessayez plus tard.",
                    "Sicherheitsprüfung nicht verfügbar. Später erneut versuchen.",
                    "Verificación de seguridad no disponible. Inténtalo más tarde.",
                    "Проверка безопасности недоступна. Повторите позже."
                )
                effectiveError == "invalid_format" || effectiveError == "decode_failed" -> trans(
                    "Unsupported image format. Use JPEG, PNG, or WebP.",
                    "Formato immagine non supportato. Usa JPEG, PNG o WebP.",
                    "Format d'image non pris en charge. Utilisez JPEG, PNG ou WebP.",
                    "Bildformat nicht unterstützt. Bitte JPEG, PNG oder WebP nutzen.",
                    "Formato de imagen no compatible. Usa JPEG, PNG o WebP.",
                    "Неподдерживаемый формат. Используйте JPEG, PNG или WebP."
                )
                effectiveError == "image_too_large" -> trans(
                    "Image is too large (max 10 MB).",
                    "Immagine troppo pesante (max 10 MB).",
                    "Image trop volumineuse (10 Mo max).",
                    "Bild ist zu groß (max. 10 MB).",
                    "La imagen es demasiado grande (máx. 10 MB).",
                    "Изображение слишком большое (макс. 10 МБ)."
                )
                effectiveError == "invalid_dimensions" -> trans(
                    "Image dimensions are not supported.",
                    "Dimensioni dell'immagine non valide.",
                    "Dimensions de l'image non valides.",
                    "Bildabmessungen werden nicht unterstützt.",
                    "Las dimensiones de la imagen no son válidas.",
                    "Недопустимые размеры изображения."
                )
                else -> effectiveError.orEmpty()
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isErr) Color(0xFFFF6B6B).copy(alpha = 0.14f) else accentColor.copy(alpha = 0.14f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bannerText,
                    color = if (isErr) Color(0xFFFF8A8A) else accentColor,
                    fontSize = 11.5.sp,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { if (demoMode) StudioDemoChat.clearMessages() else vm.clearBanner() },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(14.dp))
                }
            }
        }

        // Barra composizione messaggio
        ChatComposer(
            text = draftText,
            onTextChange = { draftText = it },
            canSend = effectiveCanWrite && draftText.isNotBlank() && (demoMode || !st.sending) && myUid.isNotBlank(),
            enabled = !effectiveUploading && effectiveCanWrite,
            accent = accentColor,
            trans = trans,
            backdrop = composerBackdrop,
            placeholder = if (!effectiveCanWrite) {
                trans(
                    "Only friends can message",
                    "Solo amici possono scrivere",
                    "Seuls les amis peuvent écrire",
                    "Nur Freunde können schreiben",
                    "Solo amigos pueden escribir",
                    "Писать могут только друзья"
                )
            } else null,
            onGallery = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onPhotoTaken = { pendingPhotoUri = it },
            onSend = {
                if (effectiveCanWrite) {
                    if (demoMode) StudioDemoChat.sendText(chat.chatId, draftText) else vm.sendText(chat.chatId, myUid, draftText)
                    draftText = ""
                }
            }
        )
        }
    }

    // Dialog scelta invio foto: Normale (Feed) vs 1 Visual
    pendingPhotoUri?.let { uri ->
        AttachPhotoDialog(
            accentColor = accentColor,
            trans = trans,
            onDismiss = { pendingPhotoUri = null },
            onChooseNormal = {
                pendingPhotoUri = null
                if (demoMode) {
                    StudioDemoChat.sendPhoto(context, chat.chatId, uri, viewOnce = false)
                } else if (myUid.isNotBlank()) {
                    vm.sendPhoto(context, chat.chatId, myUid, uri, viewOnce = false)
                }
            },
            onChooseViewOnce = {
                pendingPhotoUri = null
                if (demoMode) {
                    StudioDemoChat.sendPhoto(context, chat.chatId, uri, viewOnce = true)
                } else if (myUid.isNotBlank()) {
                    vm.sendPhoto(context, chat.chatId, myUid, uri, viewOnce = true)
                }
            }
        )
    }

    // Viewer foto normale (Storage getBytes autenticato + fallback legacy url)
    normalViewerMsg?.let { msg ->
        NormalPhotoViewerOverlay(
            message = msg,
            trans = trans,
            onDismiss = { normalViewerMsg = null }
        )
    }

    // Viewer foto "1 visual" protetto con FLAG_SECURE, zero cache, zero salvataggio
    if (effectiveOnce !is OnceViewState.Hidden) {
        OnceViewerOverlay(
            state = effectiveOnce,
            accentColor = accentColor,
            trans = trans,
            onDismiss = { if (demoMode) StudioDemoChat.closeViewOnce() else vm.closeViewOnce() }
        )
    }

    // Feed foto condiviso della chat
    if (showSharedFeed) {
        SharedFeedSheet(
            photos = effectiveSharedFeed,
            accentColor = accentColor,
            trans = trans,
            onDismiss = { showSharedFeed = false },
            onPhotoClick = { msg ->
                showSharedFeed = false
                normalViewerMsg = msg
            }
        )
    }

    // Conferma blocco utente
    if (showBlockConfirm) {
        AlertDialog(
            onDismissRequest = { showBlockConfirm = false },
            containerColor = Color(0xFF17181D),
            title = {
                Text(
                    text = trans("Block user?", "Bloccare utente?", "Bloquer l'utilisateur ?", "Nutzer blockieren?", "¿Bloquear usuario?", "Заблокировать?"),
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = trans(
                        "You will no longer see messages or friend requests from this user.",
                        "Non vedrai più messaggi o richieste da questo utente.",
                        "Vous ne verrez plus les messages de cet utilisateur.",
                        "Du siehst keine Nachrichten oder Anfragen mehr von diesem Nutzer.",
                        "Ya no verás mensajes ni solicitudes de este usuario.",
                        "Вы больше не будете получать сообщения от этого пользователя."
                    ),
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBlockConfirm = false
                        if (demoMode && chat.peerUid.isNotBlank()) {
                            StudioDemoChat.blockPeer(chat.peerUid, onBlocked = onBack)
                        } else if (myUid.isNotBlank() && chat.peerUid.isNotBlank()) {
                            vm.blockPeer(myUid, chat.peerUid, onBlocked = onBack)
                        }
                    }
                ) {
                    Text(
                        trans("Block", "Blocca", "Bloquer", "Blockieren", "Bloquear", "Заблокировать"),
                        color = Color(0xFFFF7A7A),
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockConfirm = false }) {
                    Text(trans("Cancel", "Annulla", "Annuler", "Abbrechen", "Cancelar", "Отмена"), color = Color.White.copy(alpha = 0.7f))
                }
            }
        )
    }
}

@Composable
private fun AuthenticatedChatPhoto(
    message: ChatMessage,
    contentDescription: String,
    contentScale: ContentScale,
    modifier: Modifier = Modifier
) {
    if (message.imageBase64.isNotBlank()) {
        val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = message.id, key2 = message.imageBase64) {
            value = SecureImageLoader.loadCachedBitmap("msg_${message.id}", message.imageBase64)
        }
        val image = bmp
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = modifier
            )
        } else {
            Box(
                modifier = modifier.background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = Color.White.copy(alpha = 0.6f),
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    } else if (message.photoUrl.isNotBlank()) {
        AsyncImage(
            model = message.photoUrl,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    }
}

@Composable
private fun MessageBubbleRow(
    message: ChatMessage,
    isMine: Boolean,
    isFirstInGroup: Boolean,
    isLastInGroup: Boolean,
    addTopGroupGap: Boolean,
    myUid: String,
    accentColor: Color,
    style: ResolvedBubbleStyle,
    timeFmt: SimpleDateFormat,
    trans: Trans6,
    onOpenNormalPhoto: (ChatMessage) -> Unit,
    onOpenViewOncePhoto: (ChatMessage) -> Unit
) {
    val showOpenedSeparator = message.type == MessageType.PHOTO_VIEW_ONCE &&
        (message.claimedAtMs > 0L || message.openedBy.isNotEmpty())
    Column(modifier = Modifier.fillMaxWidth().padding(top = if (addTopGroupGap) 6.dp else 0.dp)) {
        if (showOpenedSeparator) {
            val openedTime = if (message.claimedAtMs > 0L) timeFmt.format(Date(message.claimedAtMs)) else null
            val openedLabel = trans("Opened", "Aperta", "Ouverte", "Geöffnet", "Abierta", "Открыто")
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x2ED97706))
                        .border(0.5.dp, Color(0x38FBBF24), RoundedCornerShape(50))
                        .padding(horizontal = 11.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = null,
                        tint = Color(0xFFFBBF24),
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (openedTime != null) "$openedLabel • $openedTime" else openedLabel,
                        color = Color(0xFFFBBF24),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
        ) {
            val side = style.side(isMine)
            val bubbleShape = clusteredBubbleShape(
                isOutgoing = isMine,
                isFirstInGroup = isFirstInGroup,
                isLastInGroup = isLastInGroup
            )
            val bubbleModifier = Modifier
                .widthIn(max = 290.dp)
                .bubbleSurface(side, shapeOverride = bubbleShape)

            val timeText = if (message.createdAtMs > 0L) timeFmt.format(Date(message.createdAtMs)) else ""
            val fgColor = side.text
            val timeColor = side.textSecondary

            when (message.type) {
                MessageType.TEXT -> {
                    Row(
                        modifier = bubbleModifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = message.text,
                            color = fgColor,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (timeText.isNotEmpty()) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = timeText,
                                color = timeColor,
                                fontSize = 10.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                MessageType.PHOTO_NORMAL -> {
                    val hasMedia = message.imageBase64.isNotBlank() || message.photoUrl.isNotBlank()
                    Column(
                        modifier = bubbleModifier
                            .bounceClick(enabled = hasMedia) { onOpenNormalPhoto(message) }
                            .padding(5.dp)
                    ) {
                        AuthenticatedChatPhoto(
                            message = message,
                            contentDescription = trans("Photo", "Foto", "Photo", "Foto", "Foto", "Фото"),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(210.dp)
                                .height(220.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.35f))
                        )
                        if (timeText.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = timeText,
                                color = timeColor,
                                fontSize = 10.sp,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .padding(horizontal = 6.dp)
                            )
                        }
                    }
                }
                MessageType.PHOTO_VIEW_ONCE -> {
                    val alreadyOpened = message.claimedBy.isNotBlank() ||
                        message.openedBy.contains(myUid) ||
                        (isMine && message.openedBy.isNotEmpty()) ||
                        (message.imageBase64.isBlank() && message.photoUrl.isBlank())
                    val canOpen = !isMine && !alreadyOpened && message.imageBase64.isNotBlank()

                    Row(
                        modifier = bubbleModifier
                            .bounceClick(enabled = canOpen) {
                                onOpenViewOncePhoto(message)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (alreadyOpened) Icons.Default.Visibility else Icons.Default.LooksOne,
                            contentDescription = null,
                            tint = if (alreadyOpened) fgColor.copy(alpha = 0.55f) else fgColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                alreadyOpened -> trans(
                                    "Opened",
                                    "Aperta",
                                    "Ouverte",
                                    "Geöffnet",
                                    "Abierta",
                                    "Открыто"
                                )
                                isMine -> trans(
                                    "1-view photo sent",
                                    "Foto 1 visual inviata",
                                    "Photo 1 vue envoyée",
                                    "1x-Foto gesendet",
                                    "Foto 1 vista enviada",
                                    "Фото на 1 просмотр"
                                )
                                else -> trans(
                                    "Tap to view photo",
                                    "Tocca per vedere la foto",
                                    "Appuyez pour voir",
                                    "Tippen zum Ansehen",
                                    "Toca para ver la foto",
                                    "Нажмите для просмотра"
                                )
                            },
                            color = if (alreadyOpened) fgColor.copy(alpha = 0.65f) else fgColor,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (timeText.isNotEmpty()) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = timeText,
                                color = timeColor,
                                fontSize = 10.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachPhotoDialog(
    accentColor: Color,
    trans: Trans6,
    onDismiss: () -> Unit,
    onChooseNormal: () -> Unit,
    onChooseViewOnce: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF17181D),
        title = {
            Text(
                text = trans("Send photo", "Invia foto", "Envoyer une photo", "Foto senden", "Enviar foto", "Отправить фото"),
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = trans(
                        "Choose whether to save this photo in the shared chat feed or allow only a single view.",
                        "Scegli se salvare la foto nel feed condiviso della chat o consentire una sola visualizzazione.",
                        "Choisissez d'enregistrer dans l'album partagé ou en vue unique.",
                        "Wähle zwischen geteiltem Feed oder Einmal-Ansicht.",
                        "Elige guardarla en el feed compartido o permitir una sola vista.",
                        "Сохранить в общем альбоме или разрешить только 1 просмотр?"
                    ),
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 13.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                        .testTag("chat_send_normal_photo_button")
                        .bounceClick(onClick = onChooseNormal)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Photo, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = trans("Normal photo", "Foto normale", "Photo normale", "Normales Foto", "Foto normal", "Обычное фото"),
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = trans("Saved in shared feed", "Salvata nel feed condiviso", "Dans l'album partagé", "Im geteilten Feed", "En el feed compartido", "В общем альбоме"),
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 11.5.sp
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor.copy(alpha = 0.16f))
                        .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .testTag("chat_send_view_once_photo_button")
                        .bounceClick(onClick = onChooseViewOnce)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.LooksOne, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = trans("1-view photo", "Foto 1 visual", "Photo 1 vue", "1x-Foto", "Foto 1 vista", "Фото на 1 раз"),
                            color = accentColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = trans("Deleted from server after opening", "Eliminata dal server dopo l'apertura", "Supprimée après ouverture", "Nach Öffnen gelöscht", "Eliminada al abrirla", "Удаляется после открытия"),
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 11.5.sp
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = trans("Cancel", "Annulla", "Annuler", "Abbrechen", "Cancelar", "Отмена"),
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
        }
    )
}

@Composable
private fun NormalPhotoViewerOverlay(
    message: ChatMessage,
    trans: Trans6,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
        ) {
            AuthenticatedChatPhoto(
                message = message,
                contentDescription = trans("Photo preview", "Anteprima foto", "Aperçu photo", "Fotovorschau", "Vista previa", "Просмотр фото"),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .bounceClick(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = trans("Close", "Chiudi", "Fermer", "Schließen", "Cerrar", "Закрыть"),
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun OnceViewerOverlay(
    state: OnceViewState,
    accentColor: Color,
    trans: Trans6,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SecureWindowEffect(enabled = true)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            when (state) {
                OnceViewState.Loading -> {
                    CircularProgressIndicator(
                        color = accentColor,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                is OnceViewState.Ready -> {
                    Image(
                        bitmap = state.bitmap,
                        contentDescription = trans("1-view photo", "Foto 1 visual", "Photo 1 vue", "1x-Foto", "Foto 1 vista", "Фото на 1 раз"),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    )
                }
                is OnceViewState.Error -> {
                    Text(
                        text = if (state.key == "already_opened") {
                            trans(
                                "This 1-view photo has already been opened.",
                                "Questa foto 1 visual è già stata aperta.",
                                "Cette photo a déjà été ouverte.",
                                "Dieses Einmal-Foto wurde bereits geöffnet.",
                                "Esta foto de 1 vista ya fue abierta.",
                                "Это фото уже было открыто."
                            )
                        } else {
                            trans(
                                "Unable to open 1-view photo.",
                                "Impossibile aprire la foto 1 visual.",
                                "Impossible d'ouvrir la photo.",
                                "Foto konnte nicht geöffnet werden.",
                                "No se pudo abrir la foto.",
                                "Не удалось открыть фото."
                            )
                        },
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 14.sp,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                OnceViewState.Hidden -> Unit
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .clip(RoundedCornerShape(50))
                    .background(accentColor.copy(alpha = 0.2f))
                    .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.LooksOne, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = trans("1-view only", "Solo 1 visualizzazione", "Vue unique", "Nur 1 Ansicht", "Solo 1 vista", "Только 1 просмотр"),
                    color = accentColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .testTag("chat_once_viewer_close_button")
                    .bounceClick(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = trans("Close", "Chiudi", "Fermer", "Schließen", "Cerrar", "Закрыть"),
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun SharedFeedSheet(
    photos: List<ChatMessage>,
    accentColor: Color,
    trans: Trans6,
    onDismiss: () -> Unit,
    onPhotoClick: (ChatMessage) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF0E1016), Color(0xFF060709))))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = trans("Shared photo feed", "Feed foto condiviso", "Album photo partagé", "Geteilter Foto-Feed", "Feed de fotos compartido", "Общий фотоальбом"),
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${photos.size} " + trans("photos", "foto", "photos", "Fotos", "fotos", "фото"),
                        color = accentColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.09f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .bounceClick(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                }
            }
            Spacer(Modifier.height(14.dp))
            if (photos.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = trans(
                            "No normal photos shared in this chat yet",
                            "Nessuna foto normale condivisa in questa chat",
                            "Aucune photo partagée pour l'instant",
                            "Noch keine Fotos in diesem Chat geteilt",
                            "Aún no hay fotos compartidas en este chat",
                            "В этом чате пока нет общих фото"
                        ),
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 13.5.sp
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(photos, key = { it.id }) { msg ->
                        AuthenticatedChatPhoto(
                            message = msg,
                            contentDescription = trans("Shared photo", "Foto condivisa", "Photo partagée", "Geteiltes Foto", "Foto compartida", "Общее фото"),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF181B24))
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                                .bounceClick { onPhotoClick(msg) }
                        )
                    }
                }
            }
        }
    }
}
