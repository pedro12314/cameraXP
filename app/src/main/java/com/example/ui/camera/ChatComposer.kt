package com.example.ui.camera

// Barra messaggi in stile "vetro": [+]  [campo]  [fotocamera]  [invia quando c'è testo]

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.kyant.backdrop.Backdrop
import java.io.File

// Frosted liquid glass leggero con blur, rifrazione e bordo hairline da 0.5dp
@Composable
private fun Modifier.frostedGlass(shape: Shape, backdrop: Backdrop?): Modifier = this
    .liquidGlass(
        shape = shape,
        refractionHeight = 10.dp,
        refractionAmount = 14.dp,
        blurRadius = 18.dp,
        tint = Color(0xFF141720).copy(alpha = 0.52f),
        hasDepthEffect = true,
        chromaticAberration = false,
        backdrop = backdrop
    )
    .background(
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.06f),
                Color.White.copy(alpha = 0.01f)
            )
        ),
        shape
    )
    .border(
        width = 0.5.dp,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.14f),
                Color.White.copy(alpha = 0.08f)
            )
        ),
        shape = shape
    )

@Composable
fun ChatComposer(
    text: String,
    onTextChange: (String) -> Unit,
    canSend: Boolean,
    enabled: Boolean,
    accent: Color,
    trans: Trans6,
    backdrop: Backdrop? = null,
    placeholder: String? = null,
    onGallery: () -> Unit,
    onPhotoTaken: (Uri) -> Unit,
    onSend: () -> Unit
) {
    val context = LocalContext.current
    var shot by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) shot?.let { onPhotoTaken(Uri.parse(it)) }
    }

    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        GlassButton(Icons.Default.Add, "chat_attach_photo_button", enabled, backdrop, onClick = onGallery)

        Box(
            Modifier.weight(1f).heightIn(min = 48.dp).frostedGlass(RoundedCornerShape(24.dp), backdrop)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (text.isEmpty()) {
                Text(
                    text = placeholder ?: trans("Message", "Messaggio", "Message", "Nachricht", "Mensaje", "Сообщение"),
                    color = Color(0xFFF8FAFC).copy(if (enabled) 0.44f else 0.52f),
                    fontSize = if (placeholder != null) 14.sp else 15.sp,
                    maxLines = 1
                )
            }
            BasicTextField(
                value = text,
                onValueChange = { if (it.length <= InputValidation.MESSAGE_MAX) onTextChange(it) },
                enabled = enabled,
                textStyle = TextStyle(color = Color(0xFFF8FAFC).copy(if (enabled) 1f else 0.5f), fontSize = 15.sp),
                cursorBrush = SolidColor(accent),
                maxLines = 5,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (enabled && canSend) onSend() }),
                modifier = Modifier.fillMaxWidth().testTag("chat_message_input")
            )
        }

        GlassButton(Icons.Outlined.PhotoCamera, "chat_camera_button", enabled, backdrop) {
            runCatching {
                val dir = File(context.cacheDir, "images").apply { mkdirs() }
                val file = File(dir, "chat_${System.currentTimeMillis()}.jpg")
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                shot = uri.toString()
                camera.launch(uri)
            }
        }

        AnimatedVisibility(enabled && canSend, enter = expandHorizontally(), exit = shrinkHorizontally()) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(accent).testTag("chat_send_button")
                    .clickable(onClick = onSend),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send, trans("Send", "Invia", "Envoyer", "Senden", "Enviar", "Отправить"),
                    tint = if (accent.luminance() > 0.55f) Color.Black else Color.White, modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun GlassButton(icon: ImageVector, tag: String, enabled: Boolean, backdrop: Backdrop?, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).frostedGlass(CircleShape, backdrop).testTag(tag).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = Color(0xFFF8FAFC).copy(if (enabled) 0.92f else 0.38f), modifier = Modifier.size(22.dp)) }
}
