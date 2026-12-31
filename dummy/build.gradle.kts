plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "io.github.viicslen.permafrost.dummy"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    buildToolsVersion = "37.0.0"

    defaultConfig {
        minSdk = 31
        targetSdk = 37
        versionCode = 1
        versionName = "1"
    }
}
