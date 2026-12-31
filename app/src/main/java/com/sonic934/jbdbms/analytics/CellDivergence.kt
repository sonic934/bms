package com.sonic934.jbdbms.analytics

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class CellSnapshot(
    val timestampMs: Long,
    val currentA: Double,
    val socPercent: Int,
    val temperatureC: Double,
    val cellsMv: IntArray,
) {
    val cellCount: Int get() = cellsMv.size
    val minMv: Int get() = cellsMv.minOrNull() ?: 0
    val maxMv: Int get() = cellsMv.maxOrNull() ?: 0
    val deltaMv: Int get() = maxMv - minMv
    val avgMv: Double get() = if (cellsMv.isEmpty()) 0.0 else cellsMv.average()

    fun deviationMv(index: Int): Double {
        if (index !in cellsMv.indices) return 0.0
        return cellsMv[index] - avgMv
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CellSnapshot) return false
        return timestampMs == other.timestampMs &&
            currentA == other.currentA &&
            socPercent == other.socPercent &&
            temperatureC == other.temperatureC &&
            cellsMv.contentEquals(other.cellsMv)
    }

    override fun hashCode(): Int {
        var result = timestampMs.hashCode()
        result = 31 * result + currentA.hashCode()
        result = 31 * result + socPercent
        result = 31 * result + temperatureC.hashCode()
        result = 31 * result + cellsMv.contentHashCode()
        return result
    }
}

enum class PackRegime {
    REST,
    LOAD,
    CHARGE,
    OTHER,
}

data class CellRank(
    val index: Int,
    val restDeviationMv: Double,
    val loadSagMv: Double,
    val selfDischargeMvPerDay: Double,
    val restSamples: Int,
    val loadSamples: Int,
    val score: Double,
    val primaryIssue: String,
)

data class DivergenceHint(
    val cellIndex: Int?,
    val severity: Int,
    val textRu: String,
)

data class DivergenceReport(
    val sampleCount: Int,
    val restCount: Int,
    val loadCount: Int,
    val chargeCount: Int,
    val latestDeltaMv: Int,
    val restDeltaMv: Int?,
    val worstCellIndex: Int?,
    val ranks: List<CellRank>,
    val hints: List<DivergenceHint>,
    val deltaTrend: List<Pair<Long, Int>>,
    val restDeltaTrend: List<Pair<Long, Int>>,
)

object CellDivergenceThresholds {
    const val REST_ABS_CURRENT_A = 0.40
    const val LOAD_CURRENT_A = -1.0
    const val CHARGE_CURRENT_A = 0.40
    const val REST_WATCH_MV = 20
    const val REST_ALERT_DEFAULT_MV = 40
    const val CELL_REST_WATCH_MV = 15
    const val CELL_REST_HINT_MV = 25
    const val LOAD_SAG_HINT_MV = 30
    const val SELF_DISCHARGE_MV_PER_DAY = 8.0
    const val MIN_REST_SAMPLES = 4
    const val MIN_LOAD_SAMPLES = 3
    const val MIN_SELF_DISCHARGE_HOURS = 6.0
}

object CellDivergenceMath {
    fun regime(currentA: Double): PackRegime = when {
        abs(currentA) <= CellDivergenceThresholds.REST_ABS_CURRENT_A -> PackRegime.REST
        currentA <= CellDivergenceThresholds.LOAD_CURRENT_A -> PackRegime.LOAD
        currentA >= CellDivergenceThresholds.CHARGE_CURRENT_A -> PackRegime.CHARGE
        else -> PackRegime.OTHER
    }

    fun median(values: List<Double>): Double {
        if (values.isEmpty()) return Double.NaN
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 0) (sorted[mid - 1] + sorted[mid]) / 2.0 else sorted[mid]
    }

    fun formatMv(value: Double): String {
        val rounded = value.roundToInt()
        return if (rounded > 0) "+$rounded" else "$rounded"
    }

    fun formatAbsMv(value: Double): String = abs(value).roundToInt().toString()
}

