#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/qassem2; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes)"; }
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
sleep 2
say "=== native display size ==="
adb shell wm size; adb shell wm density
say "=== taller display so the ad banner can be cut off exactly ==="
adb shell wm size 1080x2154; sleep 3
adb shell wm size
adb install -r test-apks/qassem104.apk 2>&1 | tail -2
adb shell pm clear com.qassem.fatoura >/dev/null 2>&1; sleep 2
adb shell am start -W -n com.qassem.fatoura/com.qassem.fatoura.MainActivity 2>&1 | tail -2
sleep 14; shot q1-initial
say "=== total 500 ==="
adb shell input tap 540 600; sleep 2
adb shell input text "500"; sleep 2
adb shell input keyevent 4; sleep 2; shot q2-total
say "=== 3 people ==="
adb shell input tap 631 1083; sleep 2; shot q3-plus
say "=== 12 percent ==="
adb shell input tap 383 1272; sleep 3; shot q4-pct
sleep 3; shot q5-final
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml > "$OUT/qassem-ui.xml" 2>/dev/null
say "=== ui texts ==="; grep -o 'text="[^"]*"' "$OUT/qassem-ui.xml" | sort -u | head -40
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
