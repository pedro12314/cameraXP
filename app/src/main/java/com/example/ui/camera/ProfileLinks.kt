package com.example.ui.camera

// Profili altrui a tutto schermo + condivisione stile "nametag" con QR (cameraxp://u/username).

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.graphics.Color as AColor

data class ProfileRequest(
    val user: ChatUser,
    val accent: Color = Color(0xFFFFD54F),
    val onShared: (() -> Unit)? = null,
    val onBlock: (() -> Unit)? = null
)

object ProfileLinks {
    var request by mutableStateOf<ProfileRequest?>(null)
    var pendingUsername by mutableStateOf<String?>(null)

    fun link(username: String) = "cameraxp://u/$username"
    fun open(r: ProfileRequest) { request = r }
    fun handle(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme == "cameraxp" && uri.host == "u") pendingUsername = uri.lastPathSegment
    }
}

private fun tr(it: String, en: String) = if (Locale.getDefault().language == "it") it else en

/** Da mettere una sola volta in MainActivity. */
@Composable
fun ProfileLinkHost() {
    val context = LocalContext.current
    LaunchedEffect(ProfileLinks.pendingUsername) {
        val name = ProfileLinks.pendingUsername ?: return@LaunchedEffect
        val user = runCatching { ChatIdentity.lookupByUsername(name) }.getOrNull()
        if (user != null) ProfileLinks.open(ProfileRequest(user))
        else Toast.makeText(context, tr("Profilo non trovato", "Profile not found"), Toast.LENGTH_SHORT).show()
        ProfileLinks.pendingUsername = null
    }
    ProfileLinks.request?.let { PeerProfileScreen(it) { ProfileLinks.request = null } }
}

@Composable
private fun FullScreen(onDismiss: () -> Unit, content: @Composable () -> Unit) =
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) { content() }

