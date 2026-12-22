#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/tlf17; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes)"; }
uimap(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml > "$OUT/$1.xml" 2>/dev/null; }
texts(){ python3 - "$1" <<'PY'
import sys,re,xml.etree.ElementTree as ET
try: r=ET.parse(sys.argv[1]).getroot()
except Exception as e: print("PARSE FAIL",e); sys.exit()
out=[]
for n in r.iter('node'):
    t=(n.get('text') or '').strip(); d=(n.get('content-desc') or '').strip()
    b=n.get('bounds') or ''
    if t or d: out.append(f"[{t or d}]{b}")
print(" || ".join(out)[:2500])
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
tapX(){ local xy; xy=$(findxy "$2" "$1"); if [ -z "$xy" ]; then say "NOT FOUND '$1'"; return 1; fi; adb shell input tap $xy; say "TAP '$1' -> $xy"; }

adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
sleep 2

say "############ 1. CLEAN INSTALL"
adb uninstall com.omegalampo.lastfrontier 2>&1 | tail -1
adb install test-apks/tlf14.apk 2>&1 | tee "$OUT/install.txt" | tail -3
adb shell dumpsys package com.omegalampo.lastfrontier 2>/dev/null | grep -E "versionName|versionCode|primaryCpuAbi" | head -5 | tee "$OUT/version.txt"

say "############ 2. LAUNCH"
adb logcat -c
adb shell am start -W -n com.omegalampo.lastfrontier/.Main 2>&1 | tail -3 | tee "$OUT/start.txt"
sleep 14; shot t1-title
uimap t1; say "TEXTS: $(texts "$OUT/t1.xml")"

say "############ 3. PLAY"
tapX "Play" "$OUT/t1.xml" || tapX "ابدأ" "$OUT/t1.xml"
sleep 10; shot t2-game
uimap t2; say "TEXTS: $(texts "$OUT/t2.xml")"

say "=== walk right 24 ==="
for i in $(seq 1 24); do adb shell input keyevent 22; sleep 0.35; done
sleep 2; shot t3-walk-right
say "=== walk left 12 ==="
for i in $(seq 1 12); do adb shell input keyevent 21; sleep 0.35; done
sleep 2; shot t4-walk-left
uimap t4; say "TEXTS: $(texts "$OUT/t4.xml")"

say "=== chop x10 ==="
for i in $(seq 1 10); do
  xy=$(findxy "$OUT/t4.xml" "chop"); [ -z "$xy" ] && xy=$(findxy "$OUT/t4.xml" "act"); [ -z "$xy" ] && xy=$(findxy "$OUT/t4.xml" "use")
  [ -n "$xy" ] && adb shell input tap $xy
  sleep 0.8
done
sleep 2; shot t5-after-chop
uimap t5; say "TEXTS: $(texts "$OUT/t5.xml")"

say "=== bag ==="
tapX "Bag" "$OUT/t5.xml" || tapX "الشنطة" "$OUT/t5.xml"
sleep 3; shot t6-bag-wood
uimap t6; say "BAG: $(texts "$OUT/t6.xml")"
adb shell input keyevent 4; sleep 3; shot t7-bag-closed

say "=== dig ==="
uimap t7; say "TEXTS: $(texts "$OUT/t7.xml")"
for i in $(seq 1 8); do adb shell input keyevent 20; sleep 0.6; done
sleep 2; shot t8-dig-keys
uimap t8; say "TEXTS: $(texts "$OUT/t8.xml")"

say "############ 4. FORCE-STOP + RELAUNCH"
adb shell am force-stop com.omegalampo.lastfrontier; sleep 4
adb shell am start -W -n com.omegalampo.lastfrontier/.Main 2>&1 | tail -2
sleep 13; shot t9-relaunch
uimap t9; say "TEXTS: $(texts "$OUT/t9.xml")"
tapX "Continue" "$OUT/t9.xml" || say "*** CONTINUE NOT FOUND ***"
sleep 11; shot t10-continue
uimap t10; say "TEXTS: $(texts "$OUT/t10.xml")"
tapX "Bag" "$OUT/t10.xml"; sleep 3; shot t11-bag-after-restart
uimap t11; say "BAG AFTER RESTART: $(texts "$OUT/t11.xml")"
adb shell input keyevent 4; sleep 2

say "############ 5. BACK"
adb shell input keyevent 4; sleep 3; shot t12-back1
uimap t12; say "TEXTS: $(texts "$OUT/t12.xml")"
tapX "Leave" "$OUT/t12.xml" || tapX "Yes" "$OUT/t12.xml" || true
sleep 3; shot t13-back2
adb shell dumpsys window 2>/dev/null | grep -E "mCurrentFocus" | head -2 | tee "$OUT/focus.txt"

say "############ 6. LOGS"
adb logcat -d -v time > "$OUT/logcat-full.txt" 2>&1 || true
grep -aE "FATAL|AndroidRuntime" "$OUT/logcat-full.txt" | head -20 | tee "$OUT/fatal.txt"
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
