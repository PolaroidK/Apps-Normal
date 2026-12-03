package de.solvex.plansync.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project

/** Ordnet Ausgaben dem tatsächlichen Modul unter build/ zu. */
class BuildLayoutPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val name = if (project == project.rootProject) "root" else project.name
        project.layout.buildDirectory.set(project.rootProject.layout.projectDirectory.dir("../../build/plansync/$name"))
    }
}
