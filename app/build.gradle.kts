plugins {
    id("com.android.application") version "8.6.1"
}

android {
    namespace = "com.example.geelyparked"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        applicationId = "com.example.geelyparked"
        minSdk = 35
        targetSdk = 35
        versionCode = 10
        versionName = "2.7"
    }
}
