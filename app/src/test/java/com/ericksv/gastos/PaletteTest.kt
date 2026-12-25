package com.ericksv.gastos

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.ericksv.gastos.ui.Palette
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteTest {
    private fun contrast(a: Color, b: Color): Float {
        val (high, low) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (high + 0.05f) / (low + 0.05f)
    }

    @Test fun `los textos se leen bien en claro y oscuro`() {
        for ((scheme, colors) in listOf(Palette.light to Palette.lightColors, Palette.dark to Palette.darkColors)) {
            val texts = listOf(scheme.onSurface, scheme.onSurfaceVariant, scheme.error, colors.yours)
            val backgrounds = listOf(scheme.background, scheme.surfaceContainerHigh, colors.panel)
            for (text in texts) for (background in backgrounds) {
                assertTrue("$text sobre $background", contrast(text, background) >= 4.5f)
            }
            assertTrue(contrast(scheme.onPrimary, scheme.primary) >= 4.5f)
            assertTrue(contrast(scheme.onSecondaryContainer, scheme.secondaryContainer) >= 4.5f)
            assertTrue(contrast(Color.White, colors.block) >= 4.5f)
            assertTrue(contrast(colors.spent, colors.yours) >= 3f)
        }
    }

    @Test fun `los selectores y la barra se leen bien`() {
        for ((scheme, colors) in listOf(Palette.light to Palette.lightColors, Palette.dark to Palette.darkColors)) {
            for (behind in listOf(scheme.background, scheme.surfaceContainerHigh)) {
                assertTrue("elegida sobre $behind", contrast(colors.onCapsule, colors.capsule.compositeOver(behind)) >= 4.5f)
                assertTrue("borde sobre $behind", contrast(scheme.outline, behind) >= 3f)
            }
            assertTrue(contrast(Color.White, colors.block) >= 4.5f)
        }
    }

    @Test fun `los campos y ventanas se leen bien`() {
        for ((scheme, colors) in listOf(Palette.light to Palette.lightColors, Palette.dark to Palette.darkColors)) {
            // Texto, nombre del campo y ayuda sobre el relleno del campo.
            for (text in listOf(scheme.onSurface, scheme.onSurfaceVariant, scheme.error)) {
                assertTrue("$text sobre el campo", contrast(text, colors.panel) >= 4.5f)
            }
            // El borde del campo al escribir o con error se distingue del relleno.
            assertTrue(contrast(colors.yours, colors.panel) >= 3f)
            assertTrue(contrast(scheme.error, colors.panel) >= 3f)
            // Botón de borrar en las ventanas.
            assertTrue(contrast(scheme.onError, scheme.error) >= 4.5f)
        }
    }
}
