#!/usr/bin/env bash
# makhrag 1.0.30: back-button behaviour, wait screen, counter glyph, 568dp home.
set -uo pipefail
PKG=com.omegalampo.makhrag
OUT=/tmp/mk30; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes) at $(adb shell date +%H:%M:%S)"; }
ui(){ adb shell uiautomator dump /sdcard/m.xml >/dev/null 2>&1; adb shell cat /sdcard/m.xml > "$OUT/$1.xml" 2>/dev/null; }
texts(){ python3 - "$1" <<'PY'
import sys,xml.etree.ElementTree as ET
try: r=ET.parse(sys.argv[1]).getroot()
except Exception as e: print("PARSE FAIL",e); sys.exit()
o=[]
for n in r.iter('node'):
    t=(n.get('text') or '').strip(); d=(n.get('content-desc') or '').strip(); b=n.get('bounds') or ''
    if t or d: o.append("[%s|%s]%s"%(t[:38],d[:24],b))
print(" || ".join(o)[:2500])
PY
}
findxy(){ python3 - "$1" "$2" <<'PY'
import sys,re,xml.etree.ElementTree as ET
r=ET.parse(sys.argv[1]).getroot()
for n in r.iter('node'):
    t=((n.get('text') or '')+' '+(n.get('content-desc') or ''))
    if sys.argv[2] in t:
        m=list(map(int,re.findall(r'\d+',n.get('bounds') or '')))
        if len(m)==4 and m[2]>m[0] and m[3]>m[1]: print((m[0]+m[2])//2,(m[1]+m[3])//2); break
PY
}
focus(){ adb shell dumpsys window 2>/dev/null | grep -E "mCurrentFocus" | head -1 | tee -a "$OUT/focus.txt"; }
tapT(){ local xy; xy=$(findxy "$OUT/$1.xml" "$2"); if [ -z "$xy" ]; then say "NOT FOUND '$2'"; return 1; fi; say "TAP '$2' -> $xy"; adb shell input tap $xy; sleep "${3:-3}"; }

adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
sleep 2
say "############ INSTALL"
adb uninstall $PKG 2>&1 | tail -1
adb install test-apks/makhrag-1.0.30.apk 2>&1 | tee "$OUT/install.txt" | tail -2
adb shell dumpsys package $PKG 2>/dev/null > "$OUT/dumpsys.txt"
grep -E "versionName|versionCode|minSdk|targetSdk|primaryCpuAbi" "$OUT/dumpsys.txt" | head -6 | tee "$OUT/version.txt"
awk '/requested permissions:/{f=1;next} f&&/^ *[a-z]/{print;next} f{exit}' "$OUT/dumpsys.txt" | tee "$OUT/permissions.txt"
say "PERMS: $(wc -l < "$OUT/permissions.txt")"
adb logcat -c
adb shell am start -W -n $PKG/.MainActivity 2>&1 | tail -3 | tee "$OUT/start.txt"
sleep 8; shot k1-home; ui k1; texts "$OUT/k1.xml" | tee "$OUT/k1-texts.txt"; focus

say "############ 1. SETTINGS -> BACK"
tapT k1 "الإعدادات" 4; shot k2-settings; focus
adb shell input keyevent 4; sleep 4; shot k3-after-back-settings; focus
ui k3; texts "$OUT/k3.xml" | tee "$OUT/k3-texts.txt"

say "############ 2. ABOUT -> BACK"
tapT k3 "عن التطبيق" 4; shot k4-about; focus
adb shell input keyevent 4; sleep 4; shot k5-after-back-about; focus
ui k5; texts "$OUT/k5.xml" | tee "$OUT/k5-texts.txt"

say "############ 3. SCHEDULE after one minute -> wait screen -> top arrow"
tapT k5 "بعد دقيقة" 2
tapT k5 "ظبّط مكالمة" 6
shot k6-wait; focus
ui k6; texts "$OUT/k6.xml" | tee "$OUT/k6-texts.txt"
say "=== tap the top-left chevron (device 970,141) ==="
adb shell input tap 970 141; sleep 4; shot k7-after-arrow; focus
ui k7; texts "$OUT/k7.xml" | tee "$OUT/k7-texts.txt"

say "############ 4. HOME at 568dp, scrolled down"
adb shell input keyevent 4; sleep 2
adb shell wm density 304; sleep 3
adb shell am force-stop $PKG; sleep 2
adb shell am start -W -n $PKG/.MainActivity 2>&1 | tail -2
sleep 8; shot k8-home-568dp
adb shell input swipe 540 1500 540 500 400; sleep 2
adb shell input swipe 540 1500 540 500 400; sleep 2
shot k9-home-568dp-bottom
adb shell wm density 480; sleep 3
shot k10-after-density-reset

adb logcat -d -v time > "$OUT/logcat.txt" 2>&1 || true
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
