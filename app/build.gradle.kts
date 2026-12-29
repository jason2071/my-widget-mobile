plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val appVersionName = "1.3.9"

android {
    namespace = "com.mac.mywidgets"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.mac.mywidgets"
        minSdk = 26
        targetSdk = 35
        versionCode = 20
        versionName = appVersionName
    }

    signingConfigs {
        getByName("debug") {
            // Same default debug keystore locally; CI passes its restored path explicitly.
            val envPath = System.getenv("DEBUG_KEYSTORE_PATH")
            if (!envPath.isNullOrBlank()) {
                storeFile = file(envPath)
            }
        }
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

// One configuration per jar: Gradle conflict resolution would otherwise keep only the newest
// version when two versions of android-all-instrumented are requested in the same configuration.
val robolectricJarsSdk34 by configurations.creating
val robolectricJarsSdk35 by configurations.creating

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    // Pre-fetched through Gradle so Robolectric never needs Maven at test runtime (reliable in CI)
    robolectricJarsSdk34("org.robolectric:android-all-instrumented:14-robolectric-10818077-i7")
    robolectricJarsSdk35("org.robolectric:android-all-instrumented:15-robolectric-12650502-i7")
}

val copyRobolectricJars = tasks.register<Copy>("copyRobolectricJars") {
    from(robolectricJarsSdk34)
    from(robolectricJarsSdk35)
    into(layout.buildDirectory.dir("robolectric-deps"))
}

tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    dependsOn(copyRobolectricJars)
    systemProperty("robolectric.offline", "true")
    systemProperty(
        "robolectric.dependency.dir",
        layout.buildDirectory.dir("robolectric-deps").get().asFile.absolutePath
    )
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showStackTraces = false
    }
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
