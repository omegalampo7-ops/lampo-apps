#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/shots; mkdir -p "$OUT"
say(){ echo "$*" | tee -a "$OUT/makh2.log"; }
shot(){ adb exec-out screencap -p > "$OUT/$1"; say "SHOT $1 $(stat -c%s "$OUT/$1" 2>/dev/null)"; }
adb install -r -g /tmp/makhrag.apk >/dev/null 2>&1
adb shell svc wifi disable >/dev/null 2>&1
adb shell svc data disable >/dev/null 2>&1
adb shell settings put global airplane_mode_on 1 >/dev/null 2>&1
adb shell am broadcast -a android.intent.action.AIRPLANE_MODE --ez state true >/dev/null 2>&1
sleep 3
adb shell dumpsys connectivity 2>/dev/null | grep -c "NetworkAgentInfo" | sed 's/^/NET_AGENTS /' | tee -a "$OUT/makh2.log"
adb shell am start -W -n com.omegalampo.makhrag/.MainActivity >/dev/null 2>&1
sleep 10
shot s1.png
adb shell input tap 826 1874
sleep 5
shot s2.png
adb shell input tap 826 1874
sleep 2
shot s3.png
adb shell input keyevent 4; sleep 2
shot s4.png
adb logcat -d 2>/dev/null | grep -aiE "ads|admob" | tail -8 | tee -a "$OUT/makh2.log"
say DONE
