#!/usr/bin/env bash
# One click: build fakka, run the unit tests, run Omega's exact trip scenario,
# and render every screen to PNG. Anything red stops the script.
set -e
cd "$(dirname "$0")"

J=${JAVA_HOME:-/tmp/jdk}
BT=${BT:-/tmp/sdk/android-16}
PLATFORM=${PLATFORM:-/tmp/sdk/android-35/android.jar}

echo "== compile"
rm -rf out/core out/preview && mkdir -p out/core out/preview
"$J/bin/javac" -encoding UTF-8 -d out/core $(find core -name '*.java')
"$J/bin/javac" -encoding UTF-8 -cp out/core -d out/preview desktop/com/omegalampo/fakka/preview/*.java

echo "== unit tests"
"$J/bin/java" -Djava.awt.headless=true -cp out/core:out/preview com.omegalampo.fakka.preview.Test

echo "== Omega's trip scenario"
"$J/bin/java" -Djava.awt.headless=true -cp out/core:out/preview com.omegalampo.fakka.preview.Scenario

echo "== render every screen"
"$J/bin/java" -Djava.awt.headless=true -cp out/core:out/preview com.omegalampo.fakka.preview.Audit /tmp/verify-fakka >/tmp/verify-fakka.log
grep -c "ok$" /tmp/verify-fakka.log | sed 's/^/   controls inside and clear: /'
grep -E "OUTSIDE" /tmp/verify-fakka.log || echo "   nothing outside the screen"

echo "== apk"
JAVA_HOME=$J PATH=$J/bin:$PATH BT=$BT PLATFORM=$PLATFORM \
  APP_ID=fakka APK_NAME=fakka-check.apk KS_PASS=$(cat ~/apps/keys/fakka.pass) ./build.sh | tail -1
sha256sum dist/fakka-check.apk
echo "VERIFY DONE"
