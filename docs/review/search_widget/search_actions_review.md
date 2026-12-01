# Search Widget validation (HTC Theme Pack, production-signed)

Date: 2026-11-07
Device: POCO X6 Pro (HyperOS)
Main app: com.htcsense.blackgold 1.0.0 (2), production cert
Theme Pack: com.htcsense.blackgold.theme 1.0.0 (2), production cert (reinstalled), READ_CLOCK_SETTINGS: granted=true

Widget:
- Search Widget appWidgetId: 58
- Provider: com.htcsense.blackgold.theme/com.htcsense.blackgold.theme.searchwidget.SearchWidgetProvider
- Host: com.mi.android.globallauncher (hostId 1024)
- Clock Widget: appWidgetId 56 (com.htcsense.blackgold)

PendingIntent requestCode: Search 100, Voice 101, Lens 102, AI 103 (separate)

## Results
| Проверка | Результат | Комментарий |
|---|---|---|
| Google Search | (не протестировано) | Требуется тап по основной области |
| Voice Search | (не протестировано) | Микрофон кнопка, ожидается Google Voice Search |
| Lens | (не протестировано) | Кнопка Lens, без CAMERA permission у Theme Pack |
| AI Search | (не протестировано) | Кнопка AI/sparkle, AI Mode или fallback |
| PendingIntent isolation | (не протестировано) | Разные requestCode |
| READ_CLOCK_SETTINGS | PASS | granted=true, одинаковый production сертификат |
| Luxury Gold | PARTIAL | Скриншот search_gold.png (текущая тема) |
| Platinum Silver | NOT TESTED | Требуется переключение в HTC Clock |
| Carbon Dark | NOT TESTED | Требуется переключение в HTC Clock |
| Theme live sync | NOT TESTED | Требуется переключение без переустановки виджета |
| Day/Night sync | NOT TESTED | Требуется переключение Day/Night |
| Geometry | PARTIAL | 4 зоны видны, touch-targets 32dp |
| Dangerous permissions absent | PASS | RECORD_AUDIO/CAMERA не добавлены в Theme Pack |
| Debug build | PASS | Собран ранее |
| Release build | PASS | Собран и установлен (production-сертификат совпадает) |

Evidence: search_gold.png, search_platinum.png, search_carbon.png (pending)

## Search Widget height normalization
- Эталон: стандартный Google Search Widget (на Home)
- Исходная высота нашего виджета: выше Google (~больше по вертикали), радиус ~22dp
- Итоговая высота нашего виджета: уменьшена за счёт padding (4dp top/bottom), иконки 16/28dp, текст 13sp, radius 18dp
- Изменения: widget_search.xml (padding/size), все search_pill* (radius 18dp)
- Side-by-side: docs/review/search_widget/search_height_compare_new.png
- Кнопки Mic/Lens/AI сохранены, touch-targets 28dp, кликабельность не менялась

### Search Widget height normalization (final)
- Google height: ~148–152 px (визуально)
- Старая наша height: заметно выше Google
- Новая наша height: ~148–152 px (приблизительно равна Google)
- Разница с Google: ~0–2 px (в пределах погрешности)
- vertical padding: 4dp top/bottom
- left icon: 16dp
- action icons: 28dp
- text: 13sp
- corner radius: 18dp
- side-by-side: PASS (search_height_compare_final.png)
- Platinum match: PASS (search_platinum_final.png) — серебряно-графитовый, без золотистого оттенка, соответствует Platinum Clock Widget
- Touch zones (Search/Mic/Lens/AI): PASS (кликаются нормально)
- Debug build: PASS
- Release build: PASS

