package com.sonic934.jbdbms.protocol

enum class EepromGroup(val titleRu: String) {
    BASIC("Основные и ёмкость"),
    VOLTAGE("Напряжение и защиты ячеек/батареи"),
    CURRENT("Токовые защиты и КЗ"),
    TEMPERATURE("Температурные защиты"),
    BALANCE("Балансировка"),
    SOC_CURVE("Кривая заряда (SOC)"),
    HARDWARE("Аппаратные защиты"),
}

enum class EepromValueKind {
    CAPACITY_AH,
    MILLIVOLT,
    PACK_CENTIVOLT,
    TENTH_PERCENT,
    CELL_COUNT,
    NTC_MASK,
    CONFIG_FLAGS,
    TEMP_C,
    CHARGE_OC_A,
    DISCHARGE_OC_A,
    DELAY_SECONDS,
    SHUNT,
    RAW_U16,
    DATE,
}

data class EepromRegisterDef(
    val address: Int,
    val key: String,
    val titleRu: String,
    val descriptionRu: String,
    val unitRu: String,
    val group: EepromGroup,
    val kind: EepromValueKind,
    val min: Double,
    val max: Double,
    val signed: Boolean = false,
)

object EepromCatalog {
    val registers: List<EepromRegisterDef> = listOf(
        EepromRegisterDef(0x10, "design_cap", "Номинальная ёмкость", "Паспортная ёмкость батареи", "А·ч", EepromGroup.BASIC, EepromValueKind.CAPACITY_AH, 1.0, 655.0),
        EepromRegisterDef(0x11, "cycle_cap", "Ёмкость цикла", "Ёмкость, используемая для подсчёта циклов", "А·ч", EepromGroup.BASIC, EepromValueKind.CAPACITY_AH, 1.0, 655.0),
        EepromRegisterDef(0x12, "full_cell_v", "Полное напряжение ячейки", "Напряжение ячейки, соответствующее 100% заряда", "мВ", EepromGroup.BASIC, EepromValueKind.MILLIVOLT, 3000.0, 4500.0),
        EepromRegisterDef(0x13, "empty_cell_v", "Напряжение окончания разряда", "Напряжение ячейки, соответствующее 0% заряда", "мВ", EepromGroup.BASIC, EepromValueKind.MILLIVOLT, 2000.0, 3800.0),
        EepromRegisterDef(0x14, "self_dsg", "Саморазряд", "Расчётная скорость саморазряда", "%", EepromGroup.BASIC, EepromValueKind.TENTH_PERCENT, 0.0, 20.0),
        EepromRegisterDef(0x15, "mfg_date", "Дата производства", "Дата изготовления, упакованная в регистр BMS", "", EepromGroup.BASIC, EepromValueKind.DATE, 0.0, 65535.0),
        EepromRegisterDef(0x16, "serial", "Серийный номер", "Серийный номер платы", "", EepromGroup.BASIC, EepromValueKind.RAW_U16, 0.0, 65535.0),
        EepromRegisterDef(0x17, "cycle_cnt", "Счётчик циклов", "Количество циклов заряда/разряда", "", EepromGroup.BASIC, EepromValueKind.RAW_U16, 0.0, 65535.0),
        EepromRegisterDef(0x2C, "shunt", "Сопротивление шунта", "Измерительный шунт тока", "0,1 мОм", EepromGroup.BASIC, EepromValueKind.SHUNT, 1.0, 1000.0),
        EepromRegisterDef(0x2D, "func_config", "Флаги конфигурации", "Переключатель, SCRL, балансировка, светодиоды", "", EepromGroup.BASIC, EepromValueKind.CONFIG_FLAGS, 0.0, 65535.0),
        EepromRegisterDef(0x2E, "ntc_config", "Включённые датчики NTC", "Битовая маска активных термодатчиков", "", EepromGroup.BASIC, EepromValueKind.NTC_MASK, 0.0, 255.0),
        EepromRegisterDef(0x2F, "cell_cnt", "Количество ячеек", "Число последовательных ячеек 7S–14S", "S", EepromGroup.BASIC, EepromValueKind.CELL_COUNT, 7.0, 14.0),

        EepromRegisterDef(0x24, "covp", "Перенапряжение ячейки", "Порог защиты от перенапряжения ячейки", "мВ", EepromGroup.VOLTAGE, EepromValueKind.MILLIVOLT, 3000.0, 4500.0),
        EepromRegisterDef(0x25, "covp_rel", "Снятие перенапряжения ячейки", "Напряжение отпускания защиты OV ячейки", "мВ", EepromGroup.VOLTAGE, EepromValueKind.MILLIVOLT, 3000.0, 4500.0),
        EepromRegisterDef(0x26, "cuvp", "Недонапряжение ячейки", "Порог защиты от недонапряжения ячейки", "мВ", EepromGroup.VOLTAGE, EepromValueKind.MILLIVOLT, 1500.0, 3500.0),
        EepromRegisterDef(0x27, "cuvp_rel", "Снятие недонапряжения ячейки", "Напряжение отпускания защиты UV ячейки", "мВ", EepromGroup.VOLTAGE, EepromValueKind.MILLIVOLT, 1500.0, 3800.0),
        EepromRegisterDef(0x20, "povp", "Перенапряжение батареи", "Порог защиты от перенапряжения всей батареи", "В", EepromGroup.VOLTAGE, EepromValueKind.PACK_CENTIVOLT, 20.0, 70.0),
        EepromRegisterDef(0x21, "povp_rel", "Снятие перенапряжения батареи", "Напряжение отпускания защиты OV батареи", "В", EepromGroup.VOLTAGE, EepromValueKind.PACK_CENTIVOLT, 20.0, 70.0),
        EepromRegisterDef(0x22, "puvp", "Недонапряжение батареи", "Порог защиты от недонапряжения всей батареи", "В", EepromGroup.VOLTAGE, EepromValueKind.PACK_CENTIVOLT, 10.0, 60.0),
        EepromRegisterDef(0x23, "puvp_rel", "Снятие недонапряжения батареи", "Напряжение отпускания защиты UV батареи", "В", EepromGroup.VOLTAGE, EepromValueKind.PACK_CENTIVOLT, 10.0, 60.0),
        EepromRegisterDef(0x36, "hcovp", "Аппаратное OV ячейки", "Вторичный аппаратный порог перенапряжения", "мВ", EepromGroup.VOLTAGE, EepromValueKind.MILLIVOLT, 3000.0, 4600.0),
        EepromRegisterDef(0x37, "hcuvp", "Аппаратное UV ячейки", "Вторичный аппаратный порог недонапряжения", "мВ", EepromGroup.VOLTAGE, EepromValueKind.MILLIVOLT, 1500.0, 3500.0),
        EepromRegisterDef(0x3C, "pack_v_delay", "Задержки OV/UV батареи", "Младший байт: UV, старший байт: OV", "с", EepromGroup.VOLTAGE, EepromValueKind.RAW_U16, 0.0, 65535.0),
        EepromRegisterDef(0x3D, "cell_v_delay", "Задержки OV/UV ячейки", "Младший байт: UV, старший байт: OV", "с", EepromGroup.VOLTAGE, EepromValueKind.RAW_U16, 0.0, 65535.0),

        EepromRegisterDef(0x28, "chg_oc", "Перегрузка по току заряда", "Порог защиты по току заряда", "А", EepromGroup.CURRENT, EepromValueKind.CHARGE_OC_A, 1.0, 200.0),
        EepromRegisterDef(0x29, "dsg_oc", "Перегрузка по току разряда", "Порог защиты по току разряда (отрицательное значение)", "А", EepromGroup.CURRENT, EepromValueKind.DISCHARGE_OC_A, -200.0, -1.0, signed = true),
        EepromRegisterDef(0x3E, "chg_oc_delay", "Задержки перегрузки заряда", "Старший байт: задержка, младший: восстановление", "с", EepromGroup.CURRENT, EepromValueKind.RAW_U16, 0.0, 65535.0),
        EepromRegisterDef(0x3F, "dsg_oc_delay", "Задержки перегрузки разряда", "Старший байт: задержка, младший: восстановление", "с", EepromGroup.CURRENT, EepromValueKind.RAW_U16, 0.0, 65535.0),
        EepromRegisterDef(0x38, "hw_sc", "Аппаратные защиты КЗ/перегрузки", "Пороги КЗ и вторичной перегрузки по напряжению шунта", "", EepromGroup.HARDWARE, EepromValueKind.RAW_U16, 0.0, 65535.0),
        EepromRegisterDef(0x39, "hw_sc_rel", "Задержки аппаратных защит", "Задержки HCOV/HCUV и время восстановления после КЗ", "", EepromGroup.HARDWARE, EepromValueKind.RAW_U16, 0.0, 65535.0),
        EepromRegisterDef(0x3A, "chg_t_delay", "Задержки температуры заряда", "Старший байт: UT, младший: OT", "с", EepromGroup.CURRENT, EepromValueKind.RAW_U16, 0.0, 65535.0),
        EepromRegisterDef(0x3B, "dsg_t_delay", "Задержки температуры разряда", "Старший байт: UT, младший: OT", "с", EepromGroup.CURRENT, EepromValueKind.RAW_U16, 0.0, 65535.0),

        EepromRegisterDef(0x18, "chg_ot", "Перегрев при заряде", "Порог отключения заряда по высокой температуре", "°C", EepromGroup.TEMPERATURE, EepromValueKind.TEMP_C, 20.0, 90.0),
        EepromRegisterDef(0x19, "chg_ot_rel", "Снятие перегрева заряда", "Температура отпускания защиты OT заряда", "°C", EepromGroup.TEMPERATURE, EepromValueKind.TEMP_C, 20.0, 90.0),
        EepromRegisterDef(0x1A, "chg_ut", "Переохлаждение при заряде", "Порог запрета заряда по низкой температуре", "°C", EepromGroup.TEMPERATURE, EepromValueKind.TEMP_C, -40.0, 20.0),
        EepromRegisterDef(0x1B, "chg_ut_rel", "Снятие переохлаждения заряда", "Температура отпускания защиты UT заряда", "°C", EepromGroup.TEMPERATURE, EepromValueKind.TEMP_C, -40.0, 25.0),
        EepromRegisterDef(0x1C, "dsg_ot", "Перегрев при разряде", "Порог отключения разряда по высокой температуре", "°C", EepromGroup.TEMPERATURE, EepromValueKind.TEMP_C, 20.0, 95.0),
        EepromRegisterDef(0x1D, "dsg_ot_rel", "Снятие перегрева разряда", "Температура отпускания защиты OT разряда", "°C", EepromGroup.TEMPERATURE, EepromValueKind.TEMP_C, 20.0, 95.0),
        EepromRegisterDef(0x1E, "dsg_ut", "Переохлаждение при разряде", "Порог запрета разряда по низкой температуре", "°C", EepromGroup.TEMPERATURE, EepromValueKind.TEMP_C, -40.0, 20.0),
        EepromRegisterDef(0x1F, "dsg_ut_rel", "Снятие переохлаждения разряда", "Температура отпускания защиты UT разряда", "°C", EepromGroup.TEMPERATURE, EepromValueKind.TEMP_C, -40.0, 25.0),

        EepromRegisterDef(0x2A, "bal_start", "Напряжение старта балансировки", "Минимальное напряжение ячейки для начала балансировки", "мВ", EepromGroup.BALANCE, EepromValueKind.MILLIVOLT, 3000.0, 4500.0),
        EepromRegisterDef(0x2B, "bal_window", "Точность балансировки", "Допустимая разница напряжений ячеек", "мВ", EepromGroup.BALANCE, EepromValueKind.MILLIVOLT, 5.0, 100.0),

        EepromRegisterDef(0x32, "soc_80", "Напряжение 80%", "Напряжение ячейки для оценки 80% заряда", "мВ", EepromGroup.SOC_CURVE, EepromValueKind.MILLIVOLT, 3000.0, 4300.0),
        EepromRegisterDef(0x33, "soc_60", "Напряжение 60%", "Напряжение ячейки для оценки 60% заряда", "мВ", EepromGroup.SOC_CURVE, EepromValueKind.MILLIVOLT, 3000.0, 4300.0),
        EepromRegisterDef(0x34, "soc_40", "Напряжение 40%", "Напряжение ячейки для оценки 40% заряда", "мВ", EepromGroup.SOC_CURVE, EepromValueKind.MILLIVOLT, 2900.0, 4200.0),
        EepromRegisterDef(0x35, "soc_20", "Напряжение 20%", "Напряжение ячейки для оценки 20% заряда", "мВ", EepromGroup.SOC_CURVE, EepromValueKind.MILLIVOLT, 2800.0, 4100.0),
    )

