#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/tlf15; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes)"; }
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
sleep 2
adb install -r test-apks/tlf13.apk 2>&1 | tail -2
adb shell pm clear com.omegalampo.lastfrontier >/dev/null 2>&1; sleep 2
adb logcat -c
adb shell am start -W -n com.omegalampo.lastfrontier/.Main 2>&1 | tail -2
sleep 12; shot v1-title
adb shell input tap 887 690; sleep 9; shot v2-game
say "=== bag before ==="
adb shell input tap 1575 68; sleep 3; shot v3-bag-before
adb shell input keyevent 4; sleep 2
say "=== use one torch, then wait so an autosave can happen ==="
adb shell input tap 1007 620; sleep 2; shot v4-used
sleep 40; shot v5-after-wait
adb shell input tap 1575 68; sleep 3; shot v6-bag-after-use
adb shell input keyevent 4; sleep 2
say "=== leave through the app's own exit dialog ==="
adb shell input keyevent 4; sleep 2; shot v7-back1
adb shell input keyevent 4; sleep 3; shot v8-leave-dialog
adb shell input tap 891 587; sleep 5; shot v9-after-leave
adb shell dumpsys window 2>/dev/null | grep mCurrentFocus | head -1 | tee "$OUT/focus-after-leave.txt"
say "=== relaunch ==="
adb shell am start -W -n com.omegalampo.lastfrontier/.Main 2>&1 | tail -2
sleep 12; shot v10-relaunch-title
adb shell input tap 887 690; sleep 10; shot v11-continue-game
adb shell input tap 1575 68; sleep 3; shot v12-bag-after-relaunch
adb logcat -d -v time > "$OUT/logcat-full.txt" 2>&1 || true
grep -aE "UHCON" "$OUT/logcat-full.txt" | head -6 | tee "$OUT/uhcon.txt"
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
