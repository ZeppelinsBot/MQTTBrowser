plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.mbusino.mqttexplorer"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.mbusino.mqttbrowser"
        minSdk = 26
        targetSdk = 36
        // Play Store: strictly increasing per upload (28 = v1.26, history + background service)
        versionCode = 29
        versionName = "1.27"
    }

    // F-Droid: strip dependency metadata so their from-source rebuild can be
    // compared 1:1 with our release artifacts (reproducible-build check).
    // Optional for Play — the bundle simply carries no library inventory.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    signingConfigs {
        // Release signing reads credentials from ~/.gradle/gradle.properties
        // (mqttbrowserKeystoreFile / mqttbrowserStorePassword /
        //  mqttbrowserKeyPassword / mqttbrowserAlias).
        // Machines WITHOUT those properties skip this config entirely:
        // the release build then simply stays unsigned instead of failing.
        if (project.hasProperty("mqttbrowserKeystoreFile")) {
            create("release") {
                storeFile = file(project.property("mqttbrowserKeystoreFile") as String)
                storePassword = project.property("mqttbrowserStorePassword") as String
                keyAlias = project.property("mqttbrowserAlias") as String
                keyPassword = project.property("mqttbrowserKeyPassword") as String
            }
        }
    }

    buildTypes {
        release {
            // R8 ON, requested by the F-Droid reviewer (linsui, MR !54190) and required
            // for a reasonable APK size. Keep rules (Paho, Gson, data model) in
            // proguard-rules.pro — verified by an on-device MQTT round-trip test.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Sign with the release key when the mqttbrowser* gradle properties are
            // present; otherwise skip signing (unsigned-ish release, no hard failure).
            if (project.hasProperty("mqttbrowserKeystoreFile")) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.8"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation(platform("androidx.compose:compose-bom:2024.02.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("org.eclipse.paho:org.eclipse.paho.client.mqttv3:1.2.5")
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
