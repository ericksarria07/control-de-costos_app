package com.ericksv.gastos.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.navigation.NavBackStackEntry
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ericksv.gastos.R
import com.kyant.backdrop.backdrops.layerBackdrop
import kotlinx.coroutines.flow.MutableStateFlow
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

private const val MOVEMENT = "movimiento/{id}"
private const val EXCHANGE = "cambio/{id}"

@Composable
fun GastosRoot(vm: AppViewModel, openAdd: MutableStateFlow<Boolean>) {
    val state by vm.state.collectAsStateWithLifecycle()
    val copy by vm.copy.collectAsStateWithLifecycle()
    val ready by vm.storyReady.collectAsStateWithLifecycle()
    val story by vm.story.collectAsStateWithLifecycle()
    val party by vm.party.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(vm) {
        vm.undos.collect {
            if (snackbar.showSnackbar(it.text, actionLabel = "Deshacer", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) it.undo()
        }
    }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(vm) {
        vm.feel.collect {
            haptics.performHapticFeedback(if (it == Feel.WARNING) HapticFeedbackType.Reject else HapticFeedbackType.Confirm)
        }
    }

    val wantsAdd by openAdd.collectAsStateWithLifecycle()
    LaunchedEffect(wantsAdd) {
        if (wantsAdd) {
            nav.navigate("movimiento/0") { launchSingleTop = true }
            openAdd.value = false
        }
    }
    val lock = LocalLockControl.current
    val welcome by vm.showWelcome.collectAsStateWithLifecycle()
    val locked = lock?.locked?.collectAsStateWithLifecycle()?.value == true

    val tabs = listOf(
        Tab("inicio", "Inicio", ImageVector.vectorResource(R.drawable.ic_home)),
        Tab("resumen", "Resumen", ImageVector.vectorResource(R.drawable.ic_chart)),
        Tab("ahorro", "Ahorro", ImageVector.vectorResource(R.drawable.ic_savings)),
        Tab("fijos", "Fijos", ImageVector.vectorResource(R.drawable.ic_recurring)),
    )

    // Al salir de las pestañas, la barra conserva la última mientras desaparece.
    var lastTab by rememberSaveable { mutableIntStateOf(0) }
    val current = tabs.indexOfFirst { it.route == (route ?: "inicio") }
    LaunchedEffect(current) { if (current >= 0) lastTab = current }
    val selected = if (current >= 0) current else lastTab

    fun go(target: String) = nav.navigate(target) { launchSingleTop = true }
    /** Vuelve solo si esa pantalla sigue abierta, para que un doble toque no cierre dos. */
    fun close(screen: String) { if (nav.currentDestination?.route == screen) nav.popBackStack() }

    val background = MaterialTheme.colorScheme.background
    val backdrop = rememberLayerBackdrop {
        drawRect(background)
        drawContent()
    }
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val barSpace = bottomInset + BarHeight + BarMargin * 2
    val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)

    Surface(color = background) {
        Box(Modifier.fillMaxSize()) {
            // Solo el contenido entra en la capa que lee el vidrio; la barra va aparte, encima.
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                CompositionLocalProvider(LocalBarSpace provides barSpace) {
                    NavHost(
                        nav, "inicio",
                        enterTransition = { fadeIn(tween(QUICK)) },
                        // La pantalla de abajo se queda quieta mientras otra pasa por encima, y al volver ya está ahí.
                        exitTransition = { if (targetState.slides()) stay() else fadeOut(tween(QUICK)) },
                        popEnterTransition = { if (initialState.slides()) back() else fadeIn(tween(QUICK)) },
                        popExitTransition = { fadeOut(tween(QUICK)) },
                        modifier = Modifier.fillMaxSize().windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
                        ),
                    ) {
                        composable("inicio") {
                            HomeScreen(
                                state, vm::moveMonth, onOpen = { go("movimiento/$it") },
                                onOpenExchange = { go("cambio/$it") },
                                // Solo en el mes actual: al revisar otros meses no viene al caso.
                                storyMonth = ready?.month?.takeIf { state.month == it.plusMonths(1) },
                                onStory = vm::openStory, onDismissStory = vm::dismissStory,
                                copyDue = copy.due, onDeleteMovement = vm::deleteWithUndo, onDeleteExchange = vm::deleteWithUndo,
                                onSearch = { go("buscar") }, onSettings = { go("ajustes") }, onLimits = { go("limites") },
                                onNothing = vm::noteNothing, onDollars = vm::showDollars,
                            )
                        }
                        composable("resumen") { SummaryScreen(state, vm::moveMonth, vm::showMonth, onOpen = { go("movimiento/$it") }) }
                        composable("ahorro") { SavingsScreen(state, vm) }
                        composable("fijos") {
                            RecurringScreen(state, vm::saveRecurring, vm::deleteRecurring, vm::setRecurringActive)
                        }
                        composable("buscar", enterTransition = fromRight, popExitTransition = toRight) {
                            FullScreen {
                                SearchScreen(
                                    state, vm, onBack = { close("buscar") },
                                    onOpen = { go("movimiento/$it") }, onOpenExchange = { go("cambio/$it") },
                                )
                            }
                        }
                        composable("limites", enterTransition = fromRight, popExitTransition = toRight) {
                            FullScreen { BudgetsScreen(state, vm::moveMonth, vm::setBudget, onBack = { close("limites") }) }
                        }
                        composable("ajustes", enterTransition = fromRight, popExitTransition = toRight) {
                            FullScreen {
                                SettingsScreen(state, vm, onBack = { close("ajustes") }, onLimits = { go("limites") })
                            }
                        }
                        composable(MOVEMENT, listOf(navArgument("id") { type = NavType.LongType }), enterTransition = fromBelow, popExitTransition = toBelow) { entry ->
                            FullScreen {
                                val id = entry.arguments?.getLong("id") ?: 0
                                if (id == 0L) AddScreen(state, vm) { close(MOVEMENT) }
                                else MovementScreen(id, state, vm, onClose = { close(MOVEMENT) })
                            }
                        }
                        composable(EXCHANGE, listOf(navArgument("id") { type = NavType.LongType }), enterTransition = fromBelow, popExitTransition = toBelow) { entry ->
                            FullScreen {
                                ExchangeScreen(entry.arguments?.getLong("id") ?: 0, vm, onClose = { close(EXCHANGE) })
                            }
                        }
                    }
                }
            }
            AnimatedVisibility(
                current >= 0, Modifier.align(Alignment.BottomCenter),
                enter = fadeIn() + slideInVertically { it }, exit = fadeOut() + slideOutVertically { it },
            ) {
                GlassBar(
                    tabs, selected, backdrop, onAdd = { go("movimiento/0") },
                    modifier = Modifier.windowInsetsPadding(sides).padding(bottom = bottomInset + BarMargin),
                    onSelect = { tab ->
                        nav.navigate(tab.route) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
            // Mientras se cierra hay que seguir dibujando la última.
            var lastStory by remember { mutableStateOf(story) }
            LaunchedEffect(story) { if (story != null) lastStory = story }
            AnimatedVisibility(story != null, enter = slideInVertically(tween(SLIDE)) { it }, exit = slideOutVertically(tween(SLIDE - 60)) { it }) {
                (story ?: lastStory)?.let { StoryScreen(it, state.names, state.icons, vm::closeStory) }
            }
            if (welcome) WelcomeScreen(vm)
            SnackbarHost(
                snackbar,
                Modifier.align(Alignment.BottomCenter).windowInsetsPadding(sides).imePadding()
                    .padding(bottom = if (current >= 0) barSpace - BarMargin else bottomInset),
            )
            var lastParty by remember { mutableIntStateOf(0) }
            LaunchedEffect(party) { party?.let { lastParty = it } }
            AnimatedVisibility(party != null, enter = slideInVertically(tween(SLIDE)) { it }, exit = slideOutVertically(tween(SLIDE - 60)) { it }) {
                StreakParty(party ?: lastParty, vm::closeParty)
            }
            if (locked) LockScreen { lock.unlock() }
        }
    }
}

/** Pantallas sin barra de pestañas: tapan por completo la de abajo y solo respetan los botones del teléfono. */
@Composable
private fun FullScreen(content: @Composable () -> Unit) =
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).navigationBarsPadding()) { content() }

private const val QUICK = 160
private const val SLIDE = 320

private typealias Enter = AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition
private typealias Exit = AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition

/** Anotar y editar suben desde abajo, como una hoja, y bajan al cerrarse. */
private val fromBelow: Enter = { slideInVertically(tween(SLIDE)) { it } }
private val toBelow: Exit = { slideOutVertically(tween(SLIDE - 60)) { it } }

/** Buscar, Ajustes y Límites entran desde la derecha y salen por ahí. */
private val fromRight: Enter = { slideInHorizontally(tween(SLIDE)) { it } }
private val toRight: Exit = { slideOutHorizontally(tween(SLIDE - 60)) { it } }

private fun stay() = fadeOut(tween(SLIDE), targetAlpha = 0.999f)
private fun back() = fadeIn(tween(SLIDE), initialAlpha = 0.999f)

/** Pantallas que entran deslizándose sobre la anterior. */
private fun NavBackStackEntry.slides() = destination.route in setOf("buscar", "limites", "ajustes", MOVEMENT, EXCHANGE)
