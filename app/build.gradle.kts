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
    versionCode = 7
    versionName = "1.0.7"

    ndk {
      abiFilters += "arm64-v8a"
    }

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
  tasks.matching {
    it.name == "validateSigningRelease" || it.name == "packageRelease" || it.name == "signReleaseBundle"
  }.configureEach {
    doFirst {
      if (missingSigningVars.isNotEmpty()) {
        throw GradleException(
          "Missing release signing environment variables: ${missingSigningVars.joinToString(", ")}"
        )
      }
      val ksFile = java.io.File(releaseKeystorePath)
      if (!ksFile.exists() || ksFile.length() == 0L) {
        throw GradleException("Release keystore file not found or empty:
