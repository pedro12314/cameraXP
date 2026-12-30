package com.example.ui.camera

// =============================================================================
//  DISEGNO VETTORIALE DELLE CORNICI AVATAR IN CANVAS (RISOLUZIONE INFINITA)
// =============================================================================

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

internal fun DrawScope.drawProfileFrameOverlay(frame: ProfileFrame) {
    val s = size.minDimension
    val center = Offset(size.width / 2f, size.height / 2f)
    val strokePx = when (frame) {
        ProfileFrame.NONE -> 1.5.dp.toPx()
        else -> (s * 0.048f).coerceAtLeast(2.dp.toPx())
    }
    // L'anello principale lascia margine ai bordi per orecchie, aureole, fiori e decorazioni
    val ringR = if (frame == ProfileFrame.NONE) {
        (s - strokePx) / 2f
    } else {
        s * 0.39f
    }

    when (frame) {
        ProfileFrame.NONE -> {
            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = ringR,
                center = center,
                style = Stroke(width = strokePx)
            )
        }
        ProfileFrame.GOLD -> {
            val brush = Brush.sweepGradient(
                listOf(
                    Color(0xFFFFF3B0), Color(0xFFFFC107), Color(0xFFB8860B),
                    Color(0xFFFFE066), Color(0xFFFFC107), Color(0xFFFFF3B0)
                ),
                center = center
            )
            drawCircle(brush = brush, radius = ringR, center = center, style = Stroke(width = strokePx))
        }
        ProfileFrame.NEON -> {
            drawCircle(
                color = Color(0xFF00F0FF).copy(alpha = 0.28f),
                radius = ringR,
                center = center,
                style = Stroke(width = strokePx * 1.9f)
            )
            val brush = Brush.sweepGradient(
                listOf(
                    Color(0xFF00F5D4), Color(0xFF00BBF9),
                    Color(0xFF9B5DE5), Color(0xFFF15BB5), Color(0xFF00F5D4)
                ),
                center = center
            )
            drawCircle(brush = brush, radius = ringR, center = center, style = Stroke(width = strokePx))
        }
        ProfileFrame.OG -> {
            val brush = Brush.sweepGradient(
                listOf(
                    Color(0xFFFFD54F), Color(0xFFFF8F00),
                    Color(0xFF7C4DFF), Color(0xFF00E5FF), Color(0xFFFFD54F)
                ),
                center = center
            )
            drawCircle(brush = brush, radius = ringR, center = center, style = Stroke(width = strokePx * 1.15f))
        }
        ProfileFrame.STARS -> {
            val brush = Brush.sweepGradient(
                listOf(Color(0xFF4DA3FF), Color(0xFFB388FF), Color(0xFFFFD54F), Color(0xFF4DA3FF)),
                center = center
            )
            drawCircle(brush = brush, radius = ringR, center = center, style = Stroke(width = strokePx * 0.9f))
            val starR = (s * 0.062f).coerceAtLeast(3.dp.toPx())
            for (i in 0 until 6) {
                val a = Math.toRadians((i * 60.0) - 90.0)
                drawFivePointStar(
                    Offset(center.x + (ringR * cos(a)).toFloat(), center.y + (ringR * sin(a)).toFloat()),
                    starR,
                    Color(0xFFFFE066)
                )
            }
        }
        ProfileFrame.SAKURA -> drawSakuraFrame(center, s, ringR, strokePx)
        ProfileFrame.FROG_POND -> drawFrogPondFrame(center, s, ringR, strokePx)
        ProfileFrame.MOON_CAT -> drawMoonCatFrame(center, s, ringR, strokePx)
        ProfileFrame.COZY_CAFE -> drawCozyCafeFrame(center, s, ringR, strokePx)
        ProfileFrame.VINYL_MUSIC -> drawVinylMusicFrame(center, s, ringR, strokePx)
        ProfileFrame.ICE_FROST -> drawIceFrostFrame(center, s, ringR, strokePx)
        ProfileFrame.CAT_PINK -> drawCatEarsFrame(center, s, ringR, outer = Color(0xFFF4F4F6), inner = Color(0xFFFF9EBB), dark = false)
        ProfileFrame.CAT_BLACK -> drawCatEarsFrame(center, s, ringR, outer = Color(0xFF23252C), inner = Color(0xFF6B7080), dark = true)
        ProfileFrame.CAT_BOW -> drawCatBowFrame(center, s, ringR)
        ProfileFrame.ANIME_RAGE -> drawAnimeRageFrame(center, s, ringR)
        ProfileFrame.ANGEL -> drawAngelFrame(center, s, ringR)
        ProfileFrame.WOLF -> drawWolfFrame(center, s, ringR)
        ProfileFrame.ORANGE_CAT -> drawOrangeCatFrame(center, s, ringR)
        ProfileFrame.WHITE_ROSES -> drawWhiteRosesFrame(center, s, ringR, strokePx)
        ProfileFrame.INK_SAKURA -> drawInkSakuraFrame(center, s, ringR)
        ProfileFrame.XMAS -> drawXmasWreathFrame(center, s, ringR, strokePx)
        ProfileFrame.CINNA_PLUSH -> drawCinnaPlushFrame(center, s, ringR)
        ProfileFrame.SHADOW_FLAME -> drawShadowFlameFrame(center, s, ringR)
        ProfileFrame.GOTH_TIARA -> drawGothTiaraFrame(center, s, ringR)
        ProfileFrame.PINK_HEARTS -> drawPinkHeartsFrame(center, s, ringR)
        ProfileFrame.SPIRIT_FLAME -> drawSpiritFlameFrame(center, s, ringR)
        ProfileFrame.MECHA_VISOR -> drawMechaVisorFrame(center, s, ringR)
        ProfileFrame.BUNNY_01 -> drawBunny01Frame(center, s, ringR)
    }
}

