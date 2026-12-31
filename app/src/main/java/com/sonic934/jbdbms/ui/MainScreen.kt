package com.sonic934.jbdbms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Power
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.sonic934.jbdbms.ota.OtaFormat
import com.sonic934.jbdbms.ui.control.CapacityScreen
import com.sonic934.jbdbms.ui.control.ControlScreen
import com.sonic934.jbdbms.ui.history.HistoryScreen
import com.sonic934.jbdbms.ui.monitor.MonitorHubScreen
import com.sonic934.jbdbms.ui.more.MoreScreen
import com.sonic934.jbdbms.ui.report.ReportScreen
import com.sonic934.jbdbms.ui.settings.SettingsScreen
import com.sonic934.jbdbms.ui.theme.LocalBmsPalette

private data class Tab(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

@Composable
fun MainScreen(viewModel: BmsViewModel) {
    val palette = LocalBmsPalette.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val tabs = listOf(
        Tab("history", "История", Icons.Outlined.History),
        Tab("control", "Управление", Icons.Outlined.Power),
        Tab("monitor", "Монитор", Icons.Outlined.Speed),
        Tab("params", "Параметры", Icons.Outlined.Tune),
        Tab("more", "Ещё", Icons.Outlined.MoreHoriz),
    )
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route ?: "monitor"

    LaunchedEffect(state.error) {
        val error = state.error ?: return@LaunchedEffect
        snackbar.showSnackbar(error)
        viewModel.clearError()
    }
    LaunchedEffect(state.notice) {
        val notice = state.notice ?: return@LaunchedEffect
        snackbar.showSnackbar(notice)
        viewModel.clearNotice()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = palette.background,
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().background(palette.navBar).padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                tabs.forEach { tab ->
                    val selected = current == tab.route || current.startsWith(tab.route)
                    val color = when {
                        selected && tab.route == "monitor" -> palette.amber
                        selected -> palette.navSelected
                        else -> palette.navIdle
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable {
                            nav.navigate(tab.route) {
                                popUpTo("monitor") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }.padding(horizontal = 6.dp),
                    ) {
                        Icon(tab.icon, contentDescription = tab.label, tint = color)
                        Text(tab.label, color = color, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Clip, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        },
    ) { padding ->
        NavHost(navController = nav, startDestination = "monitor", modifier = Modifier.padding(padding)) {
            composable("monitor") {
                MonitorHubScreen(
                    viewModel, state,
                    onOpenHistory = {
                        viewModel.setHistoryTab(2)
                        nav.navigate("history")
                    },
                    onOpenDivergence = {
                        viewModel.openDivergenceHistory()
                        nav.navigate("history")
                    },
                    onOpenConnect = { nav.navigate("more/connect") },
                )
            }
            composable("history") { HistoryScreen(viewModel, state) }
            composable("control") {
                ControlScreen(
                    viewModel, state,
                    onReport = { nav.navigate("control/report") },
                    onCapacity = { nav.navigate("control/capacity") },
                    onDiag = { nav.navigate("control/diag") },
                )
            }
            composable("control/report") { ReportScreen(viewModel, state) { nav.popBackStack() } }
            composable("control/capacity") { CapacityScreen(viewModel, state) { nav.popBackStack() } }
            composable("control/diag") { com.sonic934.jbdbms.ui.diagnostics.DiagnosticsScreen(viewModel, state) { nav.popBackStack() } }
            composable("params") { SettingsScreen(viewModel, state) }
            composable("more") { MoreScreen(viewModel, state) { nav.navigate("more/connect") } }
            composable("more/connect") { com.sonic934.jbdbms.ui.connect.ConnectScreen(viewModel, state) { nav.popBackStack() } }
        }
    }

    val release = state.availableRelease
    if (state.showUpdateDialog && release != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissUpdate,
            title = { Text("Доступно обновление ${release.tag}") },
            text = {
                Column {
                    Text(release.notes.ifBlank { "Новая версия приложения." })
                    Text("Размер: ${OtaFormat.sizeText(release.apk?.sizeBytes ?: 0)}")
                    if (state.otaBusy) LinearProgressIndicator(progress = { state.otaProgress })
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.downloadAndInstallUpdate() },
                    enabled = !state.otaBusy,
                ) { Text(if (state.otaBusy) "Скачивание…" else "Скачать и установить") }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissUpdate, enabled = !state.otaBusy) { Text("Позже") } },
        )
    }
}
