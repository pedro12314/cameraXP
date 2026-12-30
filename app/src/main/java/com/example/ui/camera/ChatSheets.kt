package com.example.ui.camera

// =============================================================================
//  FOGLI DELLA CONVERSAZIONE
//  • ChatCustomizeSheet (tre puntini): bolle + sfondo con anteprima live
//  • PeerProfileSheet (tap su avatar/nome): profilo, foto condivise, blocca
// =============================================================================

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SheetColor = Color(0xFF12141C)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatCustomizeSheet(chatId: String, accent: Color, trans: Trans6, onDismiss: () -> Unit) {
    val context = LocalContext.current
    remember {
        ChatBubbleSettings.load(context)
        ChatBackgroundSettings.load(context)
    }

    val hadOverride = ChatBubbleSettings.hasOverride(chatId) || ChatBackgroundSettings.hasOverride(chatId)
    var bubble by remember { mutableStateOf(ChatBubbleSettings.presetFor(chatId)) }
    var background by remember { mutableStateOf(ChatBackgroundSettings.styleFor(chatId)) }
    var onlyThisChat by remember { mutableStateOf(hadOverride) }
    val preview = remember(bubble, accent) { bubble.design(accent).resolve() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SheetColor
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                trans("Customize chat", "Personalizza chat", "Personnaliser", "Chat anpassen", "Personalizar chat", "Настроить чат"),
                color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold
            )

            // Anteprima live
            Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF0B0E16))) {
                if (background != ChatBackgroundStyle.OFF) {
                    AnimatedChatBackground(style = background, accent = accent)
                }
                Column(
                    Modifier.fillMaxSize().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
                ) {
                    PreviewBubble(trans("Seen the photos?", "Hai visto le foto?", "Tu as vu les photos ?", "Fotos gesehen?", "¿Viste las fotos?", "Видел фото?"), false, preview)
                    PreviewBubble(trans("Yes, great!", "Sì, stupende!", "Oui, superbes !", "Ja, super!", "¡Sí, geniales!", "Да, отличные!"), true, preview)
                }
            }

            Text(trans("Bubbles", "Bolle", "Bulles", "Blasen", "Burbujas", "Пузыри"), color = Color.White.copy(0.7f), fontSize = 13.sp)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(BubblePreset.entries, key = { it.name }) { preset ->
                    val thumb = remember(preset, accent) { preset.design(accent).resolve() }
                    val shape = RoundedCornerShape(16.dp)
                    Column(
                        Modifier
                            .clip(shape)
                            .border(1.5.dp, if (preset == bubble) accent else Color.White.copy(0.12f), shape)
                            .clickable { bubble = preset }
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(Modifier.size(52.dp, 16.dp).bubbleSurface(thumb.theirs))
                        Box(Modifier.size(52.dp, 16.dp).bubbleSurface(thumb.mine))
                        Text(
                            when (preset) {
                                BubblePreset.SOLID -> trans("Classic", "Classico", "Classique", "Klassisch", "Clásico", "Классика")
                                BubblePreset.GLASS -> trans("Glass", "Vetro", "Verre", "Glas", "Cristal", "Стекло")
                                BubblePreset.OUTLINE -> trans("Outline", "Contorno", "Contour", "Umriss", "Contorno", "Контур")
                                BubblePreset.GRADIENT -> trans("Gradient", "Sfumato", "Dégradé", "Verlauf", "Degradado", "Градиент")
                                BubblePreset.PILL -> trans("Pill", "Pillola", "Pilule", "Pille", "Píldora", "Капсула")
                                BubblePreset.EDGE -> trans("Edge", "Linea", "Liseré", "Kante", "Borde", "Линия")
                            },
                            color = Color.White.copy(0.85f), fontSize = 11.sp
                        )
                    }
                }
            }

            Text(trans("Background", "Sfondo", "Fond", "Hintergrund", "Fondo", "Фон"), color = Color.White.copy(0.7f), fontSize = 13.sp)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ChatBackgroundStyle.entries, key = { it.name }) { style ->
                    FilterChip(
                        selected = style == background,
                        onClick = { background = style },
                        label = {
                            Text(
                                when (style) {
                                    ChatBackgroundStyle.OFF -> trans("None", "Nessuno", "Aucun", "Keiner", "Ninguno", "Нет")
                                    ChatBackgroundStyle.STATIC -> trans("Static", "Statico", "Statique", "Statisch", "Estático", "Статичный")
                                    ChatBackgroundStyle.STARS -> trans("Stars", "Stelle", "Étoiles", "Sterne", "Estrellas", "Звёзды")
                                    ChatBackgroundStyle.AURORA -> "Aurora"
                                }
                            )
                        }
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    trans("Pause on battery saver", "Ferma con risparmio energetico", "Pause en économie d’énergie", "Bei Energiesparen anhalten", "Pausar con ahorro de batería", "Пауза при энергосбережении"),
                    color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = ChatBackgroundSettings.respectPowerSaver,
                    onCheckedChange = { ChatBackgroundSettings.setRespectPowerSaver(context, it) }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !onlyThisChat, onClick = { onlyThisChat = false },
                    label = { Text(trans("All chats", "Tutte le chat", "Toutes", "Alle Chats", "Todos", "Все чаты")) })
                FilterChip(selected = onlyThisChat, onClick = { onlyThisChat = true },
                    label = { Text(trans("This chat only", "Solo questa chat", "Ce chat", "Nur dieser Chat", "Solo este chat", "Только этот")) })
            }

            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (onlyThisChat) {
                        ChatBubbleSettings.apply(context, bubble, chatId)
                        ChatBackgroundSettings.selectForChat(context, chatId, background)
                    } else {
                        ChatBubbleSettings.apply(context, bubble, null)
                        ChatBackgroundSettings.selectStyle(context, background)
                        ChatBubbleSettings.clearOverride(context, chatId)
                        ChatBackgroundSettings.clearOverride(context, chatId)
                    }
                    onDismiss()
                }
            ) { Text(trans("Apply", "Applica", "Appliquer", "Anwenden", "Aplicar", "Применить")) }
        }
    }
}

