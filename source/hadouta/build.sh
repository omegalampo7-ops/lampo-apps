#!/bin/bash
# Builds a signed APK without Gradle: aapt2 -> javac -> d8 -> zipalign -> apksigner.
set -e
PROJ="$(cd "$(dirname "$0")" && pwd)"
JAVA_HOME=${JAVA_HOME:-/tmp/jdk-17.0.21.1+2}
BT=${BT:-/tmp/sdk/android-16}
PLATFORM=${PLATFORM:-/tmp/sdk/android-35/android.jar}
MIN_SDK=${MIN_SDK:-24}
TARGET_SDK=${TARGET_SDK:-34}
KEYSTORE=${KEYSTORE:-$HOME/apps/keys/$APP_ID.jks}
OUT=${OUT:-$PROJ/dist}

cd "$PROJ"
rm -rf build gen dist
mkdir -p build gen dist

"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/base.apk -I "$PLATFORM" \
  --manifest AndroidManifest.xml -R build/res.zip \
  --java gen --min-sdk-version $MIN_SDK --target-sdk-version $TARGET_SDK \
  -A assets --auto-add-overlay

mkdir -p build/classes
find core android gen -name '*.java' > build/sources.txt
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 11 -target 11 -nowarn \
  -classpath "$PLATFORM" \
  -d build/classes @build/sources.txt

mkdir -p build/dex
find build/classes -name '*.class' > build/classes.txt
"$BT/d8" --release --min-api $MIN_SDK --lib "$PLATFORM" --output build/dex @build/classes.txt

cp build/base.apk build/unsigned.apk
(cd build/dex && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -p -f 4 build/unsigned.apk build/aligned.apk

"$BT/apksigner" sign --ks "$KEYSTORE" --ks-key-alias upload \
  --ks-pass pass:"$KS_PASS" --key-pass pass:"$KS_PASS" \
  --out "dist/$APK_NAME" build/aligned.apk

"$BT/apksigner" verify --print-certs "dist/$APK_NAME" | head -5
ls -l "dist/$APK_NAME"
