plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

// Alle Build-Ausgaben liegen im zentralen Ordner build/kontaktkur/ des Repositorys.
layout.buildDirectory.set(file("../../build/kontaktkur/gradle-root"))
subprojects {
    layout.buildDirectory.set(rootProject.file("../../build/kontaktkur/${project.name}"))
}
