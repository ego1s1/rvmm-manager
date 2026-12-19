package com.sciencekadard.rvmm.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.sciencekadard.rvmm.data.AppColorScheme

private data class AccentSpec(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val tertiary: Color,
)

private val ErrorLight = Color(0xFFBA1A1A)
private val OnErrorLight = Color(0xFFFFFFFF)
private val ErrorContainerLight = Color(0xFFFFDAD6)
private val OnErrorContainerLight = Color(0xFF410002)
private val ErrorDark = Color(0xFFFFB4AB)
private val OnErrorDark = Color(0xFF690005)
private val ErrorContainerDark = Color(0xFF93000A)
private val OnErrorContainerDark = Color(0xFFFFDAD6)

private val DarkLowest = Color(0xFF0F0D13)
private val DarkLow = Color(0xFF1D1B20)
private val DarkContainer = Color(0xFF211F26)
private val DarkHigh = Color(0xFF2B2930)
private val DarkHighest = Color(0xFF36343B)

private val LightLowest = Color(0xFFFFFFFF)
private val LightLow = Color(0xFFF7F2FA)
private val LightContainer = Color(0xFFF3EDF7)
private val LightHigh = Color(0xFFECE6F0)
private val LightHighest = Color(0xFFE6E0E9)

private fun Color.blend(foreground: Color, alpha: Float): Color {
    val a = alpha.coerceIn(0f, 1f)
    return Color(
        red = red * (1f - a) + foreground.red * a,
        green = green * (1f - a) + foreground.green * a,
        blue = blue * (1f - a) + foreground.blue * a,
        alpha = 1f,
    )
}

private fun Color.darkened(fraction: Float): Color {
    val f = 1f - fraction.coerceIn(0f, 1f)
    return copy(red = red * f, green = green * f, blue = blue * f)
}

private fun Color.atLightness(lightness: Float): Color {
    val max = maxOf(red, green, blue)
    val min = minOf(red, green, blue)
    val l = lightness.coerceIn(0f, 1f)
    if (max == min) return Color(l, l, l, alpha)
    val d = max - min
    val s = if (l > 0.5f) d / (2f - max - min) else d / (max + min)
    val h = when (max) {
        red -> ((green - blue) / d + (if (green < blue) 6f else 0f)) / 6f
        green -> ((blue - red) / d + 2f) / 6f
        else -> ((red - green) / d + 4f) / 6f
    }
    fun hue2rgb(p: Float, q: Float, t: Float): Float {
        var tt = t
        if (tt < 0f) tt += 1f
        if (tt > 1f) tt -= 1f
        return when {
            tt < 1f / 6f -> p + (q - p) * 6f * tt
            tt < 1f / 2f -> q
            tt < 2f / 3f -> p + (q - p) * (2f / 3f - tt) * 6f
            else -> p
        }
    }
    val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
    val p = 2f * l - q
    return Color(hue2rgb(p, q, h + 1f / 3f), hue2rgb(p, q, h), hue2rgb(p, q, h - 1f / 3f), alpha)
}

private data class ContainerPair(val container: Color, val onContainer: Color)

private fun containerFor(accent: Color, darkTheme: Boolean): ContainerPair =
    if (darkTheme) {
        ContainerPair(accent.atLightness(0.28f), accent.atLightness(0.93f))
    } else {
        ContainerPair(accent.atLightness(0.94f), accent.atLightness(0.10f))
    }

private fun buildDarkScheme(a: AccentSpec): ColorScheme {
    val sec = containerFor(a.secondary, darkTheme = true)
    val ter = containerFor(a.tertiary, darkTheme = true)
    val w = 0.12f
    return darkColorScheme(
        primary = a.primary,
        onPrimary = a.onPrimary,
        primaryContainer = a.primaryContainer,
        onPrimaryContainer = a.onPrimaryContainer,
        secondary = a.secondary,
        secondaryContainer = sec.container,
        onSecondaryContainer = sec.onContainer,
        tertiary = a.tertiary,
        tertiaryContainer = ter.container,
        onTertiaryContainer = ter.onContainer,
        error = ErrorDark,
        onError = OnErrorDark,
        errorContainer = ErrorContainerDark,
        onErrorContainer = OnErrorContainerDark,
        surfaceContainerLowest = DarkLowest.blend(a.primary, w),
        surfaceContainerLow = DarkLow.blend(a.primary, w),
        surfaceContainer = DarkContainer.blend(a.primary, w),
        surfaceContainerHigh = DarkHigh.blend(a.primary, w),
        surfaceContainerHighest = DarkHighest.blend(a.primary, w),
    )
}

