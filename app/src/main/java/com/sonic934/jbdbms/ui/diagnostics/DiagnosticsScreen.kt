package com.sonic934.jbdbms.ui.diagnostics

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.sonic934.jbdbms.protocol.PacketLogEntry
import com.sonic934.jbdbms.ui.BmsUiState
import com.sonic934.jbdbms.ui.BmsViewModel
import com.sonic934.jbdbms.ui.theme.LocalBmsPalette
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DiagnosticsScreen(viewModel: BmsViewModel, state: BmsUiState, onBack: () -> Unit) {
    val context = LocalContext.current
    val saveCsv = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        val path = state.lastCsvPath
        if (uri == null) return@rememberLauncherForActivityResult
        if (path == null) {
            viewModel.showUserError("Сначала остановите запись CSV")
            return@rememberLauncherForActivityResult
        }
        val text = File(path).readText()
        viewModel.writeUriText(uri, text)
    }

    val palette = LocalBmsPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Диагностика и лог", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        OutlinedButton(onClick = onBack) { Text("Назад") }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Запись телеметрии CSV", fontWeight = FontWeight.SemiBold)
                Text(if (state.recording) "Идёт запись, строк: ${state.recordedRows}" else "Запись остановлена, строк: ${state.recordedRows}")
                if (!state.connected) {
                    Text("Для записи CSV нужна связь с BMS или демо-режим.")
                    Button(onClick = viewModel::connectDemo) { Text("Включить демо-режим") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        if (state.recording) {
                            val file = viewModel.stopRecording()
                            if (file != null) {
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/csv"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, "Поделиться CSV"))
                            }
                        } else {
                            viewModel.startRecording()
                        }
                    }) {
                        Text(if (state.recording) "Стоп и поделиться" else "Начать запись")
                    }
                    OutlinedButton(
                        onClick = {
                            if (state.lastCsvPath == null) viewModel.showUserError("Сначала запишите и остановите CSV")
                            else saveCsv.launch("jbd-telemetry.csv")
                        },
                    ) { Text("Сохранить CSV") }
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("PDF-отчёт", fontWeight = FontWeight.SemiBold)
                Button(onClick = {
                    if (state.basicInfo == null) {
                        viewModel.showNeedConnection("PDF-отчёт")
                        return@Button
                    }
                    val file = viewModel.exportPdf()
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(share, "Поделиться PDF"))
                }) { Text("Сформировать и отправить PDF") }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val text = viewModel.packetLogText()
                if (text.isBlank()) {
                    viewModel.showUserError("Журнал пакетов пуст")
                } else {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("JBD BLE log", text))
                    viewModel.showNotice("Журнал скопирован")
                }
            }) { Text("Копировать лог") }
            OutlinedButton(onClick = {
                val text = viewModel.packetLogText()
                if (text.isBlank()) {
                    viewModel.showUserError("Журнал пакетов пуст")
                    return@OutlinedButton
                }
                val file = File(context.cacheDir, "jbd-ble-log.txt")
                file.writeText(text)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(share, "Отправить лог"))
            }) { Text("Отправить лог") }
            OutlinedButton(onClick = viewModel::clearLog) { Text("Очистить лог") }
        }
        Text("Пакеты BLE / JBD", fontWeight = FontWeight.SemiBold)
        if (state.packetLog.isEmpty()) {
            Text("Пакетов пока нет. Подключите BMS или демо-режим.")
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(state.packetLog.asReversed()) { entry ->
                PacketRow(entry)
            }
        }
    }
}

@Composable
private fun PacketRow(entry: PacketLogEntry) {
    val time = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date(entry.timestampMs))
    val dir = when (entry.direction) {
        PacketLogEntry.Direction.TX -> "TX"
        PacketLogEntry.Direction.RX -> "RX"
        PacketLogEntry.Direction.INFO -> "INF"
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(8.dp)) {
            Text("$time  $dir  ${entry.summary}", fontWeight = FontWeight.Medium, fontSize = 13.sp)
            if (entry.hex.isNotBlank()) {
                Text(entry.hex, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }
        }
    }
}