// ─────────────────────── 1. Sakura & Hearts ───────────────────────
private fun DrawScope.drawSakuraFrame(center: Offset, s: Float, ringR: Float, strokePx: Float) {
    drawCircle(
        color = Color(0xFFFFB7D5),
        radius = ringR,
        center = center,
        style = Stroke(width = strokePx * 0.9f)
    )
    // Tre raggi stile anime in alto a destra
    val rayColor = Color(0xFFFFD89B)
    for ((deg, len) in listOf(-52f to 0.13f, -38f to 0.15f, -24f to 0.12f)) {
        val a = Math.toRadians(deg.toDouble())
        val p1 = Offset(center.x + ((ringR + s * 0.03f) * cos(a)).toFloat(), center.y + ((ringR + s * 0.03f) * sin(a)).toFloat())
        val p2 = Offset(center.x + ((ringR + s * len) * cos(a)).toFloat(), center.y + ((ringR + s * len) * sin(a)).toFloat())
        drawLine(rayColor, p1, p2, strokeWidth = s * 0.032f, cap = StrokeCap.Round)
    }
    // Fiori di ciliegio (alto sx e basso sx)
    drawSakuraFlower(Offset(center.x - ringR * 0.80f, center.y - ringR * 0.56f), s * 0.125f)
    drawSakuraFlower(Offset(center.x - ringR * 0.72f, center.y + ringR * 0.72f), s * 0.12f)
    // Cuori rosa a destra
    drawHeartShape(Offset(center.x + ringR * 0.94f, center.y + ringR * 0.42f), s * 0.095f, Color(0xFFFF7AA2))
    drawHeartShape(Offset(center.x + ringR * 1.12f, center.y - ringR * 0.04f), s * 0.055f, Color(0xFFFF7AA2))
    // Stelline e petali
    drawFourPointSparkle(Offset(center.x + ringR * 0.65f, center.y - ringR * 0.74f), s * 0.055f, Color(0xFFFFE27A))
    drawFourPointSparkle(Offset(center.x - ringR * 0.86f, center.y + ringR * 0.02f), s * 0.048f, Color(0xFFFFE27A))
    drawFourPointSparkle(Offset(center.x + ringR * 0.46f, center.y + ringR * 0.92f), s * 0.052f, Color(0xFFFFE27A))
    drawPetal(Offset(center.x - ringR * 0.44f, center.y - ringR * 0.98f), s * 0.055f, -30f, Color(0xFFFF9EC4))
    drawPetal(Offset(center.x - ringR * 1.05f, center.y + ringR * 0.24f), s * 0.06f, 25f, Color(0xFFFF9EC4))
}

// ─────────────────────── 2. Frog Pond & Lotus ───────────────────────
private fun DrawScope.drawFrogPondFrame(center: Offset, s: Float, ringR: Float, strokePx: Float) {
    // Bordo acqua e verde
    drawCircle(
        color = Color(0xFF4CA874),
        radius = ringR + strokePx * 0.35f,
        center = center,
        style = Stroke(width = strokePx * 1.1f)
    )
    drawCircle(
        color = Color(0xFF5DC0D4).copy(alpha = 0.7f),
        radius = ringR - strokePx * 0.2f,
        center = center,
        style = Stroke(width = strokePx * 0.7f)
    )
    // Due rane affacciate in alto
    drawCuteFrog(Offset(center.x - ringR * 0.48f, center.y - ringR * 0.90f), s * 0.145f)
    drawCuteFrog(Offset(center.x + ringR * 0.48f, center.y - ringR * 0.90f), s * 0.145f)
    // Foglie di ninfea laterali
    drawLilyPad(Offset(center.x - ringR * 0.96f, center.y - ringR * 0.18f), s * 0.09f)
    drawLilyPad(Offset(center.x + ringR * 0.96f, center.y - ringR * 0.18f), s * 0.09f)
    // Gocce d'acqua
    drawWaterDrop(Offset(center.x - ringR * 1.05f, center.y - ringR * 0.56f), s * 0.045f)
    drawWaterDrop(Offset(center.x + ringR * 1.05f, center.y - ringR * 0.54f), s * 0.045f)
    // Fiori di loto rosa in basso
    drawLotusFlower(Offset(center.x - ringR * 0.68f, center.y + ringR * 0.80f), s * 0.10f)
    drawLotusFlower(Offset(center.x + ringR * 0.58f, center.y + ringR * 0.84f), s * 0.115f)
}

// ─────────────────────── 3. Moonlit Cat & Stars ───────────────────────
private fun DrawScope.drawMoonCatFrame(center: Offset, s: Float, ringR: Float, strokePx: Float) {
    drawCircle(
        brush = Brush.sweepGradient(
            listOf(Color(0xFF2B355C), Color(0xFF47578F), Color(0xFF232B4A), Color(0xFF2B355C)),
            center = center
        ),
        radius = ringR,
        center = center,
        style = Stroke(width = strokePx * 1.15f)
    )
    // Stelline pendenti dal bordo superiore con leggero bagliore
    val hangers = listOf(-0.46f to 0.22f, -0.26f to 0.14f, 0.24f to 0.16f, 0.44f to 0.24f)
    for ((xFrac, dropFrac) in hangers) {
        val x = center.x + ringR * xFrac
        val topY = center.y - kotlin.math.sqrt((ringR * ringR - (ringR * xFrac) * (ringR * xFrac)).coerceAtLeast(0f))
        val endY = topY + s * dropFrac
        drawLine(Color(0xFFFFE082).copy(alpha = 0.65f), Offset(x, topY), Offset(x, endY), strokeWidth = 1.dp.toPx())
        drawCircle(Color(0xFFFFE082).copy(alpha = 0.22f), radius = s * 0.068f, center = Offset(x, endY))
        drawFivePointStar(Offset(x, endY), s * 0.044f, Color(0xFFFFE57F))
    }
    // Stelle esterne
    drawFivePointStar(Offset(center.x - ringR * 1.05f, center.y - ringR * 0.68f), s * 0.055f, Color(0xFFFFE57F))
    drawFivePointStar(Offset(center.x - ringR * 0.90f, center.y + ringR * 0.36f), s * 0.06f, Color(0xFFFFE57F))
    drawFivePointStar(Offset(center.x + ringR * 1.06f, center.y - ringR * 0.62f), s * 0.045f, Color(0xFF90CAF9))
    // Mezzaluna dorata in basso a destra con bagliore e gattino bianco addormentato
    val moonC = Offset(center.x + ringR * 0.56f, center.y + ringR * 0.58f)
    val moonR = s * 0.165f
    drawCircle(
        brush = Brush.radialGradient(listOf(Color(0xFFFFE082).copy(alpha = 0.28f), Color.Transparent), center = moonC, radius = moonR * 1.55f),
        radius = moonR * 1.55f,
        center = moonC
    )
    drawCrescentMoon(moonC, moonR, Color(0xFFFFE082))
    // Gattino bianco stilizzato accucciato sulla luna
    drawOval(Color(0xFFFDF8F5), topLeft = Offset(moonC.x - moonR * 0.52f, moonC.y - moonR * 0.08f), size = Size(moonR * 0.85f, moonR * 0.46f))
    drawCircle(Color(0xFFFDF8F5), radius = moonR * 0.27f, center = Offset(moonC.x - moonR * 0.30f, moonC.y - moonR * 0.06f))
    val leftEar = Path().apply {
        moveTo(moonC.x - moonR * 0.50f, moonC.y - moonR * 0.22f)
        lineTo(moonC.x - moonR * 0.44f, moonC.y - moonR * 0.45f)
        lineTo(moonC.x - moonR * 0.30f, moonC.y - moonR * 0.27f)
        close()
    }
    val rightEar = Path().apply {
        moveTo(moonC.x - moonR * 0.26f, moonC.y - moonR * 0.26f)
        lineTo(moonC.x - moonR * 0.16f, moonC.y - moonR * 0.43f)
        lineTo(moonC.x - moonR * 0.10f, moonC.y - moonR * 0.21f)
        close()
    }
    drawPath(leftEar, Color(0xFFFDF8F5))
    drawPath(rightEar, Color(0xFFFDF8F5))
    drawArc(
        color = Color(0xFFFDF8F5),
        startAngle = -35f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(moonC.x + moonR * 0.05f, moonC.y - moonR * 0.08f),
        size = Size(moonR * 0.45f, moonR * 0.42f),
        style = Stroke(width = (moonR * 0.13f).coerceAtLeast(1.5.dp.toPx()), cap = StrokeCap.Round)
    )
}

