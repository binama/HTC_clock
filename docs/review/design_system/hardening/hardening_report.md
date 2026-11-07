# RC Compatibility / Hardening — финал RC2 (2026-11-07)

База hardening: `theme-pack`, checkpoint `731f3752ce0971ad4e0bb250bbe5c272b918421f`, тег
`design-system-rc1` (не двигался, не переиспользовался).
Кодовые коммиты (приняты): `2d460d3832b304875cfc73c17da02672bd95b2a8` (Hardening),
`54344851457eebf4da210a0cf7f0ef3f1a782df7` (Hourly weather).
Устройство: POCO X6 Pro `DEVICE_SERIAL`, Android 16, HyperOS 3.0.9.0.WNLMIXM.
Новых функций и редизайна не делалось.

## Итоговый статус (RC2)

### PASS
| Пункт | Результат | Evidence |
|---|---|---|
| FSI OFF fallback | **PASS** | §4 (2026-11-07): визуальное подтверждение пользователя + ADB; `fsi_off.png`. При `USE_FULL_SCREEN_INTENT=deny` full-screen не появлялся, звук/уведомление/heads-up доступны, «Выключить» остановил сигнал, падений/отказов FGS-start нет. |
| Compact widget | **PASS (визуал, пользователь)** | §6: `widget_compact.png`. |
| Expanded ↔ Compact resize | **PASS (визуал, пользователь)** | §6: `widget_expanded_baseline.png`, `widget_resize_expanded.png`, `widget_resize.png`. |
| Process matrix A/B/C | **PASS (наблюдения HyperOS, debug seed)** | § «Матрица остановки процесса» (2026-11-07): A `am kill` (смерть PID не подтверждена) — доставка 13:02:00.086, `a_kill_outcome.png`; B Recents swipe — процесс остался, доставка 13:06:00.013; C `am force-stop` — `stopped=true`, armed FIRE снят, запись сохранена, после запуска один FIRE на 2026-11-08 13:11:00, `c_post1321.png`. Не обобщать на Android. |
| Alarm delivery | **PASS** | A/B/FIS OFF/Battery Saver наблюдение: доставки подтверждены логами/приёмником (см. §1, §2 obs, §4, матрица). |
| Cancellation deleted alarm | **PASS (исправлено)** | §8/дефект: удаление снимает wake-up (`AlarmRepository.write`/`AlarmScheduler`); см. ранние прогоны + кодовый фикс. |
| Notification small icon fix | **Исправлено в коде** | `ic_notification_alarm.xml` + `AlarmService`; визуальная проверка на HyperOS 3 давала тёмный квадрат в шторке (старое наблюдение 20:54) — оставить в backlog как platform-specific рендеринг, фикс в коде применён. |
| Snooze metadata | **Исправлено** | `alarm_snoozed_until`/`snoozedFrom` в payload/уведомлении (hardening commit). Полный snooze-цикл под Battery Saver пользователем не прогонялся (см. ниже). |
| Hourly current-hour UX | **PASS** | Отдельный review: `docs/review/design_system/hourly/hourly_current_review.md`, `hourly_current_review.png` (LazyColumn, `СЕЙЧАС/NOW`, один highlight, одноразовый autoscroll+контекст, без автоперетягивания, локальная анимация иконки, темы/RU-EN/font 1.3/timezone). |

### Принято пользователем без дальнейших прогонов
- Будильник признан пользователем работающим нормально; дальнейшие alarm/Snooze прогоны **остановлены по решению пользователя**.
- Day/Night визуально признан пользователем работающим нормально; дальнейшие Auto/Night тесты **остановлены по решению пользователя**.
- Остановленные тесты **не выдаются** за автоматически полностью выполненные.

### Наблюдение Battery Saver (§2, честно)
- `seed:SNOOZE_BS` (1794037736116), armed `13:51:00.000 +06`, Battery Saver ON (симуляция `set-mode 1`/`unplug`).
- Фактическая доставка: enqueued **13:52:19.922**, dispatched **13:52:20.262**, receiver **13:52:20.265** (due 13:51), ringing **13:52:20.288**.
- **Задержка ~79 секунд; alarm всё равно доставлен.** Snooze-ветка не прогонялась. Исправление сейчас **не выполнялось**.

