@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.sciencekadard.rvmm.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sciencekadard.rvmm.R

val IosevkaMono = FontFamily(
    Font(resId = R.font.iosevka_nerd_mono_regular, weight = FontWeight.Normal),
    Font(resId = R.font.iosevka_nerd_mono_regular, weight = FontWeight.Medium),
    Font(resId = R.font.iosevka_nerd_mono_semibold, weight = FontWeight.SemiBold),
    Font(resId = R.font.iosevka_nerd_mono_semibold, weight = FontWeight.Bold),
)

internal val BodyFlex = FontFamily(
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(400),
            FontVariation.width(100f),
            FontVariation.grade(0),
            FontVariation.opticalSizing(14.sp),
        ),
    ),
)

internal val HeadingFlex = FontFamily(
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(600),
            FontVariation.width(100f),
            FontVariation.grade(0),
            FontVariation.opticalSizing(18.sp),
        ),
    ),
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(700),
            FontVariation.width(100f),
            FontVariation.grade(0),
            FontVariation.opticalSizing(20.sp),
        ),
    ),
    Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight.Black,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(900),
            FontVariation.width(100f),
            FontVariation.grade(0),
            FontVariation.opticalSizing(28.sp),
        ),
    ),
)

private val baseline = Typography()

private fun TextStyle.body() = copy(fontFamily = BodyFlex)
private fun TextStyle.heading() = copy(fontFamily = HeadingFlex)

val TopBarTitleStyle = TextStyle(
    fontFamily = HeadingFlex,
    fontWeight = FontWeight.Black,
    fontSize = 28.sp,
    lineHeight = 28.sp,
)

val RVMMTypography = baseline.copy(
    displayLarge = baseline.displayLarge.heading(),
    displayMedium = baseline.displayMedium.heading(),
    displaySmall = baseline.displaySmall.heading(),
    headlineLarge = baseline.headlineLarge.heading(),
    headlineMedium = baseline.headlineMedium.heading(),
    headlineSmall = baseline.headlineSmall.heading(),
    titleLarge = baseline.titleLarge.heading().copy(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleMedium = baseline.titleMedium.heading().copy(
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    titleSmall = baseline.titleSmall.heading(),
    bodyLarge = baseline.bodyLarge.body().copy(
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = baseline.bodyMedium.body(),
    bodySmall = baseline.bodySmall.body(),
    labelLarge = baseline.labelLarge.heading(),
    labelMedium = baseline.labelMedium.heading(),
    labelSmall = baseline.labelSmall.heading(),
)

private fun TextStyle.emphasized(weight: FontWeight = FontWeight.Bold) =
    copy(fontFamily = HeadingFlex, fontWeight = weight)

object RVMMEmphasized {
    val displaySmall: TextStyle = RVMMTypography.displaySmall.emphasized()
    val headlineMedium: TextStyle = RVMMTypography.headlineMedium.emphasized()
    val headlineSmall: TextStyle = RVMMTypography.headlineSmall.emphasized()
    val titleLarge: TextStyle = RVMMTypography.titleLarge.emphasized(FontWeight.Bold)
    val titleMedium: TextStyle = RVMMTypography.titleMedium.emphasized(FontWeight.Bold)
    val titleSmall: TextStyle = RVMMTypography.titleSmall.emphasized()
    val bodyLarge: TextStyle = RVMMTypography.bodyLarge.emphasized(FontWeight.SemiBold)
    val bodyMedium: TextStyle = RVMMTypography.bodyMedium.emphasized(FontWeight.SemiBold)
    val labelLarge: TextStyle = RVMMTypography.labelLarge.emphasized()
}
