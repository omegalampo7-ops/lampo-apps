#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/shots; mkdir -p "$OUT"
say(){ echo "$*" | tee -a "$OUT/had.log"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 $(stat -c%s "$OUT/$1.png")"; }
dumpui(){ adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$1" >/dev/null 2>&1; say "DUMP $1 $(stat -c%s "$1" 2>/dev/null)"; }
tapel(){ coords=$(python3 - "$1" "$2" <<'PY'
import re,sys,xml.etree.ElementTree as ET
try:
    t=ET.parse(sys.argv[1])
except Exception:
    sys.exit(1)
for n in t.iter('node'):
    blob=' '.join(str(n.get(k,'')) for k in ('text','content-desc','resource-id','class'))
    if re.search(sys.argv[2],blob,re.I):
        m=re.match(r'\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]',n.get('bounds',''))
        if m:
            x1,y1,x2,y2=map(int,m.groups())
            if x2>x1 and y2>y1:
                print((x1+x2)//2,(y1+y2)//2); sys.exit(0)
sys.exit(1)
PY
)
if [ -z "${coords:-}" ]; then say "NOMATCH $3"; return 1; fi
say "TAP $3 $coords"; adb shell input tap $coords; }
cd /tmp
for p in aa ab ac ad ae; do curl -fsSL -o /tmp/p-$p "https://raw.githubusercontent.com/omegalampo7-ops/lampo-apps/main/apps/hpart-$p"; done
cat /tmp/p-aa /tmp/p-ab /tmp/p-ac /tmp/p-ad /tmp/p-ae > /tmp/hadouta.apk
say "APK_SHA $(sha256sum /tmp/hadouta.apk | cut -c1-16)"
adb install -r -g /tmp/hadouta.apk > "$OUT/install.log" 2>&1 || say "INSTALL_FAIL"
adb shell svc wifi disable >/dev/null 2>&1; adb shell svc data disable >/dev/null 2>&1
adb shell settings put global airplane_mode_on 1 >/dev/null 2>&1
sleep 2
adb shell am start -W -n com.omegalampo.hadouta/.MainActivity >/dev/null 2>&1
sleep 9
adb shell input tap 540 1906; sleep 3
adb shell input tap 540 1026; sleep 1
adb shell input text "TESTSTORY42"; sleep 2
adb shell input tap 889 984; sleep 4; shot n1-after-ok
adb shell input keyevent 4; sleep 3; shot n2-home
adb shell input tap 540 2097; sleep 4
adb shell input tap 757 1801; sleep 5; shot n3-picker
dumpui "$OUT/picker.xml"
say "PICKER_XML_BEGIN"; cat "$OUT/picker.xml" >> "$OUT/had.log" 2>/dev/null; say "PICKER_XML_END"
tapel "$OUT/picker.xml" 'file_name|text_field' n3-filename && sleep 2
tapel "$OUT/picker.xml" 'container_save|SAVE' n3-save || { dumpui "$OUT/picker2.xml"; tapel "$OUT/picker2.xml" 'container_save|SAVE' n3b-save; }
sleep 8; shot n4-after-save
say "FILES_AFTER_EXPORT $(adb shell 'ls -l /sdcard/Download 2>/dev/null' | tr '\n' ';')"
say "FIND_AFTER_EXPORT $(adb shell 'find /sdcard -name "*hadouta*" -newermt "-10 minutes" 2>/dev/null' | tr '\n' ';')"
adb shell pm clear com.omegalampo.hadouta >/dev/null 2>&1
adb shell am start -W -n com.omegalampo.hadouta/.MainActivity >/dev/null 2>&1
sleep 8; shot n5-after-clear
say "FILES_AFTER_CLEAR $(adb shell 'ls -l /sdcard/Download 2>/dev/null' | tr '\n' ';')"
adb shell input tap 540 2097; sleep 4
adb shell input tap 757 1932; sleep 5; shot n6-import-picker
dumpui "$OUT/import.xml"
say "IMPORT_XML_BEGIN"; cat "$OUT/import.xml" >> "$OUT/had.log" 2>/dev/null; say "IMPORT_XML_END"
tapel "$OUT/import.xml" 'hadouta-backup|\.json' n6-file || tapel "$OUT/import.xml" 'Downloads' n6-dl
sleep 6; shot n7-after-import
adb shell dumpsys window | grep mCurrentFocus | head -1 | tr -d '\r' | tee -a "$OUT/had.log"
adb logcat -d > "$OUT/had.logcat" 2>/dev/null
say "FATAL $(grep -ac 'FATAL EXCEPTION' "$OUT/had.logcat")"
say DONE
