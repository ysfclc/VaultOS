plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

val vaultosKeystorePath = System.getenv("VAULTOS_KEYSTORE_PATH")
val vaultosKeystorePassword = System.getenv("VAULTOS_KEYSTORE_PASSWORD")
val vaultosKeyPassword = System.getenv("VAULTOS_KEY_PASSWORD")?.takeIf { it.isNotBlank() } ?: vaultosKeystorePassword
val hasVaultosSigning = !vaultosKeystorePath.isNullOrBlank() && !vaultosKeystorePassword.isNullOrBlank()

android {
    namespace = "com.vaultos.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.vaultos.app"
        minSdk = 33
        targetSdk = 35
        versionCode = 20
        versionName = "0.13.6"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    signingConfigs {
        if (hasVaultosSigning) {
            create("vaultosUpload") {
                storeFile = file(vaultosKeystorePath!!)
                storePassword = vaultosKeystorePassword
                keyAlias = "vaultos-upload"
                keyPassword = vaultosKeyPassword
            }
        }
    }
    // Each preview identity is intentionally unique. The previous .preview APKs
    // were signed with ephemeral CI debug keys, so Android cannot update them.
    // A new package ID avoids both signature-update conflicts and data-destructive
    // uninstall instructions for an existing installation.
    buildTypes {
        getByName("debug") {
            applicationIdSuffix = ".preview2"
            versionNameSuffix = "-preview2"
            if (hasVaultosSigning) signingConfig = signingConfigs.getByName("vaultosUpload")
        }
        getByName("release") {
            isMinifyEnabled = false
            if (hasVaultosSigning) signingConfig = signingConfigs.getByName("vaultosUpload")
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.documentfile:documentfile:1.0.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    androidTestImplementation("androidx.test:core-ktx:1.6.1")
    androidTestImplementation("androidx.test.ext:junit-ktx:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
}
