plugins {
    alias(libs.plugins.android.application)
}

val packageName = providers.gradleProperty("app.packageName").get()

android {
    namespace = packageName
    compileSdk = androidCommon.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = packageName
        minSdk = androidCommon.versions.minSdk.get().toInt()
        targetSdk = androidCommon.versions.targetSdk.get().toInt()
        versionCode = providers.gradleProperty("release.versionCode").get().toInt()
        versionName = providers.gradleProperty("release.versionName").get()
        testApplicationId = "$packageName.storetest"
        testInstrumentationRunner = "$packageName.testing.StoreScreenshotTest"
    }

    testNamespace = "$packageName.storetest"
    testBuildType = providers.gradleProperty("storeTestBuildType").orElse("screenshots").get()
    // Die Lizenztexte aus licenses/ wandern unverändert in die APK (assets/fonts/…).
    sourceSets.getByName("main").assets.directories.add(rootProject.file("licenses").path)

    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(androidCommon.versions.java.get())
        targetCompatibility = JavaVersion.toVersion(androidCommon.versions.java.get())
    }

    buildTypes {
        getByName("release") {
            optimization { enable = true }
        }
        create("screenshots") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".screenshots"
            matchingFallbacks += listOf("debug")
        }
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
    }
}

apply(from = rootProject.file("../gradle/android-grundtest.gradle"))
apply(from = rootProject.file("../gradle/android-release.gradle"))

dependencies {
    testImplementation(libs.junit)
}

// Das Marken-PNG ist zugleich Vordergrund des Launcher-Icons und Store-Icon.
extra["storeIcon"] = "src/main/res/drawable-nodpi/instasave_icon.png"
apply(from = rootProject.file("../gradle/android-store-inhalte.gradle"))

androidComponents {
    beforeVariants(selector().all()) { variant ->
        // Der Aufnahme-Buildtyp darf die Debug-JVM-Prüfung nicht verdrängen.
        variant.hostTests[com.android.build.api.variant.HostTestBuilder.UNIT_TEST_TYPE]?.enable =
            variant.buildType == "debug"
    }
}

val python = providers.environmentVariable("PYTHON")
    .orElse(if (System.getProperty("os.name").lowercase().contains("windows")) "python" else "python3")

tasks.register<Exec>("captureStoreScreenshots") {
    group = "store"
    description = "Erzeugt echte Aufnahmen ausschließlich im über ANDROID_SERIAL ausgewählten Emulator."
    dependsOn("assembleScreenshots", "assembleScreenshotsAndroidTest")
    environment("PYTHONDONTWRITEBYTECODE", "1")
    commandLine(
        python.get(), "-X", "utf8", rootProject.file("tools/capture_store_screenshots.py"),
        "--repository", rootProject.projectDir,
        "--app-apk", layout.buildDirectory.file("outputs/apk/screenshots/app-screenshots.apk").get().asFile,
        "--test-apk", layout.buildDirectory.file("outputs/apk/androidTest/screenshots/app-screenshots-androidTest.apk").get().asFile,
    )
}
