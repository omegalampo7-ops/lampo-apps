#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/tlf14; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes)"; }
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
sleep 2
say "=== hashes of the two APKs the runner got ==="
sha256sum test-apks/tlf10.apk test-apks/tlf13.apk | tee "$OUT/apk-hashes.txt"
say "=== install 1.1 fresh ==="
adb install -r test-apks/tlf10.apk 2>&1 | tail -2
adb shell pm clear com.omegalampo.lastfrontier >/dev/null 2>&1; sleep 2
adb logcat -c
adb shell am start -W -n com.omegalampo.lastfrontier/.Main 2>&1 | tail -2
sleep 12; shot u1-title11
adb shell input tap 887 690; sleep 9; shot u2-game11
say "=== bag on 1.1 before any change ==="
adb shell input tap 1575 68; sleep 3; shot u3-bag11-before
adb shell input keyevent 4; sleep 2
say "=== change the inventory: use the held torch twice ==="
adb shell input tap 1007 620; sleep 2
adb shell input tap 1007 620; sleep 3; shot u4-used
adb shell input tap 1575 68; sleep 3; shot u5-bag11-after-change
adb shell input keyevent 4; sleep 2
adb shell am force-stop com.omegalampo.lastfrontier; sleep 4
say "=== UPGRADE to 1.2 over 1.1, no clear ==="
adb install -r test-apks/tlf13.apk 2>&1 | tail -2
adb shell dumpsys package com.omegalampo.lastfrontier 2>/dev/null | grep -E "versionName|versionCode" | head -4 | tee "$OUT/version-after-upgrade.txt"
adb shell am start -W -n com.omegalampo.lastfrontier/.Main 2>&1 | tail -2
sleep 13; shot u6-title12
say "=== Continue on 1.2 ==="
adb shell input tap 887 690; sleep 10; shot u7-game12
sleep 3; shot u8-game12b
say "=== look around for trunks ==="
adb shell input swipe 1300 700 500 700 2500; sleep 3; shot u9-panned
adb shell input swipe 1300 700 500 700 2500; sleep 3; shot u10-panned2
say "=== bag on 1.2 after the upgrade ==="
adb shell input tap 1575 68; sleep 3; shot u11-bag12
adb logcat -d -v time > "$OUT/logcat-full.txt" 2>&1 || true
grep -aE "UHCON" "$OUT/logcat-full.txt" | head -8 | tee "$OUT/uhcon.txt"
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
