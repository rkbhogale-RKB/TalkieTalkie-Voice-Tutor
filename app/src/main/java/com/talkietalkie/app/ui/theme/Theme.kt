package com.talkietalkie.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object TalkieColors {
    val IndigoPrimary = Color(0xFF4338CA)
    val IndigoDeep = Color(0xFF312E81)
    val IndigoSoft = Color(0xFFEEF2FF)
    val CoralAccent = Color(0xFFF97316)
    val CoralSoft = Color(0xFFFFF7ED)
    val EmeraldSuccess = Color(0xFF059669)
    val EmeraldSoft = Color(0xFFECFDF5)
    val RoseError = Color(0xFFDC2626)
    val RoseSoft = Color(0xFFFEF2F2)
    val AmberWarn = Color(0xFFD97706)
    val AmberSoft = Color(0xFFFFFBEB)
    val Background = Color(0xFFF7F8FC)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceMuted = Color(0xFFF1F5F9)
    val TextPrimary = Color(0xFF0F172A)
    val TextSecondary = Color(0xFF475569)
    val BorderLight = Color(0xFFE2E8F0)
}

private val LightColors = lightColorScheme(
    primary = TalkieColors.IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = TalkieColors.IndigoSoft,
    onPrimaryContainer = TalkieColors.IndigoDeep,
    secondary = TalkieColors.CoralAccent,
    onSecondary = Color.White,
    secondaryContainer = TalkieColors.CoralSoft,
    onSecondaryContainer = Color(0xFF9A3412),
    tertiary = TalkieColors.EmeraldSuccess,
    background = TalkieColors.Background,
    onBackground = TalkieColors.TextPrimary,
    surface = TalkieColors.Surface,
    onSurface = TalkieColors.TextPrimary,
    surfaceVariant = TalkieColors.SurfaceMuted,
    onSurfaceVariant = TalkieColors.TextSecondary,
    outline = TalkieColors.BorderLight,
    error = TalkieColors.RoseError
)

private val TalkieTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 23.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun TalkieTalkieTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = TalkieTypography,
        content = content
    )
}