    val byAddress: Map<Int, EepromRegisterDef> = registers.associateBy { it.address }

    val readOrder: List<Int> = registers.map { it.address }

    fun fieldLabel(titleRu: String, unitRu: String): String {
        val unit = unitRu.trim()
        return if (unit.isEmpty()) titleRu else "$titleRu ($unit)"
    }

    fun fieldLabel(def: EepromRegisterDef): String = fieldLabel(def.titleRu, def.unitRu)

    fun displayValue(def: EepromRegisterDef, raw: Int): String {
        val signedRaw = if (def.signed && raw and 0x8000 != 0) raw - 0x10000 else raw
        return when (def.kind) {
            EepromValueKind.CAPACITY_AH -> "%.2f".format(raw * 0.01)
            EepromValueKind.MILLIVOLT -> raw.toString()
            EepromValueKind.PACK_CENTIVOLT -> "%.2f".format(raw * 0.01)
            EepromValueKind.TENTH_PERCENT -> "%.1f".format(raw * 0.1)
            EepromValueKind.CELL_COUNT -> raw.toString()
            EepromValueKind.NTC_MASK -> ntcMaskText(raw)
            EepromValueKind.CONFIG_FLAGS -> configText(raw)
            EepromValueKind.TEMP_C -> "%.1f".format(TemperatureCodec.rawToCelsius(raw))
            EepromValueKind.CHARGE_OC_A -> "%.2f".format(raw * 0.01)
            EepromValueKind.DISCHARGE_OC_A -> "%.2f".format(signedRaw * 0.01)
            EepromValueKind.DELAY_SECONDS -> raw.toString()
            EepromValueKind.SHUNT -> "%.1f".format(raw * 0.1)
            EepromValueKind.RAW_U16 -> "0x%04X".format(raw)
            EepromValueKind.DATE -> decodeDate(raw)
        }
    }

