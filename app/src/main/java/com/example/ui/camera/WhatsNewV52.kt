package com.example.ui.camera

// =============================================================================
//  WHAT'S NEW — V 5.2
//  Pagina 0: riepilogo con badge NEW / IMPROVED
//  Pagine 1–6: una per tema, con hero animato disegnato in Canvas (nessun drawable)
// =============================================================================

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TabletAndroid
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Numero di pagine del pannello (riepilogo + 8 approfondimenti). */
const val WHATS_NEW_V52_PAGES = 9


private data class V52Item(val icon: ImageVector, val title: String, val badge: String, val desc: String)

private enum class V52Hero { APP_ICON, PROFILE, BADGE, CHAT, PRO_MODE, TABLET, UPDATE, MOTION }

private fun v52Items(trans: (String, String, String, String, String, String) -> String): List<V52Item> = listOf(
    V52Item(
        Icons.Default.Apps,
        trans("App icon", "Scelta icona app", "Icône de l'app", "App-Symbol", "Icono de la app", "Иконка приложения"),
        "NEW",
        trans("Pick the launcher icon you like best, Christmas included.",
              "Scegli l'icona della home che preferisci, anche quella natalizia.",
              "Choisissez l'icône qui vous plaît, y compris celle de Noël.",
              "Wähle das Symbol, das dir gefällt, auch das Weihnachtssymbol.",
              "Elige el icono que más te guste, incluido el navideño.",
              "Выберите иконку, которая нравится, включая новогоднюю.")
    ),
    V52Item(
        Icons.Default.Person,
        trans("Profiles", "Profili", "Profils", "Profile", "Perfiles", "Профили"),
        "NEW",
        trans("Local accounts with photo, banner, frames, bio and encrypted backup.",
              "Account locali con foto, banner, cornici, bio e backup cifrato.",
              "Comptes locaux avec photo, bannière, cadres, bio et sauvegarde chiffrée.",
              "Lokale Konten mit Foto, Banner, Rahmen, Bio und verschlüsseltem Backup.",
              "Cuentas locales con foto, banner, marcos, bio y copia cifrada.",
              "Локальные аккаунты с фото, баннером, рамками, описанием и зашифрованной копией.")
    ),
    V52Item(
        Icons.Default.Verified,
        trans("Profile badge", "Badge profilo", "Badge de profil", "Profil-Badge", "Insignia de perfil", "Значок профиля"),
        "NEW",
        trans("The OG badge shows next to your username for members who joined by January 15, 2027.",
              "Il badge OG compare accanto allo username per chi si è iscritto entro il 15 gennaio 2027.",
              "Le badge OG apparaît à côté du nom pour les membres inscrits jusqu'au 15 janvier 2027.",
              "Das OG-Abzeichen erscheint neben dem Namen für Mitglieder bis 15. Januar 2027.",
              "La insignia OG aparece junto al usuario para miembros hasta el 15 de enero de 2027.",
              "Значок OG рядом с именем для участников, зарегистрированных до 15 января 2027 года.")
    ),
    V52Item(
        Icons.Default.Chat,
        trans("Chats", "Chat", "Chats", "Chats", "Chats", "Чаты"),
        "NEW",
        trans("A Chat tab inside the profile area, with community links.",
              "Una scheda Chat nell'area profilo, con i link della community.",
              "Un onglet Chat dans l'espace profil, avec les liens de la communauté.",
              "Ein Chat-Tab im Profilbereich, mit Community-Links.",
              "Una pestaña de Chat en el área de perfil, con enlaces de la comunidad.",
              "Вкладка «Чат» в разделе профиля со ссылками на сообщество.")
    ),
    V52Item(
        Icons.Default.AutoAwesome,
        trans("OG theme", "Tema OG", "Thème OG", "OG-Design", "Tema OG", "Тема OG"),
        "NEW",
        trans("The OG frame and badge style for early members.",
              "Cornice e stile OG per i membri della prima ora.",
              "Cadre et style OG pour les membres de la première heure.",
              "OG-Rahmen und -Stil für frühe Mitglieder.",
              "Marco y estilo OG para los primeros miembros.",
              "Рамка и стиль OG для первых участников.")
    ),
    V52Item(
        Icons.Default.Tune,
        trans("Pro mode redesign", "Redesign modalità Pro", "Refonte mode Pro", "Pro-Modus-Redesign", "Rediseño modo Pro", "Редизайн режима Pro"),
        "IMPROVED",
        trans("Live histogram, waveform, manual exposure ring and a cinema-style instrument panel.",
              "Istogramma live, waveform, ghiera esposizione manuale e pannello strumenti in stile cinema.",
              "Histogramme en direct, forme d'onde, bague d'exposition manuelle et panneau style cinéma.",
              "Live-Histogramm, Wellenform, manueller Belichtungsring und Instrumentenpanel im Kino-Stil.",
              "Histograma en vivo, forma de onda, anillo de exposición manual y panel estilo cine.",
              "Живая гистограмма, осциллограмма, кольцо ручной экспозиции и панель в кино-стиле.")
    ),
    V52Item(
        Icons.Default.TabletAndroid,
        trans("Tablet app redesign", "Redesign app tablet", "Refonte app tablette", "Tablet-App-Redesign", "Rediseño app tablet", "Редизайн для планшетов"),
        "NEW",
        trans("Adaptive layout for tablets and foldables — side-by-side controls and dual-pane viewfinder included.",
              "Layout adattivo per tablet e pieghevoli con controlli laterali e mirino a doppio pannello.",
              "Mise en page adaptative pour tablettes et pliables avec commandes latérales et double panneau.",
              "Adaptives Layout für Tablets und Foldables mit seitlicher Steuerung und Dual-Pane-Sucher.",
              "Diseño adaptativo para tablets y plegables con controles laterales y visor de doble panel.",
              "Адаптивный макет для планшетов и складных устройств с боковыми элементами управления.")
    ),
    V52Item(
        Icons.Default.SystemUpdate,
        trans("In-app updates", "Aggiornamenti in app", "Mises à jour", "In-App-Updates", "Actualizaciones", "Обновления в приложении"),
        "IMPROVED",
        trans("New update panel with release notes and one-tap install.",
              "Nuovo pannello aggiornamenti con note di rilascio e installazione in un tocco.",
              "Nouveau panneau de mise à jour avec notes de version et installation en un geste.",
              "Neues Update-Panel mit Versionshinweisen und Installation mit einem Tipp.",
              "Nuevo panel de actualización con notas de versión e instalación con un toque.",
              "Новая панель обновления с описанием версии и установкой в одно касание.")
    ),
    V52Item(
        Icons.Default.Collections,
        trans("Bug fixes", "Correzione bug", "Corrections", "Fehlerbehebungen", "Correcciones", "Исправления"),
        "IMPROVED",
        trans("Stability fixes across camera, gallery and profile.",
              "Correzioni di stabilità su fotocamera, galleria e profilo.",
              "Corrections de stabilité pour la caméra, la galerie et le profil.",
              "Stabilitätsfixes für Kamera, Galerie und Profil.",
              "Correcciones de estabilidad en cámara, galería y perfil.",
              "Исправления стабильности камеры, галереи и профиля.")
    ),
    V52Item(
        Icons.Default.Animation,
        trans("New animations", "Nuove animazioni", "Nouvelles animations", "Neue Animationen", "Nuevas animaciones", "Новые анимации"),
        "NEW",
        trans("Smoother transitions and bounce motion across menus and dialogs.",
              "Transizioni più fluide e rimbalzi nei menu e nei dialog.",
              "Transitions plus fluides et rebonds dans les menus et boîtes de dialogue.",
              "Flüssigere Übergänge und Bounce-Effekte in Menüs und Dialogen.",
              "Transiciones más fluidas y rebotes en menús y diálogos.",
              "Более плавные переходы и анимации отскока в меню и диалогах.")
    )
)

