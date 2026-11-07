import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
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

// Theme Pack ships as its own applicationId on purpose: the Home Screen Widget
// in :app is frozen at v2-widget-functional-stable, and a separate package means
// the two can be installed, upgraded and rolled back independently. Sharing the
// :app package would mean every Theme Pack release re-signs the widget.
android {
    namespace = "com.htcsense.blackgold.theme"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.htcsense.blackgold.theme"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.0.0"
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
    }
}

// Same delivery convention as :app - the finished debug APK lands in <root>/apk.
val themeExportDir = rootProject.layout.projectDirectory.dir("apk")

val exportThemeDebugApk by tasks.registering(Copy::class) {
    group = "distribution"
    description = "Copies the built Theme Pack debug APK to <project root>/apk"
    from(layout.buildDirectory.dir("outputs/apk/debug")) {
        include("*.apk")
    }
    into(themeExportDir)
}

tasks.matching { it.name == "assembleDebug" }.configureEach {
    finalizedBy(exportThemeDebugApk)
}

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")

    val composeBom = platform("androidx.compose:compose-bom:2025.09.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