object CellSnapshotRetention {
    const val MIN_INTERVAL_MS = 30_000L
    const val FORCE_INTERVAL_MS = 5_000L
    const val FINE_AGE_MS = 2L * 24 * 60 * 60 * 1000
    const val MID_AGE_MS = 14L * 24 * 60 * 60 * 1000
    const val MAX_AGE_MS = 90L * 24 * 60 * 60 * 1000
    const val MID_INTERVAL_MS = 5L * 60 * 1000
    const val COARSE_INTERVAL_MS = 60L * 60 * 1000
    const val MAX_SAMPLES = 10_000
    const val DELTA_CHANGE_MV = 8

    fun shouldRecord(previous: CellSnapshot?, next: CellSnapshot): Boolean {
        if (next.cellsMv.isEmpty()) return false
        if (previous == null) return true
        val dt = next.timestampMs - previous.timestampMs
        if (dt < FORCE_INTERVAL_MS) return false
        if (dt >= MIN_INTERVAL_MS) return true
        if (abs(next.deltaMv - previous.deltaMv) >= DELTA_CHANGE_MV) return true
        if (CellDivergenceMath.regime(next.currentA) != CellDivergenceMath.regime(previous.currentA)) return true
        return false
    }

    fun compact(samples: List<CellSnapshot>, nowMs: Long): List<CellSnapshot> {
        if (samples.isEmpty()) return emptyList()
        val kept = samples
            .filter { nowMs - it.timestampMs <= MAX_AGE_MS && it.cellsMv.isNotEmpty() }
            .sortedBy { it.timestampMs }
        if (kept.isEmpty()) return emptyList()
        val out = ArrayList<CellSnapshot>(kept.size)
        var lastKept: CellSnapshot? = null
        for (sample in kept) {
            val age = nowMs - sample.timestampMs
            val minGap = when {
                age <= FINE_AGE_MS -> MIN_INTERVAL_MS
                age <= MID_AGE_MS -> MID_INTERVAL_MS
                else -> COARSE_INTERVAL_MS
            }
            val prev = lastKept
            if (prev == null || sample.timestampMs - prev.timestampMs >= minGap) {
                out += sample
                lastKept = sample
            } else if (sample.deltaMv > prev.deltaMv) {
                out[out.lastIndex] = sample
                lastKept = sample
            }
        }
        return if (out.size <= MAX_SAMPLES) out else out.takeLast(MAX_SAMPLES)
    }
}

object CellSnapshotCodec {
    fun toJson(mac: String, samples: List<CellSnapshot>): String {
        val array = JSONArray()
        samples.forEach { sample ->
            val cells = JSONArray()
            sample.cellsMv.forEach { cells.put(it) }
            array.put(
                JSONArray()
                    .put(sample.timestampMs)
                    .put(sample.currentA)
                    .put(sample.socPercent)
                    .put(sample.temperatureC)
                    .put(cells),
            )
        }
        return JSONObject()
            .put("v", 1)
            .put("mac", mac)
            .put("samples", array)
            .toString()
    }

    fun fromJson(raw: String): Pair<String, List<CellSnapshot>> {
        val root = JSONObject(raw)
        val mac = root.optString("mac")
        val array = root.optJSONArray("samples") ?: JSONArray()
        val samples = buildList {
            for (i in 0 until array.length()) {
                val row = array.getJSONArray(i)
                val cellsJson = row.getJSONArray(4)
                val cells = IntArray(cellsJson.length()) { cellsJson.getInt(it) }
                add(
                    CellSnapshot(
                        timestampMs = row.getLong(0),
                        currentA = row.getDouble(1),
                        socPercent = row.getInt(2),
                        temperatureC = row.getDouble(3),
                        cellsMv = cells,
                    ),
                )
            }
        }
        return mac to samples
    }
}

object CellDivergenceCsv {
    fun header(): String =
        "time;mac;current_a;soc;temp_c;delta_mv;avg_mv;regime;cells_mv;dev_mv"

    fun row(mac: String, sample: CellSnapshot): String {
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(sample.timestampMs))
        val avg = sample.avgMv
        val cells = sample.cellsMv.joinToString(",")
        val dev = sample.cellsMv.joinToString(",") { mv -> (mv - avg).roundToInt().toString() }
        return listOf(
            ts,
            mac,
            "%.3f".format(Locale.US, sample.currentA),
            sample.socPercent.toString(),
            "%.1f".format(Locale.US, sample.temperatureC),
            sample.deltaMv.toString(),
            "%.1f".format(Locale.US, avg),
            CellDivergenceMath.regime(sample.currentA).name.lowercase(Locale.US),
            cells,
            dev,
        ).joinToString(";")
    }

    fun export(mac: String, samples: List<CellSnapshot>): String =
        (listOf(header()) + samples.map { row(mac, it) }).joinToString("\n")
}

