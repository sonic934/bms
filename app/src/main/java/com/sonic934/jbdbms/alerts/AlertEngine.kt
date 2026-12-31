package com.sonic934.jbdbms.alerts

import com.sonic934.jbdbms.protocol.BasicInfo
import com.sonic934.jbdbms.protocol.CellVoltages

data class AlertConfig(
    val enabled: Boolean = true,
    val sound: Boolean = true,
    val vibrate: Boolean = true,
    val protectionEnabled: Boolean = true,
    val deltaEnabled: Boolean = true,
    val socEnabled: Boolean = true,
    val tempEnabled: Boolean = true,
    val restDeltaEnabled: Boolean = true,
    val deltaMvThreshold: Int = 50,
    val restDeltaMvThreshold: Int = 40,
    val lowSocPercent: Int = 15,
    val highTempC: Double = 55.0,
)

data class AlertEvent(
    val timestampMs: Long,
    val kind: String,
    val messageRu: String,
)

class AlertEngine {
    private var lastProtectionRaw: Int = 0
    private var lastDeltaAlert = false
    private var lastRestDeltaAlert = false
    private var lastSocAlert = false
    private var lastTempAlert = false
    private var lastFetMask: Int? = null

    fun evaluate(
        info: BasicInfo,
        cells: CellVoltages?,
        config: AlertConfig,
        nowMs: Long = System.currentTimeMillis(),
    ): List<AlertEvent> {
        if (!config.enabled) return emptyList()
        val events = mutableListOf<AlertEvent>()
        if (config.protectionEnabled && info.protections.raw != 0 && info.protections.raw != lastProtectionRaw) {
            events += AlertEvent(nowMs, "protection", "Защита: " + info.protections.activeRussianLabels().joinToString())
        }
        lastProtectionRaw = info.protections.raw

        val delta = cells?.deltaMv ?: 0
        val deltaHigh = config.deltaEnabled && delta >= config.deltaMvThreshold
        if (deltaHigh && !lastDeltaAlert) {
            events += AlertEvent(nowMs, "delta", "Разброс ячеек ${delta} мВ выше порога ${config.deltaMvThreshold} мВ")
        }
        lastDeltaAlert = deltaHigh

        val atRest = kotlin.math.abs(info.currentA) <= 0.40
        val restDeltaHigh = config.restDeltaEnabled && atRest && delta >= config.restDeltaMvThreshold
        if (restDeltaHigh && !lastRestDeltaAlert) {
            events += AlertEvent(
                nowMs,
                "rest_delta",
                "В покое разброс ячеек ${delta} мВ выше порога ${config.restDeltaMvThreshold} мВ",
            )
        }
        lastRestDeltaAlert = restDeltaHigh

        val socLow = config.socEnabled && info.rsocPercent <= config.lowSocPercent
        if (socLow && !lastSocAlert) {
            events += AlertEvent(nowMs, "soc", "Низкий заряд: ${info.rsocPercent}%")
        }
        lastSocAlert = socLow

        val maxTemp = info.temperaturesC.maxOrNull() ?: -100.0
        val tempHigh = config.tempEnabled && maxTemp >= config.highTempC
        if (tempHigh && !lastTempAlert) {
            events += AlertEvent(nowMs, "temp", "Высокая температура: %.1f °C".format(maxTemp))
        }
        lastTempAlert = tempHigh

        val fetMask = (if (info.fet.chargeEnabled) 1 else 0) or (if (info.fet.dischargeEnabled) 2 else 0)
        val previous = lastFetMask
        if (previous != null && previous != fetMask) {
            if (previous and 2 != 0 && fetMask and 2 == 0) {
                events += AlertEvent(nowMs, "cutout", "Отключился MOSFET разряда")
            }
            if (previous and 1 != 0 && fetMask and 1 == 0) {
                events += AlertEvent(nowMs, "cutout", "Отключился MOSFET заряда")
            }
        }
        lastFetMask = fetMask
        return events
    }
}
