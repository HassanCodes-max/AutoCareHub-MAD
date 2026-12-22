plugins {
    alias(libs.plugins.android.application)
    // Reads app/google-services.json (downloaded from Firebase Console) at build time.
    alias(libs.plugins.google.services)
}

android {
    namespace = "com.autosync.autocarehub"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        // Must match the Android app registered in Firebase Console exactly.
        applicationId = "com.autosync.autocarehub"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Real Firebase by default. See the debug build type for the emulator switch.
        buildConfigField("boolean", "USE_FIREBASE_EMULATOR", "false")
    }

    buildTypes {
        debug {
            // Developer option ONLY: build with  ./gradlew installDebug -PuseFirebaseEmulator=true
            // to point the debug app at the local Firebase Emulator Suite (10.0.2.2) instead of
            // the real project. Release builds always use the real Firebase project.
            val useEmulator = providers.gradleProperty("useFirebaseEmulator").orNull == "true"
            buildConfigField("boolean", "USE_FIREBASE_EMULATOR", useEmulator.toString())
        }
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

dependencies {
    // AndroidX + Material Components (XML Views)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.swiperefreshlayout)
    implementation(libs.androidx.core.splashscreen)

    // ViewModel + LiveData + lifecycleScope
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.livedata.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // Coroutines (+ Task.await() for Firebase)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

    // WorkManager: local reminder-check fallback
    implementation(libs.androidx.work.runtime.ktx)

    // Firebase (versions controlled by the BoM)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.storage)
    implementation(libs.firebase.messaging)

    // Image loading for Firebase Storage URLs
    implementation(libs.coil)
    implementation(libs.libphonenumber)
    implementation(libs.androidx.exifinterface)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
