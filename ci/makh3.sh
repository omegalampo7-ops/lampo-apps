#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/shots; mkdir -p "$OUT"
say(){ echo "$*" | tee -a "$OUT/makh3.log"; }
adb install -r -g /tmp/makhrag.apk >/dev/null 2>&1
adb shell svc wifi disable >/dev/null 2>&1
adb shell svc data disable >/dev/null 2>&1
sleep 3
adb logcat -c 2>/dev/null || true
adb shell am start -W -n com.omegalampo.makhrag/.MainActivity >/dev/null 2>&1
sleep 8
adb exec-out screencap -p > "$OUT/n1.png"; say "SHOT n1 $(stat -c%s "$OUT/n1.png")"
adb shell dumpsys window 2>/dev/null | grep -E "mCurrentFocus|mFocusedApp" | head -2 | tee -a "$OUT/makh3.log"
adb logcat -d > "$OUT/full-offline.log" 2>/dev/null
say "OFFLINE_FATAL $(grep -ac 'FATAL EXCEPTION' "$OUT/full-offline.log")"
grep -a -A14 'FATAL EXCEPTION' "$OUT/full-offline.log" | head -20 | tee -a "$OUT/makh3.log"
adb shell am start -W -n com.omegalampo.makhrag/.MainActivity >/dev/null 2>&1
sleep 5
adb shell dumpsys window 2>/dev/null | grep -E "mCurrentFocus" | head -1 | tee -a "$OUT/makh3.log"
adb exec-out screencap -p > "$OUT/n2.png"; say "SHOT n2 $(stat -c%s "$OUT/n2.png")"
say DONE
