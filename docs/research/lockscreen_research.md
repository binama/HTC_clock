# Lock Screen research — что реально возможно на POCO X6 Pro / HyperOS

Этап исследования, без изменения кода. Задача: понять, можно ли показать Black & Gold
flip clock на заблокированном экране официальными средствами Android/HyperOS, без
root, fake lock screen и Accessibility-хаков.

## Устройство (снято через adb, 2026-10-05)

- POCO X6 Pro (`duchamp`, 2311DRK48G), **HyperOS 3.0.9.0.WNLMIXM (OS3.0), Android 16 (SDK 36)**;
- AOD включён пользователем: `doze_always_on=1`, `aod_mode_user_set=1`, стиль `aod_show_style=0`;
- текущий dream: `com.android.systemui/com.android.keyguard.doze.MiuiDozeService`;
- lock screen показывает уведомления: `lock_screen_show_notifications=1`.

## 1. Lock-screen widgets: НЕ поддерживаются этой сборкой

Факт по истории платформы: Google вернул lock-screen widgets в **Android 16 QPR2**
(декабрь 2025, сначала Pixel/Pixel Tablet; официальный FAQ Android Developers от
03.2025: «all widgets are compatible», opt-out через `not_keyguard` в
`xml-36/appwidget-info`). Но:

- на нашей сборке HyperOS 3.0.9 нет переключателя «Widgets on lock screen»:
  `settings list secure|system | grep lock_screen_widget` — пусто;
- `cmd appwidget` не имеет lockscreen-команд;
- нет системных properties вида `lockscreen_widget*` / `keyguard_widget*`.

MIUI/HyperOS исторически заменяет системный keyguard своим (`com.android.keyguard.*`
в SystemUI + `com.miui.aod`), и host-часть для сторонних widget'ов просто не
реализована. Специализированные источники (ximitime, январь 2026) ожидают
lock-screen widgets только в **HyperOS 4**.

Вывод: на этом устройстве и этой прошивке — **невозможно**. Обычный
`AppWidgetProvider` на lock screen не попадает. Наш существующий домашний widget
никак не может быть показан на экране блокировки.

## 2. AOD: сторонних часов нет, API закрыт подписью

- `com.miui.aod` — единственный AOD-провайдер. Точка входа редактора:
  `miui.keyguard.editor` (EditorActivity), запись шаблонов защищена
  **`miui.keyguard.editor.WRITE_EDITOR_FILE` с `protectionLevel=signature`**
  (проверено по dumpsys: `prot=signature`, granted только самим Xiaomi-приложениям).
- В манифесте `com.miui.aod` нет ни одного intent'а, через которое стороннее
  приложение могло бы зарегистрировать собственный циферблат (проверено
  aapt2-дампом манифеста: только внутренние actions — `miui.aod.action.router`,
  `com.android.systemui.action.PLUGIN_DOZE`, style_list и т.п.).
- Пользовательские стили AOD — выбор из шаблонов Themes (включая текущий
  `eastern_a_style1` с кастомным цветом часов через встроенный редактор), но
  это **встроенные шаблоны**, а не внешний контент.

Вывод: AOD-вариант «наши часы в AOD» = **только как шаблон для MIUI Themes**,
и его нельзя установить из приложения без signature-привилегии. Это dead end для
обычного приложения.

## 3. Официальные поверхности, доступные стороннему приложению

### 3.1 Lock screen notifications — да, работает
Уведомления отображаются на lock screen (настройки пользователя включены), в том
числе **persistent / ongoing**. Через `Notification.DecoratedCustomViewStyle` можно
показать свой RemoteViews (ограниченный: только `TextView`/`ImageView`/`ProgressBar`,
без нашего flip-flap на чистом Compose), и обновлять его из foreground service.

Ограничения: уведомление визуально является уведомлением (шапка приложения, стиль
системы), а не частью экрана блокировки; чёрный фон не гарантирован; при
«скрытом содержимом» кастомные RemoteViews заменяются на шаблон.

