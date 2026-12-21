#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/tlf12; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes)"; }
focus(){ adb shell dumpsys window 2>/dev/null | grep -o 'mCurrentFocus=Window{[^}]*}' | head -1; }
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
sleep 2
adb install -r test-apks/tlf10.apk 2>&1 | tail -2
adb shell pm clear com.omegalampo.lastfrontier >/dev/null 2>&1; sleep 2
adb logcat -c
adb shell am start -W -n com.omegalampo.lastfrontier/.Main 2>&1 | tail -2
sleep 12; shot g1-title
adb shell input tap 887 690; sleep 9; shot g2-game
say "=== bag before any change ==="
adb shell input tap 1575 68; sleep 3; shot g3-bag-before
adb shell input keyevent 4; sleep 2; shot g4-closed
focus | tee "$OUT/focus-bagclosed.txt"
say "=== use the held item on the ground twice ==="
adb shell input tap 1007 620; sleep 2; shot g5-use1
adb shell input tap 1007 620; sleep 2; shot g6-use2
say "=== bag after the change ==="
adb shell input tap 1575 68; sleep 3; shot g7-bag-after-change
adb shell input keyevent 4; sleep 2
say "=== force-stop and relaunch ==="
adb shell am force-stop com.omegalampo.lastfrontier; sleep 5
adb shell am start -W -n com.omegalampo.lastfrontier/.Main 2>&1 | tail -2
sleep 12; shot g8-relaunch-title
say "=== Continue ==="
adb shell input tap 887 690; sleep 10; shot g9-continue-game
sleep 3; shot g10-continue-game2
say "=== bag after relaunch ==="
adb shell input tap 1575 68; sleep 3; shot g11-bag-after-relaunch
adb logcat -d -v time > "$OUT/logcat-full.txt" 2>&1 || true
grep -aE "UHCON" "$OUT/logcat-full.txt" | head -8 | tee "$OUT/uhcon.txt"
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
