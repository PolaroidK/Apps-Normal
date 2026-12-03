// Gemeinsame Plugin-Deklarationen und Ausgabeorte aller Gradle-Projekte.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.google.devtools.ksp) apply false
    alias(libs.plugins.jetbrains.kotlin.plugin.serialization) apply false
    alias(libs.plugins.google.services) apply false
    alias(libs.plugins.hilt) apply false
}

// Android- und Kotlin-Build-Ausgaben gehören ins Repository-root build/.
val repositoryBuildDirectory = rootDir.resolve("../../build/solvex")
layout.buildDirectory.set(repositoryBuildDirectory.resolve("root"))

subprojects {
    layout.buildDirectory.set(repositoryBuildDirectory.resolve(name))
}
