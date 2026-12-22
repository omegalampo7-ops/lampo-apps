#!/usr/bin/env bash
# لقطات LampBook على المحاكى من غير أى تدخل بشرى.
# APK: مسار الـAPK (افتراضياً أول ملف فى /tmp/apk)، OUT: مجلد اللقطات، WAIT: ثوانى الانتظار بعد الفتح.
set -euo pipefail
APK="${APK:-$(ls /tmp/apk/*.apk | head -1)}"
OUT="${OUT:-/tmp/lampbook-emu}"
WAIT="${WAIT:-20}"
PKG=com.omegasong.lampbook
mkdir -p "$OUT"
echo "APK=$APK"
sha256sum "$APK" | tee "$OUT/apk-sha256.txt"
adb shell wm size | tee "$OUT/screen.txt"
adb install -r "$APK" 2>&1 | tee "$OUT/install.txt"
adb shell dumpsys package "$PKG" | grep -E 'versionCode|versionName' | tee "$OUT/version.txt" || true
adb logcat -c || true

# اسم الـactivity الحقيقى من الجهاز نفسه — مش مفترض
ACT="$(adb shell cmd package resolve-activity --brief "$PKG" | tail -1 | tr -d '\r')"
echo "ACT=$ACT" | tee "$OUT/activity.txt"
case "$ACT" in
  *"$PKG"*) ;;
  *) echo "RESOLVE FAIL: '$ACT' مش بتاع $PKG"; exit 1 ;;
esac

shoot () { # $1 = اسم الملف، $2 = lb_mode (اختيارى)
  adb shell am force-stop "$PKG" || true
  if [ -n "${2:-}" ]; then
    adb shell am start -n "$ACT" --es lb_mode "$2" | tee "$OUT/$1.start.txt"
  else
    adb shell am start -n "$ACT" | tee "$OUT/$1.start.txt"
  fi
  sleep "$WAIT"
  adb exec-out screencap -p > "$OUT/$1.png"
  adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' | head -3 > "$OUT/$1.focus.txt" || true
  adb shell pidof "$PKG" > "$OUT/$1.pid.txt" || true
  # فشل صريح لو التطبيق مش فى المقدمة — لقطة الشاشة الرئيسية مش دليل نجاح
  if ! grep -q "$PKG" "$OUT/$1.focus.txt"; then
    echo "FOCUS FAIL عند $1 — التطبيق مش فى المقدمة"; cat "$OUT/$1.focus.txt"; exit 1
  fi
  # فشل صريح لو الشاشة سودا بالكامل
  SZ=$(stat -c%s "$OUT/$1.png")
  echo "$1.png = $SZ بايت"
  if [ "$SZ" -lt 20000 ]; then echo "BLANK FAIL عند $1 — اللقطة $SZ بايت"; exit 1; fi
}

shoot 1-home
shoot 2-apps apps
shoot 3-zoom zoom

adb logcat -d -s LBTIME:V AndroidRuntime:E > "$OUT/logcat.txt" || true
ls -l "$OUT"
