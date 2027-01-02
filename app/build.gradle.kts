import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.engapp.lexiflow"

    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.engapp.lexiflow"
        minSdk = 26
        targetSdk = 36
        versionCode = 60
        versionName = "1.51.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val keystoreProperties = Properties()
    val keystorePropertiesFile = rootProject.file("keystore.properties")
    if (keystorePropertiesFile.isFile) {
        keystorePropertiesFile.inputStream().use { keystoreProperties.load(it) }
    }

    fun signingValue(propKey: String, envKey: String): String? =
        keystoreProperties.getProperty(propKey)?.trim()?.takeIf { it.isNotEmpty() }
            ?: System.getenv(envKey)?.trim()?.takeIf { it.isNotEmpty() }

    val releaseStoreFilePath = signingValue("storeFile", "LEXIFLOW_KEYSTORE_PATH")
    val releaseStorePassword = signingValue("storePassword", "LEXIFLOW_KEYSTORE_PASSWORD")
    val releaseKeyAlias = signingValue("keyAlias", "LEXIFLOW_KEY_ALIAS")
    val releaseKeyPassword = signingValue("keyPassword", "LEXIFLOW_KEY_PASSWORD")
    val releaseStoreFile = releaseStoreFilePath?.let { path ->
        val candidate = File(path)
        if (candidate.isAbsolute) candidate else rootProject.file(path)
    }
    val hasAnySigningEnvVar = listOf(
        "LEXIFLOW_KEYSTORE_PATH",
        "LEXIFLOW_KEYSTORE_PASSWORD",
        "LEXIFLOW_KEY_ALIAS",
        "LEXIFLOW_KEY_PASSWORD"
    ).any { System.getenv(it)?.trim()?.isNotEmpty() == true }
    val hasPartialOrConfiguredSigning = keystorePropertiesFile.isFile || hasAnySigningEnvVar
    val hasReleaseSigning = releaseStoreFile != null &&
        releaseStoreFile.isFile &&
        releaseStorePassword != null &&
        releaseKeyAlias != null &&
        releaseKeyPassword != null
    val allowDebugReleaseSigning = providers.gradleProperty("allowDebugReleaseSigning")
        .orNull?.equals("true", ignoreCase = true) == true
    val isBundleReleaseRequested = gradle.startParameter.taskNames.any {
        val task = it.substringAfterLast(':')
        task.equals("bundleRelease", ignoreCase = true) ||
            task.equals("assembleRelease", ignoreCase = true)
    }

    if (hasPartialOrConfiguredSigning && !hasReleaseSigning) {
        val missing = buildList {
            if (releaseStoreFilePath == null) add("storeFile / LEXIFLOW_KEYSTORE_PATH")
            else if (releaseStoreFile == null || !releaseStoreFile.isFile) add("existing keystore file at '$releaseStoreFile'")
            if (releaseStorePassword == null) add("storePassword / LEXIFLOW_KEYSTORE_PASSWORD")
            if (releaseKeyAlias == null) add("keyAlias / LEXIFLOW_KEY_ALIAS")
            if (releaseKeyPassword == null) add("keyPassword / LEXIFLOW_KEY_PASSWORD")
        }.joinToString(", ")
        throw GradleException(
            "LexiFlow release signing configuration is incomplete or invalid (missing: $missing). " +
                "Fix keystore.properties / LEXIFLOW_* env vars or remove them."
        )
    }
    if (isBundleReleaseRequested && !hasReleaseSigning && !allowDebugReleaseSigning) {
        throw GradleException(
            "bundleRelease requires valid release signing (keystore.properties or LEXIFLOW_* env vars). " +
                "For local R8 smoke builds ONLY, pass -PallowDebugReleaseSigning=true."
        )
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                logger.warn(
                    "LexiFlow release signing not configured (keystore.properties or LEXIFLOW_* env vars missing). " +
                        "Falling back to debug signing for local R8 verification ONLY — unsigned for Play Store upload."
                )
                signingConfigs.getByName("debug")
            }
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// Prevent concurrent KSP debug/release writes to the same Room schema JSON on Windows
tasks.configureEach {
    if (name == "kspReleaseKotlin") {
        mustRunAfter("kspDebugKotlin")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    debugImplementation(libs.androidx.ui.tooling)

    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.play.billing.ktx)
    implementation(libs.okhttp)
    implementation(libs.gson)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
