plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "io.github.lakelight"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.lakelight"
        minSdk = 33
        targetSdk = 36
        versionCode = 4
        versionName = "1.2.1"
        // Lets a second copy with its own empty data be installed for testing: -PtestCopy
        if (project.hasProperty("testCopy")) applicationIdSuffix = ".testcopy"
        manifestPlaceholders["appLabel"] = if (project.hasProperty("testCopy")) "Lakelight Test" else "@string/app_name"
    }

    // The signing key and its password are passed in by scripts/build-release.ps1 and are never
    // stored in the project. Without them the release build is left unsigned.
    val keystore = System.getenv("LAKELIGHT_KEYSTORE")
    if (keystore != null) {
        signingConfigs {
            create("release") {
                storeFile = file(keystore)
                storePassword = System.getenv("LAKELIGHT_KEY_PASSWORD")
                keyAlias = System.getenv("LAKELIGHT_KEY_ALIAS")
                keyPassword = System.getenv("LAKELIGHT_KEY_PASSWORD")
            }
        }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("release")
    }

    // The release lint step needs extra downloads; run ./gradlew lint to check separately.
    lint { checkReleaseBuilds = false }

    buildFeatures { compose = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

ksp {
    // Keeps the database layout on record so later versions can upgrade it safely.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    ksp("androidx.room:room-compiler:2.7.2")
    testImplementation("junit:junit:4.13.2")
    // Android ships org.json; unit tests on a computer need their own copy.
    testImplementation("org.json:json:20240303")
}
