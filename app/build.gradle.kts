import java.util.Base64

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Every build is signed with the same key, so a new APK installs over the old one.
// The key is stored as text (app/signing/zenith.jks.b64) and turned back into a file here.
val zenithKeystore = layout.buildDirectory.get().asFile.resolve("zenith.jks")
zenithKeystore.parentFile.mkdirs()
zenithKeystore.writeBytes(
    Base64.getDecoder().decode(file("signing/zenith.jks.b64").readText().trim())
)

android {
    namespace = "com.zenith.focus"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.zenith.focus"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    signingConfigs {
        create("zenith") {
            storeFile = zenithKeystore
            storePassword = "zenith123"
            keyAlias = "zenith"
            keyPassword = "zenith123"
        }
    }

    buildTypes {
        getByName("debug") { signingConfig = signingConfigs.getByName("zenith") }
        release { isMinifyEnabled = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.webkit:webkit:1.11.0")
}
