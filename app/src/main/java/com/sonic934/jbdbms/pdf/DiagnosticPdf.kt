package com.sonic934.jbdbms.pdf

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.sonic934.jbdbms.analytics.CellDivergenceMath
import com.sonic934.jbdbms.analytics.DivergenceReport
import com.sonic934.jbdbms.protocol.BasicInfo
import com.sonic934.jbdbms.protocol.CellVoltages
import com.sonic934.jbdbms.protocol.EepromCatalog
import com.sonic934.jbdbms.protocol.HardwareInfo
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ReportMeta(
    val customer: String = "",
    val assemblyNote: String = "",
    val comment: String = "",
    val mac: String = "",
)

object DiagnosticPdf {
    fun write(
        file: File,
        hardware: HardwareInfo?,
        info: BasicInfo?,
        cells: CellVoltages?,
        eeprom: Map<Int, Int>,
        btName: String,
        barcode: String,
        meta: ReportMeta = ReportMeta(),
        divergence: DivergenceReport? = null,
    ) {
        val doc = PdfDocument()
        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
        var canvas = page.canvas
        val title = Paint().apply { textSize = 18f; isFakeBoldText = true }
        val body = Paint().apply { textSize = 11f }
        var y = 40f
        fun newPage() {
            doc.finishPage(page)
            pageNumber += 1
            page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
            canvas = page.canvas
            y = 40f
        }
        fun line(text: String, paint: Paint = body) {
            if (y > 800f) newPage()
            canvas.drawText(text, 36f, y, paint)
            y += 16f
        }
        line("Отчёт по сборке JBD BMS", title)
        line("Снимок батареи на момент формирования, не журнал поездки.")
        line(SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date()))
        if (meta.customer.isNotBlank()) line("Заказчик: ${meta.customer}")
        if (meta.assemblyNote.isNotBlank()) line("Сборка: ${meta.assemblyNote}")
        line("Плата: ${hardware?.model ?: "—"}")
        if (meta.mac.isNotBlank()) line("MAC: ${meta.mac}")
        if (info != null) {
            line("ПО: ${info.softwareVersion}   Ячеек: ${info.cellCount}S   SOC: ${info.rsocPercent}%")
            line("Напряжение: %.2f В   Ток: %+.2f А   Циклы: ${info.cycles}".format(info.packVoltageV, info.currentA))
            line("Ёмкость: %.2f / %.2f А·ч".format(info.residualCapacityAh, info.nominalCapacityAh))
            line("MOSFET: CHG ${if (info.fet.chargeEnabled) "вкл" else "выкл"}, DSG ${if (info.fet.dischargeEnabled) "вкл" else "выкл"}")
            val prot = info.protections.activeRussianLabels()
            line("Защиты: ${if (prot.isEmpty()) "нет" else prot.joinToString()}")
            info.temperaturesC.forEachIndexed { i, t -> line("NTC ${i + 1}: %.1f °C".format(t)) }
        }
        if (cells != null) {
            y += 6f
            line("Ячейки: мин ${cells.minMv}  макс ${cells.maxMv}  среднее ${cells.avgMv}  ΔV ${cells.deltaMv} мВ")
            cells.millivolts.forEachIndexed { i, mv ->
                val bar = "█".repeat(((mv - 2500).coerceAtLeast(0) / 40).coerceAtMost(30))
                line("  ${i + 1}: %.3f В  $bar".format(mv / 1000.0))
            }
        }
        if (divergence != null && divergence.sampleCount > 0) {
            y += 6f
            line("Расхождение ячеек", title)
            line("Снимков: ${divergence.sampleCount}  покой: ${divergence.restCount}  нагрузка: ${divergence.loadCount}")
            line("ΔV сейчас: ${divergence.latestDeltaMv} мВ   ΔV в покое: ${divergence.restDeltaMv ?: "—"}")
            divergence.worstCellIndex?.let { line("Сильнее всего уходит группа ${it + 1}") }
            divergence.ranks.take(5).forEach { rank ->
                val rest = if (rank.restDeviationMv.isNaN()) "—" else "${CellDivergenceMath.formatMv(rank.restDeviationMv)} мВ"
                line("  Группа ${rank.index + 1}: покой $rest, саморазряд %.1f мВ/сут, ${rank.primaryIssue}".format(rank.selfDischargeMvPerDay))
            }
            divergence.hints.take(4).forEach { hint ->
                hint.textRu.chunked(78).forEach { line(it) }
            }
        }
        y += 6f
        if (btName.isNotBlank()) line("Имя Bluetooth: $btName")
        if (barcode.isNotBlank()) line("Штрихкод: $barcode")
        line("Ключевые параметры EEPROM:")
        listOf(0x10, 0x11, 0x12, 0x13, 0x24, 0x25, 0x26, 0x27, 0x28, 0x29, 0x2A, 0x2B, 0x2F).forEach { addr ->
            val def = EepromCatalog.byAddress[addr] ?: return@forEach
            val raw = eeprom[addr] ?: return@forEach
            line("  ${def.titleRu}: ${EepromCatalog.displayValue(def, raw)} ${def.unitRu}".trim())
        }
        if (meta.comment.isNotBlank()) {
            y += 8f
            line("Комментарий мастера:", title)
            meta.comment.chunked(80).forEach { line(it) }
        }
        doc.finishPage(page)
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
    }
}
