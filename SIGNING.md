# Подпись релизов и ротация ключа

Релизный ключ больше не хранится в репозитории. GitHub Actions подписывает APK ключом из секретов и прикладывает lineage APK Signature Scheme v3.

Пакет остаётся `com.sonic934.jbdbms.debug`, поэтому обновление поверх уже установленного приложения возможно. Начиная с 2.3.0 APK подписан новым ключом; lineage доказывает, что новый ключ продолжает старый. После установки 2.3.0 обновление, подписанное только утёкшим ключом, система отклоняет.

`minSdk` поднят до 28: ротацию ключа проверяют устройства с Android 9 и новее. Телефоны на Android 8.x не установят 2.3.0.

## Секреты GitHub Actions

Скрипт `scripts/rotate-signing-key.sh` создаёт каталог `signing-secrets/` (он в `.gitignore`) и файл `SECRETS.txt` со списком имён. Значения секретов в stdout не печатаются.

| Secret | Файл |
| --- | --- |
| `SIGNING_KEYSTORE_B64` | `signing-secrets/keystore.b64` |
| `SIGNING_STORE_PASSWORD` | `signing-secrets/store.password` |
| `SIGNING_KEY_ALIAS` | `signing-secrets/key.alias` |
| `SIGNING_KEY_PASSWORD` | `signing-secrets/key.password` |
| `SIGNING_LINEAGE_B64` | `signing-secrets/lineage.b64` |

Для PKCS12 пароль ключа совпадает с паролем хранилища. Lineage не содержит закрытый ключ; его всё равно удобно передать секретом вместе с остальными значениями.

Если `SIGNING_LINEAGE_B64` не задан, релизный workflow соберёт lineage из утёкшего keystore в истории git и нового ключа. Старый ключ при этом APK не подписывает.

## Что сделать до тега `v2.3.0`

Нужен Linux с JDK 17+ и Android SDK build-tools (`apksigner`).

```bash
chmod +x scripts/rotate-signing-key.sh
./scripts/rotate-signing-key.sh
```

Загрузите секреты из файлов по таблице выше. Сохраните `signing-secrets/` вне git: без этой копии следующие релизы подписать будет нельзя.

После merge создайте тег `v2.3.0`. Если обязательные секреты не заданы, workflow завершится с ошибкой и не опубликует APK.

## Локальная сборка

Без секретов `./gradlew test assembleRelease` собирает release APK с debug-подписью. Такой APK не ставится поверх OTA-установки.

```bash
export SIGNING_KEYSTORE_FILE="$PWD/signing-secrets/jbd-bms-release.jks"
export SIGNING_STORE_PASSWORD="$(cat signing-secrets/store.password)"
export SIGNING_KEY_ALIAS="$(cat signing-secrets/key.alias)"
export SIGNING_KEY_PASSWORD="$(cat signing-secrets/key.password)"
export SIGNING_LINEAGE_FILE="$PWD/signing-secrets/lineage.bin"
./gradlew assembleRelease -PunsignedRelease=true
./scripts/sign-release-apk.sh app/build/outputs/apk/release/app-release-unsigned.apk jbd-bms-app.apk
```
