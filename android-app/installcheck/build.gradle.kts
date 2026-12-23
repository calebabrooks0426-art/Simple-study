import java.util.Base64

plugins {
    id("com.android.application")
}

android {
    namespace = "org.simplestudy.installcheck"
    compileSdk = 35

    defaultConfig {
        applicationId = "org.simplestudy.installcheck"
        minSdk = 23
        targetSdk = 32
        versionCode = 1
        versionName = "1.0"
    }

    // Sign this separate test app with the same permanent key as Simple Study.
    // This keeps the installation test focused on the tablet, not a different signer.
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

    if (!hasAllSigningValues) {
        throw GradleException("Persistent signing is required for the installation-test APK.")
    }

    val persistentSigningConfig = signingConfigs.create("persistent") {
        val keystoreFile = layout.buildDirectory.file("signing/simple-study-next.p12").get().asFile
        keystoreFile.parentFile.mkdirs()
        keystoreFile.writeBytes(Base64.getMimeDecoder().decode(signingKeyBase64))
        storeFile = keystoreFile
        storePassword = signingStorePassword
        keyAlias = signingKeyAlias
        keyPassword = signingKeyPassword
        storeType = "PKCS12"
    }

    buildTypes {
        getByName("debug") {
            signingConfig = persistentSigningConfig
        }
    }
}
