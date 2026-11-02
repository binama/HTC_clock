# Экраны приложения в стиле виджета (2026-11-01, POCO X6 Pro)

До этого документa виджет открывал системные часы/календарь, а меню приложения
было намертво золотым. Здесь собрано: тематизация UI, точка входа в настройки,
маршрутизация тапов и три новых экрана — детали погоды, календарь, будильник.

## 1. Тема-зависимая палитра приложения

Раньше `MainScreen`, `SettingsScreen` и экран погоды читали `GoldPalette`
напрямую (55 мест), поэтому Platinum/Carbon управлялись золотым меню — вопреки
эталонному листу, где у серебряных тем серебро везде.

- `design/AppPalette` — роли (background, surface, surfaceDark, accent,
  accentLight, accentDim, border, textPrimary, textSecondary, textMuted,
  onAccent) как функция `WidgetTheme`. Золотые темы (Classic/AMOLED/Luxury)
  отдают точные значения `GoldPalette` — пиксель-в-пиксель как было;
  Platinum/Carbon берут металл из `ThemeSkin.palette`.
- `ui/BlackGoldTheme(theme)` строит из палитры Material3 `colorScheme`, поэтому
  свитчи, слайдеры и поля переключаются сами; и предоставляет
  `ui/LocalAppColors` (Compose-обёртка `Color`).
- `MainActivity` поднимает сборку `settings` над темой и передаёт
  `settings.theme`. Все три экрана переведены с `Color(GoldPalette.X)` на
  `LocalAppColors`.

## 2. Точка входа в настройки

После того как тапы виджета разошлись по экранам, входа в «Настройки» с виджета
не осталось. Общий `ui/AppTopBar` (назад + шестерёнка) стоит на экранах деталей,
календаря и будильника: с любого экрана, который открывает виджет, виден вход в
настройки.

## 3. Маршрутизация тапов виджета

`WidgetRenderer.attachClicks` — все три это `PendingIntent.getActivity` на
`MainActivity` с action-ом; `MainActivity.applyLaunchIntent` (singleTask, поэтому
и `onCreate`, и `onNewIntent`) разбирает:

| тап | action | экран |
|---|---|---|
| карточки часов | `OPEN_ALARM` | свой будильник |
| дата | `OPEN_CALENDAR` | свой календарь |
| иконка/температура | `OPEN_DETAILS` | детали погоды |
| «Обновлено» | `REFRESH_WEATHER` (broadcast) | обновление погоды |

Системные `LaunchIntents.openAlarm/openClock/openCalendar` и `WidgetClickReceiver`
удалены как мёртвый код; разрешение `SET_ALARM` снято.

## 4. Экран деталей погоды (`ui/WeatherDetailsScreen`)

По образцу эталонного листа §3 «DETAILS (CURRENT)»:

- герой: крупная температура + иконка + город + описание;
- шесть строк: ощущается как, влажность, ветер, УФ-индекс, давление, видимость
  (шрифт поднят до 17 sp); отсутствующее поле — прочерк, а не выдуманное число;
- почасовая полоса (следующие ~24 ч), горизонтальный скролл;
- «ПРОГНОЗ НА 10 ДНЕЙ» — тап по дню открывает `DailyForecastDialog`: заголовок
  (день недели + дата, иконка, макс/мин) и прокручиваемый почасовой список этого
  дня (час, иконка, описание, температура). С 2026-11-02 окно крупное:
  `usePlatformDefaultWidth=false`, ширина 0.94 и высота 0.86 экрана, список
  тянется `weight(1f)`, шрифты 16–34 sp, иконки 36–60 dp. С того же числа окно —
  слайдер по дням: `HorizontalPager` на весь список `weather.daily`, свайп
  влево/вправо (или кнопки `‹ ›`) листает дни, сверху счётчик `N / M` и подсказка
  «смахните, чтобы сменить день»; вертикальный скролл часов живёт внутри
  горизонтального свайпа дней.

Данные: `Weather` пополнен nullable-полями (feelsLike, humidity, wind, pressure,
uv, visibility) и `daily: List<DailyPoint>`, у каждого дня своё `hours`.
Open-Meteo: `current` расширен, `uv_index`/`visibility` берутся из текущего часа
`hourly` (в `current` их нет), `daily` — `weather_code` + `forecast_days=11`.
Ловушка: `daily=time` — невалидно (Open-Meteo отдаёт `daily.time` сам), одно это
слово ломало весь ответ ошибкой, и `refresh` молча оставлял старый кэш.

