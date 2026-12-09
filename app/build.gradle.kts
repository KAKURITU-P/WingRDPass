import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val localProperties = Properties().apply {
    val propertiesFile = rootProject.file("local.properties")
    if (propertiesFile.isFile) {
        propertiesFile.inputStream().use { load(it) }
    }
}

val releaseSigningPropertyNames = listOf(
    "WINGRDP_RELEASE_STORE_FILE",
    "WINGRDP_RELEASE_STORE_PASSWORD",
    "WINGRDP_RELEASE_KEY_ALIAS",
    "WINGRDP_RELEASE_KEY_PASSWORD",
)
val releaseSigningProperties = releaseSigningPropertyNames.associateWith { name ->
    localProperties.getProperty(name).orEmpty()
}
val hasReleaseSigning = releaseSigningPropertyNames.all { name ->
    !releaseSigningProperties.getValue(name).isBlank()
}

android {
    namespace = "com.kakuritu.wingrdpass"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.kakuritu.wingrdpass"
        minSdk = 28
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.11"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = rootProject.file(releaseSigningProperties.getValue("WINGRDP_RELEASE_STORE_FILE"))
                storePassword = releaseSigningProperties.getValue("WINGRDP_RELEASE_STORE_PASSWORD")
                keyAlias = releaseSigningProperties.getValue("WINGRDP_RELEASE_KEY_ALIAS")
                keyPassword = releaseSigningProperties.getValue("WINGRDP_RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
        }
    }
}

tasks.withType<Test>().configureEach {
    jvmArgs(
        "-Dfile.encoding=UTF-8",
        "-Dsun.jnu.encoding=UTF-8",
        "-Dnative.encoding=UTF-8",
    )
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
}
