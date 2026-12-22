#!/usr/bin/env bash
# makhrag 1.0.30 - all taps by coordinate read off k1-home.png (the AX tree is empty for this app).
set -uo pipefail
PKG=com.omegalampo.makhrag
OUT=/tmp/mk31; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes) at $(adb shell date +%H:%M:%S)"; }
focus(){ adb shell dumpsys window 2>/dev/null | grep -E "mCurrentFocus" | head -1 | tee -a "$OUT/focus.txt"; }
tap(){ adb shell input tap $1 $2; say "TAP $1 $2"; sleep "${3:-4}"; }
relaunch(){ adb shell am start -W -n $PKG/.MainActivity >/dev/null 2>&1; sleep 7; }
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
sleep 2
adb uninstall $PKG 2>&1 | tail -1
adb install test-apks/makhrag-1.0.30.apk 2>&1 | tee "$OUT/install.txt" | tail -2
adb logcat -c
adb shell am start -W -n $PKG/.MainActivity 2>&1 | tail -2 | tee "$OUT/start.txt"
sleep 8; shot k1-home; focus

say "############ 1. SETTINGS (293,1488) -> BACK"
tap 293 1488 5; shot k2-settings; focus
adb shell input keyevent 4; sleep 4; shot k3-after-back-settings; focus
adb shell dumpsys window 2>/dev/null | grep -E "mCurrentFocus" | head -1 | tee -a "$OUT/verdict.txt"

say "############ 2. ABOUT (787,1488) -> BACK"
adb shell dumpsys window 2>/dev/null | grep -q "com.omegalampo.makhrag" || { say "not in app, relaunching"; relaunch; }
tap 787 1488 5; shot k4-about; focus
adb shell input keyevent 4; sleep 4; shot k5-after-back-about; focus

say "############ 3. SCHEDULE after one minute -> wait screen -> top arrow"
adb shell dumpsys window 2>/dev/null | grep -q "com.omegalampo.makhrag" || { say "not in app, relaunching"; relaunch; }
tap 912 1010 2
tap 537 1203 7
shot k6-wait; focus
adb shell input tap 970 141; sleep 4; shot k7-after-arrow; focus

say "############ 4. HOME at 568dp"
adb shell wm density 304; sleep 3
adb shell am force-stop $PKG; sleep 2
adb shell am start -W -n $PKG/.MainActivity >/dev/null 2>&1; sleep 8
shot k8-home-568dp
adb shell input swipe 540 1400 540 600 400; sleep 2
adb shell input swipe 540 1400 540 600 400; sleep 2
shot k9-home-568dp-bottom
adb shell wm density 480; sleep 3
shot k10-after-density-reset

adb logcat -d -v time > "$OUT/logcat.txt" 2>&1 || true
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
