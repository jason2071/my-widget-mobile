plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val appVersionName = "1.3.1"

android {
    namespace = "com.mac.mywidgets"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.mac.mywidgets"
        minSdk = 26
        targetSdk = 35
        versionCode = 12
        versionName = appVersionName
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
}

// Builds the debug APK and copies it to the project root as MyWidgets-v<versionName>.apk
// (older versioned files are left untouched).
tasks.register("exportVersionedApk") {
    group = "distribution"
    description = "Builds the debug APK and copies it to the project root as MyWidgets-v<versionName>.apk"
    dependsOn("assembleDebug")
    doLast {
        val src = layout.buildDirectory.file("outputs/apk/debug/app-debug.apk").get().asFile
        val dst = rootProject.file("MyWidgets-v$appVersionName.apk")
        src.copyTo(dst, overwrite = true)
        println("Exported ${dst.name} (${dst.length()} bytes)")
    }
}
