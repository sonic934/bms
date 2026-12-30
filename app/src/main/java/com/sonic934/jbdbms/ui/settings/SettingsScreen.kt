package com.sonic934.jbdbms.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sonic934.jbdbms.protocol.ConfigFlags
import com.sonic934.jbdbms.protocol.EepromCatalog
import com.sonic934.jbdbms.protocol.EepromGroup
import com.sonic934.jbdbms.protocol.EepromPresets
import com.sonic934.jbdbms.protocol.EepromValueKind
import com.sonic934.jbdbms.protocol.HardwareProtection
import com.sonic934.jbdbms.ui.BmsUiState
import com.sonic934.jbdbms.ui.BmsViewModel
import com.sonic934.jbdbms.ui.theme.LocalBmsPalette

@Composable
fun SettingsScreen(viewModel: BmsViewModel, state: BmsUiState) {
    var showDiff by remember { mutableStateOf(false) }
    var hwWarning by remember { mutableStateOf(false) }
    val fieldErrors = remember { mutableStateMapOf<Int, String>() }
    var profileName by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) viewModel.writeUriText(uri, viewModel.exportEepromJson())
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importEepromJson(viewModel.readUriText(uri))
    }

    val palette = LocalBmsPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Параметры", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Чтение и запись EEPROM Jiabaida. Перед записью показывается список изменений.")

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!state.connected) {
                    Text("Нет связи с BMS. Подключитесь или включите демо-режим, иначе чтение и запись EEPROM недоступны.")
                    OutlinedButton(onClick = viewModel::connectDemo) { Text("Включить демо-режим") }
                }
                Button(
                    onClick = {
                        if (!state.connected) viewModel.showNeedConnection("Чтение EEPROM")
                        else viewModel.readEeprom()
                    },
                    enabled = !state.eepromBusy,
                ) { Text("Прочитать все параметры") }
                if (state.eepromBusy) {
                    LinearProgressIndicator(progress = { state.eepromProgress }, modifier = Modifier.fillMaxWidth())
                }
                if (state.eepromMessage.isNotBlank()) Text(state.eepromMessage)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (state.eepromEdited.isEmpty() && state.eepromOriginal.isEmpty()) {
                                viewModel.showUserError("Сначала прочитайте EEPROM или импортируйте JSON")
                            } else {
                                exportLauncher.launch("jbd-eeprom.json")
                            }
                        },
                    ) { Text("Экспорт JSON") }
                    OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) }) {
                        Text("Импорт JSON")
                    }
                }
                Button(
                    onClick = {
                        when {
                            !state.connected -> viewModel.showNeedConnection("Запись EEPROM")
                            state.eepromOriginal.isEmpty() -> viewModel.showUserError("Сначала прочитайте EEPROM")
                            state.eepromBusy -> viewModel.showUserError("Дождитесь окончания текущей операции EEPROM")
                            else -> {
                                val diff = viewModel.currentDiff()
                                if (diff.isEmpty()) viewModel.showUserError("Изменений нет")
                                else if (diff.any { it.address == 0x38 || it.address == 0x39 }) hwWarning = true
                                else showDiff = true
                            }
                        }
                    },
                    enabled = !state.eepromBusy,
                ) { Text("Записать в EEPROM") }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Быстрые пресеты", fontWeight = FontWeight.Bold)
                Text("Пресет только заполняет редактор. Запись выполняется после просмотра изменений.")
                EepromPresets.all.forEach { preset ->
                    OutlinedButton(onClick = {
                        if (state.eepromEdited.isEmpty()) viewModel.showUserError("Сначала прочитайте EEPROM или импортируйте JSON")
                        else viewModel.applyPreset(preset.id)
                    }) {
                        Text(preset.titleRu)
                    }
                }
                OutlinedTextField(value = profileName, onValueChange = { profileName = it }, label = { Text("Имя профиля EEPROM") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { viewModel.saveProfile(profileName) }) { Text("Сохранить профиль") }
                }
                state.profiles.forEach { profile ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.loadProfile(profile.name) }) { Text("Загрузить ${profile.name}") }
                        OutlinedButton(onClick = { viewModel.deleteProfile(profile.name) }) { Text("Удалить") }
                    }
                }
                OutlinedTextField(value = state.btNameEdited, onValueChange = viewModel::setBtName, label = { Text("Имя Bluetooth / BMS") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = state.barcodeEdited, onValueChange = viewModel::setBarcode, label = { Text("Штрихкод") }, modifier = Modifier.fillMaxWidth())
            }
        }

        if (state.eepromEdited.isEmpty()) {
            Text("Параметры ещё не прочитаны.")
        } else {
            EepromGroup.entries.forEach { group ->
                val defs = EepromCatalog.registers.filter { it.group == group }
                if (defs.isEmpty()) return@forEach
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(group.titleRu, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        defs.forEach { def ->
                            val raw = state.eepromEdited[def.address] ?: return@forEach
                            when (def.kind) {
                                EepromValueKind.CONFIG_FLAGS -> ConfigEditor(raw) { viewModel.setEepromRaw(def.address, it) }
                                EepromValueKind.NTC_MASK -> NtcEditor(raw) { viewModel.setEepromRaw(def.address, it) }
                                else -> {
                                    var text by remember(def.address, raw) {
                                        mutableStateOf(EepromCatalog.editorValue(def, raw))
                                    }
                                    OutlinedTextField(
                                        value = text,
                                        onValueChange = {
                                            text = it
                                            val error = viewModel.updateEepromField(def.address, it)
                                            if (error == null) fieldErrors.remove(def.address) else fieldErrors[def.address] = error
                                        },
                                        label = { Text("${def.titleRu} (${def.unitRu})".trim()) },
                                        supportingText = {
                                            Text(fieldErrors[def.address] ?: def.descriptionRu)
                                        },
                                        isError = fieldErrors.containsKey(def.address),
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                    )
                                }
                            }
                        }
                        if (group == EepromGroup.HARDWARE) {
                            val r38 = state.eepromEdited[0x38]
                            val r39 = state.eepromEdited[0x39]
                            if (r38 != null && r39 != null) {
                                val hw = HardwareProtection.decode(r38, r39)
                                Text(hw.summaryRu(), style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Изменение аппаратных защит КЗ может привести к ложным срабатываниям или отсутствию защиты. Проверьте значения перед записью.",
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        if (group == EepromGroup.BALANCE) {
                            val flags = state.eepromEdited[0x2D] ?: 0
                            Text(
                                if (ConfigFlags.isSet(flags, ConfigFlags.CHARGE_BALANCE)) {
                                    "Режим балансировки: только при заряде"
                                } else {
                                    "Режим балансировки: всегда (если балансировка включена)"
                                },
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (hwWarning) {
        AlertDialog(
            onDismissRequest = { hwWarning = false },
            title = { Text("Аппаратные защиты") },
            text = { Text("Вы изменяете регистры КЗ/перегрузки 0x38 или 0x39. Неверные значения опасны для батареи и нагрузки. Продолжить к просмотру изменений?") },
            confirmButton = {
                TextButton(onClick = {
                    hwWarning = false
                    showDiff = true
                }) { Text("Продолжить") }
            },
            dismissButton = { TextButton(onClick = { hwWarning = false }) { Text("Отмена") } },
        )
    }

    if (showDiff) {
        val diff = viewModel.currentDiff()
        AlertDialog(
            onDismissRequest = { showDiff = false },
            title = { Text("Изменения перед записью") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (diff.isEmpty()) Text("Изменённых регистров нет.")
                    diff.forEach { item ->
                        Text("0x%02X  %s: %s → %s %s".format(item.address, item.titleRu, item.oldDisplay, item.newDisplay, item.unitRu))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiff = false
                        viewModel.writeEepromChanges()
                    },
                    enabled = diff.isNotEmpty(),
                ) { Text("Записать в EEPROM") }
            },
            dismissButton = { TextButton(onClick = { showDiff = false }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun ConfigEditor(raw: Int, onChange: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Флаги конфигурации", fontWeight = FontWeight.SemiBold)
        FlagSwitch("Переключатель", ConfigFlags.isSet(raw, ConfigFlags.SWITCH)) {
            onChange(ConfigFlags.withBit(raw, ConfigFlags.SWITCH, it))
        }
        FlagSwitch("SCRL", ConfigFlags.isSet(raw, ConfigFlags.SCRL)) {
            onChange(ConfigFlags.withBit(raw, ConfigFlags.SCRL, it))
        }
        FlagSwitch("Включение балансировки", ConfigFlags.isSet(raw, ConfigFlags.BALANCE_EN)) {
            onChange(ConfigFlags.withBit(raw, ConfigFlags.BALANCE_EN, it))
        }
        FlagSwitch("Балансировка только при заряде", ConfigFlags.isSet(raw, ConfigFlags.CHARGE_BALANCE)) {
            onChange(ConfigFlags.withBit(raw, ConfigFlags.CHARGE_BALANCE, it))
        }
        FlagSwitch("Светодиоды", ConfigFlags.isSet(raw, ConfigFlags.LED_EN)) {
            onChange(ConfigFlags.withBit(raw, ConfigFlags.LED_EN, it))
        }
        FlagSwitch("Индикация уровня 20%", ConfigFlags.isSet(raw, ConfigFlags.LED_NUM)) {
            onChange(ConfigFlags.withBit(raw, ConfigFlags.LED_NUM, it))
        }
    }
}

@Composable
private fun NtcEditor(raw: Int, onChange: (Int) -> Unit) {
    Column {
        Text("Включённые датчики NTC", fontWeight = FontWeight.SemiBold)
        (0 until 4).forEach { bit ->
            FlagSwitch("NTC ${bit + 1}", raw and (1 shl bit) != 0) { enabled ->
                onChange(if (enabled) raw or (1 shl bit) else raw and (1 shl bit).inv())
            }
        }
    }
}

@Composable
private fun FlagSwitch(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}