// ─────────────────────── 4. Cozy Coffee & Study ───────────────────────
private fun DrawScope.drawCozyCafeFrame(center: Offset, s: Float, ringR: Float, strokePx: Float) {
    // Cornice legno caldo
    drawCircle(
        brush = Brush.linearGradient(listOf(Color(0xFFD7A06B), Color(0xFF9A663B), Color(0xFFC68B59))),
        radius = ringR,
        center = center,
        style = Stroke(width = strokePx * 1.15f)
    )
    // Lampada da tavolo a destra con cono di luce morbido
    val lampHead = Offset(center.x + ringR * 0.55f, center.y - ringR * 0.05f)
    val glow = Path().apply {
        moveTo(lampHead.x - s * 0.04f, lampHead.y + s * 0.03f)
        lineTo(center.x - ringR * 0.18f, center.y + ringR * 0.58f)
        lineTo(center.x + ringR * 0.60f, center.y + ringR * 0.65f)
        close()
    }
    drawPath(
        glow,
        Brush.radialGradient(
            listOf(Color(0xFFFFE082).copy(alpha = 0.28f), Color.Transparent),
            center = lampHead,
            radius = s * 0.48f
        )
    )
    drawLine(Color(0xFF8D6E63), Offset(center.x + ringR * 0.78f, center.y + ringR * 0.62f), Offset(center.x + ringR * 0.74f, center.y + ringR * 0.06f), strokeWidth = s * 0.025f, cap = StrokeCap.Round)
    drawOval(Color(0xFFD7CCC8), topLeft = Offset(lampHead.x - s * 0.07f, lampHead.y - s * 0.06f), size = Size(s * 0.15f, s * 0.11f))
    drawCircle(Color(0xFFFFEE93), radius = s * 0.038f, center = Offset(lampHead.x - s * 0.01f, lampHead.y + s * 0.03f))

    // Tazza di caffè fumante in basso a sinistra
    val cupX = center.x - ringR * 0.66f
    val cupY = center.y + ringR * 0.42f
    drawRoundRect(
        color = Color(0xFFF5EFE6),
        topLeft = Offset(cupX - s * 0.09f, cupY - s * 0.07f),
        size = Size(s * 0.18f, s * 0.16f),
        cornerRadius = CornerRadius(s * 0.04f, s * 0.04f)
    )
    drawOval(Color(0xFF5D3A24), topLeft = Offset(cupX - s * 0.075f, cupY - s * 0.08f), size = Size(s * 0.15f, s * 0.04f))
    drawCircle(Color(0xFFF5EFE6), radius = s * 0.04f, center = Offset(cupX + s * 0.10f, cupY + s * 0.01f), style = Stroke(width = s * 0.02f))
    // Vapore
    for (dx in listOf(-0.03f, 0.025f)) {
        drawLine(
            Color.White.copy(alpha = 0.45f),
            Offset(cupX + s * dx, cupY - s * 0.11f),
            Offset(cupX + s * (dx + 0.02f), cupY - s * 0.21f),
            strokeWidth = s * 0.015f,
            cap = StrokeCap.Round
        )
    }
    // Libro aperto in basso a destra
    val bx = center.x + ringR * 0.36f
    val by = center.y + ringR * 0.72f
    val bookLeft = Path().apply {
        moveTo(bx, by)
        lineTo(bx - s * 0.14f, by - s * 0.04f)
        lineTo(bx - s * 0.08f, by - s * 0.14f)
        lineTo(bx, by - s * 0.09f)
        close()
    }
    val bookRight = Path().apply {
        moveTo(bx, by)
        lineTo(bx + s * 0.14f, by - s * 0.04f)
        lineTo(bx + s * 0.10f, by - s * 0.14f)
        lineTo(bx, by - s * 0.09f)
        close()
    }
    drawPath(bookLeft, Color(0xFFFAF3E0))
    drawPath(bookRight, Color(0xFFEDE0C8))
    drawPath(bookLeft, Color(0xFF795548), style = Stroke(width = 1.2.dp.toPx()))
    drawPath(bookRight, Color(0xFF795548), style = Stroke(width = 1.2.dp.toPx()))
}

// ─────────────────────── 5. Vinyl Record & Music ───────────────────────
private fun DrawScope.drawVinylMusicFrame(center: Offset, s: Float, ringR: Float, strokePx: Float) {
    // Disco in vinile nero lucido con solchi
    drawCircle(
        color = Color(0xFF14151B),
        radius = ringR + strokePx * 0.5f,
        center = center,
        style = Stroke(width = strokePx * 2.2f)
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.14f),
        radius = ringR + strokePx * 0.9f,
        center = center,
        style = Stroke(width = 0.9.dp.toPx())
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.12f),
        radius = ringR + strokePx * 0.15f,
        center = center,
        style = Stroke(width = 0.9.dp.toPx())
    )
    // Note musicali colorate in alto
    drawMusicNote(Offset(center.x - ringR * 0.92f, center.y - ringR * 0.72f), s * 0.09f, Color(0xFF64DFDF))
    drawMusicNote(Offset(center.x + ringR * 0.74f, center.y - ringR * 0.88f), s * 0.09f, Color(0xFFFF85A1))
    // Cuffie neon in basso a sinistra
    val hpC = Offset(center.x - ringR * 0.72f, center.y + ringR * 0.62f)
    val hpR = s * 0.10f
    drawArc(
        brush = Brush.horizontalGradient(listOf(Color(0xFF9D4EDD), Color(0xFF4CC9F0))),
        startAngle = 190f,
        sweepAngle = 160f,
        useCenter = false,
        topLeft = Offset(hpC.x - hpR, hpC.y - hpR),
        size = Size(hpR * 2f, hpR * 2f),
        style = Stroke(width = s * 0.03f, cap = StrokeCap.Round)
    )
    drawRoundRect(Color(0xFF56CFE1), Offset(hpC.x - hpR - s * 0.02f, hpC.y - s * 0.01f), Size(s * 0.055f, s * 0.09f), CornerRadius(s * 0.025f))
    drawRoundRect(Color(0xFFB5179E), Offset(hpC.x + hpR - s * 0.035f, hpC.y - s * 0.01f), Size(s * 0.055f, s * 0.09f), CornerRadius(s * 0.025f))
    // Equalizzatore in basso a destra
    val eqColors = listOf(Color(0xFF4CC9F0), Color(0xFF7209B7), Color(0xFFF72585), Color(0xFF4CC9F0), Color(0xFFB5179E))
    val eqHeights = listOf(0.08f, 0.13f, 0.09f, 0.15f, 0.11f)
    val baseX = center.x + ringR * 0.34f
    val baseY = center.y + ringR * 0.96f
    for (i in eqColors.indices) {
        val h = s * eqHeights[i]
        drawRoundRect(
            color = eqColors[i],
            topLeft = Offset(baseX + i * s * 0.042f, baseY - h),
            size = Size(s * 0.028f, h),
            cornerRadius = CornerRadius(s * 0.01f)
        )
    }
}

