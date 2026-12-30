package com.sonic934.jbdbms.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtectionJournalCrashTest {
    private fun sample(
        soc: Int = 71,
        labels: List<String> = listOf("Недонапряжение ячейки"),
        cells: List<Int> = listOf(3785, 3782),
        temps: List<Double> = listOf(21.2),
        cleared: Long? = 4_000L,
    ) = ProtectionSnapshot(
        timestampMs = 1_000L,
        flagsRaw = 0x0002,
        labels = labels,
        voltageV = 49.21,
        currentA = -1.5,
        soc = soc,
        temperaturesC = temps,
        cellsMv = cells,
        clearedAtMs = cleared,
    )

    @Test
    fun journalLinesEscapePercentAndDoNotThrow() {
        val item = sample(soc = 71)
        val summary = item.journalSummaryLine()
        val detail = item.journalDetailLine()
        assertTrue(summary.contains("SOC 71%"))
        assertTrue(detail.contains("SOC 71%"))
        assertFalse(summary.contains("SOC 71%%"))
        assertTrue(summary.startsWith("U "))
        assertTrue(detail.startsWith("Напряжение "))
    }

    @Test
    fun oldBrokenFormatWouldThrowOnTrailingPercent() {
        val broken = "U %.2f В  I %+.2f А  SOC 71%"
        val thrown = runCatching { broken.format(49.21, -1.5) }.exceptionOrNull()
        assertTrue(thrown is java.util.UnknownFormatConversionException || thrown is java.util.MissingFormatArgumentException)
    }

    @Test
    fun parseV21JournalWithMissingOptionalFields() {
        val json = """
            [
              {
                "ts": 1700000000000,
                "flags": 2,
                "labels": ["Недонапряжение ячейки"],
                "v": 49.2,
                "a": 0.0,
                "soc": 71,
                "temps": [21.2],
                "cells": [3785, 3782]
              },
              {
                "ts": 1700000001000,
                "flags": 4096,
                "labels": [],
                "v": 49.1,
                "a": 0,
                "soc": 70,
                "cleared": null
              }
            ]
        """.trimIndent()
        val items = ProtectionJson.parseAll(json)
        assertEquals(2, items.size)
        assertEquals(1700000001000, items[0].timestampMs)
        assertTrue(items[0].labels.isEmpty())
        assertTrue(items[0].cellsMv.isEmpty())
        assertEquals(null, items[0].clearedAtMs)
        assertEquals(listOf(3785, 3782), items[1].cellsMv)
        assertTrue(items[1].journalSummaryLine().contains("SOC 71%"))
    }

    @Test
    fun parseSkipsCorruptItemsAndKeepsValidOnes() {
        val json = """
            [
              {"flags": 1},
              {
                "ts": "1700000002000",
                "flags": "1",
                "labels": "Перенапряжение ячейки",
                "v": "50,10",
                "a": "-0,4",
                "soc": "80",
                "temps": [null, 22.5],
                "cells": [null, "3810", 3808],
                "cleared": 1700000005000
              }
            ]
        """.trimIndent()
        val items = ProtectionJson.parseAll(json)
        assertEquals(1, items.size)
        assertEquals(listOf("Перенапряжение ячейки"), items[0].labels)
        assertEquals(listOf(3810, 3808), items[0].cellsMv)
        assertEquals(listOf(22.5), items[0].temperaturesC)
        assertEquals(3000L, items[0].durationMs)
        assertTrue(items[0].journalDetailLine().contains("SOC 80%"))
    }

    @Test
    fun roundTripKeepsSnapshotFields() {
        val original = sample()
        val restored = ProtectionJson.parseAll(ProtectionJson.toJson(listOf(original))).single()
        assertEquals(original, restored)
        assertEquals(3000L, restored.durationMs)
    }
}
