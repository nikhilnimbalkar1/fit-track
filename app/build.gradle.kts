import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "app.fittrack"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.fittrack"
        minSdk = 26
        targetSdk = 35
        versionCode = 20
        versionName = "2.7"
    }

    // The release key and its password are kept out of git. To sign updates that install over the existing app,
    // put fittrack.jks in app/ and set fittrack.keyPassword in ~/.gradle/gradle.properties (or FITTRACK_KEY_PASSWORD).
    val releaseKey = file("fittrack.jks")
    val keyPass = (findProperty("fittrack.keyPassword") as String?) ?: System.getenv("FITTRACK_KEY_PASSWORD")
    val signed = releaseKey.exists() && keyPass != null
    signingConfigs {
        if (signed) {
            create("release") {
                storeFile = releaseKey
                storePassword = keyPass
                keyAlias = "fittrack"
                keyPassword = keyPass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (signed) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        // The colour maths in Material Components is marked library-internal; it's stable and used as is.
        disable += "RestrictedApi"
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxHeapSize = "3g"
                // The whole reason for a failure in the build log, not just its line number.
                it.testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
                // Robolectric's Android jar can be pre-downloaded into a folder for offline builds: -Probolectric.jars=/path
                val jars = (project.findProperty("robolectric.jars") as String?)?.let(::file)
                if (jars != null && jars.isDirectory) {
                    it.systemProperty("robolectric.dependency.dir", jars.absolutePath)
                    it.systemProperty("robolectric.offline", "true")
                }
            }
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    // Already part of Glance; used directly for the step counter's readings in the background.
    implementation("androidx.work:work-runtime-ktx:2.7.1")
    val bom = platform("androidx.compose:compose-bom:2025.06.00")
    implementation(bom)
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.glance:glance-appwidget:1.1.1")
    implementation("androidx.glance:glance-material3:1.1.1")
    // Material You colour maths, for the app's own themes
    implementation("com.google.android.material:material:1.12.0")
    // Barcode scanner from Google Play services: no camera permission needed
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    // For ModuleInstall: fetches the scanner on first use, since a sideloaded app may not get it at install time
    implementation("com.google.android.gms:play-services-base:18.5.0")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    testImplementation(bom)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
