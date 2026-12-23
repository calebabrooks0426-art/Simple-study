import java.util.Base64

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "org.simplestudy.app"
    compileSdk = 35

    defaultConfig {
        // Fresh permanent identity so this installs alongside the older Preview app.
        applicationId = "org.simplestudy.app.mobile"
        minSdk = 23
        targetSdk = 32
        versionCode = 1
        versionName = "0.2.0-preview"
    }

    // Reuse the existing private signing key so future builds can be
    // reinstalled as updates to this new app. The key stays in build/.
    val signingKeyBase64 = System.getenv("SIMPLE_STUDY_SIGNING_KEY_BASE64")
    val signingStorePassword = System.getenv("SIMPLE_STUDY_SIGNING_STORE_PASSWORD")
    val signingKeyAlias = System.getenv("SIMPLE_STUDY_SIGNING_KEY_ALIAS")
    val signingKeyPassword = System.getenv("SIMPLE_STUDY_SIGNING_KEY_PASSWORD")

    val signingValues = listOf(
        signingKeyBase64,
        signingStorePassword,
        signingKeyAlias,
        signingKeyPassword
    )
    val hasAnySigningValue = signingValues.any { !it.isNullOrBlank() }
    val hasAllSigningValues = signingValues.all { !it.isNullOrBlank() }

    if (hasAnySigningValue && !hasAllSigningValues) {
        throw GradleException("Signing is only partially configured. Check the four GitHub Actions secrets.")
    }

    val persistentSigningConfig = if (hasAllSigningValues) {
        val keystoreFile = layout.buildDirectory.file("signing/simple-study-next.p12").get().asFile
        keystoreFile.parentFile.mkdirs()
        keystoreFile.writeBytes(Base64.getMimeDecoder().decode(signingKeyBase64))

        signingConfigs.create("persistent") {
            storeFile = keystoreFile
            storePassword = signingStorePassword
            keyAlias = signingKeyAlias
            keyPassword = signingKeyPassword
            storeType = "PKCS12"
        }
    } else {
        null
    }

    buildTypes {
        getByName("debug") {
            if (persistentSigningConfig != null) {
                signingConfig = persistentSigningConfig
            }
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Local PDF text extraction; runs on-device and requires no paid service.
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
}
