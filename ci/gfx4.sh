#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/gfx4; mkdir -p "$OUT"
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
    if t or d: o.append("[%s|%s]"%(t[:80],d[:30]))
print(" || ".join(o)[:1500])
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
pass_fre(){ for w in "No thanks" "Accept & continue" "Accept" "Next" "Got it" "Use without an account" "Continue"; do
  ui fre; xy=$(findxy "$OUT/fre.xml" "$w"); if [ -n "$xy" ]; then say "TAP '$w' -> $xy"; adb shell input tap $xy; sleep 5; fi; done; }

adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
adb shell pm clear com.android.chrome 2>&1 | tail -1
sleep 2
adb shell 'echo "chrome --disable-fre --no-default-browser-check --no-first-run --disable-fre-lite" > /data/local/tmp/chrome-command-line'
adb shell am set-debug-app --persistent com.android.chrome >/dev/null 2>&1
adb shell chmod 644 /data/local/tmp/chrome-command-line
sleep 2
say "=== CONTROL A: plain page, no canvas at all ==="
adb logcat -c
adb shell am start -W -a android.intent.action.VIEW -d "https://omegalampo7-ops.github.io/lampo-apps/" com.android.chrome 2>&1 | tail -2 | tee "$OUT/start.txt"
sleep 20; shot a1-plain
ui a1; texts "$OUT/a1.xml" | tee "$OUT/a1-texts.txt"
pass_fre
sleep 10; shot a2-plain
ui a2; texts "$OUT/a2.xml" | tee "$OUT/a2-texts.txt"

say "=== CONTROL B: the gfx page in the SAME chrome ==="
adb shell am start -a android.intent.action.VIEW -d "https://omegalampo7-ops.github.io/lampo-apps/gfx-test.html" com.android.chrome 2>&1 | tail -2
sleep 25; shot b1-gfx
ui b1; texts "$OUT/b1.xml" | tee "$OUT/b1-texts.txt"
sleep 10; shot b2-gfx
ui b2; texts "$OUT/b2.xml" | tee "$OUT/b2-texts.txt"

say "=== CONTROL C: chrome://gpu ==="
adb shell am start -a android.intent.action.VIEW -d "chrome://gpu" com.android.chrome 2>&1 | tail -2
sleep 15; shot c1-gpu
ui c1; texts "$OUT/c1.xml" | tee "$OUT/c1-texts.txt"

say "=== logs ==="
adb logcat -d -v time > "$OUT/logcat.txt" 2>&1 || true
grep -a "CONSOLE" "$OUT/logcat.txt" | head -10 | tee "$OUT/console.txt"
grep -aiE "swiftshader|WebGL|GL_INVALID_VALUE|gpu_process|fallback to software" "$OUT/logcat.txt" | head -25 | tee "$OUT/gpu-log.txt"
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== md5 ==="; md5sum "$OUT"/*.png
