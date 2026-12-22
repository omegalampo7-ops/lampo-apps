#!/usr/bin/env bash
# shots11: fakka 20-EGP fare (correct keypad coords) + amper both-paid.
set -uo pipefail
OUT=/tmp/shots11; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes)"; }
tap(){ adb shell input tap $1 $2; sleep "${3:-2}"; }
K(){ adb shell input tap $1 $2; sleep 1; }
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
sleep 3
boot(){ adb install -r "$1" 2>&1|tail -1; adb shell pm clear "$2" >/dev/null 2>&1; sleep 2; adb shell am start -W -n "$2/.MainActivity" 2>&1|tail -1; sleep 14; }

say "############ FAKKA 1.1.27 - custom 20 EGP"
boot test-apks/fakka-1.1.27-final.apk com.omegalampo.fakka
shot g1-onboard
tap 107 202 4; shot g2-home
tap 792 869 5; shot g3-dialog
tap 249 1506 2; shot g4-cleared1
tap 249 1506 2; shot g5-cleared2
tap 537 1025 2; shot g6-after-2
tap 537 1506 2; shot g7-after-20
tap 707 1701 4; shot g8-home-20
tap 537 1354 6; shot g9-trip
tap 537 1000 4; shot g10-paid-50
tap 803 1598 5; shot g11-log

say "############ AMPER - both flats paid"
boot test-apks/amper-1.0.0-8c880a7f.apk com.omegalampo.amper
shot p1-home
tap 475 1595 3
K 540 672; K 204 1298; K 540 915; tap 540 1529 3
tap 731 1595 3
K 876 915; K 540 1298; tap 540 1529 3
shot p2-two-flats
tap 881 1135 4; shot p3-one-paid
tap 881 1310 4; shot p4-both-paid
tap 881 1135 4; shot p5-toggled-back

adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
