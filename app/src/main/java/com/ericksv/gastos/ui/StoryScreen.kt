package com.ericksv.gastos.ui

import android.animation.ValueAnimator
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.ericksv.gastos.R
import com.ericksv.gastos.domain.Liquid
import com.ericksv.gastos.domain.Money
import com.ericksv.gastos.domain.MonthStory
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class Page(val background: Color) {
    INTRO(Color.Black), SPENT(Blue), STAR(Night), DAY(Color.Black), LEFT(Night), SAVED(Blue), END(Color.Black)
}

// Las historias se ven igual en claro y en oscuro: siempre texto blanco sobre estos fondos.
private val Blue = Color(0xFF1447E6)
private val Night = Color(0xFF0A1D57)
private val Faint = Color.White.copy(alpha = 0.78f)

private const val PAGE_MS = 6500

/**
 * El mes contado a pantalla completa. Tocar a la derecha avanza, a la izquierda regresa, mantener apretado pausa y
 * deslizar hacia abajo cierra. Con lector de pantalla o sin animaciones no avanza solo.
 */
@Composable
fun StoryScreen(story: MonthStory, names: Map<Long, String>, icons: Map<Long, String>, onClose: () -> Unit) {
    val context = LocalContext.current
    val animated = remember { ValueAnimator.areAnimatorsEnabled() }
    val alone = remember {
        animated && context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled != true
    }
    val pages = remember(story) {
        Page.entries.filter {
            when (it) {
                Page.LEFT -> story.income > 0
                Page.SAVED -> story.saved > 0
                else -> true
            }
        }
    }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var held by remember { mutableStateOf(false) }
    val time = remember(index) { Animatable(0f) }
    fun move(step: Int) { index = (index + step).coerceIn(0, pages.lastIndex) }

    LaunchedEffect(index, held) {
        if (!alone || index == pages.lastIndex) time.snapTo(1f)
        else if (!held) {
            time.animateTo(1f, tween(((1f - time.value) * PAGE_MS).toInt(), easing = LinearEasing))
            move(1)
        }
    }
    BackHandler(onBack = onClose)
    LightStatusBarText()

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction("Siguiente") { move(1); true },
                    CustomAccessibilityAction("Anterior") { move(-1); true },
                )
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { held = true; tryAwaitRelease(); held = false },
                    // Se define para que soltar después de pausar no cuente como un toque.
                    onLongPress = {},
                    onTap = { move(if (it.x < size.width / 3) -1 else 1) },
                )
            }
            .pointerInput(Unit) {
                var pulled = 0f
                detectVerticalDragGestures(
                    onDragStart = { pulled = 0f }, onDragEnd = { if (pulled > 90.dp.toPx()) onClose() },
                ) { _, amount -> pulled += amount }
            },
    ) {
        AnimatedContent(
            index, label = "historia",
            transitionSpec = {
                val side = if (targetState > initialState) 1 else -1
                slideInHorizontally(tween(320)) { it * side } togetherWith slideOutHorizontally(tween(320)) { -it * side / 3 }
            },
        ) { i ->
            val page = pages[i]
            val enter = remember { Animatable(if (animated) 0f else 1f) }
            LaunchedEffect(Unit) { enter.animateTo(1f, tween(1100, delayMillis = 180, easing = FastOutSlowInEasing)) }
            Box(Modifier.fillMaxSize().background(page.background)) {
                val shown = { enter.value }
                when (page) {
                    Page.INTRO -> Intro(story, shown)
                    Page.SPENT -> Spent(story, shown)
                    Page.STAR -> Star(story, names[story.starCategory].orEmpty(), icons[story.starCategory] ?: "otros", shown)
                    Page.DAY -> DearestDay(story, shown)
                    Page.LEFT -> if (story.left >= 0) Left(story, animated) else Over(story, shown)
                    Page.SAVED -> Saved(story, shown)
                    Page.END -> End(story, names[story.starCategory].orEmpty(), icons[story.starCategory] ?: "otros", onClose)
                }
            }
        }
        Header(pages.size, index, { time.value }, onClose)
    }
}