// ─────────────────────────── Entry point ───────────────────────────

/** Contenuto della pagina [page] (0 = riepilogo, 1–8 = approfondimenti). */
@Composable
fun WhatsNewV52Page(page: Int, accentColor: Color, trans: (String, String, String, String, String, String) -> String) {
    val items = remember(page) { v52Items(trans) }
    when (page) {
        0 -> V52Overview(items, accentColor, trans)
        1 -> V52Detail(trans("App icon", "Scelta icona app", "Icône", "App-Symbol", "Icono", "Иконка"), V52Hero.APP_ICON, listOf(items[0]), accentColor, trans)
        2 -> V52Detail(trans("Profiles", "Profili", "Profils", "Profile", "Perfiles", "Профили"), V52Hero.PROFILE, listOf(items[1]), accentColor, trans)
        3 -> V52Detail(trans("Profile badge & OG", "Badge profilo e OG", "Badge & OG", "Badge & OG", "Insignia y OG", "Значок и OG"), V52Hero.BADGE, listOf(items[2], items[4]), accentColor, trans)
        4 -> V52Detail(trans("Chats", "Chat", "Chats", "Chats", "Chats", "Чаты"), V52Hero.CHAT, listOf(items[3]), accentColor, trans)
        5 -> V52Detail(trans("Pro mode redesign", "Redesign modalità Pro", "Refonte mode Pro", "Pro-Modus-Redesign", "Rediseño modo Pro", "Редизайн режима Pro"), V52Hero.PRO_MODE, listOf(items[5]), accentColor, trans)
        6 -> V52Detail(trans("Tablet app redesign", "Redesign app tablet", "Refonte app tablette", "Tablet-App-Redesign", "Rediseño app tablet", "Редизайн для планшетов"), V52Hero.TABLET, listOf(items[6]), accentColor, trans)
        7 -> V52Detail(trans("Updates", "Aggiornamenti", "Mises à jour", "Updates", "Actualizaciones", "Обновления"), V52Hero.UPDATE, listOf(items[7]), accentColor, trans)
        else -> V52Detail(trans("Fixes & motion", "Fix e animazioni", "Corrections & motion", "Fixes & Motion", "Correcciones y motion", "Исправления и анимации"), V52Hero.MOTION, listOf(items[8], items[9]), accentColor, trans)
    }
}

