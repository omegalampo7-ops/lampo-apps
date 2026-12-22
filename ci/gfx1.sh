#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/gfx1; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes) at $(adb shell date +%H:%M:%S)"; }
ui(){ adb shell uiautomator dump /sdcard/g.xml >/dev/null 2>&1; adb shell cat /sdcard/g.xml > "$OUT/$1.xml" 2>/dev/null; }
findxy(){ python3 - "$1" "$2" <<'PY'
import sys,re,xml.etree.ElementTree as ET
r=ET.parse(sys.argv[1]).getroot()
for n in r.iter('node'):
    t=((n.get('text') or '')+' '+(n.get('content-desc') or ''))
    if sys.argv[2].lower() in t.lower():
        m=list(map(int,re.findall(r'\d+',n.get('bounds') or '')))
        if len(m)==4: print((m[0]+m[2])//2,(m[1]+m[3])//2); break
PY
}
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
sleep 2
adb shell 'echo "chrome --disable-fre --no-default-browser-check --no-first-run --disable-fre-lite" > /data/local/tmp/chrome-command-line'
adb shell am set-debug-app --persistent com.android.chrome 2>&1 | tail -1
adb shell chmod 644 /data/local/tmp/chrome-command-line
URL="https://omegalampo7-ops.github.io/lampo-apps/gfx-test.html"
adb logcat -c
adb shell am start -W -a android.intent.action.VIEW -d "$URL" com.android.chrome 2>&1 | tail -3 | tee "$OUT/start.txt"
sleep 16; shot b1-first
ui b1
for w in "No thanks" "Accept" "Next" "Got it"; do xy=$(findxy "$OUT/b1.xml" "$w"); if [ -n "$xy" ]; then say "TAP '$w' -> $xy"; adb shell input tap $xy; sleep 4; fi; done
sleep 6; shot b2-page
sleep 10; shot b3-page-later
adb shell dumpsys window 2>/dev/null | grep -E "mCurrentFocus" | head -2 | tee "$OUT/focus.txt"
adb logcat -d -v time > "$OUT/logcat.txt" 2>&1 || true
grep -a "GFXTEST" "$OUT/logcat.txt" | head -20 | tee "$OUT/gfxtest-log.txt"
grep -a "CONSOLE" "$OUT/logcat.txt" | head -20 | tee "$OUT/console.txt"
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
