import java.util.Properties
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.gms.google.services)
}
// Add this at the top of app/build.gradle.kts (above plugins or android block):
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}
// app/build.gradle.kts (under defaultConfig)
val rawNewsApiKey: String = localProperties.getProperty("NEWS_API_KEY")
    ?: System.getenv("NEWS_API_KEY")
    ?: ""
val newsApiKey: String = rawNewsApiKey.trim().removeSurrounding("\"")
//val newsApiKey: String = localProperties.getProperty("NEWSCATCHER_API_KEY") ?: ""

val mapsApiKey: String = localProperties.getProperty("MAPS_API_KEY") ?: ""

fun readReleaseVersionName(file: File): String? {
    if (!file.exists()) return null
    return file.useLines { lines ->
        lines.firstOrNull { it.trim().startsWith("Version:", ignoreCase = true) }
            ?.substringAfter(":")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
    }
}
android {
    namespace = "com.example.vetcare"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.example.vetcare"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Generates BuildConfig.MAPS_API_KEY
        buildConfigField("String", "MAPS_API_KEY", "\"$mapsApiKey\"")
        buildConfigField("String", "NEWS_API_KEY", "\"$newsApiKey\"")

        val buildNum = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionCode = buildNum
        versionName = readReleaseVersionName(rootProject.file("release-notes.txt")) ?: "1.0.$buildNum"

//        // Reads "Version: X.Y.Z" from release-notes.txt if present
//        val notesFile = rootProject.file("release-notes.txt")
//        val parsedVersionName = if (notesFile.exists()) {
//            notesFile.readLines()
//                .firstOrNull { it.trim().startsWith("Version:", ignoreCase = true) }
//                ?.substringAfter(":")?.trim()
//                ?.takeIf { it.isNotBlank() }
//        } else null
//
//        val buildNum = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
//        versionCode = buildNum
//        versionName = parsedVersionName ?: "1.0.$buildNum"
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
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.firebase.firestore)
    implementation(libs.androidx.compose.runtime)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    implementation("androidx.compose.material:material-icons-extended:1.7.0")
    implementation("androidx.navigation:navigation-compose:2.8.5")
//    implementation("org.maplibre.compose:maplibre-compose:0.20.0")
    implementation("org.maplibre.compose:maplibre-compose:0.12.1")

    implementation("io.coil-kt:coil-compose:2.7.0")

    implementation("com.google.android.gms:play-services-location:21.3.0")

    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
//  browser
    implementation("androidx.browser:browser:1.10.0")
}