@Composable
private fun PeerProfileScreen(r: ProfileRequest, onClose: () -> Unit) {
    var freshUser by remember(r.user.uid) { mutableStateOf(r.user) }
    LaunchedEffect(r.user.uid) {
        if (r.user.uid.isNotBlank() && !r.user.uid.startsWith("studio_demo_")) {
            ChatIdentity.getUser(r.user.uid)?.let { freshUser = it }
        }
    }
    val user = freshUser
    val isOfficialAccount = remember(user.username) { FollowersStats.isOfficialAccount(user.username) }
    var officialTotalUsers by remember(user.uid, user.username) { mutableStateOf<Int?>(null) }
    LaunchedEffect(user.uid, user.username, isOfficialAccount) {
        if (isOfficialAccount && !user.uid.startsWith("studio_demo_") && ChatIdentity.currentUid() != null) {
            officialTotalUsers = withContext(Dispatchers.IO) {
                FollowersStats.fetchTotalUsersCount()
            }
        } else {
            officialTotalUsers = null
        }
    }
    val displayFollowersCount = if (isOfficialAccount) {
        maxOf(user.followersCount, officialTotalUsers ?: 0)
    } else {
        user.followersCount
    }
    val bannerBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = user.bannerBase64) {
        value = if (user.bannerBase64.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = Base64.decode(user.bannerBase64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    val peerBadge = remember(user.username, user.badge, user.createdAtMs) {
        when {
            isOwnerUsername(user.username) -> ProfileBadge.OWNER
            user.badge == "auto" || user.badge.isBlank() ->
                if (user.createdAtMs in 1 until OG_CUTOFF_MS) ProfileBadge.OG else ProfileBadge.NONE
            else -> ProfileBadge.fromKey(user.badge)
        }
    }
    val scope = rememberCoroutineScope()
    var share by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var sendingRequest by remember(user.uid) { mutableStateOf(false) }
    var actionFeedback by remember(user.uid) { mutableStateOf<String?>(null) }
    val myUid = ChatIdentity.currentUid()
    val isRealPeer = myUid != null && myUid != user.uid && !user.uid.startsWith("studio_demo_")
    var friendshipEntry by remember(myUid, user.uid) { mutableStateOf<FriendshipEntry?>(null) }
    var friendshipLoaded by remember(myUid, user.uid) { mutableStateOf(!isRealPeer) }
    LaunchedEffect(myUid, user.uid, isRealPeer) {
        if (!isRealPeer) {
            friendshipEntry = null
            friendshipLoaded = true
            return@LaunchedEffect
        }
        friendshipLoaded = false
        ChatRepository.observeFriendshipEntry(myUid!!, user.uid).collect { entry ->
            friendshipEntry = entry
            friendshipLoaded = true
        }
    }
    val peerState = when {
        !friendshipLoaded -> PeerFriendshipUiState.LOADING
        friendshipEntry?.status == FriendshipStatus.ACCEPTED -> PeerFriendshipUiState.FRIENDS
        friendshipEntry?.status == FriendshipStatus.PENDING && friendshipEntry?.requesterUid == myUid ->
            PeerFriendshipUiState.PENDING_SENT
        friendshipEntry?.status == FriendshipStatus.PENDING && friendshipEntry?.receiverUid == myUid ->
            PeerFriendshipUiState.PENDING_RECEIVED
        else -> PeerFriendshipUiState.NONE
    }
    val muted = Color(0xFF8B8D93)

    FullScreen(onClose) {
        Column(Modifier.fillMaxSize().background(Color.Black).verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth()) {
                ProfileBanner(height = 230.dp, colorArgb = user.avatarColorArgb, photo = null, bitmap = bannerBitmap)
                Box(
                    Modifier.matchParentSize().background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black)
                    )
                )
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Circle(Icons.AutoMirrored.Filled.ArrowBack, onClose)
                    if (r.onBlock != null) Box {
                        Circle(Icons.Default.MoreVert) { menu = true }
                        androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            r.onBlock.let { block ->
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text(tr("Blocca utente", "Block user"), color = Color(0xFFFF7A7A)) },
                                    onClick = { menu = false; onClose(); block() }
                                )
                            }
                        }
                    }
                }
                Row(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(user.displayName, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("@${user.username}", color = muted, fontSize = 14.sp)
                            if (peerBadge != ProfileBadge.NONE) {
                                ProfileBadgeChip(peerBadge)
                            }
                        }
                    }
                    AvatarBubble(user = user, size = 96.dp, accentColor = r.accent, openProfile = false)
                }
            }

            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(FollowersStats.formatCount(displayFollowersCount), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(tr("Follower", "Followers"), color = muted, fontSize = 13.5.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        val shared = r.onShared
                        when {
                            shared != null -> {
                                Action(tr("Foto condivise", "Shared photos"), true) { onClose(); shared() }
                            }
                            isRealPeer -> {
                                when (peerState) {
                                    PeerFriendshipUiState.LOADING -> {
                                        Action("…", primary = false, color = muted, enabled = false) {}
                                    }
                                    PeerFriendshipUiState.FRIENDS -> {
                                        Action(tr("Amici", "Friends"), primary = false, color = r.accent, enabled = false) {}
                                    }
                                    PeerFriendshipUiState.PENDING_SENT -> {
                                        Action(tr("Richiesta inviata", "Request sent"), primary = false, color = muted, enabled = false) {}
                                    }
                                    PeerFriendshipUiState.PENDING_RECEIVED -> {
                                        val entry = friendshipEntry
                                        Action(
                                            text = if (sendingRequest) tr("Accetto…", "Accepting…") else tr("Accetta richiesta", "Accept request"),
                                            primary = true,
                                            enabled = !sendingRequest && entry != null
                                        ) {
                                            if (!sendingRequest && entry != null) {
                                                sendingRequest = true
                                                actionFeedback = null
                                                scope.launch {
                                                    val ok = ChatRepository.acceptFriendRequest(entry.id, myUid!!).isSuccess
                                                    if (!ok) actionFeedback = tr("Errore nell'accettare", "Could not accept")
                                                    sendingRequest = false
                                                }
                                            }
                                        }
                                    }
                                    PeerFriendshipUiState.NONE -> {
                                        Action(
                                            text = actionFeedback ?: if (sendingRequest) tr("Invio…", "Sending…") else tr("Aggiungi agli amici", "Add friend"),
                                            primary = true,
                                            enabled = !sendingRequest
                                        ) {
                                            if (!sendingRequest) {
                                                sendingRequest = true
                                                actionFeedback = null
                                                scope.launch {
                                                    val res = ChatRepository.sendFriendRequest(myUid!!, user.uid)
                                                    if (res.isFailure) actionFeedback = tr("Non inviata", "Not sent")
                                                    sendingRequest = false
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Circle(Icons.Default.QrCode2) { share = true }
                }
                if (user.bio.isNotBlank()) Text(user.bio, color = Color.White, fontSize = 15.sp)
                if (user.createdAtMs > 0L) Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CalendarToday, null, tint = muted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        tr("Iscritto il ", "Joined ") + SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(user.createdAtMs)),
                        color = muted, fontSize = 13.sp
                    )
                }
            }

            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tr("Foto", "Photos"), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Spacer(Modifier.height(10.dp))
                Box(Modifier.size(44.dp, 3.dp).clip(CircleShape).background(r.accent))
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1C1D21)))
                Text("COMING SOON", color = muted, letterSpacing = 6.sp, fontSize = 13.sp, modifier = Modifier.padding(vertical = 64.dp))
            }
        }
    }
    if (share) ShareProfileScreen(user.username, user.avatarEmoji) { share = false }
}