object CellDivergenceAnalyzer {
    fun analyze(samples: List<CellSnapshot>, nowMs: Long = System.currentTimeMillis()): DivergenceReport {
        val usable = samples.filter { it.cellsMv.size >= 2 }.sortedBy { it.timestampMs }
        if (usable.isEmpty()) {
            return DivergenceReport(
                sampleCount = 0,
                restCount = 0,
                loadCount = 0,
                chargeCount = 0,
                latestDeltaMv = 0,
                restDeltaMv = null,
                worstCellIndex = null,
                ranks = emptyList(),
                hints = listOf(
                    DivergenceHint(
                        cellIndex = null,
                        severity = 0,
                        textRu = "Пока мало снимков ячеек. Подключите BMS и оставьте приложение или фоновый сервис включённым — точки копятся сами.",
                    ),
                ),
                deltaTrend = emptyList(),
                restDeltaTrend = emptyList(),
            )
        }

        val cellCount = usable.maxOf { it.cellsMv.size }
        val rest = usable.filter { CellDivergenceMath.regime(it.currentA) == PackRegime.REST && it.cellsMv.size == cellCount }
        val load = usable.filter { CellDivergenceMath.regime(it.currentA) == PackRegime.LOAD && it.cellsMv.size == cellCount }
        val charge = usable.filter { CellDivergenceMath.regime(it.currentA) == PackRegime.CHARGE }
        val latest = usable.last()
        val restDelta = rest.lastOrNull()?.deltaMv ?: rest.map { it.deltaMv }.let { if (it.isEmpty()) null else CellDivergenceMath.median(it.map { v -> v.toDouble() }).roundToInt() }

        val ranks = (0 until cellCount).map { index ->
            rankCell(index, rest, load, usable)
        }.sortedByDescending { it.score }

        val hints = buildHints(ranks, rest, restDelta, usable)
        val worst = ranks.firstOrNull()?.takeIf { it.score >= 12.0 }?.index

        return DivergenceReport(
            sampleCount = usable.size,
            restCount = rest.size,
            loadCount = load.size,
            chargeCount = charge.size,
            latestDeltaMv = latest.deltaMv,
            restDeltaMv = restDelta,
            worstCellIndex = worst,
            ranks = ranks,
            hints = hints,
            deltaTrend = downsampleTrend(usable.map { it.timestampMs to it.deltaMv }, 180),
            restDeltaTrend = downsampleTrend(rest.map { it.timestampMs to it.deltaMv }, 180),
        )
    }

    fun deviationSeries(samples: List<CellSnapshot>, cellIndex: Int, restOnly: Boolean): List<Pair<Long, Float>> {
        return samples
            .filter { cellIndex in it.cellsMv.indices }
            .filter { !restOnly || CellDivergenceMath.regime(it.currentA) == PackRegime.REST }
            .map { it.timestampMs to it.deviationMv(cellIndex).toFloat() }
            .let { downsampleTrend(it.map { p -> p.first to p.second.roundToInt() }, 180).map { it.first to it.second.toFloat() } }
    }

