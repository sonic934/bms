package com.sonic934.jbdbms.protocol

data class EepromPreset(
    val id: String,
    val titleRu: String,
    val descriptionRu: String,
    val values: Map<Int, Int>,
)

object EepromPresets {
    val all: List<EepromPreset> = listOf(
        preset(
            id = "liion_standard",
            title = "Li-ion 3.7V Стандарт 2.8–4.20 В",
            description = "Обычные пороги для Li-ion 13S: 2.80–4.20 В на ячейку",
            cells = 13,
            fullMv = 4200,
            emptyMv = 2800,
            covp = 4250,
            covpRel = 4150,
            cuvp = 2800,
            cuvpRel = 3000,
            soc = intArrayOf(4050, 3920, 3800, 3650),
            balanceStart = 3900,
        ),
        preset(
            id = "liion_gentle",
            title = "Li-ion 3.7V Щадящий 3.0–4.15 В",
            description = "Более узкое окно для увеличения ресурса батареи",
            cells = 13,
            fullMv = 4150,
            emptyMv = 3000,
            covp = 4200,
            covpRel = 4100,
            cuvp = 3000,
            cuvpRel = 3200,
            soc = intArrayOf(4000, 3900, 3800, 3700),
            balanceStart = 3900,
        ),
        preset(
            id = "lifepo4",
            title = "LiFePO4 3.2V 2.5–3.65 В",
            description = "Пороги для литий-железо-фосфатных ячеек",
            cells = 13,
            fullMv = 3650,
            emptyMv = 2500,
            covp = 3700,
            covpRel = 3550,
            cuvp = 2500,
            cuvpRel = 2800,
            soc = intArrayOf(3400, 3320, 3280, 3220),
            balanceStart = 3400,
            packScale = 3.2,
        ),
    )

    fun byId(id: String): EepromPreset? = all.find { it.id == id }

    fun applyTo(base: Map<Int, Int>, preset: EepromPreset): Map<Int, Int> {
        val merged = base.toMutableMap()
        preset.values.forEach { (addr, value) ->
            if (merged.containsKey(addr) || EepromCatalog.byAddress.containsKey(addr)) {
                merged[addr] = value
            }
        }
        return merged
    }

    private fun preset(
        id: String,
        title: String,
        description: String,
        cells: Int,
        fullMv: Int,
        emptyMv: Int,
        covp: Int,
        covpRel: Int,
        cuvp: Int,
        cuvpRel: Int,
        soc: IntArray,
        balanceStart: Int,
        packScale: Double = 3.7,
    ): EepromPreset {
        val packOv = ((covp * cells) / 10.0).toInt()
        val packOvRel = ((covpRel * cells) / 10.0).toInt()
        val packUv = ((cuvp * cells) / 10.0).toInt()
        val packUvRel = ((cuvpRel * cells) / 10.0).toInt()
        val values = mapOf(
            0x12 to fullMv,
            0x13 to emptyMv,
            0x24 to covp,
            0x25 to covpRel,
            0x26 to cuvp,
            0x27 to cuvpRel,
            0x20 to packOv,
            0x21 to packOvRel,
            0x22 to packUv,
            0x23 to packUvRel,
            0x2A to balanceStart,
            0x32 to soc[0],
            0x33 to soc[1],
            0x34 to soc[2],
            0x35 to soc[3],
            0x36 to (covp + 50).coerceAtMost(4500),
            0x37 to (cuvp - 200).coerceAtLeast(1800),
        )
        return EepromPreset(id, title, description + " Номинал пакета около ${"%.1f".format(packScale * cells)} В.", values)
    }
}

object EepromStrings {
    const val REG_BT_NAME = 0xA1
    const val REG_BARCODE = 0xA2

    fun decode(payload: ByteArray): String {
        if (payload.isEmpty()) return ""
        val declared = payload[0].toInt() and 0xFF
        val bytes = if (declared in 1 until payload.size && declared == payload.size - 1) {
            payload.copyOfRange(1, payload.size)
        } else {
            payload
        }
        return bytes.toString(Charsets.US_ASCII).trim { it <= ' ' || it == '\u0000' }
    }

    fun encode(text: String): ByteArray {
        val ascii = text.trim().take(31).toByteArray(Charsets.US_ASCII)
        return byteArrayOf(ascii.size.toByte()) + ascii
    }
}
