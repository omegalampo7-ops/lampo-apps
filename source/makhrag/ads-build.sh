#!/bin/bash
# Ads variant of makhrag. MODE=test (default) -> Google's test ids. MODE=live -> ads/live.xml (real ids).
# The two never mix: the build refuses to produce either variant if the wrong ids are in place.
set -e
PROJ="$(cd "$(dirname "$0")" && pwd)"
cd "$PROJ"
MODE=${MODE:-test}
APP_ID=makhrag
TEST_MARK=3940256099942544

rm -f res/values/ads.xml
if [ "$MODE" = "live" ]; then
  [ -f ads/live.xml ] || { echo "REFUSING: ads/live.xml is missing"; exit 3; }
  cp ads/live.xml res/values/ads.xml
  if grep -q "$TEST_MARK" res/values/ads.xml; then rm -f res/values/ads.xml; echo "REFUSING: Google test ids inside a LIVE build"; exit 4; fi
  if grep -q 'REPLACE_WITH' res/values/ads.xml; then rm -f res/values/ads.xml; echo "REFUSING: live ids are still placeholders"; exit 5; fi
  APK_NAME=makhrag-1.0.17.apk
else
  cp ads/test.xml res/values/ads.xml
  if ! grep -q "$TEST_MARK" res/values/ads.xml; then rm -f res/values/ads.xml; echo "REFUSING: TEST build without Google test ids"; exit 6; fi
  APK_NAME=makhrag-1.0.17-ads-test.apk
fi

KS_PASS=$(cat "$HOME/apps/keys/$APP_ID.pass" | tr -d '\n\r')
APP_ID=$APP_ID KS_PASS=$KS_PASS APK_NAME=$APK_NAME bash "$HOME/apps/build-ads.sh"
rm -f res/values/ads.xml

# verify the id that actually landed in the apk
BT=/tmp/sdk/android-16
GOT=$("$BT/aapt2" dump badging "dist/$APK_NAME" 2>/dev/null | grep -o 'ca-app-pub-[0-9]*[~/][0-9]*' | head -1)
echo "admob id in apk: ${GOT:-none}"
if [ "$MODE" = "live" ] && echo "$GOT" | grep -q "$TEST_MARK"; then echo "BUILD BAD: test id in live apk"; exit 7; fi
if [ "$MODE" != "live" ] && ! echo "$GOT" | grep -q "$TEST_MARK"; then echo "BUILD BAD: no test id in test apk"; exit 8; fi
ls -l "dist/$APK_NAME"
