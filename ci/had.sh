#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/shots; mkdir -p "$OUT"
say(){ echo "$*" | tee -a "$OUT/had.log"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 $(stat -c%s "$OUT/$1.png")"; }
dumpui(){ adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$1" >/dev/null 2>&1; say "DUMP $1 $(stat -c%s "$1" 2>/dev/null)"; }
labels(){ tr '<' '\n<' < "$1" 2>/dev/null | grep -o 'text="[^"]*"' | sed 's/text="//;s/"$//' | grep -v '^$' | sort -u | tr '\n' '|' ; }
tapel(){ f=$1; pat=$2; lbl=$3
  hit=$(tr '<' '\n<' < "$f" 2>/dev/null | grep -i -m1 -E "$pat")
  if [ -z "$hit" ]; then say "NOMATCH $lbl"; return 1; fi
  b=$(printf '%s' "$hit" | grep -o 'bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' | head -1 | grep -o '[0-9][0-9]*')
  set -- $b
  if [ $# -lt 4 ]; then say "NOBOUNDS $lbl"; return 1; fi
  x=$(( ($1+$3)/2 )); y=$(( ($2+$4)/2 ))
  say "TAP $lbl $x $y from $1,$2,$3,$4"; adb shell input tap $x $y; }
focus(){ adb shell dumpsys window | grep mCurrentFocus | head -1 | tr -d '\r' | tee -a "$OUT/had.log"; }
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
focus
dumpui "$OUT/picker.xml"
say "PICKER_LABELS $(labels "$OUT/picker.xml")"
say "PICKER_NODES_BEGIN"
tr '<' '\n<' < "$OUT/picker.xml" 2>/dev/null | grep -E 'bounds=' | head -60 | tee -a "$OUT/had.log"
say "PICKER_NODES_END"
tapel "$OUT/picker.xml" 'file_name|text_field|EditText' n3-filename && sleep 2
havefile(){ adb shell 'find /sdcard -name "*hadouta*" 2>/dev/null' | tr -d '\r' | grep -q . ; }
adb shell input keyevent 66; sleep 5; focus; shot n3b-after-enter
if havefile; then say "SAVED_BY enter"; else
  if tapel "$OUT/picker.xml" 'container_save|SAVE' n3-save; then sleep 8; focus; else
    dumpui "$OUT/picker2.xml"; tapel "$OUT/picker2.xml" 'container_save|SAVE' n3c-save && sleep 8
  fi
fi
shot n4-after-save
if havefile; then say "SAVED_BY dump-tap"; else
  say "FALLBACK_TAP 924 2163 (0.855w 0.92h)"
  adb shell input tap 924 2163; sleep 1; focus
  adb shell input tap 924 2163; sleep 8; focus; shot n4b-after-fallback
  if havefile; then say "SAVED_BY fallback-tap"; else say "SAVE_FAILED all three"; fi
fi
say "FILES_AFTER_EXPORT $(adb shell 'ls -l /sdcard/Download 2>/dev/null' | tr '\n' ';')"
say "FIND_AFTER_EXPORT $(adb shell 'find /sdcard -name "*hadouta*" -newermt "-10 minutes" 2>/dev/null' | tr '\n' ';')"
adb shell pm clear com.omegalampo.hadouta >/dev/null 2>&1
adb shell am start -W -n com.omegalampo.hadouta/.MainActivity >/dev/null 2>&1
sleep 8; shot n5-after-clear
say "FILES_AFTER_CLEAR $(adb shell 'ls -l /sdcard/Download 2>/dev/null' | tr '\n' ';')"
adb shell input tap 540 2097; sleep 4
adb shell input tap 757 1932; sleep 5; shot n6-import-picker
focus
dumpui "$OUT/import.xml"
say "IMPORT_LABELS $(labels "$OUT/import.xml")"
say "IMPORT_NODES_BEGIN"
tr '<' '\n<' < "$OUT/import.xml" 2>/dev/null | grep -E 'bounds=' | head -40 | tee -a "$OUT/had.log"
say "IMPORT_NODES_END"
tapel "$OUT/import.xml" 'hadouta-backup|\.json' n6-file || tapel "$OUT/import.xml" 'Downloads' n6-dl
sleep 6; shot n7-after-import
focus
adb logcat -d > "$OUT/had.logcat" 2>/dev/null
say "LOGCAT_IO $(grep -iE 'FileNotFoundException|SecurityException|IOException' "$OUT/had.logcat" | tail -20 | tr '\n' '|')"
say "FATAL $(grep -ac 'FATAL EXCEPTION' "$OUT/had.logcat")"
say DONE