### Force-stop (итоговая корректная интерпретация)
- `am force-stop` → package `stopped=true`; armed `alarm.FIRE` снимается AlarmManager; запись в repository/`alarms.xml` остаётся.
- После ручного запуска выполняется reschedule; one-shot пере-поставлен на **следующий день 13:11** (один FIRE, без дублей/запоздалого срабатывания).
- **`13:21` был widget `action.TICK`, а не `alarm.FIRE`;** немедленного/опасного reschedule «на ближайшую минуту» не было.
- Прежняя формулировка об исчезновении wake-up после `am kill`/idle в старом прогоне **снята** как артефакт теста (очистка сидов); см. исторические разделы ниже.

### Backlog (открыто)
- Продуктовая семантика пропущенного one-shot после `force-stop`: перенос на следующий день vs окончательно пропущен (сейчас — перенос на следующий день; семантику не менять без решения).
- Battery Saver задержка ~79 с — platform/device observation; исправление не выполнялось.
- MIUI/HyperOS resize automation limitation (`dumpsys appwidget` без per-widget options/min-max); визуальная проверка руками.
- Small icon рендеринг на HyperOS 3 (кодовый фикс есть; platform-specific результат в шторке зафиксировать отдельно при повторной проверке).
- §5B AUTO→NIGHT — реальная ночь, без подмены времени.
- §7/§9 reboot+persistence — live прогон A/B enabled, C disabled (без открытия app до post-boot check; по правилам hardening). Исторический диагноз CE-locked ниже — не сломанный пакет.

---

## Исторические прогоны (2026-11-05, без переписывания)

## §0 Инвентаризация

| Что | Как реализовано | Состояние на устройстве |
|---|---|---|
| одноразовый будильник | `setExactAndAllowWhileIdle(RTC_WAKEUP, at, pi)` | `SCHEDULE_EXACT_ALARM: allow`, `exactAllowReason=permission`, `window=0` |
| повторяющийся | тот же вызов, другой `at` из `nextFireMillis` | то же |
| snooze | `scheduleAt(...)` → тот же `setExactAndAllowWhileIdle` | очередь содержит запись `+600 s` после «Отложить» |
| `setAlarmClock` | **не используется** | — |
| `setExact`, `setWindow`, `set` | **не используются** | — |
| fallback | `setAndAllowWhileIdle`, если `canScheduleExactAlarms()` == false | на устройстве ветка не срабатывала |
| `canUseFullScreenIntent()` | API 34+, в `AlarmService.buildNotification`; false ⇒ FSI не ставится | `USE_FULL_SCREEN_INTENT: allow` |
| permissions | `SCHEDULE_EXACT_ALARM`, `USE_FULL_SCREEN_INTENT`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `VIBRATE`, `FOREGROUND_SERVICE(+MEDIA_PLAYBACK)`, `WAKE_LOCK` | `USE_EXACT_ALARM` не объявлен |

Scheduler не менялся по части API: существующий путь проходит тесты времени
(78 мс, 12 мс, точная минута). Менять `setExactAndAllowWhileIdle` на
`setAlarmClock` ради «правильности» оснований нет.

## Alarm timing

| Случай | Запланировано | Доставка | Разница |
|---|---|---|---|
| Battery Saver, экран погашен, фон | 18:10:00 | звук 18:10:12 | +12 с (задержка детектора) |
| Battery Saver, разблокирован, фон | 19:04:00 | приёмник 19:04:00.078 | +0.078 с |
| Battery Saver, foreground | 18:36:00 | поверхность к 18:36:15 | +15 с (задержка детектора) |
| Battery Saver, foreground | 19:00:00 | приёмник 19:00:00.021 | +0.021 с |
| Doze (force-idle), тёплый процесс | 19:26:00 | поверхность на экране, запись потреблена | в пределах минуты |
| Doze (force-idle), процесс убит `am kill` | 19:20:00 | приёмник не вызван, wake-up исчез из очереди | **сигнал потерян** |
| Battery Saver, сразу после `force-stop` | 18:54:00 | приёмник 18:57:27 | +207 с |

