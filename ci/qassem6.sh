#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/qassem6; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes)"; }
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
sleep 3
adb install -r test-apks/qassem104.apk 2>&1 | tail -1
adb shell pm clear com.qassem.fatoura >/dev/null 2>&1; sleep 2
adb shell am start -W -n com.qassem.fatoura/com.qassem.fatoura.MainActivity 2>&1 | tail -1
sleep 16; shot q1-initial
say "=== total 750 ==="
adb shell input tap 540 588; sleep 2; adb shell input text "750"; sleep 2; adb shell input keyevent 4; sleep 2
say "=== discount 50 ==="
adb shell input tap 540 804; sleep 2; adb shell input text "50"; sleep 2; adb shell input keyevent 4; sleep 2
say "=== people 2 -> 4 ==="
adb shell input tap 631 1008; sleep 2
adb shell input tap 631 1008; sleep 3
say "=== tip 12 ==="
adb shell input tap 318 1250; sleep 3
adb shell input tap 700 190; sleep 3
shot q2-set
say "=== scroll to results ==="
adb shell input swipe 540 1500 540 620 500; sleep 4
shot q3-scrolled
adb shell input swipe 540 1500 540 900 500; sleep 4
shot q4-scrolled2
adb shell uiautomator dump /sdcard/u2.xml >/dev/null 2>&1; adb shell cat /sdcard/u2.xml > "$OUT/ui2.xml" 2>/dev/null
grep -o 'text="[^"]*"' "$OUT/ui2.xml" | sort -u | head -40
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
