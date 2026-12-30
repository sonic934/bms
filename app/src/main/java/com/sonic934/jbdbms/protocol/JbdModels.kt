package com.sonic934.jbdbms.protocol

data class ProtectionFlags(
    val raw: Int,
    val cellOvervoltage: Boolean,
    val cellUndervoltage: Boolean,
    val packOvervoltage: Boolean,
    val packUndervoltage: Boolean,
    val chargeOvertemp: Boolean,
    val chargeUndertemp: Boolean,
    val dischargeOvertemp: Boolean,
    val dischargeUndertemp: Boolean,
    val chargeOvercurrent: Boolean,
    val dischargeOvercurrent: Boolean,
    val shortCircuit: Boolean,
    val frontendIcError: Boolean,
    val softwareLock: Boolean,
) {
    val anyActive: Boolean
        get() = raw and 0x1FFF != 0

    fun activeRussianLabels(): List<String> = buildList {
        if (cellOvervoltage) add("Перенапряжение ячейки")
        if (cellUndervoltage) add("Недонапряжение ячейки")
        if (packOvervoltage) add("Перенапряжение батареи")
        if (packUndervoltage) add("Недонапряжение батареи")
        if (chargeOvertemp) add("Перегрев при заряде")
        if (chargeUndertemp) add("Переохлаждение при заряде")
        if (dischargeOvertemp) add("Перегрев при разряде")
        if (dischargeUndertemp) add("Переохлаждение при разряде")
        if (chargeOvercurrent) add("Перегрузка по току заряда")
        if (dischargeOvercurrent) add("Перегрузка по току разряда")
        if (shortCircuit) add("Короткое замыкание")
        if (frontendIcError) add("Ошибка микросхемы AFE")
        if (softwareLock) add("Программная блокировка MOSFET")
    }

    companion object {
        fun parse(raw: Int): ProtectionFlags = ProtectionFlags(
            raw = raw,
            cellOvervoltage = raw and 0x0001 != 0,
            cellUndervoltage = raw and 0x0002 != 0,
            packOvervoltage = raw and 0x0004 != 0,
            packUndervoltage = raw and 0x0008 != 0,
            chargeOvertemp = raw and 0x0010 != 0,
            chargeUndertemp = raw and 0x0020 != 0,
            dischargeOvertemp = raw and 0x0040 != 0,
            dischargeUndertemp = raw and 0x0080 != 0,
            chargeOvercurrent = raw and 0x0100 != 0,
            dischargeOvercurrent = raw and 0x0200 != 0,
            shortCircuit = raw and 0x0400 != 0,
            frontendIcError = raw and 0x0800 != 0,
            softwareLock = raw and 0x1000 != 0,
        )
    }
}

data class FetStatus(
    val raw: Int,
    val chargeEnabled: Boolean,
    val dischargeEnabled: Boolean,
    val heating: Boolean,
    val factoryMode: Boolean,
    val highCurrentUnits: Boolean,
) {
    companion object {
        fun parse(raw: Int): FetStatus = FetStatus(
            raw = raw,
            chargeEnabled = raw and 0x01 != 0,
            dischargeEnabled = raw and 0x02 != 0,
            heating = raw and 0x18 != 0,
            factoryMode = raw and 0x40 != 0,
            highCurrentUnits = raw and 0x80 != 0,
        )
    }
}

data class BasicInfo(
    val packVoltageV: Double,
    val currentA: Double,
    val residualCapacityAh: Double,
    val nominalCapacityAh: Double,
    val cycles: Int,
    val productionYear: Int,
    val productionMonth: Int,
    val productionDay: Int,
    val balanceLow: Int,
    val balanceHigh: Int,
    val protections: ProtectionFlags,
    val softwareVersion: String,
    val rsocPercent: Int,
    val fet: FetStatus,
    val cellCount: Int,
    val temperaturesC: List<Double>,
) {
    val powerW: Double get() = packVoltageV * currentA

    fun isBalancing(cellIndex: Int): Boolean {
        return if (cellIndex < 16) {
            balanceLow and (1 shl cellIndex) != 0
        } else {
            balanceHigh and (1 shl (cellIndex - 16)) != 0
        }
    }

    val productionDateText: String
        get() = "%02d.%02d.%04d".format(productionDay, productionMonth, productionYear)
}

data class CellVoltages(
    val millivolts: List<Int>,
) {
    val minMv: Int get() = millivolts.minOrNull() ?: 0
    val maxMv: Int get() = millivolts.maxOrNull() ?: 0
    val avgMv: Int get() = if (millivolts.isEmpty()) 0 else millivolts.average().toInt()
    val deltaMv: Int get() = maxMv - minMv
    val minIndex: Int get() = millivolts.indexOf(minMv)
    val maxIndex: Int get() = millivolts.indexOf(maxMv)
}

data class HardwareInfo(
    val model: String,
)

enum class MosfetMask(val value: Int, val chargeOn: Boolean, val dischargeOn: Boolean) {
    BOTH_ON(0x00, true, true),
    CHARGE_OFF(0x01, false, true),
    DISCHARGE_OFF(0x02, true, false),
    BOTH_OFF(0x03, false, false);

    companion object {
        fun fromDesired(chargeOn: Boolean, dischargeOn: Boolean): MosfetMask = when {
            chargeOn && dischargeOn -> BOTH_ON
            !chargeOn && dischargeOn -> CHARGE_OFF
            chargeOn && !dischargeOn -> DISCHARGE_OFF
            else -> BOTH_OFF
        }
    }
}
