package com.footballiq.kids.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.footballiq.kids.R

// Pitch-green palette (PRD section 9: cheerful but controlled)
val PitchGreen = Color(0xFF2E7D32)
val PitchGreenDark = Color(0xFF1B5E20)
val PitchGreenLight = Color(0xFF66BB6A)
val GrassSurface = Color(0xFFE8F5E9)
val BallOrange = Color(0xFFEF6C00)
val BallOrangeLight = Color(0xFFFFB74D)
val LineWhite = Color(0xFFF6FFF6)
val InkDark = Color(0xFF16261A)
val InkSoft = Color(0xFF4E6A55)
val CardWhite = Color(0xFFFFFFFF)
val WarnAmber = Color(0xFFF9A825)
val ErrorRed = Color(0xFFC62828)

private val LightColors: ColorScheme = lightColorScheme(
    primary = PitchGreen,
    onPrimary = Color.White,
    primaryContainer = PitchGreenLight,
    onPrimaryContainer = PitchGreenDark,
    secondary = BallOrange,
    onSecondary = Color.White,
    secondaryContainer = BallOrangeLight,
    onSecondaryContainer = Color(0xFF4A2500),
    tertiary = Color(0xFF00897B),
    background = Color(0xFFF4FAF4),
    onBackground = InkDark,
    surface = CardWhite,
    onSurface = InkDark,
    surfaceVariant = GrassSurface,
    onSurfaceVariant = InkSoft,
    outline = Color(0xFFB7C9B9),
    error = ErrorRed,
)

// Vazirmatn - readable Persian font (PRD section 9)
val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

private fun typography(): Typography {
    val base = Vazirmatn
    return Typography(
        displaySmall = TextStyle(fontFamily = base, fontWeight = FontWeight.Bold, fontSize = 32.sp),
        headlineLarge = TextStyle(fontFamily = base, fontWeight = FontWeight.Bold, fontSize = 28.sp),
        headlineMedium = TextStyle(fontFamily = base, fontWeight = FontWeight.Bold, fontSize = 24.sp),
        headlineSmall = TextStyle(fontFamily = base, fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
        titleLarge = TextStyle(fontFamily = base, fontWeight = FontWeight.Bold, fontSize = 19.sp),
        titleMedium = TextStyle(fontFamily = base, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
        titleSmall = TextStyle(fontFamily = base, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
        bodyLarge = TextStyle(fontFamily = base, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 26.sp),
        bodyMedium = TextStyle(fontFamily = base, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 23.sp),
        bodySmall = TextStyle(fontFamily = base, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 19.sp),
        labelLarge = TextStyle(fontFamily = base, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
        labelMedium = TextStyle(fontFamily = base, fontWeight = FontWeight.Medium, fontSize = 13.sp),
        labelSmall = TextStyle(fontFamily = base, fontWeight = FontWeight.Medium, fontSize = 11.sp),
    )
}

@Composable
fun FootballIQTheme(content: @Composable () -> Unit) {
    // The app is Persian-first; a single light pitch theme keeps the child experience consistent.
    MaterialTheme(
        colorScheme = LightColors,
        typography = typography(),
        content = content,
    )
}
