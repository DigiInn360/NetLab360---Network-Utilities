package com.digiinn360.netlab.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.digiinn360.netlab.app.R

private fun sora(weight: FontWeight) =
    Font(
        resId = R.font.sora_variable,
        weight = weight,
        variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
    )

private fun mono(weight: FontWeight) =
    Font(
        resId = R.font.jetbrains_mono_variable,
        weight = weight,
        variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
    )

/** Sora: display, headlines, titles and body copy. */
val SoraFamily =
    FontFamily(
        sora(FontWeight.Light),
        sora(FontWeight.Normal),
        sora(FontWeight.Medium),
        sora(FontWeight.SemiBold),
        sora(FontWeight.Bold),
    )

/** JetBrains Mono: every number, address, port and technical label (as on digiinn360.com). */
val MonoFamily =
    FontFamily(
        mono(FontWeight.Normal),
        mono(FontWeight.Medium),
        mono(FontWeight.SemiBold),
        mono(FontWeight.Bold),
    )

private fun sora(
    size: Int,
    line: Int,
    weight: FontWeight,
    tracking: Double = 0.0,
) = TextStyle(
    fontFamily = SoraFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.em,
)

val AppTypography =
    Typography(
        displayLarge = sora(54, 60, FontWeight.SemiBold, -0.02),
        displayMedium = sora(42, 48, FontWeight.SemiBold, -0.02),
        displaySmall = sora(32, 38, FontWeight.SemiBold, -0.015),
        headlineLarge = sora(28, 34, FontWeight.SemiBold, -0.01),
        headlineMedium = sora(24, 30, FontWeight.SemiBold, -0.01),
        headlineSmall = sora(21, 28, FontWeight.SemiBold, -0.005),
        titleLarge = sora(19, 26, FontWeight.SemiBold),
        titleMedium = sora(16, 22, FontWeight.SemiBold),
        titleSmall = sora(14, 20, FontWeight.SemiBold),
        bodyLarge = sora(16, 24, FontWeight.Normal),
        bodyMedium = sora(14, 21, FontWeight.Normal),
        bodySmall = sora(12, 18, FontWeight.Normal, 0.005),
        labelLarge = sora(14, 20, FontWeight.SemiBold, 0.005),
        labelMedium = sora(12, 16, FontWeight.Medium, 0.01),
        labelSmall =
            TextStyle(
                fontFamily = MonoFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.02.em,
            ),
    )

/** Mono styles for figures: latency, IPs, ports, MACs. */
object MonoText {
    val figureLarge = TextStyle(fontFamily = MonoFamily, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.02).em)
    val figure = TextStyle(fontFamily = MonoFamily, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp)
    val body = TextStyle(fontFamily = MonoFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp)
    val label = TextStyle(fontFamily = MonoFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.08.em)
}
