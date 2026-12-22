#!/usr/bin/env bash
# abyss2: ABYSS WHISPER web game in Chrome on a real Android emulator.
set -uo pipefail
OUT=/tmp/abyss2; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; local c="?"; if command -v convert >/dev/null 2>&1; then c=$(convert "$OUT/$1.png" -alpha off -format "%k" info: 2>/dev/null); elif command -v magick >/dev/null 2>&1; then c=$(magick "$OUT/$1.png" -alpha off -format "%k" info: 2>/dev/null); fi
  say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes) distinct_colors=$c at $(adb shell date +%H:%M:%S)"; echo "$1 colors=$c" >> "$OUT/colors.txt"; }
ui(){ adb shell uiautomator dump /sdcard/a.xml >/dev/null 2>&1; adb shell cat /sdcard/a.xml > "$OUT/$1.xml" 2>/dev/null; say "UI $1 ($(wc -c < "$OUT/$1.xml") bytes)"; }
texts(){ python3 - "$1" <<'PY'
import sys,xml.etree.ElementTree as ET
try: r=ET.parse(sys.argv[1]).getroot()
except Exception as e: print("PARSE FAIL",e); sys.exit()
out=[]
for n in r.iter('node'):
    t=(n.get('text') or '').strip(); d=(n.get('content-desc') or '').strip(); b=n.get('bounds') or ''
    if t or d: out.append("[%s|%s]%s"%(t[:40],d[:30],b))
print(" || ".join(out)[:2000])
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
sleep 2
say "=== chrome present? ==="
adb shell pm list packages | grep -i chrome | tee "$OUT/chrome-pkg.txt"
adb shell dumpsys package com.android.chrome 2>/dev/null | grep -E "versionName" | head -2 | tee -a "$OUT/chrome-pkg.txt"

say "=== skip chrome first-run ==="
adb shell 'echo "chrome --disable-fre --no-default-browser-check --no-first-run --disable-fre-lite" > /data/local/tmp/chrome-command-line'
adb shell am set-debug-app --persistent com.android.chrome 2>&1 | tail -1
adb shell chmod 644 /data/local/tmp/chrome-command-line

URL="https://omegalampo7-ops.github.io/abyss-whisper-game/"
say "=== connectivity ==="
adb shell ping -c 2 8.8.8.8 2>&1 | tail -3
adb logcat -c
say "=== open in chrome ==="
adb shell am start -W -a android.intent.action.VIEW -d "$URL" com.android.chrome 2>&1 | tail -4 | tee "$OUT/start.txt"
sleep 18; shot a1-first
ui a1; texts "$OUT/a1.xml" | tee "$OUT/a1-texts.txt"

say "=== if a first-run/consent screen is up, push through it ==="
for w in "Accept" "accept" "Next" "No thanks" "Got it" "Use without" "موافق"; do
  xy=$(findxy "$OUT/a1.xml" "$w"); if [ -n "$xy" ]; then say "TAP '$w' -> $xy"; adb shell input tap $xy; sleep 4; fi
done
sleep 4; shot a2-after-consent
ui a2; texts "$OUT/a2.xml" | tee "$OUT/a2-texts.txt"

say "=== tap start ==="
xy=$(findxy "$OUT/a2.xml" "start"); [ -z "$xy" ] && xy=$(findxy "$OUT/a2.xml" "ابدأ"); [ -z "$xy" ] && xy=$(findxy "$OUT/a2.xml" "play")
if [ -n "$xy" ]; then say "TAP start -> $xy"; adb shell input tap $xy; else say "no start button in AX tree - tapping centre"; adb shell input tap 540 1100; fi
sleep 8; shot a3-game
ui a3; texts "$OUT/a3.xml" | tee "$OUT/a3-texts.txt"
adb shell input tap 540 1400; sleep 4; shot a4-tap1
adb shell input tap 540 900; sleep 4; shot a5-tap2

say "=== JS console / chromium log ==="
adb logcat -d -v time > "$OUT/logcat.txt" 2>&1 || true
grep -aiE "chromium|CONSOLE|Uncaught|SyntaxError|TypeError|ReferenceError" "$OUT/logcat.txt" | head -60 | tee "$OUT/js-errors.txt"
say "=== crash ==="
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true; cat "$OUT/crash.txt"
say "=== colors ==="; cat "$OUT/colors.txt"
say "=== GL error counters ==="
echo "GL_INVALID_VALUE_lines=$(grep -ac GL_INVALID_VALUE "$OUT/logcat.txt")" | tee "$OUT/gl-counts.txt"
echo "glFramebufferTexture2D_lines=$(grep -ac glFramebufferTexture2D "$OUT/logcat.txt")" | tee -a "$OUT/gl-counts.txt"
echo "CONSOLE_lines=$(grep -ac CONSOLE "$OUT/logcat.txt")" | tee -a "$OUT/gl-counts.txt"
say "=== watchdog hunt ==="
grep -aiE "watchdog|abyss|dpr|pixelRatio|canvas.*black|fallback" "$OUT/logcat.txt" | head -40 | tee "$OUT/watchdog.txt"
say "=== raw page bytes ==="
curl -s "$URL" -o "$OUT/page.html"; wc -c < "$OUT/page.html" | tee "$OUT/page-size.txt"; sha256sum "$OUT/page.html" | tee -a "$OUT/page-size.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
