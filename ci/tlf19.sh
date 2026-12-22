#!/usr/bin/env bash
# tlf19: THE LAST FRONTIER 1.5 (vc9) - package proof + Arabic UI proof + play by coordinates.
set -uo pipefail
PKG=com.omegalampo.lastfrontier
OUT=/tmp/tlf19; mkdir -p "$OUT"
say(){ echo "$*"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 ($(wc -c < "$OUT/$1.png") bytes)"; }
tap(){ adb shell input tap "$1" "$2"; say "TAP $1 $2"; sleep "${3:-0.5}"; }
START_X=887; START_Y=690; CONT_X=887; CONT_Y=828; BAG_X=1575; BAG_Y=68; ACT_X=1658; ACT_Y=951
LSDIR="/data/data/$PKG/app_webview/Local Storage/leveldb"
lsls(){ adb shell "ls -la '$LSDIR'" > "$OUT/$1-ls.txt" 2>&1; say "LS $1:"; head -8 "$OUT/$1-ls.txt"
  { adb shell "cat '$LSDIR'/*.log 2>/dev/null"; adb shell "cat '$LSDIR'/*.ldb 2>/dev/null"; } \
    | tr -c '[:print:]\n' '\n' | grep -aE 'underhold|save|wood|Wood|depth|inv|bag' | sort -u | head -60 > "$OUT/$1-strings.txt"
  say "STRINGS $1 ($(wc -l < "$OUT/$1-strings.txt")):"; head -30 "$OUT/$1-strings.txt"; }

adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200 >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null 2>&1
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null 2>&1
sleep 2

say "############ 1. CLEAN INSTALL 1.5"
adb uninstall "$PKG" 2>&1 | tail -1
adb install test-apks/tlf15.apk 2>&1 | tee "$OUT/install.txt" | tail -3
say "=== dumpsys package ==="
adb shell dumpsys package "$PKG" 2>/dev/null > "$OUT/dumpsys.txt"
grep -E "versionName|versionCode|primaryCpuAbi|minSdk|targetSdk" "$OUT/dumpsys.txt" | head -8 | tee "$OUT/version.txt"
say "=== requested permissions ==="
awk '/requested permissions:/{f=1;next} f&&/^ *[a-z]/{print;next} f{exit}' "$OUT/dumpsys.txt" | tee "$OUT/permissions.txt"
say "PERM LINES: $(wc -l < "$OUT/permissions.txt")"
say "=== install-time permissions block ==="
grep -A6 "install permissions" "$OUT/dumpsys.txt" | head -10 | tee "$OUT/permissions-install.txt"
say "=== device clock ==="
adb shell date | tee "$OUT/device-date.txt"

say "############ 2. LAUNCH + TITLE (Arabic proof)"
adb logcat -c
adb shell am start -W -n "$PKG/.Main" 2>&1 | tail -3 | tee "$OUT/start.txt"
sleep 14; shot t1-title
adb shell date | tee -a "$OUT/device-date.txt"

say "############ 3. START BY COORDINATE"
tap "$START_X" "$START_Y" 1
sleep 8; shot t2-game
say "=== walk + dig ==="
adb shell input swipe 300 820 620 820 900; sleep 1
for y in 480 540 600; do for x in $(seq 200 100 1600); do tap $x $y 0.30; done; done
sleep 2; shot t3-dug-trunks
for y in 700 760; do for x in $(seq 200 100 1600); do tap $x $y 0.30; done; done
sleep 2; shot t4-dug-ground
for i in $(seq 1 8); do tap "$ACT_X" "$ACT_Y" 0.6; done
sleep 2; shot t5-after-act
tap "$BAG_X" "$BAG_Y" 1; sleep 4; shot t6-bag
adb shell input keyevent 4; sleep 3; shot t7-bag-closed

say "############ 4. LOCALSTORAGE AFTER PLAYING"
adb root >/dev/null 2>&1; sleep 3; adb wait-for-device
lsls before-save

say "############ 5. FORCE-STOP + RELAUNCH"
adb shell am force-stop "$PKG"; sleep 4
adb shell am start -W -n "$PKG/.Main" 2>&1 | tail -2 | tee -a "$OUT/start.txt"
sleep 14; shot t8-relaunch
lsls after-save
tap "$CONT_X" "$CONT_Y" 1
sleep 10; shot t9-continue
tap "$BAG_X" "$BAG_Y" 1; sleep 4; shot t10-bag-after-restart
adb shell input keyevent 4; sleep 2
adb shell input keyevent 4; sleep 3; shot t11-back1
adb shell dumpsys window 2>/dev/null | grep -E "mCurrentFocus" | head -2 | tee "$OUT/focus.txt"

say "############ 6. LOGS"
adb logcat -d -v time > "$OUT/logcat-full.txt" 2>&1 || true
grep -aE "FATAL|AndroidRuntime" "$OUT/logcat-full.txt" | head -20 | tee "$OUT/fatal.txt"
adb logcat -b crash -d > "$OUT/crash.txt" 2>&1 || true
say "=== crash ==="; cat "$OUT/crash.txt"
say "=== md5 ==="; md5sum "$OUT"/*.png