/** Barras de avance y botón de cerrar. */
@Composable
private fun BoxScope.Header(count: Int, index: Int, progress: () -> Float, onClose: () -> Unit) {
    Column(Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Canvas(Modifier.fillMaxWidth().height(3.dp)) {
            val gap = 5.dp.toPx()
            val width = (size.width - gap * (count - 1)) / count
            val round = CornerRadius(size.height / 2)
            for (i in 0 until count) {
                val start = Offset(i * (width + gap), 0f)
                drawRoundRect(Color.White.copy(alpha = 0.35f), start, Size(width, size.height), round)
                val done = when { i < index -> 1f; i == index -> progress(); else -> 0f }
                if (done > 0f) drawRoundRect(Color.White, start, Size(width * done, size.height), round)
            }
        }
        IconButton(onClose, Modifier.align(Alignment.End).padding(top = 4.dp)) { Icon(Icons.Default.Close, "Cerrar historias", tint = Color.White) }
    }
}

/** Texto arriba y, debajo, el espacio que sobra para la imagen de cada historia. */
@Composable
private fun Told(label: String, big: String, detail: String?, enter: () -> Float, picture: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(start = 28.dp, end = 28.dp, top = 76.dp, bottom = 28.dp)) {
        Column(Modifier.graphicsLayer { alpha = (enter() * 2).coerceAtMost(1f); translationY = (1f - enter()) * 40.dp.toPx() }) {
            Text(label, style = MaterialTheme.typography.titleLarge, color = Color.White)
            BigAmount(big, Modifier.fillMaxWidth(), Color.White, MaterialTheme.typography.displayLarge)
            if (detail != null) {
                Text(detail, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium, color = Faint)
            }
        }
        picture()
    }
}

@Composable
private fun Intro(story: MonthStory, enter: () -> Float) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(28.dp), verticalArrangement = Arrangement.Bottom) {
        Text("Tu mes de", style = MaterialTheme.typography.headlineSmall, color = Faint)
        BigAmount(
            story.month.monthName(), Modifier.fillMaxWidth().graphicsLayer { translationY = (1f - enter()) * 220.dp.toPx(); alpha = enter() },
            Color.White, MaterialTheme.typography.displayLarge.copy(fontSize = 110.sp, lineHeight = 116.sp),
        )
        Text(
            "${count(story.entries, "movimiento", "movimientos")} en ${count(story.daysNoted, "día", "días")}",
            Modifier.padding(top = 4.dp, bottom = 24.dp), style = MaterialTheme.typography.titleMedium, color = Faint,
        )
    }
}

