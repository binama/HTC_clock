# HTC_clock

Android Home Screen Widget «HTC Sense Black & Gold» (flip clock) для POCO X6 Pro / HyperOS
и отдельный Theme Pack: обои, icon pack, поисковый виджет, макет домашнего экрана,
экспорт профиля и раздел «Применить тему».

- **[STATUS.md](STATUS.md)** — стабильные точки проекта, что гарантирует каждый тег,
  замороженная область и известные ограничения. Читать первым.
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

Текущая стабильная точка: `v3-widget-stable` — виджет V3 (солнце, почасовой ряд,
заряд/будильник, день/ночь, переворот) и Theme Pack с макетом, экспортом профиля
и разделом «Применить тему». Проверено на устройстве; состояние и ограничения —
в `STATUS.md`.
