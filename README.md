# JBD BMS — приложение для BMS на Android

**JBD BMS app for Android — Jiabaida / Xiaoxiang Smart BMS Bluetooth monitor**

Нативное Android-приложение для плат **Jiabaida (JBD)** через UART–BLE модуль **Xiaoxiang**. Это монитор батареи электровелосипеда и других сборок **Li-ion** / **LiFePO4**: SOC, ячейки, защиты, поездка и безопасное чтение EEPROM.

Native Android app (Kotlin, Jetpack Compose) for **JBD / Jiabaida Smart BMS** boards that speak the Xiaoxiang Bluetooth LE protocol. Use it as a **BMS Bluetooth app** and **e-bike battery monitor**.

<p align="center">
  <a href="https://github.com/sonic934/bms/releases/latest"><strong>Скачать APK / Download APK</strong></a>
  ·
  <a href="#установка">Установка</a>
  ·
  <a href="#english">English</a>
</p>

<p align="center">
  <a href="https://github.com/sonic934/bms/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/sonic934/bms?label=release"></a>
  <a href="https://github.com/sonic934/bms/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/sonic934/bms/total?label=downloads"></a>
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white">
  <a href="LICENSE"><img alt="License: MIT" src="https://img.shields.io/badge/License-MIT-yellow.svg"></a>
</p>

Текущая версия: **2.2.2**. Интерфейс на русском. Тёмная OLED-тема включена по умолчанию.

---

## Зачем это приложение

**JBD BMS** — открытое Android-приложение для Smart BMS Jiabaida. По коду репозитория оно умеет:

- русскоязычный монитор на Jetpack Compose: круговой SOC, ток, мощность, А·ч, Вт·ч, время до разряда и заряда;
- расширенный разбор ячеек **7S–14S**: мин/макс, ΔV, балансировка, оценка внутреннего сопротивления;
- журнал расхождения ячеек: снимки, тренд ΔV, рейтинг групп, подсказки по саморазряду и просадке под нагрузкой;
- режим поездки с живой GPS-скоростью на экране, пробег, Вт·ч/км и запас хода; запись трека включается отдельно;
- полный редактор EEPROM с пресетами Li-ion / LiFePO4, профилями, JSON-копией и списком изменений перед записью;
- журнал срабатываний защит со снимком ячеек, замер ёмкости (А·ч / Вт·ч / SoH), PDF-отчёт, CSV и лог BLE-пакетов;
- демо-режим SP14S004 13S и обновление APK из GitHub Releases.

