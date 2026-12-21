#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/shots; mkdir -p "$OUT"
say(){ echo "$*" | tee -a "$OUT/had.log"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 $(stat -c%s "$OUT/$1.png")"; }
dumpui(){ adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$1" >/dev/null 2>&1; say "DUMP $1 $(stat -c%s "$1" 2>/dev/null)"; }
labels(){ tr '<' '\n<' < "$1" 2>/dev/null | grep -o 'text="[^"]*"' | sed 's/text="//;s/"$//' | grep -v '^$' | sort -u | tr '\n' '|'; }
nodes(){ tr '<' '\n<' < "$1" 2>/dev/null | grep -E 'bounds=' | head -60; }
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
focus(){ adb shell dumpsys window | grep mCurrentFocus | head -1 | tr -d '\r' | tee -a "$OUT/had.log"; }
havefile(){ adb shell 'ls /sdcard/Download/ 2>/dev/null' | tr -d '\r' | grep -qi hadouta ; }
cd /tmp
curl -fsSL -o /tmp/hadouta.apk "https://raw.githubusercontent.com/omegalampo7-ops/lampo-apps/main/apps/hadouta-1.2.7.apk" || say "DOWNLOAD_FAIL"
say "APK_BYTES $(stat -c%s /tmp/hadouta.apk 2>/dev/null)"
say "APK_SHA $(sha256sum /tmp/hadouta.apk 2>/dev/null | cut -c1-16)"
say "APK_VER $(unzip -p /tmp/hadouta.apk AndroidManifest.xml 2>/dev/null | tr -d '\000' | tr -c '[:print:]' '\n' | grep -E '^1\.[0-9]+\.[0-9]+$' | head -1)"
say "APK_GMS $(unzip -p /tmp/hadouta.apk AndroidManifest.xml 2>/dev/null | tr -d '\000' | tr -c '[:print:]' '\n' | grep -ac 'com.google.android.gms.version')"
adb install -r -g /tmp/hadouta.apk > "$OUT/install.log" 2>&1 || say "INSTALL_FAIL"
adb shell svc wifi disable >/dev/null 2>&1; adb shell svc data disable >/dev/null 2>&1
adb shell settings put global airplane_mode_on 1 >/dev/null 2>&1
sleep 2
adb shell am start -W -n com.omegalampo.hadouta/.MainActivity >/dev/null 2>&1
sleep 10
shot a0-fresh
dumpui "$OUT/app0.xml"
say "APP0_LABELS $(labels "$OUT/app0.xml")"
say "STEP about"; adb shell input tap 540 2097; sleep 5; shot a1-about; focus
say "STEP export"; adb shell input tap 757 1801; sleep 6; shot a2-picker; focus
dumpui "$OUT/picker.xml"
say "PICKER_LABELS $(labels "$OUT/picker.xml")"
say "PICKER_NODES_BEGIN"; nodes "$OUT/picker.xml"; say "PICKER_NODES_END"
tapel "$OUT/picker.xml" 'text="SAVE"' n3-save || tapel "$OUT/picker.xml" 'container_save' n3-save2 || { say "COORD_TAP 924 2163"; adb shell input tap 924 2163; }
sleep 8; focus; shot a3-after-save
if havefile; then say "SAVED_OK"; else
  say "COORD_TAP2 924 2163"; adb shell input tap 924 2163; sleep 8; focus; shot a4-after-save2
fi
say "FILES_AFTER_EXPORT $(adb shell 'ls -l /sdcard/Download 2>/dev/null' | tr '\n' ';')"
say "BACKUP_TEXT $(adb shell 'cat /sdcard/Download/hadouta-backup.json 2>/dev/null' | tr '\n' ' ')"
say "BACKUP_HEX $(adb shell 'od -A d -c /sdcard/Download/hadouta-backup.json 2>/dev/null' | head -4 | tr '\n' '|')"
adb shell pm clear com.omegalampo.hadouta >/dev/null 2>&1
adb shell am start -W -n com.omegalampo.hadouta/.MainActivity >/dev/null 2>&1
sleep 9; shot b0-after-clear
dumpui "$OUT/app1.xml"
say "APP1_LABELS $(labels "$OUT/app1.xml")"
say "FILES_AFTER_CLEAR $(adb shell 'ls -l /sdcard/Download 2>/dev/null' | tr '\n' ';')"
say "STEP import-about"; adb shell input tap 540 2097; sleep 5; shot b1-about; focus
say "STEP import"; adb shell input tap 757 1932; sleep 6; shot b2-import-picker; focus
dumpui "$OUT/import.xml"
say "IMPORT_LABELS $(labels "$OUT/import.xml")"
say "IMPORT_NODES_BEGIN"; nodes "$OUT/import.xml"; say "IMPORT_NODES_END"
tapel "$OUT/import.xml" 'hadouta-backup' n6-file || tapel "$OUT/import.xml" '\.json' n6-json || { say "COORD_TAP3 540 620"; adb shell input tap 540 620; }
sleep 7; shot b3-after-import; focus
dumpui "$OUT/app2.xml"
say "APP2_LABELS $(labels "$OUT/app2.xml")"
adb logcat -d > "$OUT/had.logcat" 2>/dev/null
say "LOGCAT_IO $(grep -iE 'FileNotFoundException|SecurityException|IOException' "$OUT/had.logcat" | tail -15 | tr '\n' '|')"
say "FATAL $(grep -ac 'FATAL EXCEPTION' "$OUT/had.logcat")"
say DONE
