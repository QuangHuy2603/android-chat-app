import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val releaseAuthApiUrl = providers.gradleProperty("AUTH_API_BASE_URL")
val releaseAuthApiUrlForBuild = releaseAuthApiUrl.orNull?.trim().orEmpty()
val releaseAuthApiUrlForBuildConfig = (releaseAuthApiUrlForBuild.ifBlank { "https://invalid.invalid" })
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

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

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
            buildConfigField("String", "AUTH_API_BASE_URL", "\"$releaseAuthApiUrlForBuildConfig\"")
        }
        debug {
            buildConfigField("String", "AUTH_API_BASE_URL", "\"http://10.0.2.2:8080\"")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

val validateReleaseAuthApiUrl = tasks.register("validateReleaseAuthApiUrl") {
    group = "verification"
    description = "Ensures release builds use a configured, non-local HTTPS AUTH API endpoint."
    inputs.property("authApiBaseUrl", providers.gradleProperty("AUTH_API_BASE_URL").orElse(""))
    doLast {
        val rawUrl = (inputs.properties["authApiBaseUrl"] as String).trim()
        if (rawUrl.isNullOrBlank()) {
            throw GradleException("Set AUTH_API_BASE_URL to the HTTPS backend URL before building a release variant.")
        }
        val uri = runCatching { URI(rawUrl) }.getOrNull()
        val host = uri?.host?.lowercase()?.trimEnd('.')
        val isLocalHost = host != null && (
            host == "localhost" || host.startsWith("127.") || host == "0.0.0.0" ||
                host == "::1" || host == "[::1]" || host == "::" || host == "[::]" ||
                host.endsWith(".localhost")
            )
        val isHttps = uri?.scheme?.equals("https", ignoreCase = true) == true
        if (!isHttps || host.isNullOrBlank() || isLocalHost || uri?.userInfo != null) {
            throw GradleException("AUTH_API_BASE_URL must be a valid HTTPS URL for a non-local host.")
        }
    }
}

tasks.configureEach {
    if (name.contains("Release", ignoreCase = true) && name != validateReleaseAuthApiUrl.name) {
        dependsOn(validateReleaseAuthApiUrl)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.okhttp)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
