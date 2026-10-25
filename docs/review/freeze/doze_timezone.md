# Doze и часовой пояс: что реально доходит до тика (2026-10-25)

Устройство: POCO X6 Pro, `DEVICE_SERIAL`, Android 16 / SDK 36. Виджет —
`com.htcsense.blackgold`, собран из текущего дерева (`f1df1c3` и позже,
изменения Theme Pack на виджет не влияют).

## Doze

Порядок: экран выключен (`keyevent 223`), затем
`dumpsys deviceidle force-idle` → `deep IDLE` в 12:36:27. Через 150 секунд
состояние всё ещё `IDLE`, в логе:

```text
12:37:00.030 I WidgetUpdater: tick armed exact=true in 59s
12:38:00.029 I WidgetUpdater: tick armed exact=true in 59s
12:39:00.024 I WidgetUpdater: tick armed exact=true in 59s
```

То есть каждая минутная граница отработала внутри принудительного deep idle.
После `dumpsys deviceidle unforce` и включения экрана виджет показывает 12:39
при системных 12:39 (`2026-10-25_doze_12_39_device.png`). Погода на кадре
обновлена в 12:15 — это штатный 30-минутный интервал, к тику времени
отношения не имеет.

Почему это возможно: обе ветки `WidgetUpdater` используют
`setExactAndAllowWhileIdle` / `setAndAllowWhileIdle` с `RTC_WAKEUP`
(`WidgetUpdater.kt:65,84`). Обычный `setExact` в Doze откладывается до окна
обслуживания.

## Часовой пояс

`adb shell cmd alarm set-timezone Asia/Tokyo`:

```text
15:40:23.937 I SystemEventReceiver: wake action=android.intent.action.TIMEZONE_CHANGED gap=23s
15:40:23.946 I WidgetUpdater: tick armed exact=true in 36s
```

(время в `logcat` печатается в текущем поясе, поэтому после возврата та же
строка читается как 12:40:23). Виджет перекрасился в 15:40, времена солнца
стали токийскими — 10:26/21:04, `Обновлено 15:40`: сработала принудительная
перезагрузка погоды из `SystemEventReceiver.kt:80-82`.

Возврат `Asia/Bishkek`:

```text
12:40:39.134 I SystemEventReceiver: wake action=android.intent.action.TIMEZONE_CHANGED gap=12s
12:40:39.151 I WidgetUpdater: tick armed exact=true in 20s
```

К 12:41 карточки и времена солнца снова бишкекские — 07:26/18:04
(`2026-10-25_timezone_restored_12_41_device.png`). Пояс на телефоне
восстановлен (`persist.sys.timezone=Asia/Bishkek`).

## Что это доказывает и чего не доказывает

| Источник | Статус |
|---|---|
| Минутный `AlarmManager` в deep idle | доказан, три границы подряд |
| `TIMEZONE_CHANGED` → перевзвод и перекраска | доказан дважды |
| `MY_PACKAGE_REPLACED` → лечение мёртвой цепочки | доказан ранее, `after_fix.txt` |
| `TIME_TICK`, `SCREEN_ON` манифестному ресиверу | недоступны по SDK; в фильтре их нет |
| `USER_PRESENT` | не проверить: keyguard на телефоне отсутствует |
| `TIME_SET`, `DATE_CHANGED` | отдельно не дёргались, чтобы не менять системные часы; тот же путь, что у пояса |
| `updatePeriodMillis=1800000` | виден в `dumpsys appwidget` как метаданные; событие хоста не наблюдалось, минутной цепочке не нужно |

Скриншоты: `2026-10-25_doze_12_39_device.png`,
`2026-10-25_timezone_restored_12_41_device.png`; промежуточный токийский кадр
`2026-10-25_timezone_tokyo_15_40_device.png`.
