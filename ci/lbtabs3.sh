#!/usr/bin/env bash
set -uo pipefail
OUT=/tmp/shots; mkdir -p "$OUT"
say(){ echo "$*" | tee -a "$OUT/lbtabs.log"; }
shot(){ adb exec-out screencap -p > "$OUT/$1.png"; say "SHOT $1 $(stat -c%s "$OUT/$1.png")"; }
BT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)

# the shipped build, unchanged
adb install -r -g /tmp/old.apk >/dev/null 2>&1 || say "INSTALL_OLD_FAIL"
adb shell am start -W -n com.omegasong.lampbook/.Main >/dev/null 2>&1
sleep 14; shot before-tabs
adb shell dumpsys window | grep mCurrentFocus | head -1 | tr -d '\r' | tee -a "$OUT/lbtabs.log"

# same build with only style.css replaced by the fixed one
rm -rf /tmp/patch && mkdir -p /tmp/patch/a/assets && cd /tmp/patch
cp /tmp/old.apk /tmp/patch/new.apk
unzip -p /tmp/old.apk assets/style.css > /tmp/patch/a/assets/style.css
cat >> /tmp/patch/a/assets/style.css <<'CSS'

/* شريط التابات: صفّين كاملين — مفيش تاب بيتقص ولا بيتخفّى ورا تدرّج */
#tabs{flex-wrap:wrap;overflow-x:visible;scroll-snap-type:none;row-gap:6px;justify-content:center;
  -webkit-mask-image:none;mask-image:none;padding-inline:10px}
#tabs::before,#tabs::after{display:none}
#tabs .tab{flex:0 1 auto}
CSS
keytool -genkeypair -keystore /tmp/dbg.jks -storepass android -keypass android -alias a \
  -keyalg RSA -keysize 2048 -validity 1000 -dname "CN=test" >/dev/null 2>&1
( cd /tmp/patch/a && zip -q /tmp/patch/new.apk assets/style.css )
"$BT"/zipalign -f 4 /tmp/patch/new.apk /tmp/patch/aligned.apk
"$BT"/apksigner sign --ks /tmp/dbg.jks --ks-pass pass:android --key-pass pass:android \
  --out /tmp/patch/signed.apk /tmp/patch/aligned.apk >/dev/null 2>&1 || say "SIGN_FAIL"
adb uninstall com.omegasong.lampbook >/dev/null 2>&1
adb install -r -g /tmp/patch/signed.apk > /tmp/patch/install.log 2>&1 || say "INSTALL_NEW_FAIL $(cat /tmp/patch/install.log | tr '\n' ' ')"
adb shell am start -W -n com.omegasong.lampbook/.Main >/dev/null 2>&1
sleep 14; shot after-tabs
adb shell dumpsys window | grep mCurrentFocus | head -1 | tr -d '\r' >> "$OUT/lbtabs.log"
adb logcat -d > "$OUT/lbtabs-full.log" 2>/dev/null
say "FATAL_COUNT $(grep -ac 'FATAL EXCEPTION' "$OUT/lbtabs-full.log")"
say DONE
