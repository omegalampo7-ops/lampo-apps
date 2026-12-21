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
    set -- $b
    if [ $# -lt 4 ]; then continue; fi
    if [ "$1" -eq "$3" ] || [ "$2" -eq "$4" ]; then continue; fi
    x=$(( ($1+$3)/2 )); y=$(( ($2+$4)/2 ))
    say "TAP $lbl $x $y from $1,$2,$3,$4"; adb shell input tap $x $y; return 0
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
say "STEP new-story"; adb shell input tap 540 1906; sleep 3; shot c1-title-dialog
adb shell input tap 540 1026; sleep 1
adb shell input text "MYSTORY77"; sleep 2; shot c2-typed
adb shell input tap 889 984; sleep 4; shot c3-after-ok
say "STEP first-scene"; adb shell input tap 540 1000; sleep 1
adb shell input text "SCENE_ONE_LINE"; sleep 2; shot c4-scene-typed
adb shell input tap 886 984; sleep 4; shot c5-after-scene-ok
focus
adb shell input keyevent 4; sleep 3; shot c6-home; say "MD5_FRESH $(md5sum "$OUT/a0-fresh.png" | cut -d" " -f1)"; say "MD5_HOME $(md5sum "$OUT/c6-home.png" | cut -d" " -f1)"
say "STEP force-stop"; adb shell am force-stop com.omegalampo.hadouta >/dev/null 2>&1; sleep 2
adb shell am start -W -n com.omegalampo.hadouta/.MainActivity >/dev/null 2>&1; sleep 9
shot d1-reopen; say "MD5_REOPEN $(md5sum "$OUT/d1-reopen.png" | cut -d" " -f1)"
say "STEP about"; adb shell input tap 540 2097; sleep 5; shot e1-about
say "STEP export"; adb shell input tap 755 1855; sleep 6; shot e2-picker; focus
dumpui "$OUT/picker.xml"
say "PICKER_LABELS $(labels "$OUT/picker.xml")"
say "PICKER_NODES_BEGIN"; nodes "$OUT/picker.xml"; say "PICKER_NODES_END"
tapel "$OUT/picker.xml" 'text="SAVE"' n3-save || tapel "$OUT/picker.xml" 'container_save' n3-save2 || { say "COORD_TAP 924 2163"; adb shell input tap 924 2163; }
sleep 8; focus; shot e3-after-save
if havefile; then say "SAVED_OK"; else say "COORD_TAP2 924 2163"; adb shell input tap 924 2163; sleep 8; focus; shot e4-after-save2; fi
say "FILES_AFTER_EXPORT $(adb shell 'ls -l /sdcard/Download 2>/dev/null' | tr '\n' ';')"
say "BACKUP_TEXT $(adb shell 'cat /sdcard/Download/hadouta-backup.json 2>/dev/null' | tr '\n' ' ')"
say "BACKUP_HEX $(adb shell 'od -A d -c /sdcard/Download/hadouta-backup.json 2>/dev/null' | head -6 | tr '\n' '|')"
adb shell pm clear com.omegalampo.hadouta >/dev/null 2>&1
adb shell am start -W -n com.omegalampo.hadouta/.MainActivity >/dev/null 2>&1
sleep 9; shot f0-after-clear
say "STEP import-about"; adb shell input tap 540 2097; sleep 5; shot f1-about; focus
say "STEP import-tap"; adb shell input tap 755 1993; sleep 7; shot f3-import-picker; focus
say "MD5_ABOUT $(md5sum "$OUT/f1-about.png" | cut -d" " -f1)"; say "MD5_AFTERIMPORTTAP $(md5sum "$OUT/f3-import-picker.png" | cut -d" " -f1)"
dumpui "$OUT/import.xml"
say "IMPORT_LABELS $(labels "$OUT/import.xml")"
say "IMPORT_NODES_BEGIN"; nodes "$OUT/import.xml"; say "IMPORT_NODES_END"
prefs(){ adb shell 'cat /data/data/com.omegalampo.hadouta/shared_prefs/hadouta.xml 2>/dev/null' | tr -d '\r' | tr '\n' ' ' | head -c 400; }
hasmy(){ prefs | grep -q MYSTORY77; }
adb root >/dev/null 2>&1; sleep 3
say "PREFS_BEFORE $(prefs)"
try_pick(){ lbl=$1; shift
  say "TRY $lbl"; "$@"
  sleep 1; say "FOCUS1_$lbl $(adb shell dumpsys window | grep mCurrentFocus | head -1 | tr -d '\r')"
  sleep 1; say "FOCUS2_$lbl $(adb shell dumpsys window | grep mCurrentFocus | head -1 | tr -d '\r')"
  say "PREFS_$lbl $(prefs)"
  if hasmy; then say "PICK_OK $lbl"; return 0; fi
  return 1
}
tap_row(){ adb shell input tap 350 1271; }
tap_row2(){ adb shell input tap 350 1271; adb shell input tap 350 1271; }
tap_card(){ adb shell input tap 366 1030; }
tap_enter(){ adb shell input keyevent 66; }
try_pick A_taprow tap_row || try_pick B_enter tap_enter || try_pick C_doubletap tap_row2 || try_pick D_cardcenter tap_card || say "PICK_ALL_FAILED"
say "PREFS_AFTER_PICK $(prefs)"
say "FOCUS_AFTER_PICK $(adb shell dumpsys window | grep mCurrentFocus | head -1 | tr -d '\r')"
say "STEP back-from-picker"; adb shell input keyevent 4; sleep 4; shot g1-home-after-import; focus
dumpui "$OUT/app6.xml"
say "APP6_LABELS $(labels "$OUT/app6.xml")"
say "STEP force-stop-after-import"; adb shell am force-stop com.omegalampo.hadouta >/dev/null 2>&1; sleep 2
adb shell am start -W -n com.omegalampo.hadouta/.MainActivity >/dev/null 2>&1; sleep 9
shot g2-reopen-after-import
dumpui "$OUT/app7.xml"
say "APP7_LABELS $(labels "$OUT/app7.xml")"
say "STEP reexport"; adb shell input tap 540 2097; sleep 5; shot g3-about2
adb shell input tap 755 1855; sleep 6; shot g4-picker2; focus
dumpui "$OUT/picker2.xml"
say "PICKER2_LABELS $(labels "$OUT/picker2.xml")"
tapel "$OUT/picker2.xml" 'text="SAVE"' n7-save || tapel "$OUT/picker2.xml" 'container_save' n7-save2 || { say "COORD_TAP5 924 2163"; adb shell input tap 924 2163; }
sleep 8; focus; shot g5-after-save2
say "FILES_AFTER_REEXPORT $(adb shell 'ls -l /sdcard/Download 2>/dev/null' | tr '\n' ';')"
say "TEXT_ORIG $(adb shell 'cat /sdcard/Download/hadouta-backup.json 2>/dev/null' | tr '\n' ' ')"
say "TEXT_NEW $(adb shell 'cat "/sdcard/Download/hadouta-backup (1).json" 2>/dev/null' | tr '\n' ' ')"
say "SIZE_NEW $(adb shell 'wc -c "/sdcard/Download/hadouta-backup (1).json" 2>/dev/null' | tr -d '\r')"
i=0
while [ $i -lt 2 ]; do
  i=$((i+1))
  say "TOASTWIN$i $(adb shell dumpsys window windows 2>/dev/null | grep -iE 'Toast' | head -2 | tr '\n' '|')"
  adb shell uiautomator dump /sdcard/t$i.xml >/dev/null 2>&1
  adb pull /sdcard/t$i.xml "$OUT/toast$i.xml" >/dev/null 2>&1
  say "TOASTTXT$i $(labels "$OUT/toast$i.xml" | tr '|' ' ')"
  sleep 1
done
say "TOASTLOG $(adb logcat -d 2>/dev/null | grep -iE 'Toast|اتسترجع|مقروءش' | tail -8 | tr '\n' '|')"
shot f4-after-import; focus
dumpui "$OUT/app5.xml"
say "APP5_LABELS $(labels "$OUT/app5.xml")"
adb logcat -d > "$OUT/had.logcat" 2>/dev/null
say "LOGCAT_APP $(grep -i hadouta "$OUT/had.logcat" | tail -30 | tr '\n' '|')"
say "LOGCAT_BACKUP $(grep -iE 'backup|import picker' "$OUT/had.logcat" | tail -15 | tr '\n' '|')"
say "FATAL $(grep -ac 'FATAL EXCEPTION' "$OUT/had.logcat")"
say DONE
