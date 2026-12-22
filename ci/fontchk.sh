#!/bin/bash
set -x
D=/tmp/fontchk; mkdir -p $D
adb wait-for-device; until [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; do sleep 5; done
sleep 15
echo "===== SYSTEM FONTS (arab / naskh / noto) ====="
adb shell ls /system/fonts 2>&1 | grep -iE 'arab|naskh|noto' | tee $D/fonts-arab.txt
echo "===== ALL FONT COUNT ====="
adb shell ls /system/fonts 2>&1 | tee $D/fonts-all.txt | wc -l | tee $D/font-count.txt
echo "===== LOCALE ====="
{ echo "system_locales: $(adb shell settings get system system_locales 2>&1 | tr -d '\r')"
  echo "persist.sys.locale: $(adb shell getprop persist.sys.locale 2>&1 | tr -d '\r')"
  echo "ro.product.locale: $(adb shell getprop ro.product.locale 2>&1 | tr -d '\r')"
  echo "ro.product.cpu.abi: $(adb shell getprop ro.product.cpu.abi 2>&1 | tr -d '\r')"; } | tee $D/locale.txt
echo "===== INSTALL plain APK ====="
ls -l /tmp/mkproof/apk/ ; adb install -r /tmp/mkproof/apk/*.apk 2>&1 | tail -3 | tee $D/install.txt
adb shell pm grant com.omegalampo.makhrag android.permission.POST_NOTIFICATIONS 2>/dev/null
adb shell am start -n com.omegalampo.makhrag/.MainActivity
sleep 10
adb shell screencap -p /sdcard/f1.png && adb pull /sdcard/f1.png $D/f1-main.png
adb shell dumpsys window 2>/dev/null | grep -E "mCurrentFocus" | tee $D/focus.txt
echo "===== fonts on device: does the system have Arabic? ====="
adb shell "ls -l /system/fonts/ | grep -ciE 'arab|naskh'" | tee $D/arab-count.txt
echo "===== try posting a test notification with Arabic via am ====="
adb shell dumpsys notification --noredact 2>/dev/null | grep -A2 "android.title" | head -10 | tee $D/notif-titles.txt
md5sum $D/*.png 2>/dev/null | tee $D/md5s.txt
tar czf /tmp/fontchk.tgz -C /tmp fontchk
