plugins {
    alias(libs.plugins.kotlin.jvm)
}

// Reines JVM-Modul ohne Android-Abhängigkeit: Es enthält ausschließlich den
// Nachrichtenvertrag zwischen Handy- und Wear-App und nutzt deshalb dieselbe
// Java-Version wie beide Android-Ziele.
java {
    sourceCompatibility = JavaVersion.toVersion(androidCommon.versions.java.get())
    targetCompatibility = JavaVersion.toVersion(androidCommon.versions.java.get())
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.fromTarget(androidCommon.versions.java.get()))
    }
}

dependencies {
    testImplementation(libs.junit)
}
