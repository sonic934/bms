package com.sonic934.jbdbms.data

import android.content.Context
import com.sonic934.jbdbms.analytics.CellSnapshot
import com.sonic934.jbdbms.analytics.CellSnapshotCodec
import com.sonic934.jbdbms.analytics.CellSnapshotRetention
import java.io.File

class CellSnapshotStore(context: Context) {
    private val dir = File(context.applicationContext.filesDir, "cell-divergence").apply { mkdirs() }

    fun load(mac: String): List<CellSnapshot> {
        val file = fileFor(mac)
        if (!file.exists()) return emptyList()
        return try {
            CellSnapshotCodec.fromJson(file.readText()).second
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun record(mac: String, snapshot: CellSnapshot, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (mac.isBlank() || snapshot.cellsMv.isEmpty()) return false
        val current = load(mac)
        val previous = current.lastOrNull()
        if (!CellSnapshotRetention.shouldRecord(previous, snapshot)) return false
        val next = CellSnapshotRetention.compact(current + snapshot, nowMs)
        write(mac, next)
        return true
    }

    fun replace(mac: String, samples: List<CellSnapshot>, nowMs: Long = System.currentTimeMillis()) {
        write(mac, CellSnapshotRetention.compact(samples, nowMs))
    }

    fun clear(mac: String) {
        fileFor(mac).delete()
    }

    private fun write(mac: String, samples: List<CellSnapshot>) {
        fileFor(mac).writeText(CellSnapshotCodec.toJson(mac, samples))
    }

    private fun fileFor(mac: String): File {
        val safe = mac.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "unknown" }
        return File(dir, "$safe.json")
    }
}

data class LiveCellTelemetry(
    val mac: String,
    val snapshot: CellSnapshot,
)

object CellTelemetryHub {
    @Volatile
    var latest: LiveCellTelemetry? = null
}
