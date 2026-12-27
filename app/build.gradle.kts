plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

android {
    namespace = "com.moviznow.admin"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    val fastTest = providers.gradleProperty("fastTest")
        .map { it.equals("true", ignoreCase = true) }
        .getOrElse(false)

    defaultConfig {
        applicationId = if (fastTest) "com.moviznow.admintest" else "com.moviznow.admin"
        minSdk = 24
        targetSdk = 35
        versionCode = 4
        versionName = "5.4.6-admin"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        if (fastTest) {
            resourceConfigurations += listOf("en")
        }

        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"app-moviznow\"")
        buildConfigField("String", "FIRESTORE_DATABASE_ID", "\"moviznow-app\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\"AIzaSyAZt887DeAPutbFoCYvjn2rYpsErcpjRA8\"")
        buildConfigField("String", "FIREBASE_APP_ID", "\"1:460140141169:android:8e58142faec4149c7799d0\"")
        buildConfigField("String", "FIREBASE_STORAGE_BUCKET", "\"app-moviznow.firebasestorage.app\"")
        buildConfigField("String", "FIREBASE_SENDER_ID", "\"460140141169\"")
        buildConfigField("String", "GOOGLE_OAUTH_CLIENT_ID", "\"460140141169-nlm0no0uhcaaaot9037sp4g31r36i808.apps.googleusercontent.com\"")
    }

    signingConfigs {
        create("debugConfig") {
            storeFile = file("${rootDir}/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        create("releaseConfig") {
            val localKeystore = file("${rootDir}/debug.keystore")
            val fallbackKeystore = file("${System.getProperty("user.home")}/.android/debug.keystore")
            storeFile = if (localKeystore.exists()) localKeystore else fallbackKeystore
            storePassword = System.getenv("KEYSTORE_PASSWORD") ?: "android"
            keyAlias = System.getenv("KEY_ALIAS") ?: "androiddebugkey"
            keyPassword = System.getenv("KEY_PASSWORD") ?: "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = !fastTest
            isShrinkResources = !fastTest
            isCrunchPngs = !fastTest
            ndk {
                abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            }
            signingConfig = signingConfigs.getByName("releaseConfig")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            buildConfigField(
                "String",
                "API_BASE_URL",
                if (fastTest) "\"https://test.moviznow.com\"" else "\"https://moviznow.com\""
            )
            manifestPlaceholders["moviznowHost"] = if (fastTest) "test.moviznow.com" else "moviznow.com"
        }
        debug {
            signingConfig = signingConfigs.getByName("debugConfig")
            buildConfigField("String", "API_BASE_URL", "\"https://test.moviznow.com\"")
            manifestPlaceholders["moviznowHost"] = "test.moviznow.com"
            if (!fastTest) {
                versionNameSuffix = "-debug"
            } else {
                ndk {
                    abiFilters += listOf("arm64-v8a", "armeabi-v7a")
                }
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth.ktx)
    implementation(libs.firebase.firestore.ktx)
    implementation(libs.firebase.messaging.ktx)
    implementation(libs.kotlinx.coroutines.play.services)

    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.google.id)
    implementation(libs.play.services.auth)

    implementation(libs.coil.compose)
    implementation(libs.okhttp)

    debugImplementation(libs.androidx.ui.tooling)
}
