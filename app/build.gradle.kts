plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Apply Google Services only after the publisher supplies the real Firebase config.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// Release credentials are supplied only through the local/CI environment.
// Never commit a keystore or passwords to the repository.
val releaseStoreFile = providers.environmentVariable("MOZAKRA_RELEASE_STORE_FILE").orNull
val releaseStorePassword = providers.environmentVariable("MOZAKRA_RELEASE_STORE_PASSWORD").orNull
val releaseKeyAlias = providers.environmentVariable("MOZAKRA_RELEASE_KEY_ALIAS").orNull
val releaseKeyPassword = providers.environmentVariable("MOZAKRA_RELEASE_KEY_PASSWORD").orNull
val hasReleaseSigning = listOf(
    releaseStoreFile, releaseStorePassword, releaseKeyAlias, releaseKeyPassword
).all { !it.isNullOrBlank() }

val debugStoreFile = providers.environmentVariable("MOZAKRA_DEBUG_STORE_FILE").orNull
val debugStorePassword = providers.environmentVariable("MOZAKRA_DEBUG_STORE_PASSWORD").orNull
val debugKeyAlias = providers.environmentVariable("MOZAKRA_DEBUG_KEY_ALIAS").orNull
val debugKeyPassword = providers.environmentVariable("MOZAKRA_DEBUG_KEY_PASSWORD").orNull
val hasStableDebugSigning = listOf(
    debugStoreFile, debugStorePassword, debugKeyAlias, debugKeyPassword
).all { !it.isNullOrBlank() }

android {
    namespace = "com.mozakra.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.mozakra.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "0.3.0"
        buildConfigField("String", "SUPABASE_URL", "\"https://cojecuxesjtpvowxglrd.supabase.co\"")
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"sb_publishable_VF_5Zeo2EUGQkqGKSgAyXw_6XBxp2Lu\"")
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    signingConfigs {
        if (hasStableDebugSigning) {
            create("ciDebug") {
                storeFile = file(debugStoreFile!!)
                storePassword = debugStorePassword
                keyAlias = debugKeyAlias
                keyPassword = debugKeyPassword
            }
        }
        create("release") {
            if (hasReleaseSigning) {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }
    buildTypes {
        getByName("debug") {
            // CI uses one persistent test keystore when its credentials are configured.
            // Without those secrets, Gradle's standard ephemeral-runner debug key remains in use.
            if (hasStableDebugSigning) {
                signingConfig = signingConfigs.getByName("ciDebug")
            }
        }
        getByName("release") {
            isMinifyEnabled = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.02.00"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("cz.adaptech.tesseract4android:tesseract4android:4.9.0")
    implementation("com.google.android.gms:play-services-tasks:18.2.0")
    implementation(platform("com.google.firebase:firebase-bom:33.12.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-functions")
    implementation("com.google.firebase:firebase-appcheck-playintegrity")
    debugImplementation("com.google.firebase:firebase-appcheck-debug")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit")
    testImplementation("org.json:json:20240303")
    testImplementation("org.robolectric:robolectric:4.14.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