### 3.2 USE_FULL_SCREEN_INTENT — да, но это про «показать экран», а не про lock screen
`full_screen_aod_notification=1`; при появлении уведомления с full-screen intent
система может показать Activity **поверх keyguard**. Но: (а) Android 15+ требует
запроса разрешения у пользователя (`USE_FULL_SCREEN_INTENT` → Settings),
(б) Activity может быть показана только пока пользователь не разблокирует —
это создаёт «окно с нашими часами поверх замка», что юридически близко к
fake lock screen и не то, что нужно. **Отвергаем** как несоответствующее духу
задачи.

### 3.3 Dream / Daydream (screensaver) — работает только на зарядке/доке
Текущий dream — `MiuiDozeService` (AOD). Сторонний `DreamService` технически
можно выбрать в настройках («Заставка»), и в нём можно нарисовать что угодно,
включая flip clock. Но HyperOS связывает dream с доком/зарядкой, и
`mCurrentDream` уже занят AOD; на реальной прошивке переключение на сторонний
dream во время блокировки не даёт постоянного результата без root (система
возвращается к MiuiDozeService). **Отвергаем как ненадёжный**.

## 4. Что требует привилегий (и потому вне доступа)

- `miui.keyguard.editor.WRITE_EDITOR_FILE` — signature;
- запись шаблонов lock screen в `/data/user_de/0/com.miui.aod/files/templates/` —
  только для `com.miui.aod` (DE-хранилище, без root недоступно);
- подмена SystemUI / keyguard — root/Xposed, вне рамок;
- privileged-пермиссии `STATUS_BAR_SERVICE`, `BIND_KEYGUARD` и пр. — signature|privileged.

## 5. Что реально возможно (best safe option)

**Ongoing-уведомление с flip-clock RemoteViews + обновление из foreground service.**

- Поверх lock screen (в стиле «уведомление с чёрным фоном»);
- наш flip-мотив передаётся графикой (ImageView с готовыми кадрами — тем же
  приёмом, что в замороженном виджете: только `ImageView`/`TextView`, никаких
  bare `<View>`), но в меньшем масштабе и в рамке уведомления;
- погода — через тот же Open-Meteo (обновление из foreground service, обновление
  уведомления раз в N минут);
- интерактивность — только `PendingIntent`-кнопки (обновить, открыть приложение);
- работает без root, без Accessibility, без Keyguard-обходов; не нарушает
  никаких запретов из задания.

Ограничения, которые нельзя обойти:
- чёрный фон и «слияние» с экраном блокировки не гарантированы — зависит от темы
  SystemUI и от того, как пользователь настроил отображение уведомлений;
- при sensitive-уведомлениях или DND содержимое может скрываться;
- визуально это карточка уведомления, а не полноэкранные часы.

## 6. AOD-вариант: оценка

- **Штатный AOD**: шаблоны только из Themes; сторонний циферблат невозможен
  (signature-пермиссия); встроенный редактор HyperOS 3 позволяет менять цвет,
  шрифт и раскладку штатных часов, но не добавить свой виджет;
- **Свой AOD через DreamService**: ненадёжно, dream занят MiuiDozeService и
  возвращается к нему; на практике получится мигающее/нестабильное поведение;
- **Свой AOD через root/Magisk-моды** (github-проекты HyperOS-AOD): вне рамок
  задания, требует разблокировки загрузчика и root;
- **Вывод**: безопасный AOD-вариант с нашим flip clock на этой прошивке —
  **невозможен**. Ближайшее — приложить усилия к тому, чтобы штатный AOD-шаблон
  HyperOS выглядел «чёрный + золото» (выбор цвета часов в редакторе), но это
  ручная настройка пользователя, а не функция нашего приложения.

## 7. Можно ли сохранить визуально Black & Gold flip clock?

- **Home screen** — да, уже сделано (замороженный виджет);
- **Lock screen** — частично: только через ongoing-уведомление с RemoteViews
  (карточка в стиле уведомления, flip-эффект имитируется статичными кадрами);
- **AOD** — нет (только штатные шаблоны, раскраска под Black & Gold вручную).

## 8. Компромиссы (сводка)

