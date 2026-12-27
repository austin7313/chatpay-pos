plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "ke.co.chatpay.pos"
    compileSdk = 34

    defaultConfig {
        applicationId = "ke.co.chatpay.pos"
        minSdk = 25            // SUNMI V2 runs Android 7.1.1 (API 25)
        targetSdk = 33
        versionCode = 1
        versionName = "1.0"
        // The page this terminal opens. Change it here if ChatPay moves; navigation is limited to this host.
        buildConfigField("String", "START_URL", "\"https://chatpay.co.ke/dashboard/pos.php\"")
    }
    buildFeatures { buildConfig = true }
    buildTypes {
        release { isMinifyEnabled = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions { jvmTarget = "1.8" }
}

dependencies {
    // SUNMI's official printer SDK (Maven Central). Their docs list several versions (1.0.13, 1.0.15, 1.0.23):
    // check https://docs.sunmi.com for the current one before building, and compare the class/method names used in
    // SunmiPrinter.kt with that version's documentation.
    implementation("com.sunmi:printerlibrary:1.0.23")
}