private fun buildLightScheme(a: AccentSpec): ColorScheme {
    val sec = containerFor(a.secondary, darkTheme = false)
    val ter = containerFor(a.tertiary, darkTheme = false)
    val w = 0.12f
    return lightColorScheme(
        primary = a.primary,
        onPrimary = a.onPrimary,
        primaryContainer = a.primaryContainer,
        onPrimaryContainer = a.onPrimaryContainer,
        secondary = a.secondary,
        secondaryContainer = sec.container,
        onSecondaryContainer = sec.onContainer,
        tertiary = a.tertiary,
        tertiaryContainer = ter.container,
        onTertiaryContainer = ter.onContainer,
        error = ErrorLight,
        onError = OnErrorLight,
        errorContainer = ErrorContainerLight,
        onErrorContainer = OnErrorContainerLight,
        surfaceContainerLowest = LightLowest.blend(a.primary, w),
        surfaceContainerLow = LightLow.blend(a.primary, w),
        surfaceContainer = LightContainer.blend(a.primary, w),
        surfaceContainerHigh = LightHigh.blend(a.primary, w),
        surfaceContainerHighest = LightHighest.blend(a.primary, w),
    )
}

private fun darkAccent(choice: AppColorScheme): AccentSpec = when (choice) {
    AppColorScheme.DEFAULT -> AccentSpec(Color(0xFFD6C2FF), Color(0xFF2E1B5E), Color(0xFF44307E), Color(0xFFE8DEFF), Color(0xFFC9C0D9), Color(0xFFEFB8C8))
    AppColorScheme.OCEAN -> AccentSpec(Color(0xFF80D5D6), Color(0xFF003737), Color(0xFF004F50), Color(0xFF9CF0F0), Color(0xFFB0CCCB), Color(0xFFB9C6E4))
    AppColorScheme.FOREST -> AccentSpec(Color(0xFFA4D39A), Color(0xFF12370F), Color(0xFF294E22), Color(0xFFC0F0BE), Color(0xFFB9CCB2), Color(0xFFD4C489))
    AppColorScheme.SUNSET -> AccentSpec(Color(0xFFFFB870), Color(0xFF4A2800), Color(0xFF6B3D00), Color(0xFFFFDDBA), Color(0xFFD8C5A0), Color(0xFFEFB8C8))
    AppColorScheme.CATPPUCCIN -> AccentSpec(Color(0xFFCBA6F7), Color(0xFF3A2A5E), Color(0xFF4A3A75), Color(0xFFE9DEF8), Color(0xFFBAC2DE), Color(0xFF94E2D5))
    AppColorScheme.NORD -> AccentSpec(Color(0xFF88C0D0), Color(0xFF12242C), Color(0xFF2A4A56), Color(0xFFD8EEF3), Color(0xFF81A7C9), Color(0xFF8FBCBB))
    AppColorScheme.GRUVBOX -> AccentSpec(Color(0xFFFABD2F), Color(0xFF3A2700), Color(0xFF6E5200), Color(0xFFFFE7B3), Color(0xFF83A598), Color(0xFFFE8019))
    AppColorScheme.DRACULA -> AccentSpec(Color(0xFFBD93F9), Color(0xFF2E1B4D), Color(0xFF4A3573), Color(0xFFE9DCFF), Color(0xFFFF79C6), Color(0xFF50FA7B))
    AppColorScheme.TOKYO_NIGHT -> AccentSpec(Color(0xFFBB9AF7), Color(0xFF241B4D), Color(0xFF443A75), Color(0xFFE6DEFF), Color(0xFF7AA2F7), Color(0xFF7DCFFF))
    AppColorScheme.EVERFOREST -> AccentSpec(Color(0xFFA7C080), Color(0xFF1E2A12), Color(0xFF3A4A2A), Color(0xFFDFECCD), Color(0xFF7FBBB3), Color(0xFFD699B6))
    AppColorScheme.MONOCHROME -> AccentSpec(Color(0xFFE0E0E0), Color(0xFF1A1A1A), Color(0xFF333333), Color(0xFFEDEDED), Color(0xFFB0B0B0), Color(0xFF8A8A8A))
}

