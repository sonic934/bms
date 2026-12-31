package com.sonic934.jbdbms.ui.history

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.sonic934.jbdbms.history.ProtectionSnapshot
import com.sonic934.jbdbms.history.journalDetailLine
import com.sonic934.jbdbms.history.journalSummaryLine
import com.sonic934.jbdbms.map.OsmTiles
import com.sonic934.jbdbms.map.TileCache
import com.sonic934.jbdbms.trip.SavedTrack
import com.sonic934.jbdbms.ui.BmsUiState
import com.sonic934.jbdbms.ui.BmsViewModel
import com.sonic934.jbdbms.ui.components.AmberButton
import com.sonic934.jbdbms.ui.components.GhostButton
import com.sonic934.jbdbms.ui.components.ObsidianCard
import com.sonic934.jbdbms.ui.theme.LocalBmsPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(viewModel: BmsViewModel, state: BmsUiState) {
    val palette = LocalBmsPalette.current
    Column(Modifier.fillMaxSize().background(palette.background).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("История", color = palette.text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Графики", "Треки", "Защиты", "Ячейки").forEachIndexed { index, label ->
                val selected = state.historyTab == index
                Text(
                    label,
                    color = if (selected) palette.onAmber else palette.text,
                    modifier = Modifier.background(if (selected) palette.amber else palette.card, RoundedCornerShape(16.dp)).clickable { viewModel.setHistoryTab(index) }.padding(horizontal = 12.dp, vertical = 8.dp),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (state.historyTab) {
                0 -> ChartsPane(viewModel, state)
                1 -> TracksPane(viewModel, state)
                2 -> ProtectionsPane(viewModel, state)
                else -> CellDivergencePane(viewModel, state)
            }
        }
    }

    val selectedProt = state.protections.find { it.timestampMs == state.selectedProtectionTs }
    if (selectedProt != null) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.selectProtection(null) },
            containerColor = palette.card,
            contentColor = palette.text,
        ) {
            ProtectionDetail(selectedProt)
        }
    }
}

@Composable
private fun ChartsPane(viewModel: BmsViewModel, state: BmsUiState) {
    val palette = LocalBmsPalette.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(60_000L to "1м", 300_000L to "5м", 900_000L to "15м", Long.MAX_VALUE / 4 to "Всё").forEach { (ms, label) ->
                Text(
                    label,
                    color = if (state.chartWindowMs == ms) palette.onAmber else palette.text,
                    modifier = Modifier.background(if (state.chartWindowMs == ms) palette.amber else palette.card, RoundedCornerShape(12.dp)).clickable { viewModel.setChartWindow(ms) }.padding(8.dp),
                )
            }
        }
        if (state.chartSamples.size < 2) {
            Text("Пока нет точек графика. Подключите BMS или включите демо-режим на вкладке Монитор.", color = palette.muted)
        }
        Chart("Напряжение, В", state.chartSamples.map { it.voltageV.toFloat() }, palette.emerald)
        Chart("Ток, А", state.chartSamples.map { it.currentA.toFloat() }, palette.blue)
        Chart("Мощность, Вт", state.chartSamples.map { it.powerW.toFloat() }, palette.amber)
        Chart("ΔV, мВ", state.chartSamples.map { it.deltaMv.toFloat() }, palette.orange)
        Chart("NTC, °C", state.chartSamples.map { it.temperaturesC.firstOrNull()?.toFloat() ?: 0f }, palette.cyan)
    }
}

