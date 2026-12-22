#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/qassem5; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes)"; }
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
say "=== full immersive, native 1080x1920, network off (no test ad) ==="
adb shell settings put global policy_control immersive.full=*
adb shell wm size 1080x1920
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || adb shell settings put global airplane_mode_on 1
sleep 4
adb shell wm size; adb shell settings get global policy_control
adb install -r test-apks/qassem104.apk 2>&1 | tail -2
adb shell pm clear com.qassem.fatoura >/dev/null 2>&1; sleep 2
adb shell am start -W -n com.qassem.fatoura/com.qassem.fatoura.MainActivity 2>&1 | tail -2
sleep 16; shot q1-initial
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml > "$OUT/ui.xml" 2>/dev/null
python3 - "$OUT/ui.xml" > "$OUT/plan.txt" <<'PY'
import sys,re,xml.etree.ElementTree as ET
r=ET.parse(sys.argv[1]).getroot()
eds=[];bys={}
for n in r.iter('node'):
    b=n.get('bounds') or ''; m=list(map(int,re.findall(r'\d+',b)))
    if len(m)!=4: continue
    cx,cy=(m[0]+m[2])//2,(m[1]+m[3])//2
    if n.get('class','').endswith('EditText'): eds.append((cx,cy))
    t=(n.get('text') or '').strip()
    if t and t not in bys: bys[t]=(cx,cy)
print("ED0", eds[0] if len(eds)>0 else "NONE")
print("ED1", eds[1] if len(eds)>1 else "NONE")
for k in ['+','-','12%','EN']:
    print("T",k,bys.get(k,"NONE"))
print("TEXTS", " | ".join(list(bys.keys())[:40]))
PY
cat "$OUT/plan.txt"
g(){ grep -E "^$1 " "$OUT/plan.txt" | sed -E 's/^[^ ]+ \(([0-9]+), ([0-9]+)\)$/\1 \2/'; }
read -r E0X E0Y <<< "$(g ED0)"; read -r E1X E1Y <<< "$(g ED1)"
read -r PLX PLY <<< "$(g 'T +')"
read -r PEX PEY <<< "$(g 'T 12%')"
say "ED0=$E0X,$E0Y ED1=$E1X,$E1Y PLUS=$PLX,$PLY P12=$PEX,$PEY"
adb shell input tap "$E0X" "$E0Y"; sleep 2; adb shell input text "750"; sleep 2; adb shell input keyevent 4; sleep 2
adb shell input tap "$E1X" "$E1Y"; sleep 2; adb shell input text "50"; sleep 2; adb shell input keyevent 4; sleep 2
adb shell input tap "$PLX" "$PLY"; sleep 1; adb shell input tap "$PLX" "$PLY"; sleep 2
adb shell input tap "$PEX" "$PEY"; sleep 3
say "=== unfocus: tap the title area ==="
adb shell input tap 700 190; sleep 3
shot q2-final
sleep 5; shot q3-final2
adb shell uiautomator dump /sdcard/ui2.xml >/dev/null 2>&1; adb shell cat /sdcard/ui2.xml > "$OUT/ui2.xml" 2>/dev/null
grep -o 'text="[^"]*"' "$OUT/ui2.xml" | sort -u | head -40
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
