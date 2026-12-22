#!/usr/bin/env bash
set -uo pipefail
PKG=com.omegalampo.makhrag
OUT=/tmp/fontfix2; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes)"; }
adb wait-for-device
until [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; do sleep 5; done
sleep 15
{ echo "wm size: $(adb shell wm size | tr -d '\r')"; echo "abi: $(adb shell getprop ro.product.cpu.abi | tr -d '\r')"; } | tee "$OUT/device.txt"
adb uninstall $PKG 2>&1 | tail -1
adb install -r /tmp/fontfix2/apk/makhrag-plain-fontfix2.apk 2>&1 | tail -2 | tee "$OUT/install.txt"
adb logcat -c
adb shell am start -W -n $PKG/.MainActivity 2>&1 | tail -2 | tee "$OUT/start.txt"
sleep 10
shot f1-home
echo "===== FONTPROBE (verbatim) ====="
adb logcat -d -s fontprobe 2>&1 | tee "$OUT/fontprobe.txt"
echo "===== fontprobe with all buffers / any tag containing font ====="
adb logcat -d 2>&1 | grep -aiE "fontprobe|hasGlyph|LOAD FAILED|NotoSansArabic" | tee "$OUT/fontprobe-all.txt"
echo "===== open the notification shade and tap the notification ====="
adb shell cmd statusbar expand-notifications 2>&1 | tail -1
sleep 4
shot f2-shade
adb shell dumpsys notification --noredact 2>/dev/null | grep -aE "pkg=com.omegalampo.makhrag|android.title|android.text" | head -10 | tee "$OUT/notification.txt"
adb shell input tap 540 780; sleep 8; shot f3-call
adb logcat -d -v time > "$OUT/logcat.txt" 2>&1 || true
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
grep -acE "FATAL|AndroidRuntime" "$OUT/logcat.txt" | tee "$OUT/fatal-count.txt"
adb shell dumpsys window 2>/dev/null | grep -E "mCurrentFocus" | tee "$OUT/focus.txt"
md5sum "$OUT"/*.png | tee "$OUT/md5s.txt"
tar czf /tmp/fontfix2.tgz -C /tmp fontfix2
say DONE
