plugins { id("com.android.application") }

android {
    namespace = "com.omegalampo.adsproof"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.omegalampo.adsproof"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "0.1"
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            // deliberately NO signingConfig: the release APK stays unsigned
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("com.google.android.gms:play-services-ads:25.6.0")
}
