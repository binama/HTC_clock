Тап по строке «Обновлено» не делал ничего: ACTION_REFRESH уходил в ресивер,
где для него нет ветки

## Симптом

На устройстве строка «Обновлено 22:52» не менялась ни при каком количестве
тапов по ней; к 23:12 виджет показывал погоду двадцатиминутной давности, и
принудительно обновить её было нельзя.

`adb logcat` вокруг тапа:

```
23:12:00.631 D/PendingIntentRecordImpl: notifyGreeze pendingtent from
            com.mi.android.globallauncher -> com.htcsense.blackgold
23:12:00.636 D/BroadcastQueue: Logging broadcast for com.htcsense.blackgold
```

То есть PendingIntent срабатывает, широковещание уходит и **доставляется** — но
от приложения не появляется ни одной строки лога. Ни `WidgetUpdater: tick
armed`, ни `WeatherRepository`, ни `AppWidgetServiceImpl:
updateAppWidgetInstanceLocked`. Для сравнения, тик по AlarmManager даёт ровно
эту пару строк:

```
23:10:00.033 I/WidgetUpdater: tick armed exact=true in 59s
23:10:00.052 I/AppWidgetServiceImpl: updateAppWidgetInstanceLocked widget: AppWidgetId{52:…}
```

Широковещание доходит, обработчик его молча выбрасывает.

## Причина

`WidgetRenderer.attachClicks` вешал на `R.id.updated_text`
`broadcast(context, ACTION_REFRESH)`, а `broadcast()` строил **явный** intent:

```kotlin
val intent = Intent(context, WidgetClickReceiver::class.java).setAction(action)
```

`WidgetClickReceiver.onReceive` — `when (intent.action)` с тремя ветками:
`ACTION_OPEN_CLOCK`, `ACTION_OPEN_CALENDAR`, `ACTION_OPEN_APP`. Ветки для
`ACTION_REFRESH` там нет, поэтому `when` не матчится ни на что и `onReceive`
просто возвращается.

В `AndroidManifest.xml:63` у `TimeTickReceiver` в фильтре
`com.htcsense.blackgold.action.REFRESH_WEATHER` объявлен — и это ровно то, что
маскировало дефект: «действие куда-то подключено». Но явный intent (с
компонентом) обходит фильтры намерений, так что фильтр для этого пути никогда
не участвовал. Никакого «не доставлено, потому что Android 8» здесь нет —
доставлено не туда.

## Почему это заметно

`WeatherRepository.DEFAULT_INTERVAL_MS = 30 * 60 * 1000L`, а `refreshIfStale`
при неуставшем кэше сеть не трогает вовсе. Значит обычная картина такая: тик
каждую минуту перерисовывает часы, погоду он спрашивает раз в полчаса, и
единственный способ получить свежую погоду по требованию — кнопка. Кнопка была
мёртвая. Формально это нарушение `clock.md:187` («Погода обновляется … после
ручного обновления») и `clock.md:309` («Можно добавить небольшую область
ручного обновления погоды») — область есть, обновления за ней нет.

Это же, скорее всего, часть того, что пользователь описывал как «часы иногда
зависали»: тапаешь по виджету, реакции нет, время на карточке стоит — выглядит
как замерший виджет, даже когда тик живой.

## Правка

`broadcast()` получил целевой класс ресивера:

```kotlin
private fun broadcast(
    context: Context,
    action: String,
    target: Class<out BroadcastReceiver> = WidgetClickReceiver::class.java,
): PendingIntent
```

и строка «Обновлено» теперь шлёт напрямую в `TimeTickReceiver`:

```kotlin
views.setOnClickPendingIntent(
    R.id.updated_text,
    broadcast(context, ACTION_REFRESH, TimeTickReceiver::class.java),
)
```

В `TimeTickReceiver` для этого действия уже написан весь нужный код: сначала
`WidgetPusher.pushAll` (часы перерисовываются сразу, до сети), потом
`weatherRepository.refresh(force = true)` с бюджетом 12 s и только второй
`pushAll`, если чтение действительно изменилось. Делать копию этой логики в
`WidgetClickReceiver` значило бы завести второй путь с другим поведением при
ошибке сети; `WidgetClickReceiver` остаётся тем, чем он задуман, — «нажатие
открывает что-то вне виджета».

Request-code `PendingIntent` — `action.hashCode()`, как и раньше; совпадение с
кодом для `WidgetClickReceiver` безопасно, потому что идентичность
`PendingIntent` включает компонент, а он теперь другой.

## Что нужно проверить на устройстве

Телефон пропал с USB-шины до установки сборки с правкой
(`lsusb` — только мышь, камера и Bluetooth), поэтому список ниже — не
выполненное, а ожидаемое:

1. тап по «Обновлено» → в логе `tick armed` и `updateAppWidgetInstanceLocked`,
   через несколько секунд строка показывает текущее время;
2. при выключенном Wi-Fi/LTE тап → `WeatherRepository: weather refresh failed,
   keeping cached reading`, часы при этом перерисовываются сразу;
3. то же самое в середине нечётной минуты при включённом flip-переходе — база
   для проверки guard'а из `../flip/seam_transition.md`: перерисовок за минуту
   две, переворот не должен сыграть ни разу.
