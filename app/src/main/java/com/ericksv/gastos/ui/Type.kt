@file:OptIn(ExperimentalTextApi::class)

package com.ericksv.gastos.ui

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ericksv.gastos.R

private fun archivo(weight: FontWeight, width: Float = 100f) = Font(
    R.font.archivo, weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight), FontVariation.width(width)),
)

private val Archivo = FontFamily(
    archivo(FontWeight.Normal), archivo(FontWeight.Medium), archivo(FontWeight.SemiBold), archivo(FontWeight.Bold),
)

/** Algo más ancha, solo para los montos grandes. */
private val ArchivoWide = FontFamily(archivo(FontWeight.Bold, width = 112f))

private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, family: FontFamily = Archivo) = TextStyle(
    fontFamily = family, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = 0.sp,
    // Cifras del mismo ancho, para que los montos queden alineados.
    fontFeatureSettings = "tnum",
)

val GastosTypography = Typography(
    displayLarge = style(57, 62, FontWeight.Bold, ArchivoWide),
    displayMedium = style(52, 56, FontWeight.Bold, ArchivoWide),
    displaySmall = style(48, 52, FontWeight.Bold, ArchivoWide),
    headlineLarge = style(36, 40, FontWeight.Bold, ArchivoWide),
    headlineMedium = style(32, 36, FontWeight.Bold, ArchivoWide),
    headlineSmall = style(24, 30, FontWeight.SemiBold),
    titleLarge = style(24, 30, FontWeight.SemiBold),
    titleMedium = style(17, 22, FontWeight.SemiBold),
    titleSmall = style(14, 20, FontWeight.SemiBold),
    bodyLarge = style(16, 22),
    bodyMedium = style(15, 21),
    bodySmall = style(13, 18),
    labelLarge = style(15, 20, FontWeight.SemiBold),
    labelMedium = style(12, 16, FontWeight.Medium),
    labelSmall = style(12, 16),
)
