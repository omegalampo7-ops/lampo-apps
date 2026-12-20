#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/shots; mkdir -p "$OUT"
say(){ echo "$*" | tee -a "$OUT/diag3.log"; }
adb install -r -g /tmp/lampo-note.apk >/dev/null 2>&1 || say "INSTALL_FAIL"
adb shell svc wifi disable >/dev/null 2>&1; adb shell svc data disable >/dev/null 2>&1
adb shell settings put global airplane_mode_on 1 >/dev/null 2>&1
sleep 3
adb logcat -c 2>/dev/null || true
adb shell am start -W -n com.lampo.note/com.lampo.note.MainActivity >/dev/null 2>&1
sleep 12
adb exec-out screencap -p > "$OUT/ln-offline-1.png"; say "SHOT1 $(stat -c%s "$OUT/ln-offline-1.png")"
adb shell dumpsys window 2>/dev/null | grep mCurrentFocus | head -1 | tr -d '\r' | tee -a "$OUT/diag3.log"
adb logcat -d > "$OUT/ln-offline.log" 2>/dev/null
say "FATAL_COUNT $(grep -ac 'FATAL EXCEPTION' "$OUT/ln-offline.log")"
grep -a -A15 'FATAL EXCEPTION' "$OUT/ln-offline.log" 2>/dev/null | head -18 >> "$OUT/diag3.log"
adb shell input tap 540 1200; sleep 3
adb exec-out screencap -p > "$OUT/ln-offline-2.png"; say "SHOT2 $(stat -c%s "$OUT/ln-offline-2.png")"
adb shell dumpsys window 2>/dev/null | grep mCurrentFocus | head -1 | tr -d '\r' >> "$OUT/diag3.log"
say DONE
