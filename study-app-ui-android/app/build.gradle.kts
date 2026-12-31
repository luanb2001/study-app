import com.android.build.api.variant.BuildConfigField
import java.net.URI
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.myapplication"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.myapplication"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "1.0.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_25
        targetCompatibility = JavaVersion.VERSION_25
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }

    // The language is chosen in the app, so a bundle must install all of them.
    bundle {
        language {
            enableSplit = false
        }
    }

    buildTypes {
        debug {
            buildConfigField(
                "String", "API_BASE_URL",
                "\"${providers.gradleProperty("studyAppApiBaseUrl").orNull ?: "https://study-app-api-4rkr.onrender.com"}\""
            )
        }
        release {

            if (providers.gradleProperty("studyAppPersonalInstall").orNull == "true") {
                applicationIdSuffix = ".personal"
            }

            optimization {
                enable = false
            }
        }
    }
}

androidComponents.onVariants(androidComponents.selector().withBuildType("release")) { variant ->
    val apiBaseUrl = providers.gradleProperty("studyAppApiBaseUrl")
        .orElse("https://study-app-api-4rkr.onrender.com")
    checkNotNull(variant.buildConfigFields).put("API_BASE_URL", apiBaseUrl.map { value ->
        val uri = URI(value)
        require(uri.scheme == "https" && uri.host != null && uri.rawUserInfo == null &&
            uri.rawQuery == null && uri.rawFragment == null) {
            "studyAppApiBaseUrl de release exige uma URL HTTPS sem credenciais, consulta ou fragmento."
        }
        BuildConfigField("String", "\"${uri.toASCIIString()}\"", null)
    })
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_25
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
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.work.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.work.testing)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation("androidx.compose.material:material-icons-extended")
}