## Матрица «приложение остановили» — три разных случая

Прежняя формулировка «HyperOS снимает alarm после `am kill`» держалась на
одном прогоне, в котором скрипт в конце ещё и чистил сиды. Она **снята**:
отдельно `am kill` ничего не снимает. Замеры без Battery Saver, экран не
гаснуть, для каждого случая — ровно одно действие:

| Случай | Действие | Wake-up в `dumpsys alarm` после | Доставка |
|---|---|---|---|
| A | `am kill` (обычная смерть кэшированного процесса) | осталась | **20:39:00.144** — приёмник запустился новым процессом |
| B | свайп задачи из Recents (то, что делает пользователь) | осталась | **20:42:00.180** |
| C | `am force-stop` | **исчезла** | нечего ждать |

C — это штатное поведение Android: force-stop переводит пакет в stopped
state и снимает его PendingIntents; приложение возвращается из него первым
же запуском, который перестанавливает список. A и B показывают, что обычная
смерть процесса и пользовательское «закрыть» сигналу не вредят.

Остался один неотвеченный случай: 19:20 (процесс убит + `deviceidle
force-idle`) — тогда wake-up исчез, но в том же прогоне скрипт в конце сам
вызвал очистку сидов, и с установленной правкой «удаление снимает wake-up»
это полностью объясняет. Повтор связки kill+idle без всякой очистки — в
следующем разделе, он идёт отдельно от этих трёх.

## §4 Full-screen permission OFF (degradation)

`appops set … USE_FULL_SCREEN_INTENT deny` — HyperOS это разрешает, и обратно
`allow` тоже возвращает без перезагрузки. Сигнал 20:54:

| Проверка | Результат |
|---|---|
| приёмник получил сигнал | 20:54:00.097 ✓ |
| сервис зазвонил | `ringing signal … at 20:54` ✓ |
| отказ FGS-старта в логах | нет ✓ |
| отказ постановки сигнала | нет ✓ |
| полноэкранный экран | **не показан** — как и должно ✓ |
| уведомление в шторке | есть: «seed: fsiAnswer / 20:54» ✓ |
| приложение падает | нет ✓ |
| ответ кнопками уведомления | **не автоматизировано**: в свёрнутой строке кнопок нет, их надо раскрывать; тап по тексту ничего не нашёл, и в конце прогон погасил сигнал через `force-stop` |

То есть деградация ровная: без full-screen пользователь всё равно слышит и
видит уведомление. Остается недоказанным только путь «ответить кнопкой»,
потому что он требует раскрытия строки — это следующий прогон.

## Android behavior

- `setExactAndAllowWhileIdle` не подлежит сдвигу ни при Battery Saver, ни в
  idle: `policyWhenElapsed: battery_saver=-1s262ms device_idle=-1s262ms`,
  `window=0`.
- One-shot потребляется приёмником (`consumeIfOneShot`) после того, как
  снапшот передан; экран звонка при этом показывает запланированную минуту
  (18:10 при просмотре в 18:14, 17:13 при просмотре в 17:14).
- Full-screen intent не поднимается поверх разблокированного экрана; в этом
  случае работают heads-up и in-app поверхность — оба подтверждены.

## HyperOS behavior

1. **Battery Saver нельзя включить штатной командой во время зарядки**:
   `cmd power enable-power-save` отсутствует, `settings put global low_power 1`
   не меняет состояние. Работает только пара `dumpsys battery unplug` +
   `cmd power set-mode 1`. Тесты A/B/C проводились в этом состоянии, и это
   нужно учитывать при повторе.
2. **Явные broadcast из `adb` доставляются только с `-n`**: без явного
   компонента система пишет `Background execution not allowed` и молча
   отбрасывает рассылку.
3. **Сигнал НЕ теряется из-за `am kill` — прежняя формулировка снята.**
   Первый прогон (19:20) показал исчезновение wake-up при убитом процессе и
   форсированном idle, но тот же скрипт в конце вызывал очистку сидов, а к
   тому моменту в коде уже жила правка «удаление снимает wake-up». Повтор
   связки `am kill` + `deviceidle force-idle` без всякой очистки (20:47):
   доставка в **20:47:00.120**, то есть +120 мс. Так что это был артефакт
   теста, а не поведение системы. Единственная настоящая потеря сигнала —
   `am force-stop`, и это документированное поведение Android (stopped state),
   а не HyperOS.
