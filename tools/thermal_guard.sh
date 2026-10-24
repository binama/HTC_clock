#!/usr/bin/env bash
# Freeze the build process tree before the SoC reaches its hardware cut-off.
#
# This box (i5-1135G7) powers off flat when the package hits 110°C: the kernel
# trip points are passive=hot=critical=110°C and thermald is not running, so the
# OS cannot react earlier. Sample the package temperature and SIGSTOP the whole
# Gradle/Kotlin tree while it is hot, SIGCONT once it cools.
#
#   tools/thermal_guard.sh                      # guard with defaults
#   STOP=85 RESUME=75 tools/thermal_guard.sh    # custom thresholds
#   WATCH=$$ tools/thermal_guard.sh &           # exit when the launcher dies
#   tools/thermal_guard.sh --status             # last reading only
set -uo pipefail

STOP=${STOP:-88}          # freeze the build at this package temperature
RESUME=${RESUME:-78}      # let it run again once below this
HARD=${HARD:-95}          # kill the build outright, do not wait for the cut-off
SSD_MAX=${SSD_MAX:-70}    # nvme composite warning trip (crit is ~95°C)
INTERVAL=${INTERVAL:-2}
WATCH=${WATCH:-}          # exit once this pid (the launcher) is gone
PATTERN=${PATTERN:-'GradleDaemon|KotlinCompileDaemon|GradleWrapperMain|org\.gradle\.launcher'}
LOG_DIR=${LOG_DIR:-docs/review/thermal}
LOG=${LOG:-$LOG_DIR/thermal_log.csv}
STATE=${STATE:-$LOG_DIR/thermal_state}

cpu_milli() {
  local h
  for h in /sys/class/hwmon/hwmon*; do
    [[ "$(cat "$h/name" 2>/dev/null)" == coretemp ]] && { cat "$h/temp1_input" 2>/dev/null; return; }
  done
  for z in /sys/class/thermal/thermal_zone*; do
    [[ "$(cat "$z/type" 2>/dev/null)" == x86_pkg_temp ]] && { cat "$z/temp" 2>/dev/null; return; }
  done
}

ssd_milli() {
  local h
  for h in /sys/class/hwmon/hwmon*; do
    [[ "$(cat "$h/name" 2>/dev/null)" == nvme ]] && { cat "$h/temp1_input" 2>/dev/null; return; }
  done
}

readings() {
  local c s
  c=$(cpu_milli); s=$(ssd_milli)
  CPU_T=${c:+$((c / 1000))}
  SSD_T=${s:+$((s / 1000))}
}

descendants() {
  local p=$1 c
  for c in $(pgrep -P "$p" 2>/dev/null); do
    printf '%s\n' "$c"
    descendants "$c"
  done
}

# Never freeze our own process or anything above it in the shell chain.
ancestors() {
  local p=$1
  while [[ -n "$p" && "$p" != 0 ]]; do
    printf '%s\n' "$p"
    p=$(awk '/^PPid:/{print $2}' "/proc/$p/status" 2>/dev/null)
  done
}
EXCLUDE=$'\n'"$(ancestors $$)"

targets() {
  local p
  for p in $(pgrep -f "$PATTERN" 2>/dev/null); do
    [[ "$EXCLUDE" == *$'\n'"$p"$'\n'* ]] && continue
    printf '%s\n' "$p"
    descendants "$p"
  done | sort -un
}

signal_tree() {
  local sig=$1 p
  for p in $(targets); do kill -"$sig" "$p" 2>/dev/null; done
}

mark() {
  local state=$1
  printf '%s %s cpu=%s ssd=%s\n' "$(date +%FT%T)" "$state" "${CPU_T:-?}" "${SSD_T:-?}" | tee -a "$STATE" >&2
}

if [[ "${1:-}" == --status ]]; then
  readings
  echo "cpu=${CPU_T:-?}C ssd=${SSD_T:-?}C stop=${STOP}C resume=${RESUME}C hard=${HARD}C"
  exit 0
fi

mkdir -p "$LOG_DIR"
[[ -f "$LOG" ]] || echo 'ts,cpu_c,ssd_c,state' > "$LOG"
: > "$STATE"

PAUSED=0
cleanup() {
  # A guard that dies must never leave a frozen build behind.
  [[ $PAUSED -eq 1 ]] && signal_tree CONT
  PAUSED=0
}
# The handler has to exit explicitly: a trap that only runs commands leaves
# the script running, and every guard started here survived its own SIGTERM
# for ten minutes, sampling the chip it was supposed to be protecting.
trap 'cleanup; exit 0' INT TERM
trap cleanup EXIT

readings
mark START

while :; do
  # A guard orphaned by its launcher would keep sampling the sensor forever and
  # could freeze a build nobody is waiting for any more.
  if [[ -n "$WATCH" ]] && ! kill -0 "$WATCH" 2>/dev/null; then
    mark LAUNCHER_GONE
    exit 0
  fi

  readings
  if [[ -z "${CPU_T:-}" ]]; then
    mark NO_SENSOR
    exit 2
  fi

  state=ok
  if (( CPU_T >= HARD )); then
    echo "$CPU_T°C >= ${HARD}C: killing the build rather than trusting the 110°C cut-off" >&2
    signal_tree KILL
    mark HARDSTOP
    exit 3
  fi

  hot=0
  (( CPU_T >= STOP )) && hot=1
  [[ -n "${SSD_T:-}" ]] && (( SSD_T >= SSD_MAX )) && hot=1
  if (( hot == 1 )); then
    state=frozen
    if [[ $PAUSED -eq 0 ]]; then
      signal_tree STOP
      PAUSED=1
      mark FROZEN
    fi
  elif (( PAUSED == 1 )) && (( CPU_T <= RESUME )); then
    signal_tree CONT
    PAUSED=0
    state=resumed
    mark RESUMED
  elif [[ $PAUSED -eq 1 ]]; then
    state=frozen
  fi

  printf '%s,%s,%s,%s\n' "$(date +%FT%T)" "$CPU_T" "${SSD_T:-0}" "$state" >> "$LOG"
  # Bare sleep, not sleep+wait: wait returns early whenever the monitored build
  # changes child state, and the loop then sampled ~3x faster than requested,
  # spending the guard's own CPU on a hot chip. SIGTERM is handled within one
  # interval, which at INTERVAL=1 is fast enough.
  sleep "$INTERVAL"
done
