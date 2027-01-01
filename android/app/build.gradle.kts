plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.teelee.gridlaunch"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.teelee.gridlaunch"
        // Supports Android 10 (API 29) through Android 15 (API 35)
        minSdk = 29
        targetSdk = 35
        versionCode = System.getenv("GRIDLAUNCH_VERSION_CODE")?.toIntOrNull() ?: 6
        versionName = "2.4.0"
        val apkSha256 = (System.getenv("GRIDLAUNCH_APK_SHA256") ?: "").replace("\"", "")
        val websiteUrl = (System.getenv("GRIDLAUNCH_WEBSITE_URL") ?: "https://teeleeinteractives.com/gridlaunch").replace("\"", "")
        buildConfigField("String", "APK_SHA256", "\"$apkSha256\"")
        buildConfigField("String", "OFFICIAL_WEBSITE_URL", "\"$websiteUrl\"")
    }

    signingConfigs {
        create("release") {
            val storePath = System.getenv("GRIDLAUNCH_KEYSTORE_PATH")
            if (!storePath.isNullOrBlank()) {
                storeFile = file(storePath)
                storePassword = System.getenv("GRIDLAUNCH_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("GRIDLAUNCH_KEY_ALIAS")
                keyPassword = System.getenv("GRIDLAUNCH_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ""
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val storePath = System.getenv("GRIDLAUNCH_KEYSTORE_PATH")
            signingConfig = if (!storePath.isNullOrBlank()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    androidResources {
        noCompress += listOf("webp", "ttf", "otf", "json")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.03")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.fragment:fragment-ktx:1.8.4")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-savedstate:2.8.6")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
