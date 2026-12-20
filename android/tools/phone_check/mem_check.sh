#!/bin/sh
# The 2 GB memory check (docs/PHONE_CHECK_2GB_2026-12-20.md): installs the debug build, puts the model on the
# phone if it is not there yet, and starts the app's own check (`--es memcheck`, ChatViewModel.runMemCheck): the
# model's load, one chat answer from the model, one practice quiz, one page scan with a question on it, the model
# kept loaded throughout. Meanwhile it logs every 2 s the app's memory (PSS), the phone's free memory and the
# step, and collects low-memory kills and crashes. Results go to <out>/: samples.csv, steps.log, kills.log,
# crash.log and summary.txt.
#
#   android/tools/phone_check/mem_check.sh -s <serial> -m <folder with anulm.pte and anulm.json> [-l hi|en] [-o out]
#
# The model is never in git: give the folder it was downloaded to (or pulled from another phone).
# Before the first run, open the app once on the phone and finish the first screens (language, board, class 6).
set -u
SERIAL=""; MODEL_DIR="${ANULM_MODEL_DIR:-}"; LANG_="hi"; OUT=""
while getopts "s:m:l:o:" o; do case $o in s) SERIAL=$OPTARG;; m) MODEL_DIR=$OPTARG;; l) LANG_=$OPTARG;; o) OUT=$OPTARG;; *) exit 2;; esac; done
HERE=$(cd "$(dirname "$0")" && pwd); APK="$HERE/../../app/build/outputs/apk/debug/app-debug.apk"
PKG=ai.anulm.mobile
A() { adb ${SERIAL:+-s "$SERIAL"} "$@"; }
[ -f "$APK" ] || { echo "No debug build: run ./gradlew :app:assembleDebug in android/ first"; exit 1; }
A get-state >/dev/null 2>&1 || { echo "No phone found${SERIAL:+ with serial $SERIAL} (adb devices)"; exit 1; }
NAME=$(A shell getprop ro.product.model | tr -d '\r ')
OUT=${OUT:-"mem_check_${NAME}_$(date +%Y%m%d_%H%M)"}; mkdir -p "$OUT"

# ---- the phone
{
  echo "phone: $(A shell getprop ro.product.manufacturer | tr -d '\r') $NAME, Android $(A shell getprop ro.build.version.release | tr -d '\r')"
  echo "emulator: $( [ "$(A shell getprop ro.kernel.qemu | tr -d '\r')" = 1 ] && echo yes || echo no )"
  echo "memory: $(A shell cat /proc/meminfo | grep -E 'MemTotal' | awk '{printf "%d MB total", $2/1024}'), low_ram flag: $(A shell getprop ro.config.low_ram | tr -d '\r')"
  echo "cpu: $(A shell cat /proc/cpuinfo | grep -m1 -E 'CPU part' | tr -d '\r'), features: $(A shell cat /proc/cpuinfo | grep -m1 Features | cut -d: -f2 | tr -d '\r')"
} > "$OUT/phone.txt"
cat "$OUT/phone.txt"

# ---- the app and the model
echo "installing the debug build…"; A install -r "$APK" | tail -1
DEST=/sdcard/Android/data/$PKG/files
A shell am start -W -n $PKG/.MainActivity >/dev/null 2>&1; sleep 3          # creates its files folder
for f in anulm.pte anulm.json; do
  have=$(A shell stat -c %s "$DEST/$f" 2>/dev/null | tr -d '\r')
  if [ -n "$MODEL_DIR" ] && [ -f "$MODEL_DIR/$f" ]; then
    want=$(stat -f %z "$MODEL_DIR/$f" 2>/dev/null || stat -c %s "$MODEL_DIR/$f")
    [ "$have" = "$want" ] || { echo "putting $f on the phone…"; A push "$MODEL_DIR/$f" "$DEST/$f" | tail -1; }
  elif [ -z "$have" ]; then echo "The model is not on the phone and no folder was given (-m)"; exit 1; fi
done

