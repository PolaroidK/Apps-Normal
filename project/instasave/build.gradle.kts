plugins {
    alias(libs.plugins.android.application) apply false
}

// Alle Build-Ausgaben liegen im zentralen Ordner build/instasave/ des Repositorys.
layout.buildDirectory.set(file("../../build/instasave/gradle-root"))
subprojects {
    layout.buildDirectory.set(rootProject.file("../../build/instasave/${project.name}"))
}
