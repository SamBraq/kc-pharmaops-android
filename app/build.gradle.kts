plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.keywordconsultant.pharmaops"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.keywordconsultant.pharmaops"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        val url = providers.gradleProperty("appUrl").getOrElse("https://example.github.io/pharmatrack/")
        buildConfigField("String", "APP_URL", "\"$url\"")
    }

    buildFeatures { buildConfig = true }

    // "direct" reads M-Pesa messages automatically and is installed straight onto shop phones.
    // "play" has no SMS access at all, so it can be listed on Google Play without a permission exception.
    flavorDimensions += "dist"
    productFlavors {
        create("direct") { dimension = "dist" }
        create("play") { dimension = "dist" }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildTypes {
        release { isMinifyEnabled = false }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.work:work-runtime:2.9.1")
    testImplementation("junit:junit:4.13.2")
}