@Composable
private fun Circle(icon: ImageVector, onClick: () -> Unit) = Box(
    Modifier.minimumInteractiveComponentSize().size(42.dp).clip(CircleShape).background(Color.Black.copy(0.45f)).clickable(onClick = onClick),
    contentAlignment = Alignment.Center
) { Icon(icon, null, tint = Color.White) }

private enum class PeerFriendshipUiState { LOADING, NONE, PENDING_SENT, PENDING_RECEIVED, FRIENDS }

@Composable
private fun Action(
    text: String,
    primary: Boolean,
    color: Color = Color.White,
    enabled: Boolean = true,
    onClick: () -> Unit
) = Box(
    Modifier.fillMaxWidth().height(48.dp).clip(CircleShape)
        .background(if (primary) Color.White else Color(0xFF1C1D21))
        .clickable(enabled = enabled, onClick = onClick),
    contentAlignment = Alignment.Center
) { Text(text, color = if (primary) Color.Black else color, fontWeight = FontWeight.SemiBold) }

// ─────────────────────────── Condivisione ───────────────────────────

private data class Theme(val name: String, val bg: Color, val ink: Int)
private val themes = listOf(
    Theme("CHIARO", Color(0xFFF4F4F6), 0xFFC17F0A.toInt()),
    Theme("VIOLA", Color(0xFF7C3AED), 0xFF5B21B6.toInt()),
    Theme("SCURO", Color(0xFF0B0C10), AColor.BLACK)
)

