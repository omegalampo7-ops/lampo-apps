#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/shots; mkdir -p "$OUT"
say(){ echo "$*" | tee -a "$OUT/had.log"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 $(stat -c%s "$OUT/$1.png")"; }
dumpui(){ adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$1" >/dev/null 2>&1; say "DUMP $1 $(stat -c%s "$1" 2>/dev/null)"; }
labels(){ tr '<' '\n<' < "$1" 2>/dev/null | grep -o 'text="[^"]*"' | sed 's/text="//;s/"$//' | grep -v '^$' | sort -u | tr '\n' '|'; }
nodes(){ tr '<' '\n<' < "$1" 2>/dev/null | grep -E 'bounds=' | head -70; }
tapel(){ f=$1; pat=$2; lbl=$3
  while IFS= read -r hit; do
    b=$(printf '%s' "$hit" | grep -o 'bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' | head -1 | grep -o '[0-9][0-9]*')
    # shellcheck disable=SC2086
    set -- $b
    if [ $# -lt 4 ]; then continue; fi
    if [ "$1" -eq "$3" ] || [ "$2" -eq "$4" ]; then continue; fi
    x=$(( ($1+$3)/2 )); y=$(( ($2+$4)/2 ))
    say "TAP $lbl $x $y from $1,$2,$3,$4"
    adb shell input tap $x $y
    return 0
  done < <(tr '<' '\n<' < "$f" 2>/dev/null | grep -i -E "$pat")
  say "NOMATCH $lbl"; return 1
}
tapv(){ lbl=$1; x=$2; y=$3
  adb exec-out screencap -p > "$OUT/_b.png" 2>/dev/null; h1=$(md5sum "$OUT/_b.png" | cut -d" " -f1)
  adb shell input tap $x $y; sleep 2
  adb exec-out screencap -p > "$OUT/_a.png" 2>/dev/null; h2=$(md5sum "$OUT/_a.png" | cut -d" " -f1)
  if [ "$h1" = "$h2" ]; then say "TAP_FAILED $lbl $x $y"; return 1; fi
  say "TAP_OK $lbl $x $y"; return 0; }
focus(){ adb shell dumpsys window | grep mCurrentFocus | head -1 | tr -d '\r' | tee -a "$OUT/had.log"; }
havefile(){ adb shell 'ls /sdcard/Download/ 2>/dev/null' | tr -d '\r' | grep -qi hadouta ; }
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
say "APP1_LABELS $(labels <(adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml))"
dumpui "$OUT/app1.xml"
say "APP1_LABELS $(labels "$OUT/app1.xml")"
say "APP1_NODES_BEGIN"; nodes "$OUT/app1.xml"; say "APP1_NODES_END"
tapel "$OUT/app1.xml" 'عن التطبيق' n2-about || tapv n2-about 540 2097
sleep 4
dumpui "$OUT/app2.xml"
say "APP2_LABELS $(labels "$OUT/app2.xml")"
say "APP2_NODES_BEGIN"; nodes "$OUT/app2.xml"; say "APP2_NODES_END"
tapel "$OUT/app2.xml" 'صدّر|تصدير|export' n2-export || tapv n2-export 754 1786
sleep 5; focus
dumpui "$OUT/picker.xml"
say "PICKER_LABELS $(labels "$OUT/picker.xml")"
say "PICKER_NODES_BEGIN"; nodes "$OUT/picker.xml"; say "PICKER_NODES_END"
tapel "$OUT/picker.xml" 'text="SAVE"' n3-save || tapel "$OUT/picker.xml" 'container_save' n3-save2 || adb shell input tap 924 2163
sleep 8; focus; shot n4-after-save
if havefile; then say "SAVED_BY dump-tap"; else
  adb shell input keyevent 66; sleep 5; focus; shot n4b-after-enter
  if havefile; then say "SAVED_BY enter"; else
    say "FALLBACK_TAP 924 2163"
    adb shell input tap 924 2163; sleep 1; focus
    adb shell input tap 924 2163; sleep 8; focus; shot n4c-after-fallback
    if havefile; then say "SAVED_BY fallback-tap"; else say "SAVE_FAILED all"; fi
  fi
fi
say "FILES_AFTER_EXPORT $(adb shell 'ls -l /sdcard/Download 2>/dev/null' | tr '\n' ';')"
say "FIND_AFTER_EXPORT $(adb shell 'find /sdcard -name "*hadouta*" -newermt "-10 minutes" 2>/dev/null' | tr '\n' ';')"
say "BACKUP_TEXT $(adb shell 'cat /sdcard/Download/hadouta-backup.json 2>/dev/null' | tr '\n' ' ')"
say "BACKUP_HEX $(adb shell 'od -A d -c /sdcard/Download/hadouta-backup.json 2>/dev/null' | head -4 | tr '\n' '|')"
adb shell pm clear com.omegalampo.hadouta >/dev/null 2>&1
adb shell am start -W -n com.omegalampo.hadouta/.MainActivity >/dev/null 2>&1
sleep 8; shot n5-after-clear
say "FILES_AFTER_CLEAR $(adb shell 'ls -l /sdcard/Download 2>/dev/null' | tr '\n' ';')"
dumpui "$OUT/app3.xml"
say "APP3_LABELS $(labels "$OUT/app3.xml")"
tapel "$OUT/app3.xml" 'عن التطبيق' n5-about || tapv n5-about 540 2097
sleep 4
dumpui "$OUT/app4.xml"
say "APP4_LABELS $(labels "$OUT/app4.xml")"
say "APP4_NODES_BEGIN"; nodes "$OUT/app4.xml"; say "APP4_NODES_END"
tapel "$OUT/app4.xml" 'استيراد|import' n5-import || tapv n5-import 754 1920
sleep 5; focus; shot n6-import-picker
dumpui "$OUT/import.xml"
say "IMPORT_LABELS $(labels "$OUT/import.xml")"
say "IMPORT_NODES_BEGIN"; nodes "$OUT/import.xml"; say "IMPORT_NODES_END"
tapel "$OUT/import.xml" 'hadouta-backup' n6-file || tapel "$OUT/import.xml" '\.json' n6-json || adb shell input tap 540 620
sleep 6; shot n7-after-import
focus
adb logcat -d > "$OUT/had.logcat" 2>/dev/null
say "LOGCAT_IO $(grep -iE 'FileNotFoundException|SecurityException|IOException' "$OUT/had.logcat" | tail -20 | tr '\n' '|')"
say "FATAL $(grep -ac 'FATAL EXCEPTION' "$OUT/had.logcat")"
say DONE