// ─────────────────────── 6. Ice Frost & Crystals ───────────────────────
private fun DrawScope.drawIceFrostFrame(center: Offset, s: Float, ringR: Float, strokePx: Float) {
    drawCircle(
        brush = Brush.verticalGradient(listOf(Color(0xFFE0F7FA), Color(0xFF81D4FA), Color(0xFFB3E5FC))),
        radius = ringR,
        center = center,
        style = Stroke(width = strokePx * 1.1f)
    )
    // Calotta di neve e ghiaccioli in alto
    drawArc(
        color = Color(0xFFF2FBFF),
        startAngle = 215f,
        sweepAngle = 110f,
        useCenter = false,
        topLeft = Offset(center.x - ringR, center.y - ringR),
        size = Size(ringR * 2f, ringR * 2f),
        style = Stroke(width = strokePx * 1.75f, cap = StrokeCap.Round)
    )
    for ((dx, drop) in listOf(-0.46f to 0.16f, -0.18f to 0.11f, 0.20f to 0.13f, 0.48f to 0.17f)) {
        val ix = center.x + ringR * dx
        val iy = center.y - kotlin.math.sqrt((ringR * ringR - (ringR * dx) * (ringR * dx)).coerceAtLeast(0f))
        val icicle = Path().apply {
            moveTo(ix - s * 0.03f, iy)
            lineTo(ix + s * 0.03f, iy)
            lineTo(ix, iy + s * drop)
            close()
        }
        drawPath(icicle, Color(0xFFD9F7FF))
    }
    // Fiocchi di neve
    drawSnowflakeShape(Offset(center.x + ringR * 0.88f, center.y - ringR * 0.72f), s * 0.085f, Color(0xFFE1F5FE))
    drawSnowflakeShape(Offset(center.x - ringR * 1.02f, center.y - ringR * 0.30f), s * 0.065f, Color(0xFFE1F5FE))
    // Cristalli di ghiaccio in basso
    drawIceCrystalCluster(Offset(center.x - ringR * 0.78f, center.y + ringR * 0.76f), s * 0.15f, flip = false)
    drawIceCrystalCluster(Offset(center.x + ringR * 0.78f, center.y + ringR * 0.76f), s * 0.15f, flip = true)
}

// ─────────────────────── 7. Cat Ears (Pink / Black) ───────────────────────
private fun DrawScope.drawCatEarsFrame(center: Offset, s: Float, ringR: Float, outer: Color, inner: Color, dark: Boolean) {
    drawCircle(
        color = if (dark) Color(0xFF2D3039) else Color.White.copy(alpha = 0.85f),
        radius = ringR,
        center = center,
        style = Stroke(width = s * 0.03f)
    )
    drawCatEar(center, s, ringR, leftSide = true, outer = outer, inner = inner)
    drawCatEar(center, s, ringR, leftSide = false, outer = outer, inner = inner)
    // Baffi laterali
    val wColor = if (dark) Color(0xFFD6DAE3) else Color(0xFF333642)
    for (dy in listOf(-0.04f, 0.04f)) {
        drawLine(wColor, Offset(center.x - ringR * 0.88f, center.y + s * dy), Offset(center.x - ringR * 1.15f, center.y + s * (dy - 0.02f)), strokeWidth = s * 0.018f, cap = StrokeCap.Round)
        drawLine(wColor, Offset(center.x + ringR * 0.88f, center.y + s * dy), Offset(center.x + ringR * 1.15f, center.y + s * (dy - 0.02f)), strokeWidth = s * 0.018f, cap = StrokeCap.Round)
    }
}

// ─────────────────────── 8. Bow Cat (with Paws & Bell) ───────────────────────
private fun DrawScope.drawCatBowFrame(center: Offset, s: Float, ringR: Float) {
    drawCircle(color = Color(0xFFFFD1DC), radius = ringR, center = center, style = Stroke(width = s * 0.028f))
    drawCatEar(center, s, ringR, leftSide = true, outer = Color(0xFFFFF1E6), inner = Color(0xFFFFA6C1))
    drawCatEar(center, s, ringR, leftSide = false, outer = Color(0xFFFFF1E6), inner = Color(0xFFFFA6C1))
    // Fiocchetti rosa sotto le orecchie
    drawBow(Offset(center.x - ringR * 0.62f, center.y - ringR * 0.68f), s * 0.09f, Color(0xFFFF8FAB))
    drawBow(Offset(center.x + ringR * 0.62f, center.y - ringR * 0.68f), s * 0.09f, Color(0xFFFF8FAB))
    // Collare rosa e campanellino oro in basso
    drawArc(
        color = Color(0xFFFF6B9D),
        startAngle = 55f,
        sweepAngle = 70f,
        useCenter = false,
        topLeft = Offset(center.x - ringR, center.y - ringR),
        size = Size(ringR * 2f, ringR * 2f),
        style = Stroke(width = s * 0.032f, cap = StrokeCap.Round)
    )
    drawCircle(Color(0xFFFFD54F), radius = s * 0.048f, center = Offset(center.x, center.y + ringR))
    // Zampine in basso
    drawCircle(Color(0xFFFFF1E6), radius = s * 0.072f, center = Offset(center.x - ringR * 0.56f, center.y + ringR * 0.78f))
    drawCircle(Color(0xFFFFF1E6), radius = s * 0.072f, center = Offset(center.x + ringR * 0.56f, center.y + ringR * 0.78f))
    drawCircle(Color(0xFFFFA6C1), radius = s * 0.026f, center = Offset(center.x - ringR * 0.56f, center.y + ringR * 0.79f))
    drawCircle(Color(0xFFFFA6C1), radius = s * 0.026f, center = Offset(center.x + ringR * 0.56f, center.y + ringR * 0.79f))
}

// ─────────────────────── 9. Anime Rage ───────────────────────
private fun DrawScope.drawAnimeRageFrame(center: Offset, s: Float, ringR: Float) {
    val red = Color(0xFFFF2E3B)
    drawCircle(color = red, radius = ringR, center = center, style = Stroke(width = s * 0.022f))
    drawArc(
        color = red.copy(alpha = 0.75f),
        startAngle = -15f,
        sweepAngle = 210f,
        useCenter = false,
        topLeft = Offset(center.x - ringR * 1.08f, center.y - ringR * 1.08f),
        size = Size(ringR * 2.16f, ringR * 2.16f),
        style = Stroke(width = s * 0.015f, cap = StrokeCap.Round)
    )
    // Segno anime rabbia (💢) in alto a destra
    val rx = center.x + ringR * 0.68f
    val ry = center.y - ringR * 0.70f
    val d = s * 0.06f
    for ((sx, sy) in listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f)) {
        val p = Path().apply {
            moveTo(rx + sx * d * 0.25f, ry + sy * d * 0.9f)
            quadraticTo(rx + sx * d * 0.3f, ry + sy * d * 0.3f, rx + sx * d * 0.9f, ry + sy * d * 0.25f)
        }
        drawPath(p, red, style = Stroke(width = s * 0.026f, cap = StrokeCap.Round))
    }
    // Fumetto "!" in basso a sinistra
    val bx = center.x - ringR * 0.72f
    val by = center.y + ringR * 0.72f
    drawCircle(Color.White, radius = s * 0.085f, center = Offset(bx, by))
    drawCircle(Color(0xFF1A1B22), radius = s * 0.085f, center = Offset(bx, by), style = Stroke(width = s * 0.015f))
    drawLine(Color(0xFF1A1B22), Offset(bx, by - s * 0.042f), Offset(bx, by + s * 0.008f), strokeWidth = s * 0.025f, cap = StrokeCap.Round)
    drawCircle(Color(0xFF1A1B22), radius = s * 0.014f, center = Offset(bx, by + s * 0.042f))
}

