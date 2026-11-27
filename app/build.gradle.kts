import java.util.Properties

plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.roborazzi)
}

/**
 * Release signing is loaded from a local properties file or env, never committed.
 * Search order:
 *   1. AGENTONE_SIGNING_PROPERTIES (path to a properties file)
 *   2. ~/.gradle/agentone-signing.properties
 * Keys: storeFile, storePassword, keyAlias, keyPassword.
 * Absent → release builds are left unsigned (CI / other machines).
 */
val signingProps: Properties? = listOfNotNull(
    System.getenv("AGENTONE_SIGNING_PROPERTIES")?.let { file(it) },
    file("${System.getProperty("user.home")}/.gradle/agentone-signing.properties"),
).firstOrNull { it.isFile }?.let { f ->
    Properties().apply { f.inputStream().use { load(it) } }
}?.takeIf { p ->
    listOf("storeFile", "storePassword", "keyAlias", "keyPassword").all { !p.getProperty(it).isNullOrBlank() } &&
        file(p.getProperty("storeFile")).isFile
}

android {
    namespace = "com.midroid.agentone"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.midroid.agentone"
        minSdk = 24
        targetSdk = 37
        versionCode = 4
        versionName = "0.2.2"
        vectorDrawables.useSupportLibrary = true
    }

    signingConfigs {
        if (signingProps != null) create("release") {
            storeFile = file(signingProps.getProperty("storeFile"))
            storePassword = signingProps.getProperty("storePassword")
            keyAlias = signingProps.getProperty("keyAlias")
            keyPassword = signingProps.getProperty("keyPassword")
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
            if (signingProps == null) logger.warn("AgentOne: no valid signing properties found — release APK will be UNSIGNED")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    androidResources { localeFilters += listOf("ar", "en") }
    testOptions { unitTests.isIncludeAndroidResources = true }
}

kotlin { jvmToolchain(17) }

roborazzi { outputDir.set(file("../docs/screenshots")) }

dependencies {
    implementation(libs.core)
    implementation(libs.lifecycle.runtime)
    implementation(libs.lifecycle.vm)
    implementation(libs.activity)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.tooling.preview)
    implementation(libs.material3)
    implementation(libs.icons)
    implementation(libs.datastore)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    debugImplementation(libs.compose.tooling)
    debugImplementation(libs.compose.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.org.json)
    testImplementation(libs.robolectric)
    testImplementation(libs.room.testing)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.test)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.rule)
}
