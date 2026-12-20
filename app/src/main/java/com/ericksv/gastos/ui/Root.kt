package com.ericksv.gastos.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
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
        Tab("inicio", "Inicio", ImageVector.vectorResource(R.drawable.ic_home)),
        Tab("resumen", "Resumen", ImageVector.vectorResource(R.drawable.ic_chart)),
        Tab("ahorro", "Ahorro", ImageVector.vectorResource(R.drawable.ic_savings)),
        Tab("presupuestos", "Límites", ImageVector.vectorResource(R.drawable.ic_budget)),
        Tab("fijos", "Fijos", ImageVector.vectorResource(R.drawable.ic_recurring)),
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (route == "inicio") {
                ExtendedFloatingActionButton(
                    onClick = { nav.navigate("movimiento/0") { launchSingleTop = true } },
                    icon = { Icon(Icons.Default.Add, "Anotar") },
                    text = { Text("Anotar") },
                    containerColor = appColors.block, contentColor = Color.White,
                    shape = MaterialTheme.shapes.large,
                    elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                )
            }
        },
        bottomBar = {
            if (tabs.any { it.route == route }) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.background, tonalElevation = 0.dp) {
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
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = appColors.yours, selectedTextColor = appColors.yours,
                                indicatorColor = Color.Transparent,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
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
