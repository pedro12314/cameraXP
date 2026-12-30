package com.example.ui.camera

// =============================================================================
//  SCHERMATA LISTA CHAT & RICERCA AMICI (estetica dark/glass/oro cameraXP)
// =============================================================================

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LooksOne
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.motion.bounceClick
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatGlassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF141518), shape)
            .border(0.5.dp, Color.White.copy(alpha = 0.08f), shape),
        content = content
    )
}

@Composable
fun AvatarBubble(
    user: ChatUser?,
    fallbackLabel: String = "",
    size: Dp = 44.dp,
    accentColor: Color = Color(0xFFFFD54F),
    openProfile: Boolean = true // tocco sull'avatar = profilo
) {
    val bgColor = user?.let { Color(it.avatarColorArgb) } ?: accentColor.copy(alpha = 0.25f)
    val emoji = user?.avatarEmoji.orEmpty()
    val initial = (user?.displayName?.firstOrNull()
        ?: user?.username?.firstOrNull()
        ?: fallbackLabel.firstOrNull())?.uppercaseChar()?.toString()

    val avatarB64 = user?.avatarBase64.orEmpty()
    val avatarBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = user?.uid, key2 = avatarB64) {
        value = if (avatarB64.isNotBlank() && user != null) {
            SecureImageLoader.loadCachedBitmap("avatar_${user.uid}", avatarB64)
        } else null
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .then(
                if (openProfile && user != null) Modifier.clickable { ProfileLinks.open(ProfileRequest(user, accentColor)) }
                else Modifier
            )
            .background(bgColor.copy(alpha = 0.92f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        val loaded = avatarBitmap
        when {
            loaded != null -> Image(
                bitmap = loaded,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            emoji.isNotBlank() -> Text(emoji, fontSize = (size.value * 0.45f).sp)
            !initial.isNullOrBlank() -> Text(
                text = initial,
                color = if (bgColor.luminance() > 0.5f) Color.Black else Color.White,
                fontSize = (size.value * 0.40f).sp,
                fontWeight = FontWeight.Bold
            )
            else -> Icon(
                imageVector = Icons.Default.Person,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.5f)
            )
        }
    }
}

@Composable
fun ChatListScreen(
    accentColor: Color,
    trans: Trans6,
    onOpenChat: (ChatSummary) -> Unit,
    onOpenLinks: () -> Unit,
    onOpenForum: () -> Unit = {},
    vm: ChatListViewModel = viewModel()
) {
    val context = LocalContext.current
    val demoMode = remember { StudioDemoChat.isEnabled() }
    val demoSt by StudioDemoChat.state.collectAsState()
    LaunchedEffect(demoMode) {
        if (demoMode) StudioDemoChat.ensureSeeded()
    }
    val st by vm.state.collectAsState()
    val authRev by ChatIdentity.authRevision.collectAsState()
    val onAccent = if (accentColor.luminance() > 0.55f) Color.Black else Color.White

    var demoSearchQuery by remember { mutableStateOf("") }
    var showLinkEmailDialog by remember { mutableStateOf(false) }
    var upgradeBannerDismissed by remember { mutableStateOf(false) }
    var showBlockedSection by remember { mutableStateOf(false) }
    var showInbox by rememberSaveable { mutableStateOf(false) }
    var pendingRequestFeedback by remember { mutableStateOf<Map<String, Pair<Boolean, String>>>(emptyMap()) }

    val effectiveMyUid = if (demoMode) StudioDemoChat.MY_UID else st.myUid
    val effectiveSearchQuery = if (demoMode) demoSearchQuery else st.searchQuery
    val effectiveSearching = if (demoMode) demoSt.searching else st.searching
    val effectiveSearchResults = if (demoMode) demoSt.searchResults else st.searchResults
    val effectiveIncoming = if (demoMode) demoSt.incomingRequests else st.incomingRequests
    val effectiveOutgoing = if (demoMode) demoSt.outgoingRequests else st.outgoingRequests
    val effectiveFriends = if (demoMode) demoSt.friends else st.friends
    val effectiveChats = if (demoMode) demoSt.chats else st.chats
    val effectiveBlockedUsers = if (demoMode) demoSt.blockedUsers else st.blockedUsers
    val effectiveBlockedUids = if (demoMode) demoSt.blockedUids else st.blockedUids
    val effectiveBusyFriendshipIds = if (demoMode) demoSt.busyFriendshipIds else st.busyFriendshipIds
    val effectiveBusySendTargetUids = if (demoMode) demoSt.busySendTargetUids else st.busySendTargetUids
    val effectiveError = if (demoMode) demoSt.error else st.error
    val effectiveInfoKey = if (demoMode) demoSt.infoMessageKey else st.infoMessageKey

    LaunchedEffect(authRev) {
        vm.refreshAuth()
    }

    LaunchedEffect(effectiveBusyFriendshipIds, effectiveError, pendingRequestFeedback) {
        if (pendingRequestFeedback.isEmpty()) return@LaunchedEffect
        val finished = pendingRequestFeedback.filterKeys { id -> id !in effectiveBusyFriendshipIds }
        if (finished.isEmpty()) return@LaunchedEffect
        finished.forEach { (_, actionInfo) ->
            val (isAccept, rawName) = actionInfo
            val isCancelSent = rawName.startsWith("cancel::")
            val personName = if (isCancelSent) rawName.removePrefix("cancel::") else rawName
            val msg = if (effectiveError != null) {
                when (effectiveError) {
                    "user_blocked" -> trans(
                        "You blocked this user. Unblock first to interact.",
                        "Hai bloccato questo utente. Sbloccalo prima.",
                        "Vous avez bloqué cet utilisateur.",
                        "Du hast diesen Nutzer blockiert.",
                        "Bloqueaste a este usuario.",
                        "Вы заблокировали этого пользователя."
                    )
                    else -> trans(
                        "Could not update request for $personName. Check connection.",
                        "Impossibile aggiornare la richiesta per $personName. Controlla la rete.",
                        "Impossible de traiter la demande de $personName. Vérifiez la connexion.",
                        "Anfrage für $personName fehlgeschlagen. Verbindung prüfen.",
                        "No se pudo actualizar la solicitud de $personName. Revisa tu red.",
                        "Не удалось обработать запрос от $personName. Проверьте сеть."
                    )
                }
            } else if (isCancelSent) {
                trans(
                    "Canceled request to $personName",
                    "Richiesta a $personName annullata",
                    "Demande envoyée à $personName annulée",
                    "Anfrage an $personName abgebrochen",
                    "Solicitud a $personName cancelada",
                    "Запрос пользователю $personName отменён"
                )
            } else if (isAccept) {
                trans(
                    "Accepted $personName",
                    "Hai accettato $personName",
                    "$personName accepté(e)",
                    "$personName angenommen",
                    "Aceptaste a $personName",
                    "Вы приняли $personName"
                )
            } else {
                trans(
                    "Declined $personName",
                    "Hai rifiutato $personName",
                    "Demande de $personName refusée",
                    "Anfrage von $personName abgelehnt",
                    "Rechazaste a $personName",
                    "Запрос от $personName отклонён"
                )
            }
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
        pendingRequestFeedback = pendingRequestFeedback - finished.keys
    }

    val triggerAccept: (FriendshipEntry) -> Unit = { entry ->
        val name = entry.peer?.displayName?.takeIf { it.isNotBlank() }
            ?: entry.peer?.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
            ?: entry.peerUid
        if (demoMode) {
            StudioDemoChat.acceptRequest(entry)
            if (entry.id in StudioDemoChat.state.value.busyFriendshipIds) {
                pendingRequestFeedback = pendingRequestFeedback + (entry.id to (true to name))
            }
        } else {
            vm.acceptRequest(entry)
            if (entry.id in vm.state.value.busyFriendshipIds) {
                pendingRequestFeedback = pendingRequestFeedback + (entry.id to (true to name))
            }
        }
    }

    val triggerDecline: (FriendshipEntry) -> Unit = { entry ->
        val name = entry.peer?.displayName?.takeIf { it.isNotBlank() }
            ?: entry.peer?.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
            ?: entry.peerUid
        if (demoMode) {
            StudioDemoChat.declineRequest(entry)
            if (entry.id in StudioDemoChat.state.value.busyFriendshipIds) {
                pendingRequestFeedback = pendingRequestFeedback + (entry.id to (false to name))
            }
        } else {
            vm.declineRequest(entry)
            if (entry.id in vm.state.value.busyFriendshipIds) {
                pendingRequestFeedback = pendingRequestFeedback + (entry.id to (false to name))
            }
        }
    }

    val triggerCancelSent: (FriendshipEntry) -> Unit = { entry ->
        val name = entry.peer?.displayName?.takeIf { it.isNotBlank() }
            ?: entry.peer?.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
            ?: entry.peerUid
        if (demoMode) {
            StudioDemoChat.declineRequest(entry)
            if (entry.id in StudioDemoChat.state.value.busyFriendshipIds) {
                pendingRequestFeedback = pendingRequestFeedback + (entry.id to (false to "cancel::$name"))
            }
        } else {
            vm.declineRequest(entry)
            if (entry.id in vm.state.value.busyFriendshipIds) {
                pendingRequestFeedback = pendingRequestFeedback + (entry.id to (false to "cancel::$name"))
            }
        }
    }

    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    val visibleIncoming = remember(effectiveIncoming, effectiveBlockedUids) {
        effectiveIncoming.filter { it.peerUid !in effectiveBlockedUids }
    }
    val visibleOutgoing = remember(effectiveOutgoing, effectiveBlockedUids) {
        effectiveOutgoing.filter { it.peerUid !in effectiveBlockedUids }
    }
    val visibleFriends = remember(effectiveFriends, effectiveBlockedUids) {
        FollowersStats.acceptedFriends(effectiveFriends, effectiveBlockedUids)
    }
    val visibleChats = remember(effectiveChats, effectiveBlockedUids) {
        effectiveChats.filter { it.peerUid !in effectiveBlockedUids }
    }
    val activeFriendUids = remember(visibleFriends) { visibleFriends.map { it.peerUid }.toSet() }
    val outgoingUids = remember(effectiveOutgoing) { effectiveOutgoing.map { it.peerUid }.toSet() }
    val incomingByPeer = remember(visibleIncoming) { visibleIncoming.associateBy { it.peerUid } }
    val existingChatPeerUids = remember(visibleChats) { visibleChats.map { it.peerUid }.toSet() }
    val friendsWithoutChat = remember(visibleFriends, existingChatPeerUids) {
        visibleFriends.filter { it.peerUid !in existingChatPeerUids }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Riga compatta: barra ricerca + Inbox + Link ufficiali
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1A1B1F))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (effectiveSearchQuery.isEmpty()) {
                            Text(
                                text = trans(
                                    "@username or profile link",
                                    "@username o link profilo",
                                    "@pseudo ou lien profil",
                                    "@Benutzer oder Profillink",
                                    "@usuario o enlace",
                                    "@имя или ссылка профиля"
                                ),
                                color = Color.White.copy(alpha = 0.38f),
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = effectiveSearchQuery,
                            onValueChange = { q ->
                                if (demoMode) {
                                    val display = InputValidation.filterUserSearchInput(q)
                                    demoSearchQuery = display
                                    StudioDemoChat.updateSearch(display)
                                } else {
                                    vm.updateSearchQuery(q)
                                }
                            },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                            cursorBrush = SolidColor(Color.White),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                if (demoMode) StudioDemoChat.updateSearch(demoSearchQuery) else vm.performSearch()
                            }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_search_username_input")
                        )
                    }
                    if (effectiveSearching) {
                        CircularProgressIndicator(
                            color = Color.White.copy(alpha = 0.7f),
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else if (effectiveSearchQuery.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .bounceClick {
                                    if (demoMode) {
                                        demoSearchQuery = ""
                                        StudioDemoChat.updateSearch("")
                                    } else {
                                        vm.updateSearchQuery("")
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = trans("Clear", "Cancella", "Effacer", "Löschen", "Limpiar", "Очистить"),
                                tint = Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.size(48.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .testTag("chat_inbox_button")
                            .bounceClick { showInbox = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Inbox,
                            contentDescription = trans("Inbox", "Inbox", "Boîte de réception", "Posteingang", "Bandeja de entrada", "Входящие"),
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    if (visibleIncoming.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-2).dp, y = 4.dp)
                                .defaultMinSize(minWidth = 17.dp)
                                .height(17.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF453A))
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (visibleIncoming.size > 99) "99+" else visibleIncoming.size.toString(),
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("chat_community_links_button")
                        .bounceClick(onClick = onOpenLinks),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = trans(
                            "Official links",
                            "Link ufficiali",
                            "Liens officiels",
                            "Offizielle Links",
                            "Enlaces oficiales",
                            "Официальные ссылки"
                        ),
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }

        // Anteprima visibile SOLO su AI Studio / emulatore
        if (demoMode) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF15161A))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = trans(
                            "Preview mode",
                            "Modalità anteprima",
                            "Mode aperçu",
                            "Vorschaumodus",
                            "Modo vista previa",
                            "Предпросмотр"
                        ),
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = trans(
                            "+1 Request",
                            "+1 Richiesta",
                            "+1 Demande",
                            "+1 Anfrage",
                            "+1 Solicitud",
                            "+1 Запрос"
                        ),
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .testTag("studio_demo_add_request_button")
                            .bounceClick { StudioDemoChat.simulateIncomingRequest() }
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                    )
                }
            }
        }

        if (effectiveMyUid == null) {
            item {
                ChatGlassCard(Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.15f))
                                .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            text = if (!st.firebaseReady) {
                                trans(
                                    "Firebase setup required",
                                    "Configurazione Firebase richiesta",
                                    "Configuration Firebase requise",
                                    "Firebase-Einrichtung erforderlich",
                                    "Configuración de Firebase requerida",
                                    "Требуется настройка Firebase"
                                )
                            } else {
                                trans(
                                    "Sign in to start chatting",
                                    "Accedi al profilo per chattare",
                                    "Connecte-toi pour discuter",
                                    "Melde dich an, um zu chatten",
                                    "Inicia sesión para chatear",
                                    "Войдите в профиль для чата"
                                )
                            },
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (!st.firebaseReady) {
                                trans(
                                    "Add app/google-services.json from the Firebase Console to enable private 1-to-1 chats.",
                                    "Aggiungi app/google-services.json dalla Console Firebase per abilitare le chat private 1-a-1.",
                                    "Ajoutez app/google-services.json depuis la console Firebase pour activer le chat privé.",
                                    "Füge app/google-services.json aus der Firebase Console hinzu, um private Chats zu aktivieren.",
                                    "Agrega app/google-services.json desde Firebase Console para activar el chat privado.",
                                    "Добавьте app/google-services.json из Firebase Console для включения приватных чатов."
                                )
                            } else {
                                trans(
                                    "Open the Profile tab and sign in (or use email sign-in) to search usernames, accept friend requests, and send view-once photos.",
                                    "Apri la scheda Profilo e accedi (anche tramite email) per cercare username, gestire amicizie e inviare foto 1 visual.",
                                    "Ouvrez l'onglet Profil et connectez-vous pour rechercher des pseudos et envoyer des photos éphémères.",
                                    "Öffne den Profil-Tab und melde dich an, um Freunde zu finden und Einmal-Fotos zu senden.",
                                    "Abre la pestaña Perfil e inicia sesión para buscar usuarios y enviar fotos de 1 vista.",
                                    "Откройте вкладку Профиль и войдите, чтобы искать друзей и отправлять фото на 1 просмотр."
                                )
                            },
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
                                .background(accentColor)
                                .bounceClick(onClick = onOpenLinks),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = trans(
                                    "Open official community links",
                                    "Apri link community ufficiali",
                                    "Ouvrir les liens communautaires",
                                    "Community-Links öffnen",
                                    "Abrir enlaces de la comunidad",
                                    "Открыть ссылки сообщества"
                                ),
                                color = onAccent,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            return@LazyColumn
        }

        // Banner collegamento email reale per account legacy
        if (!demoMode && st.isLegacySession && !upgradeBannerDismissed) {
            item {
                LegacyEmailUpgradeBanner(
                    accentColor = accentColor,
                    trans = trans,
                    onLinkClick = { showLinkEmailDialog = true },
                    onDismiss = { upgradeBannerDismissed = true }
                )
            }
        }

        // (Barra ricerca integrata nella riga superiore per un layout più pulito)

        // Messaggio stato / errore
        if (effectiveError != null || effectiveInfoKey != null) {
            item {
                val isErr = effectiveError != null
                val text = when {
                    effectiveInfoKey == "request_sent" -> trans(
                        "Friend request sent!",
                        "Richiesta di amicizia inviata!",
                        "Demande d'ami envoyée !",
                        "Freundschaftsanfrage gesendet!",
                        "¡Solicitud de amistad enviada!",
                        "Запрос в друзья отправлен!"
                    )
                    effectiveInfoKey == "email_link_sent" -> trans(
                        "Confirmation link sent to your email. Check your inbox.",
                        "Link di conferma inviato alla tua email. Controlla la posta.",
                        "Lien de confirmation envoyé à votre e-mail.",
                        "Bestätigungslink an deine E-Mail gesendet.",
                        "Enlace de confirmación enviado a tu correo.",
                        "Ссылка подтверждения отправлена на вашу почту."
                    )
                    effectiveInfoKey == "user_unblocked" -> trans(
                        "User unblocked",
                        "Utente sbloccato",
                        "Utilisateur débloqué",
                        "Nutzer entsperrt",
                        "Usuario desbloqueado",
                        "Пользователь разблокирован"
                    )
                    effectiveError == "already_friends" -> trans(
                        "You are already friends",
                        "Siete già amici",
                        "Vous êtes déjà amis",
                        "Ihr seid bereits befreundet",
                        "Ya son amigos",
                        "Вы уже друзья"
                    )
                    effectiveError == "already_pending" -> trans(
                        "Friend request already pending",
                        "Richiesta già in attesa",
                        "Demande déjà en attente",
                        "Anfrage bereits ausstehend",
                        "Solicitud ya pendiente",
                        "Запрос уже отправлен"
                    )
                    effectiveError == "user_blocked" -> trans(
                        "You blocked this user. Unblock first to interact.",
                        "Hai bloccato questo utente. Sbloccalo prima.",
                        "Vous avez bloqué cet utilisateur.",
                        "Du hast diesen Nutzer blockiert.",
                        "Bloqueaste a este usuario.",
                        "Вы заблокировали этого пользователя."
                    )
                    effectiveError == "rate_limited" -> trans(
                        "Too fast — wait a moment and try again",
                        "Troppo veloce — attendi un attimo e riprova",
                        "Trop rapide — patientez un instant",
                        "Zu schnell — bitte kurz warten",
                        "Demasiado rápido — espera un momento",
                        "Слишком быстро — подождите немного"
                    )
                    else -> effectiveError.orEmpty()
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isErr) Color(0xFFFF6B6B).copy(alpha = 0.14f)
                            else accentColor.copy(alpha = 0.14f)
                        )
                        .border(
                            1.dp,
                            if (isErr) Color(0xFFFF6B6B).copy(alpha = 0.35f)
                            else accentColor.copy(alpha = 0.35f),
                            RoundedCornerShape(14.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = text,
                        color = if (isErr) Color(0xFFFF9B9B) else accentColor,
                        fontSize = 12.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .bounceClick {
                                if (demoMode) StudioDemoChat.clearMessages() else vm.clearMessages()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss",
                            tint = Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        // Canale ufficiale fisso (solo lettura, non abbandonabile)
        item(key = "cameraxp_forum_pinned") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF141518))
                    .border(0.75.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                    .testTag("chat_open_forum_button")
                    .bounceClick(onClick = onOpenForum)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f))
                        .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Campaign,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "cameraXP forum",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(accentColor.copy(alpha = 0.18f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "UFFICIALE",
                                color = accentColor,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }
                    Text(
                        text = trans(
                            "Official read-only channel",
                            "Canale ufficiale · solo lettura",
                            "Canal officiel · lecture seule",
                            "Offizieller Kanal · nur lesen",
                            "Canal oficial · solo lectura",
                            "Официальный канал · только чтение"
                        ),
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.45f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Risultati ricerca utenti
        if (InputValidation.extractSearchUsername(effectiveSearchQuery).length >= 2) {
            item {
                Text(
                    text = trans("Search results", "Risultati", "Résultats", "Ergebnisse", "Resultados", "Результаты").uppercase(),
                    color = Color.White.copy(alpha = 0.45f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(top = 8.dp, bottom = 6.dp, start = 2.dp)
                )
            }
            if (!effectiveSearching && effectiveSearchResults.isEmpty()) {
                item {
                    Text(
                        text = trans(
                            "No user found",
                            "Nessun utente trovato",
                            "Aucun utilisateur trouvé",
                            "Kein Benutzer gefunden",
                            "Usuario no encontrado",
                            "Пользователь не найден"
                        ),
                        color = Color.White.copy(alpha = 0.48f),
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 14.dp)
                    )
                }
            } else {
                items(effectiveSearchResults, key = { "search_${it.uid}" }) { user ->
                    val isFriend = user.uid in activeFriendUids
                    val isOutgoing = user.uid in outgoingUids
                    val incoming = incomingByPeer[user.uid]
                    val busy = user.uid in effectiveBusySendTargetUids

                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarBubble(user = user, size = 46.dp, accentColor = accentColor)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = user.displayName,
                                    color = Color.White,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "@${user.username}",
                                        color = Color.White.copy(alpha = 0.48f),
                                        fontSize = 13.sp
                                    )
                                    if (isOwnerUsername(user.username)) {
                                        Spacer(Modifier.width(6.dp))
                                        ProfileBadgeChip(ProfileBadge.OWNER)
                                    }
                                }
                            }
                            when {
                                isFriend -> {
                                    val friendEntry = visibleFriends.firstOrNull { it.peerUid == user.uid }
                                    Box(
                                        modifier = Modifier
                                            .height(34.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF202126))
                                            .bounceClick {
                                                friendEntry?.let {
                                                    val target = if (demoMode) StudioDemoChat.openChatWithFriend(it) else vm.openChatWithFriend(it)
                                                    target?.let(onOpenChat)
                                                }
                                            }
                                            .padding(horizontal = 14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = trans("Chat", "Chat", "Chat", "Chat", "Chat", "Чат"),
                                            color = Color.White,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                incoming != null -> {
                                    Box(
                                        modifier = Modifier
                                            .height(34.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                            .bounceClick { triggerAccept(incoming) }
                                            .padding(horizontal = 14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = trans("Accept", "Accetta", "Accepter", "Annehmen", "Aceptar", "Принять"),
                                            color = Color.Black,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                isOutgoing -> {
                                    Text(
                                        text = trans("Pending", "In attesa", "En attente", "Ausstehend", "Pendiente", "Ожидание"),
                                        color = Color.White.copy(alpha = 0.45f),
                                        fontSize = 12.5.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    )
                                }
                                else -> {
                                    Box(
                                        modifier = Modifier
                                            .height(34.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                            .bounceClick(enabled = !busy) {
                                                if (demoMode) StudioDemoChat.sendFriendRequest(user) else vm.sendFriendRequest(user)
                                            }
                                            .padding(horizontal = 14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (busy) {
                                            CircularProgressIndicator(
                                                color = Color.Black,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        } else {
                                            Text(
                                                text = trans("Add", "Aggiungi", "Ajouter", "Hinzufügen", "Añadir", "Добавить"),
                                                color = Color.Black,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 58.dp)
                                .height(0.5.dp)
                                .background(Color.White.copy(alpha = 0.08f))
                        )
                    }
                }
            }
        }

        // Richieste di amicizia in arrivo
        if (visibleIncoming.isNotEmpty()) {
            item {
                Text(
                    text = trans(
                        "Requests · ${visibleIncoming.size}",
                        "Richieste · ${visibleIncoming.size}",
                        "Demandes · ${visibleIncoming.size}",
                        "Anfragen · ${visibleIncoming.size}",
                        "Solicitudes · ${visibleIncoming.size}",
                        "Запросы · ${visibleIncoming.size}"
                    ).uppercase(),
                    color = Color.White.copy(alpha = 0.45f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp, start = 2.dp)
                )
            }
            items(visibleIncoming, key = { "req_${it.id}" }) { entry ->
                val busy = entry.id in effectiveBusyFriendshipIds
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AvatarBubble(
                            user = entry.peer,
                            fallbackLabel = entry.peerUid,
                            size = 46.dp,
                            accentColor = accentColor
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = entry.peer?.displayName ?: entry.peerUid,
                                color = Color.White,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = entry.peer?.let { "@${it.username}" } ?: "...",
                                color = Color.White.copy(alpha = 0.48f),
                                fontSize = 13.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1E1F24))
                                .alpha(if (busy) 0.55f else 1f)
                                .bounceClick(enabled = !busy) { triggerDecline(entry) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = trans("Decline", "Rifiuta", "Refuser", "Ablehnen", "Rechazar", "Отклонить"),
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (busy) Color.White.copy(alpha = 0.65f) else Color.White)
                                .bounceClick(enabled = !busy) { triggerAccept(entry) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    color = Color.Black,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(15.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = trans("Accept", "Accetta", "Accepter", "Annehmen", "Aceptar", "Принять"),
                                    tint = Color.Black,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 58.dp)
                            .height(0.5.dp)
                            .background(Color.White.copy(alpha = 0.08f))
                    )
                }
            }
        }

        // Lista chat attive
        item {
            Text(
                text = trans(
                    "Messages",
                    "Messaggi",
                    "Messages",
                    "Nachrichten",
                    "Mensajes",
                    "Сообщения"
                ).uppercase(),
                color = Color.White.copy(alpha = 0.45f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(top = 14.dp, bottom = 4.dp, start = 2.dp)
            )
        }

        if (visibleChats.isEmpty() && friendsWithoutChat.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp, horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = trans(
                            "No messages yet",
                            "Nessun messaggio",
                            "Aucun message",
                            "Keine Nachrichten",
                            "Sin mensajes",
                            "Сообщений нет"
                        ),
                        color = Color.White.copy(alpha = 0.82f),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = trans(
                            "Search an @username above to start a conversation.",
                            "Cerca uno @username qui sopra per iniziare.",
                            "Recherchez un @pseudo ci-dessus.",
                            "Suche oben nach einem @Benutzernamen.",
                            "Busca un @usuario arriba para empezar.",
                            "Найдите @имя выше, чтобы написать."
                        ),
                        color = Color.White.copy(alpha = 0.45f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            items(visibleChats, key = { "chat_${it.chatId}" }) { chat ->
                ChatSummaryRow(
                    chat = chat,
                    accentColor = accentColor,
                    timeFmt = timeFmt,
                    trans = trans,
                    onClick = { onOpenChat(chat) }
                )
            }
            items(friendsWithoutChat, key = { "friend_${it.id}" }) { entry ->
                val summary = if (demoMode) {
                    StudioDemoChat.openChatWithFriend(entry)
                } else {
                    ChatSummary(
                        chatId = ChatRepository.chatIdFor(effectiveMyUid.orEmpty(), entry.peerUid),
                        participants = listOf(effectiveMyUid.orEmpty(), entry.peerUid).sorted(),
                        peerUid = entry.peerUid,
                        peer = entry.peer
                    )
                }
                ChatSummaryRow(
                    chat = summary,
                    accentColor = accentColor,
                    timeFmt = timeFmt,
                    trans = trans,
                    onClick = {
                        val target = if (demoMode) StudioDemoChat.openChatWithFriend(entry) else vm.openChatWithFriend(entry)
                        target?.let(onOpenChat)
                    }
                )
            }
        }

        // Sezione utenti bloccati (se presenti)
        if (effectiveBlockedUsers.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .bounceClick { showBlockedSection = !showBlockedSection }
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Block, contentDescription = null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = trans(
                            "Blocked users (${effectiveBlockedUsers.size})",
                            "Utenti bloccati (${effectiveBlockedUsers.size})",
                            "Utilisateurs bloqués (${effectiveBlockedUsers.size})",
                            "Blockierte Nutzer (${effectiveBlockedUsers.size})",
                            "Usuarios bloqueados (${effectiveBlockedUsers.size})",
                            "Заблокированные (${effectiveBlockedUsers.size})"
                        ),
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            if (showBlockedSection) {
                items(effectiveBlockedUsers, key = { "block_${it.id}" }) { entry ->
                    ChatGlassCard(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = entry.peer?.let { "@${it.username}" } ?: entry.blockedUid,
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.10f))
                                    .bounceClick {
                                        if (demoMode) StudioDemoChat.unblockUser(entry.blockedUid) else vm.unblockUser(entry.blockedUid)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = trans("Unblock", "Sblocca", "Débloquer", "Entsperren", "Desbloquear", "Разблок."),
                                    color = accentColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLinkEmailDialog) {
        val activeUsername = UserProfiles.getActiveUsername(context).orEmpty()
        LinkRealEmailDialog(
            username = activeUsername,
            accentColor = accentColor,
            trans = trans,
            onDismiss = { showLinkEmailDialog = false },
            onSuccess = {
                showLinkEmailDialog = false
                upgradeBannerDismissed = true
                vm.notifyEmailVerificationSent()
            }
        )
    }

    if (showInbox) {
        ChatInboxDialog(
            requests = visibleIncoming,
            busyIds = effectiveBusyFriendshipIds,
            accentColor = accentColor,
            trans = trans,
            onAccept = triggerAccept,
            onDecline = triggerDecline,
            onDismiss = { showInbox = false },
            sentRequests = visibleOutgoing,
            onCancelSent = triggerCancelSent
        )
    }
}

@Composable
fun ChatFriendsDialog(
    friends: List<FriendshipEntry>,
    accentColor: Color,
    trans: Trans6,
    onOpenFriend: (FriendshipEntry) -> Unit,
    onOpenChatTab: () -> Unit,
    onDismiss: () -> Unit
) {
    val onAccent = if (accentColor.luminance() > 0.55f) Color.Black else Color.White
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(shape)
                .background(Color(0xFF17171C), shape)
                .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = trans("Friends", "Amici", "Amis", "Freunde", "Amigos", "Друзья"),
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${FollowersStats.formatCount(friends.size)} · " + trans(
                            "followers",
                            "follower",
                            "abonnés",
                            "Follower",
                            "seguidores",
                            "подписчики"
                        ),
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 12.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .testTag("chat_friends_dialog_close")
                        .bounceClick(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = trans("Close", "Chiudi", "Fermer", "Schließen", "Cerrar", "Закрыть"),
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (friends.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = trans(
                            "No friends yet. Add someone in Chat to grow your followers.",
                            "Nessun amico ancora. Aggiungi qualcuno nella Chat.",
                            "Aucun ami pour le moment. Ajoutez des amis dans le Chat.",
                            "Noch keine Freunde. Füge jemanden im Chat hinzu.",
                            "Aún no tienes amigos. Agrega a alguien en el Chat.",
                            "Пока нет друзей. Добавьте кого-нибудь в Чате."
                        ),
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 13.5.sp,
                        textAlign = TextAlign.Center
                    )
                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .clip(RoundedCornerShape(50))
                            .background(accentColor)
                            .bounceClick(onClick = onOpenChatTab)
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = trans("Open Chat", "Apri Chat", "Ouvrir le Chat", "Chat öffnen", "Abrir Chat", "Открыть чат"),
                            color = onAccent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(friends, key = { "follower_friend_${it.id}" }) { entry ->
                        ChatGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .bounceClick { onOpenFriend(entry) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarBubble(
                                    user = entry.peer,
                                    fallbackLabel = entry.peerUid,
                                    size = 44.dp,
                                    accentColor = accentColor
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = entry.peer?.displayName ?: entry.peerUid,
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = entry.peer?.let { "@${it.username}" } ?: "...",
                                        color = Color.White.copy(alpha = 0.55f),
                                        fontSize = 12.sp
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(accentColor.copy(alpha = 0.16f))
                                        .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(50))
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = trans("Chat", "Chat", "Chat", "Chat", "Chat", "Чат"),
                                        color = accentColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatSummaryRow(
    chat: ChatSummary,
    accentColor: Color,
    timeFmt: SimpleDateFormat,
    trans: Trans6,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarBubble(
                user = chat.peer,
                fallbackLabel = chat.peerUid,
                size = 52.dp,
                accentColor = accentColor
            )
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = chat.peer?.displayName ?: chat.peerUid,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (chat.lastMessageAtMs > 0L) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = timeFmt.format(Date(chat.lastMessageAtMs)),
                            color = Color.White.copy(alpha = 0.40f),
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    when (chat.lastMessageType) {
                        MessageType.PHOTO_VIEW_ONCE -> {
                            Icon(
                                imageVector = Icons.Default.LooksOne,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.68f),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = trans("1-view photo", "Foto 1 visual", "Photo 1 vue", "1x-Foto", "Foto 1 vista", "Фото на 1 раз"),
                                color = Color.White.copy(alpha = 0.68f),
                                fontSize = 13.5.sp,
                                maxLines = 1
                            )
                        }
                        MessageType.PHOTO_NORMAL -> {
                            Icon(
                                imageVector = Icons.Default.Photo,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.55f),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = trans("Photo", "Foto", "Photo", "Foto", "Foto", "Фото"),
                                color = Color.White.copy(alpha = 0.55f),
                                fontSize = 13.5.sp,
                                maxLines = 1
                            )
                        }
                        MessageType.TEXT -> {
                            Text(
                                text = chat.lastMessage.ifBlank {
                                    trans(
                                        "Tap to message",
                                        "Scrivi un messaggio",
                                        "Envoyer un message",
                                        "Nachricht schreiben",
                                        "Enviar mensaje",
                                        "Написать сообщение"
                                    )
                                },
                                color = Color.White.copy(alpha = 0.50f),
                                fontSize = 13.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .padding(start = 65.dp)
                .height(0.5.dp)
                .background(Color.White.copy(alpha = 0.08f))
        )
    }
}