    fun editorValue(def: EepromRegisterDef, raw: Int): String {
        val signedRaw = if (def.signed && raw and 0x8000 != 0) raw - 0x10000 else raw
        return when (def.kind) {
            EepromValueKind.CAPACITY_AH -> "%.2f".format(raw * 0.01)
            EepromValueKind.MILLIVOLT -> raw.toString()
            EepromValueKind.PACK_CENTIVOLT -> "%.2f".format(raw * 0.01)
            EepromValueKind.TENTH_PERCENT -> "%.1f".format(raw * 0.1)
            EepromValueKind.CELL_COUNT -> raw.toString()
            EepromValueKind.NTC_MASK -> raw.toString()
            EepromValueKind.CONFIG_FLAGS -> raw.toString()
            EepromValueKind.TEMP_C -> "%.1f".format(TemperatureCodec.rawToCelsius(raw))
            EepromValueKind.CHARGE_OC_A -> "%.2f".format(raw * 0.01)
            EepromValueKind.DISCHARGE_OC_A -> "%.2f".format(signedRaw * 0.01)
            EepromValueKind.DELAY_SECONDS -> raw.toString()
            EepromValueKind.SHUNT -> "%.1f".format(raw * 0.1)
            EepromValueKind.RAW_U16 -> raw.toString()
            EepromValueKind.DATE -> raw.toString()
        }
    }

