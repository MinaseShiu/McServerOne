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

    defaultConfig {
        applicationId = "com.mcserverone.app"
        minSdk = 26
        targetSdk = 28
        // CI provides GITHUB_RUN_NUMBER, so every build gets a higher versionCode and a visible build number.
        val ciRunNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()
        versionCode = ciRunNumber ?: 6
        val releaseTag = System.getenv("GITHUB_REF_NAME")?.takeIf {
            System.getenv("GITHUB_REF")?.startsWith("refs/tags/") == true
        }
        // Non-release builds are numbered after the latest published release, e.g. latest v2.0.1 -> v2.0.1.<run number>.
        val baseVersion = System.getenv("MCSERVERONE_BASE_VERSION")?.trim()?.takeIf { it.isNotEmpty() } ?: "0.5.0"
        versionName = releaseTag ?: if (ciRunNumber != null) "$baseVersion.$ciRunNumber" else "$baseVersion-local"

        // Injected by CI from the CURSEFORGE_API_KEY secret; empty (CurseForge disabled) for local builds.
        val curseForgeKey = (System.getenv("CURSEFORGE_API_KEY") ?: "").replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "CURSEFORGE_API_KEY", "\"$curseForgeKey\"")

        ndk {
            abiFilters += setOf("arm64-v8a")
        }
    }

    lint {
        // This app is distributed as a personal sideloaded APK, not through Google Play.
        // Keep targetSdk 28 for the private-directory Java executable compatibility test.
        disable += "ExpiredTargetSdkVersion"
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
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
}
