plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.kino"
    compileSdk = 36
    defaultConfig {
        applicationId = "app.kino"
        minSdk = 28
        targetSdk = 34
        versionCode = 12
        versionName = "1.7.1"
        // The commit this was built from; "-dirty" means with uncommitted changes.
        val hash = providers.exec { commandLine("git", "describe", "--always", "--dirty", "--exclude=*") }.standardOutput.asText.get().trim()
        buildConfigField("String", "GIT_HASH", "\"$hash\"")
        ndk { abiFilters += listOf("armeabi-v7a", "arm64-v8a") }
    }
    // CI signs with the release key. Without it, local builds use the debug key.
    val keystore = System.getenv("KINO_KEYSTORE")
    if (keystore != null) signingConfigs.create("release") {
        storeFile = file(keystore)
        storePassword = System.getenv("KINO_KEYSTORE_PASSWORD")
        keyAlias = "kino"
        keyPassword = System.getenv("KINO_KEYSTORE_PASSWORD")
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName(if (keystore != null) "release" else "debug")
        }
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    val media3 = "1.9.0"
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-exoplayer-hls:$media3")
    implementation("androidx.media3:media3-ui:$media3")
    implementation("org.jellyfin.media3:media3-ffmpeg-decoder:$media3+1") // AC3/DTS audio in software (GPL-3)
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    val lt = "2.1.0-39"
    implementation("org.libtorrent4j:libtorrent4j:$lt")
    implementation("org.libtorrent4j:libtorrent4j-android-arm:$lt")
    implementation("org.libtorrent4j:libtorrent4j-android-arm64:$lt")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
