package com.sonic934.jbdbms.ui.trip

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonic934.jbdbms.ui.BmsUiState
import com.sonic934.jbdbms.ui.BmsViewModel

@Composable
fun TripScreen(viewModel: BmsViewModel, state: BmsUiState) {
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshPermissions()
    }
    val trip = state.trip
    val range = trip.remainingRangeKm(state.remainingWh)
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Поездка", style = MaterialTheme.typography.headlineMedium)
        Text(if (state.demoMode) "Демо: скорость имитируется без GPS." else "GPS используется только для скорости и пробега.")
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (state.demoMode || state.gpsStatus.hasFix) "%.1f км/ч".format(state.speedKmh) else "— км/ч",
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (!state.demoMode) Text(state.gpsStatus.messageRu.ifBlank { "Поиск GPS…" })
                Text("Пробег %.2f км".format(trip.distanceKm), fontSize = 22.sp)
                Text("Средняя %.1f км/ч   макс %.1f км/ч".format(trip.avgSpeedKmh, trip.maxSpeedKmh))
                Text("Расход %.1f Вт·ч/км".format(trip.whPerKm))
                Text("Запас хода: ${range?.let { "%.1f км".format(it) } ?: "—"}")
                Text("Энергия поездки %.1f Вт·ч".format(trip.energyWh))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (!state.demoMode) locationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                viewModel.startTrip()
            }) { Text(if (trip.running) "Идёт запись" else "Старт") }
            OutlinedButton(onClick = viewModel::pauseTrip) { Text("Пауза") }
            OutlinedButton(onClick = viewModel::resetTrip) { Text("Сброс") }
        }
        if (!state.demoMode && !trip.gpsAvailable && trip.running) {
            Text("GPS недоступен или нет разрешения. Поездка продолжится без пробега, телеметрия батареи сохраняется.")
        }
    }
}
