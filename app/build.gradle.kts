plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.serialization)
    //fcm notification
    id("com.google.gms.google-services")
}

android {
    namespace = "com.example.mrs_tango"
    compileSdk {
        version = release(37)
    }
    buildFeatures {
        viewBinding = true
    }

    defaultConfig {
        applicationId = "com.example.mrs_tango"
        minSdk = 28
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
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
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    implementation("androidx.cardview:cardview:1.0.0")

    implementation("com.tbuonomo:dotsindicator:5.1.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")

    implementation("androidx.navigation:navigation-fragment-ktx:2.9.6")
    implementation("androidx.navigation:navigation-ui-ktx:2.9.6")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")

    // Supabase
    implementation(platform("io.github.jan-tennert.supabase:bom:3.0.0"))
    implementation("io.github.jan-tennert.supabase:postgrest-kt")
    implementation("io.github.jan-tennert.supabase:auth-kt")
    // Supabase Storage (versi mengikuti supabase BOM yang sudah ada di project-mu)
    implementation("io.github.jan-tennert.supabase:storage-kt")
    // Coil untuk menampilkan gambar dari URL
    implementation("io.coil-kt:coil:2.7.0")

    // Ktor (HTTP client untuk Supabase)
    implementation("io.ktor:ktor-client-android:3.0.0")
    implementation("com.google.android.material:material:1.12.0")

    //string to qr code
    implementation("com.google.zxing:core:3.5.3")
    // edge function supabase for otp
    implementation("io.github.jan-tennert.supabase:functions-kt")
    //google oauth
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    //fcm notification
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-messaging")
}