# ---- run, with the logs collected in the background
A shell am force-stop $PKG; sleep 1
# an earlier crash while loading must not keep the model off for this check (ModelGuard; debug build only)
A shell run-as $PKG rm -f shared_prefs/model_guard.xml
A logcat -c; A logcat -b events -c
# adb itself in the background (not through A, whose subshell would outlive a kill and keep adb running)
adb ${SERIAL:+-s "$SERIAL"} logcat -v time -s AnuLMBench:I > "$OUT/steps.log" 2>&1 & P1=$!
adb ${SERIAL:+-s "$SERIAL"} logcat -b events -v time > "$OUT/events.log" 2>&1 & P2=$!
adb ${SERIAL:+-s "$SERIAL"} logcat -v time -s lowmemorykiller:* lmkd:* DEBUG:F AndroidRuntime:E libc:F > "$OUT/crash_lmk.log" 2>&1 & P3=$!
T0=$(date +%s)
A shell am start -n $PKG/.MainActivity --es memcheck 1 --es lang "$LANG_" >/dev/null
echo "t_s,step,pid,app_pss_mb,phone_free_mb" > "$OUT/samples.csv"
deaths=0; lastpid=""
while :; do
  t=$(( $(date +%s) - T0 ))
  step=$(grep MEMCHECK "$OUT/steps.log" | tail -1 | sed -E 's/.*MEMCHECK ([a-z]+) ([A-Z]+).*/\1_\2/')
  pid=$(A shell pidof $PKG | tr -d '\r')
  pss=$( [ -n "$pid" ] && A shell dumpsys meminfo $PKG | grep 'TOTAL PSS' | awk '{print int($3/1024)}' )
  free=$(A shell cat /proc/meminfo | grep MemAvailable | awk '{print int($2/1024)}')
  echo "$t,${step:-start},${pid:-dead},${pss:-0},$free" >> "$OUT/samples.csv"
  [ -n "$lastpid" ] && [ "$pid" != "$lastpid" ] && deaths=$((deaths + 1))
  lastpid=$pid
  case "$step" in all_DONE|all_STOP) break;; esac
  [ $t -gt 900 ] && { echo "stopped after 15 minutes"; break; }
  [ $deaths -ge 2 ] && { echo "the app died twice: stopping"; break; }
  sleep 2
done
sleep 1; kill $P1 $P2 $P3 2>/dev/null
grep -E "am_kill|am_low_mem" "$OUT/events.log" > "$OUT/kills.log"
grep -E "Fatal signal|FATAL EXCEPTION|lowmemorykiller|Kill '" "$OUT/crash_lmk.log" > "$OUT/crash.log"

# ---- summary
{
  cat "$OUT/phone.txt"; echo
  echo "steps (from the app):"; grep -o 'MEMCHECK.*' "$OUT/steps.log" | sed 's/^/  /'; echo
  echo "per step (samples every 2 s): peak app PSS, lowest phone free memory"
  awk -F, 'NR>1 && $4>0 { s=$2; sub(/_[A-Z]+$/, "", s); if (!(s in pk) || $4>pk[s]) pk[s]=$4; if (!(s in lo) || $5<lo[s]) lo[s]=$5; if (!(s in seen)) { seen[s]=1; order[++n]=s } }
       END { for (i=1;i<=n;i++) printf "  %-6s peak %4d MB   free down to %4d MB\n", order[i], pk[order[i]], lo[order[i]] }' "$OUT/samples.csv"
  echo
  # Android's low-memory killer (lmkd) logs "Kill '<process>'"; the activity manager logs am_kill
  lmk=$(grep -c "Kill '" "$OUT/crash.log"); lmk_ours=$(grep -c "Kill '$PKG" "$OUT/crash.log")
  am=$(grep -c am_kill "$OUT/kills.log"); am_ours=$(grep am_kill "$OUT/kills.log" | grep -c "$PKG")
  echo "low-memory killer: $lmk other app(s) stopped, $lmk_ours time(s) this app"
  grep "Kill '" "$OUT/crash.log" | sed -E "s/.*Kill '([^']+)'.*reason: (.*)/    \\1 (\\2)/"
  echo "activity manager kills: $am, of this app $am_ours"
  echo "crashes: $(grep -c -E 'Fatal signal|FATAL EXCEPTION' "$OUT/crash.log")"
  echo "app process changed $deaths time(s) during the run"
} > "$OUT/summary.txt"
echo; cat "$OUT/summary.txt"; echo; echo "all files in $OUT/"
