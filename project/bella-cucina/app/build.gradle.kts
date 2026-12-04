import java.io.ByteArrayOutputStream
import java.awt.Desktop
import javax.inject.Inject

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
}

layout.buildDirectory.set(rootProject.layout.projectDirectory.dir("../../build/bella-cucina/app"))

// Der Dateiname der Release-APK folgt diesem Wert.
val appVersionName = providers.gradleProperty("release.versionName").get()
val appVersionCode = providers.gradleProperty("release.versionCode").get().toInt()

android {
    namespace = "de.solvex.bellacucina"
    compileSdk = androidCommon.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "de.solvex.bellacucina"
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
    }
    sourceSets.getByName("main").assets.directories.add(rootProject.file("licenses").path)
    installation {
        installOptions.addAll(listOf("--user", "0"))
    }
    // Diese Bibliotheken werden vom Anbieter bereits ohne Debugsektionen
    // geliefert. Ein erneuter Strip-Versuch kann daran nichts mehr entfernen.
    packaging.jniLibs.keepDebugSymbols.addAll(setOf("**/libandroidx.graphics.path.so", "**/libdatastore_shared_counter.so"))
}

apply(from = rootProject.file("../gradle/android-grundtest.gradle"))
apply(from = rootProject.file("../gradle/android-release.gradle"))
apply(from = rootProject.file("../gradle/android-store-inhalte.gradle"))

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        variant.outputs.forEach { output ->
            output.outputFileName.set("Bella Cucina_${appVersionName}_APP.apk")
        }
    }
}

// Persönliche Releasekopien werden ausschließlich durch die geprüfte GitHub-Exporthilfe abgelegt.

val storeScreenshotsDirectory = rootProject.layout.projectDirectory.dir("docs/screenshots/store")

// Nimmt die Store-Screenshots auf dem ausdrücklich gewählten Emulator auf
// und legt sie in `docs/screenshots/store/` ab, von wo aus `generateScreenshotAssets` sie in
// die APK packt. Damit entstehen die Bilder nicht von Hand.
//
// Der Task ruft `am instrument` selbst auf, statt an `connectedDebugAndroidTest`
// zu hängen: So läuft genau die Screenshot-Klasse und kein anderer
// instrumentierter Test, dessen Fehlschlag die Aufnahme sonst blockierte.
abstract class CaptureStoreScreenshots : DefaultTask() {
    @get:Inject
    abstract val execOperations: ExecOperations

    @get:InputFile
    @get:PathSensitive(PathSensitivity.ABSOLUTE)
    abstract val adb: RegularFileProperty

    @get:Input
    abstract val applicationId: Property<String>

    @get:Input
    abstract val testClass: Property<String>

    @get:Internal
    abstract val screenshotsDirectory: DirectoryProperty

    @get:Input
    abstract val deviceSerial: Property<String>

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val debugApk: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val testApk: RegularFileProperty

