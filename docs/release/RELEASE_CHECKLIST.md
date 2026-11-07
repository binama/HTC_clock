# Release Checklist — HTC Clock 1.0.0

База: `design-system-rc3` (`4d1b0d9a14fdec9d57efab7375bb1ab7126fda3c`) + production fixes (текущий HEAD до commit).

| Пункт | Статус | Комментарий |
|---|---|---|
| `:app` versioning | PASS | `versionName=1.0.0`, `versionCode=2`. |
| `:theme` versioning | PASS | `versionName=1.0.0`, `versionCode=2`. |
| Signing plumbing | PASS (подготовлено) | Чтение из `release-signing.properties` / Gradle properties / env (`RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`). Секреты/keystore не в Git. Production key **не создан** без отдельного подтверждения. |
| `.gitignore` signing/secrets | PASS | Игнорируются `*.jks`, `*.keystore`, `keystore.properties`, `release-signing.properties`, `signing.properties`. |
| Release installable smoke-test (signed) | **BLOCKED** | Keystore не создан; release APK unsigned. |
| `:app` About / «О программе» | PASS | Settings: название, версия/сборка из `BuildConfig`, описание, Open-Meteo, Theme Pack отдельно, copyright. RU/EN. |
| Empty/error UX | PASS (минимально) | Weather без кэша: понятная подсказка (интернет/город/геолокация). Поиск города: «Ничего не найдено»/`No match`. Alarm permissions UX существующий — без изменений. Сложные экраны не добавлялись. |
| Cold start flash | NOT TESTED (визуально на устройстве ограниченно) | `collectAsStateWithLifecycle(initialValue=Settings())` не менялся; искусственный splash не добавлялся. При реальном flash — отдельный минимальный фикс после проверки. |
| Permissions cleanup | PASS (обосновано) | `ACCESS_NETWORK_STATE` удалён: прямых вызовов `ConnectivityManager/NetworkCapabilities` в `app/src`/`theme/src` нет. `VIBRATE` удалён: вызовов вибрации (`Vibrator.vibrate`) в исходниках нет; alarm использует ringtone/AudioAttributes без vibration API. Остальные permissions без изменений. |
| Theme Pack production | PASS (сборка/аудит) | `1.0.0/2`, отдельный package, release build успешна, debug UI/receivers не обнаружены, About есть, работает независимо от `:app`. Ручная device-проверка релизного UX — после signing. |
| Debug tails in release APK | PASS (проверка) | Sample receivers/seed actions/debug sample классы/review assets/mp4/etalon не найдены в release APK. `debug_city/debug_temp_c` extras в `MainActivity` guarded `FLAG_DEBUGGABLE`; строки не обнаружены в release APK. |
| Builds | PENDING (в этом проходе) | После fixes: clean debug/release для `:app` и `:theme`. |
| Localization RU/EN | PASS (изменения) | Новые строки About/empty hint добавлены в EN/RU. |
| R8/shrink | NOT APPLICABLE | `minifyEnabled=false`, `shrinkResources` off. |
| Rollback | PASS | `design-system-rc1/rc2/rc3`, stable widget tags не двигать. |

## Риски/блокеры
- **Signing:** production keystore создан локально вне Git, подписанные APK установлены, сертификаты совпадают. Widget требует добавления вручную.
- **Cold start:** возможный краткий кадр дефолтной темы до DataStore — проверить на устройстве/записи; фикс только при реальном flash.
- **Reboot/alarm live tests (§7/§9):** отложены; приняты по решению пользователя в RC2.
