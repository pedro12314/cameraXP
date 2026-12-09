package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = PremiumYellow,
    secondary = PremiumYellow,
    tertiary = PremiumYellow,
    background = PremiumBlack,
    surface = DarkGrey,
    onPrimary = PremiumBlack,
    onSecondary = PremiumBlack,
    onBackground = SoftWhite,
    onSurface = SoftWhite
  )

private val ChristmasColorScheme =
  darkColorScheme(
    primary = ChristmasGold,
    primaryContainer = Color(0xFF2A1E00),
    secondary = ChristmasRed,
    secondaryContainer = Color(0xFF3A0A09),
    tertiary = ChristmasPineGreen,
    tertiaryContainer = Color(0xFF0D2210),
    background = XmasBg,
    surface = XmasCard,
    surfaceVariant = Color(0xFF142218),
    surfaceTint = ChristmasGold.copy(alpha = 0.06f),
    outline = XmasBorder,
    outlineVariant = XmasSeparator,
    onPrimary = PremiumBlack,
    onPrimaryContainer = ChristmasGold,
    onSecondary = ChristmasIceWhite,
    onSecondaryContainer = ChristmasIceWhite,
    onTertiary = ChristmasIceWhite,
    onBackground = ChristmasIceWhite,
    onSurface = ChristmasIceWhite,
    onSurfaceVariant = XmasLabel
  )

private val LightColorScheme = DarkColorScheme // Always premium dark mode for camera!

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true,
  dynamicColor: Boolean = false, // Disable dynamic colors to keep premium yellow/black styling consistent
  christmasTheme: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (christmasTheme) ChristmasColorScheme else DarkColorScheme

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
