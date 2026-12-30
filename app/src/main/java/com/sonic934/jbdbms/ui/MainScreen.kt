package com.sonic934.jbdbms.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.sonic934.jbdbms.ota.OtaFormat
import com.sonic934.jbdbms.ui.charts.ChartsScreen
import com.sonic934.jbdbms.ui.dashboard.DashboardScreen
import com.sonic934.jbdbms.ui.more.MoreScreen
import com.sonic934.jbdbms.ui.settings.SettingsScreen
import com.sonic934.jbdbms.ui.trip.TripScreen

private data class Tab(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

@Composable
fun MainScreen(viewModel: BmsViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val tabs = listOf(
        Tab("monitor", "Монитор", Icons.Outlined.Speed),
        Tab("charts", "Графики", Icons.Outlined.ShowChart),
        Tab("trip", "Поездка", Icons.Outlined.Route),
        Tab("settings", "Настройки", Icons.Outlined.Settings),
        Tab("more", "Ещё", Icons.Outlined.MoreHoriz),
    )
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route ?: "monitor"

    LaunchedEffect(state.error) {
        val error = state.error ?: return@LaunchedEffect
        snackbar.showSnackbar(error)
        viewModel.clearError()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = current == tab.route || (tab.route == "more" && current.startsWith("more")),
                        onClick = {
                            nav.navigate(tab.route) {
                                popUpTo("monitor") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Clip) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(navController = nav, startDestination = "monitor", modifier = Modifier.padding(padding)) {
            composable("monitor") { DashboardScreen(viewModel, state) }
            composable("charts") { ChartsScreen(viewModel, state) }
            composable("trip") { TripScreen(viewModel, state) }
            composable("settings") { SettingsScreen(viewModel, state) }
            composable("more") { MoreScreen(viewModel, state, nav) }
            composable("more/connect") { com.sonic934.jbdbms.ui.connect.ConnectScreen(viewModel, state) }
            composable("more/diag") { com.sonic934.jbdbms.ui.diagnostics.DiagnosticsScreen(viewModel, state) }
            composable("more/about") { com.sonic934.jbdbms.ui.more.AboutScreen(viewModel, state) }
        }
    }

    val release = state.availableRelease
    if (state.showUpdateDialog && release != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissUpdate,
            title = { Text("Доступно обновление ${release.tag}") },
            text = {
                androidx.compose.foundation.layout.Column {
                    Text(release.notes.ifBlank { "Новая версия приложения." })
                    Text("Размер: ${OtaFormat.sizeText(release.apk?.sizeBytes ?: 0)}")
                    if (state.otaBusy) LinearProgressIndicator(progress = { state.otaProgress })
                }
            },
            confirmButton = { TextButton(onClick = viewModel::downloadAndInstallUpdate) { Text("Скачать и установить") } },
            dismissButton = { TextButton(onClick = viewModel::dismissUpdate) { Text("Позже") } },
        )
    }
}
