#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/shots7; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes)"; }
tap(){ adb shell input tap $1 $2; sleep "${3:-2}"; }
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
sleep 2
boot(){ adb install -r "$1" 2>&1|tail -2; adb shell pm clear "$2" >/dev/null 2>&1; sleep 2; adb shell am start -W -n "$2/.MainActivity" 2>&1|tail -2; sleep 13; }

say "############ AMPER with real numbers"
boot test-apks/amper-1.0.0-8c880a7f.apk com.omegalampo.amper
shot p1-home
tap 465 1579 3; shot p2-price-dialog
tap 541 737; tap 200 1312; tap 541 928; shot p3-typed
tap 541 1538 3; shot p4-home-price
tap 826 1579 3; shot p5-amp-dialog
tap 883 928; tap 541 1312; shot p6-typed
tap 541 1538 3; shot p7-home-amp
say "=== new flat ==="
tap 167 1579 3; shot p8-flat-dialog
tap 200 737; tap 541 1312; tap 200 737; shot p9-flat-typed
tap 541 1538 4; shot p10-after-flat
tap 167 1579 3; tap 541 737; tap 541 737; tap 200 737; tap 541 1538 4; shot p11-after-flat2
tap 167 1579 3; tap 883 737; tap 541 1312; tap 200 737; tap 541 1538 4; shot p12-final

say "############ FAKKA"
boot test-apks/fakka-1.1.27-final.apk com.omegalampo.fakka
shot f1-onboard
tap 107 202 3; shot f2-after-skip
tap 967 202 4; shot f3-home
tap 540 700 3; shot f4-tap1
tap 540 1150 3; shot f5-tap2
adb shell input swipe 540 1300 540 700 400; sleep 3; shot f6-scrolled

say "############ HADOUTA"
boot test-apks/hadouta-1313.apk com.omegalampo.hadouta
shot d1-home
tap 208 594 4; shot d2-reader
tap 541 1245 3; shot d3-choice
tap 541 1245 3; shot d4-choice2
tap 541 1100 3; shot d5

say "############ MAKHRAG"
boot test-apks/makhrag-1.0.27-temp.apk com.omegalampo.makhrag
shot k1-home
tap 802 1397 3; shot k2-settings
adb shell input keyevent 4; sleep 3; shot k3-back
tap 634 1021 3; shot k4-chip
tap 541 1225 5; shot k5-scheduled

adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
