package com.ericksv.gastos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.ericksv.gastos.domain.Streak
import java.time.LocalDate

/** "5 días seguidos", o "1 día". */
fun Streak.label() = if (days == 1) "1 día" else "$days días seguidos"

/** Racha de días anotando: la inicial de cada uno de los últimos siete, y la forma de contar un día sin gastos. */
@Composable
fun StreakRow(streak: Streak, onNothing: () -> Unit) {
    val today = LocalDate.now()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
            Text(
                if (streak.days == 0) "Anota algo hoy para empezar una racha" else "Llevas ${streak.label()} anotando",
                style = MaterialTheme.typography.bodyLarge,
            )
            Row(Modifier.clearAndSetSemantics {}, Arrangement.spacedBy(4.dp)) {
                streak.week.forEachIndexed { i, counted ->
                    val pending = i == streak.week.lastIndex && !counted
                    Box(
                        Modifier.size(26.dp).then(
                            when {
                                counted -> Modifier.background(appColors.block)
                                pending -> Modifier.border(1.5.dp, appColors.yours)
                                else -> Modifier.background(appColors.panel)
                            },
                        ),
                        Alignment.Center,
                    ) {
                        BigAmount(
                            today.minusDays((streak.week.lastIndex - i).toLong()).initial(),
                            color = if (counted) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
        if (!streak.today) SecondaryButton(onNothing) { Text("Hoy no gasté") }
    }
}
