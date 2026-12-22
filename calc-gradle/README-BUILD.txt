CALC / آلة حاسبة — Gradle source, ready for CI
package: com.omegalampo.calc
versionCode 1 / versionName 1.0

Layout
  settings.gradle          repositories + rootProject "calc", include ":app"
  build.gradle             AGP 8.7.3 declared, apply false
  gradle.properties        ADMOB_APP_ID / ADMOB_BANNER_UNIT (currently PASTE_ME)
  app/build.gradle         compileSdk 35, minSdk 24, targetSdk 36, ads 25.6.0
  app/src/main/AndroidManifest.xml
  app/src/main/java/com/omegalampo/calc/Main.java     WebView + one banner
  app/src/main/assets/index.html                      the whole calculator UI + logic
  app/src/main/res/values/strings.xml
  keystore/calc-release.jks                           signing key, alias "upload" (password NOT here)

Build — TEST (this is what CI runs; Google test ids, nothing is billed, safe to tap)
  ./gradlew :app:assembleRelease -PtestAds=true
  -> app/build/outputs/apk/release/app-release-unsigned.apk

Build — RELEASE (real ids; only when the owner has supplied them)
  fill ADMOB_APP_ID and ADMOB_BANNER_UNIT in gradle.properties
  ./gradlew :app:assembleRelease
  A release build with PASTE_ME left in place fails on purpose.

Signing
  There is NO signingConfigs block on purpose. CI never sees a keystore or a password.
  The owner signs the unsigned APK:
    apksigner sign --ks keystore/calc-release.jks --ks-key-alias upload \
      --in app-release-unsigned.apk --out CALC-1.0.apk
  Expected signer (SHA-256 of the certificate):
    85:85:CA:FC:41:EC:D4:DF:CC:0E:16:DA:E1:67:53:38:9E:7C:37:18:7B:55:DC:00:91:20:BB:81:A4:E9:FC:46

Ad ID rules
  * An AdMob App ID belongs to ONE package. Never put another app's App ID here.
    Doing that is invalid traffic and can close the AdMob account.
  * Every build a human will touch, and every screenshot, must use -PtestAds=true.
  * The banner unit reaches the code through BuildConfig.BANNER_UNIT.

Not verified here
  The ads code (MobileAds.initialize + AdView.loadAd) has never been compiled: this machine has
  no Gradle and no Android SDK. The first real compile happens on CI. Everything else in
  index.html was run and measured in a browser.
