#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/gfx3; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes) at $(adb shell date +%H:%M:%S)"; }
ui(){ adb shell uiautomator dump /sdcard/g.xml >/dev/null 2>&1; adb shell cat /sdcard/g.xml > "$OUT/$1.xml" 2>/dev/null; }
texts(){ python3 - "$1" <<'PY'
import sys,xml.etree.ElementTree as ET
try: r=ET.parse(sys.argv[1]).getroot()
except Exception as e: print("PARSE FAIL",e); sys.exit()
o=[]
for n in r.iter('node'):
    t=(n.get('text') or '').strip(); d=(n.get('content-desc') or '').strip()
    if t or d: o.append("[%s|%s]"%(t[:90],d[:40]))
print(" || ".join(o)[:1800])
PY
}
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
say "=== clean chrome state ==="
adb shell pm clear com.android.chrome 2>&1 | tail -1
sleep 2
adb shell 'echo "chrome --disable-fre --no-default-browser-check --no-first-run --disable-fre-lite" > /data/local/tmp/chrome-command-line'
adb shell am set-debug-app --persistent com.android.chrome >/dev/null 2>&1
adb shell chmod 644 /data/local/tmp/chrome-command-line
sleep 2
URL="https://omegalampo7-ops.github.io/lampo-apps/gfx-test.html"
say "=== fetch the page from inside the emulator first ==="
adb shell "curl -s -o /dev/null -w 'emulator-curl http=%{http_code} bytes=%{size_download}\\n' $URL" 2>&1 | tail -2 | tee "$OUT/curl.txt" || say "no curl on device"
adb logcat -c
adb shell am start -W -a android.intent.action.VIEW -d "$URL" com.android.chrome 2>&1 | tail -3 | tee "$OUT/start.txt"
sleep 25; shot b1-first
ui b1; texts "$OUT/b1.xml" | tee "$OUT/b1-texts.txt"
for w in "No thanks" "Accept" "Next" "Got it"; do xy=$(findxy "$OUT/b1.xml" "$w"); if [ -n "$xy" ]; then say "TAP '$w' -> $xy"; adb shell input tap $xy; sleep 5; fi; done
sleep 20; shot b2-page
ui b2; texts "$OUT/b2.xml" | tee "$OUT/b2-texts.txt"
sleep 20; shot b3-later
ui b3; texts "$OUT/b3.xml" | tee "$OUT/b3-texts.txt"
adb logcat -d -v time > "$OUT/logcat.txt" 2>&1 || true
grep -a "CONSOLE" "$OUT/logcat.txt" | head -10 | tee "$OUT/console.txt"
grep -a "GFXTEST" "$OUT/logcat.txt" | head -10 | tee "$OUT/gfxtest-log.txt"
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== md5 ==="; md5sum "$OUT"/*.png