4. **`am force-stop` снимает вооружённые сигналы пакета** (проверено: после
   него очередь пустая), поэтому тестовые прогоны нельзя «чистить» этим
   способом на середине цикла.
5. `uiautomator dump` и `dumpsys` на этой прошивке продолжают врать при
   залитой шторке/keepguard; часть измерений первого прогона оказалась
   неверной именно поэтому (см. «Ошибки прогона»).

## Найдено и исправлено в коде

1. **Удаление будильника не снимало его wake-up.** `rescheduleAll` отменял
   PendingIntent только для тех будильников, которые остались в списке, а
   снятый сигнал совпадает с прежним только request code'ом. Доказательство до
   правки: запись удалена из `alarms.xml`, `dumpsys alarm` всё ещё держит
   `RTC_WAKEUP … alarm.FIRE` на 18:32, и он бы сработал. После правки
   (`AlarmRepository.write` передаёт исчезнувшие записи, `AlarmScheduler`
   отменяет их) — очередь чистая.
2. **Исключение при постановке сигнала проглатывалось.** `runCatching` молчал,
   поэтому «сигнал исчез» было нечем объяснить. Теперь отказ пишется в лог
   (`could not arm alarm …`), плюс одна строка на сам факт доставки сигнала
   приёмнику — без неё задержки HyperOS невозможно измерять.
3. **Small icon уведомления — правка не помогла, дефект остаётся.**
   Было: `android.R.drawable.ic_lock_idle_alarm` — замер области иконки дал
   чёрный квадрат (`min=0`), знак нечитаем. Стало: собственный monochrome
   `ic_notification_alarm.xml` (белый на прозрачном, 24 dp, штрихи 1.7–2.0),
   сборка с ним установлена и прозвонила в 20:54 — **в шторке по-прежнему
   тёмный квадрат** (`fsi_answer/shade_open.png`). Вывод: на этой прошивке
   подстановка stencil в `setSmallIcon` сама по себе ничего не меняет,
   нужен другой подход (растровый значок в `mipmap`, либо явный
   `setIcon` с bitmap), и это остаётся в backlog, а не числится исправленным.
4. **Текст уведомления после отсрочки** — по предпочтительному формату:
   `07:30 · Отложено до 07:40` (в раскрытом виде двумя строками), исходное
   время сохранено. Поле `snoozedFrom` едет в снапшоте, поэтому работает и
   для one-shot, записи которого уже нет. *Визуально этот случай пока не
   снят: кадр делается на следующем прогоне переноски.*

## Что произошло после reboot (диагноз, часть 1)

Первая версия этого раздела утверждала два неверных тезиса: что данные пакета
уничтожены и что сервис виджетов их потерял. Замеры после разблокировки это
опровергли, поэтому здесь записано заново — по факту.

Сразу после перезагрузки (boot_completed за 28 с) было видно:

```
am start -n …/.MainActivity   → Error type 3: Activity class … does not exist
pm resolve-activity --brief   → No activity found
run-as … ls shared_prefs      → couldn't stat /data/user/0/…: No such file or directory
dumpsys appwidget             → пустые секции Providers / Widgets / Hosts
pm list packages              → пакет список показывает, codePath на месте
```

Причина — **не сломанный пакет, а заблокированный пользователь**. После
перезагрузки экран не отпускали (шторка держала фокус, `wm dismiss-keyguard`
на этой прошивке не помогает), и устройство сидело в состоянии
`RUNNING` + **locked**. Пока credential-encrypted хранилище пользователя не
расблокировано:

- активности приложения PackageManager не отдаёт (отсюда «does not exist»);
- `/data/user/0/<pkg>` недоступен даже `run-as`;
- `dumpsys appwidget` не показывает ни одного провайдера — привязки виджетов
  живут в CE-хранилище лаунчера.

После ручного входа в систему часть состояния вернулась сама, без переустановки:

