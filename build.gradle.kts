buildscript {
    dependencies {
        // The Android plugin compiles Kotlin itself; this picks the Kotlin version it uses.
        // Keep in step with the compose plugin below.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21")
    }
}
plugins {
    id("com.android.application") version "9.4.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
}
