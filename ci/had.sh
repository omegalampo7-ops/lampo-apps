#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/shots; mkdir -p "$OUT"
say(){ echo "$*" | tee -a "$OUT/had.log"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 $(stat -c%s "$OUT/$1.png")"; }
cd /tmp
for p in aa ab ac ad ae; do curl -fsSL -o /tmp/p-$p "https://raw.githubusercontent.com/omegalampo7-ops/lampo-apps/main/apps/hpart-$p"; done
cat /tmp/p-aa /tmp/p-ab /tmp/p-ac /tmp/p-ad /tmp/p-ae > /tmp/hadouta.apk
adb install -r -g /tmp/hadouta.apk > "$OUT/install.log" 2>&1 || say "INSTALL_FAIL"
adb shell svc wifi disable >/dev/null 2>&1; adb shell svc data disable >/dev/null 2>&1
adb shell settings put global airplane_mode_on 1 >/dev/null 2>&1
sleep 2
adb shell am start -W -n com.omegalampo.hadouta/.MainActivity >/dev/null 2>&1
sleep 9
adb shell input tap 540 1906; sleep 3
adb shell input tap 540 1026; sleep 1
adb shell input text "TESTSTORY42"; sleep 2
adb shell input tap 889 984; sleep 4; shot m1-after-ok
adb shell dumpsys window | grep mCurrentFocus | head -1 | tr -d '\r' | tee -a "$OUT/had.log"
adb shell input keyevent 4; sleep 3; shot m2-home
adb shell dumpsys window | grep mCurrentFocus | head -1 | tr -d '\r' >> "$OUT/had.log"
adb shell input tap 540 2097; sleep 4; shot m3-about
adb shell input tap 757 1801; sleep 5; shot m4-export
adb shell dumpsys window | grep mCurrentFocus | head -1 | tr -d '\r' >> "$OUT/had.log"
say "FILES $(adb shell 'ls -l /sdcard/Download /sdcard/Documents /sdcard/Android/data/com.omegalampo.hadouta/files /sdcard/Android/data/com.omegalampo.hadouta/files/* 2>/dev/null' | tr '\n' ';')"
adb logcat -d > "$OUT/had.logcat" 2>/dev/null
say "FATAL $(grep -ac 'FATAL EXCEPTION' "$OUT/had.logcat")"
say DONE
