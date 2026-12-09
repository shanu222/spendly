import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing is read from keystore.properties (kept out of git) or from environment variables.
val signing = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun sig(key: String, env: String): String? = signing.getProperty(key) ?: System.getenv(env)

android {
    namespace = "com.rtl.spendly"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.rtl.spendly"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.0.1"
        buildConfigField("String", "API_URL", "\"https://spendly-production-7edbe69a.up.railway.app\"")
        buildConfigField("String", "WEB_URL", "\"https://spendly-one-rose.vercel.app\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\"AIzaSyCHcaJgbuCzCpoA4S4M4eWP4u_mL3V2aQQ\"")
        buildConfigField("Boolean", "DEMO", "false")
        // AdMob (Spendly: Expense Tracker)
        manifestPlaceholders["admobAppId"] = "ca-app-pub-3753880887983252~4868623101"
        buildConfigField("String", "AD_HOME_NATIVE", "\"ca-app-pub-3753880887983252/1898844838\"")
        buildConfigField("String", "AD_INSIGHTS_NATIVE", "\"ca-app-pub-3753880887983252/3555541435\"")
        buildConfigField("String", "AD_SPENDING_BANNER", "\"ca-app-pub-3753880887983252/6493850915\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"1045396914153-4pdo1feiefdr7lv1srabr6h2g6mcfvdv.apps.googleusercontent.com\"")
    }

    signingConfigs {
        create("release") {
            val store = sig("storeFile", "SPENDLY_KEYSTORE")
            if (store != null) {
                storeFile = file(store)
                storePassword = sig("storePassword", "SPENDLY_KEYSTORE_PASSWORD")
                keyAlias = sig("keyAlias", "SPENDLY_KEY_ALIAS") ?: "spendly"
                keyPassword = sig("keyPassword", "SPENDLY_KEY_PASSWORD") ?: storePassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (sig("storeFile", "SPENDLY_KEYSTORE") != null) signingConfig = signingConfigs.getByName("release")
        }
        // Sample data for screenshots; installs next to the real app.
        create("demo") {
            initWith(getByName("release"))
            applicationIdSuffix = ".demo"
            signingConfig = signingConfigs.getByName("debug")
            buildConfigField("Boolean", "DEMO", "true")
            // Google's sample ad units, so test runs never touch the real account.
            manifestPlaceholders["admobAppId"] = "ca-app-pub-3940256099942544~3347511713"
            buildConfigField("String", "AD_HOME_NATIVE", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "AD_INSIGHTS_NATIVE", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "AD_SPENDING_BANNER", "\"ca-app-pub-3940256099942544/9214589741\"")
            matchingFallbacks += "release"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
            optIn.addAll(
                "androidx.compose.material3.ExperimentalMaterial3Api",
                "androidx.compose.foundation.ExperimentalFoundationApi",
                "androidx.compose.foundation.layout.ExperimentalLayoutApi",
            )
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "DebugProbesKt.bin")
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.06.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.fragment:fragment-ktx:1.8.8")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.1")
    implementation("androidx.lifecycle:lifecycle-process:2.9.1")
    implementation("androidx.navigation:navigation-compose:2.9.0")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.exifinterface:exifinterface:1.4.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    implementation("androidx.credentials:credentials:1.5.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.5.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.android.gms:play-services-ads:24.4.0")
    implementation("com.google.android.ump:user-messaging-platform:3.2.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
}
