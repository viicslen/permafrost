import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Kept outside the repository. Without it, release builds are left unsigned.
val signingDirectory = providers.environmentVariable("PERMAFROST_SIGNING")
    .orElse(
        providers.environmentVariable("XDG_DATA_HOME")
            .orElse(providers.systemProperty("user.home").map { "$it/.local/share" })
            .map { "$it/android/permafrost" },
    )
    .map(::file).get()
val signing = providers.fileContents(layout.file(provider { signingDirectory.resolve("keystore.properties") }))
    .asText.map { text -> Properties().apply { load(text.reader()) } }.orNull

// release-please updates this file.
val appVersion = providers.fileContents(rootProject.layout.projectDirectory.file("version.txt")).asText.get().trim()

android {
    namespace = "io.github.viicslen.permafrost"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "io.github.viicslen.permafrost"
        minSdk = 31
        targetSdk = 37
        versionName = appVersion
        versionCode = appVersion.split('.').fold(0) { code, part -> code * 100 + part.toInt() }
    }

    signingConfigs {
        signing?.let {
            create("release") {
                storeFile = signingDirectory.resolve(it.getProperty("storeFile"))
                storePassword = it.getProperty("password")
                keyAlias = it.getProperty("keyAlias")
                keyPassword = it.getProperty("password")
            }
        }
    }

    buildTypes {
        debug {
            // Lets a debug build sit next to the release, which has a different key.
            applicationIdSuffix = ".debug"
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        aidl = true
        buildConfig = true
        compose = true
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.navigation.suite)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.compose)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.navigation3.runtime)
    implementation(libs.navigation3.ui)
    implementation(libs.datastore)
    implementation(libs.coroutines)
    implementation(libs.serialization)
    implementation(libs.libsu.core)
    implementation(libs.libsu.service)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    testImplementation(libs.junit)
}

kotlin {
    compilerOptions {
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
        )
    }
}
