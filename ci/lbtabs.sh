#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/shots; mkdir -p "$OUT"
say(){ echo "$*" | tee -a "$OUT/lbtabs.log"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 $(stat -c%s "$OUT/$1.png")"; }

# BEFORE: the shipped build
adb install -r -g /tmp/old.apk >/dev/null 2>&1 || say "INSTALL_OLD_FAIL"
adb shell am start -W -n com.omegasong.lampbook/.Main >/dev/null 2>&1
sleep 12; shot before-tabs
adb shell dumpsys window | grep mCurrentFocus | head -1 | tr -d '\r' | tee -a "$OUT/lbtabs.log"

# AFTER: this build
adb uninstall com.omegasong.lampbook >/dev/null 2>&1
adb install -r -g /tmp/new.apk >/dev/null 2>&1 || say "INSTALL_NEW_FAIL"
adb shell am start -W -n com.omegasong.lampbook/.Main >/dev/null 2>&1
sleep 12; shot after-tabs
adb shell dumpsys window | grep mCurrentFocus | head -1 | tr -d '\r' >> "$OUT/lbtabs.log"
adb logcat -d > "$OUT/lbtabs-full.log" 2>/dev/null
say "FATAL_COUNT $(grep -ac 'FATAL EXCEPTION' "$OUT/lbtabs-full.log")"
say DONE