private fun lightAccent(choice: AppColorScheme): AccentSpec = when (choice) {
    AppColorScheme.DEFAULT -> AccentSpec(Color(0xFF6445A8), Color(0xFFFFFFFF), Color(0xFFE6D9FF), Color(0xFF1E1042), Color(0xFF585B93), Color(0xFF8F4958))
    AppColorScheme.OCEAN -> AccentSpec(Color(0xFF00696B), Color(0xFFFFFFFF), Color(0xFF9CF0F0), Color(0xFF002020), Color(0xFF4A6363), Color(0xFF4D5F7C))
    AppColorScheme.FOREST -> AccentSpec(Color(0xFF406836), Color(0xFFFFFFFF), Color(0xFFC0F0BE), Color(0xFF0A2007), Color(0xFF54634D), Color(0xFF6B6B22))
    AppColorScheme.SUNSET -> AccentSpec(Color(0xFF8C4E00), Color(0xFFFFFFFF), Color(0xFFFFDDBA), Color(0xFF2E1500), Color(0xFF6F5B40), Color(0xFF7E525E))
    AppColorScheme.CATPPUCCIN -> AccentSpec(Color(0xFF8839EF), Color(0xFFFFFFFF), Color(0xFFE9DCFF), Color(0xFF241B3D), Color(0xFF5C5F77), Color(0xFF179299))
    AppColorScheme.NORD -> AccentSpec(Color(0xFF5E81AC), Color(0xFFFFFFFF), Color(0xFFD8E4F0), Color(0xFF1A2B3D), Color(0xFF4C566A), Color(0xFF4A7D78))
    AppColorScheme.GRUVBOX -> AccentSpec(Color(0xFFB57614), Color(0xFFFFFFFF), Color(0xFFF2DCAE), Color(0xFF3D2A00), Color(0xFF076678), Color(0xFFAF3A03))
    AppColorScheme.DRACULA -> AccentSpec(Color(0xFF6440A5), Color(0xFFFFFFFF), Color(0xFFE4D7FB), Color(0xFF241640), Color(0xFFA24D8F), Color(0xFF1F7A3D))
    AppColorScheme.TOKYO_NIGHT -> AccentSpec(Color(0xFF34548A), Color(0xFFFFFFFF), Color(0xFFD9E4F5), Color(0xFF16294A), Color(0xFF5A6C8D), Color(0xFF0F7B9C))
    AppColorScheme.EVERFOREST -> AccentSpec(Color(0xFF4C7A5D), Color(0xFFFFFFFF), Color(0xFFD5E8D5), Color(0xFF14291C), Color(0xFF5E6F5B), Color(0xFF8C5A72))
    AppColorScheme.MONOCHROME -> AccentSpec(Color(0xFF212121), Color(0xFFFFFFFF), Color(0xFFE2E2E2), Color(0xFF141414), Color(0xFF5A5A5A), Color(0xFF8A8A8A))
}

internal object RVMMColors {
    fun scheme(preset: AppColorScheme, dark: Boolean): ColorScheme =
        if (dark) buildDarkScheme(darkAccent(preset)) else buildLightScheme(lightAccent(preset))

    fun ColorScheme.amoled(): ColorScheme = copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceDim = Color.Black,
        surfaceBright = surfaceBright.darkened(0.45f),
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = surfaceContainerLow.darkened(0.45f),
        surfaceContainer = surfaceContainer.darkened(0.35f),
        surfaceContainerHigh = surfaceContainerHigh.darkened(0.25f),
        surfaceContainerHighest = surfaceContainerHighest.darkened(0.12f),
        surfaceVariant = surfaceVariant.darkened(0.35f),
        scrim = Color.Black,
    )
}
