import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val releaseSigningProperties = Properties().apply {
    val file = rootProject.file("release-signing.properties")
    if (file.isFile) {
        file.inputStream().use(::load)
    }
}

fun releaseSigningValue(name: String): String? =
    providers.gradleProperty(name).orNull
        ?: providers.environmentVariable(name).orNull
        ?: releaseSigningProperties.getProperty(name)?.takeIf { it.isNotBlank() }

android {
    namespace = "com.htcsense.blackgold"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.htcsense.blackgold"
        minSdk = 26
        targetSdk = 36
        versionCode = 14
        versionName = "1.2.10"

        // Open-Meteo needs no API key.
        buildConfigField("String", "OPEN_METEO_BASE_URL", "\"https://api.open-meteo.com/\"")
        buildConfigField("String", "OPEN_METEO_GEO_BASE_URL", "\"https://geocoding-api.open-meteo.com/\"")
    }

    signingConfigs {
        create("release") {
            val storeFilePath = releaseSigningValue("RELEASE_STORE_FILE")
            val storePasswordValue = releaseSigningValue("RELEASE_STORE_PASSWORD")
            val keyAliasValue = releaseSigningValue("RELEASE_KEY_ALIAS")
            val keyPasswordValue = releaseSigningValue("RELEASE_KEY_PASSWORD")

            if (storeFilePath != null &&
                storePasswordValue != null &&
                keyAliasValue != null &&
                keyPasswordValue != null
            ) {
                storeFile = rootProject.file(storeFilePath)
                storePassword = storePasswordValue
                keyAlias = keyAliasValue
                keyPassword = keyPasswordValue
            }
        }
    }

    buildTypes {
        release {
            val releaseConfig = signingConfigs.getByName("release")
            if (releaseConfig.storeFile?.isFile == true) {
                signingConfig = releaseConfig
            }
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        debug {
            isMinifyEnabled = false
        }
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

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

// Deliverable location: the finished debug APK is always copied to <root>/apk,
// so there is one obvious place to grab it instead of digging through build/.
val apkExportDir = rootProject.layout.projectDirectory.dir("apk")

val exportDebugApk by tasks.registering(Copy::class) {
    group = "distribution"
    description = "Copies the built debug APK to <project root>/apk"
    from(layout.buildDirectory.dir("outputs/apk/debug")) {
        include("*.apk")
    }
    into(apkExportDir)
}

tasks.matching { it.name == "assembleDebug" }.configureEach {
    finalizedBy(exportDebugApk)
}

dependencies {
    implementation(project(":theme"))

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.1")

    val composeBom = platform("androidx.compose:compose-bom:2025.09.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation("androidx.work:work-runtime-ktx:2.10.2")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.0")

    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-kotlinx-serialization:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}
