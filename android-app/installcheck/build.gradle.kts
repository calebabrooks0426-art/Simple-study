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
}
