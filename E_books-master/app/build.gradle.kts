import java.util.Properties
import java.io.FileInputStream

plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services")
    id("androidx.navigation.safeargs.kotlin")
}

val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(FileInputStream(localPropertiesFile))
}

android {
    namespace = "com.example.ebooks"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.example.ebooks"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "EMAILJS_SERVICE_ID", localProperties.getProperty("EMAILJS_SERVICE_ID", "\"\""))
        buildConfigField("String", "EMAILJS_TEMPLATE_ID", localProperties.getProperty("EMAILJS_TEMPLATE_ID", "\"\""))
        buildConfigField("String", "EMAILJS_USER_ID", localProperties.getProperty("EMAILJS_USER_ID", "\"\""))
        buildConfigField("String", "EMAILJS_ACCESS_TOKEN", localProperties.getProperty("EMAILJS_ACCESS_TOKEN", "\"\""))
        buildConfigField("String", "MY_BANK_NAME", localProperties.getProperty("MY_BANK_NAME", "\"\""))
        buildConfigField("String", "MY_ACCOUNT_NUMBER", localProperties.getProperty("MY_ACCOUNT_NUMBER", "\"\""))
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
        isCoreLibraryDesugaringEnabled = true
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation("com.google.android.material:material:1.14.0")
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.recyclerview)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    implementation("com.google.android.flexbox:flexbox:3.0.0")
    implementation("androidx.fragment:fragment-ktx:1.6.2")
    implementation(platform("com.google.firebase:firebase-bom:34.10.0"))
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.firebase:firebase-database")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.github.bumptech.glide:glide:5.0.5")
    implementation("com.google.android.gms:play-services-auth:21.0.0")
    implementation("com.google.firebase:firebase-auth")
    implementation("com.github.mhiew:android-pdf-viewer:3.2.0-beta.1")
    // Thư viện Credential Manager mới của Google
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
//
    implementation("com.google.code.gson:gson:2.10.1")
    // Thư viện đọc EPUB
    val readiumVersion = "3.2.0"
    implementation("org.readium.kotlin-toolkit:readium-shared:$readiumVersion")
    implementation("org.readium.kotlin-toolkit:readium-streamer:$readiumVersion") // Dùng để giải mã EPUB
    implementation("org.readium.kotlin-toolkit:readium-navigator:$readiumVersion") // Dùng để hiển thị lên màn hình
    implementation("org.readium.kotlin-toolkit:readium-navigator-media-tts:${readiumVersion}")

    val media3Version = "1.1.1"
    implementation("androidx.media3:media3-common:$media3Version")
    implementation("androidx.media3:media3-session:$media3Version")
    implementation("androidx.media3:media3-exoplayer:$media3Version")

    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")

    implementation("androidx.media:media:1.8.0")

    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.2.0")

    implementation("androidx.media3:media3-exoplayer:1.10.1") // Có thể thay bằng phiên bản mới nhất
    implementation("androidx.media3:media3-session:1.10.1")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")    // thư viện OkHttp

}