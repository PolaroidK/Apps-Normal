package de.solvex.plansync.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.*
import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.UUID
import javax.inject.Inject

abstract class CaptureStoreScreenshots : DefaultTask() {
    @get:Inject
    abstract val execOperations: ExecOperations

    @get:Input
    abstract val applicationId: Property<String>

    @get:Input
    abstract val testClass: Property<String>

    @get:InputFile
    abstract val adb: RegularFileProperty

    @get:Input
    abstract val emulatorSerial: Property<String>

    @get:InputFiles
    abstract val debugApks: ConfigurableFileCollection

    @get:InputFiles
    abstract val testApks: ConfigurableFileCollection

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

        val serial = emulatorSerial.get()
        if (!Regex("emulator-[0-9]+").matches(serial) ||
            adb(adbPath, "shell", "getprop", "ro.kernel.qemu").trim() != "1") {
            throw GradleException("ANDROID_SERIAL muss ausdrücklich einen eigenen Emulator auswählen.")
        }
        listOf(debugApks, testApks).forEach { apks ->
            if (apks.files.size != 1) throw GradleException("Genau eine APK je Testvariante wird benötigt.")
            adb(adbPath, "install", "-r", "--user", "0", apks.singleFile.absolutePath)
        }

        // Nur das eigene Verzeichnis auf dem ausdrücklich gewählten Emulator leeren.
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

        if (fileNames.any { !Regex("[A-Za-z0-9_.-]+").matches(it) }) {
            throw GradleException("Ungültiger Screenshot-Dateiname vom Emulator.")
        }
        val staging = File(temporaryDir, UUID.randomUUID().toString()).apply { mkdirs() }
        val incoming = File(staging, "incoming").apply { mkdirs() }
        val previous = File(staging, "previous").apply { mkdirs() }
        fileNames.forEach { name ->
            val image = File(incoming, name)
            adb(adbPath, "pull", "$deviceDirectory/$name", image.absolutePath)
            if (image.length() == 0L) throw GradleException("Leerer Screenshot: $name")
        }
        val targetDirectory = screenshotsDirectory.get().asFile.apply { mkdirs() }
        val oldImages = targetDirectory.listFiles().orEmpty()
            .filter { it.isFile && it.extension.lowercase() in imageExtensions }
        val moved = mutableListOf<File>()
        val installed = mutableListOf<File>()
        try {
            oldImages.forEach { file ->
                Files.move(file.toPath(), File(previous, file.name).toPath())
                moved.add(file)
            }
            fileNames.forEach { name ->
                val target = File(targetDirectory, name)
                Files.move(File(incoming, name).toPath(), target.toPath())
                installed.add(target)
            }
        } catch (error: Exception) {
            installed.forEach { Files.move(it.toPath(), File(incoming, it.name).toPath()) }
            moved.forEach { Files.move(File(previous, it.name).toPath(), it.toPath()) }
            throw error
        }
        logger.lifecycle("${fileNames.size} Screenshots liegen in ${targetDirectory.absolutePath}.")
    }

    private fun adb(adbPath: String, vararg arguments: String): String {
        val standardOutput = ByteArrayOutputStream()
        execOperations.exec {
            commandLine(listOf(adbPath, "-s", emulatorSerial.get()) + arguments)
            this.standardOutput = standardOutput
            errorOutput = standardOutput
        }
        return standardOutput.toString(Charsets.UTF_8)
    }
}