// ─────────────────────── 10. Angel Halo & Wings ───────────────────────
private fun DrawScope.drawAngelFrame(center: Offset, s: Float, ringR: Float) {
    drawCircle(color = Color(0xFFFFE082).copy(alpha = 0.65f), radius = ringR, center = center, style = Stroke(width = s * 0.02f))
    // Aureola dorata sopra
    val haloRect = Size(s * 0.44f, s * 0.11f)
    val haloTopLeft = Offset(center.x - haloRect.width / 2f, center.y - ringR - s * 0.09f)
    drawOval(color = Color(0xFFFFD54F).copy(alpha = 0.28f), topLeft = haloTopLeft, size = haloRect, style = Stroke(width = s * 0.055f))
    drawOval(color = Color(0xFFFFEB85), topLeft = haloTopLeft, size = haloRect, style = Stroke(width = s * 0.026f))
    // Alette bianche ai lati
    drawAngelWing(Offset(center.x - ringR * 0.94f, center.y - ringR * 0.35f), s * 0.18f, flip = false)
    drawAngelWing(Offset(center.x + ringR * 0.94f, center.y - ringR * 0.35f), s * 0.18f, flip = true)
}

// ─────────────────────── 11. Wolf Ears & Tail ───────────────────────
private fun DrawScope.drawWolfFrame(center: Offset, s: Float, ringR: Float) {
    drawCircle(color = Color(0xFF8C94A6), radius = ringR, center = center, style = Stroke(width = s * 0.022f))
    drawCatEar(center, s, ringR, leftSide = true, outer = Color(0xFF6B7280), inner = Color(0xFFE5E7EB))
    drawCatEar(center, s, ringR, leftSide = false, outer = Color(0xFF6B7280), inner = Color(0xFFE5E7EB))
    // Coda soffice grigio-argento in basso
    drawArc(
        brush = Brush.horizontalGradient(listOf(Color(0xFF9CA3AF), Color(0xFFF3F4F6), Color(0xFF6B7280))),
        startAngle = 52f,
        sweepAngle = 76f,
        useCenter = false,
        topLeft = Offset(center.x - ringR * 1.06f, center.y - ringR * 1.06f),
        size = Size(ringR * 2.12f, ringR * 2.12f),
        style = Stroke(width = s * 0.075f, cap = StrokeCap.Round)
    )
}

// ─────────────────────── 12. Orange Meme Cat ───────────────────────
private fun DrawScope.drawOrangeCatFrame(center: Offset, s: Float, ringR: Float) {
    // Cornice pelosa arancione tigrata + faccina in alto
    drawCircle(
        brush = Brush.radialGradient(listOf(Color(0xFFFFB74D), Color(0xFFE68A2E)), center = center, radius = ringR * 1.15f),
        radius = ringR + s * 0.028f,
        center = center,
        style = Stroke(width = s * 0.09f)
    )
    drawCatEar(center, s, ringR, leftSide = true, outer = Color(0xFFE68A2E), inner = Color(0xFFFFCCBC))
    drawCatEar(center, s, ringR, leftSide = false, outer = Color(0xFFE68A2E), inner = Color(0xFFFFCCBC))
    // Occhietti verdi e musetto sul bordo superiore
    val eyeY = center.y - ringR * 0.88f
    drawCircle(Color(0xFF4CAF50), radius = s * 0.045f, center = Offset(center.x - s * 0.11f, eyeY))
    drawCircle(Color(0xFF4CAF50), radius = s * 0.045f, center = Offset(center.x + s * 0.11f, eyeY))
    drawCircle(Color.Black, radius = s * 0.022f, center = Offset(center.x - s * 0.11f, eyeY))
    drawCircle(Color.Black, radius = s * 0.022f, center = Offset(center.x + s * 0.11f, eyeY))
    drawCircle(Color(0xFFFF8A80), radius = s * 0.022f, center = Offset(center.x, eyeY + s * 0.045f))
}

// ─────────────────────── 13. White Roses Wreath ───────────────────────
private fun DrawScope.drawWhiteRosesFrame(center: Offset, s: Float, ringR: Float, strokePx: Float) {
    drawCircle(color = Color(0xFFDCE7FF).copy(alpha = 0.45f), radius = ringR, center = center, style = Stroke(width = strokePx * 1.4f))
    drawCircle(color = Color.White.copy(alpha = 0.9f), radius = ringR, center = center, style = Stroke(width = strokePx * 0.55f))
    val roseAngles = listOf(-145.0, -45.0, 20.0, 110.0, 165.0)
    for ((idx, deg) in roseAngles.withIndex()) {
        val a = Math.toRadians(deg)
        val p = Offset(center.x + (ringR * cos(a)).toFloat(), center.y + (ringR * sin(a)).toFloat())
        val r = s * (if (idx % 2 == 0) 0.095f else 0.075f)
        drawCircle(Color(0xFFB3C7FF).copy(alpha = 0.45f), radius = r * 1.25f, center = p)
        drawCircle(Color(0xFFF4F7FF), radius = r, center = p)
        drawCircle(Color(0xFFDCE6FF), radius = r * 0.55f, center = p, style = Stroke(width = 1.2.dp.toPx()))
    }
}

// ─────────────────────── 14. Ink Brush & Sakura ───────────────────────
private fun DrawScope.drawInkSakuraFrame(center: Offset, s: Float, ringR: Float) {
    drawArc(
        color = Color(0xFF0E0E12),
        startAngle = 35f,
        sweepAngle = 295f,
        useCenter = false,
        topLeft = Offset(center.x - ringR, center.y - ringR),
        size = Size(ringR * 2f, ringR * 2f),
        style = Stroke(width = s * 0.068f, cap = StrokeCap.Round)
    )
    drawArc(
        color = Color(0xFF1A1B20),
        startAngle = 90f,
        sweepAngle = 200f,
        useCenter = false,
        topLeft = Offset(center.x - ringR * 1.05f, center.y - ringR * 1.05f),
        size = Size(ringR * 2.10f, ringR * 2.10f),
        style = Stroke(width = s * 0.025f, cap = StrokeCap.Round)
    )
    for ((dx, dy, ang) in listOf(
        Triple(0.25f, -0.96f, -20f),
        Triple(0.58f, -0.82f, 15f),
        Triple(0.86f, -0.52f, 42f),
        Triple(0.98f, -0.15f, -10f)
    )) {
        drawPetal(Offset(center.x + ringR * dx, center.y + ringR * dy), s * 0.048f, ang, Color(0xFFFF8FAB))
    }
}

