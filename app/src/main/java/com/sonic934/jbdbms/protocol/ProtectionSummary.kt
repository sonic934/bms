package com.sonic934.jbdbms.protocol

/**
 * Builds the Monitor "Защита" line.
 *
 * JBD sets the software-lock bit whenever a MOSFET is turned off in software.
 * When that happens because the user switched Charge/Discharge off, the human
 * manual-off status is enough and the lock label is omitted.
 */
object ProtectionSummary {
    const val SOFTWARE_LOCK = "Программная блокировка MOSFET"
    const val CHARGE_OFF = "Зарядный ключ отключён вручную"
    const val DISCHARGE_OFF = "Ключ нагрузки отключён вручную"
    const val BOTH_OFF = "Зарядка и нагрузка отключены вручную"
    const val NONE = "нет активных"

    fun labels(
        protections: ProtectionFlags,
        chargeEnabled: Boolean,
        dischargeEnabled: Boolean,
    ): List<String> {
        val manualOff = !chargeEnabled || !dischargeEnabled
        val items = protections.activeRussianLabels()
            .filterNot { manualOff && it == SOFTWARE_LOCK }
            .toMutableList()
        when {
            !chargeEnabled && !dischargeEnabled -> items += BOTH_OFF
            !chargeEnabled -> items += CHARGE_OFF
            !dischargeEnabled -> items += DISCHARGE_OFF
        }
        return items
    }

    fun text(
        protections: ProtectionFlags,
        chargeEnabled: Boolean,
        dischargeEnabled: Boolean,
    ): String {
        val items = labels(protections, chargeEnabled, dischargeEnabled)
        return if (items.isEmpty()) NONE else items.joinToString()
    }

    fun hasAlert(
        protections: ProtectionFlags,
        chargeEnabled: Boolean,
        dischargeEnabled: Boolean,
    ): Boolean = labels(protections, chargeEnabled, dischargeEnabled).isNotEmpty()
}
