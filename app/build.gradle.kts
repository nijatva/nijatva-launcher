plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")

    id("org.jetbrains.kotlin.plugin.compose")

    id("in.nijatva.no-gms-check") version "0.1.0"
}

android {
    namespace = "com.nijatva.launcher"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "com.nijatva.launcher"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0"
        resourceConfigurations += listOf("en", "hi")
    }

    signingConfigs {
        create("release") {
            storeFile = file("../nijatva-release.keystore")
            storePassword = System.getenv("KEYSTORE_PASSWORD") ?: ""
            keyAlias = "nijatva"                       // not a secret: the alias is public
            keyPassword = System.getenv("KEY_PASSWORD") ?: ""
        }
    }

    buildTypes {
        release {
            // RELEASE-POLICY.md 3.3: a release MUST be minified. tools/verify-build-config.sh
            // fails the build if this ever goes back to false.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures { compose = true }

    lint { abortOnError = true }
}

// targetSdk is asserted here, at configuration time, so a local build fails too — not only CI.
run {
    val minTarget = 34
    val declared = android.defaultConfig.targetSdk ?: 0
    require(declared >= minTarget) {
        "targetSdk must be >= $minTarget (nijatva-suite index-policy minTargetSdk); it is $declared"
    }
}

// no-gms-check attaches to `check`, which assembleRelease does not depend on.
// This makes a bare `./gradlew assembleRelease` run it too.
tasks.matching { it.name == "preBuild" }.configureEach { dependsOn("checkNoGms") }

dependencies {
    // Nijatva signature: the shared Appearance + Developer screens.
    implementation("com.nijatva:signature:1.0.0")
    implementation("androidx.core:core-ktx:1.13.1")

    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    // The seven icons the launcher draws; the core set, not the 4 MB extended one.
    implementation("androidx.compose.material:material-icons-core")

    // The home layout is plain Kotlin, so it is tested on the JVM without a device.
    testImplementation("junit:junit:4.13.2")

}
