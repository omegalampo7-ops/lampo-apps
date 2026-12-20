#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/shots; mkdir -p "$OUT"
PKG=com.lampo.note
APK=/tmp/lampo-note.apk
say(){ echo "$*" | tee -a "$OUT/spark.log"; }
shot(){ adb exec-out screencap -p > "$OUT/$1"; say "SHOT $1 $(stat -c%s "$OUT/$1" 2>/dev/null)"; }
dump(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml 2>/dev/null | tr '<' '\n' > "$OUT/$1"; }
tapText(){ t="$1"; dump u.xml; b=$(grep -F "$t" "$OUT/u.xml" | grep -o 'bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' | head -1); if [ -z "$b" ]; then say "NOTFOUND $t"; return 1; fi; set -- $(echo "$b" | grep -o '[0-9]*'); adb shell input tap $(( ($1+$3)/2 )) $(( ($2+$4)/2 )) >/dev/null 2>&1; say "TAPPED $t"; sleep 3; return 0; }
adb install -r -g "$APK" 2>&1 | tail -1 | tee -a "$OUT/spark.log"
adb logcat -c 2>/dev/null || true
adb shell am start -n "$PKG/com.lampo.note.MainActivity" >/dev/null 2>&1
sleep 12
dump step0.xml; shot step0.png
tapText "العربية" || true
sleep 3
dump step1.xml; shot step1.png
tapText "تخطي" || tapText "تخطّي" || tapText "Skip" || true
sleep 2
dump step2.xml; shot step2.png
tapText "ابدأ الكتابة" || true
sleep 4
tapText "شعر" || true
sleep 6
tapText "بدون فصول" || true
sleep 5
adb shell input keyevent 111 >/dev/null 2>&1; sleep 2
adb shell input swipe 540 600 540 1800 400 >/dev/null 2>&1; sleep 1
adb shell input swipe 540 600 540 1800 400 >/dev/null 2>&1; sleep 2
dump before.xml; shot before.png
say "BEFORE_SPARK $(grep -c 'سكون' "$OUT/before.xml")"
i=0
while [ $i -lt 25 ]; do adb shell input text "ab%scd%s" >/dev/null 2>&1; i=$((i+1)); sleep 0.4; done
sleep 4
adb logcat -d 2>/dev/null | grep -aE "LBCON (TYPEDWORDS|SPARK)" | tail -12 | tee -a "$OUT/spark.log"
adb shell input keyevent 111 >/dev/null 2>&1; sleep 1
adb shell input swipe 540 600 540 1800 400 >/dev/null 2>&1; sleep 1
adb shell input swipe 540 600 540 1800 400 >/dev/null 2>&1; sleep 2
dump after.xml; shot after.png
say "AFTER_SUKOON $(grep -c 'سكون' "$OUT/after.xml")"
say "AFTER_LAM3A $(grep -c 'لمعة' "$OUT/after.xml")"
adb logcat -d > "$OUT/full.log" 2>/dev/null
say DONE
