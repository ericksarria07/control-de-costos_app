package com.ericksv.gastos.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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

private data class Tab(val route: String, val label: String, val icon: ImageVector)

@Composable
fun GastosRoot(vm: AppViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }

    val tabs = listOf(
        Tab("inicio", "Inicio", Icons.Default.Home),
        Tab("resumen", "Resumen", ImageVector.vectorResource(R.drawable.ic_chart)),
        Tab("ahorro", "Ahorro", ImageVector.vectorResource(R.drawable.ic_savings)),
        Tab("presupuestos", "Límites", ImageVector.vectorResource(R.drawable.ic_budget)),
        Tab("fijos", "Fijos", Icons.Default.Refresh),
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (route == "inicio") {
                ExtendedFloatingActionButton(
                    onClick = { nav.navigate("movimiento/0") { launchSingleTop = true } },
                    icon = { Icon(Icons.Default.Add, "Anotar") },
                    text = { Text("Anotar") },
                )
            }
        },
        bottomBar = {
            if (tabs.any { it.route == route }) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, null) },
                            label = { Text(tab.label, maxLines = 1) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, "inicio", Modifier.padding(padding).consumeWindowInsets(padding)) {
            composable("inicio") {
                HomeScreen(
                    state, vm::moveMonth,
                    onOpen = { nav.navigate("movimiento/$it") { launchSingleTop = true } },
                    onSettings = { nav.navigate("ajustes") { launchSingleTop = true } },
                )
            }
            composable("resumen") { SummaryScreen(state, vm::moveMonth) }
            composable("ahorro") { SavingsScreen(state, vm) }
            composable("presupuestos") { BudgetsScreen(state, vm::moveMonth, vm::setBudget) }
            composable("fijos") {
                RecurringScreen(state, vm::saveRecurring, vm::deleteRecurring, vm::setRecurringActive)
            }
            composable("ajustes") { SettingsScreen(state, vm, onBack = { nav.popBackStack("inicio", false) }) }
            composable("movimiento/{id}", listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                MovementScreen(
                    entry.arguments?.getLong("id") ?: 0, state, vm,
                    onClose = { nav.popBackStack("inicio", false) },
                )
            }
        }
    }
}
