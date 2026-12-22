#!/usr/bin/env bash
# gradle_ads: build the Ads proof with Gradle, inspect it, then run it on the emulator.
set -uo pipefail
OUT=/tmp/gads2; mkdir -p "$OUT"
say(){ echo "$*"; }
PKG=com.omegalampo.adsproof
APK_DEBUG=/tmp/lampo-apps/gradle-ads-proof/app/build/outputs/apk/debug/app-debug.apk
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes) at $(adb shell date +%H:%M:%S)"; }

say "############ 1. INSTALL THE DEBUG BUILD"
adb uninstall $PKG 2>&1 | tail -1
adb install "$APK_DEBUG" 2>&1 | tee "$OUT/install.txt" | tail -3
adb shell dumpsys package $PKG 2>/dev/null > "$OUT/dumpsys.txt"
grep -E "versionName|versionCode|minSdk|targetSdk" "$OUT/dumpsys.txt" | head -6 | tee "$OUT/version.txt"
say "=== requested permissions (merged from the Ads SDK) ==="
awk '/requested permissions:/{f=1;next} f&&/^ *[a-z]/{print;next} f{exit}' "$OUT/dumpsys.txt" | tee "$OUT/permissions.txt"
say "PERM COUNT: $(wc -l < "$OUT/permissions.txt")"

say "############ 2. LAUNCH"
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
sleep 2
adb logcat -c
adb shell am start -W -n $PKG/.Main 2>&1 | tail -4 | tee "$OUT/start.txt"
sleep 20; shot g1-open
sleep 15; shot g2-later
adb shell dumpsys window 2>/dev/null | grep -E "mCurrentFocus" | head -2 | tee "$OUT/focus.txt"

say "############ 3. WHAT THE SDK SAID"
adb logcat -d -v time > "$OUT/logcat.txt" 2>&1 || true
grep -aE "ADSPROOF|Ads|AdsService|AndroidRuntime|FATAL" "$OUT/logcat.txt" | tail -60 | tee "$OUT/ads-log.txt"
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
