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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ericksv.gastos.domain.Streak

/** "5 días seguidos", o "1 día". */
fun Streak.label() = if (days == 1) "1 día" else "$days días seguidos"

/** Racha de días anotando: los últimos siete como puntos, y la forma de contar un día en que no se gastó. */
@Composable
fun StreakRow(streak: Streak, onNothing: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
            Text(
                if (streak.days == 0) "Empieza tu racha hoy" else "Llevas ${streak.label()}",
                style = MaterialTheme.typography.titleMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                streak.week.forEachIndexed { i, counted ->
                    val pending = i == streak.week.lastIndex && !counted
                    Box(
                        Modifier.size(12.dp).then(
                            when {
                                counted -> Modifier.background(appColors.yours, CircleShape)
                                pending -> Modifier.border(2.dp, appColors.yours, CircleShape)
                                else -> Modifier.background(appColors.muted, CircleShape)
                            },
                        ),
                    )
                }
            }
        }
        if (!streak.today) SecondaryButton(onNothing) { Text("Hoy no gasté") }
    }
}