@Composable
private fun Spent(story: MonthStory, enter: () -> Float) {
    val earlier = story.month.minusMonths(1).monthName()
    val gap = story.spent - story.before
    val detail = when {
        story.before == 0L -> null
        gap < 0 -> "${Money.format(-gap)} menos que en $earlier"
        gap > 0 -> "${Money.format(gap)} más que en $earlier"
        else -> "Igual que en $earlier"
    }
    Told("Gastaste", Money.format(story.spent), detail, enter) {
        // Un día, una barra. Suben de izquierda a derecha.
        Canvas(Modifier.fillMaxWidth().weight(1f).padding(top = 48.dp)) {
            val top = story.byDay.max().coerceAtLeast(1)
            val slot = size.width / story.byDay.size
            story.byDay.forEachIndexed { i, cents ->
                val turn = ((enter() * 1.8f) - 0.8f * i / story.byDay.size).coerceIn(0f, 1f)
                val height = (size.height * cents / top * turn).coerceAtLeast(3.dp.toPx())
                val strong = i + 1 == story.dearestDay.dayOfMonth
                drawRoundRect(
                    Color.White.copy(alpha = if (strong) 1f else 0.45f), Offset(slot * i + slot * 0.14f, size.height - height),
                    Size(slot * 0.72f, height), CornerRadius(slot * 0.3f),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.SpaceBetween) {
            for (day in listOf(1, story.byDay.size)) Text("$day", style = MaterialTheme.typography.labelMedium, color = Faint)
        }
    }
}

@Composable
private fun Star(story: MonthStory, name: String, icon: String, enter: () -> Float) {
    Told("En lo que más gastaste", name, "${Money.format(story.starCents)}, el ${story.starPercent} % de tu gasto", enter) {
        Box(Modifier.fillMaxWidth().weight(1f), Alignment.Center) {
            Canvas(Modifier.size(260.dp)) {
                val line = Stroke(18.dp.toPx(), cap = StrokeCap.Round)
                val inset = line.width / 2
                val area = Size(size.width - line.width, size.height - line.width)
                drawArc(Color.White.copy(alpha = 0.14f), 0f, 360f, false, Offset(inset, inset), area, style = line)
                drawArc(Color(0xFF4D82FF), -90f, 3.6f * story.starPercent * enter(), false, Offset(inset, inset), area, style = line)
            }
            CategoryIcon(
                icon, Modifier.graphicsLayer { val s = 0.5f + enter() * 0.5f; scaleX = s; scaleY = s; alpha = enter() },
                size = 168.dp, background = Color.White, tint = Blue,
            )
        }
    }
}

@Composable
private fun DearestDay(story: MonthStory, enter: () -> Float) {
    val measurer = rememberTextMeasurer()
    val letters = MaterialTheme.typography.labelLarge
    Told("Tu día más caro", story.dearestDay.weekLabel(), "Gastaste ${Money.format(story.dearestCents)}", enter) {
        Box(Modifier.fillMaxWidth().weight(1f), Alignment.Center) {
            // Calendario del mes, de lunes a domingo; cada círculo, más lleno cuanto más se gastó.
            Canvas(Modifier.fillMaxSize().padding(vertical = 24.dp)) {
                val before = story.month.atDay(1).dayOfWeek.value - 1
                val weeks = (before + story.byDay.size + 6) / 7
                // Una fila más para las iniciales de los días.
                val slot = minOf(size.width / 7, size.height / (weeks + 1))
                val left = (size.width - slot * 7) / 2
                val up = (size.height - slot * (weeks + 1)) / 2 + slot
                val top = story.byDay.max().coerceAtLeast(1)
                "LMMJVSD".forEachIndexed { i, letter ->
                    val text = measurer.measure(letter.toString(), letters)
                    drawText(text, Faint, Offset(left + slot * (i + 0.5f) - text.size.width / 2f, up - slot * 0.5f - text.size.height / 2f))
                }
                story.byDay.forEachIndexed { i, cents ->
                    val place = before + i
                    val center = Offset(left + slot * (place % 7 + 0.5f), up + slot * (place / 7 + 0.5f))
                    val turn = ((enter() * 1.6f) - 0.6f * i / story.byDay.size).coerceIn(0f, 1f)
                    val dearest = i + 1 == story.dearestDay.dayOfMonth
                    val color = when {
                        dearest -> Color.White
                        cents > 0 -> Color(0xFF4D82FF).copy(alpha = 0.35f + 0.65f * cents / top)
                        else -> Color.White.copy(alpha = 0.12f)
                    }
                    drawCircle(color, slot * (if (dearest) 0.46f else 0.36f) * turn, center)
                }
            }
        }
    }
}

@Composable
private fun BoxScope.Left(story: MonthStory, animated: Boolean) {
    val water = remember { Water(0f) }
    LaunchedEffect(Unit) { water.change { fillTo(Liquid.levelFor(story.income, story.spent)); if (!animated) settle() } }
    if (animated) {
        LaunchedEffect(water.moving) { if (water.moving) water.run() }
        LeanEffect(water::lean)
    }
    val front = remember { Path() }
    val back = remember { Path() }
    Box(
        Modifier.matchParentSize().drawBehind {
            water.frame
            drawPath(water.shape(back, size, mirrored = true, lift = 14.dp.toPx()), Color(0xFF2F57C4))
            drawPath(water.shape(front, size), Blue)
        },
    )
    Told("Te quedaron", Money.format(story.left), "El ${story.leftPercent ?: 0} % de lo que ingresaste", { 1f }) {}
}

/** Se gastó más de lo que entró: las dos cantidades frente a frente, con el exceso en rojo. */
@Composable
private fun Over(story: MonthStory, enter: () -> Float) {
    Told("Gastaste de más", Money.format(-story.left), null, enter) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically)) {
            Amount("Ingresaste", story.income, story.income, story.spent, enter)
            Amount("Gastaste", story.spent, story.income, story.spent, enter)
        }
    }
}