// ─────────────────────── 15. Xmas Holiday Wreath ───────────────────────
private fun DrawScope.drawXmasWreathFrame(center: Offset, s: Float, ringR: Float, strokePx: Float) {
    // Ghirlanda sempreverde con bacche rosse e fiocco rosso
    drawCircle(color = Color(0xFF1B5E20), radius = ringR, center = center, style = Stroke(width = strokePx * 1.75f))
    drawCircle(color = Color(0xFF2E7D32), radius = ringR, center = center, style = Stroke(width = strokePx * 1.1f))
    for (i in 0 until 10) {
        val a = Math.toRadians(i * 36.0)
        val p = Offset(center.x + (ringR * cos(a)).toFloat(), center.y + (ringR * sin(a)).toFloat())
        drawCircle(Color(0xFFE53935), radius = s * 0.026f, center = p)
    }
    // Fiocco rosso festivo in basso a sinistra
    drawBow(Offset(center.x - ringR * 0.45f, center.y + ringR * 0.88f), s * 0.125f, Color(0xFFD32F2F))
}

// ─────────────────────── 16. Fluffy Plush Hood ───────────────────────
private fun DrawScope.drawCinnaPlushFrame(center: Offset, s: Float, ringR: Float) {
    // Orecchie morbide bianche stile peluche con contorno azzurro chiaro
    drawArc(
        color = Color(0xFFD8EEFF),
        startAngle = 165f,
        sweepAngle = 210f,
        useCenter = false,
        topLeft = Offset(center.x - ringR * 1.02f, center.y - ringR * 1.02f),
        size = Size(ringR * 2.04f, ringR * 2.04f),
        style = Stroke(width = s * 0.115f, cap = StrokeCap.Round)
    )
    drawArc(
        color = Color.White,
        startAngle = 165f,
        sweepAngle = 210f,
        useCenter = false,
        topLeft = Offset(center.x - ringR * 1.02f, center.y - ringR * 1.02f),
        size = Size(ringR * 2.04f, ringR * 2.04f),
        style = Stroke(width = s * 0.088f, cap = StrokeCap.Round)
    )
    // Occhietti azzurri in cima
    drawCircle(Color(0xFF4DA3FF), radius = s * 0.018f, center = Offset(center.x - s * 0.07f, center.y - ringR * 1.02f))
    drawCircle(Color(0xFF4DA3FF), radius = s * 0.018f, center = Offset(center.x + s * 0.07f, center.y - ringR * 1.02f))
}

// ─────────────────────── 17. Shadow Flame ───────────────────────
private fun DrawScope.drawShadowFlameFrame(center: Offset, s: Float, ringR: Float) {
    drawArc(
        brush = Brush.verticalGradient(listOf(Color(0xFF6E7585), Color(0xFF1F222A))),
        startAngle = 10f,
        sweepAngle = 160f,
        useCenter = false,
        topLeft = Offset(center.x - ringR, center.y - ringR),
        size = Size(ringR * 2f, ringR * 2f),
        style = Stroke(width = s * 0.075f, cap = StrokeCap.Round)
    )
    for ((dx, dy, r) in listOf(
        Triple(-0.85f, 0.35f, 0.06f),
        Triple(-0.50f, 0.85f, 0.07f),
        Triple(0f, 0.98f, 0.08f),
        Triple(0.50f, 0.85f, 0.07f),
        Triple(0.85f, 0.35f, 0.06f)
    )) {
        drawCircle(
            Color(0xFF3E4452).copy(alpha = 0.75f),
            radius = s * r,
            center = Offset(center.x + ringR * dx, center.y + ringR * dy)
        )
    }
}

// ─────────────────────── 18. Goth Crown ───────────────────────
private fun DrawScope.drawGothTiaraFrame(center: Offset, s: Float, ringR: Float) {
    drawArc(
        color = Color(0xFF15171E),
        startAngle = 195f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(center.x - ringR, center.y - ringR),
        size = Size(ringR * 2f, ringR * 2f),
        style = Stroke(width = s * 0.055f, cap = StrokeCap.Round)
    )
    // Punte gotiche in alto
    for ((deg, h) in listOf(-120.0 to 0.11f, -90.0 to 0.16f, -60.0 to 0.11f)) {
        val a = Math.toRadians(deg)
        val bx = center.x + (ringR * cos(a)).toFloat()
        val by = center.y + (ringR * sin(a)).toFloat()
        val tx = center.x + ((ringR + s * h) * cos(a)).toFloat()
        val ty = center.y + ((ringR + s * h) * sin(a)).toFloat()
        val spike = Path().apply {
            moveTo(bx - s * 0.03f, by)
            lineTo(tx, ty)
            lineTo(bx + s * 0.03f, by)
            close()
        }
        drawPath(spike, Color(0xFF1F222C))
        drawCircle(Color(0xFFCFD8DC), radius = s * 0.018f, center = Offset(bx, by + s * 0.02f))
    }
}

// ─────────────────────── 19. Pink Hearts Sparkle ───────────────────────
private fun DrawScope.drawPinkHeartsFrame(center: Offset, s: Float, ringR: Float) {
    drawCircle(color = Color(0xFFFF85B3).copy(alpha = 0.55f), radius = ringR, center = center, style = Stroke(width = s * 0.02f))
    drawHeartShape(Offset(center.x - ringR * 0.62f, center.y + ringR * 0.68f), s * 0.12f, Color(0xFFFF5C9B))
    drawHeartShape(Offset(center.x - ringR * 0.30f, center.y + ringR * 0.90f), s * 0.085f, Color(0xFFFF85B3))
    drawHeartShape(Offset(center.x + ringR * 0.72f, center.y - ringR * 0.66f), s * 0.07f, Color(0xFFFF9EC4))
    drawFourPointSparkle(Offset(center.x + ringR * 0.28f, center.y - ringR * 0.96f), s * 0.055f, Color.White)
    drawFourPointSparkle(Offset(center.x + ringR * 0.96f, center.y - ringR * 0.22f), s * 0.05f, Color(0xFFFFD1E3))
}

// ─────────────────────── 20. Spirit Blue Flame ───────────────────────
private fun DrawScope.drawSpiritFlameFrame(center: Offset, s: Float, ringR: Float) {
    drawCircle(color = Color(0xFF29B6F6).copy(alpha = 0.35f), radius = ringR, center = center, style = Stroke(width = s * 0.022f))
    // Fuoco fatuo ciano in alto a destra
    val orb = Offset(center.x + ringR * 0.78f, center.y - ringR * 0.68f)
    val flameTail = Path().apply {
        moveTo(orb.x, orb.y - s * 0.05f)
        quadraticTo(center.x + ringR * 0.20f, center.y - ringR * 1.15f, center.x - ringR * 0.35f, center.y - ringR * 0.96f)
        quadraticTo(center.x + ringR * 0.25f, center.y - ringR * 0.90f, orb.x, orb.y + s * 0.04f)
        close()
    }
    drawPath(flameTail, Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF00E5FF))))
    drawCircle(Color(0xFF00E5FF), radius = s * 0.075f, center = orb)
    drawCircle(Color(0xFF1A1E2B), radius = s * 0.048f, center = orb)
    drawCircle(Color(0xFFFF5252), radius = s * 0.02f, center = Offset(orb.x + s * 0.01f, orb.y))
    // Piccolo emblema alato in basso
    drawArc(
        color = Color(0xFF90A4AE),
        startAngle = 60f,
        sweepAngle = 60f,
        useCenter = false,
        topLeft = Offset(center.x - ringR, center.y - ringR),
        size = Size(ringR * 2f, ringR * 2f),
        style = Stroke(width = s * 0.036f, cap = StrokeCap.Round)
    )
}

