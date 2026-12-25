package com.melody.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val MelodyBackground = Color(0xFF0C0A12)
val MelodySurface = Color(0xFF15121F)
val MelodySurfaceHigh = Color(0xFF211C31)
val MelodySurfaceHighest = Color(0xFF2A2439)
val MelodyPrimary = Color(0xFFFF8DA8)
val MelodyPrimaryDeep = Color(0xFF7C4DFF)
val MelodySecondary = Color(0xFFC7BFFF)
val MelodyTertiary = Color(0xFF7DE2D1)
val MelodyText = Color(0xFFF5F1FA)
val MelodyMuted = Color(0xFFA8A0B8)
val MelodyOutline = Color(0xFF5C5470)

private val MelodyDarkColorScheme = darkColorScheme(
    primary = MelodyPrimary,
    onPrimary = Color(0xFF4A0B1A),
    primaryContainer = Color(0xFF5D1B2D),
    onPrimaryContainer = Color(0xFFFFD9E1),
    secondary = MelodySecondary,
    onSecondary = Color(0xFF27205A),
    secondaryContainer = Color(0xFF3A326B),
    onSecondaryContainer = Color(0xFFE5E0FF),
    tertiary = MelodyTertiary,
    onTertiary = Color(0xFF00382F),
    tertiaryContainer = Color(0xFF005046),
    onTertiaryContainer = Color(0xFF9CFFEC),
    background = MelodyBackground,
    onBackground = MelodyText,
    surface = MelodySurface,
    onSurface = MelodyText,
    surfaceVariant = MelodySurfaceHigh,
    onSurfaceVariant = MelodyMuted,
    surfaceContainerLowest = MelodyBackground,
    surfaceContainerLow = Color(0xFF12101A),
    surfaceContainer = Color(0xFF181423),
    surfaceContainerHigh = MelodySurfaceHigh,
    surfaceContainerHighest = MelodySurfaceHighest,
    outline = MelodyOutline,
    outlineVariant = Color(0xFF312B42),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    scrim = Color.Black
)

private val MelodyTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 1.2.sp
    )
)

@Composable
fun MelodyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MelodyDarkColorScheme,
        typography = MelodyTypography,
        content = content
    )
}
