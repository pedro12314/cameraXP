package com.example.ui.camera

/*
 * ChatInboxSheet.kt – Inbox delle richieste di amicizia ricevute e inviate (in attesa).
 * Si apre dal tasto Inbox in alto nella lista chat. Permette di accettare/rifiutare
 * le richieste ricevute e di vedere/annullare le richieste inviate in sospeso.
 */

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.motion.bounceClick

@Composable
fun ChatInboxDialog(
    requests: List<FriendshipEntry>,
    busyIds: Set<String>,
    accentColor: Color,
    trans: (String, String, String, String, String, String) -> String,
    onAccept: (FriendshipEntry) -> Unit,
    onDecline: (FriendshipEntry) -> Unit,
    onDismiss: () -> Unit,
    sentRequests: List<FriendshipEntry> = emptyList(),
    onCancelSent: (FriendshipEntry) -> Unit = onDecline
) {
    // Memorizza quale pulsante (true = accetta, false = rifiuta/annulla) ha avviato il caricamento per mostrare lo spinner corretto.
    var activeActionById by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }

    LaunchedEffect(busyIds) {
        if (activeActionById.isNotEmpty()) {
            val cleaned = activeActionById.filterKeys { it in busyIds }
            if (cleaned.size != activeActionById.size) {
                activeActionById = cleaned
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val shape = RoundedCornerShape(28.dp)
        val receivedLabel = trans("Received", "Ricevute", "Reçues", "Erhalten", "Recibidas", "Входящие")
        val sentLabel = trans("Sent", "Inviate", "Envoyées", "Gesendet", "Enviadas", "Отправленные")
        val pendingLabel = trans("Pending", "In attesa", "En attente", "Ausstehend", "Pendiente", "Ожидание")

        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(shape)
                .background(Color(0xE8161820), shape)
                .border(0.5.dp, Color.White.copy(alpha = 0.14f), shape)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // intestazione
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = trans("Inbox", "Inbox", "Boîte de réception", "Posteingang", "Bandeja de entrada", "Входящие"),
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = buildString {
                            append(receivedLabel)
                            append(" · ")
                            append(requests.size)
                            append("   •   ")
                            append(sentLabel)
                            append(" · ")
                            append(sentRequests.size)
                        },
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 12.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .testTag("chat_inbox_close_button")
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

            if (requests.isEmpty() && sentRequests.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = trans(
                            "No friend requests right now.",
                            "Nessuna richiesta di amicizia al momento.",
                            "Aucune demande d'ami pour le moment.",
                            "Gerade keine Freundschaftsanfragen.",
                            "No hay solicitudes de amistad por ahora.",
                            "Сейчас нет запросов в друзья."
                        ),
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (requests.isNotEmpty()) {
                        item(key = "inbox_section_received") {
                            Text(
                                text = "$receivedLabel · ${requests.size}",
                                color = Color.White.copy(alpha = 0.55f),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                        items(requests, key = { "inbox_${it.id}" }) { entry ->
                            val busy = entry.id in busyIds
                            val isAcceptLoading = busy && activeActionById[entry.id] != false
                            val isDeclineLoading = busy && activeActionById[entry.id] == false

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0x1FE6EAF2), RoundedCornerShape(14.dp))
                                    .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                        color = Color.White.copy(alpha = 0.48f),
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = if (busy) 0.04f else 0.07f))
                                        .alpha(if (busy && !isDeclineLoading) 0.45f else 1f)
                                        .testTag("chat_inbox_decline_${entry.id}")
                                        .bounceClick(enabled = !busy) {
                                            activeActionById = activeActionById + (entry.id to false)
                                            onDecline(entry)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isDeclineLoading) {
                                        CircularProgressIndicator(
                                            color = Color.White.copy(alpha = 0.72f),
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = trans("Decline", "Rifiuta", "Refuser", "Ablehnen", "Rechazar", "Отклонить"),
                                            tint = Color.White.copy(alpha = 0.78f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(if (busy) Color.White.copy(alpha = 0.65f) else Color.White)
                                        .alpha(if (busy && !isAcceptLoading) 0.45f else 1f)
                                        .testTag("chat_inbox_accept_${entry.id}")
                                        .bounceClick(enabled = !busy) {
                                            activeActionById = activeActionById + (entry.id to true)
                                            onAccept(entry)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isAcceptLoading) {
                                        CircularProgressIndicator(
                                            color = Color.Black,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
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
                        }
                    }

                    if (sentRequests.isNotEmpty()) {
                        item(key = "inbox_section_sent") {
                            Text(
                                text = "$sentLabel · $pendingLabel · ${sentRequests.size}",
                                color = Color.White.copy(alpha = 0.55f),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp,
                                modifier = Modifier.padding(
                                    start = 4.dp,
                                    end = 4.dp,
                                    top = if (requests.isNotEmpty()) 8.dp else 2.dp,
                                    bottom = 2.dp
                                )
                            )
                        }
                        items(sentRequests, key = { "inbox_sent_${it.id}" }) { entry ->
                            val busy = entry.id in busyIds

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0x18242834), RoundedCornerShape(14.dp))
                                    .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                        color = Color.White.copy(alpha = 0.48f),
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color(0x2ED97706))
                                        .border(0.5.dp, Color(0x38FBBF24), RoundedCornerShape(999.dp))
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = pendingLabel,
                                        color = Color(0xFFFBBF24),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = if (busy) 0.04f else 0.07f))
                                        .testTag("chat_inbox_cancel_sent_${entry.id}")
                                        .bounceClick(enabled = !busy) {
                                            activeActionById = activeActionById + (entry.id to false)
                                            onCancelSent(entry)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (busy) {
                                        CircularProgressIndicator(
                                            color = Color.White.copy(alpha = 0.72f),
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = trans("Cancel request", "Annulla richiesta", "Annuler la demande", "Anfrage abbrechen", "Cancelar solicitud", "Отменить запрос"),
                                            tint = Color.White.copy(alpha = 0.78f),
                                            modifier = Modifier.size(18.dp)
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
}