// ─────────────────────── 21. Mecha Visor ───────────────────────
private fun DrawScope.drawMechaVisorFrame(center: Offset, s: Float, ringR: Float) {
    drawArc(
        color = Color(0xFFE53935),
        startAngle = 25f,
        sweepAngle = 130f,
        useCenter = false,
        topLeft = Offset(center.x - ringR, center.y - ringR),
        size = Size(ringR * 2f, ringR * 2f),
        style = Stroke(width = s * 0.065f, cap = StrokeCap.Butt)
    )
    drawArc(
        color = Color(0xFFB0BEC5),
        startAngle = 195f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(center.x - ringR, center.y - ringR),
        size = Size(ringR * 2f, ringR * 2f),
        style = Stroke(width = s * 0.048f, cap = StrokeCap.Butt)
    )
    // Dettagli tech ai lati
    drawRoundRect(Color(0xFF37474F), Offset(center.x - ringR - s * 0.045f, center.y - s * 0.08f), Size(s * 0.07f, s * 0.16f), CornerRadius(s * 0.02f))
    drawRoundRect(Color(0xFF37474F), Offset(center.x + ringR - s * 0.025f, center.y - s * 0.08f), Size(s * 0.07f, s * 0.16f), CornerRadius(s * 0.02f))
    drawCircle(Color(0xFFFF80AB), radius = s * 0.025f, center = Offset(center.x + ringR * 0.88f, center.y - ringR * 0.36f))
}

// ─────────────────────── 22. Bunny 01 Hoodie ───────────────────────
private fun DrawScope.drawBunny01Frame(center: Offset, s: Float, ringR: Float) {
    drawCircle(color = Color(0xFFF7F4EE), radius = ringR, center = center, style = Stroke(width = s * 0.065f))
    // Banda arancione in basso
    drawArc(
        color = Color(0xFFFF7043),
        startAngle = 48f,
        sweepAngle = 84f,
        useCenter = false,
        topLeft = Offset(center.x - ringR, center.y - ringR),
        size = Size(ringR * 2f, ringR * 2f),
        style = Stroke(width = s * 0.078f, cap = StrokeCap.Round)
    )
    // Orecchie da coniglio da cappuccio
    for (dir in listOf(-1f, 1f)) {
        val ex = center.x + dir * ringR * 0.56f
        val ey = center.y - ringR * 0.96f
        rotate(dir * 18f, pivot = Offset(ex, ey)) {
            drawOval(Color(0xFFF7F4EE), Offset(ex - s * 0.06f, ey - s * 0.11f), Size(s * 0.12f, s * 0.22f))
            drawOval(Color(0xFF90A4AE), Offset(ex - s * 0.03f, ey - s * 0.07f), Size(s * 0.06f, s * 0.13f))
            if (dir < 0) {
                drawCircle(Color(0xFFFF7043), radius = s * 0.018f, center = Offset(ex, ey))
            }
        }
    }
}

// ═══════════════════════ PRIMITIVE GRAFICHE CONDIVISE ═══════════════════════

internal fun DrawScope.drawFivePointStar(center: Offset, outerR: Float, color: Color) {
    val innerR = outerR * 0.45f
    val path = Path()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outerR else innerR
        val angle = Math.toRadians((i * 36.0) - 90.0)
        val px = center.x + (r * cos(angle)).toFloat()
        val py = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(path = path, color = color)
}

