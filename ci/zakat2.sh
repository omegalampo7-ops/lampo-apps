#!/usr/bin/env bash
set -uo pipefail
PKG=com.omegalampo.zakat
OUT=/tmp/zakat2; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes) at $(adb shell date +%H:%M:%S)"; }
ui(){ adb shell uiautomator dump /sdcard/z.xml >/dev/null 2>&1; adb shell cat /sdcard/z.xml > "$OUT/$1.xml" 2>/dev/null; say "UI $1 ($(wc -c < "$OUT/$1.xml") bytes)"; }
dumpall(){ python3 - "$1" <<'PY'
import sys,xml.etree.ElementTree as ET
try: r=ET.parse(sys.argv[1]).getroot()
except Exception as e: print("PARSE FAIL",e); sys.exit()
i=0
for n in r.iter('node'):
    t=(n.get('text') or '').strip(); d=(n.get('content-desc') or '').strip()
    c=n.get('class') or ''; b=n.get('bounds') or ''
    if t or d or 'Edit' in c:
        print("%2d [%s] txt=%r desc=%r %s"%(i,c[:38],t[:40],d[:30],b)); i+=1
print("TOTAL NODES WITH TEXT/EDIT:",i)
PY
}
field(){ python3 - "$1" "$2" <<'PY'
import sys,re,xml.etree.ElementTree as ET
r=ET.parse(sys.argv[1]).getroot(); k=int(sys.argv[2]); seen=0
for n in r.iter('node'):
    c=n.get('class') or ''
    if 'Edit' in c:
        seen+=1
        if seen==k:
            m=list(map(int,re.findall(r'\d+',n.get('bounds') or '')))
            if len(m)==4: print((m[0]+m[2])//2,(m[1]+m[3])//2); break
if seen<k: print("")
PY
}
typef(){ local xy; xy=$(field "$OUT/$1.xml" "$2")
  if [ -z "$xy" ]; then say "*** FIELD $2 NOT FOUND ***"; return 1; fi
  say "FIELD $2 at $xy <- '$3'"; adb shell input tap $xy; sleep 1.5; adb shell input text "$3"; sleep 1.5; }

adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
say "=== kill soft keyboard so the layout never shifts ==="
for ime in $(adb shell ime list -s | tr -d '\r'); do adb shell ime disable "$ime"; say "disabled $ime"; done
sleep 2

say "############ 1. INSTALL"
adb uninstall "$PKG" 2>&1 | tail -1
adb install test-apks/zakat-1.1.apk 2>&1 | tee "$OUT/install.txt" | tail -3
adb shell dumpsys package "$PKG" 2>/dev/null > "$OUT/dumpsys.txt"
grep -E "versionName|versionCode|primaryCpuAbi|minSdk|targetSdk" "$OUT/dumpsys.txt" | head -8 | tee "$OUT/version.txt"
say "=== requested permissions ==="
awk '/requested permissions:/{f=1;next} f&&/^ *[a-z]/{print;next} f{exit}' "$OUT/dumpsys.txt" | tee "$OUT/permissions.txt"
say "REQUESTED PERM LINES: $(wc -l < "$OUT/permissions.txt")"
say "=== all permission mentions ==="
grep -i "permission" "$OUT/dumpsys.txt" | head -10 | tee "$OUT/permissions-any.txt"

say "############ 2. LAUNCH (wait until the WebView actually exposes fields)"
adb logcat -c
adb shell am start -W -n "$PKG/.Main" 2>&1 | tail -3 | tee "$OUT/start.txt"
sleep 10; shot z1-top
READY=0
for i in $(seq 1 15); do
  ui z1 >/dev/null
  xy=$(field "$OUT/z1.xml" 1)
  say "wait $i: field1=[$xy]"
  if [ -n "$xy" ]; then READY=1; break; fi
  sleep 3
done
say "READY=$READY"
dumpall "$OUT/z1.xml" | tee "$OUT/z1-nodes.txt"
if [ "$READY" = "0" ]; then say "*** WEBVIEW NEVER EXPOSED FIELDS ***"; fi

say "############ 3. ENTER 1000 / 10 / 100000"
ui zA; typef zA 1 1000     || say "field1 fail"
ui zB; typef zB 2 10       || say "field2 fail"
ui zC; typef zC 3 100000   || say "field3 fail"
sleep 2; shot z2-filled
ui z2; dumpall "$OUT/z2.xml" | tee "$OUT/z2-nodes.txt"

say "############ 4. SCROLL TO THE END"
for i in 1 2 3 4; do adb shell input swipe 540 1500 540 500 400; sleep 1.2; done
sleep 1; shot z3-bottom
ui z3; dumpall "$OUT/z3.xml" | tee "$OUT/z3-nodes.txt"

say "############ 5. BACK TO TOP"
for i in 1 2 3 4; do adb shell input swipe 540 500 540 1500 400; sleep 1.2; done
sleep 1; shot z4-top-again

say "############ 6. LOGS"
adb logcat -d -v time > "$OUT/logcat.txt" 2>&1 || true
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
