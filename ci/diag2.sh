#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/shots; mkdir -p "$OUT"
say(){ echo "$*" | tee -a "$OUT/diag2.log"; }
{ echo "=== IMAGE ==="; adb shell getprop ro.build.version.release; adb shell getprop ro.product.name; adb shell getprop ro.build.flavor; echo "=== GMS ==="; adb shell pm list packages 2>/dev/null | grep -iE "gms|vending|gsf"; echo "=== GMS VER ==="; adb shell dumpsys package com.google.android.gms 2>/dev/null | grep -m1 versionName; } | tee -a "$OUT/diag2.log"
adb shell svc wifi disable >/dev/null 2>&1; adb shell svc data disable >/dev/null 2>&1
adb shell settings put global airplane_mode_on 1 >/dev/null 2>&1
adb shell am broadcast -a android.intent.action.MAIN --ez state true >/dev/null 2>&1
sleep 3
for spec in "fakka-1.1.14:com.omegalampo.fakka" "hadouta-1.2.4:com.omegalampo.hadouta" "makhrag-1.0.19:com.omegalampo.makhrag"; do
  f="${spec%%:*}"; pkg="${spec##*:}"
  adb uninstall "$pkg" >/dev/null 2>&1
  adb install -r -g "/tmp/apks/$f.apk" >/dev/null 2>&1 || say "INSTALL_FAIL $f"
  adb logcat -c 2>/dev/null || true
  adb shell am start -W -n "$pkg/.MainActivity" >/dev/null 2>&1
  sleep 9
  focus=$(adb shell dumpsys window 2>/dev/null | grep mCurrentFocus | head -1 | tr -d '\r')
  adb exec-out screencap -p > "$OUT/$f-main.png"
  adb logcat -d > "$OUT/$f.log" 2>/dev/null
  say "RESULT $f fatal=$(grep -ac 'FATAL EXCEPTION' "$OUT/$f.log" 2>/dev/null) focus=$focus"
  grep -a -A15 'FATAL EXCEPTION' "$OUT/$f.log" 2>/dev/null | head -18 >> "$OUT/diag2.log"
  adb shell input tap 826 1874
  sleep 4
  adb exec-out screencap -p > "$OUT/$f-settings.png"
  adb shell dumpsys window 2>/dev/null | grep mCurrentFocus | head -1 | tr -d '\r' >> "$OUT/diag2.log"
  adb uninstall "$pkg" >/dev/null 2>&1
done
say DONE
