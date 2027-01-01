plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// GitHub Actions run number in CI, 1 for local builds. Android only installs an
// update over an existing app if versionCode is not lower.
val buildNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "com.pidg3.sleeptracker"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.pidg3.sleeptracker"
        minSdk = 28
        targetSdk = 37
        versionCode = buildNumber
        versionName = "0.1.0 (build $buildNumber)"
    }

    // One fixed key for local and CI builds, so new builds install over old ones.
    // Debug-only, with the standard Android debug passwords; not meant to be secret.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.06.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.health.connect:connect-client:1.1.0")
    implementation("androidx.work:work-runtime-ktx:2.12.0")

    testImplementation("junit:junit:4.13.2")
}
