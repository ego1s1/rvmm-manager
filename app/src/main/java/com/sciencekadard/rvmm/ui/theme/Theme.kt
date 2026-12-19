package com.sciencekadard.rvmm.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sciencekadard.rvmm.R
import com.sciencekadard.rvmm.data.AppSettings

private val LightColors = lightColorScheme(
    primary = Color(0xFF0963C7),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE3EFFF),
    onPrimaryContainer = Color(0xFF003F89),
    secondary = Color(0xFF127152),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDDEFE4),
    onSecondaryContainer = Color(0xFF0F3320),
    tertiary = Color(0xFF5E5A52),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEFEAE0),
    onTertiaryContainer = Color(0xFF2B2823),
    background = Color(0xFFF5F6FA),
    onBackground = Color(0xFF101319),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF101319),
    surfaceVariant = Color(0xFFEDF0F5),
    onSurfaceVariant = Color(0xFF555D6A),
    outline = Color(0xFF656D7B),
    outlineVariant = Color(0xFFE4E7EE),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    surfaceContainer = Color(0xFFEEF1F7),
    surfaceContainerHigh = Color(0xFFE7EAF2),
    surfaceContainerLow = Color(0xFFFFFFFF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF88C3FF),
    onPrimary = Color(0xFF002F59),
    primaryContainer = Color(0xFF173757),
    onPrimaryContainer = Color(0xFFD2E8FF),
    secondary = Color(0xFF86C7A6),
    onSecondary = Color(0xFF0B3823),
    secondaryContainer = Color(0xFF1E3A2B),
    onSecondaryContainer = Color(0xFFC8EFD9),
    tertiary = Color(0xFFD2C8B8),
    onTertiary = Color(0xFF33302A),
    tertiaryContainer = Color(0xFF2A2722),
    onTertiaryContainer = Color(0xFFE8E1D4),
    background = Color(0xFF101216),
    onBackground = Color(0xFFF3F6FB),
    surface = Color(0xFF1B1E25),
    onSurface = Color(0xFFF3F6FB),
    surfaceVariant = Color(0xFF282D36),
    onSurfaceVariant = Color(0xFFB4BDCC),
    outline = Color(0xFF99A5B7),
    outlineVariant = Color(0xFF303641),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    surfaceContainer = Color(0xFF222630),
    surfaceContainerHigh = Color(0xFF282D36),
    surfaceContainerLow = Color(0xFF1B1E25),
)

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private val figtree = FontFamily(
    *listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold).map { weight ->
        Font(R.font.figtree, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
    }.toTypedArray()
)

private fun type(size: Int, height: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = figtree, fontWeight = weight, fontSize = size.sp, lineHeight = height.sp,
    fontFeatureSettings = "tnum",
)

private val RVMMTypography = Typography(
    headlineSmall = type(34, 40, FontWeight.SemiBold).copy(letterSpacing = (-0.8).sp),
    titleLarge = type(23, 28, FontWeight.SemiBold),
    titleMedium = type(19, 24, FontWeight.SemiBold),
    titleSmall = type(16, 22, FontWeight.SemiBold),
    bodyLarge = type(16, 24),
    bodyMedium = type(15, 21),
    bodySmall = type(14, 20),
    labelLarge = type(15, 20, FontWeight.SemiBold),
    labelMedium = type(14, 20, FontWeight.Medium),
    labelSmall = type(13, 18, FontWeight.Medium),
)

private val RVMMShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun RVMMTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = when (settings.themeMode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = RVMMTypography,
        shapes = RVMMShapes,
        content = content,
    )
}
