#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/calc; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes) at $(adb shell date +%H:%M:%S)"; }
PKG=com.omegalampo.calc
APK=/tmp/calc-signed.apk
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
sleep 2
say "=== network check ==="
adb shell ping -c 2 8.8.8.8 2>&1 | tail -3 | tee "$OUT/network.txt"
adb uninstall $PKG 2>&1 | tail -1
adb install "$APK" 2>&1 | tee "$OUT/install.txt" | tail -3
adb shell dumpsys package $PKG 2>/dev/null > "$OUT/dumpsys.txt"
grep -E "versionName|versionCode|minSdk|targetSdk" "$OUT/dumpsys.txt" | head -6 | tee "$OUT/version.txt"
say "=== requested permissions (merged manifest) ==="
awk '/requested permissions:/{f=1;next} f&&/^ *[a-z]/{print;next} f{exit}' "$OUT/dumpsys.txt" | tee "$OUT/permissions.txt"
adb logcat -c
adb shell am start -W -n $PKG/.Main 2>&1 | tail -4 | tee "$OUT/start.txt"
sleep 18; shot c1-open
sleep 15; shot c2-later
adb shell dumpsys window 2>/dev/null | grep -E "mCurrentFocus" | head -2 | tee "$OUT/focus.txt"
adb logcat -d -v time > "$OUT/logcat.txt" 2>&1 || true
grep -aE "Ads|AdsService|Missing application ID|AndroidRuntime|FATAL" "$OUT/logcat.txt" | tail -70 | tee "$OUT/ads-log.txt"
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
