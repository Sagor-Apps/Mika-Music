import java.io.File

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.google.devtools.ksp)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "dev.sagor.mika"
    minSdk = 24
    targetSdk = 36
    versionCode = 8
    versionName = "1.0.8"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    // YouTube Data API key, injected from the YOUTUBE_API_KEY environment variable (GitHub secret).
    // Only key-safe characters are kept. When empty, the app falls back to built-in sample data.
    val youtubeApiKey = providers.environmentVariable("YOUTUBE_API_KEY").orNull
      ?.trim().orEmpty()
      .filter { it.isLetterOrDigit() || it == '_' || it == '-' }
    buildConfigField("String", "YOUTUBE_API_KEY", "\"$youtubeApiKey\"")

    val googleWebClientId = providers.environmentVariable("GOOGLE_WEB_CLIENT_ID").orNull
      ?.trim().orEmpty()
      .filter { it.isLetterOrDigit() || it == '_' || it == '-' || it == '.' }
    buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")
  }

  val releaseKeystorePath = providers.environmentVariable("KEYSTORE_PATH").orNull?.trim().orEmpty()
  val releaseKeystorePassword = providers.environmentVariable("KEYSTORE_PASSWORD").orNull.orEmpty()
  val releaseKeyAlias = providers.environmentVariable("KEY_ALIAS").orNull?.trim().orEmpty()
  val releaseKeyPassword = providers.environmentVariable("KEY_PASSWORD").orNull.orEmpty()

  signingConfigs {
    create("release") {
      if (
        releaseKeystorePath.isNotEmpty() &&
        releaseKeystorePassword.isNotEmpty() &&
        releaseKeyAlias.isNotEmpty() &&
        releaseKeyPassword.isNotEmpty()
      ) {
        storeFile = file(releaseKeystorePath)
        storePassword = releaseKeystorePassword
        keyAlias = releaseKeyAlias
        keyPassword = releaseKeyPassword
        storeType = "PKCS12"
      }
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      ndk {
        abiFilters += "arm64-v8a"
      }
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }

  val missingSigningVars = buildList {
    if (releaseKeystorePath.isEmpty()) add("KEYSTORE_PATH")
    if (releaseKeystorePassword.isEmpty()) add("KEYSTORE_PASSWORD")
    if (releaseKeyAlias.isEmpty()) add("KEY_ALIAS")
    if (releaseKeyPassword.isEmpty()) add("KEY_PASSWORD")
  }
  val keystorePathForCheck = releaseKeystorePath
  tasks.matching {
    it.name == "validateSigningRelease" || it.name == "packageRelease" || it.name == "signReleaseBundle"
  }.configureEach {
    doFirst {
      if (missingSigningVars.isNotEmpty()) {
        throw GradleException(
          "Missing release signing environment variables: ${missingSigningVars.joinToString(", ")}"
        )
      }
      val ksFile = File(keystorePathForCheck)
      if (!ksFile.exists() || ksFile.length() == 0L) {
        throw GradleException("Release keystore file not found or empty: ${ksFile.path}")
      }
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
  testOptions {
    unitTests.isIncludeAndroidResources = true
  }
}

dependencies {
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.activity.compose)
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material3.windowSizeClass)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.room.ktx)
  ksp(libs.androidx.room.compiler)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.coil.compose)
  implementation(libs.androidx.media3.exoplayer)
  implementation(libs.androidx.media3.session)
  implementation(libs.androidx.media3.common)
  implementation(libs.androidx.palette.ktx)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.androidx.work.runtime.ktx)
  implementation("androidx.documentfile:documentfile:1.0.1")
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)

  testImplementation(libs.junit)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.androidx.core)
  testImplementation(libs.robolectric)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(platform(libs.androidx.compose.bom))
  testImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.tooling)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
}