@Composable
fun ShareProfileScreen(username: String, emoji: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var index by remember { mutableIntStateOf(0) }
    val theme = themes[index]
    val card = remember(username, theme) { qrCard(username, theme.ink) }
    val onBg = if (index == 0) Color.Black else Color.White

    FullScreen(onDismiss) {
        Box(Modifier.fillMaxSize().background(theme.bg)) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Close, null, tint = onBg, modifier = Modifier.size(30.dp).clickable(onClick = onDismiss))
                Spacer(Modifier.weight(1f))
                Text(
                    theme.name, color = onBg, fontWeight = FontWeight.Bold, letterSpacing = 2.sp,
                    modifier = Modifier.clip(CircleShape).border(1.dp, onBg, CircleShape)
                        .clickable { index = (index + 1) % themes.size }.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.size(30.dp))
            }
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = 36.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(card.asImageBitmap(), "QR @$username", Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White).padding(vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ShareButton(Icons.Default.Share, tr("Condividi", "Share")) {
                        val uri = save(context, card, username)
                        val send = Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, ProfileLinks.link(username))
                        if (uri != null) send.setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        else send.setType("text/plain")
                        context.startActivity(Intent.createChooser(send, null))
                    }
                    ShareButton(Icons.Default.Link, tr("Copia link", "Copy link")) {
                        context.getSystemService(ClipboardManager::class.java)
                            .setPrimaryClip(ClipData.newPlainText("cameraXP", ProfileLinks.link(username)))
                        Toast.makeText(context, tr("Link copiato", "Link copied"), Toast.LENGTH_SHORT).show()
                    }
                    ShareButton(Icons.Default.Download, tr("Scarica", "Download")) {
                        val ok = save(context, card, username) != null
                        Toast.makeText(context, if (ok) tr("Salvato in galleria", "Saved") else tr("Salvataggio non riuscito", "Save failed"), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        Box(Modifier.size(56.dp).border(1.dp, Color(0xFFE3E5E8), CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.Black)
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Card 1000x1100: QR a puntini, occhi arrotondati, logo al centro, username. */
private fun qrCard(username: String, ink: Int): Bitmap {
    val m = Encoder.encode(ProfileLinks.link(username), ErrorCorrectionLevel.H).matrix
    val n = m.width
    val bmp = Bitmap.createBitmap(1000, 1100, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    c.drawColor(AColor.WHITE)
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink }
    val cell = 800f / n
    val left = 100f
    val top = 90f
    fun eye(x: Int, y: Int) = (x < 7 && y < 7) || (x >= n - 7 && y < 7) || (x < 7 && y >= n - 7)
    val mid = (n - 1) / 2f
    val hole = n * 0.12f
    for (y in 0 until n) for (x in 0 until n) {
        val center = kotlin.math.abs(x - mid) <= hole && kotlin.math.abs(y - mid) <= hole
        if (m.get(x, y).toInt() == 1 && !eye(x, y) && !center) {
            c.drawCircle(left + (x + 0.5f) * cell, top + (y + 0.5f) * cell, cell * 0.45f, fill)
        }
    }
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; style = Paint.Style.STROKE; strokeWidth = cell }
    listOf(0 to 0, n - 7 to 0, 0 to n - 7).forEach { (x, y) ->
        val l = left + x * cell
        val t = top + y * cell
        c.drawRoundRect(RectF(l + cell / 2, t + cell / 2, l + cell * 6.5f, t + cell * 6.5f), cell * 2, cell * 2, stroke)
        c.drawRoundRect(RectF(l + cell * 2, t + cell * 2, l + cell * 5, t + cell * 5), cell, cell, fill)
    }
    // Logo fotocamera al centro
    val cx = left + 400f
    val cy = top + 400f
    val logo = Paint(stroke).apply { strokeWidth = 14f }
    c.drawRoundRect(RectF(cx - 70, cy - 55, cx + 70, cy + 60), 30f, 30f, logo)
    c.drawCircle(cx, cy + 4, 30f, logo)
    c.drawCircle(cx + 40, cy - 28, 10f, fill)
    val text = Paint(fill).apply { textSize = 76f; textAlign = Paint.Align.CENTER; typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD) }
    val label = "@${username.uppercase()}"
    if (text.measureText(label) > 900f) text.textSize *= 900f / text.measureText(label)
    c.drawText(label, 500f, 1010f, text)
    return bmp
}

private fun save(context: Context, bmp: Bitmap, username: String): Uri? = runCatching {
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "cameraxp_qr_${username}_${System.currentTimeMillis()}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/cameraXP_QR")
    }
    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
    context.contentResolver.openOutputStream(uri)!!.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    uri
}.getOrNull()
