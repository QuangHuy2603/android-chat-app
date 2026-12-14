plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
}

android {
    namespace = "vn.edu.hcmute.androidchat"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "vn.edu.hcmute.androidchat"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        fun configString(name: String): String {
            val value = providers.gradleProperty(name).orElse(providers.environmentVariable(name)).orElse("").get()
            return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r") + "\""
        }
        buildConfigField("String", "WEBRTC_TURN_URLS", configString("WEBRTC_TURN_URLS"))
        buildConfigField("String", "WEBRTC_TURN_USERNAME", configString("WEBRTC_TURN_USERNAME"))
        buildConfigField("String", "WEBRTC_TURN_CREDENTIAL", configString("WEBRTC_TURN_CREDENTIAL"))

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        manifestPlaceholders["authApiBaseUrl"] = providers.gradleProperty("AUTH_API_BASE_URL")
            .orElse("http://10.0.2.2:8080")
            .get()
    }

    buildTypes {
        release {
            manifestPlaceholders["authApiBaseUrl"] = providers.gradleProperty("AUTH_API_BASE_URL")
                .orElse("https://auth-api.example.invalid")
                .get()
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation("com.google.zxing:core:3.5.3")
    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-extended")
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.okhttp)
    implementation(libs.stream.webrtc.android)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.org.json)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
