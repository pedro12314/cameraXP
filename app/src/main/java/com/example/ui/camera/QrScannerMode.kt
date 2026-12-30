package com.example.ui.camera

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.motion.BouncyIconButton
import com.example.ui.motion.bounceClick
import com.example.ui.motion.rememberIsLifecycleStarted
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

enum class QrContentKind {
    URL,
    WIFI,
    EMAIL,
    PHONE,
    SMS,
    GEO,
    CONTACT,
    PRODUCT,
    TEXT
}

data class QrScanResult(
    val rawValue: String,
    val displayValue: String,
    val kind: QrContentKind,
    val formatLabel: String,
    val normalizedBox: RectF?,
    val wifiSsid: String? = null,
    val wifiPassword: String? = null,
    val wifiEncryption: String? = null,
    val actionUri: String? = null,
    val timestampMs: Long = System.currentTimeMillis()
)

class QrCodeScannerEngine {
    private val scanner: BarcodeScanner = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
            .build()
    )

    suspend fun scanBitmap(bitmap: Bitmap): QrScanResult? {
        if (bitmap.isRecycled || bitmap.width < 16 || bitmap.height < 16) return null
        val image = InputImage.fromBitmap(bitmap, 0)
        val barcodes = suspendCancellableCoroutine<List<Barcode>> { cont ->
            scanner.process(image)
                .addOnSuccessListener { list ->
                    if (cont.isActive) cont.resume(list)
                }
                .addOnFailureListener { e ->
                    android.util.Log.e("QrEngine", "ML Kit ha fallito la scansione", e)
                    if (cont.isActive) cont.resume(emptyList())
                }
        }
        val first = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() } ?: return null
        val raw = first.rawValue ?: return null
        val display = first.displayValue?.takeIf { it.isNotBlank() } ?: raw
        val box = first.boundingBox?.let { r ->
            RectF(
                (r.left.toFloat() / bitmap.width).coerceIn(0f, 1f),
                (r.top.toFloat() / bitmap.height).coerceIn(0f, 1f),
                (r.right.toFloat() / bitmap.width).coerceIn(0f, 1f),
                (r.bottom.toFloat() / bitmap.height).coerceIn(0f, 1f)
            )
        }

        val formatLabel = when (first.format) {
            Barcode.FORMAT_QR_CODE -> "QR Code"
            Barcode.FORMAT_EAN_13 -> "EAN-13"
            Barcode.FORMAT_EAN_8 -> "EAN-8"
            Barcode.FORMAT_UPC_A -> "UPC-A"
            Barcode.FORMAT_UPC_E -> "UPC-E"
            Barcode.FORMAT_CODE_128 -> "Code 128"
            Barcode.FORMAT_CODE_39 -> "Code 39"
            Barcode.FORMAT_DATA_MATRIX -> "Data Matrix"
            Barcode.FORMAT_AZTEC -> "Aztec"
            Barcode.FORMAT_PDF417 -> "PDF417"
            else -> "Barcode"
        }

        return when (first.valueType) {
            Barcode.TYPE_URL -> QrScanResult(
                rawValue = raw,
                displayValue = first.url?.url ?: display,
                kind = QrContentKind.URL,
                formatLabel = formatLabel,
                normalizedBox = box,
                actionUri = first.url?.url ?: raw
            )
            Barcode.TYPE_WIFI -> {
                val w = first.wifi
                val enc = when (w?.encryptionType) {
                    Barcode.WiFi.TYPE_WPA -> "WPA/WPA2"
                    Barcode.WiFi.TYPE_WEP -> "WEP"
                    else -> "Open"
                }
                QrScanResult(
                    rawValue = raw,
                    displayValue = w?.ssid ?: display,
                    kind = QrContentKind.WIFI,
                    formatLabel = formatLabel,
                    normalizedBox = box,
                    wifiSsid = w?.ssid,
                    wifiPassword = w?.password,
                    wifiEncryption = enc
                )
            }
            Barcode.TYPE_EMAIL -> QrScanResult(
                rawValue = raw,
                displayValue = first.email?.address ?: display,
                kind = QrContentKind.EMAIL,
                formatLabel = formatLabel,
                normalizedBox = box,
                actionUri = "mailto:${first.email?.address ?: raw}"
            )
            Barcode.TYPE_PHONE -> QrScanResult(
                rawValue = raw,
                displayValue = first.phone?.number ?: display,
                kind = QrContentKind.PHONE,
                formatLabel = formatLabel,
                normalizedBox = box,
                actionUri = "tel:${first.phone?.number ?: raw}"
            )
            Barcode.TYPE_SMS -> QrScanResult(
                rawValue = raw,
                displayValue = first.sms?.phoneNumber ?: display,
                kind = QrContentKind.SMS,
                formatLabel = formatLabel,
                normalizedBox = box,
                actionUri = "smsto:${first.sms?.phoneNumber ?: ""}"
            )
            Barcode.TYPE_GEO -> {
                val geo = first.geoPoint
                val uri = if (geo != null) "geo:${geo.lat},${geo.lng}" else raw
                QrScanResult(
                    rawValue = raw,
                    displayValue = if (geo != null) "${geo.lat}, ${geo.lng}" else display,
                    kind = QrContentKind.GEO,
                    formatLabel = formatLabel,
                    normalizedBox = box,
                    actionUri = uri
                )
            }
            Barcode.TYPE_CONTACT_INFO -> {
                val name = first.contactInfo?.name?.formattedName
                val tel = first.contactInfo?.phones?.firstOrNull()?.number
                val label = listOfNotNull(name, tel).joinToString(" • ").ifBlank { display }
                QrScanResult(
                    rawValue = raw,
                    displayValue = label,
                    kind = QrContentKind.CONTACT,
                    formatLabel = formatLabel,
                    normalizedBox = box
                )
            }
            Barcode.TYPE_ISBN, Barcode.TYPE_PRODUCT -> QrScanResult(
                rawValue = raw,
                displayValue = display,
                kind = QrContentKind.PRODUCT,
                formatLabel = formatLabel,
                normalizedBox = box,
                actionUri = "https://www.google.com/search?q=${Uri.encode(raw)}"
            )
            else -> {
                val looksLikeUrl = raw.startsWith("http://", true) || raw.startsWith("https://", true) || raw.startsWith("cameraxp://u/", true)
                QrScanResult(
                    rawValue = raw,
                    displayValue = display,
                    kind = if (looksLikeUrl) QrContentKind.URL else QrContentKind.TEXT,
                    formatLabel = formatLabel,
                    normalizedBox = box,
                    actionUri = if (looksLikeUrl) raw else "https://www.google.com/search?q=${Uri.encode(raw)}"
                )
            }
        }
    }

    fun close() {
        try {
            scanner.close()
        } catch (_: Exception) {
        }
    }
}

