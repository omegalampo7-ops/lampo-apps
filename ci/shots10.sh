#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/shots10; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes)"; }
tap(){ adb shell input tap $1 $2; sleep "${3:-2}"; }
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
adb shell settings put global policy_control immersive.navigation=*
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
sleep 3
boot(){ adb install -r "$1" 2>&1|tail -1; adb shell pm clear "$2" >/dev/null 2>&1; sleep 2; adb shell am start -W -n "$2/.MainActivity" 2>&1|tail -1; sleep 14; }
K(){ adb shell input tap $1 $2; sleep 1; }

say "############ MAKHRAG 1.0.28"
boot test-apks/makhrag-1.0.28.apk com.omegalampo.makhrag
shot m1-home
tap 655 1009 3
tap 540 1213 6
shot m2-scheduled
adb shell input keyevent 4; sleep 4; shot m3-back
tap 540 1397 5
shot m4-preview

say "############ FAKKA"
boot test-apks/fakka-1.1.27-final.apk com.omegalampo.fakka
shot f1-onboard
tap 107 202 4; shot f2-home
tap 792 869 4; shot f3-dialog
K 540 1026; K 540 1600; shot f4-typed-20
tap 705 1700 4; shot f5-home-20
tap 540 1363 5; shot f6-trip
tap 792 1618 5; shot f7-log

say "############ AMPER"
boot test-apks/amper-1.0.0-8c880a7f.apk com.omegalampo.amper
shot p1-home
tap 475 1595 3
K 540 672; K 204 1298; K 540 915; tap 540 1529 3
tap 731 1595 3
K 876 915; K 540 1298; tap 540 1529 3
tap 163 1595 3; K 204 724; K 540 1298; K 204 724; tap 540 1529 3
tap 163 1595 3; K 540 724; K 540 724; K 204 724; tap 540 1529 4
shot p2-two-flats
tap 990 1120 3; shot p3-one-paid
tap 990 1210 3; shot p4-both-paid

adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
