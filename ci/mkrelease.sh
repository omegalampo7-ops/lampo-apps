#!/usr/bin/env bash
set -uo pipefail
PKG=com.omegalampo.makhrag
OUT=/tmp/mkrelease; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes)"; }
adb wait-for-device
until [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; do sleep 5; done
sleep 15
{ echo "wm size: $(adb shell wm size | tr -d '\r')"; echo "abi: $(adb shell getprop ro.product.cpu.abi | tr -d '\r')"; } | tee "$OUT/device.txt"
adb uninstall $PKG 2>&1 | tail -1
adb install -r /tmp/mkrelease/apk/makhrag-1.0.30.apk 2>&1 | tail -2 | tee "$OUT/install.txt"
adb logcat -c
adb shell am start -W -n $PKG/.MainActivity 2>&1 | tail -2 | tee "$OUT/start.txt"
sleep 12
shot r1-home
echo "=== uiautomator dump of the home screen (proves the strings) ==="
adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml > "$OUT/home.xml" 2>/dev/null
grep -oE 'text="[^"]+"' "$OUT/home.xml" | head -20 | tee "$OUT/home-texts.txt"
adb shell cmd statusbar expand-notifications 2>&1 | tail -1; sleep 4; shot r2-shade
adb shell dumpsys notification --noredact 2>/dev/null | grep -aE "pkg=com.omegalampo.makhrag|android.title|android.text" | head -8 | tee "$OUT/notification.txt"
adb shell input tap 540 780; sleep 8; shot r3-call
adb logcat -d -v time > "$OUT/logcat.txt" 2>&1 || true
grep -acE "FATAL|AndroidRuntime" "$OUT/logcat.txt" | tee "$OUT/fatal-count.txt"
adb shell dumpsys window 2>/dev/null | grep -E "mCurrentFocus" | tee "$OUT/focus.txt"
md5sum "$OUT"/*.png | tee "$OUT/md5s.txt"
tar czf /tmp/mkrelease.tgz -C /tmp mkrelease
say DONE
