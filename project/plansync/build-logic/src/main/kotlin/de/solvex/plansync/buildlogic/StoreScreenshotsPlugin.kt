package de.solvex.plansync.buildlogic

import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Aufnahme der Store-Bilder der Handy-App auf einem ausdrücklich gewählten
 * Emulator. Die Store-Inhalte im Paket erzeugt der gemeinsame Baustein
 * project/gradle/android-store-inhalte.gradle.
 */
class StoreScreenshotsPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        project.pluginManager.withPlugin("com.android.application") {
            val components = project.extensions.getByType(ApplicationAndroidComponentsExtension::class.java)
            project.tasks.register("captureStoreScreenshots", CaptureStoreScreenshots::class.java) {
                group = "verification"
                dependsOn("assembleDebug", "assembleDebugAndroidTest")
                emulatorSerial.set(project.providers.environmentVariable("ANDROID_SERIAL"))
                debugApks.from(project.fileTree(project.layout.buildDirectory.dir("outputs/apk/debug")) { include("*.apk") })
                testApks.from(project.fileTree(project.layout.buildDirectory.dir("outputs/apk/androidTest/debug")) { include("*.apk") })
                applicationId.set("de.solvex.plansync")
                testClass.set("de.solvex.plansync.screenshots.StoreScreenshotTest")
                adb.set(components.sdkComponents.adb)
                screenshotsDirectory.set(project.rootProject.layout.projectDirectory.dir("docs/screenshots/store"))
                outputs.upToDateWhen { false }
            }
        }
    }
}
