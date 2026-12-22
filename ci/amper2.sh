#!/usr/bin/env bash
set -uo pipefail
PKG=com.omegalampo.amper
OUT=/tmp/amper2; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes) at $(adb shell date +%H:%M:%S)"; }
tap(){ adb shell input tap $1 $2; sleep "${3:-2}"; }
K(){ adb shell input tap $1 $2; sleep 1; }
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
sleep 3
adb install -r test-apks/amper-1.0.0-8c880a7f.apk 2>&1 | tail -1
adb shell pm clear "$PKG" >/dev/null 2>&1; sleep 2
adb shell am start -W -n "$PKG/.MainActivity" 2>&1 | tail -1
sleep 14; shot q1-home
tap 475 1595 3
K 540 672; K 204 1298; K 540 915; tap 540 1529 3
tap 731 1595 3
K 876 915; K 540 1298; tap 540 1529 3
shot q2-two-flats
tap 990 1120 4; shot q3-one-paid
tap 990 1310 4; shot q4-both-paid
tap 990 1310 4; shot q5-check
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
