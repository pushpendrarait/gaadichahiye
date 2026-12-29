package com.gaadichahiye.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object GcColors {
    val NavyDeep = Color(0xFF0F2942)
    val NavyMid = Color(0xFF163A5F)
    val NavySoft = Color(0xFFE6EEF6)
    val Amber = Color(0xFFE86A00)
    val AmberDark = Color(0xFFC25700)
    val AmberSoft = Color(0xFFFFF1E6)
    val Emerald = Color(0xFF059669)
    val EmeraldSoft = Color(0xFFE6F7F1)
    val RedError = Color(0xFFB91C1C)
    val RedSoft = Color(0xFFFEE2E2)
    val SurfaceBg = Color(0xFFF8F9FC)
    val CardBg = Color(0xFFFFFFFF)
    val Border = Color(0xFFDDE3EC)
    val TextPrimary = Color(0xFF0F172A)
    val TextSecondary = Color(0xFF475569)
    val TextMuted = Color(0xFF64748B)
    val WhatsApp = Color(0xFF128C7E)
}

private val GaadiColorScheme = lightColorScheme(
    primary = GcColors.NavyDeep,
    onPrimary = Color.White,
    primaryContainer = GcColors.NavySoft,
    onPrimaryContainer = GcColors.NavyDeep,
    secondary = GcColors.Amber,
    onSecondary = Color.White,
    secondaryContainer = GcColors.AmberSoft,
    onSecondaryContainer = GcColors.AmberDark,
    tertiary = GcColors.Emerald,
    onTertiary = Color.White,
    tertiaryContainer = GcColors.EmeraldSoft,
    onTertiaryContainer = Color(0xFF065F46),
    background = GcColors.SurfaceBg,
    onBackground = GcColors.TextPrimary,
    surface = GcColors.CardBg,
    onSurface = GcColors.TextPrimary,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = GcColors.TextSecondary,
    outline = GcColors.Border,
    error = GcColors.RedError,
    onError = Color.White,
    errorContainer = GcColors.RedSoft,
    onErrorContainer = GcColors.RedError
)

private val GaadiTypography = Typography(
    headlineLarge = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 32.sp, color = GcColors.TextPrimary),
    headlineSmall = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp, color = GcColors.TextPrimary),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp, color = GcColors.TextPrimary),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp, color = GcColors.TextPrimary),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp, color = GcColors.TextPrimary),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 22.sp, color = GcColors.TextPrimary),
    bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, lineHeight = 19.sp, color = GcColors.TextSecondary),
    bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal, lineHeight = 16.sp, color = GcColors.TextMuted),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, lineHeight = 14.sp)
)

@Composable
fun GaadiChahiyeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GaadiColorScheme,
        typography = GaadiTypography,
        content = content
    )
}
