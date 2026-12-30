package com.sonic934.jbdbms.ui.report

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.sonic934.jbdbms.ui.BmsUiState
import com.sonic934.jbdbms.ui.BmsViewModel
import com.sonic934.jbdbms.ui.components.AmberButton
import com.sonic934.jbdbms.ui.components.GhostButton
import com.sonic934.jbdbms.ui.components.ObsidianCard
import com.sonic934.jbdbms.ui.theme.LocalBmsPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReportScreen(viewModel: BmsViewModel, state: BmsUiState, onBack: () -> Unit) {
    val palette = LocalBmsPalette.current
    val context = LocalContext.current
    val info = state.basicInfo
    val cells = state.cells
    Column(
        Modifier.fillMaxSize().background(palette.background).verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Отчёт по сборке", color = palette.text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Снимок батареи на момент формирования. PDF можно отправить заказчику.", color = palette.muted)
        OutlinedTextField(state.reportCustomer, viewModel::setReportCustomer, label = { Text("Заказчик") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(state.reportNote, viewModel::setReportNote, label = { Text("Пометка сборки") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(state.reportComment, viewModel::setReportComment, label = { Text("Комментарий или рекомендация") }, modifier = Modifier.fillMaxWidth())
        if (state.basicInfo == null) {
            Text("Нет снимка батареи. Подключите BMS или включите демо — PDF всё равно можно сформировать, но поля будут пустыми.", color = palette.amber)
        }
        AmberButton("Сделать PDF", Modifier.fillMaxWidth()) {
            val file = viewModel.exportPdf()
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(share, "Отправить PDF"))
        }
        GhostButton("Назад", Modifier.fillMaxWidth(), onBack)
        ObsidianCard(Modifier.fillMaxWidth()) {
            Text("Отчёт по сборке", color = palette.text, fontWeight = FontWeight.Bold)
            Text("Это снимок на момент формирования, не журнал поездки.", color = palette.muted)
            Text("Заказчик: ${state.reportCustomer.ifBlank { "—" }}", color = palette.text)
            Text("Сборка: ${state.reportNote.ifBlank { "—" }}", color = palette.text)
            Text("Дата: ${SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date())}", color = palette.text)
            Text("Плата: ${state.hardware?.model ?: "—"}", color = palette.text)
            Text("MAC: ${state.deviceAddress.ifBlank { "—" }}", color = palette.text)
            if (info != null) {
                Text("Напряжение батареи: %.2f В".format(info.packVoltageV), color = palette.text)
                Text("Заряд: ${info.rsocPercent} %", color = palette.text)
                Text("Ёмкость: %.2f / %.2f А·ч".format(info.residualCapacityAh, info.nominalCapacityAh), color = palette.text)
                Text("Циклы: ${info.cycles}", color = palette.text)
                Text("Ток: %.2f А".format(info.currentA), color = palette.text)
            }
            Text("Ячейки, В:", color = palette.text, fontWeight = FontWeight.Bold)
            cells?.millivolts?.forEachIndexed { i, mv ->
                Text("${i + 1}: %.3f".format(mv / 1000.0), color = palette.text)
            }
            if (state.reportComment.isNotBlank()) Text(state.reportComment, color = palette.amber)
        }
    }
}