    fun parseEditorValue(def: EepromRegisterDef, text: String): Result<Int> {
        val normalized = text.trim().replace(',', '.')
        val number = normalized.toDoubleOrNull()
            ?: return Result.failure(IllegalArgumentException("Введите число для «${def.titleRu}»"))
        if (number < def.min || number > def.max) {
            return Result.failure(
                IllegalArgumentException("«${def.titleRu}»: допустимо ${def.min}…${def.max} ${def.unitRu}".trim()),
            )
        }
        val raw = when (def.kind) {
            EepromValueKind.CAPACITY_AH -> (number / 0.01).toInt()
            EepromValueKind.MILLIVOLT -> number.toInt()
            EepromValueKind.PACK_CENTIVOLT -> (number / 0.01).toInt()
            EepromValueKind.TENTH_PERCENT -> (number / 0.1).toInt()
            EepromValueKind.CELL_COUNT -> number.toInt()
            EepromValueKind.NTC_MASK -> number.toInt()
            EepromValueKind.CONFIG_FLAGS -> number.toInt()
            EepromValueKind.TEMP_C -> TemperatureCodec.celsiusToRaw(number)
            EepromValueKind.CHARGE_OC_A -> (number / 0.01).toInt()
            EepromValueKind.DISCHARGE_OC_A -> {
                val signed = (number / 0.01).toInt()
                signed and 0xFFFF
            }
            EepromValueKind.DELAY_SECONDS -> number.toInt()
            EepromValueKind.SHUNT -> (number / 0.1).toInt()
            EepromValueKind.RAW_U16 -> number.toInt()
            EepromValueKind.DATE -> number.toInt()
        }
        return Result.success(raw and 0xFFFF)
    }

