import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val releaseSigning = Properties().apply {
    val propertiesFile = rootProject.file("keystore.properties")
    if (propertiesFile.exists()) propertiesFile.inputStream().use { load(it) }
}

composeCompiler {
    if (providers.gradleProperty("composeReports").isPresent) {
        reportsDestination.set(layout.buildDirectory.dir("compose_reports"))
        metricsDestination.set(layout.buildDirectory.dir("compose_reports"))
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "androidx.compose.foundation.ExperimentalFoundationApi",
            "androidx.compose.ui.text.ExperimentalTextApi",
            "androidx.compose.foundation.layout.ExperimentalLayoutApi",
        )
    }
}

android {
    namespace = "com.walker.walkercapsule.app"
    compileSdk = 37
    compileSdkMinor = 1

    androidResources {
        localeFilters +=
            listOf(
                "en",
                "ach",
                "af",
                "ar",
                "bn",
                "bn-rBD",
                "ca",
                "cs",
                "da",
                "de",
                "el",
                "es",
                "fi",
                "fil",
                "fil-rPH",
                "fr",
                "he",
                "hi",
                "hi-rIN",
                "hu",
                "id",
                "in",
                "in-rID",
                "it",
                "iw",
                "ja",
                "kk",
                "kk-rKZ",
                "ko",
                "ml",
                "ml-rIN",
                "ne",
                "ne-rNP",
                "nl",
                "no",
                "pl",
                "pt",
                "pt-rBR",
                "pt-rPT",
                "ro",
                "ru",
                "si",
                "sk",
                "sk-rSK",
                "sr",
                "sv",
                "ta",
                "ta-rIN",
                "tr",
                "uk",
                "vi",
                "zh",
                "zh-rCN",
                "zh-rTW",
            )
    }

    defaultConfig {
        applicationId = "com.walker.walkercapsule"
        minSdk = 26
        targetSdk = 37
        versionCode = 20
        versionName = "1.15.4"

        buildConfigField("boolean", "DEV_BUILD", "false")
    }

    signingConfigs {
        create("release") {
            storeFile = releaseSigning.getProperty("storeFile")?.let { rootProject.file(it) }
            storePassword = releaseSigning.getProperty("storePassword")
            keyAlias = releaseSigning.getProperty("keyAlias")
            keyPassword = releaseSigning.getProperty("keyPassword")
        }
    }

    buildTypes {
        debug {
            buildConfigField("boolean", "DEV_BUILD", "true")
        }

        create("sideBySide") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".debug"
            matchingFallbacks += listOf("debug")
        }

//        optimized dev build
//           debug {
//              isMinifyEnabled = true
//              isShrinkResources = true
//              isDebuggable = false
//              buildConfigField("boolean", "DEV_BUILD", "false")
//              proguardFiles(
//                  getDefaultProguardFile("proguard-android-optimize.txt"),
//                  "proguard-rules.pro"
//              )
//           }
//        end

        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":island-core"))
    implementation(project(":island-sdk"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)

    debugImplementation(libs.androidx.compose.ui.tooling)
}