@Composable
private fun Chart(title: String, values: List<Float>, color: Color) {
    val palette = LocalBmsPalette.current
    ObsidianCard(Modifier.fillMaxWidth()) {
        Text(title, color = palette.text, fontWeight = FontWeight.SemiBold)
        val last = values.lastOrNull()
        if (last != null) Text("%.2f".format(last).replace('.', ','), color = palette.muted)
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            if (values.size < 2) return@Canvas
            val min = values.min()
            val max = values.max()
            val span = (max - min).takeIf { it > 0.01f } ?: 1f
            val path = Path()
            val fill = Path()
            values.forEachIndexed { i, v ->
                val x = size.width * i / (values.size - 1)
                val y = size.height - ((v - min) / span) * size.height
                if (i == 0) {
                    path.moveTo(x, y); fill.moveTo(x, size.height); fill.lineTo(x, y)
                } else {
                    path.lineTo(x, y); fill.lineTo(x, y)
                }
            }
            fill.lineTo(size.width, size.height); fill.close()
            drawPath(fill, color.copy(alpha = 0.18f))
            drawPath(path, color, style = Stroke(4f))
        }
        if (values.size >= 2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("мин %.2f".format(values.min()).replace('.', ','), color = palette.faint, fontSize = 11.sp)
                Text("макс %.2f".format(values.max()).replace('.', ','), color = palette.faint, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun TracksPane(viewModel: BmsViewModel, state: BmsUiState) {
    val palette = LocalBmsPalette.current
    val selected = state.selectedTrack
    if (selected != null) {
        TrackMap(viewModel, state, selected)
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.tracks.isEmpty()) Text("Сохранённых треков пока нет. Запишите поездку на вкладке Монитор → Режим поездки.", color = palette.muted)
        state.tracks.forEach { track ->
            ObsidianCard(Modifier.fillMaxWidth().clickable { viewModel.selectTrack(track) }) {
                Text(SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(track.startedAtMs)), color = palette.text, fontWeight = FontWeight.Bold)
                Text("%.2f км · ср. %.1f · макс %.1f км/ч".format(track.distanceKm, track.avgSpeedKmh, track.maxSpeedKmh), color = palette.text)
                Text("%d мин · %.1f Вт·ч/км · ${track.points.size} т.".format(track.durationSec / 60, track.whPerKm), color = palette.muted)
                GhostButton("Удалить трек", Modifier.fillMaxWidth()) { viewModel.deleteTrack(track.id) }
            }
        }
    }
}

@Composable
private fun TrackMap(viewModel: BmsViewModel, state: BmsUiState, track: SavedTrack) {
    val palette = LocalBmsPalette.current
    val context = LocalContext.current
    val cache = remember { TileCache(context) }
    var zoom by remember { mutableIntStateOf(14) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val center = track.points.getOrNull(track.points.size / 2)
    var tiles by remember { mutableStateOf(emptyMap<String, androidx.compose.ui.graphics.ImageBitmap>()) }
    var tileError by remember { mutableStateOf<String?>(null) }
    val panKeyX = (pan.x / 64f).roundToInt()
    val panKeyY = (pan.y / 64f).roundToInt()
    LaunchedEffect(track.id, zoom, state.mapDark, panKeyX, panKeyY) {
        val lat = center?.lat ?: 55.75
        val lon = center?.lon ?: 37.61
        val loaded = withContext(Dispatchers.IO) {
            OsmTiles.visibleTiles(lat, lon, zoom, 900, 900).mapNotNull { tile ->
                cache.get(tile, state.mapDark)?.let { tile.cacheKey(state.mapDark) to it.asImageBitmap() }
            }.toMap()
        }
        tiles = loaded
        tileError = if (loaded.isEmpty()) "Не удалось загрузить тайлы карты. Проверьте интернет." else null
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AmberButton("Назад") { viewModel.selectTrack(null) }
            AmberButton(if (state.mapDark) "Светлая карта" else "Тёмная карта") { viewModel.setMapDark(!state.mapDark) }
        }
        AmberButton(if (state.routeColorByPower) "Цвет: мощность" else "Цвет: скорость") { viewModel.setRouteColorByPower(!state.routeColorByPower) }
        if (tileError != null) Text(tileError!!, color = palette.amber)
        if (track.points.isEmpty()) Text("В треке нет GPS-точек.", color = palette.muted)
        Canvas(
            Modifier.fillMaxWidth().height(320.dp).background(palette.mapBg).pointerInput(Unit) {
                detectTransformGestures { _, panChange, zoomChange, _ ->
                    pan += panChange
                    if (zoomChange > 1.05f) zoom = (zoom + 1).coerceAtMost(18)
                    if (zoomChange < 0.95f) zoom = (zoom - 1).coerceAtLeast(3)
                }
            },
        ) {
            val lat0 = center?.lat ?: 55.75
            val lon0 = center?.lon ?: 37.61
            val cx = OsmTiles.lonToTileX(lon0, zoom)
            val cy = OsmTiles.latToTileY(lat0, zoom)
            tiles.forEach { (key, image) ->
                val parts = key.split('_')
                if (parts.size == 4) {
                    val tx = parts[2].toInt()
                    val ty = parts[3].toInt()
                    val x = ((tx - cx) * OsmTiles.TILE_SIZE + size.width / 2 + pan.x).toInt()
                    val y = ((ty - cy) * OsmTiles.TILE_SIZE + size.height / 2 + pan.y).toInt()
                    drawImage(image, dstOffset = IntOffset(x, y), dstSize = IntSize(OsmTiles.TILE_SIZE, OsmTiles.TILE_SIZE))
                }
            }
            if (track.points.size >= 2) {
                for (i in 1 until track.points.size) {
                    val a = track.points[i - 1]
                    val b = track.points[i]
                    val ax = ((OsmTiles.lonToTileX(a.lon, zoom) - cx) * OsmTiles.TILE_SIZE + size.width / 2 + pan.x).toFloat()
                    val ay = ((OsmTiles.latToTileY(a.lat, zoom) - cy) * OsmTiles.TILE_SIZE + size.height / 2 + pan.y).toFloat()
                    val bx = ((OsmTiles.lonToTileX(b.lon, zoom) - cx) * OsmTiles.TILE_SIZE + size.width / 2 + pan.x).toFloat()
                    val by = ((OsmTiles.latToTileY(b.lat, zoom) - cy) * OsmTiles.TILE_SIZE + size.height / 2 + pan.y).toFloat()
                    val metric = if (state.routeColorByPower) kotlin.math.abs(b.powerW) else b.speedKmh
                    val color = if (metric > 25) palette.coral else if (metric > 12) palette.amber else palette.emerald
                    drawLine(color, Offset(ax, ay), Offset(bx, by), strokeWidth = 6f)
                }
            }
            val mpp = OsmTiles.metersPerPixel(lat0, zoom)
            val barMeters = if (mpp * 80 < 1000) 100 else 500
            val barPx = (barMeters / mpp).toFloat()
            drawLine(palette.mapScale, Offset(16f, size.height - 20f), Offset(16f + barPx, size.height - 20f), 4f)
        }
        Text("Масштаб: ${if (OsmTiles.metersPerPixel(center?.lat ?: 55.75, zoom) * 80 < 1000) "100 м" else "500 м"}", color = palette.muted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AmberButton("+") { zoom = (zoom + 1).coerceAtMost(18) }
            AmberButton("−") { zoom = (zoom - 1).coerceAtLeast(3) }
            AmberButton("По центру") { pan = Offset.Zero }
            AmberButton("GPX") {
                val file = viewModel.exportTrackGpx(track)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "application/gpx+xml"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(share, "Экспорт GPX"))
            }
        }
        GhostButton("Удалить трек", Modifier.fillMaxWidth()) { viewModel.deleteTrack(track.id) }
    }
}

