package com.ericksv.gastos.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ericksv.gastos.R

private val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal), Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
)

/** Más estrecha, para cifras y títulos: un monto largo cabe sin reducirse. */
private val Figures = FontFamily(Font(R.font.barlow_cifras, FontWeight.SemiBold))

private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, family: FontFamily = Barlow) = TextStyle(
    fontFamily = family, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = 0.sp,
    // Cifras del mismo ancho, para que los montos queden alineados.
    fontFeatureSettings = "tnum",
)

private fun figures(size: Int, line: Int) = style(size, line, FontWeight.SemiBold, Figures)

val GastosTypography = Typography(
    displayLarge = figures(64, 68),
    displayMedium = figures(56, 60),
    displaySmall = figures(46, 50),
    headlineLarge = figures(38, 42),
    headlineMedium = figures(32, 36),
    headlineSmall = figures(28, 32),
    titleLarge = figures(24, 28),
    titleMedium = style(18, 24, FontWeight.SemiBold),
    titleSmall = style(15, 20, FontWeight.SemiBold),
    bodyLarge = style(18, 24),
    bodyMedium = style(16, 22),
    bodySmall = style(15, 20),
    labelLarge = style(16, 20, FontWeight.SemiBold),
    labelMedium = style(14, 18, FontWeight.Medium),
    labelSmall = style(13, 16),
)

/** Botones, campos y selectores. Las ventanas usan una esquina algo mayor; las barras y tablas, ninguna. */
val Corner = RoundedCornerShape(6.dp)
val DialogCorner = RoundedCornerShape(12.dp)
