# JBD BMS — Android-приложение для Jiabaida SP14S004

Нативное Android-приложение (Kotlin + Jetpack Compose, Material 3) для плат **JIABAIDA SP14S004 / SP14S004P14S30A** через UART–BLE модуль Xiaoxiang / JBD.

Проверено на живой батарее `SP14S004P14S30A`, ПО 3.2, 13S, 13.00 А·ч.

## Возможности

- Монитор: круговой SOC, напряжение, ток, мощность, А·ч, Вт·ч, время до разряда/заряда, сессия
- Графики напряжения, тока, мощности, ΔV и NTC
- Расширенный монитор ячеек 7S–14S, балансировка, оценка внутреннего сопротивления
- Поездка: GPS-скорость, пробег, расход Вт·ч/км, запас хода
- EEPROM: все основные регистры, пресеты Li-ion/LiFePO4, профили, JSON, имя Bluetooth и штрихкод
- MOSFET CHG/DSG с подтверждением и проверкой состояния
- Фоновый сервис, оповещения, история событий
- Сохранённые батареи с пользовательскими именами
- PDF-отчёт, CSV, журнал BLE-пакетов
- Демо-режим SP14S004 13S
- Обновление по воздуху через GitHub Releases `sonic934/bms`

Интерфейс на русском. Тёмная OLED-тема включена по умолчанию.

## OTA

Приложение читает `https://api.github.com/repos/sonic934/bms/releases/latest`.
Если репозиторий закрытый, укажите GitHub Personal Access Token в разделе «О приложении».

Релизный workflow `.github/workflows/release-apk.yml` собирает подписанный APK и публикует его в GitHub Release по тегу `v*`.

## Сборка

```bash
./gradlew test assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

Перед записью EEPROM сохраните JSON-копию текущих параметров.
