package com.example.powertracker.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.Font
import powertracker.composeapp.generated.resources.Res
import powertracker.composeapp.generated.resources.montserrat_bold
import powertracker.composeapp.generated.resources.montserrat_medium
import powertracker.composeapp.generated.resources.montserrat_regular
import powertracker.composeapp.generated.resources.montserrat_semibold

/** Gives every digit the same width, so readings don't shift and columns line up. */
val TextStyle.tabular: TextStyle get() = copy(fontFeatureSettings = "tnum")

@Composable
fun appTypography(): Typography {
    val montserrat = FontFamily(
        Font(Res.font.montserrat_regular, weight = FontWeight.Normal),
        Font(Res.font.montserrat_medium, weight = FontWeight.Medium),
        Font(Res.font.montserrat_semibold, weight = FontWeight.SemiBold),
        Font(Res.font.montserrat_bold, weight = FontWeight.Bold),
    )

    fun style(size: Int, line: Int, weight: FontWeight, tracking: TextUnit = 0.em) = TextStyle(
        fontFamily = montserrat,
        fontSize = size.sp,
        lineHeight = line.sp,
        fontWeight = weight,
        letterSpacing = tracking,
    )

    return Typography(
        displayLarge = style(60, 64, FontWeight.SemiBold, (-0.035).em),
        displayMedium = style(44, 50, FontWeight.SemiBold, (-0.03).em),
        displaySmall = style(36, 42, FontWeight.SemiBold, (-0.025).em),
        headlineLarge = style(30, 36, FontWeight.Bold, (-0.02).em),
        headlineMedium = style(26, 32, FontWeight.Bold, (-0.02).em),
        headlineSmall = style(22, 28, FontWeight.SemiBold, (-0.015).em),
        titleLarge = style(20, 26, FontWeight.SemiBold, (-0.01).em),
        titleMedium = style(16, 22, FontWeight.SemiBold),
        titleSmall = style(14, 20, FontWeight.SemiBold),
        bodyLarge = style(16, 24, FontWeight.Normal),
        bodyMedium = style(14, 21, FontWeight.Normal),
        bodySmall = style(13, 18, FontWeight.Normal),
        labelLarge = style(15, 20, FontWeight.SemiBold),
        labelMedium = style(12, 16, FontWeight.Medium),
        labelSmall = style(11, 14, FontWeight.Medium),
    )
}
