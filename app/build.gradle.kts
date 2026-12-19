import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Release signing material lives OUTSIDE the repository (never commit keys).
// Override the location with the GATELAB_SIGNING_PROPERTIES env var if needed.
val signingPropertiesFile = file(
    System.getenv("GATELAB_SIGNING_PROPERTIES")
        ?: "${System.getProperty("user.home")}/.android-keys/gatelab-signing.properties"
)
val signingProperties = Properties().apply {
    if (signingPropertiesFile.isFile) {
        signingPropertiesFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.gatelab.android"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.gatelab.android"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "1.0.3"
    }

    signingConfigs {
        if (signingPropertiesFile.isFile) {
            create("release") {
                storeFile = file(signingProperties.getProperty("storeFile"))
                storePassword = signingProperties.getProperty("storePassword")
                keyAlias = signingProperties.getProperty("keyAlias")
                keyPassword = signingProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // R8 strips unused code (e.g. the thousands of icons in material-icons-extended)
            // and resource shrinking drops unused resources.
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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

// Fail fast instead of silently producing an unsigned/debug-signed release APK.
val releaseTaskRequested = gradle.startParameter.taskNames.any {
    it.contains("Release", ignoreCase = true)
}
val releaseSigningReady = signingPropertiesFile.isFile &&
    signingProperties.getProperty("storeFile")?.let { file(it).isFile } == true
if (releaseTaskRequested && !releaseSigningReady) {
    throw GradleException(
        "Release signing is not configured. Expected signing properties at " +
            "'$signingPropertiesFile' (storeFile, storePassword, keyAlias, keyPassword). " +
            "Keep the keystore and properties outside the repository."
    )
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:circuit"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.kotlinx.coroutines.android)
    debugImplementation(libs.androidx.ui.tooling)
    testImplementation(libs.junit)
}
