#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/fc; mkdir -p "$OUT"
say(){ echo "$*"; }
SZ=$(adb shell wm size 2>/dev/null | tr -d '\r' | sed 's/.*: //')
W=${SZ%x*}; H=${SZ#*x}
if [ -z "${W:-}" ] || [ -z "${H:-}" ]; then W=1080; H=1920; say "SCREEN_FALLBACK ${W}x${H}"; else say "SCREEN ${W}x${H}"; fi
tap(){ say "TAP $1 $2 -> $((W*$1/1000)) $((H*$2/1000))"; adb shell input tap $((W*$1/1000)) $((H*$2/1000)); sleep 3; }
adb install -r apks/fakka.apk || say INSTALL_FAKKA_FAIL
adb install -r apks/hadouta.apk || say INSTALL_HADOUTA_FAIL
adb shell am start -n com.omegalampo.fakka/.MainActivity >/dev/null 2>&1
sleep 10
adb shell dumpsys window | grep -i mCurrentFocus | tr -d '\r' || true
adb exec-out screencap -p > "$OUT/fakka-01-home.png"
tap 306 863
adb exec-out screencap -p > "$OUT/fakka-02-about.png"
adb shell am start -n com.omegalampo.hadouta/.MainActivity >/dev/null 2>&1
sleep 10
adb shell dumpsys window | grep -i mCurrentFocus | tr -d '\r' || true
adb exec-out screencap -p > "$OUT/hadouta-01-library.png"
tap 170 237
adb exec-out screencap -p > "$OUT/hadouta-02-reader.png"
adb shell input keyevent KEYCODE_BACK
sleep 3
tap 500 940
adb exec-out screencap -p > "$OUT/hadouta-03-about.png"
ls -l "$OUT"
say DONE
# negtest 1797822292
