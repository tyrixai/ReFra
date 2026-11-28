import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.test")
    id("androidx.baselineprofile")
}

android {
    buildTypes {
        create("staging") {
        }
        create("benchmarkStaging") {
        }
        create("nonMinifiedStaging") {
        }
        create("gplay") {
        }
        /* PELLICULE 2026-11-28 : les dépendances externes (ex. jxl-coder-coil) ne publient que
           debug/release : sans repli, aucun build de mesure ne peut être résolu */
        configureEach {
            matchingFallbacks += listOf("release")
            /* PELLICULE 2026-11-28 : l'APK de test doit être signé pour s'installer (clé debug) */
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    flavorDimensions += listOf("abi")
    productFlavors {
        create("arm64-v8a") {
            dimension = "abi"
            ndk.abiFilters.add("arm64-v8a")
        }
        create("armeabi-v7a") {
            dimension = "abi"
            ndk.abiFilters.add("armeabi-v7a")
        }
        create("x86_64") {
            dimension = "abi"
            ndk.abiFilters.add("x86_64")
        }
        create("x86") {
            dimension = "abi"
            ndk.abiFilters.add("x86")
        }
    }
    namespace = "com.dot.baselineprofile"
    compileSdk = 37

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        minSdk = 30
        targetSdk = 37

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        /* PELLICULE 2026-11-28 : l'appli a une dimension « ml » (WithML / NoML) absente de ce module :
           on mesure la variante NoML (celle des scripts BAT) */
        missingDimensionStrategy("ml", "NoML")
    }

    targetProjectPath = ":app"

    testOptions.managedDevices.localDevices {
        create("pixel9proxl") {
            device = "Pixel 9 Pro XL"
            apiLevel = 36
            systemImageSource = "google_apis_playstore"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.add("-Xcontext-parameters")
    }
}

// This is the configuration block for the Baseline Profile plugin.
// You can specify to run the generators on a managed devices or connected devices.
baselineProfile {
    //managedDevices += "pixel6Api31"
    useConnectedDevices = true
    
}

dependencies {
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.espresso.core)
    implementation(libs.androidx.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
}