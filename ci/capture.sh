#!/usr/bin/env bash
# لقطات Lampo Note على محاكى AOSP: adb root + حقن قاعدة البيانات + تنقّل بالـuiautomator.
set -uo pipefail
PKG="${PKG:-com.lampo.note}"
APK="${APK:-apps/lampo-note-1.0.30.apk}"
WHICH="${WHICH:-ar}"
OUT="${OUT:-/tmp/shots/$WHICH}"
DB="${DB:-space_ocean_notes.db}"
mkdir -p "$OUT" /tmp/work
echo "APK=$APK WHICH=$WHICH OUT=$OUT"
sha256sum "$APK" | tee "$OUT/apk-sha256.txt"

adb wait-for-device
adb root > "$OUT/root.txt" 2>&1 || true
sleep 4
adb wait-for-device
adb shell id >> "$OUT/root.txt" 2>&1 || true
adb shell wm size | tee "$OUT/screen.txt"
adb install -r "$APK" 2>&1 | tee "$OUT/install.txt"

adb shell am start -n "$PKG/.MainActivity" > "$OUT/first-start.txt" 2>&1 || true
sleep 12
adb shell am force-stop "$PKG"
sleep 2

DBS="/data/data/$PKG/databases"
adb shell "ls -l $DBS" | tee "$OUT/db-before.txt" || true
if ! adb pull "$DBS/$DB" /tmp/work/n.db 2>>"$OUT/db-before.txt"; then
  echo "DB PULL FAILED"; adb shell "ls -R /data/data/$PKG" | tee -a "$OUT/db-before.txt"; exit 1
fi
# التطبيق شغال فى وضع WAL: الجداول بتتكتب فى -wal مش فى الـdb، فلازم نسحبهم كلهم
adb pull "$DBS/$DB-wal" /tmp/work/n.db-wal >>"$OUT/db-before.txt" 2>&1 || true
adb pull "$DBS/$DB-shm" /tmp/work/n.db-shm >>"$OUT/db-before.txt" 2>&1 || true
ls -l /tmp/work/n.db* | tee -a "$OUT/db-before.txt"
sqlite3 /tmp/work/n.db "PRAGMA wal_checkpoint(TRUNCATE);" || { echo "CHECKPOINT FAILED"; exit 1; }
echo "tables: $(sqlite3 /tmp/work/n.db '.tables' | tr '\n' ' ')" | tee "$OUT/seed.txt"
sqlite3 /tmp/work/n.db < "/tmp/work/seed-$WHICH.sql" || { echo "SEED FAILED"; exit 1; }
sqlite3 /tmp/work/n.db "PRAGMA wal_checkpoint(TRUNCATE); PRAGMA journal_mode=DELETE;" >>"$OUT/seed.txt" 2>&1 || true
echo "rows after seed: $(sqlite3 /tmp/work/n.db 'select count(*) from notes;')" | tee -a "$OUT/seed.txt"
rm -f /tmp/work/n.db-wal /tmp/work/n.db-shm

adb shell am force-stop "$PKG"
adb shell "rm -f $DBS/$DB-wal $DBS/$DB-shm"
adb push /tmp/work/n.db "$DBS/$DB" | tee -a "$OUT/seed.txt"
OWN="$(adb shell stat -c %u:%g "$DBS" | tr -d '\r')"
adb shell "chown $OWN $DBS/$DB" || true
adb shell "chmod 660 $DBS/$DB" || true
adb shell "ls -l $DBS" | tee -a "$OUT/seed.txt"

adb shell am start -n "$PKG/.MainActivity" > "$OUT/second-start.txt" 2>&1 || true
sleep 10

dump_ui () { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$OUT/$1.ui.xml" >/dev/null 2>&1 || true; }
shot () { sleep 1; adb exec-out screencap -p > "$OUT/$1.png"; dump_ui "$1"; echo "$1.png = $(stat -c%s "$OUT/$1.png") bytes"; }
tap_text () {
  dump_ui "tap-$1"
  local XY
  XY=$(python3 /tmp/work/find.py "$1" "$OUT/tap-$1.ui.xml")
  if [ -z "$XY" ]; then echo "TAP NOT FOUND: $1"; return 1; fi
  echo "tap '$1' at $XY"
  adb shell input tap $XY
  sleep 2
}

# أول تشغيل بيفتح شاشة اختيار اللغة — لازم نختار اللغة الأول
if [ "$WHICH" = "en" ]; then LANG_BTN="English"; else LANG_BTN="العربية"; fi
if tap_text "$LANG_BTN"; then echo "picked language: $LANG_BTN"; sleep 4; dump_ui "after-lang"; else echo "LANG TAP NOT FOUND ($LANG_BTN)"; fi

shot 01-home
if tap_text "البحر في الليل"; then sleep 3; shot 02-editor; adb shell input keyevent KEYCODE_BACK; sleep 2; else shot 02-editor; fi
if tap_text "التركيز"; then shot 03-focus; adb shell input keyevent KEYCODE_BACK; sleep 1; else shot 03-focus; fi
if tap_text "الموسيقى"; then shot 04-music; adb shell input keyevent KEYCODE_BACK; sleep 1; else shot 04-music; fi
if tap_text "الإنجازات"; then shot 05-achievements; else shot 05-achievements; fi

adb logcat -d > "$OUT/logcat.txt" 2>/dev/null || true
md5sum "$OUT"/*.png | tee "$OUT/md5.txt"
ls -l "$OUT"