private fun DrawScope.drawFourPointSparkle(center: Offset, r: Float, color: Color) {
    val inner = r * 0.28f
    val path = Path().apply {
        moveTo(center.x, center.y - r)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + r, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + r)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - r, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.drawSakuraFlower(center: Offset, r: Float) {
    for (i in 0 until 5) {
        val deg = i * 72f - 90f
        rotate(deg, pivot = center) {
            drawOval(
                brush = Brush.verticalGradient(listOf(Color(0xFFFFD6E7), Color(0xFFFF88B5))),
                topLeft = Offset(center.x - r * 0.34f, center.y - r),
                size = Size(r * 0.68f, r * 0.92f)
            )
        }
    }
    drawCircle(Color(0xFFFFE57F), radius = r * 0.22f, center = center)
}

private fun DrawScope.drawPetal(center: Offset, r: Float, angleDeg: Float, color: Color) {
    rotate(angleDeg, pivot = center) {
        drawOval(color, Offset(center.x - r * 0.48f, center.y - r), Size(r * 0.96f, r * 1.8f))
    }
}

private fun DrawScope.drawHeartShape(center: Offset, r: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y + r * 0.85f)
        cubicTo(
            center.x - r * 1.25f, center.y + r * 0.1f,
            center.x - r * 0.95f, center.y - r * 0.95f,
            center.x, center.y - r * 0.25f
        )
        cubicTo(
            center.x + r * 0.95f, center.y - r * 0.95f,
            center.x + r * 1.25f, center.y + r * 0.1f,
            center.x, center.y + r * 0.85f
        )
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.drawCuteFrog(center: Offset, r: Float) {
    val green = Color(0xFF7ED957)
    val darkGreen = Color(0xFF2E5C1E)
    // Occhi sporgenti
    drawCircle(green, radius = r * 0.36f, center = Offset(center.x - r * 0.45f, center.y - r * 0.35f))
    drawCircle(green, radius = r * 0.36f, center = Offset(center.x + r * 0.45f, center.y - r * 0.35f))
    drawCircle(darkGreen, radius = r * 0.17f, center = Offset(center.x - r * 0.45f, center.y - r * 0.35f))
    drawCircle(darkGreen, radius = r * 0.17f, center = Offset(center.x + r * 0.45f, center.y - r * 0.35f))
    drawCircle(Color.White, radius = r * 0.06f, center = Offset(center.x - r * 0.49f, center.y - r * 0.40f))
    drawCircle(Color.White, radius = r * 0.06f, center = Offset(center.x + r * 0.41f, center.y - r * 0.40f))
    // Testa
    drawOval(green, Offset(center.x - r * 0.78f, center.y - r * 0.32f), Size(r * 1.56f, r * 0.96f))
    // Guancette rosa & sorriso
    drawCircle(Color(0xFFFF8FAB), radius = r * 0.12f, center = Offset(center.x - r * 0.46f, center.y + r * 0.22f))
    drawCircle(Color(0xFFFF8FAB), radius = r * 0.12f, center = Offset(center.x + r * 0.46f, center.y + r * 0.22f))
    drawArc(
        darkGreen,
        startAngle = 15f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(center.x - r * 0.26f, center.y - r * 0.04f),
        size = Size(r * 0.52f, r * 0.32f),
        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawLilyPad(center: Offset, r: Float) {
    drawArc(
        color = Color(0xFF66BB6A),
        startAngle = 25f,
        sweepAngle = 315f,
        useCenter = true,
        topLeft = Offset(center.x - r, center.y - r * 0.7f),
        size = Size(r * 2f, r * 1.4f)
    )
}

private fun DrawScope.drawWaterDrop(center: Offset, r: Float) {
    val drop = Path().apply {
        moveTo(center.x, center.y - r)
        quadraticTo(center.x + r * 0.9f, center.y + r * 0.2f, center.x, center.y + r)
        quadraticTo(center.x - r * 0.9f, center.y + r * 0.2f, center.x, center.y - r)
        close()
    }
    drawPath(drop, Color(0xFF90E0EF))
}

private fun DrawScope.drawLotusFlower(center: Offset, r: Float) {
    for (deg in listOf(-40f, 0f, 40f)) {
        rotate(deg, pivot = center) {
            drawOval(Color(0xFFFF99C8), Offset(center.x - r * 0.36f, center.y - r), Size(r * 0.72f, r * 1.1f))
        }
    }
    drawCircle(Color(0xFFFFD54F), radius = r * 0.22f, center = center)
}

private fun DrawScope.drawCrescentMoon(center: Offset, r: Float, color: Color) {
    val p = Path().apply {
        moveTo(center.x - r * 0.1f, center.y - r)
        cubicTo(center.x + r * 1.05f, center.y - r * 0.7f, center.x + r * 1.05f, center.y + r * 0.7f, center.x - r * 0.25f, center.y + r)
        cubicTo(center.x + r * 0.45f, center.y + r * 0.55f, center.x + r * 0.45f, center.y - r * 0.45f, center.x - r * 0.1f, center.y - r)
        close()
    }
    drawPath(p, color)
}

private fun DrawScope.drawMusicNote(center: Offset, r: Float, color: Color) {
    drawCircle(color, radius = r * 0.34f, center = Offset(center.x - r * 0.15f, center.y + r * 0.38f))
    drawLine(color, Offset(center.x + r * 0.12f, center.y + r * 0.38f), Offset(center.x + r * 0.12f, center.y - r * 0.55f), strokeWidth = r * 0.22f, cap = StrokeCap.Round)
    drawLine(color, Offset(center.x + r * 0.12f, center.y - r * 0.55f), Offset(center.x + r * 0.62f, center.y - r * 0.32f), strokeWidth = r * 0.22f, cap = StrokeCap.Round)
}

private fun DrawScope.drawSnowflakeShape(center: Offset, r: Float, color: Color) {
    for (i in 0 until 3) {
        rotate(i * 60f, pivot = center) {
            drawLine(color, Offset(center.x - r, center.y), Offset(center.x + r, center.y), strokeWidth = (r * 0.18f).coerceAtLeast(1.dp.toPx()), cap = StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawIceCrystalCluster(center: Offset, r: Float, flip: Boolean) {
    val dir = if (flip) -1f else 1f
    val colors = listOf(Color(0xFF4FC3F7), Color(0xFF81D4FA), Color(0xFFB3E5FC))
    val spikes = listOf(-25f to 0.9f, 5f to 1.0f, 35f to 0.72f)
    for (i in spikes.indices) {
        val (deg, scale) = spikes[i]
        rotate(deg * dir, pivot = center) {
            val h = r * scale
            val w = r * 0.24f
            val path = Path().apply {
                moveTo(center.x, center.y - h)
                lineTo(center.x + w, center.y - h * 0.25f)
                lineTo(center.x + w * 0.6f, center.y + h * 0.15f)
                lineTo(center.x - w * 0.6f, center.y + h * 0.15f)
                lineTo(center.x - w, center.y - h * 0.25f)
                close()
            }
            drawPath(path, colors[i])
        }
    }
}

private fun DrawScope.drawCatEar(center: Offset, s: Float, ringR: Float, leftSide: Boolean, outer: Color, inner: Color) {
    val dir = if (leftSide) -1f else 1f
    val base = Offset(center.x + dir * ringR * 0.62f, center.y - ringR * 0.68f)
    val tip = Offset(center.x + dir * ringR * 0.94f, center.y - ringR * 1.18f)
    val base2 = Offset(center.x + dir * ringR * 0.25f, center.y - ringR * 0.90f)
    val outerPath = Path().apply {
        moveTo(base.x, base.y)
        lineTo(tip.x, tip.y)
        lineTo(base2.x, base2.y)
        close()
    }
    drawPath(outerPath, outer)
    drawPath(outerPath, outer, style = Stroke(width = s * 0.025f, join = StrokeJoin.Round))
    val innerTip = Offset(
        (base.x + base2.x) * 0.5f + (tip.x - (base.x + base2.x) * 0.5f) * 0.72f,
        (base.y + base2.y) * 0.5f + (tip.y - (base.y + base2.y) * 0.5f) * 0.72f
    )
    val innerPath = Path().apply {
        moveTo(base.x + (base2.x - base.x) * 0.2f, base.y + (base2.y - base.y) * 0.2f)
        lineTo(innerTip.x, innerTip.y)
        lineTo(base2.x + (base.x - base2.x) * 0.2f, base2.y + (base.y - base2.y) * 0.2f)
        close()
    }
    drawPath(innerPath, inner)
}

private fun DrawScope.drawBow(center: Offset, r: Float, color: Color) {
    val left = Path().apply {
        moveTo(center.x, center.y)
        lineTo(center.x - r, center.y - r * 0.55f)
        lineTo(center.x - r, center.y + r * 0.55f)
        close()
    }
    val right = Path().apply {
        moveTo(center.x, center.y)
        lineTo(center.x + r, center.y - r * 0.55f)
        lineTo(center.x + r, center.y + r * 0.55f)
        close()
    }
    drawPath(left, color)
    drawPath(right, color)
    drawCircle(color.copy(alpha = 0.85f), radius = r * 0.24f, center = center)
}

private fun DrawScope.drawAngelWing(center: Offset, r: Float, flip: Boolean) {
    val dir = if (flip) 1f else -1f
    val wing = Path().apply {
        moveTo(center.x, center.y + r * 0.35f)
        cubicTo(center.x + dir * r * 0.9f, center.y + r * 0.1f, center.x + dir * r * 1.15f, center.y - r * 0.65f, center.x + dir * r * 0.55f, center.y - r * 0.85f)
        cubicTo(center.x + dir * r * 0.15f, center.y - r * 0.45f, center.x, center.y - r * 0.1f, center.x, center.y + r * 0.35f)
        close()
    }
    drawPath(wing, Color(0xFFFDFDFF))
    drawPath(wing, Color(0xFFB3C7E6), style = Stroke(width = 1.dp.toPx()))
}
