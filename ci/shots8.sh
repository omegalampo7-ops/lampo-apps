#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/shots8; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes)"; }
tap(){ adb shell input tap $1 $2; sleep "${3:-2}"; }
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
adb shell settings put global policy_control immersive.navigation=*
sleep 2
boot(){ adb install -r "$1" 2>&1|tail -2; adb shell pm clear "$2" >/dev/null 2>&1; sleep 2; adb shell am start -W -n "$2/.MainActivity" 2>&1|tail -2; sleep 13; }
K(){ tap $1 $2 1; }   # keypad tap, short settle

say "############ AMPER real numbers"
boot test-apks/amper-1.0.0-8c880a7f.apk com.omegalampo.amper
shot a1-home
tap 475 1595 3; shot a2-price-dialog
K 540 724; K 204 1298; K 540 915; shot a3-price-typed
tap 540 1529 3; shot a4-home-price
tap 731 1595 3; shot a5-amp-dialog
K 876 915; K 540 1298; shot a6-amp-typed
tap 540 1529 3; shot a7-home-amp
say "=== two flats ==="
tap 163 1595 3; K 204 724; K 540 1298; K 204 724; tap 540 1529 3
tap 163 1595 3; K 540 724; K 540 724; K 204 724; tap 540 1529 4; shot a8-home-2flats
tap 1040 1141 3; shot a9-one-paid
adb shell input swipe 540 1400 540 900 400; sleep 3; shot a10-scrolled

say "############ FAKKA"
boot test-apks/fakka-1.1.27-final.apk com.omegalampo.fakka
shot b1-onboard
tap 107 202 3; shot b2-home
tap 792 869 3; shot b3-custom-dialog
K 540 724; K 540 1298; shot b4-custom-typed
tap 540 1529 3; shot b5-home-20
tap 540 1363 4; shot b6-trip
tap 792 1618 4; shot b7-log

say "############ MAKHRAG"
boot test-apks/makhrag-1.0.27-temp.apk com.omegalampo.makhrag
shot c1-home
tap 655 1009 3; shot c2-chip5
tap 540 1213 6; shot c3-scheduled
tap 157 1009 3; tap 540 1213 6; shot c4-scheduled-30
tap 790 1468 4; shot c5-settings
adb shell input keyevent 4; sleep 3; shot c6-back

say "############ HADOUTA with nav hidden"
boot test-apks/hadouta-1313.apk com.omegalampo.hadouta
shot e1-home
tap 208 594 4; shot e2-reader
tap 541 1245 3; shot e3-choice

adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