    fun encodeRegister(raw: Int): ByteArray = JbdParser.putU16(raw and 0xFFFF)

    fun decodeRegister(payload: ByteArray): Int {
        if (payload.size < 2) throw JbdFrameException("Пустой ответ регистра EEPROM")
        return JbdParser.u16(payload, 0)
    }

    fun ntcMaskText(raw: Int): String {
        val enabled = (0 until 8).filter { raw and (1 shl it) != 0 }.map { it + 1 }
        return if (enabled.isEmpty()) "нет" else enabled.joinToString(", ") { "NTC$it" }
    }

    fun configText(raw: Int): String = buildList {
        if (ConfigFlags.isSet(raw, ConfigFlags.SWITCH)) add("переключатель")
        if (ConfigFlags.isSet(raw, ConfigFlags.SCRL)) add("SCRL")
        if (ConfigFlags.isSet(raw, ConfigFlags.BALANCE_EN)) add("балансировка")
        if (ConfigFlags.isSet(raw, ConfigFlags.CHARGE_BALANCE)) add("баланс при заряде")
        if (ConfigFlags.isSet(raw, ConfigFlags.LED_EN)) add("светодиоды")
        if (ConfigFlags.isSet(raw, ConfigFlags.LED_NUM)) add("индикация 20%")
    }.ifEmpty { listOf("нет") }.joinToString(", ")

    fun decodeDate(raw: Int): String {
        val year = 2000 + ((raw shr 9) and 0x7F)
        val month = (raw shr 5) and 0x0F
        val day = raw and 0x1F
        return "%02d.%02d.%04d".format(day, month, year)
    }