    private fun rankCell(
        index: Int,
        rest: List<CellSnapshot>,
        load: List<CellSnapshot>,
        all: List<CellSnapshot>,
    ): CellRank {
        val restDevs = rest.map { it.deviationMv(index) }
        val loadDevs = load.map { it.deviationMv(index) }
        val restDev = if (restDevs.isEmpty()) Double.NaN else CellDivergenceMath.median(restDevs)
        val loadDev = if (loadDevs.isEmpty()) Double.NaN else CellDivergenceMath.median(loadDevs)
        val sag = if (restDev.isNaN() || loadDev.isNaN()) 0.0 else restDev - loadDev
        val selfDischarge = estimateSelfDischarge(index, rest, all)
        val restAbs = if (restDev.isNaN()) 0.0 else abs(restDev)
        val score = restAbs + max(0.0, sag) * 0.85 + max(0.0, selfDischarge) * 2.2
        val issue = when {
            selfDischarge >= CellDivergenceThresholds.SELF_DISCHARGE_MV_PER_DAY -> "саморазряд"
            sag >= CellDivergenceThresholds.LOAD_SAG_HINT_MV -> "просадка"
            restAbs >= CellDivergenceThresholds.CELL_REST_WATCH_MV -> "покой"
            else -> "норма"
        }
        return CellRank(
            index = index,
            restDeviationMv = restDev,
            loadSagMv = sag,
            selfDischargeMvPerDay = selfDischarge,
            restSamples = restDevs.size,
            loadSamples = loadDevs.size,
            score = score,
            primaryIssue = issue,
        )
    }

    private fun estimateSelfDischarge(index: Int, rest: List<CellSnapshot>, all: List<CellSnapshot>): Double {
        if (rest.size < CellDivergenceThresholds.MIN_REST_SAMPLES) return 0.0
        val afterCharge = restAfterCharge(rest, all)
        val series = if (afterCharge.size >= CellDivergenceThresholds.MIN_REST_SAMPLES) afterCharge else rest
        val spanMs = series.last().timestampMs - series.first().timestampMs
        val hours = spanMs / 3_600_000.0
        if (hours < CellDivergenceThresholds.MIN_SELF_DISCHARGE_HOURS) return 0.0
        val first = series.take(max(2, series.size / 5))
        val last = series.takeLast(max(2, series.size / 5))
        val firstCell = first.map { it.cellsMv[index].toDouble() }.average()
        val lastCell = last.map { it.cellsMv[index].toDouble() }.average()
        val firstAvg = first.map { it.avgMv }.average()
        val lastAvg = last.map { it.avgMv }.average()
        val cellDrop = firstCell - lastCell
        val packDrop = firstAvg - lastAvg
        val extra = cellDrop - packDrop
        val days = hours / 24.0
        return extra / days
    }

    private fun restAfterCharge(rest: List<CellSnapshot>, all: List<CellSnapshot>): List<CellSnapshot> {
        val lastCharge = all.lastOrNull { CellDivergenceMath.regime(it.currentA) == PackRegime.CHARGE } ?: return emptyList()
        return rest.filter { it.timestampMs >= lastCharge.timestampMs }
    }

