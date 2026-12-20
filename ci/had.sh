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
# story
adb shell input tap 540 1906; sleep 4; shot j1-editor
adb shell input text "TESTSTORY42"; sleep 1
adb shell input keyevent 66; sleep 1
adb shell input text "LINE-ONE-ALPHA"; sleep 1
adb shell input keyevent 66; sleep 1
adb shell input text "LINE-TWO-BETA"; sleep 1
shot j2-typed
adb shell input keyevent 4; sleep 3; shot j3-saved
adb shell dumpsys window | grep mCurrentFocus | head -1 | tr -d '\r' | tee -a "$OUT/had.log"
# export
adb shell input tap 540 2097; sleep 4
adb shell input tap 757 1801; sleep 5; shot j4-export
adb shell dumpsys window | grep mCurrentFocus | head -1 | tr -d '\r' | tee -a "$OUT/had.log"
say "FILES1 $(adb shell 'ls -l /sdcard/Download /sdcard/Android/data/com.omegalampo.hadouta/files /sdcard/Documents 2>/dev/null' | tr '\n' ';')"
