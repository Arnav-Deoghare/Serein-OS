import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

// The base version. Raise it when you like; every build adds its own timestamp after it.
val baseVersion = "0.2.0"

// GitHub Actions passes its own values (see .github/workflows/release.yml).
val buildTime: Instant = Instant.now()
val appVersionName = providers.gradleProperty("zen.versionName").orNull
    ?: (baseVersion + "-local." + DateTimeFormatter.ofPattern("yyyyMMddHHmm")
        .withZone(ZoneId.of("Asia/Kolkata")).format(buildTime))

// Minutes since 2026-01-01 UTC. Android refuses to install a lower number over a higher one.
val appVersionCode = providers.gradleProperty("zen.versionCode").orNull?.toInt()
    ?: Duration.between(Instant.parse("2026-01-01T00:00:00Z"), buildTime).toMinutes().toInt()

// The release key: from GitHub's secrets in Actions, otherwise from the folder outside the project
// that create_signing_key.bat makes. Android only installs an update signed with the same key.
val signing = Properties().apply {
    val saved = file("${System.getProperty("user.home")}/.zen-keys/signing.properties")
    val fromGitHub = System.getenv("ZEN_KEYSTORE_FILE")
    if (!fromGitHub.isNullOrBlank()) {
        setProperty("storeFile", fromGitHub)
        setProperty("password", System.getenv("ZEN_STORE_PASSWORD").orEmpty())
    } else if (saved.exists()) {
        saved.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.zen.launcher"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.zen.launcher"
        minSdk = 26
        targetSdk = 34
        versionCode = appVersionCode
        versionName = appVersionName
        buildConfigField(
            "String", "UPDATE_REPO",
            "\"${providers.gradleProperty("zen.updateRepo").getOrElse("").trim()}\""
        )
    }

    signingConfigs {
        if (signing.getProperty("storeFile") != null) {
            create("zen") {
                storeFile = file(signing.getProperty("storeFile"))
                storePassword = signing.getProperty("password")
                keyAlias = "zen"
                keyPassword = signing.getProperty("password")
            }
        }
    }

    buildTypes {
        // Both types use the release key when there is one, so either installs over the other.
        debug { signingConfigs.findByName("zen")?.let { signingConfig = it } }
        release { signingConfig = signingConfigs.findByName("zen") }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.8" }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    testOptions { unitTests.isIncludeAndroidResources = true }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling)
    implementation(libs.activity.compose)
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("androidx.core:core-ktx:1.12.0")

    testImplementation(platform(libs.compose.bom))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.11.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
}
