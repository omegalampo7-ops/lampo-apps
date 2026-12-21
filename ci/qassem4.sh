#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/qassem4; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes)"; }
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
say "=== hide the android nav bar and status bar ==="
adb shell settings put global policy_control immersive.full=*
sleep 3
adb shell wm size 1080x2200; sleep 3
adb shell wm size; adb shell settings get global policy_control
adb install -r test-apks/qassem104.apk 2>&1 | tail -2
adb shell pm clear com.qassem.fatoura >/dev/null 2>&1; sleep 2
adb shell am start -W -n com.qassem.fatoura/com.qassem.fatoura.MainActivity 2>&1 | tail -2
sleep 16; shot t1-initial
say "=== total 750, discount 50, 4 people, 12 percent ==="
adb shell input tap 540 600; sleep 2
adb shell input text "750"; sleep 2
adb shell input keyevent 4; sleep 2
adb shell input tap 540 815; sleep 2
adb shell input text "50"; sleep 2
adb shell input keyevent 4; sleep 2
adb shell input tap 631 1083; sleep 1
adb shell input tap 631 1083; sleep 2
adb shell input tap 383 1272; sleep 3
adb shell input tap 940 300; sleep 2
shot t2-final
sleep 4; shot t3-final2
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml > "$OUT/ui.xml" 2>/dev/null
grep -o 'text="[^"]*"' "$OUT/ui.xml" | sort -u | head -30
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
