import java.util.Properties

// Kotlin support is built into the Android plugin; only the Compose compiler is added here.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.personal.tracker"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        applicationId = "com.personal.tracker"
        minSdk = 33 // Android 13
        targetSdk = 37
        versionCode = 4 // raise it with every update: the phone's search keeps the old name and icon until it changes
        versionName = "0.4"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // Two apps from the same code. "debug" is for developing: it starts with the invented data in src/debug, which the tests count on.
    // "friends" is the one on the Releases page, with what is in src/friends: empty, small and quick. It is signed with a key that is not
    // in this repository; without one, scripts/friends.sh says so and Gradle builds it unsigned.
    val key = Properties().apply { rootProject.file("signing/signing.properties").takeIf { it.exists() }?.inputStream()?.use(::load) }
    signingConfigs {
        create("friends") {
            storeFile = rootProject.file("signing/buff-friends.jks")
            storePassword = key.getProperty("password")
            keyAlias = "buff"
            keyPassword = key.getProperty("password")
        }
    }
    buildTypes {
        create("friends") {
            initWith(getByName("release"))
            applicationIdSuffix = ".friends"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "friends-rules.pro")
            signingConfig = signingConfigs.getByName("friends").takeIf { it.storeFile!!.exists() }
            matchingFallbacks += "release"
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

androidComponents.beforeVariants(androidComponents.selector().withBuildType("release")) { it.enable = false }

android.sourceSets.getByName("androidTest").assets.srcDir("$projectDir/schemas")

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    implementation("androidx.glance:glance-appwidget:1.2.0")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
}
