#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/shots; mkdir -p "$OUT"
say(){ echo "$*" | tee -a "$OUT/makh.log"; }
shot(){ adb exec-out screencap -p > "$OUT/$1"; say "SHOT $1 $(stat -c%s "$OUT/$1" 2>/dev/null)"; }
adb install -r -g /tmp/makhrag.apk >/dev/null 2>&1
adb shell am start -W -n com.omegalampo.makhrag/.MainActivity >/dev/null 2>&1
sleep 10
shot m1.png
adb shell input tap 538 1322
sleep 4
shot m2.png
adb shell input keyevent 4; sleep 3
adb shell am start -W -n com.omegalampo.makhrag/.MainActivity >/dev/null 2>&1; sleep 5
adb shell input tap 826 1874
sleep 4
shot m3.png
adb shell input keyevent 4; sleep 3
adb shell am start -W -n com.omegalampo.makhrag/.MainActivity >/dev/null 2>&1; sleep 5
adb shell input tap 538 1129
sleep 5
shot m4.png
sleep 3
shot m5.png
adb shell input keyevent 4; sleep 2
adb shell am start -W -n com.omegalampo.makhrag/.MainActivity >/dev/null 2>&1; sleep 5
shot m6.png
say DONE
