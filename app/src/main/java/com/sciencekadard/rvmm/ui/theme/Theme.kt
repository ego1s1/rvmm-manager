package com.sciencekadard.rvmm.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.sciencekadard.rvmm.data.AppColorScheme
import com.sciencekadard.rvmm.data.AppSettings
import com.sciencekadard.rvmm.ui.theme.RVMMColors.amoled

val LocalAmoled = staticCompositionLocalOf { false }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RVMMTheme(
    settings: AppSettings,
    content: @Composable () -> Unit,
) {
    val dark = when (settings.themeMode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val reduceMotion = rememberSystemReduceMotion()
    val expressiveMotion = !reduceMotion
    RVMMTheme(
        darkTheme = dark,
        dynamicColor = settings.dynamicColor,
        colorScheme = settings.colorScheme,
        amoled = settings.amoled,
        expressiveMotion = expressiveMotion,
        hapticsEnabled = settings.hapticsEnabled,
        content = content,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RVMMTheme(
    darkTheme: Boolean,
    dynamicColor: Boolean = true,
    colorScheme: AppColorScheme = AppColorScheme.DEFAULT,
    amoled: Boolean = false,
    expressiveMotion: Boolean = true,
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val base: ColorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        else -> RVMMColors.scheme(colorScheme, darkTheme)
    }
    val scheme = if (amoled && darkTheme) base.amoled() else base

    MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = if (expressiveMotion) MotionScheme.expressive() else MotionScheme.standard(),
        shapes = RVMMShapes,
        typography = RVMMTypography,
    ) {
        CompositionLocalProvider(
            LocalAmoled provides (amoled && darkTheme),
            LocalHapticsEnabled provides hapticsEnabled,
            LocalExpressiveMotionEnabled provides expressiveMotion,
            content = content,
        )
    }
}
