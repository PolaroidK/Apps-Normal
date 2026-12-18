plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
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
    }

    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(androidCommon.versions.java.get())
        targetCompatibility = JavaVersion.toVersion(androidCommon.versions.java.get())
    }

    buildTypes {
        getByName("release") {
            optimization {
                enable = true
                keepRules { files.add(file("proguard-rules.pro")) }
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Der Protokollvertrag liegt den Unit-Tests als Ressource bei (Version und Fehlercodes prüfen).
    sourceSets.getByName("test").resources.directories.add(rootProject.file("contracts").path)

    lint {
        abortOnError = true
        checkReleaseBuilds = true
    }
}

apply(from = rootProject.file("../gradle/android-grundtest.gradle"))
apply(from = rootProject.file("../gradle/android-release.gradle"))
apply(from = rootProject.file("../gradle/android-store-inhalte.gradle"))

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.play.services.code.scanner)
    implementation(libs.androidx.fragment)
    testImplementation(libs.junit)
    testImplementation(libs.json)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
