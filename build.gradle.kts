// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.google.devtools.ksp) apply false
  alias(libs.plugins.secrets) apply false
  alias(libs.plugins.google.services) apply false
}
val defaultDebugKeystore = file("${System.getProperty("user.home")}/.android/debug.keystore")

android {
    signingConfigs {
        getByName("debug") {
            if (defaultDebugKeystore.exists()) {
                storeFile = defaultDebugKeystore
            }
        }
        create("debugConfig") {
            storeFile = if (defaultDebugKeystore.exists()) defaultDebugKeystore else file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debugConfig")
        }
    }
}
