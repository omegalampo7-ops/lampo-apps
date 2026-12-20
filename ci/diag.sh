#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/shots; mkdir -p "$OUT"
say(){ echo "$*" | tee -a "$OUT/diag.log"; }
{ echo "=== IMAGE ==="; adb shell getprop ro.build.version.release; adb shell getprop ro.product.name; adb shell getprop ro.build.flavor; adb shell getprop ro.product.device; echo "=== GMS PACKAGES ==="; adb shell pm list packages 2>/dev/null | grep -iE "gms|vending|gsf" ; echo "=== GMS VERSION ==="; adb shell dumpsys package com.google.android.gms 2>/dev/null | grep -m1 versionName; } | tee -a "$OUT/diag.log"
adb shell svc wifi disable >/dev/null 2>&1; adb shell svc data disable >/dev/null 2>&1
adb shell settings put global airplane_mode_on 1 >/dev/null 2>&1
adb shell am broadcast -a android.intent.action.AIRPLANE_MODE --ez state true >/dev/null 2>&1
sleep 3
for spec in "fakka-1.1.13:com.omegalampo.fakka" "fakka-1.1.12-140c1e77:com.omegalampo.fakka" "hadouta-1.2.3:com.omegalampo.hadouta" "hadouta-1.2.2-a397b360:com.omegalampo.hadouta" "makhrag-1.0.18:com.omegalampo.makhrag" "makhrag-1.0.16-d940fefa:com.omegalampo.makhrag"; do
  f="${spec%%:*}"; pkg="${spec##*:}"
  adb uninstall "$pkg" >/dev/null 2>&1
  adb install -r -g "/tmp/apks/$f.apk" >/dev/null 2>&1 || say "INSTALL_FAIL $f"
  adb logcat -c 2>/dev/null || true
  adb shell am start -W -n "$pkg/.MainActivity" >/dev/null 2>&1
  sleep 8
  focus=$(adb shell dumpsys window 2>/dev/null | grep mCurrentFocus | head -1 | tr -d '\r')
  adb exec-out screencap -p > "$OUT/$f.png"
  adb logcat -d > "$OUT/$f.log" 2>/dev/null
  fatal=$(grep -ac 'FATAL EXCEPTION' "$OUT/$f.log" 2>/dev/null)
  say "RESULT $f fatal=$fatal focus=$focus"
  grep -a -A15 'FATAL EXCEPTION' "$OUT/$f.log" 2>/dev/null | head -18 >> "$OUT/diag.log"
  adb uninstall "$pkg" >/dev/null 2>&1
done
say DONE
