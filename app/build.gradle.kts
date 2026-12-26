import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt.android)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) {
        file.inputStream().use(::load)
    }
}

val facebookAppId: String = localProperties.getProperty("FACEBOOK_APP_ID")
    ?: System.getenv("FACEBOOK_APP_ID")
    ?: ""
val facebookClientToken: String = localProperties.getProperty("FACEBOOK_CLIENT_TOKEN")
    ?: System.getenv("FACEBOOK_CLIENT_TOKEN")
    ?: ""
val facebookScheme: String = if (facebookAppId.isNotBlank()) "fb$facebookAppId" else "fb-unconfigured"
val googleOAuthClientId: String = localProperties.getProperty("GOOGLE_OAUTH_ANDROID_CLIENT_ID")
    ?: System.getenv("GOOGLE_OAUTH_ANDROID_CLIENT_ID")
    ?: ""

android {
    namespace = "com.example.finvault"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.example.finvault"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        resValue("string", "facebook_app_id", facebookAppId)
        resValue("string", "fb_login_protocol_scheme", facebookScheme)
        resValue("string", "facebook_client_token", facebookClientToken)
        buildConfigField("boolean", "GOOGLE_OAUTH_CONFIGURED", googleOAuthClientId.isNotBlank().toString())
        buildConfigField("String", "GOOGLE_OAUTH_ANDROID_CLIENT_ID", "\"${googleOAuthClientId.replace("\"", "\\\"")}\"")
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }
        }
    }
    androidResources {
        @Suppress("UnstableApiUsage")
        localeFilters += "en"
    }
    packaging {
        resources {
            excludes += "org/bouncycastle/pqc/**"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_26
        targetCompatibility = JavaVersion.VERSION_26
    }
    lint {
        toolchain.languageVersion.set(JavaLanguageVersion.of(26))
    }
    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }
}

tasks.withType<Test>().configureEach {
    javaLauncher = javaToolchains.launcherFor {
        languageVersion = JavaLanguageVersion.of(26)
    }
}

tasks.withType<JavaCompile>().configureEach {
    javaCompiler = javaToolchains.compilerFor {
        languageVersion = JavaLanguageVersion.of(26)
    }
}

configurations.configureEach {
    resolutionStrategy.force(libs.kotlin.metadata.jvm)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.androidx.room3.runtime)
    ksp(libs.androidx.room3.compiler)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.play.services.auth)
    implementation(libs.facebook.login)
    implementation(libs.pdfbox.android)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    ksp(libs.kotlin.metadata.jvm)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(composeBom)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.room3.testing)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}