    fun defaultSp14s00413s(): LinkedHashMap<Int, Int> {
        val map = linkedMapOf<Int, Int>()
        map[0x10] = 3000 // 30.00 Ah
        map[0x11] = 3000
        map[0x12] = 4150
        map[0x13] = 3000
        map[0x14] = 20
        map[0x15] = ((26 shl 9) or (6 shl 5) or 15)
        map[0x16] = 0x4249
        map[0x17] = 12
        map[0x18] = TemperatureCodec.celsiusToRaw(55.0)
        map[0x19] = TemperatureCodec.celsiusToRaw(50.0)
        map[0x1A] = TemperatureCodec.celsiusToRaw(0.0)
        map[0x1B] = TemperatureCodec.celsiusToRaw(5.0)
        map[0x1C] = TemperatureCodec.celsiusToRaw(70.0)
        map[0x1D] = TemperatureCodec.celsiusToRaw(60.0)
        map[0x1E] = TemperatureCodec.celsiusToRaw(-20.0)
        map[0x1F] = TemperatureCodec.celsiusToRaw(-10.0)
        map[0x20] = 5460 // 54.60 V
        map[0x21] = 5330
        map[0x22] = 3640
        map[0x23] = 3900
        map[0x24] = 4250
        map[0x25] = 4150
        map[0x26] = 2800
        map[0x27] = 3000
        map[0x28] = 3500 // 35.00 A
        map[0x29] = (-4000) and 0xFFFF
        map[0x2A] = 3900
        map[0x2B] = 15
        map[0x2C] = 10
        map[0x2D] = (1 shl ConfigFlags.BALANCE_EN) or (1 shl ConfigFlags.CHARGE_BALANCE)
        map[0x2E] = 0x03
        map[0x2F] = 13
        map[0x32] = 4000
        map[0x33] = 3900
        map[0x34] = 3800
        map[0x35] = 3700
        map[0x36] = 4300
        map[0x37] = 2500
        map[0x38] = HardwareProtection(
            doubleOcSc = false,
            scDelayIndex = 1,
            scValueIndex = 4,
            dsgOc2DelayIndex = 3,
            dsgOc2Index = 8,
            hcuvpDelayIndex = 0,
            hcovpDelayIndex = 0,
            scReleaseSeconds = 5,
        ).encode38()
        map[0x39] = HardwareProtection(
            doubleOcSc = false,
            scDelayIndex = 1,
            scValueIndex = 4,
            dsgOc2DelayIndex = 3,
            dsgOc2Index = 8,
            hcuvpDelayIndex = 1,
            hcovpDelayIndex = 1,
            scReleaseSeconds = 5,
        ).encode39()
        map[0x3A] = PackedDelays(lowByte = 2, highByte = 2).encode()
        map[0x3B] = PackedDelays(lowByte = 2, highByte = 2).encode()
        map[0x3C] = PackedDelays(lowByte = 2, highByte = 2).encode()
        map[0x3D] = PackedDelays(lowByte = 2, highByte = 2).encode()
        map[0x3E] = PackedDelays(lowByte = 10, highByte = 32).encode()
        map[0x3F] = PackedDelays(lowByte = 10, highByte = 32).encode()
        return map
    }
}

data class EepromDiffItem(
    val address: Int,
    val titleRu: String,
    val oldDisplay: String,
    val newDisplay: String,
    val unitRu: String,
)

object EepromDiff {
    fun compute(original: Map<Int, Int>, edited: Map<Int, Int>): List<EepromDiffItem> {
        return EepromCatalog.registers.mapNotNull { def ->
            val old = original[def.address] ?: return@mapNotNull null
            val neu = edited[def.address] ?: return@mapNotNull null
            if (old == neu) return@mapNotNull null
            EepromDiffItem(
                address = def.address,
                titleRu = def.titleRu,
                oldDisplay = EepromCatalog.displayValue(def, old),
                newDisplay = EepromCatalog.displayValue(def, neu),
                unitRu = def.unitRu,
            )
        }
    }
}
