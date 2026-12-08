plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val persistentStorePath = System.getenv("MC_SERVERONE_KEYSTORE_PATH")
val persistentStorePassword = System.getenv("MC_SERVERONE_KEYSTORE_PASSWORD")
val persistentKeyAlias = System.getenv("MC_SERVERONE_KEY_ALIAS")
val persistentKeyPassword = System.getenv("MC_SERVERONE_KEY_PASSWORD")
val hasPersistentSigning = !persistentStorePath.isNullOrBlank() &&
    !persistentStorePassword.isNullOrBlank() &&
    !persistentKeyAlias.isNullOrBlank() &&
    !persistentKeyPassword.isNullOrBlank()

android {
    namespace = "com.mcserverone.app"
    compileSdk = 36
    ndkVersion = "28.2.13676358"

    defaultConfig {
        applicationId = "com.mcserverone.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.1.1"

        ndk {
            abiFilters += setOf("arm64-v8a")
        }
    }

    signingConfigs {
        if (hasPersistentSigning) {
            create("persistent") {
                storeFile = file(persistentStorePath!!)
                storePassword = persistentStorePassword
                keyAlias = persistentKeyAlias
                keyPassword = persistentKeyPassword
                storeType = "pkcs12"
            }
        }
    }

    buildTypes {
        debug {
            if (hasPersistentSigning) {
                signingConfig = signingConfigs.getByName("persistent")
            }
        }
        release {
            if (hasPersistentSigning) {
                signingConfig = signingConfigs.getByName("persistent")
            }
            // Unsigned until a signing config is provided; shrinks code and resources.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    sourceSets.getByName("main").jniLibs.srcDir(layout.buildDirectory.dir("generated/jvmLauncherJniLibs"))

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

dependencies {
    // Keep Compose libraries compatible with AGP 8.13 and compileSdk 36.
    implementation(platform("androidx.compose:compose-bom:2025.12.00"))
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.12.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")
    implementation("androidx.documentfile:documentfile:1.1.0")
    implementation("org.apache.commons:commons-compress:1.27.1")
    implementation("org.tukaani:xz:1.10")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
}
