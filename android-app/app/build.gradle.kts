import java.util.Base64

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "org.simplestudy.app"
    // Required by the current AndroidX Activity libraries.
    compileSdk = 35

    defaultConfig {
        applicationId = "org.simplestudy.app.preview2"
        minSdk = 23
        // Conservative runtime target for the Android 13 compatibility test.
        targetSdk = 32
        versionCode = 4
        versionName = "0.1.3-preview"
    }

    // Use the persistent private signing key in CI so future Preview APKs
    // can update the installed app. The key is decoded only into build/,
    // which is not committed to the repository.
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
        throw GradleException("Preview signing is only partially configured. Check the four GitHub Actions secrets.")
    }

    val previewSigningConfig = if (hasAllSigningValues) {
        val keystoreFile = layout.buildDirectory.file("signing/simple-study-preview.p12").get().asFile
        keystoreFile.parentFile.mkdirs()
        keystoreFile.writeBytes(
            Base64.getMimeDecoder().decode(signingKeyBase64)
        )

        signingConfigs.create("preview") {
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
            // Local builds without CI secrets keep Android's normal debug key.
            if (previewSigningConfig != null) {
                signingConfig = previewSigningConfig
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
}
