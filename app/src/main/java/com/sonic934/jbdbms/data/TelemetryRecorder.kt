package com.sonic934.jbdbms.data

import com.sonic934.jbdbms.protocol.BasicInfo
import com.sonic934.jbdbms.protocol.CellVoltages
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TelemetryRecorder {
    private val rows = mutableListOf<String>()
    var recording: Boolean = false
        private set

    fun start() {
        rows.clear()
        rows += header()
        recording = true
    }

    fun stop() {
        recording = false
    }

    fun append(info: BasicInfo?, cells: CellVoltages?) {
        if (!recording || info == null) return
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
        val cellPart = cells?.millivolts?.joinToString(",") ?: ""
        val tempPart = info.temperaturesC.joinToString(",") { "%.1f".format(Locale.US, it) }
        rows += listOf(
            ts,
            "%.3f".format(Locale.US, info.packVoltageV),
            "%.3f".format(Locale.US, info.currentA),
            "%.1f".format(Locale.US, info.powerW),
            info.rsocPercent.toString(),
            "%.2f".format(Locale.US, info.residualCapacityAh),
            "%.2f".format(Locale.US, info.nominalCapacityAh),
            info.cycles.toString(),
            if (info.fet.chargeEnabled) "1" else "0",
            if (info.fet.dischargeEnabled) "1" else "0",
            info.protections.raw.toString(),
            (cells?.deltaMv ?: 0).toString(),
            cells?.millivolts?.let { mv ->
                val avg = if (mv.isEmpty()) 0.0 else mv.average()
                mv.joinToString(",") { ((it - avg).toInt()).toString() }
            } ?: "",
            cellPart,
            tempPart,
        ).joinToString(";")
    }

    fun writeTo(file: File) {
        file.writeText(rows.joinToString("\n"))
    }

    fun rowCount(): Int = (rows.size - 1).coerceAtLeast(0)

    private fun header(): String =
        "time;voltage_v;current_a;power_w;soc;remain_ah;nominal_ah;cycles;chg;dsg;protect;delta_mv;dev_mv;cells_mv;temps_c"
}