// ─────────────────────────── Pagina riepilogo ───────────────────────────

@Composable
private fun V52Overview(items: List<V52Item>, accentColor: Color, trans: (String, String, String, String, String, String) -> String) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = accentColor.copy(alpha = 0.14f),
            border = androidx.compose.foundation.BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
        ) {
            Row(
                Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.AutoAwesome, null, tint = accentColor, modifier = Modifier.size(14.dp))
                Text("cameraXP", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("V 5.2", color = accentColor, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
            }
        }
        Text(
            text = trans("What's new\nin V 5.2", "Novità\nin V 5.2", "Quoi de neuf\ndans V 5.2", "Neu in\nV 5.2", "Novedades\nen V 5.2", "Что нового\nв V 5.2"),
            color = Color.White,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, lineHeight = 32.sp)
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White.copy(alpha = 0.05f))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(22.dp))
                .padding(vertical = 6.dp)
        ) {
            items.forEachIndexed { i, item ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(accentColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) { Icon(item.icon, null, tint = accentColor, modifier = Modifier.size(18.dp)) }
                    Text(
                        item.title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f), maxLines = 1
                    )
                    V52Badge(item.badge)
                }
                if (i < items.size - 1) {
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = Color.White.copy(alpha = 0.06f), thickness = 0.5.dp)
                }
            }
        }
    }
}

