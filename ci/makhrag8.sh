#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/makhrag8; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes)"; }
stamp(){ echo "$1 date: $(adb shell date '+%Y-%m-%d %H:%M:%S %Z')"; }
say "=== NOTE: the status bar clock is NOT faked in this run ==="
adb install -r test-apks/makhrag-1.0.27-temp.apk 2>&1 | tail -2
adb shell pm clear com.omegalampo.makhrag >/dev/null 2>&1; sleep 2
adb shell am start -W -n com.omegalampo.makhrag/.MainActivity 2>&1 | tail -2
sleep 13; stamp before-1min; shot w1-home
say "=== schedule after 1 minute ==="
adb shell input tap 940 1021; sleep 3; shot w2-chip-1min
adb shell input tap 541 1225; sleep 5; stamp after-1min; shot w3-scheduled-1min
say "=== cancel and schedule after 5 minutes ==="
adb shell input tap 541 1576; sleep 4; shot w4-cancelled
adb shell input tap 634 1021; sleep 3
adb shell input tap 541 1225; sleep 5; stamp after-5min; shot w5-scheduled-5min
say "=== cancel and schedule after half an hour ==="
adb shell input tap 541 1576; sleep 4
adb shell input tap 154 1021; sleep 3; shot w6-chip-30min
adb shell input tap 541 1225; sleep 5; stamp after-30min; shot w7-scheduled-30min
sleep 20; stamp later; shot w8-later
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
