#!/bin/bash
# Resilient widget-failure log capture.
#
# A plain `adb logcat &` from a tool shell gets reaped when that shell is torn
# down, which silently loses the exact moment a widget fails to inflate. This
# loop reattaches on exit and keeps one continuous file, so a capture survives
# across tool invocations and drops in the middle of the user's manual test.
LOG=/tmp/widget_fail.log
FILTERS=LauncherWidgetLayoutFactory:V AppWidgetManager:V AppWidget:V AndroidRuntime:E RemoteViews:V BisectWidget:V MiuiWidget:V

echo "capture started $(date '+%H:%M:%S')" > "$LOG"
while true; do
  adb logcat -v time $FILTERS *:S >> "$LOG" 2>&1
  echo "--- capture dropped $(date '+%H:%M:%S'), reattaching ---" >> "$LOG"
  sleep 1
done