/** Barra de [cents] en la escala de [full]; lo que pasa de [limit] va en rojo. */
@Composable
private fun Amount(label: String, cents: Long, limit: Long, full: Long, enter: () -> Float) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(Money.format(cents), style = MaterialTheme.typography.titleMedium, color = Color.White)
        }
        Canvas(Modifier.fillMaxWidth().height(44.dp)) {
            val round = CornerRadius(12.dp.toPx())
            val width = size.width * cents / full * enter()
            // Un exceso pequeño también tiene que verse.
            val extra = if (cents > limit) maxOf(size.width * (cents - limit) / full, 14.dp.toPx()) * enter() else 0f
            val gap = if (extra > 0f) 4.dp.toPx() else 0f
            drawRoundRect(Color.White, size = Size((width - extra - gap).coerceAtLeast(0f), size.height), cornerRadius = round)
            if (extra > 0f) drawRoundRect(Color(0xFFFF6B72), Offset(width - extra, 0f), Size(extra, size.height), CornerRadius(minOf(round.x, extra / 2)))
        }
    }
}

@Composable
private fun Saved(story: MonthStory, enter: () -> Float) {
    Told("Guardaste", Money.format(story.saved), "Tu ahorro creció en ${story.month.monthName()}", enter) {
        Box(Modifier.fillMaxWidth().weight(1f), Alignment.Center) {
            Icon(
                painterResource(R.drawable.ic_savings), null, tint = Color.White,
                modifier = Modifier.size(210.dp).graphicsLayer { rotationY = (1f - enter()) * 540f; alpha = enter(); cameraDistance = 14f * density },
            )
        }
    }
}

@Composable
private fun End(story: MonthStory, star: String, icon: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    // Los montos solo salen en la imagen si la persona lo decide, cada vez.
    var amounts by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(start = 28.dp, end = 28.dp, top = 76.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            // Lo que se ve es exactamente lo que se comparte.
            Modifier.fillMaxWidth().drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            }.background(Color.Black),
        ) { ShareCard(story, star, icon, amounts) }
        Row(
            Modifier.fillMaxWidth().toggleable(amounts, role = Role.Switch, onValueChange = { amounts = it }).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Incluir montos", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(
                    if (amounts) "La imagen muestra cuánto dinero gastaste" else "La imagen no muestra ninguna cantidad",
                    style = MaterialTheme.typography.bodySmall, color = Faint,
                )
            }
            Switch(
                amounts, null,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = Blue, checkedThumbColor = Color.White, uncheckedTrackColor = Color.Black,
                    uncheckedThumbColor = Color.White, uncheckedBorderColor = Color.White,
                ),
            )
        }
        Button(
            { scope.launch { shareStory(context, layer.toImageBitmap(), story.month) } }, Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
        ) {
            Icon(Icons.Default.Share, null, Modifier.padding(end = 8.dp).size(20.dp))
            Text("Compartir imagen", Modifier.padding(vertical = 6.dp))
        }
        Button(
            onClose, Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.White),
        ) { Text("Terminar") }
    }
}

@Composable
private fun ShareCard(story: MonthStory, star: String, icon: String, amounts: Boolean) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Blue).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column {
            Text("Mi", style = MaterialTheme.typography.titleLarge, color = Color.White)
            BigAmount(story.month.monthName(), Modifier.fillMaxWidth(), Color.White, MaterialTheme.typography.displayLarge)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            CategoryIcon(icon, size = 52.dp, background = Color.White, tint = Blue)
            Fact("En lo que más gasté", star + if (amounts) ", ${Money.format(story.starCents)}" else ", ${story.starPercent} %")
        }
        if (amounts) Fact("Gasté", Money.format(story.spent))
        story.changePercent?.let {
            val earlier = story.month.minusMonths(1).monthName()
            Fact("Frente a $earlier", if (it == 0) "Casi igual" else "${abs(it)} % ${if (it < 0) "menos" else "más"} de gasto")
        }
        story.leftPercent?.let { Fact("Me quedó", if (amounts) Money.format(story.left) else "$it % de lo que ingresé") }
        Fact("Anoté", "${story.daysNoted} de ${story.byDay.size} días")
        Spacer(Modifier.height(2.dp))
        Text("Mis gastos", style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

@Composable
private fun Fact(label: String, value: String) = Column {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White)
    Text(value, style = MaterialTheme.typography.titleLarge, color = Color.White)
}

/** Hora y batería en blanco mientras duran las historias, también con el teléfono en modo claro. */
@Composable
internal fun LightStatusBarText() {
    val activity = LocalActivity.current ?: return
    DisposableEffect(activity) {
        val bars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        val before = bars.isAppearanceLightStatusBars to bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        onDispose {
            bars.isAppearanceLightStatusBars = before.first
            bars.isAppearanceLightNavigationBars = before.second
        }
    }
}
