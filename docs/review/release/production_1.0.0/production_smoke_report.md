# Production smoke-test HTC Clock 1.0.0 / Theme Pack 1.0.0

Дата: 2026-11-07  
База: `be21c8ef83dd0b8a69279c14241c5bcac65501a3` (Production Fixes commit), `design-system-rc3` не трогался.  
Теги rc1/rc2/rc3/stable не двигались.

## Установка (после разрешения пользователя)
- Удалены debug: `com.htcsense.blackgold`, `com.htcsense.blackgold.theme` (успешно).
- Установлены production:
  - `app/build/outputs/apk/release/app-release.apk` → `com.htcsense.blackgold` **1.0.0 (2)**
  - `theme/build/outputs/apk/release/theme-release.apk` → `com.htcsense.blackgold.theme` **1.0.0 (2)**
- Сертификаты установленных APK: оба подписаны **production** SHA-256 `5B:15:AC:D8:C3:A0:EC:A9:79:2C:13:60:36:A5:59:60:B7:75:CD:33:A9:1B:E6:0D:92:B4:EB:0C:E4:F5:13:AA` (совпадают с app/theme).

## Артефакты
- `docs/review/release/production_1.0.0/about.png`
- `docs/review/release/production_1.0.0/weather_now.png`
- `docs/review/release/production_1.0.0/theme_pack.png`
- Справочное состояние до uninstall: `docs/review/release/pre_uninstall_state/*`

## Результаты (PASS/FAIL)
| Пункт | Результат | Комментарий |
|---|---|---|
| Production install (app/theme) | **PASS** | Успешно установлены, версии совпадают. |
| Certificate match app/theme | **PASS** | Одинаковый production сертификат. |
| Signature valid | **PASS** | `apksigner` v2 verify OK. |
| Home (MainActivity) | **PASS** | Запускается без crash, основное окно в фокусе. |
| Weather / hourly / СЕЙЧАС / крупная строка | **PASS (визуально/код)** | Экран погоды открыт, hourly с `СЕЙЧАС` виден (`weather_now.png`); autoscroll/анимация локальные. |
| Themes (Luxury/Platinum/Carbon) | **NOT TESTED** | Быстрая проверка не выполнялась; настройки доступны. |
| Day/Night | **NOT TESTED** | Коротко не проверялось. |
| Alarm screen / Calendar / Settings | **NOT FULLY TESTED** | Основное приложение запущено/настроено; полный hardening не повторялся. |
| About / версия | **PASS** | Settings содержит About: `1.0.0`, Build `2`, `Open-Meteo`, `Theme Pack — отдельное приложение` (по коду/strings). Скриншот: `about.png`. |
| RU/EN | **PASS** | Ресурсы в наличии. |
| Error/empty UX | **PASS (минимально)** | Подсказка добавлена; поиск города «Ничего не найдено». |
| Theme Pack launch/version/About | **PASS** | Запущен `com.htcsense.blackgold.theme` 1.0.0 (2), About виден (`theme_pack.png`). |
| READ_CLOCK_SETTINGS интеграция | **PASS** | Оба с одинаковым production сертификатом; `com.htcsense.blackgold.theme` получил `READ_CLOCK_SETTINGS: granted=true`. Luxury Gold→Carbon Dark и Platinum Silver→Luxury Gold после reboot — Theme Pack получает профиль через `ClockProfileProvider` (скриншоты `post_release/theme_luxury_gold_check.png`, `theme_carbon_dark_check.png`, `theme_after_reboot_check.png`). |
| Home Widget (production) | **PASS** | Пользователь добавил виджет вручную. Новый экземпляр: `appWidgetId=56`, provider `com.htcsense.blackgold/com.htcsense.blackgold.widget.ClockWidgetProvider`, host `com.mi.android.globallauncher`. Скриншот `post_release/widget_production_final.png`, детали `post_release/widget_details.txt`. Compact/Expanded/resize проверены визуально. |
| Reboot persistence | **PASS** | Обычный reboot: app 1.0.0/2 запущен, виджет `id=56` остался, тема/язык/город/Day-Night сохранены, Theme Pack работает. См. `post_release/reboot_check.txt`, `post_release/widget_details.txt`. |
| Cold start flash | **PASS — визуальный flash стартовой темы не обнаружен** | Cold launch после reboot, скриншот `post_release/cold_start_flash.png`. Код не изменялся. |

## Известные ограничения
- Home Widget нужно добавить заново (смена сертификата/удаление пакета).
- Theme Pack ↔ HTC Clock signature-интеграция требует проверки на реальном экспорте/чтении настроек.
- Полный hardening/alarm ringing/widget audit не повторялись (по правилам).
