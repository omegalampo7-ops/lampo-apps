#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/abyss3; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes)"; }
ui(){ adb shell uiautomator dump /sdcard/w.xml >/dev/null 2>&1; adb shell cat /sdcard/w.xml > "$OUT/$1.xml" 2>/dev/null; say "UI $1 ($(wc -c < "$OUT/$1.xml") bytes)"; }
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
adb shell pm clear com.android.chrome >/dev/null 2>&1; sleep 2
adb shell 'echo "chrome --disable-fre --no-default-browser-check --no-first-run --disable-fre-lite" > /data/local/tmp/chrome-command-line'
adb shell am set-debug-app --persistent com.android.chrome >/dev/null 2>&1
adb shell chmod 644 /data/local/tmp/chrome-command-line
sleep 2
URL="https://omegalampo7-ops.github.io/abyss-whisper-game/"
curl -s "$URL" -o "$OUT/page.html"; wc -c < "$OUT/page.html" | tee "$OUT/page-size.txt"; sha256sum "$OUT/page.html" | tee -a "$OUT/page-size.txt"
adb logcat -c
adb shell am start -W -a android.intent.action.VIEW -d "$URL" com.android.chrome 2>&1 | tail -2 | tee "$OUT/start.txt"
sleep 20
ui w1
for w in "No thanks" "Accept" "Next" "Got it"; do
  xy=$(python3 - "$OUT/w1.xml" "$w" <<'PY'
import sys,re,xml.etree.ElementTree as ET
r=ET.parse(sys.argv[1]).getroot()
for n in r.iter('node'):
    t=((n.get('text') or '')+' '+(n.get('content-desc') or ''))
    if sys.argv[2].lower() in t.lower():
        m=list(map(int,re.findall(r'\d+',n.get('bounds') or '')))
        if len(m)==4: print((m[0]+m[2])//2,(m[1]+m[3])//2); break
PY
)
  if [ -n "$xy" ]; then say "TAP '$w' -> $xy"; adb shell input tap $xy; sleep 5; fi
done
say "=== wait then dump for aw-diag ==="
sleep 6; ui w2; shot s1
sleep 6; ui w3; shot s2
say "=== aw-diag search ==="
for f in w1 w2 w3; do echo "-- $f"; grep -o 'resource-id="[^"]*aw[^"]*"' "$OUT/$f.xml" 2>/dev/null | head -3; grep -o 'text="AW [^"]*"' "$OUT/$f.xml" 2>/dev/null | head -3; done | tee "$OUT/aw-diag.txt"
say "=== any node containing AW ==="
python3 - "$OUT" <<'PY'
import sys,xml.etree.ElementTree as ET,os
for f in ['w1','w2','w3']:
    p=os.path.join(sys.argv[1],f+'.xml')
    try: r=ET.parse(p).getroot()
    except Exception as e: print(f,'PARSE FAIL',e); continue
    hits=0
    for n in r.iter('node'):
        blob=' '.join((n.get('text') or '',n.get('content-desc') or '',n.get('resource-id') or ''))
        if 'AW' in blob or 'aw-diag' in blob or 'canvas=' in blob:
            print(f,'|',blob.strip()[:300]); hits+=1
    print(f,'hits',hits)
PY
adb logcat -d -v time > "$OUT/logcat.txt" 2>&1 || true
echo "GL_INVALID_VALUE=$(grep -ac GL_INVALID_VALUE "$OUT/logcat.txt")" | tee "$OUT/gl.txt"
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== md5 ==="; md5sum "$OUT"/*.png