| Параметр | Home widget | Lock screen (уведомление) | AOD |
|---|---|---|---|
| Полноценный flip-эффект | да (кадры) | упрощённо (кадры, меньше) | нет |
| Погода Open-Meteo | да | да (foreground service) | нет (только штатный) |
| Интерактивность | resize, refresh | 2 кнопки PendingIntent | нет |
| Чёрный фон гарантирован | да | нет (зависит от темы) | да (штатный AOD) |
| Root / A11y / Keyguard hack | не нужны | не нужны | — |
| Стабильность на HyperOS | доказана | высокая (уведомления) | n/a |

## 9. Рекомендация

Брать вариант **§5 (ongoing notification с flip-clock)** как единственный
безопасный путь на этой прошивке, с честным дисклеймером в UI («это
уведомление на экране блокировки, не настоящий lock screen clock»).

Целесообразность: аккуратный nice-to-have, но заметно уступает домашнему
виджету визуально. Если приоритет — «часы видны на заблокированном экране
красиво», то на этой прошивке честнее всего предложить пользователю:
(a) включить наш ongoing notification, (б) настроить штатный AOD в золотых
тонах вручную, (в) ждать HyperOS 4 (lock-screen widgets по Android 16 QPR2
backport ожидается, но не гарантирован).

## 10. Что проверено, а что нет

- Проверено на устройстве: отсутствие toggles/properties lock-screen widget'ов,
  signature-защита `miui.keyguard.editor.WRITE_EDITOR_FILE`, занятость dream
  сервисом AOD, работающие lock-screen уведомления.
- Не проверено на устройстве (требовало бы написания кода — вне рамок этапа):
  фактический вид RemoteViews-уведомления на lock screen HyperOS 3. Этот пункт —
  оценка на основе документации и того, что lock screen показывает
  уведомления; перед реализацией нужен визуальный прототип.

## 11. Ограничения исследования

- Без root нельзя проверить внутренности `com.miui.aod` (шаблоны) и SystemUI;
- web-источники о планах Xiaomi (HyperOS 4) — прогнозы, не официальные обещания;
- всё вышеописанное относится к текущей прошивке OS3.0.9.0; обновление может
  изменить раскладку возможностей (особенно если Xiaomi забэкпортит QPR2
  lock-screen widgets в HyperOS 3.x или выпустит HyperOS 4).

## 12. Результат визуального прототипа — направление закрыто (2026-10-06)

Прототип из §5/§9 реализован (ветка `lockscreen-prototype`, модуль `:lockscreen`)
и проверен на устройстве 2026-10-05. Этот раздел дополняет и уточняет §9/§10:
рекомендация §9 больше не действует.

Подтверждено на устройстве:

- custom RemoteViews реально отображается на lock screen HyperOS 3;
- flip-карточки, webp-цифры и размер читаются хорошо;
- канал должен быть `IMPORTANCE_DEFAULT`: при `IMPORTANCE_LOW` HyperOS скрывает
  уведомление с lock screen (проверено отдельно).

Вердикт:

- все три официальные оболочки (V1 plain custom view, V2
  DecoratedCustomViewStyle, V3 MediaStyle + colorized + setColor(0xFFD6A84B))
  остаются внутри светлой/белой системной карточки, которую жёстко навязывает
  SystemUI;
- V3 получает системную шапку и элементы управления, но внешний контейнер
  всё равно светлый — `MediaStyle`/`colorized` белую оболочку не убирают;
- дальше тратить время на MediaStyle, colorized, фон RemoteViews и подобные
  варианты смысла нет: ограничение находится снаружи приложения, в SystemUI
  HyperOS;
- Black & Gold на lock screen через уведомление визуально ломается.

Решение: notification-based lock screen clock закрыт как технически рабочий,
но визуально неприемлемый путь. Код дальше не развивать (без foreground
service, Open-Meteo, real-time updates, настроек, кнопок, анимации); сохранён
только на ветке `lockscreen-prototype`, в основную линию не вливается.

Скрин-доказательство: `docs/review/lockscreen/iter2_lock_screen.png`
(три карточки V1/V2/V3 внутри светлых системных оболочек).

Итоговая стратегия lock screen: наш Luxury flip clock остаётся на Home Screen
(замороженный виджет); lock screen — штатные часы HyperOS, вручную настроенные
в золоте; AOD — штатный AOD в золотых тонах; ждать официальной поддержки
lock-screen widgets (ожидается в HyperOS 4; в Android 16 QPR2 вернулись на
Pixel).