Если вы ищете **приложение для BMS**, **JBD BMS приложение**, альтернативу Xiaoxiang или **контроль батареи электровелосипеда**, начните с [последнего релиза](https://github.com/sonic934/bms/releases/latest).

## Возможности

- Монитор: круговой SOC, напряжение, ток, мощность, А·ч, Вт·ч, время до разряда/заряда, сессия
- Графики напряжения, тока, мощности, ΔV и NTC (окна 1 / 5 / 15 мин)
- Слежение за расхождением ячеек: журнал снимков, тренд ΔV, рейтинг групп, подсказки по саморазряду и просадке
- Расширенный монитор ячеек 7S–14S, балансировка, оценка внутреннего сопротивления
- Поездка: живая GPS-скорость на экране «Режим поездки» без записи трека, пробег, расход Вт·ч/км, запас хода
- Карта OpenStreetMap для записанных треков и экспорт GPX
- EEPROM: все основные регистры, пресеты Li-ion/LiFePO4, профили, JSON, имя Bluetooth и штрихкод
- MOSFET CHG/DSG с подтверждением и проверкой состояния
- Фоновый сервис, оповещения (защиты, разброс ячеек, низкий заряд, температура), история событий
- Сохранённые батареи с пользовательскими именами, автоподключение и автопереподключение
- PDF-отчёт, CSV, журнал BLE-пакетов
- Демо-режим SP14S004 13S
- Обновление по воздуху через GitHub Releases `sonic934/bms`

## Поддерживаемые платы

| Плата / протокол | Статус |
| --- | --- |
| **JIABAIDA SP14S004 / SP14S004P14S30A** | Проверено на живой батарее: ПО 3.2, **13S**, 13.00 А·ч |
| Другие платы JBD / Jiabaida с UART–BLE Xiaoxiang (служба BLE `FF00`, протокол `DD … 77`) | Скорее всего заработают, **не проверялись** |
| Число последовательных ячеек | Редактор EEPROM рассчитан на **7S–14S**; монитор читает фактическое число ячеек с платы |

Приложение ищет устройства по имени (`jbd`, `xiaoxiang`, `jiabaida`, `sp14`, `bms` и похожим) и по UUID службы `0000ff00-0000-1000-8000-00805f9b34fb`. Нужен телефон с Bluetooth Low Energy. Минимальная версия Android — **8.0** (API 26).

## Установка

1. Откройте **[последний релиз](https://github.com/sonic934/bms/releases/latest)** и скачайте `jbd-bms-app.apk`.
2. Разрешите установку из неизвестных источников для браузера или файлового менеджера.
3. Установите APK. Имя на рабочем столе: **JBD BMS**.
4. Включите Bluetooth. На Android 8–11 для поиска BLE система также просит геолокацию.
5. Выдайте приложению разрешения Bluetooth (и уведомлений, если нужны оповещения).
6. Нажмите поиск, выберите модуль с пометкой «Похоже на JBD / Xiaoxiang» и дождитесь телеметрии.

Прямая ссылка на страницу загрузки: [https://github.com/sonic934/bms/releases/latest](https://github.com/sonic934/bms/releases/latest)

После первой установки следующие версии можно поставить через **Ещё → Проверить обновления**.

## Скриншоты

TODO: владелец репозитория — положите PNG в `docs/screenshots/` и замените строки ниже на картинки. Не используйте вымышленные изображения.

| Экран | Файл | Статус |
| --- | --- | --- |
| Поиск и подключение | `docs/screenshots/connect.png` | TODO: добавить скриншот |
| Монитор | `docs/screenshots/monitor.png` | TODO: добавить скриншот |
| Ячейки | `docs/screenshots/cells.png` | TODO: добавить скриншот |
| Режим поездки | `docs/screenshots/driving.png` | TODO: добавить скриншот |
| Графики | `docs/screenshots/charts.png` | TODO: добавить скриншот |
| Расхождение ячеек | `docs/screenshots/divergence.png` | TODO: добавить скриншот |
| Параметры EEPROM | `docs/screenshots/eeprom.png` | TODO: добавить скриншот |
| История | `docs/screenshots/history.png` | TODO: добавить скриншот |

Когда файлы появятся:

```md
![Монитор JBD BMS](docs/screenshots/monitor.png)
```

Подробности — в [`docs/screenshots/README.md`](docs/screenshots/README.md).

## Как подключить JBD BMS к телефону

1. Убедитесь, что на батарее стоит UART–BLE модуль Xiaoxiang / JBD и BMS включена.
2. Откройте JBD BMS → поиск устройств. Оставьте фильтр «Только JBD», если в эфире много чужих BLE-устройств.
3. Выберите свою плату. После соединения на мониторе появятся напряжение, ток и ячейки.
4. Сохранённые батареи можно открыть повторно с экрана подключения; имена задаются в приложении.

Если служба `FF00` не находится, телефон видит не тот модуль или прошивка BLE не Xiaoxiang/JBD.

## Xiaoxiang app alternative

Это открытое Android-приложение для протокола Jiabaida (JBD / Xiaoxiang). В нём есть журнал ячеек, поездка, PDF/CSV, демо-режим и OTA с GitHub. Исходный код можно собрать самостоятельно.

## Как безопасно изменить параметры BMS / EEPROM

> **Предупреждение.** Запись EEPROM меняет пороги защит, ёмкость, число ячеек и аппаратные лимиты. Ошибка может отключить защиту, перегреть батарею или оставить её без заряда/нагрузки. Работайте на неподвижной батарее, без нагрузки, и только если понимаете смысл регистра.

1. Подключитесь к BMS и откройте **Параметры**.
2. Нажмите **Прочитать все параметры**.
3. Сразу сделайте **Экспорт JSON** — это резервная копия текущих настроек.
4. Меняйте поля вручную или примените пресет Li-ion / LiFePO4. Пресет только заполняет редактор.
5. Нажмите **Записать в EEPROM** и просмотрите список изменений. Для аппаратных защит приложение показывает дополнительное предупреждение.
6. После записи приложение перечитывает регистры и сообщает о расхождениях.

Пресеты в репозитории рассчитаны на пакет **13S**. Для другого числа ячеек сначала выставьте `cell_cnt` и пересчитайте пороги всей батареи.

## Частые вопросы

**Как подключить JBD BMS к телефону?**  
См. раздел [Как подключить JBD BMS к телефону](#как-подключить-jbd-bms-к-телефону). Нужны Bluetooth LE, разрешения приложения и модуль Xiaoxiang на плате.

**Есть ли альтернатива приложению Xiaoxiang?**  
Да: это приложение — открытый клиент для Smart BMS Jiabaida. Сравнение по фактам из кода — в разделе [Зачем это приложение](#зачем-это-приложение).

**Как изменить параметры BMS / EEPROM безопасно?**  
Сначала JSON-копия, затем чтение, правка, просмотр diff и только потом запись. Подробности выше.

**Подойдёт ли для LiFePO4 и Li-ion?**  
Да. В редакторе есть пресеты Li-ion 2.80–4.20 В, щадящий Li-ion 3.00–4.15 В и LiFePO4 2.50–3.65 В. Пороги нужно сверить с паспортом ячеек.

**Работает ли без батареи?**  
Да, демо-режим имитирует SP14S004 13S: телеметрию, балансировку, MOSFET и EEPROM.

**Почему на Android 8–11 просят геолокацию?**  
Так устроен системный поиск BLE на этих версиях. Для скорости в поездке нужна точная геолокация.

## OTA

Приложение читает `https://api.github.com/repos/sonic934/bms/releases/latest`.
Установленная `2.2.1` видит тег `v2.2.2` как обновление. Релизный APK сохраняет applicationId `com.sonic934.jbdbms.debug` и ту же подпись, версия в приложении — `2.2.2`.
Скачивание APK само проходит редиректы GitHub → `objects.githubusercontent.com` и не передаёт Authorization на CDN.
Если репозиторий закрытый, укажите GitHub Personal Access Token в разделе «Ещё».

Релизный workflow `.github/workflows/release-apk.yml` собирает подписанный APK и публикует его в GitHub Release по тегу `v*`.

## Сборка

Нужны JDK 17 и Android SDK 35.

```bash
./gradlew test assembleRelease
```

APK: `app/build/outputs/apk/release/app-release.apk`.

Перед записью EEPROM сохраните JSON-копию текущих параметров.

## Участие и issues

Нашли ошибку на своей плате или модуле BLE — откройте [issue](https://github.com/sonic934/bms/issues). Укажите модель BMS, число ячеек, версию ПО платы, модель телефона и версию Android. Не публикуйте пароли, токены и лишние персональные данные.

Правки документации и кода принимаются через pull request. Не меняйте подпись релизного APK и `applicationId`: от них зависит OTA уже установленных копий.

## Лицензия

Проект распространяется по лицензии [MIT](LICENSE). Copyright © 2026 sonic934.

---

## English

**JBD BMS** is a native Android **BMS Bluetooth app** for **Jiabaida / JBD Smart BMS** boards with a **Xiaoxiang** UART–BLE module. It is an **e-bike battery monitor** for **Li-ion** and **LiFePO4** packs: live telemetry, cell health, trip stats, and an EEPROM editor.

**[Download the latest APK](https://github.com/sonic934/bms/releases/latest)** · UI language: Russian · Version **2.2.2**

### Why this app

**JBD BMS** is an open-source Android client for Jiabaida Smart BMS boards. The repository implements:

- Russian Material 3 monitor: SOC ring, voltage, current, power, Ah, Wh, time-to-empty and time-to-full
- Cell view for **7S–14S** packs: min/max, ΔV, balancing flags, estimated internal resistance
- Cell-divergence journal with snapshots, ΔV trend, group ranking, and hints about self-discharge or load sag
- Drive mode with live GPS speed on screen, plus distance, Wh/km, and remaining range; track recording is optional
- Full EEPROM editor with Li-ion / LiFePO4 presets, named profiles, JSON backup, and a change list before write
- Protection journal with a cell snapshot, capacity test (Ah / Wh / SoH), PDF report, CSV log, and raw BLE packet log
- SP14S004 13S demo mode and in-app updates from GitHub Releases

If you are looking for a **BMS Bluetooth app**, a **Xiaoxiang app alternative**, or an **e-bike battery monitor**, start from the [latest release](https://github.com/sonic934/bms/releases/latest).

### Features

- Monitor: SOC, pack voltage, current, power, Ah, Wh, time-to-empty/full, session stats
- Charts for voltage, current, power, cell ΔV, and NTC temperatures (1 / 5 / 15 min windows)
- Cell divergence tracking: snapshot log, ΔV trend, group ranking, self-discharge and sag hints
- Extended 7S–14S cell monitor, balancing state, internal-resistance estimate
- Trip: live GPS speed on the drive screen without track recording, distance, Wh/km, remaining range
- OpenStreetMap view of recorded tracks and GPX export
- EEPROM: main registers, Li-ion/LiFePO4 presets, profiles, JSON, Bluetooth name and barcode
- CHG/DSG MOSFET switches with confirmation
- Foreground service, alerts, event history
- Saved batteries with custom names, auto-connect and auto-reconnect
- PDF report, CSV telemetry, BLE packet log
- SP14S004 13S demo mode
- Over-the-air updates from GitHub Releases `sonic934/bms`

### Supported boards

| Board / protocol | Status |
| --- | --- |
| **JIABAIDA SP14S004 / SP14S004P14S30A** | Verified on a live pack: firmware 3.2, **13S**, 13.00 Ah |
| Other JBD / Jiabaida boards with the Xiaoxiang UART–BLE protocol (BLE service `FF00`, frames `DD … 77`) | Likely to work, **untested** |
| Series cell count | EEPROM editor is built for **7S–14S**; the monitor reads the live cell count from the board |

The scanner matches names containing `jbd`, `xiaoxiang`, `jiabaida`, `sp14`, `bms`, and similar tokens, plus service UUID `0000ff00-0000-1000-8000-00805f9b34fb`. The phone needs Bluetooth Low Energy. Minimum Android version: **8.0** (API 26).

### Installation

1. Open the **[latest release](https://github.com/sonic934/bms/releases/latest)** and download `jbd-bms-app.apk`.
2. Allow installs from the browser or file manager you used.
3. Install the APK. The launcher name is **JBD BMS**.
4. Turn on Bluetooth. On Android 8–11 the system also asks for location to scan BLE.
5. Grant Bluetooth permissions (and notifications if you want alerts).
6. Scan, pick the adapter marked as looking like JBD / Xiaoxiang, and wait for telemetry.

Later versions can be installed from **More → Check for updates**.

### Screenshots

TODO: repository owner — add real PNG files under `docs/screenshots/` and replace the TODO rows in the Russian section with image links. Do not invent mock screenshots.

### How to connect a JBD BMS to a phone

1. Confirm the pack has a Xiaoxiang / JBD UART–BLE module and the BMS is powered.
2. Open JBD BMS and start a scan. Keep the “JBD only” filter if the air is crowded.
3. Select your board. Voltage, current, and cells should appear on the monitor.
4. Saved packs can be reopened from the connect screen.

If service `FF00` is missing, the phone is talking to a different adapter or a non-Xiaoxiang BLE module.

### Xiaoxiang app alternative

This is an open-source Android client for the Jiabaida (JBD / Xiaoxiang) protocol. It includes the cell journal, trip tools, PDF/CSV export, demo mode, and GitHub OTA. You can build it from source.

### How to change BMS parameters / EEPROM safely

> **Warning.** Writing EEPROM changes protection thresholds, capacity, cell count, and hardware limits. A wrong value can disable protection, overheat the pack, or leave charge/discharge FETs off. Work on a stationary pack with no load, and only if you understand the register.

1. Connect and open **Parameters**.
2. Tap **Read all parameters**.
3. **Export JSON** immediately. That file is your backup.
4. Edit fields or apply a Li-ion / LiFePO4 preset. A preset only fills the editor.
5. Tap **Write EEPROM** and review the change list. Hardware-protection registers trigger an extra warning.
6. After the write, the app reads the registers back and reports mismatches.

The bundled presets assume a **13S** pack. For another series count, set `cell_cnt` first and recalculate pack-level voltage limits.

### FAQ

**How to connect a JBD BMS to a phone?**  
See [How to connect a JBD BMS to a phone](#how-to-connect-a-jbd-bms-to-a-phone). You need BLE, app permissions, and a Xiaoxiang module on the board.

**Is there a Xiaoxiang app alternative?**  
Yes. This project is an open client for Jiabaida Smart BMS boards. See [Why this app](#why-this-app).

**How to change BMS parameters / EEPROM safely?**  
JSON backup first, then read, edit, review the diff, and only then write.

**Does it work with LiFePO4 and Li-ion?**  
Yes. The editor includes Li-ion 2.80–4.20 V, gentle Li-ion 3.00–4.15 V, and LiFePO4 2.50–3.65 V presets. Check them against the cell datasheet.

**Can I try it without a battery?**  
Yes. Demo mode simulates an SP14S004 13S pack: telemetry, balancing, MOSFETs, and EEPROM.

**Why does Android 8–11 ask for location?**  
That is how BLE scanning works on those versions. Drive-mode speed needs precise location.

### OTA

The app reads `https://api.github.com/repos/sonic934/bms/releases/latest`.
An installed `2.2.1` treats tag `v2.2.2` as an update. The release APK keeps applicationId `com.sonic934.jbdbms.debug` and the same signing key; the in-app version is `2.2.2`.
APK download follows GitHub → `objects.githubusercontent.com` redirects and does not send Authorization to the CDN.
If the repository is private, put a GitHub Personal Access Token in the More screen.

The release workflow `.github/workflows/release-apk.yml` builds a signed APK and publishes it to a GitHub Release for tags `v*`.

### Build

JDK 17 and Android SDK 35 are required.

```bash
./gradlew test assembleRelease
```

APK: `app/build/outputs/apk/release/app-release.apk`.

Save a JSON copy of the current EEPROM before writing new parameters.

### Contributing and issues

Open an [issue](https://github.com/sonic934/bms/issues) with the BMS model, cell count, board firmware, phone model, and Android version. Do not post passwords, tokens, or unnecessary personal data.

Documentation and code changes go through pull requests. Do not change the release signing key or `applicationId`: installed copies rely on them for OTA.

### License

[MIT](LICENSE). Copyright © 2026 sonic934.
