package com.ericksv.gastos.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Colores con significado: el negro es lo que salió y el azul lo que sigue siendo tuyo.
 * El rojo (colorScheme.error) se reserva para límites superados, faltantes, errores y borrar.
 */
data class AppColors(
    val spent: Color,
    val yours: Color,
    /** Nunca lleva texto: siempre acompaña a una cifra. */
    val soft: Color,
    val panel: Color,
    /** Barras que acompañan a la principal. */
    val muted: Color,
    /** Bloque de color con texto blanco encima. */
    val block: Color,
    /** Velo de la barra de vidrio, y la cápsula de la pestaña activa con su texto. */
    val glass: Color,
    /** Borde del vidrio: en claro lo separa del fondo blanco; en oscuro basta el brillo propio. */
    val glassEdge: Color,
    /** Borde de los selectores: no flotan sobre nada, así que también lo necesitan en oscuro. */
    val choiceEdge: Color,
    val capsule: Color,
    val onCapsule: Color,
)

object Palette {
    private val ElectricBlue = Color(0xFF1447E6)

    val lightColors = AppColors(
        spent = Color.Black, yours = ElectricBlue, soft = Color(0xFF9DBBFF), panel = Color(0xFFEEF3FF),
        muted = Color(0xFFB4C0D8), block = ElectricBlue,
        glass = Color(0xFFE6EEFF).copy(alpha = 0.55f), glassEdge = Color(0xFF7FA3F5).copy(alpha = 0.6f),
        choiceEdge = Color(0xFF7FA3F5).copy(alpha = 0.6f),
        capsule = Color(0xFFC6D6FF).copy(alpha = 0.9f), onCapsule = Color(0xFF1038C8),
    )
    val darkColors = AppColors(
        spent = Color(0xFFF0F4FF), yours = Color(0xFF4D82FF), soft = Color(0xFF23458F), panel = Color(0xFF0B1426),
        muted = Color(0xFF3F4E6E), block = ElectricBlue,
        glass = Color(0xFF101C33).copy(alpha = 0.66f), glassEdge = Color.Transparent,
        choiceEdge = Color(0xFF2A3A5C),
        capsule = Color(0xFF17327A).copy(alpha = 0.92f),
        onCapsule = Color(0xFFC4D6FF),
    )

    val light: ColorScheme = lightColorScheme(
        // Botón de los avisos, que van sobre el fondo contrario.
        inversePrimary = Color(0xFF9DBBFF),
        primary = Color.Black, onPrimary = Color.White,
        primaryContainer = Color(0xFFEEF3FF), onPrimaryContainer = Color.Black,
        // Opción elegida en botones y etiquetas.
        secondary = Color.Black, onSecondary = Color.White,
        secondaryContainer = Color.Black, onSecondaryContainer = Color.White,
        tertiary = Color.Black, onTertiary = Color.White,
        error = Color(0xFFC4232F), onError = Color.White,
        background = Color.White, onBackground = Color.Black,
        surface = Color.White, onSurface = Color.Black,
        surfaceVariant = Color(0xFFEEF3FF), onSurfaceVariant = Color(0xFF55617A),
        surfaceTint = Color.White,
        outline = Color(0xFF76829B), outlineVariant = Color(0xFFD3DCEE),
        inverseSurface = Color.Black, inverseOnSurface = Color.White,
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
        surfaceContainer = Color.White, surfaceContainerHigh = Color.White,
        surfaceContainerHighest = Color(0xFFEEF3FF),
    )
    val dark: ColorScheme = darkColorScheme(
        inversePrimary = ElectricBlue,
        primary = Color.White, onPrimary = Color.Black,
        primaryContainer = Color(0xFF0B1426), onPrimaryContainer = Color.White,
        secondary = Color.White, onSecondary = Color.Black,
        secondaryContainer = Color.White, onSecondaryContainer = Color.Black,
        tertiary = Color.White, onTertiary = Color.Black,
        error = Color(0xFFFF8A8F), onError = Color.Black,
        background = Color.Black, onBackground = Color.White,
        surface = Color.Black, onSurface = Color.White,
        surfaceVariant = Color(0xFF0B1426), onSurfaceVariant = Color(0xFF98A4BC),
        surfaceTint = Color.Black,
        outline = Color(0xFF6F7C97), outlineVariant = Color(0xFF26324A),
        inverseSurface = Color(0xFFE6ECFA), inverseOnSurface = Color.Black,
        surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF0B1426),
        surfaceContainer = Color(0xFF0B1426), surfaceContainerHigh = Color(0xFF0B1426),
        surfaceContainerHighest = Color(0xFF16223B),
    )
}

private val LocalAppColors = staticCompositionLocalOf { Palette.lightColors }

val appColors: AppColors
    @Composable @ReadOnlyComposable get() = LocalAppColors.current

@Composable
fun GastosTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(LocalAppColors provides if (dark) Palette.darkColors else Palette.lightColors) {
        MaterialTheme(if (dark) Palette.dark else Palette.light, typography = GastosTypography, content = content)
    }
}
