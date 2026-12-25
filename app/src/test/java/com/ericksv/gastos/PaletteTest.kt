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

    @Test fun `la barra de vidrio se lee con cualquier contenido detras`() {
        for ((scheme, colors) in listOf(Palette.light to Palette.lightColors, Palette.dark to Palette.darkColors)) {
            val behind = listOf(Color.Black, Color.White, scheme.error, colors.yours, colors.soft, colors.spent, colors.block)
            for (content in behind) {
                val glass = colors.glass.compositeOver(content)
                assertTrue("iconos sobre $content", contrast(scheme.onSurface, glass) >= 4.5f)
                assertTrue("activa sobre $content", contrast(colors.onCapsule, colors.capsule.compositeOver(glass)) >= 4.5f)
            }
        }
    }

    @Test fun `los selectores se leen en pantallas y ventanas`() {
        for ((scheme, colors) in listOf(Palette.light to Palette.lightColors, Palette.dark to Palette.darkColors)) {
            for (behind in listOf(scheme.background, scheme.surfaceContainerHigh)) {
                val track = colors.glass.compositeOver(behind)
                assertTrue("nombres sobre $behind", contrast(scheme.onSurface, track) >= 4.5f)
                assertTrue("elegida sobre $behind", contrast(colors.onCapsule, colors.capsule.compositeOver(track)) >= 4.5f)
                assertTrue("categoría sobre $behind", contrast(colors.onCapsule, colors.capsule.compositeOver(behind)) >= 4.5f)
            }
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

    @Test fun `el saldo se lee dentro y fuera del agua`() {
        for ((scheme, colors) in listOf(Palette.light to Palette.lightColors, Palette.dark to Palette.darkColors)) {
            assertTrue(contrast(Color.White, colors.block) >= 4.5f)
            // Fuera del agua, el texto cae sobre el fondo o sobre la ola de atrás.
            val back = colors.soft.copy(alpha = 0.55f).compositeOver(colors.panel)
            for (behind in listOf(colors.panel, back)) assertTrue(contrast(scheme.onSurface, behind) >= 4.5f)
            assertTrue(contrast(scheme.error, colors.panel) >= 4.5f)
        }
    }
}