@Composable
private fun ProtectionsPane(viewModel: BmsViewModel, state: BmsUiState) {
    val palette = LocalBmsPalette.current
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AmberButton("Экспорт") {
                val text = viewModel.exportProtections()
                if (text.isBlank()) {
                    viewModel.showUserError("Журнал защит пуст — экспортировать нечего")
                    return@AmberButton
                }
                val file = java.io.File(context.cacheDir, "protections.txt")
                file.writeText(text)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(share, "Экспорт защит"))
            }
            AmberButton("Очистить", onClick = viewModel::clearProtections)
        }
        if (state.protections.isEmpty()) Text("Срабатываний защит пока нет.", color = palette.muted)
        state.protections.forEach { item ->
            ObsidianCard(Modifier.fillMaxWidth().clickable { viewModel.selectProtection(item.timestampMs) }) {
                Text(item.labels.joinToString().ifBlank { "Защита 0x%04X".format(item.flagsRaw) }, color = palette.coral, fontWeight = FontWeight.Bold)
                Text(SimpleDateFormat("dd.MM HH:mm:ss", Locale.getDefault()).format(Date(item.timestampMs)), color = palette.text)
                Text(item.journalSummaryLine(), color = palette.text)
                Text("Ячейки: ${item.cellsMv.joinToString()}", color = palette.muted, fontSize = 12.sp)
                Text(item.durationMs?.let { "Длительность ${it / 1000} с" } ?: "Ещё активна", color = palette.amber)
            }
        }
    }
}

@Composable
private fun ProtectionDetail(item: ProtectionSnapshot) {
    val palette = LocalBmsPalette.current
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Срабатывание защиты", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = palette.text)
        Text(item.labels.joinToString().ifBlank { "Защита 0x%04X".format(item.flagsRaw) }, color = palette.text)
        Text(SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.getDefault()).format(Date(item.timestampMs)), color = palette.text)
        Text(item.journalDetailLine(), color = palette.text)
        Text("Температуры: ${item.temperaturesC.joinToString { "%.1f °C".format(it) }}", color = palette.text)
        Text("Ячейки, мВ:", color = palette.text)
        item.cellsMv.forEachIndexed { i, mv -> Text("${i + 1}: $mv", color = palette.text) }
        Text(item.durationMs?.let { "Длительность ${it / 1000} с" } ?: "Ещё активна", color = palette.text)
    }
}
