# HTC_clock

Android Home Screen Widget «HTC Sense Black & Gold» (flip clock) для POCO X6 Pro / HyperOS
и отдельный Theme Pack: обои, icon pack, поисковый виджет, макет домашнего экрана,
экспорт профиля и раздел «Применить тему».

Виджет — пять тем (Classic, AMOLED, Luxury, Platinum, Carbon; по умолчанию Carbon),
свои экраны в стиле виджета: детали погоды с почасовым и 10-дневным прогнозом,
календарь-сетка месяца и полноценный будильник (свои будильники, звонят сразу).
Тап по часам → будильник, по дате → календарь, по погоде → детали.

- **[STATUS.md](STATUS.md)** — стабильные точки проекта, что гарантирует каждый тег,
  замороженная область и известные ограничения. Читать первым.
- **[docs/review/screens/2026-11-01_in_app_screens.md](docs/review/screens/2026-11-01_in_app_screens.md)** —
  тема-зависимый UI, маршрутизация тапов и экраны деталей/календаря/будильника.
- **[docs/review/design_system/2026-11-02_design_system_pass.md](docs/review/design_system/2026-11-02_design_system_pass.md)** —
  Design System Pass: зафиксированная терминология тем и 12 макетов
  MOCKUP / CURRENT / PROPOSED. Ждёт визуального утверждения, код не изменён.
- **[clock.md](clock.md)** — исходное техническое задание.

## Быстрый старт

Собирать только через thermal guard и квоту CPU — на этом ноутбуке сборка в лоб
уходила в аппаратное выключение на 100 °C (раздел «Термобезопасная сборка»
в `STATUS.md`):

```bash
LOG_DIR=docs/review/thermal INTERVAL=1 STOP=85 RESUME=68 HARD=92 WATCH=$$ \
  tools/thermal_guard.sh > docs/review/thermal/thermal_events.txt 2>&1 &
systemd-run --user --scope -p CPUQuota=150% --nice=5 \
  ./gradlew assembleDebug --max-workers=2
adb install -r apk/app-debug.apk
adb install -r apk/theme-debug.apk
```

Текущая стабильная точка (тег): `v3-widget-stable` — виджет V3 (солнце, почасовой
ряд, заряд/будильник, день/ночь, переворот) и Theme Pack с макетом, экспортом
профиля и разделом «Применить тему». Поверх неё — незакоммиченная работа этого
прогона (Stages 7–16 в `STATUS.md`): Platinum/Carbon, переработка значков погоды,
тема-зависимый UI, экраны деталей/календаря/будильника, будильник со звоном,
Carbon по умолчанию, крупное окно почасового прогноза по dniu со свайпом между
днями. Проверено на устройстве; тег и push — по отдельному разрешению.