@Composable
private fun V52Badge(badge: String) {
    val improved = badge == "IMPROVED"
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = if (improved) Color(0xFF1A3A6A) else Color(0xFF1A4A1A)
    ) {
        Text(
            badge,
            color = if (improved) Color(0xFF64B5F6) else Color(0xFF81C784),
            fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

// ─────────────────────────── Pagina di approfondimento ───────────────────────────

@Composable
private fun V52Detail(
    headline: String,
    hero: V52Hero,
    items: List<V52Item>,
    accentColor: Color,
    trans: (String, String, String, String, String, String) -> String
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            "NEW IN V 5.2",
            color = accentColor,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
        )
        Text(
            headline,
            color = Color.White,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, lineHeight = 32.sp)
        )
        V52HeroBox(hero, accentColor)
        items.forEach { item ->
            val shape = RoundedCornerShape(18.dp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
                    .padding(14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) { Icon(item.icon, null, tint = accentColor, modifier = Modifier.size(20.dp)) }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(item.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        V52Badge(item.badge)
                    }
                    Text(item.desc, color = Color.White.copy(alpha = 0.62f), fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
        }
    }
}

// ─────────────────────────── Hero animati ───────────────────────────

@Composable
private fun V52HeroBox(hero: V52Hero, accentColor: Color) {
    val inf = rememberInfiniteTransition(label = "v52hero")
    val t by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "t")
    val spin by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart), label = "spin")

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(190.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.radialGradient(listOf(accentColor.copy(alpha = 0.18f), Color(0xFF0C0C12), Color(0xFF08080E))))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(24.dp))
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val u = density            // 1 dp in px
        val white = Color.White

        when (hero) {
            V52Hero.APP_ICON -> {
                // griglia di icone con una selezionata che pulsa
                val palette = listOf(Color(0xFF42A5F5), Color(0xFFEF5350), Color(0xFF66BB6A), Color(0xFFFFCA28))
                val s = 40f * u; val gap = 14f * u
                val left = cx - (2 * s + gap) / 2f; val top = cy - (2 * s + gap) / 2f
                for (i in 0 until 4) {
                    val x = left + (i % 2) * (s + gap); val y = top + (i / 2) * (s + gap)
                    val sel = i == 2
                    val pad = if (sel) 4f * u * t else 0f
                    drawRoundRect(palette[i], Offset(x - pad, y - pad), Size(s + pad * 2, s + pad * 2), CornerRadius(12f * u))
                    if (sel) drawRoundRect(white, Offset(x - pad - 3f * u, y - pad - 3f * u), Size(s + pad * 2 + 6f * u, s + pad * 2 + 6f * u), CornerRadius(14f * u), style = Stroke(2f * u))
                }
            }
            V52Hero.PROFILE -> {
                // avatar con cornice che ruota
                val r = 42f * u
                drawCircle(accentColor.copy(alpha = 0.55f), r, Offset(cx, cy))
                for (k in 0 until 12) {
                    val a = Math.toRadians((spin + k * 30f).toDouble())
                    drawCircle(
                        if (k % 2 == 0) accentColor else white.copy(alpha = 0.7f), 4f * u,
                        Offset(cx + (r + 12f * u) * cos(a).toFloat(), cy + (r + 12f * u) * sin(a).toFloat())
                    )
                }
                drawCircle(white.copy(alpha = 0.9f), 14f * u, Offset(cx, cy - 6f * u))
                drawArc(white.copy(alpha = 0.9f), 180f, 180f, false, Offset(cx - 26f * u, cy + 8f * u), Size(52f * u, 40f * u))
            }
            V52Hero.BADGE -> {
                // pillola OG che pulsa
                val w = 110f * u + 10f * u * t; val h = 42f * u
                drawRoundRect(
                    Brush.horizontalGradient(listOf(Color(0xFF0D9488), Color(0xFF22D3EE))),
                    Offset(cx - w / 2f, cy - h / 2f), Size(w, h), CornerRadius(12f * u)
                )
                for (i in 0 until 3) {
                    val rr = (34f + i * 26f + t * 14f) * u
                    drawCircle(accentColor.copy(alpha = 0.22f - i * 0.06f), rr, Offset(cx, cy), style = Stroke(2f * u))
                }
            }
            V52Hero.CHAT -> {
                // due bolle che scivolano
                val a = (t * 16f) * u
                drawRoundRect(white.copy(alpha = 0.12f), Offset(cx - 110f * u + a, cy - 44f * u), Size(120f * u, 36f * u), CornerRadius(16f * u))
                drawRoundRect(accentColor.copy(alpha = 0.85f), Offset(cx - 10f * u - a, cy + 6f * u), Size(120f * u, 36f * u), CornerRadius(16f * u))
            }
            V52Hero.PRO_MODE -> {
                // ghiera manuale Pro con tacche e istogramma animato
                val r = 56f * u
                drawCircle(white.copy(alpha = 0.14f), r, Offset(cx, cy + 10f * u), style = Stroke(2f * u))
                for (i in 0 until 13) {
                    val deg = 180f + i * 15f
                    val a = Math.toRadians(deg.toDouble())
                    val isMajor = i % 3 == 0
                    val inner = r - (if (isMajor) 12f else 7f) * u
                    drawLine(
                        color = if (i <= (2 + (t * 9).toInt())) accentColor else white.copy(alpha = 0.35f),
                        start = Offset(cx + inner * cos(a).toFloat(), (cy + 10f * u) + inner * sin(a).toFloat()),
                        end = Offset(cx + r * cos(a).toFloat(), (cy + 10f * u) + r * sin(a).toFloat()),
                        strokeWidth = (if (isMajor) 3f else 1.8f) * u,
                        cap = StrokeCap.Round
                    )
                }
                val sweepAngle = Math.toRadians((195f + t * 150f).toDouble())
                drawLine(
                    color = accentColor,
                    start = Offset(cx, cy + 10f * u),
                    end = Offset(cx + (r - 16f * u) * cos(sweepAngle).toFloat(), (cy + 10f * u) + (r - 16f * u) * sin(sweepAngle).toFloat()),
                    strokeWidth = 3.5f * u,
                    cap = StrokeCap.Round
                )
                drawCircle(white, 5f * u, Offset(cx, cy + 10f * u))
                // mini barre istogramma in basso
                val barCount = 11
                val barW = 6f * u
                val gap = 4f * u
                val startX = cx - (barCount * barW + (barCount - 1) * gap) / 2f
                for (b in 0 until barCount) {
                    val phase = sin((b * 0.6f + t * PI).toFloat())
                    val bh = (10f + 18f * (phase * 0.5f + 0.5f)) * u
                    drawRoundRect(
                        accentColor.copy(alpha = 0.45f + 0.4f * (phase * 0.5f + 0.5f)),
                        Offset(startX + b * (barW + gap), cy + 56f * u - bh),
                        Size(barW, bh),
                        CornerRadius(3f * u)
                    )
                }
            }
            V52Hero.TABLET -> {
                // cornice tablet adattiva con doppio pannello e barra controlli laterale
                val tw = 166f * u + 12f * u * t
                val th = 104f * u
                val x0 = cx - tw / 2f
                val y0 = cy - th / 2f
                drawRoundRect(white.copy(alpha = 0.14f), Offset(x0, y0), Size(tw, th), CornerRadius(14f * u))
                drawRoundRect(white.copy(alpha = 0.55f), Offset(x0, y0), Size(tw, th), CornerRadius(14f * u), style = Stroke(2.2f * u))
                val pad = 9f * u
                val sideW = 38f * u
                val vfW = tw - pad * 3 - sideW
                // mirino principale
                drawRoundRect(accentColor.copy(alpha = 0.24f), Offset(x0 + pad, y0 + pad), Size(vfW, th - pad * 2), CornerRadius(8f * u))
                drawRoundRect(accentColor.copy(alpha = 0.65f), Offset(x0 + pad, y0 + pad), Size(vfW, th - pad * 2), CornerRadius(8f * u), style = Stroke(1.2f * u))
                // rail controlli laterale
                val rx = x0 + pad * 2 + vfW
                drawRoundRect(white.copy(alpha = 0.10f), Offset(rx, y0 + pad), Size(sideW, th - pad * 2), CornerRadius(8f * u))
                drawCircle(white.copy(alpha = 0.85f), 9f * u, Offset(rx + sideW / 2f, cy))
                drawCircle(accentColor, 4.5f * u + 1.5f * u * t, Offset(rx + sideW / 2f, y0 + pad + 16f * u))
                drawRoundRect(white.copy(alpha = 0.45f), Offset(rx + 8f * u, y0 + th - pad - 18f * u), Size(sideW - 16f * u, 6f * u), CornerRadius(3f * u))
            }
            V52Hero.UPDATE -> {
                // barra di avanzamento animata
                val barW = 220f * u; val barH = 10f * u
                val x0 = cx - barW / 2f; val y0 = cy - barH / 2f
                drawRoundRect(white.copy(alpha = 0.12f), Offset(x0, y0), Size(barW, barH), CornerRadius(barH))
                drawRoundRect(accentColor, Offset(x0, y0), Size(barW * (0.25f + 0.7f * t), barH), CornerRadius(barH))
            }
            V52Hero.MOTION -> {
                // anelli concentrici che pulsano
                for (i in 0 until 4) {
                    val p = ((t + i * 0.25f) % 1f)
                    drawCircle(accentColor.copy(alpha = (1f - p) * 0.6f), (20f + p * 70f) * u, Offset(cx, cy), style = Stroke(2f * u))
                }
                drawCircle(accentColor, 9f * u, Offset(cx, cy))
            }
        }
    }
}