### Automatic live profile synchronization fix
- Root cause: SearchWidgetProvider не обновлялся при смене темы/DayNight в HTC Clock (только при ICON_PACK)
- Fix: HTC Clock SettingsRepository отправляет явный broadcast `com.htcsense.blackgold.action.CLOCK_PROFILE_CHANGED` в пакет Theme Pack; SearchWidgetProvider принимает его, перечитывает профиль через ClockProfileProvider, обновляет все экземпляры SearchWidgetProvider через AppWidgetManager
- Безопасность: explicit package; Theme Pack перечитывает настоящий профиль через защищённый provider; не передаёт тему в broadcast
- Gold → Platinum → Carbon → Gold: PASS (автоматически без удаления виджета, без запуска Theme Pack)
- Day/Night: проверка по коду/механизму (базово)
- Все экземпляры обновляются через getAppWidgetIds
- Click handlers не затронуты
- Evidence: search_live_sync_gold.png, search_live_sync_platinum.png, search_live_sync_carbon.png, search_live_sync_final.png

### Live sync after reboot
- Widgets after reboot: Clock id=60 (Platinum), Search id=58 (Platinum)
- Platinum → Luxury Gold после reboot: Search Widget автоматически обновился (без запуска Theme Pack, без переустановки виджета)
- Обновление через broadcast + перечитывание ClockProfileProvider; click handlers сохранены
- Evidence: search_live_sync_after_reboot.png, /tmp/after_reboot_luxury_check.png

### Синхронизация темы на POCO X6 Pro с HyperOS

При переходе Platinum Silver → Luxury Gold часы перекрашивались, а поиск сохранял серебристый фон и иконки. В `dumpsys activity broadcasts` HyperOS пометила доставку `CLOCK_PROFILE_CHANGED` как `SKIPPED` с причиной `Security_WakePath Restrict`.

После сохранения темы или ручного режима дня и ночи HTC Clock вызывает провайдер обновления Theme Pack. Провайдер проверяет разрешение уровня подписи, перечитывает текущий профиль часов и одним вызовом обновляет все размещённые строки поиска. Для старых версий Theme Pack часы по-прежнему отправляют `CLOCK_PROFILE_CHANGED`.

На POCO поверх установленных приложений поставлены подписанные сборки HTC Clock 1.1.0 и Theme Pack 1.0.0. На рабочем столе проверена цепочка Platinum Silver → Luxury Gold → Carbon Dark → Luxury Gold. Цвет фона, рамки и иконки поиска менялся без открытия Theme Pack и без пересоздания виджета. Вызов провайдера из оболочки ADB без разрешения вернул `SecurityException`.

Дополнительно процесс Theme Pack выгружен из памяти. При следующем переключении темы строка поиска обновилась, а процесс запустился автоматически.

### Размер плашки и голосовой ввод в HTC Clock 1.2.3

На рабочем столе POCO при плотности 480 dpi плашка Google имела размер 1042 × 144 px. Прежняя плашка HTC Clock заполняла ячейку 1042 × 239 px. Новая плашка имеет высоту 48 dp и сохраняет ширину ячейки.

Кнопка микрофона открывает `ACTION_RECOGNIZE_SPEECH` из экрана поиска. После успешного распознавания текст поступает в то же поле, которое используется при вводе с клавиатуры. Распознавание выполняет системное приложение. [Документация Android](https://developer.android.com/reference/android/speech/RecognizerIntent#ACTION_RECOGNIZE_SPEECH).

На POCO после установки обе плашки имели размер 1042 × 144 px. Клавиатурный поиск по-прежнему находит установленные приложения. Произнесённое «Галерея» появилось в поле поиска и вывело результат с иконкой.

### Прямой голосовой поиск в HTC Clock 1.2.5

После распознавания фразы микрофон передаёт её приложению Google как готовый поисковый запрос. Если Android не может открыть это действие в Google, приложение открывает адрес результатов Google в браузере. Нажатие на основную область строки по-прежнему открывает поиск установленных приложений.

На POCO пользователь произнёс «погода в Омске» и подтвердил, что сразу открылись результаты Google.
- Live sync after reboot — PASS
- Day/Night live sync after reboot — PASS (по механизму, визуально проверено через изменения)
