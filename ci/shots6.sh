#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/shots6; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes)"; }
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
sleep 2
boot(){ adb install -r "$1" 2>&1|tail -2; adb shell pm clear "$2" >/dev/null 2>&1; sleep 2; adb shell am start -W -n "$2/.MainActivity" 2>&1|tail -2; sleep 13; }

say "############ FAKKA"
boot test-apks/fakka-1.1.27-final.apk com.omegalampo.fakka
shot n1-onboard
adb shell input tap 107 202; sleep 4; shot n2-skip
adb shell input tap 541 1545; sleep 3; shot n3-next1
adb shell input tap 541 1545; sleep 3; shot n4-next2
adb shell input tap 541 1545; sleep 3; shot n5-next3
adb shell input tap 541 1545; sleep 4; shot n6-next4

say "############ HADOUTA"
boot test-apks/hadouta-1313.apk com.omegalampo.hadouta
shot o1-home
adb shell input tap 208 594; sleep 5; shot o2-read
adb shell input tap 540 1700; sleep 3; shot o3-next
adb shell input tap 540 1700; sleep 3; shot o4-next2
adb shell input tap 540 1700; sleep 3; shot o5-next3

say "############ MAKHRAG"
boot test-apks/makhrag-1.0.27-temp.apk com.omegalampo.makhrag
shot q1-home
adb shell input tap 634 1021; sleep 3; shot q2-chip
adb shell input tap 541 1225; sleep 5; shot q3-scheduled
sleep 4; shot q4-scheduled2

say "############ AMPER dialog recon"
boot test-apks/amper-1.0.0-8c880a7f.apk com.omegalampo.amper
shot s1-home
adb shell input tap 465 1579; sleep 4; shot s2-price-dialog
adb shell input tap 540 900; sleep 3; shot s3-tap900
adb shell input tap 540 1200; sleep 3; shot s4-tap1200

adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