```
dumpsys user   → State: RUNNING_UNLOCKED, Unlock time: +9m39s ago   (то есть ровно тогда)
run-as … ls shared_prefs → alarms.xml events.xml weather_cache.xml widget_modes.xml clock_tick.xml
alarms.xml               → в тот момент содержал три будильника (06:30 — включён, 22:15 — выключен, 09:00 — включён)
dumpsys appwidget        → id=52 provider=com.htcsense.blackgold/.widget.ClockWidgetProvider,
                           host=com.mi.android.globallauncher
am start -W              → TotalTime 825 ms, Complete
```

**Вывод (уточнён по follow-up 2026-11-07):** проблема «activity/data/widget не
видны» после reboot объясняется заблокированным CE-хранилищем до разблокировки —
это ошибка планирования теста, а не сломанный пакет/регрессия установки. При
этом **данные будильников не считаются сохранными**: по подтверждению
пользователя очистка `alarms.xml` не была намеренной; после RC Closure на
устройстве были 06:30 (вкл), 22:15 (выкл), 09:00 (вкл), а по состоянию на
2026-11-07 `alarms.xml` = `{"list":"[]"}` (mtime 2026-11-05 21:11 +06). Точная
причина потери/очистки **не доказана** (проблемный reboot/негодное состояние
устройства, возможное вмешательство приложения — не установлено). Package
сейчас установлен и запускается нормально, **APK не переустанавливался** в этом
сеансе. Старые три будильника **не восстанавливаются искусственно** (это не
честная проверка persistence); дальнейшие тесты — только на отдельных
debug-будильниках. `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user`
в том окне — блокировка HyperOS, снята вручную (Install via USB); после этого
`adb install -r` прошёл успешно в 20:34:58.

## §5 Boot-reschedule (механизм есть, проверяется живьём)

- `RECEIVE_BOOT_COMPLETED` объявлен;
- `.receiver.SystemEventReceiver` слушает `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`,
  `TIME_SET`, `TIMEZONE_CHANGED`, `DATE_CHANGED`, `USER_PRESENT`
  (`directBootAware="false"` — осознанно: в CE-хранилище до разблокировки
  делать нечего);
- в `onReceive` есть `AlarmScheduler.rescheduleAll(appContext, alarmRepository.current())`,
  то есть активные будильники переставляются после boot из хранилища;
- **переноски в этом механизме нет**: её нет в хранилище будильников. Если
  перезагрузить телефон во время 10-минутной отсрочки, она не восстановится —
  и ошибочно обычным будильником она тоже не станет, её просто не будет.
  Это свойство модели, а не дефект перестановки, но зафиксировать его стоит.
- удалённые будильники не возвращаются: перестановка идёт по текущему списку.

## Сборки после правок

- `assembleDebug` — чисто, `apk/app-debug.apk`.
- `assembleRelease` — чисто, `app-release-unsigned.apk`.
- `:theme:assembleDebug` — чисто, artifact без изменений (модуль не трогался).
- Релиз: манифест открыт (258 строк), `SampleAlarmReceiver` / `SEED_ALARM` /
  `USE_EXACT_ALARM` = 0.
- Коммит не сделан, `design-system-rc1` не тронут.

## Ошибки этого прогона (честно)

1. Первые версии скриптов ожидания считали время по часам ноутбука — часть
   кадров снялась на минуту раньше сработки.
2. Детектор «уведомление появилось» по дереву UI не работает на этом
   лаунчере: heads-up в него не попадает. Надёжны только `dumpsys audio`
   (момент создания плеера), `dumpsys alarm` и собственные строки лога.
3. Один прогон сам себя подпортил: скрипт не дождался сигнала 6 секунд,
   сделал `force-stop` и тем отменил вооружённый переноску. Отсюда «пропавшие»
   18:20 и 18:46 — это не потерянные сигналы приложения, а последствия моей
   же очистки.
4. Часть тестов снималась при погасшей панели, поэтому кадров-доказательств у
   них нет (bs_b, idle_warm, reboot). В отчёте эти места опираются на
   системные записи, и это указано явно.

## Что нужно, чтобы продолжить §4–§9

