#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/shots; mkdir -p "$OUT"
say(){ echo "$*" | tee -a "$OUT/flow.log"; }
shot(){ adb exec-out screencap -p > "$OUT/$1"; say "SHOT $1 $(stat -c%s "$OUT/$1" 2>/dev/null)"; }
dump(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml 2>/dev/null | tr '<' '\n' > "$OUT/$1"; }
tapText(){ t="$1"; dump u.xml; b=$(grep -F "$t" "$OUT/u.xml" | grep -o 'bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' | head -1); if [ -z "$b" ]; then say "NOTFOUND $t"; return 1; fi; set -- $(echo "$b" | grep -o '[0-9]*'); adb shell input tap $(( ($1+$3)/2 )) $(( ($2+$4)/2 )) >/dev/null 2>&1; say "TAPPED $t"; sleep 3; return 0; }
start(){ adb shell am start -n "$1/.MainActivity" >/dev/null 2>&1; sleep 9; }

# fakka: real trip, then log screen and about
adb install -r -g /tmp/fakka.apk >/dev/null 2>&1
start com.omegalampo.fakka
shot f1.png
tapText "ابدأ الرحلة"
tapText "راكب 1" || tapText "راكب ١"
shot f2.png
tapText "خلصت الرحلة"
shot f3.png
tapText "احفظ الرحلة"
sleep 3
shot f4.png
tapText "السجل"
shot f5.png
adb shell input keyevent 4; sleep 2
tapText "عن التطبيق"
shot f6.png
adb uninstall com.omegalampo.fakka >/dev/null 2>&1

# makhrag: new call + settings
adb install -r -g /tmp/makhrag.apk >/dev/null 2>&1
start com.omegalampo.makhrag
shot m1.png
tapText "مكالمة جديدة"
shot m2.png
tapText "أصحابى"
shot m3.png
tapText "بعد ١٠ دقايق" || tapText "١٠ دقايق"
shot m4.png
adb shell input keyevent 4; sleep 2
tapText "الإعدادات"
shot m5.png
adb shell input keyevent 4; sleep 2
tapText "عن التطبيق"
shot m6.png
adb uninstall com.omegalampo.makhrag >/dev/null 2>&1

# hadouta: story reader
adb install -r -g /tmp/hadouta.apk >/dev/null 2>&1
start com.omegalampo.hadouta
shot h1.png
tapText "اقرأ"
shot h2.png
tapText "ادخل من الباب"
shot h3.png
tapText "التالى" || tapText "التالي"
shot h4.png
adb shell input keyevent 4; sleep 2
tapText "عن التطبيق"
shot h5.png
adb uninstall com.omegalampo.hadouta >/dev/null 2>&1
say DONE
