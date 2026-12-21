#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/tlf16; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes)"; }
prep(){ adb shell settings put global sysui_demo_allowed 1
  adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
  adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
  adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
  adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
  sleep 2; }
prep
adb install -r test-apks/tlf13.apk 2>&1 | tail -2
say "############ VARIANT A: use, NO wait, leave via the Leave button"
adb shell pm clear com.omegalampo.lastfrontier >/dev/null 2>&1; sleep 2
adb logcat -c
adb shell am start -W -n com.omegalampo.lastfrontier/.Main 2>&1 | tail -2
sleep 12; shot a1-title
adb shell input tap 887 690; sleep 9; shot a2-game
adb shell input tap 1575 68; sleep 3; shot a3-bag-before
adb shell input keyevent 4; sleep 2
adb shell input tap 1007 620; sleep 2; shot a4-used
adb shell input keyevent 4; sleep 2
adb shell input keyevent 4; sleep 3; shot a5-leave-dialog
adb shell input tap 891 587; sleep 5; shot a6-after-leave
adb shell am start -W -n com.omegalampo.lastfrontier/.Main 2>&1 | tail -2
sleep 12; shot a7-relaunch-title
adb shell input tap 887 690; sleep 10; shot a8-continue
adb shell input tap 1575 68; sleep 3; shot a9-bag-after
say "############ VARIANT B: use, wait 40s, force-stop"
adb shell pm clear com.omegalampo.lastfrontier >/dev/null 2>&1; sleep 2
adb shell am start -W -n com.omegalampo.lastfrontier/.Main 2>&1 | tail -2
sleep 12; shot b1-title
adb shell input tap 887 690; sleep 9; shot b2-game
adb shell input tap 1575 68; sleep 3; shot b3-bag-before
adb shell input keyevent 4; sleep 2
adb shell input tap 1007 620; sleep 2; shot b4-used
sleep 40; shot b5-after-wait
adb shell am force-stop com.omegalampo.lastfrontier; sleep 5
adb shell am start -W -n com.omegalampo.lastfrontier/.Main 2>&1 | tail -2
sleep 12; shot b6-relaunch-title
adb shell input tap 887 690; sleep 10; shot b7-continue
adb shell input tap 1575 68; sleep 3; shot b8-bag-after
adb logcat -d -v time > "$OUT/logcat-full.txt" 2>&1 || true
grep -aE "UHCON" "$OUT/logcat-full.txt" | head -6 | tee "$OUT/uhcon.txt"
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