@Composable
fun QrScannerOverlay(
    activeResult: QrScanResult?,
    history: List<QrScanResult>,
    accentColor: Color,
    visualStyleEffect: String,
    hazeState: HazeState?,
    trans: (String, String, String, String, String, String) -> String,
    onDismissResult: () -> Unit,
    onSelectFromHistory: (QrScanResult) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showHistorySheet by remember { mutableStateOf(false) }

    val isStarted = rememberIsLifecycleStarted()
    val sweepProgress = if (isStarted && activeResult == null) {
        val sweepTransition = rememberInfiniteTransition(label = "qr_sweep")
        sweepTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1700, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "qr_laser"
        ).value
    } else {
        0.5f
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Viewfinder reticle + detected bounding box
        Canvas(modifier = Modifier.fillMaxSize()) {
            val detectedBox = activeResult?.normalizedBox
            if (detectedBox != null) {
                val l = detectedBox.left * size.width
                val t = detectedBox.top * size.height
                val w = (detectedBox.width() * size.width).coerceAtLeast(48.dp.toPx())
                val h = (detectedBox.height() * size.height).coerceAtLeast(48.dp.toPx())
                drawRoundRect(
                    color = Color(0xFF34D399).copy(alpha = 0.20f),
                    topLeft = Offset(l, t),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                )
                drawRoundRect(
                    color = Color(0xFF34D399),
                    topLeft = Offset(l, t),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                    style = Stroke(width = 3.dp.toPx())
                )
            } else {
                // Centered Liquid Glass scanning frame
                val boxSize = minOf(size.width, size.height) * 0.62f
                val left = (size.width - boxSize) / 2f
                val top = (size.height - boxSize) * 0.42f
                val corner = 24.dp.toPx()
                val bracketLen = 34.dp.toPx()
                val stroke = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)

                // Subtle dim around outside or soft frame border
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.16f),
                    topLeft = Offset(left, top),
                    size = Size(boxSize, boxSize),
                    cornerRadius = CornerRadius(corner, corner),
                    style = Stroke(width = 1.dp.toPx())
                )

                // 4 Brackets
                drawPath(Path().apply {
                    moveTo(left, top + bracketLen)
                    lineTo(left, top + corner)
                    quadraticTo(left, top, left + corner, top)
                    lineTo(left + bracketLen, top)
                }, color = accentColor, style = stroke)

                drawPath(Path().apply {
                    moveTo(left + boxSize - bracketLen, top)
                    lineTo(left + boxSize - corner, top)
                    quadraticTo(left + boxSize, top, left + boxSize, top + corner)
                    lineTo(left + boxSize, top + bracketLen)
                }, color = accentColor, style = stroke)

                drawPath(Path().apply {
                    moveTo(left, top + boxSize - bracketLen)
                    lineTo(left, top + boxSize - corner)
                    quadraticTo(left, top + boxSize, left + corner, top + boxSize)
                    lineTo(left + bracketLen, top + boxSize)
                }, color = accentColor, style = stroke)

                drawPath(Path().apply {
                    moveTo(left + boxSize - bracketLen, top + boxSize)
                    lineTo(left + boxSize - corner, top + boxSize)
                    quadraticTo(left + boxSize, top + boxSize, left + boxSize, top + boxSize - corner)
                    lineTo(left + boxSize, top + boxSize - bracketLen)
                }, color = accentColor, style = stroke)

                // Animated laser sweep line
                val beamY = top + 14.dp.toPx() + (boxSize - 28.dp.toPx()) * sweepProgress
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, accentColor, Color.White, accentColor, Color.Transparent),
                        startX = left + 12.dp.toPx(),
                        endX = left + boxSize - 12.dp.toPx()
                    ),
                    start = Offset(left + 12.dp.toPx(), beamY),
                    end = Offset(left + boxSize - 12.dp.toPx(), beamY),
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Scanning hint + history chip when idle
        if (activeResult == null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 290.dp)
            ) {
                val pillShape = RoundedCornerShape(50)
                val pillMod = if (visualStyleEffect == "liquid_glass") {
                    Modifier.liquidGlass(shape = pillShape, hazeState = hazeState)
                } else {
                    Modifier
                        .clip(pillShape)
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(1.dp, Color.White.copy(alpha = 0.25f), pillShape)
                }
                Row(
                    modifier = pillMod.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = trans(
                            "Point at a QR code or barcode",
                            "Inquadra un QR code o codice a barre",
                            "Visez un QR code ou code-barres",
                            "Auf QR- oder Barcode richten",
                            "Apunta a un código QR o de barras",
                            "Наведите на QR или штрих-код"
                        ),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (history.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.14f))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(50))
                            .bounceClick { showHistorySheet = !showHistorySheet }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.History, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text(
                            text = "${history.size} " + trans("recent scans", "scansioni recenti", "scans récents", "letzte Scans", "escaneos recientes", "недавние"),
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Detected QR / Barcode Liquid Glass Result Card
        AnimatedVisibility(
            visible = activeResult != null,
            enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 }),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp)
                .padding(bottom = 265.dp)
        ) {
            if (activeResult != null) {
                QrResultCard(
                    result = activeResult,
                    accentColor = accentColor,
                    hazeState = hazeState,
                    trans = trans,
                    onCopy = { text ->
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("CAMERA_XP QR", text))
                        Toast.makeText(
                            context,
                            trans("Copied to clipboard", "Copiato negli appunti", "Copié", "Kopiert", "Copiado", "Скопировано"),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onOpenAction = { uriStr ->
                        try {
                            val target = Uri.parse(uriStr).normalizeScheme()
                            require(target.scheme in setOf("http", "https", "mailto", "tel", "sms", "smsto", "geo"))
                            val intent = Intent(Intent.ACTION_VIEW, target).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            Toast.makeText(
                                context,
                                trans("No app can open this link", "Nessuna app compatibile", "Aucune app compatible", "Keine App verfügbar", "Sin app compatible", "Нет приложения"),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onShare = { text ->
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(intent, trans("Share", "Condividi", "Partager", "Teilen", "Compartir", "Поделиться")))
                    },
                    onDismiss = onDismissResult
                )
            }
        }

        // Optional session history picker
        if (showHistorySheet && activeResult == null && history.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xEE14151B),
                border = androidx.compose.foundation.BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 340.dp)
                    .heightIn(max = 280.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = trans("Scan History", "Cronologia QR", "Historique", "Verlauf", "Historial", "История"),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        BouncyIconButton(onClick = { showHistorySheet = false }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(history) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .bounceClick {
                                        showHistorySheet = false
                                        onSelectFromHistory(item)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(qrKindIcon(item.kind), contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.formatLabel, color = accentColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text(item.displayValue, color = Color.White, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
private fun QrResultCard(
    result: QrScanResult,
    accentColor: Color,
    hazeState: HazeState?,
    trans: (String, String, String, String, String, String) -> String,
    onCopy: (String) -> Unit,
    onOpenAction: (String) -> Unit,
    onShare: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val cardShape = RoundedCornerShape(24.dp)
    val kindLabel = when (result.kind) {
        QrContentKind.URL -> trans("Web Link", "Link Web", "Lien Web", "Web-Link", "Enlace Web", "Ссылка")
        QrContentKind.WIFI -> "Wi-Fi"
        QrContentKind.EMAIL -> "Email"
        QrContentKind.PHONE -> trans("Phone", "Telefono", "Téléphone", "Telefon", "Teléfono", "Телефон")
        QrContentKind.SMS -> "SMS"
        QrContentKind.GEO -> trans("Location", "Posizione", "Position", "Standort", "Ubicación", "Гео")
        QrContentKind.CONTACT -> trans("Contact", "Contatto", "Contact", "Kontakt", "Contacto", "Контакт")
        QrContentKind.PRODUCT -> trans("Product", "Prodotto", "Produit", "Produkt", "Producto", "Товар")
        QrContentKind.TEXT -> trans("Text", "Testo", "Texte", "Text", "Texto", "Текст")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 360.dp)
            .clip(cardShape)
            .background(Color(0xF2111319))
            .border(1.2.dp, Color(0xFF34D399).copy(alpha = 0.65f), cardShape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF34D399).copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(qrKindIcon(result.kind), contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(18.dp))
                }
                Column {
                    Text(
                        text = "$kindLabel • ${result.formatLabel}",
                        color = Color(0xFF34D399),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = result.displayValue,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            BouncyIconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.Close, contentDescription = trans("Rescan", "Scansiona di nuovo", "Rescanner", "Neu scannen", "Reescanear", "Повторить"), tint = Color.White.copy(alpha = 0.8f))
            }
        }

        if (result.kind == QrContentKind.WIFI && !result.wifiPassword.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pass: ${result.wifiPassword} (${result.wifiEncryption ?: "WPA"})",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 12.sp
                )
                Text(
                    text = trans("Copy Pass", "Copia Pass", "Copier", "Kopieren", "Copiar", "Копир."),
                    color = accentColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .bounceClick { onCopy(result.wifiPassword) }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!result.actionUri.isNullOrBlank()) {
                val primaryLabel = when (result.kind) {
                    QrContentKind.URL -> trans("Open Link", "Apri Link", "Ouvrir", "Öffnen", "Abrir", "Открыть")
                    QrContentKind.PHONE -> trans("Call", "Chiama", "Appeler", "Anrufen", "Llamar", "Позвонить")
                    QrContentKind.EMAIL -> trans("Email", "Scrivi", "E-mail", "E-Mail", "Correo", "Письмо")
                    QrContentKind.GEO -> trans("Maps", "Mappa", "Carte", "Karte", "Mapa", "Карта")
                    else -> trans("Search", "Cerca", "Chercher", "Suchen", "Buscar", "Поиск")
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor)
                        .bounceClick { onOpenAction(result.actionUri) }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.OpenInNew, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(primaryLabel, color = Color.Black, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.14f))
                    .bounceClick { onCopy(result.rawValue) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text(trans("Copy", "Copia", "Copier", "Kopieren", "Copiar", "Копир."), color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }

            BouncyIconButton(
                onClick = { onShare(result.rawValue) },
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.14f))
            ) {
                Icon(Icons.Default.Share, contentDescription = "Share", tint = Color.White, modifier = Modifier.size(17.dp))
            }
        }
    }
}

private fun qrKindIcon(kind: QrContentKind): ImageVector = when (kind) {
    QrContentKind.URL -> Icons.Default.Language
    QrContentKind.WIFI -> Icons.Default.Wifi
    QrContentKind.EMAIL -> Icons.Default.Email
    QrContentKind.PHONE -> Icons.Default.Call
    QrContentKind.SMS -> Icons.Default.Sms
    QrContentKind.GEO -> Icons.Default.LocationOn
    QrContentKind.CONTACT -> Icons.Default.Person
    QrContentKind.PRODUCT -> Icons.Default.ShoppingBag
    QrContentKind.TEXT -> Icons.Default.TextFields
}
