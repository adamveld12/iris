plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.iris"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.vdhsn.iris"
        minSdk = 29
        targetSdk = 35
        versionCode = (findProperty("versionCode") as String?)?.toInt() ?: 1
        versionName = (findProperty("versionName") as String?) ?: "0.1"
    }
    signingConfigs {
        System.getenv("IRIS_DEBUG_KEYSTORE_FILE")?.let { keystore ->
            getByName("debug") {
                storeFile = file(keystore)
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
        System.getenv("IRIS_KEYSTORE_FILE")?.let { keystore ->
            create("release") {
                storeFile = file(keystore)
                storePassword = System.getenv("IRIS_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("IRIS_KEY_ALIAS")
                keyPassword = System.getenv("IRIS_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            manifestPlaceholders["appLabel"] = "Iris debug"
        }
        release {
            manifestPlaceholders["appLabel"] = "Iris"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }
    sourceSets["main"].assets.srcDir("../assets")
    androidResources { ignoreAssetsPattern = "params" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    // The design system rules stay off until the screens move onto :designsystem (PR 3 of the stack); they flag the material3 screens as they are.
    lint { disable += listOf("RawMaterialComponent", "HardcodedColor", "HardcodedDimension", "RawTextStyle") }
}

dependencies {
    implementation(project(":designsystem"))
    lintChecks(project(":lint-rules"))
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.camera:camera-camera2:1.4.1")
    implementation("androidx.camera:camera-lifecycle:1.4.1")
}