    private fun buildHints(
        ranks: List<CellRank>,
        rest: List<CellSnapshot>,
        restDelta: Int?,
        all: List<CellSnapshot>,
    ): List<DivergenceHint> {
        val hints = mutableListOf<DivergenceHint>()
        if (rest.size < CellDivergenceThresholds.MIN_REST_SAMPLES) {
            hints += DivergenceHint(
                null,
                0,
                "Для оценки саморазряда мало точек покоя. Оставьте батарею без нагрузки хотя бы на несколько часов.",
            )
        }
        if (restDelta != null && restDelta >= CellDivergenceThresholds.REST_ALERT_DEFAULT_MV) {
            hints += DivergenceHint(
                null,
                2,
                "В покое разброс ячеек ${restDelta} мВ — выше обычного для Li-ion. Имеет смысл проверить слабые параллели и саморазряд.",
            )
        } else if (restDelta != null && restDelta >= CellDivergenceThresholds.REST_WATCH_MV) {
            hints += DivergenceHint(
                null,
                1,
                "В покое разброс ячеек ${restDelta} мВ. Для собранной Li-ion батареи это уже повод наблюдать, какая группа уходит.",
            )
        }

        ranks.take(4).forEach { rank ->
            val n = rank.index + 1
            if (!rank.restDeviationMv.isNaN() && rank.restSamples >= CellDivergenceThresholds.MIN_REST_SAMPLES) {
                val dev = rank.restDeviationMv
                if (dev <= -CellDivergenceThresholds.CELL_REST_HINT_MV) {
                    hints += DivergenceHint(
                        rank.index,
                        2,
                        "Группа $n стабильно ниже среднего на ${CellDivergenceMath.formatAbsMv(dev)} мВ в покое — возможен повышенный саморазряд или слабая параллель",
                    )
                } else if (dev <= -CellDivergenceThresholds.CELL_REST_WATCH_MV) {
                    hints += DivergenceHint(
                        rank.index,
                        1,
                        "Группа $n держится ниже среднего на ${CellDivergenceMath.formatAbsMv(dev)} мВ в покое — стоит понаблюдать несколько дней.",
                    )
                } else if (dev >= CellDivergenceThresholds.CELL_REST_HINT_MV) {
                    hints += DivergenceHint(
                        rank.index,
                        1,
                        "Группа $n стабильно выше среднего на ${CellDivergenceMath.formatAbsMv(dev)} мВ в покое — проверьте балансировку и контакт этой параллели.",
                    )
                }
            }
            if (rank.loadSamples >= CellDivergenceThresholds.MIN_LOAD_SAMPLES && rank.loadSagMv >= CellDivergenceThresholds.LOAD_SAG_HINT_MV) {
                hints += DivergenceHint(
                    rank.index,
                    2,
                    "Группа $n сильнее проседает под нагрузкой ещё на ${CellDivergenceMath.formatAbsMv(rank.loadSagMv)} мВ — возможно повышенное сопротивление или слабый контакт.",
                )
            }
            if (rank.selfDischargeMvPerDay >= CellDivergenceThresholds.SELF_DISCHARGE_MV_PER_DAY) {
                hints += DivergenceHint(
                    rank.index,
                    2,
                    "Группа $n в покое теряет примерно ${"%.0f".format(rank.selfDischargeMvPerDay)} мВ/сутки быстрее остальных — похоже на саморазряд.",
                )
            }
        }

        if (hints.none { it.severity > 0 } && rest.size >= CellDivergenceThresholds.MIN_REST_SAMPLES) {
            hints += DivergenceHint(
                null,
                0,
                "По накопленным точкам ячейки держатся ровно. Продолжайте смотреть тренд ΔV в покое после поездок и ночного простоя.",
            )
        }
        if (all.isNotEmpty() && rest.isEmpty()) {
            hints += DivergenceHint(
                null,
                0,
                "Пока нет снимков в покое. Оценка саморазряда появится, когда ток будет около нуля.",
            )
        }
        return hints.distinctBy { it.textRu }.sortedByDescending { it.severity }
    }

    private fun <T : Number> downsampleTrend(points: List<Pair<Long, T>>, maxPoints: Int): List<Pair<Long, Int>> {
        if (points.size <= maxPoints) return points.map { it.first to it.second.toInt() }
        val step = points.size.toDouble() / maxPoints
        return (0 until maxPoints).map { i ->
            val idx = min(points.lastIndex, (i * step).toInt())
            points[idx].first to points[idx].second.toInt()
        }
    }
}

object DemoDivergenceSeed {
    fun snapshots(nowMs: Long, cellCount: Int = 13, days: Int = 8): List<CellSnapshot> {
        val out = mutableListOf<CellSnapshot>()
        val start = nowMs - days * 24L * 60 * 60 * 1000
        var t = start
        var base = 3920
        while (t <= nowMs) {
            val hour = ((t - start) / 3_600_000L).toInt()
            val dayHour = hour % 24
            val current = when (dayHour) {
                in 8..9 -> 4.8
                in 18..19 -> -12.5
                in 20..21 -> -6.2
                else -> 0.05
            }
            val soc = (78 - hour / 8).coerceIn(28, 92)
            val cells = IntArray(cellCount) { i ->
                val drift = when (i) {
                    6 -> -18 - hour / 10
                    2 -> 8
                    10 -> -6
                    else -> ((i * 3) % 7) - 3
                }
                val sag = if (current < -1.0) {
                    when (i) {
                        6 -> -34
                        10 -> -16
                        else -> -8 - (i % 3)
                    }
                } else 0
                (base + drift + sag).coerceIn(3200, 4200)
            }
            val temp = 22.0 + (dayHour % 5) * 0.4
            out += CellSnapshot(t, current, soc, temp, cells)
            t += 30L * 60 * 1000
            if (current < 0) base = (base - 2).coerceAtLeast(3450)
            if (current > 0) base = (base + 3).coerceAtMost(4100)
        }
        return CellSnapshotRetention.compact(out, nowMs)
    }
}
