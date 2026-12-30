package com.sonic934.jbdbms.pdf

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.sonic934.jbdbms.protocol.BasicInfo
import com.sonic934.jbdbms.protocol.CellVoltages
import com.sonic934.jbdbms.protocol.EepromCatalog
import com.sonic934.jbdbms.protocol.HardwareInfo
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DiagnosticPdf {
    fun write(
        file: File,
        hardware: HardwareInfo?,
        info: BasicInfo?,
        cells: CellVoltages?,
        eeprom: Map<Int, Int>,
        btName: String,
        barcode: String,
    ) {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas
        val title = Paint().apply { textSize = 18f; isFakeBoldText = true }
        val body = Paint().apply { textSize = 11f }
        var y = 40f
        fun line(text: String, paint: Paint = body) {
            canvas.drawText(text, 36f, y, paint)
            y += 16f
        }
        line("Диагностический отчёт JBD BMS", title)
        line(SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date()))
        y += 8f
        line("Модель: ${hardware?.model ?: "—"}")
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
            cells.millivolts.forEachIndexed { i, mv -> line("  Ячейка ${i + 1}: $mv мВ") }
        }
        y += 6f
        if (btName.isNotBlank()) line("Имя Bluetooth: $btName")
        if (barcode.isNotBlank()) line("Штрихкод: $barcode")
        line("Ключевые параметры EEPROM:")
        listOf(0x10, 0x11, 0x12, 0x13, 0x24, 0x26, 0x28, 0x29, 0x2A, 0x2B, 0x2F).forEach { addr ->
            val def = EepromCatalog.byAddress[addr] ?: return@forEach
            val raw = eeprom[addr] ?: return@forEach
            line("  ${def.titleRu}: ${EepromCatalog.displayValue(def, raw)} ${def.unitRu}".trim())
        }
        doc.finishPage(page)
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
    }
}
