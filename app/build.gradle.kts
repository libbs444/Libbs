plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "br.com.poco.meusarquivos"
    compileSdk = 35
    defaultConfig {
        applicationId = "br.com.poco.meusarquivos"
        minSdk = 26
        targetSdk = 34
        versionCode = 4
        versionName = "0.3.1"
    }
}
dependencies {
    implementation("androidx.documentfile:documentfile:1.0.1")
}