## 5. Календарь (`ui/CalendarScreen`)

Сетка месяца в стиле виджета: ПН..ВС, сегодня в круге акцента, переключение
месяцев, выбор дня. Без событий и без разрешений — запрос был на календарь в
нашем стиле, а не клон системного. Тап по дате ведёт сюда, а не в системный
календарь (тот показывал «Открыть с помощью», не найдя единственный обработчик).

## 6. Будильник (`data/Alarm`, `data/AlarmRepository`, `alarms/*`, `ui/AlarmScreen`)

Свои будильники, потому что список системных на современном Android не читается.

- `Alarm`(id, hour, minute, enabled, label, repeatDays, soundUri) — хранение в
  SharedPreferences (`AlarmRepository`), `StateFlow`.
- `AlarmScheduler` — `setExactAndAllowWhileIdle` на каждый включённый будильник;
  любая правка пересобирает весь набор; пере-армирование на BOOT / TIME_SET /
  TIMEZONE / MY_PACKAGE_REPLACED (`SystemEventReceiver`) и при открытии
  приложения (`MainActivity.onCreate`).
- `AlarmScreen` — список с тумблерами; редактор: часы/минуты степперами, метка,
  повтор по дням, выбор сигнала.
- Звук живёт в `AlarmService` (foreground, тип mediaPlayback), а НЕ в активности:
  получив бой, `AlarmFiredReceiver` стартует сервис, и тот сразу запускает
  зацикленный `Ringtone` на потоке `USAGE_ALARM` + wake-lock. `AlarmRingingActivity`
  — только экран «Выключить/Отложить» (snooze +10 мин). Раньше мелодия была в
  активности, а full-screen-intent подавляется, когда приложение на экране, —
  будильник молчал до тапа по уведомлению.
- Выбор сигнала: стандартный / свой (RingtoneManager picker) / без звука
  (`Alarm.SOUND_SILENT`). Разрешения: `POST_NOTIFICATIONS` (runtime, просится с
  экрана будильника), `USE_FULL_SCREEN_INTENT`, `FOREGROUND_SERVICE[_MEDIA_PLAYBACK]`,
  `WAKE_LOCK`.

## 7. Что осталось на платформе

- Док-иконки и строку Google из приложения перекрасить нельзя: на устройстве
  проверено, что лаунчер HyperOS не принимает сторонние иконочные паки (на
  `org.adw.launcher.THEMES` отвечает только наш Theme Pack), а строка Google —
  компонент лаунчера. Это делается только через MIUI Темы (.mtz), отдельно.
- Строка поиска в нашем стиле уже есть в Theme Pack
  (`com.htcsense.blackgold.theme.searchwidget.SearchWidgetProvider`, «Black &
  Gold Search»). Дубль в основном приложении убран.
- Иконка Files/«очистить» добавлена в набор Theme Pack (`ic_files`, 19 иконок).

## 8. Проверка на POCO

- Carbon/Platinum: меню, детали, календарь, будильник — серебряные; золотые темы
  не изменились.
- Будильник: поставленный на 22:15 зазвонил сразу (в логе `requestAudioFocus
  USAGE_ALARM` от нашего uid в момент боя), без тапа по уведомлению.
- Детали: тап по «вт» открыл «Вторник / 3 ноября» с почасовым списком.
- Цифры: пары собраннее (padding 9dp), внутренние ушли от центра.
- Тема по умолчанию — Carbon Dark.
- 2026-11-02: окно почасового прогноза по dniu пересобрано крупным — тап по «ср»
  открыл почти полноэкранное окно (0.94×0.86), шрифты 16–34 sp, иконки 36–60 dp,
  24 часа скроллятся внутри. То же окно стало слайдером дней: свайп влево с
  «4 / 11 Четверг» переключил на «5 / 11 Пятница / 6 ноября 21°/6°» со своим
  почасовым списком; кнопки ‹ › и счётчик работают.

Скриншоты: `../widget/2026-11-01_calendar.png`,
`2026-11-01_alarm_editor.png`, `2026-11-01_daily_hourly_dialog.png`,
`2026-11-01_details_bigger_font.png`, `2026-11-01_default_carbon.png`,
`2026-11-01_carbon_menu_silver.png`, `2026-11-01_carbon_details_silver.png`.
Крупное окно (2026-11-02): `2026-11-02_daily_dialog_large.png`,
`2026-11-02_weather_details.png` (в этой же папке).
Слайдер по дням (2026-11-02): `2026-11-02_day_pager_thursday.png`,
`2026-11-02_day_pager_friday.png`.