@Composable
private fun PreviewBubble(text: String, isMine: Boolean, style: ResolvedBubbleStyle) {
    val s = style.side(isMine)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start) {
        Text(
            text, color = s.text, fontSize = 14.sp,
            modifier = Modifier.widthIn(max = 240.dp).bubbleSurface(s).padding(horizontal = 14.dp, vertical = 9.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeerProfileSheet(
    chat: ChatSummary,
    sharedCount: Int,
    accentColor: Color,
    trans: Trans6,
    onOpenShared: () -> Unit,
    onBlock: () -> Unit,
    onDismiss: () -> Unit
) {
    val peer = chat.peer
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SheetColor) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AvatarBubble(user = peer, fallbackLabel = chat.peerUid, size = 96.dp, accentColor = accentColor)
            Text(peer?.displayName ?: chat.peerUid, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (peer != null) {
                Text("@${peer.username}", color = accentColor, fontSize = 13.sp)
                if (peer.bio.isNotBlank()) {
                    Text(peer.bio, color = Color.White.copy(0.8f), fontSize = 14.sp, textAlign = TextAlign.Center)
                }
                if (peer.createdAtMs > 0L) {
                    val since = remember(peer.createdAtMs) {
                        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(peer.createdAtMs))
                    }
                    Text(
                        trans("Member since", "Su cameraXP da", "Membre depuis", "Dabei seit", "Miembro desde", "С нами с") + " " + since,
                        color = Color.White.copy(0.5f), fontSize = 12.sp
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onOpenShared, modifier = Modifier.fillMaxWidth()) {
                Text(trans("Shared photos", "Foto condivise", "Photos partagées", "Geteilte Fotos", "Fotos compartidas", "Общие фото") + " ($sharedCount)")
            }
            TextButton(onClick = onBlock, modifier = Modifier.fillMaxWidth()) {
                Text(trans("Block user", "Blocca utente", "Bloquer", "Nutzer blockieren", "Bloquear", "Заблокировать"), color = Color(0xFFFF7A7A))
            }
        }
    }
}
