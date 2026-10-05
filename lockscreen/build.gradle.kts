plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// A throwaway evaluation module. It exists to answer one question - how does
// HyperOS 3 render our Black & Gold flip clock inside an ongoing notification
// on the lock screen - and is expected to be deleted once that is answered.
// Separate applicationId on purpose: installing or removing it must never
// re-sign or disturb the frozen :app widget or the :theme Theme Pack.
android {
    namespace = "com.htcsense.blackgold.lockscreen"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.htcsense.blackgold.lockscreen"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1-proto"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
}