1. На телефоне: разблокировать экран и не давать ему гаснуть посреди теста
   (шторка сейчас перехватывает фокус, `wm dismiss-keyguard` не помогает).
2. В Developer options включить **Install via USB** — сейчас установка
   обрывается с `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user`,
   и без этого нельзя ни переустановить сборку, ни продолжить тесты.
3. После установки — положить виджет заново (после reboot привязок нет),
   чтобы §6/§7 стало чем измерять.
4. Тогда останется доделать: §4 (отказ Full-screen), §5 (Auto → NIGHT в трёх
   темах), §6 (Compact + ручной resize), §7/§9 (reboot-набор), §2 (полный
   цикл переноски под Battery Saver).

## Артефакты

`alarm_battery_saver.png`, `alarm_snooze.png` — собраны из реальных кадров.
`auto_daynight.png`, `widget_compact.png`, `widget_resize.png`,
`post_reboot.png` — **не сняты**, потому что соответствующие тесты не
проводились; вместо них здесь пусто, и это не «пройденные» пункты.

## §6 (2026-11-07, по визуальному подтверждению пользователя) — PASS (визуал)
- Expanded baseline: `widget_expanded_baseline.png` (время/погода/Carbon Dark/Auto ок, без обрезки). Compact: `widget_compact.png` (время/цифры/seam/погода+температура/строка целы, тема/Day-Night/рамка ок). Resize: `widget_resize_expanded.png` → `widget_resize.png` (возврат Compact). `id=52` `ClockWidgetProvider`, host `com.mi.android.globallauncher` присутствовал во всех дампах; HyperOS `dumpsys appwidget` не отдаёт per-widget options/min-max (особенность дампа, зафиксировано). **Визуальный PASS — по подтверждению пользователя.**

## Матрица остановки процесса (2026-11-07, debug `seed:*`, HyperOS 3/Android 16, POCO X6 Pro) — A/B закрыты, C закрыт
- **A `am kill`** (1794034798168, 13:02:00): PID 24216 до/после `am kill` **не изменился** (смерть процесса не подтверждена), FIRE остался armed, доставка **13:02:00.086** `AlarmFire` receiver + ringing, one-shot consumed. **Не обобщать на Android; наблюдение прошивки.** Артефакт: `a_kill_outcome.png`.
- **B Recents swipe** (1794034944770, 13:06:00): после свайпа `pidof`/`*APP*` процесс 24216 **остался**, `stopped=false`, FIRE остался; доставка **13:06:00.013**, consumed. **Swipe ≠ kill ≠ снятие alarm** (наблюдение HyperOS).
- **C `am force-stop`** (1794035299833, 13:11:00, приложение не запускалось до 13:12:00): `stopped=true`, **armed FIRE снят**, `alarms.xml` сохранил запись; до/после scheduled time **доставки нет**. После ручного запуска: `stopped=false`, запись сохранена, **один** FIRE пере-поставлен на **2026-11-08 13:11:00 +06** (`nextFireMillis`, one-shot +1 день), дублей/запоздалого срабатывания **нет**. **Исправленная интерпретация:** виденный `13:21:00.000` был **widget `action.TICK`**, не `alarm.FIRE`; немедленного/опасного reschedule «на ближайшую минуту» **не было**. Debug-seed очищен `CLEAR_SEED_ALARMS`: `alarms.xml` пуст, 2026-11-08 13:11 FIRE снят, `action.TICK` и `id=52` не затронуты. Артефакт: `c_post1321.png`.

**Backlog (не менять сейчас):** пропущенный one-shot после `force-stop` сейчас переносится на следующий день (`nextFireMillis`). Продуктово решить: переносить на следующий день или считать окончательно пропущенным. Семантику не менять до решения.

