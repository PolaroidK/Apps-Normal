plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val watchVersionName = providers.gradleProperty("release.versionName").get()
val watchVersionCode = providers.gradleProperty("release.versionCode").get().toInt()

// Der Ressourcen-Shrinker kennt nur Verweise aus Code, Manifest und anderen
// Ressourcen. `@array/android_wear_capabilities` hat keinen davon – Play
// Services liest die Liste über den Ressourcennamen – und wurde deshalb aus
// jedem Release-APK geworfen. Handy und Uhr fanden einander dann nicht mehr,
// während der Debug-Build weiterlief und den Fehler verdeckte.
// Die Prüfung im Build verhindert, dass ein verlorenes `keep.xml` erst am
// Handgelenk auffällt.
val wearCapabilityKeepFile = file("src/main/res/raw/keep.xml")
require(
    wearCapabilityKeepFile.exists() &&
        wearCapabilityKeepFile.readText(Charsets.UTF_8).contains("@array/android_wear_capabilities")
) {
    "src/main/res/raw/keep.xml fehlt oder hält @array/android_wear_capabilities nicht fest. " +
        "Ohne diese Regel entfernt der Ressourcen-Shrinker die Wear-Capability aus dem " +
        "Release-APK und die Verbindung zwischen Handy und Uhr kommt nicht mehr zustande."
}

android {
    namespace = "de.solvex.solvexcompanion"
    compileSdk = androidCommon.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "de.solvex.store"
        minSdk = androidCommon.versions.minSdk.get().toInt()
        targetSdk = androidCommon.versions.targetSdk.get().toInt()
        versionCode = watchVersionCode
        versionName = watchVersionName
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(androidCommon.versions.java.get())
        targetCompatibility = JavaVersion.toVersion(androidCommon.versions.java.get())
    }
    useLibrary("wear-sdk")
    buildFeatures {
        compose = true
    }
    lint {
        baseline = file("lint-baseline.xml")
        warningsAsErrors = true
    }
}

apply(from = rootProject.file("../gradle/android-grundtest.gradle"))
apply(from = rootProject.file("../gradle/android-release.gradle"))
apply(from = rootProject.file("../gradle/android-store-inhalte.gradle"))

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        variant.outputs.forEach { output ->
            output.outputFileName.set("Solvex_${watchVersionName}_WATCH.apk")
        }
    }
}

// Der Build exportiert keine APKs; die geprüfte Auslieferung ist ein eigener Schritt.

dependencies {
    implementation(project(":core-wear-contract"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.wear.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling)
    implementation(libs.play.services.wearable)
    implementation(libs.kotlinx.coroutines.play.services)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
