plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.compose.multiplatform)
}

kotlin {
    jvmToolchain(17)
    compilerOptions { freeCompilerArgs.add("-Xexpect-actual-classes") }

    android {
        namespace = "org.vetalguru.balcalc.shared"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        // Compose resources (strings) travel in the APK only with this on.
        androidResources.enable = true
        // Robolectric host tests (androidHostTest) need the merged resources.
        withHostTest { isIncludeAndroidResources = true }
    }
    jvm("desktop")

    sourceSets {
        commonMain.dependencies {
            api(libs.compose.runtime)
            api(libs.compose.foundation)
            api(libs.compose.ui)
            api(libs.compose.material3)
            api(libs.compose.resources)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.zxing.core)
            implementation(libs.zxing.android.embedded) // camera scanning, asks for the camera then
        }
        getByName("androidHostTest") {
            dependencies {
                implementation(libs.junit)
                implementation(libs.robolectric)
                implementation(libs.androidx.test.core)
                implementation(libs.androidx.test.ext.junit)
                implementation(libs.kotlinx.coroutines.test)
            }
        }
        getByName("desktopMain") {
            dependencies {
                implementation(libs.kotlinx.coroutines.swing)
                implementation(libs.zxing.core)
            }
        }
        getByName("desktopTest") {
            dependencies {
                implementation(libs.compose.ui.test)
                implementation(compose.desktop.currentOs)
            }
        }
    }
}

// UI tests drive the real core: libbalcalc_jni and the starter library from
// the desktop app's staged resources.
tasks.named<Test>("desktopTest") {
    // Whole exceptions in the log: CI failures must say where they happened.
    testLogging {
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        events("failed")
    }
    val resources = project(":desktopApp").layout.buildDirectory.dir("mergedResources")
    dependsOn(":desktopApp:mergedResources")
    environment("BALCALC_RESOURCES", resources.get().asFile.path)
    // The core library and seed data are inputs: a rebuilt core reruns the tests.
    inputs.dir(resources).withPropertyName("coreResources").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("balcalc.screenshots", layout.buildDirectory.dir("screenshots").get().asFile.path)
    // Google Play's pictures (StoreAssetsTest), only when asked for: -PstoreAssets=<fastlane/metadata/android>.
    providers.gradleProperty("storeAssets").orNull?.let { systemProperty("balcalc.storeAssets", it) }
    // The tests look for English texts: the system language must not matter.
    jvmArgs("-Duser.language=en", "-Duser.country=US")
}

// Android code on the JVM under Robolectric (sensors, pickers, bitmaps).
tasks.withType<Test>().matching { it.name == "testAndroidHostTest" }.configureEach {
    testLogging {
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        events("failed")
    }
}

compose.resources {
    packageOfResClass = "org.vetalguru.balcalc.res"
    publicResClass = true
}