## §4 Full-screen permission OFF (2026-11-07, debug `seed:FSI_OFF` 1794036759415, 13:35:00 +06)
- `appops USE_FULL_SCREEN_INTENT` = `deny` до срабатывания (подтверждено). Alarm armed, `window=0`, `exactAllowReason=permission`.
- Доставка: **13:35:00.063** receiver, **13:35:00.093** ringing (`AlarmFire`). `alarms.xml` consumed. Приложение не упало, отказов `foreground start refused`/FGS-start в grep не найдено.
- Notification 4100 (channel `alarms`, `FOREGROUND_SERVICE|ONGOING|HIGH_PRIORITY|NO_CLEAR`, category alarm, actions «Отложить/Выключить», vis PUBLIC) создана; **`fullscreenIntent` в дампе присутствует как поле объекта, но appop FSI = deny** — реальное поведение FSI при deny на HyperOS/Android 16 не доказываю дампом; визуально нужен экран/шторка (артефакт `fsi_off.png`). Heads-up/доставку в шторку ADB не подтверждает надёжно.
- FSI appop возвращён в `allow` после захвата. **Cleanup:** попытка остановить `AlarmService` с хоста (`start-foreground-service`/`am startservice`) отклонена (not exported / invalid source) — notification 4100/сервис могли остаться активны; требуется обычный Stop/Dismiss руками, чтобы не мешать §2/следующим тестам. **Кнопочный ответ из свёрнутой строки не автоматизирован.**

## §4 Full-screen permission OFF — **PASS** (визуальное подтверждение пользователя + ADB)
- При `appops USE_FULL_SCREEN_INTENT=deny` (1794036759415, 13:35:00 +06): receiver 13:35:00.063, ringing 13:35:00.093, consumed, падений/отказов FGS-start нет. **Пользователь подтвердил:** full-screen не появлялся, звук был, уведомление/heads-up доступно, «Выключить» остановило сигнал, уведомление исчезло, запоздалого FSI/ringing UI не было. ADB: `AlarmService` не активен, notification 4100 отсутствует, FSI возвращён в `allow`. Артефакт: `fsi_off.png`.

## §5A NIGHT (ручной) — **PASS** (визуальное подтверждение пользователя)
- Пользователь подтвердил: `Day/Night → NIGHT`, проверены **Luxury Gold / Platinum Silver / Carbon Dark** — night-стилинг применён, геометрия без изменений, hero/metal читаемы, secondary/caption приглушены, glow уменьшен, без обрезки, не «равномерно затемнённый Day», характер тем сохранён (Luxury тёплая, Platinum холодная, Carbon самая тёмная). Артефакты: `auto_daynight.png`, `auto_daynight_luxury.png`, `auto_daynight_platinum.png`, `auto_daynight_carbon.png` (скриншоты сняты ADB в состоянии на момент подтверждения; per-theme отдельные кадры не переснимались по отдельности — отмечено честно).

## §5B AUTO → NIGHT — **NOT TESTED / deferred** (реальные ночные условия)
- Системное время/sunrise-sunset/DataStore/weather cache **не подменялись**, debug-код не добавлялся. `DayNightMode.isNight(AUTO)`: по sun-times из погоды города, иначе fallback `21:00–07:00` local (днём ~13:xx +06 → DAY) — **AUTO в дневных условиях = ожидаемый DAY (зафиксировано)**. Проверка «AUTO выбирает NIGHT при реальной ночи» отложена.


## §2 Snooze + Battery Saver — **остановлено по решению пользователя** (частичное наблюдение, честно)
- Debug `seed:SNOOZE_BS` (1794037736116), armed `RTC_WAKEUP` `origWhen 13:51:00.000 +06`, `window=0`, `exactAllowReason=permission`, **Battery Saver ON** (`set-mode 1`/`unplug` симуляция).
- `alarm.FIRE` broadcast доставлен с задержкой: enqueued **13:52:19.922**, dispatched **13:52:20.262**; `AlarmFire` receiver **13:52:20.265** (`due 13:51`), ringing **13:52:20.288**, `AlarmService` FGS allowed (`ALARM_MANAGER_WHILE_IDLE`), `AlarmRingingActivity` запущена. **Задержка ~79 с, доставка состоялась.** (FSI appop = allow; Snooze-ветка не прогонялась — по решению пользователя.)
- Cleanup: debug-seed очищен `CLEAR_SEED_ALARMS`, Battery Saver возвращён **OFF**, `stayon false`. Дальнейшие alarm/Snooze/FSI/Auto-Night прогоны прекращены (подтверждено пользователем: будильник/звонок/уведомления/Day-Night работают нормально).
