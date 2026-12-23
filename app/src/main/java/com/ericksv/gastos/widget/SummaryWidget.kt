package com.ericksv.gastos.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.ericksv.gastos.GastosApp
import com.ericksv.gastos.MainActivity
import com.ericksv.gastos.domain.Money
import com.ericksv.gastos.domain.Streak
import com.ericksv.gastos.ui.UiState
import com.ericksv.gastos.ui.label
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

/** Widget con lo que queda del mes y un botón para anotar. Con el bloqueo activado no muestra montos. */
class SummaryWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as GastosApp
        val month = YearMonth.now()
        val first = app.repository.movements(month).first()
        val firstNoted = app.repository.notedDays.first()
        provideContent {
            // Se leen en vivo: mientras el widget está abierto, Android solo lo vuelve a dibujar, no lo vuelve a crear.
            val movements by app.repository.movements(month).collectAsState(first)
            val preferences by app.settings.state.collectAsState()
            val noted by app.repository.notedDays.collectAsState(firstNoted)
            Content(context, UiState(month, movements, streak = Streak.of(noted, LocalDate.now())), preferences.lock)
        }
    }

    @androidx.compose.runtime.Composable
    private fun Content(context: Context, state: UiState, hidden: Boolean) {
        val ink = ColorProvider(Color.Black, Color.White)
        val soft = ColorProvider(Color(0xFF55617A), Color(0xFF98A4BC))
        val blue = ColorProvider(Color(0xFF1447E6), Color(0xFF4D82FF))
        val short = state.balance < 0
        val amount = ColorProvider(if (short) Color(0xFFC4232F) else Color.Black, if (short) Color(0xFFFF8A8F) else Color.White)
        val open = actionStartActivity(Intent(context, MainActivity::class.java))
        Column(
            GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(ColorProvider(Color.White, Color.Black))
                .padding(16.dp).clickable(open),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            if (hidden) {
                Text("Mis gastos", style = TextStyle(color = ink, fontSize = 20.sp, fontWeight = FontWeight.Bold))
                Text("Toca para ver tus números", style = TextStyle(color = soft, fontSize = 13.sp))
            } else {
                Text(if (short) "Te faltan" else "Te quedan", style = TextStyle(color = soft, fontSize = 13.sp))
                Text(Money.format(abs(state.balance)), style = TextStyle(color = amount, fontSize = 26.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                Text("Gastaste ${Money.format(state.spent)}", style = TextStyle(color = soft, fontSize = 13.sp), maxLines = 1)
            }
            // No muestra dinero, así que también sale con el bloqueo activado.
            if (state.streak.days > 0) {
                Text(if (state.streak.days == 1) "1 día de racha" else state.streak.label(), style = TextStyle(color = blue, fontSize = 13.sp, fontWeight = FontWeight.Bold), maxLines = 1)
            }
            Spacer(GlanceModifier.height(10.dp))
            Row(GlanceModifier.fillMaxWidth()) {
                Box(
                    GlanceModifier.fillMaxWidth().cornerRadius(20.dp).background(ColorProvider(Color(0xFF1447E6), Color(0xFF1447E6)))
                        .padding(vertical = 10.dp).clickable(actionStartActivity(MainActivity.openAdd(context)))
                        .semantics { contentDescription = "Anotar" },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("+  Anotar", style = TextStyle(color = ColorProvider(Color.White, Color.White), fontSize = 15.sp, fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

class SummaryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SummaryWidget()
}
