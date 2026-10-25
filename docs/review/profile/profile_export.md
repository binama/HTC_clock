# Срез 6: экспорт профиля темы (clock.md §59)

Дата: 2026-10-25. Устройство: POCO X6 Pro, `DEVICE_SERIAL`, 1220×2712 @ 480 dpi.
Обе сборки на телефоне совпадают с локальными debug-APK по SHA-256:

- часы `app-debug.apk` / установленный `base.apk` —
  `2c925af1b671dcc1fb41ff4baac9580d540b34bf5949198bf47be797b0ef941d`;
- Theme Pack `theme-debug.apk` / установленный `base.apk` —
  `e54aec6cbb547df96f54034a26152e5b2c558d7da35c95994d9524795ba84b1b`.

## Что требовалось

§59 перечисляет содержимое пользовательского профиля: выбранный preset, clock
settings, search widget settings, выбранные обои, gold intensity, transparency,
icon style и Lock Screen settings. Экспорт назван желательным, но не
обязательным для V1; архитектуру он блокировать не должен.

## Что сделано

На вкладке «О пакете» появился раздел «Профиль темы»: описание, кнопка
«Сохранить theme-profile.json» и строка результата. Кнопка открывает штатный
системный выбор файла (`ActivityResultContracts.CreateDocument`), файл пишется
туда, куда указал пользователь, и только после явного нажатия. Разрешение на
хранилище не нужно, ничего никуда не отправляется.

Профиль собирается из двух владельцев, потому что они и в жизни разные:

| Часть | Владелец | Как читается |
|---|---|---|
| preset, выбранные/применённые обои, язык | `:theme`, `SelectionStore` | напрямую |
| стиль иконок и число глифов | `:theme`, каталог `ICON_GLYPHS` | константы каталога |
| настройки часов, включая золото, прозрачность и город | `:app`, DataStore `settings` | через провайдер по подписи |
| search widget settings | — | честный `null` |
| Lock Screen settings | — | честный `null` |

`searchWidgetSettings` и `lockScreenSettings` — `null`, а не выдуманные объекты:
поисковый виджет в этом пакете один и не имеет настроек, а своих настроек
экранной блокировки у приложения нет вовсе — системный lock screen виджеты
третьих приложений не получает, и приложение его не подменяет. Пустой объект
здесь означал бы конфигурацию, которой у пользователя не существует.

Файл имеет `schemaVersion: 1`. Ключи сгруппированы по источникам, чтобы
будущий импорт мог разложить их обратно, не угадывая; сам импорт в §59 не
заказан и в этот срез не входит.

## Почему провайдер

DataStore часов лежит в приватном каталоге `:app`. Второй APK не может открыть
этот файл ни при каком разрешении, а копировать 20 ключей и их значения по
умолчанию в `:theme` значило бы завести вторую правду, которая разойдётся с
первой при первом же добавленном тумблере. Поэтому владелец настроек — `:app` —
сам сериализует их в JSON рядом со своими ключами
(`ClockProfileProvider`), а `:theme` вставляет готовый объект под ключ `clock`.
Имена preference-ключей в Theme Pack не встречаются ни одного раза.

Провайдер:

- authority `com.htcsense.blackgold.profile`, путь `/settings`;
- только чтение: `insert`, `update`, `delete` бросают исключение;
- `exported="true"`, но закрыт `readPermission`
  `com.htcsense.blackgold.permission.READ_CLOCK_SETTINGS` уровня `signature`;
- в `:theme` добавлены `<uses-permission>` на это разрешение и
  `<queries><provider>` для видимости на Android 11+.

Проверено на устройстве:

```text
install permissions:
  com.htcsense.blackgold.permission.READ_CLOCK_SETTINGS: granted=true
```

То есть Theme Pack разрешение получил, потому что подписан тем же debug-ключом.
Оболочка `adb shell` (uid 2000) того же провайдера прочитать не может:

```text
java.lang.SecurityException: Permission Denial: reading
com.htcsense.blackgold.data.ClockProfileProvider uri
content://com.htcsense.blackgold.profile/settings from pid=..., uid=2000
requires com.htcsense.blackgold.permission.READ_CLOCK_SETTINGS
```

Это ожидаемая граница: профиль содержит сохранённый город и его координаты,
поэтому читать его может только приложение с той же подписью, а файл
пользователь сохраняет сам.

## Что в файле

Экспорт с телефона лежит рядом: `theme-profile_exported.json`, 982 байта,
SHA-256 `f81b8625312489ed7eb194455651976758e308200cc664ee85ec6392de585e12`.
Содержимое этого прохода:

```json
{
  "schemaVersion": 1,
  "exportedAt": "2026-10-25T06:25:02.851424Z",
  "preset": "luxury",
  "wallpaper": {
    "selected": "luxury",
    "applied": "rings"
  },
  "iconStyle": "black-gold-metal",
  "iconGlyphs": 18,
  "searchWidgetSettings": null,
  "lockScreenSettings": null,
  "language": "system",
  "clock": {
    "versionName": "1.0",
    "time24h": true,
    "fahrenheit": false,
    "digitSet": "classic",
    "dayNight": "auto",
    "autoLocation": true,
    "backgroundAlphaPercent": 100,
    "goldIntensity": 1,
    "brightness": 1.0011029243469238,
    "showDate": true,
    "showCity": true,
    "showHighLow": true,
    "showDescription": true,
    "showSunTimes": true,
    "showHourlyForecast": true,
    "showBattery": true,
    "showNextAlarm": true,
    "flipAnimation": true,
    "languageTag": "ru",
    "city": {
      "name": "Bishkek",
      "country": "Kyrgyzstan",
      "admin": "Bishkek",
      "latitude": 42.87,
      "longitude": 74.59
    }
  }
}
```

