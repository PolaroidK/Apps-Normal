plugins {
    id("plansync.build-layout")
    alias(libs.plugins.android.library)
}

val planSyncJavaVersion = JavaVersion.toVersion(androidCommon.versions.java.get())

android {
    namespace = "de.solvex.plansync.core.model"
    compileSdk = androidCommon.versions.compileSdk.get().toInt()

    defaultConfig {
        minSdk = androidCommon.versions.minSdk.get().toInt()
        // Die Reflexionsregeln für die Firestore-Modelle gelten für jede App,
        // die dieses Modul einbindet. Sie stehen deshalb hier und nicht doppelt
        // in :app und :wear.
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = planSyncJavaVersion
        targetCompatibility = planSyncJavaVersion
    }
}

dependencies {
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.firestore)
    testImplementation(libs.junit)
}

// Funktionstests (Stufe 3) laufen nur ausgewählt, siehe project/gradle/funktionstests.gradle.
apply(from = "${rootDir}/../gradle/funktionstests.gradle")
