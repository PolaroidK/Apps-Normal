import java.io.ByteArrayOutputStream
import javax.inject.Inject
import org.gradle.process.ExecOperations

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.devtools.ksp)
    alias(libs.plugins.jetbrains.kotlin.plugin.serialization)
    alias(libs.plugins.google.services)
    alias(libs.plugins.hilt)
}

val appVersionName = providers.gradleProperty("release.versionName").get()
val appVersionCode = providers.gradleProperty("release.versionCode").get().toInt()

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
    namespace = "de.solvex.store"
    compileSdk = androidCommon.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "de.solvex.store"
        minSdk = androidCommon.versions.minSdk.get().toInt()
        targetSdk = androidCommon.versions.targetSdk.get().toInt()
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        baseline = file("lint-baseline.xml")
        warningsAsErrors = true
        disable.addAll(
            setOf(
                "AndroidGradlePluginVersion",
                "GradleDependency",
                "NewerVersionAvailable"
            )
        )
    }
}

apply(from = rootProject.file("../gradle/android-grundtest.gradle"))
apply(from = rootProject.file("../gradle/android-release.gradle"))
apply(from = rootProject.file("../gradle/android-store-inhalte.gradle"))

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        variant.outputs.forEach { output ->
            output.outputFileName.set("Solvex_${appVersionName}_APP.apk")
        }
    }
}

// Der Build exportiert keine APKs; die geprüfte Auslieferung ist ein eigener Schritt.

val storeScreenshotsDirectory = rootProject.layout.projectDirectory.dir("docs/screenshots/store")

// Nimmt die Store-Screenshots auf einem angeschlossenen Gerät oder Emulator auf
// und legt sie in `docs/screenshots/store/` ab, von wo aus `generateScreenshotAssets` sie in
// die APK packt. Damit entstehen die Bilder nicht von Hand.
//
// Der Task ruft `am instrument` selbst auf, statt an `connectedDebugAndroidTest`
// zu hängen: So läuft genau die Screenshot-Klasse und kein anderer
// instrumentierter Test, dessen Fehlschlag die Aufnahme sonst blockierte.
abstract class CaptureStoreScreenshots : DefaultTask() {
    @get:Inject
    abstract val execOperations: ExecOperations

    @get:Input
    abstract val applicationId: Property<String>

    @get:Input
    abstract val testClass: Property<String>

    @get:InputFile
    abstract val adb: RegularFileProperty

    // Bewusst kein @OutputDirectory: Der Ordner liegt im Quellbaum und ist
    // zugleich Eingabe von generateScreenshotAssets. Als erklärte Ausgabe würde
    // Gradle eine Abhängigkeit zwischen beiden verlangen, die es nicht gibt –
    // die Aufnahme läuft von Hand, der Build liest nur, was da liegt.
    @get:Internal
    abstract val screenshotsDirectory: DirectoryProperty

    @TaskAction
    fun capture() {
        val adbPath = adb.get().asFile.absolutePath
        val deviceDirectory = "/sdcard/Android/data/${applicationId.get()}/files/store-screenshots"
        val instrumentation = "${applicationId.get()}.test/androidx.test.runner.AndroidJUnitRunner"

        // Erst leeren: Ein entfernter Test darf kein altes Bild zurücklassen.
        adb(adbPath, "shell", "rm", "-rf", deviceDirectory)

        val output = adb(
            adbPath,
            "shell", "am", "instrument", "-w",
            "-e", "class", testClass.get(),
            instrumentation
        )
        if (!output.contains("OK (") || output.contains("FAILURES!!!")) {
            // `am instrument` endet auch bei fehlgeschlagenen Tests mit 0.
            throw GradleException("Die Screenshot-Tests sind fehlgeschlagen:\n$output")
        }

        val imageExtensions = setOf("png", "jpg", "jpeg", "webp")
        val fileNames = adb(adbPath, "shell", "ls", deviceDirectory)
            .lines()
            .map { it.trim() }
            .filter { it.substringAfterLast('.', "").lowercase() in imageExtensions }
        if (fileNames.isEmpty()) {
            throw GradleException("Der Testlauf hat keine Screenshots in $deviceDirectory hinterlassen.")
        }

        val targetDirectory = screenshotsDirectory.get().asFile
        targetDirectory.mkdirs()
        // Nur Bilder entfernen; andere Dateien im Ordner bleiben unberührt.
        targetDirectory.listFiles()?.forEach { file ->
            if (file.isFile && file.extension.lowercase() in imageExtensions) file.delete()
        }

        fileNames.forEach { fileName ->
            adb(adbPath, "pull", "$deviceDirectory/$fileName", File(targetDirectory, fileName).absolutePath)
        }
        logger.lifecycle("${fileNames.size} Screenshots liegen in ${targetDirectory.absolutePath}.")
    }

    private fun adb(adbPath: String, vararg arguments: String): String {
        val standardOutput = ByteArrayOutputStream()
        execOperations.exec {
            commandLine(listOf(adbPath) + arguments)
            this.standardOutput = standardOutput
            errorOutput = standardOutput
        }
        return standardOutput.toString(Charsets.UTF_8)
    }
}

tasks.register<CaptureStoreScreenshots>("captureStoreScreenshots") {
    group = "build"
    description = "Nimmt die Store-Screenshots auf dem angeschlossenen Gerät auf und legt sie in docs/screenshots/store/ ab."
    dependsOn("installDebug", "installDebugAndroidTest")
    applicationId.set("de.solvex.store")
    testClass.set("de.solvex.store.screenshots.StoreScreenshotTest")
    // Den Pfad zu adb liefert AGP selbst; eine eigene Ableitung aus dem
    // SDK-Ordner müsste die Endung je Betriebssystem raten.
    adb.set(androidComponents.sdkComponents.adb)
    screenshotsDirectory.set(storeScreenshotsDirectory)
    // Eine Aufnahme wird immer neu gemacht; ein zwischengespeichertes Ergebnis
    // wäre hier immer das falsche.
    outputs.upToDateWhen { false }
}

dependencies {
    implementation(libs.androidx.work.runtime)
    implementation(project(":core-wear-contract"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.adaptive)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.coil.compose)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.storage)
    implementation(libs.firebase.messaging)
    implementation(libs.hilt.android)
    "ksp"(libs.hilt.compiler)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.material)
    implementation(libs.play.services.wearable)
    testImplementation(libs.androidx.core)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.runner)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
