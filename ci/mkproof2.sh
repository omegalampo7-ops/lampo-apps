#!/usr/bin/env bash
set -uo pipefail
PKG=com.omegalampo.makhrag
OUT=/tmp/mkproof22; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes) at $(adb shell date +%H:%M:%S)"; }
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
sleep 2
adb uninstall $PKG 2>&1 | tail -1
adb install test-apks/makhrag-plain-proof.apk 2>&1 | tee "$OUT/install.txt" | tail -2
adb shell dumpsys package $PKG 2>/dev/null > "$OUT/dumpsys.txt"
awk '/requested permissions:/{f=1;next} f&&/^ *[a-z]/{print;next} f{exit}' "$OUT/dumpsys.txt" | tee "$OUT/permissions.txt"
say "PERMS: $(wc -l < "$OUT/permissions.txt")"
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS 2>&1 | tail -1 | tee "$OUT/grant.txt"
adb logcat -c
adb shell am start -W -n $PKG/.MainActivity 2>&1 | tail -2 | tee "$OUT/start.txt"
sleep 8; shot m1-home
say "=== schedule after one minute (912,1010) then (537,1203) ==="
adb shell input tap 912 1010; sleep 2
adb shell input tap 537 1203; sleep 6
shot m2-wait
say "=== wait for the notification (75s) ==="
sleep 75
adb shell dumpsys notification --noredact 2>/dev/null | grep -A12 "$PKG" | head -40 | tee "$OUT/notification.txt"
adb shell cmd statusbar expand-notifications 2>&1 | tail -1
sleep 3; shot m3-shade
say "=== tap the notification (device 540,400) ==="
adb shell input tap 540 780; sleep 6; shot m4-call
say "=== end the call: try 540,1500 then 540,1700 ==="
adb shell input tap 540 1650; sleep 3; shot m5-after-end1
adb shell input tap 540 1400; sleep 3; shot m6-after-end2
adb shell input keyevent 4; sleep 3; shot m7-back
adb shell dumpsys notification --noredact 2>/dev/null | grep -c "$PKG" | tee -a "$OUT/notification.txt"
adb shell dumpsys window 2>/dev/null | grep -E "mCurrentFocus" | head -1 | tee "$OUT/focus.txt"
adb logcat -d -v time > "$OUT/logcat.txt" 2>&1 || true
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
grep -aE "FATAL|AndroidRuntime" "$OUT/logcat.txt" | head -10 | tee "$OUT/fatal.txt"
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
