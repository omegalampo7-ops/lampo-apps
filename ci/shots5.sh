#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/shots5; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes)"; }
dumpui(){ adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml > "$OUT/$1.xml" 2>/dev/null; say "DUMP $1 ($(wc -c < "$OUT/$1.xml") bytes)"; }
findxy(){ python3 /tmp/tap.py "$1"; }
taptxt(){ local want="$1"; local xy; xy=$(findxy "$want"); if [ -z "$xy" ]; then say "TAP_MISS [$want]"; return 1; fi; say "TAP [$want] -> $xy"; adb shell input tap $xy; sleep 2; return 0; }
taptxt_any(){ local n; for n in "$@"; do if taptxt "$n"; then return 0; fi; done; return 1; }
focusfield(){ local xy; xy=$(python3 /tmp/tap.py --edit); if [ -z "$xy" ]; then say "NO_EDIT"; return 1; fi; say "EDIT -> $xy"; adb shell input tap $xy; sleep 1; adb shell input keyevent 123; for i in 1 2 3 4 5 6 7 8 9 10 11 12; do adb shell input keyevent 67; done; sleep 1; return 0; }
fill(){ local val="$1"; focusfield || return 1; adb shell input text "$val"; sleep 1; say "TYPED $val"; }

cat > /tmp/tap.py <<'PY'
import sys,re
mode=sys.argv[1] if len(sys.argv)>1 else ''
try: xml=open('/tmp/ui.xml',encoding='utf-8',errors='replace').read()
except Exception: print(''); raise SystemExit
nodes=re.findall(r'<node[^>]*>',xml)
def bounds(tag):
    b=re.search(r'bounds="\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]"',tag)
    return tuple(map(int,b.groups())) if b else None
def textof(tag):
    t=re.search(r'text="([^"]*)"',tag); d=re.search(r'content-desc="([^"]*)"',tag)
    return ((t.group(1) if t else '')+' '+(d.group(1) if d else '')).strip()
if mode=='--edit':
    for tag in nodes:
        if 'EditText' in tag or 'android.widget.EditText' in tag:
            b=bounds(tag)
            if b and b[2]-b[0]>10:
                print((b[0]+b[2])//2,(b[1]+b[3])//2); raise SystemExit
    print(''); raise SystemExit
want=mode
for tag in nodes:
    if want and textof(tag)==want:
        b=bounds(tag)
        if b and b[2]-b[0]>4 and b[3]-b[1]>4:
            print((b[0]+b[2])//2,(b[1]+b[3])//2); raise SystemExit
for tag in nodes:
    if want and want in textof(tag):
        b=bounds(tag)
        if b and b[2]-b[0]>4 and b[3]-b[1]>4:
            print((b[0]+b[2])//2,(b[1]+b[3])//2); raise SystemExit
print('')
PY
chmod +x /tmp/tap.py

adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
sleep 2

boot(){ local apk="$1" pkg="$2"; adb install -r "$apk" 2>&1|tail -2; adb shell pm clear "$pkg" >/dev/null 2>&1; sleep 2; adb shell am start -W -n "$pkg/.MainActivity" 2>&1|tail -2; sleep 12; }

say "############ AMPER"
boot test-apks/amper-1.0.0-8c880a7f.apk com.omegalampo.amper
shot a1-start
dumpui amper-start
taptxt "السعر"; dumpui amper-price; shot a2-price
fill "2.5"; dumpui amper-price-typed; shot a3-price-typed
taptxt_any "حفظ" "تم" "موافق" "إضافة" "تأكيد"; dumpui amper-price-saved; shot a4-price-saved
taptxt "الأمبير"; dumpui amper-amp; shot a5-amp
fill "60"; dumpui amper-amp-typed; shot a6-amp-typed
taptxt_any "حفظ" "تم" "موافق" "إضافة" "تأكيد"; dumpui amper-amp-saved; shot a7-amp-saved
for nm in 101 102 103; do
  taptxt "شقة جديدة"; dumpui "amper-flat-$nm"; fill "$nm"; taptxt_any "حفظ" "تم" "موافق" "إضافة" "تأكيد" "إضافة الشقة"; sleep 1
done
dumpui amper-final; shot a8-final
adb shell input swipe 540 1200 540 700 400; sleep 2; shot a9-scrolled
adb shell input swipe 540 1200 540 700 400; sleep 2; shot a10-scrolled2

say "############ FAKKA"
boot test-apks/fakka-1.1.27-final.apk com.omegalampo.fakka
shot k1-onboard1; dumpui fakka-onboard1
taptxt "تخطى"; dumpui fakka-after-skip; shot k2-after-skip
taptxt "التالي"; dumpui fakka-next1; shot k3-next1
taptxt "التالي"; dumpui fakka-next2; shot k4-next2
taptxt "التالي"; dumpui fakka-next3; shot k5-next3
taptxt "ابدأ" ; dumpui fakka-start; shot k6-start
dumpui fakka-home; shot k7-home

say "############ HADOUTA"
boot test-apks/hadouta-1313.apk com.omegalampo.hadouta
shot h1-home; dumpui hadouta-home
taptxt "اقرا"; dumpui hadouta-read1; shot h2-read
sleep 2; shot h3-read2
taptxt_any "التالي" "كمل" "استمر"; dumpui hadouta-read2b; shot h4-read-next
taptxt_any "التالي" "كمل" "استمر"; shot h5-read-next2
adb shell input keyevent 4; sleep 2; shot h6-back-home

say "############ MAKHRAG"
boot test-apks/makhrag-1.0.27-temp.apk com.omegalampo.makhrag
shot m1-home; dumpui makhrag-home
taptxt "بعد ٥ دقايق"; dumpui makhrag-chip; shot m2-chip
taptxt "ظبّط مكالمة"; sleep 3; dumpui makhrag-scheduled; shot m3-scheduled
sleep 2; shot m4-scheduled2
taptxt "الإعدادات"; dumpui makhrag-settings; shot m5-settings

adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
