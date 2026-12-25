package com.ericksv.gastos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Opción de un selector. [spoken] es lo que leen los lectores de pantalla cuando el nombre es una abreviatura. */
data class Option(val label: String, val spoken: String? = null)

/** Selector de una sola opción: casillas iguales, con la elegida rellena. */
@Composable
fun Choice(options: List<Option>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val line = MaterialTheme.colorScheme.outline
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(Corner).border(1.dp, line, Corner).selectableGroup()) {
        options.forEachIndexed { index, option ->
            if (index > 0) VerticalDivider(color = line)
            val chosen = index == selected
            Box(
                Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)
                    .then(if (chosen) Modifier.background(appColors.capsule) else Modifier)
                    .semantics { option.spoken?.let { contentDescription = it } }
                    .selectable(chosen, role = Role.RadioButton) {
                        if (!chosen) {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onSelect(index)
                        }
                    }
                    .padding(horizontal = 6.dp),
                Alignment.Center,
            ) {
                BigAmount(
                    option.label, color = if (chosen) appColors.onCapsule else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