    @TaskAction
    fun capture() {
        val adbPath = adb.get().asFile.absolutePath
        val appId = applicationId.get()
        val deviceDir = "/sdcard/Android/data/$appId/files/store-screenshots"
        val serial = deviceSerial.get()
        require(serial.startsWith("emulator-")) {
            "Für Aufnahmen -PscreenshotDevice=emulator-<Port> angeben. Echte Geräte werden nicht verwendet."
        }
        val device = ByteArrayOutputStream()
        execOperations.exec {
            commandLine(adbPath, "-s", serial, "shell", "getprop", "ro.kernel.qemu")
            standardOutput = device
        }
        require(device.toString(Charsets.UTF_8.name()).trim() == "1") { "Das gewählte Gerät ist kein Emulator." }
        execOperations.exec { commandLine(adbPath, "-s", serial, "install", "-r", "--user", "0", debugApk.get().asFile.absolutePath) }
        execOperations.exec { commandLine(adbPath, "-s", serial, "install", "-r", "--user", "0", testApk.get().asFile.absolutePath) }

        // Alten Stand auf dem Gerät entfernen: Ein Bild aus einem früheren Lauf
        // käme sonst mit herunter und landete im Store.
        execOperations.exec { commandLine(adbPath, "-s", serial, "shell", "rm", "-rf", deviceDir) }

        val output = ByteArrayOutputStream()
        execOperations.exec {
            commandLine(
                adbPath, "-s", serial, "shell", "am", "instrument", "-w",
                "-e", "class", testClass.get(),
                "$appId.test/androidx.test.runner.AndroidJUnitRunner",
            )
            standardOutput = output
            errorOutput = output
        }

        // `am instrument` endet auch dann mit 0, wenn Tests fehlschlagen. Der
        // Ausgang steht nur im Protokoll, deshalb wird es ausgewertet.
        val log = output.toString(Charsets.UTF_8.name())
        logger.lifecycle(log)
        if (log.contains("FAILURES!!!") || !log.contains("OK (")) {
            throw GradleException(
                "StoreScreenshotTest ist nicht durchgelaufen; es wurden keine Bilder aufgenommen. " +
                    "Das Protokoll steht darüber.",
            )
        }

        val target = screenshotsDirectory.get().asFile
        val stage = temporaryDir.resolve("capture-${System.nanoTime()}").apply { mkdirs() }
        execOperations.exec { commandLine(adbPath, "-s", serial, "pull", "$deviceDir/.", stage.absolutePath) }
        execOperations.exec { commandLine(adbPath, "-s", serial, "shell", "rm", "-rf", deviceDir) }
        val captured = stage.listFiles()?.filter { it.isFile }.orEmpty()
        val expected = setOf("01_rezeptauswahl.webp", "02_kategorien.webp", "03_rezepte.webp", "04_rezeptkarte.webp", "05_kochmodus.webp", "06_favoriten.webp", "07_rezeptdatenbank.webp", "08_timer.webp")
        require(captured.map { it.name }.toSet() == expected) { "Die acht erwarteten Store-Aufnahmen sind nicht vollständig." }
        captured.forEach { image ->
            val bytes = image.inputStream().use { it.readNBytes(12) }
            require(bytes.size == 12 && String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" && String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP") {
                "Eine Aufnahme ist keine gültige WEBP-Datei."
            }
        }
        target.mkdirs()
        // Erst nach vollständiger Aufnahme ersetzen. Die Ordneranleitung bleibt erhalten.
        target.listFiles { file -> file.isFile && file.extension.lowercase() in setOf("webp", "png", "jpg", "jpeg") }?.forEach { old ->
            require(Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.MOVE_TO_TRASH)) {
                "Kein Papierkorb verfügbar. Einen neuen Ausgabeordner mit -PstoreScreenshotsOutput wählen."
            }
            check(Desktop.getDesktop().moveToTrash(old)) { "Bisherige Aufnahme konnte nicht in den Papierkorb verschoben werden." }
        }
        captured.forEach { it.copyTo(target.resolve(it.name)) }
        logger.lifecycle("${captured.size} Store-Screenshots nach ${target.name}/ geholt.")
    }
}

tasks.register<CaptureStoreScreenshots>("captureStoreScreenshots") {
    group = "verification"
    description = "Nimmt Store-Screenshots auf dem ausdrücklich gewählten Emulator auf."
    dependsOn("assembleDebug", "assembleDebugAndroidTest")
    applicationId.set("de.solvex.bellacucina")
    testClass.set("de.solvex.bellacucina.screenshots.StoreScreenshotTest")
    adb.set(androidComponents.sdkComponents.adb)
    deviceSerial.set(providers.gradleProperty("screenshotDevice").orElse(providers.environmentVariable("ANDROID_SERIAL")).orElse(""))
    debugApk.set(layout.buildDirectory.file("outputs/apk/debug/app-debug.apk"))
    testApk.set(layout.buildDirectory.file("outputs/apk/androidTest/debug/app-debug-androidTest.apk"))
    screenshotsDirectory.set(layout.dir(providers.gradleProperty("storeScreenshotsOutput").map { rootProject.file(it) }).orElse(storeScreenshotsDirectory))
    outputs.upToDateWhen { false }
}

dependencies {

    implementation(platform(libs.androidx.compose.bom))
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.storage)
    implementation(libs.coil.compose)

    implementation(libs.androidx.activity.compose)

    implementation(libs.androidx.compose.material3)

    implementation(libs.androidx.compose.ui)

    implementation(libs.androidx.compose.ui.graphics)

    implementation(libs.androidx.compose.ui.tooling.preview)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.exifinterface)

    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.androidx.compose.material.icons.extended)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.json)

    androidTestImplementation(
        platform(libs.androidx.compose.bom)
    )

    androidTestImplementation(
        libs.androidx.compose.ui.test.junit4
    )

    androidTestImplementation(
        libs.androidx.espresso.core
    )

    androidTestImplementation(
        libs.androidx.junit
    )

    debugImplementation(
        libs.androidx.compose.ui.test.manifest
    )

    debugImplementation(
        libs.androidx.compose.ui.tooling
    )
}