Соответствие пунктам §59:

- **preset** — `preset`;
- **clock settings** — весь объект `clock` (20 полей);
- **search widget settings** — `searchWidgetSettings: null` (настроек нет);
- **выбранные обои** — `wallpaper.selected` и `wallpaper.applied` раздельно:
  выбор и применение — разные состояния, и профиль не должен их склеивать;
- **gold intensity** — `clock.goldIntensity`;
- **transparency** — `clock.backgroundAlphaPercent`; 100 — непрозрачный фон,
  это значение хранилища, а не инверсия ползунка;
- **icon style** — `iconStyle` и `iconGlyphs`;
- **Lock Screen settings** — `lockScreenSettings: null` (настроек нет).

`exportedAt` — UTC, `Instant.toString()`; местное время кадра 12:25 при UTC+6
даёт 06:25Z. `languageTag: "ru"` — язык самих часов, `language: "system"` —
язык Theme Pack; это два независимых хранилища.

## Проверка на устройстве

| Кадр | Что видно |
|---|---|
| `profile_export_about_ru_device.png` | раздел «Профиль темы» и «Профиль сохранён.» после экспорта |
| `profile_export_about_en_device.png` | те же подписи на английском и «Profile saved.» |
| `profile_save_picker_ru_device.png` | системное окно «Загрузки» с именем `theme-profile.json` и кнопкой «Сохранить» |
| `profile_clock_widget_after_update_device.png` | домашний экран в 12:23: часы идут после обновления обоих APK |

Порядок: часовое приложение установлено первым (оно объявляет разрешение),
затем Theme Pack; после этого `granted=true`. Экспорт выполнен дважды — на
русском и на английском; оба `Profile saved.`/`Профиль сохранён.`, оба файла
разбираются как JSON. В английском экспорте `language` было `"en"`, затем язык
приложения возвращён на «Системный» и сделан финальный файл с `"system"` —
именно он лежит в этой папке.

Сверка с телефоном после обновления:

- виджет в 12:23 показывает 12:23, город Бишкек и русские подписи — совпадает
  с `time24h`, `languageTag: "ru"` и активным городом в профиле;
- на виджете видны строки восхода/заката и почасового прогноза — совпадает с
  `showSunTimes: true` и `showHourlyForecast: true`;
- цифры на виджете классические — совпадает с `digitSet: "classic"`;
- `showBattery` и `showNextAlarm` тоже `true`, но строк заряда и будильника на
  кадре нет: по коду они рисуются только в Luxury-режиме
  (`WidgetState.showBattery`/`showAlarm` требуют `isLuxury`). Это ограничение
  отрисовки, а не расхождение профиля.

Файл на телефоне: `/sdcard/Download/theme-profile.json`, 982 байта.

Второй экспорт в то же имя системный проводник сохранил как
`theme-profile (1).json`, а не перезаписал. Это поведение OEM-проводника, не
приложения: `CreateDocument` отдаёт ему имя по умолчанию, а коллизию решает
проводник. Оба тестовых файла после проверки удалены; оставлен один финальный.

## Чего этот срез не доказывает

- **Ветка без приложения часов и ветка «не удалось прочитать».** Код различает
  `NOT_INSTALLED` и `UNREADABLE` и в обоих случаях пишет `clock: null` с честной
  строкой в интерфейсе, но часы на телефоне установлены и остаются как
  доказательство. Обе ветки прочитаны, но не пройдены.
- **Другие получатели файла.** Проводник «Загрузки» проверен; облачные
  хранилища и сторонние file provider'ы — нет. Запись идёт через
  `ContentResolver`, поэтому должна работать везде, где проводник выдаёт
  поток, но это не проверено.
- **Импорт.** §59 просит экспорт; обратного чтения профиля нет. `schemaVersion`
  и разделение по источникам оставляют для него место, но код импорта этим
  срезом не обещан.
- **Потребитель профиля.** Сейчас файл никто, кроме человека и тестов, не
  читает.
- **Смена настроек перед экспортом.** Проверено одно состояние; профиль читает
  DataStore в момент запроса, но не проверено, что каждое из 20 полей меняется
  в файле при переключении соответствующего тумблера. Значения совпали с
  видимым состоянием виджета и экрана «О пакете».
- **Lock Screen.** На этом телефоне сторонние lock screen виджеты не
  поддерживаются, поэтому `lockScreenSettings` равен `null` не по забывчивости;
  проверить непустой профиль блокировки не на чем.
- **Приватность.** Сохранённый город и координаты попадают в файл по замыслу
  экспорта, и пользователь выбирает место сам. Приложение ничего не отправляет,
  но и не шифрует файл: это обычный текст в выбранной пользователем папке.

## Файлы

- `app/src/main/java/com/htcsense/blackgold/data/ClockProfileProvider.kt` —
  read-only провайдер и JSON настроек часов рядом с их ключами.
- `app/src/main/AndroidManifest.xml` — signature-разрешение и провайдер.
- `theme/src/main/java/com/htcsense/blackgold/theme/export/ThemeProfileExporter.kt` —
  сборка профиля, чтение провайдера, запись в выбранный пользователем поток.
- `theme/src/main/java/com/htcsense/blackgold/theme/ui/screens/AboutScreen.kt` —
  раздел «Профиль темы», выбор файла и строка результата.
- `theme/src/main/AndroidManifest.xml` — uses-permission и `<queries><provider>`.
- `theme/src/main/res/values/strings.xml`,
  `theme/src/main/res/values-ru/strings.xml` — тексты раздела и результатов.
