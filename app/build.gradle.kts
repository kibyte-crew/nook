import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// OAuth web client IDs come from the git-ignored oauth.properties file or
// environment variables in CI. They are not secret, but keeping them out of git lets each crew
// member build against their own test Cloud project.
val oauthProps = Properties().apply {
    val f = rootProject.file("oauth.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun oauthValue(key: String): String =
    oauthProps.getProperty(key) ?: System.getenv(key.uppercase().replace('.', '_')) ?: ""

// versionCode = major*10000 + minor*100 + patch
val versionMajor = 0
val versionMinor = 3
val versionPatch = 0

android {
    namespace = "io.github.kibyte_crew.nook"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "io.github.kibyte_crew.nook"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = versionMajor * 10000 + versionMinor * 100 + versionPatch
        versionName = "$versionMajor.$versionMinor.$versionPatch"
        testInstrumentationRunner = "io.github.kibyte_crew.nook.HiltTestRunner"
        // 64-bit ARM phones only: the face recognition engine would otherwise ship three times over.
        ndk { abiFilters += "arm64-v8a" }
        buildConfigField("String", "GITHUB_REPO", "\"kibyte-crew/nook\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${oauthValue("standard.webClientId")}\"")
    }

    // The release key is supplied by the release workflow through environment variables, never from files in
    // the repository. Without them a release build is left unsigned, which is what local builds want.
    val releaseKeystore: String? = System.getenv("NOOK_KEYSTORE_FILE")
    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("NOOK_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("NOOK_KEY_ALIAS")
                keyPassword = System.getenv("NOOK_KEY_PASSWORD")
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        // A debug build installs beside the real app instead of over it: its own id, its own vault and
        // settings, and a name that says which is which.
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            // No Google sign-in, so no Drive backup: the real app's backup is never reachable from here. A blank
            // id is what makes the app say backup is not set up.
            buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"\"")
        }
        release {
            if (releaseKeystore != null) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
        warningsAsErrors = false
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/LICENSE*")
    }
}

dependencies {
    implementation(project(":data"))
    implementation(project(":media"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.paging.compose)
    implementation(libs.androidx.biometric)
    implementation(libs.bundles.media3)
    implementation(libs.coil.compose)
    implementation(libs.coil.video)
    implementation(libs.telephoto.zoomable.image.coil3)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.play.services.base)
    implementation(libs.googleid)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.bundles.unit.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.hilt.android.testing)
    kspAndroidTest(libs.hilt.compiler)
}
