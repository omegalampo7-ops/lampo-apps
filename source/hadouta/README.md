# فكة — حساب أجرة الميكروباص

تطبيق أندرويد بسيط للي بيلبس في الميكروباص وبيلّم الأجرة. بيحسب الباقي في ضغطة،
وبيقولك في آخر الرحلة الفرق بين المفروض واللي في إيدك.

**الحقوق:** © 2026 Lampo Apps. كل الحقوق محفوظة.
**الإصدار:** 1.0.0 (versionCode 1) · **الحزمة:** `com.omegalampo.fakka` · **minSdk:** 24

## إيه اللي بيعمله

- تحدد أجرة الراكب (أرقام جاهزة أو كتابة).
- كل راكب يدفع، تضغط اللي دفعه، والتطبيق يقولك الباقي **وكمان الفكة اللي تديهاله**
  (مثال: الباقي 30 → 20 + 10).
- لو أكتر من راكب دفعوا مع بعض، تحدد عددهم الأول.
- في آخر الرحلة: تكتب الكاش اللي في إيدك، والتطبيق يقولك مظبوط / ناقص كام / زيادة كام.
- كل رحلة بتتحفظ في السجل مع إجمالي الشهر.

## الخصوصية

مفيش إنترنت، مفيش حساب، مفيش صلاحيات. كل البيانات على التليفون في SharedPreferences.

## البناء

مفيش Gradle: `build.sh` بيستخدم aapt2 → javac → d8 → zipalign → apksigner.

```
JAVA_HOME=/path/to/jdk17 APP_ID=fakka APK_NAME=fakka-1.0.0.apk \
KS_PASS=... BT=/path/to/build-tools PLATFORM=/path/to/android.jar ./build.sh
```

## الشاشات

`core/` هي كل الواجهة والمنطق (Java عادي بدون أندرويد). `android/` هو الغلاف
(Activity + Canvas painter + SharedPreferences). `desktop/` بيرسم نفس الشاشات
على الكمبيوتر (Java2D) عشان تراجع التصميم وتشغل الاختبارات:

```
java -cp out/core:out/preview com.omegalampo.fakka.preview.Test    # 42 فحص
java -cp out/core:out/preview com.omegalampo.fakka.preview.Preview /tmp/preview
```
