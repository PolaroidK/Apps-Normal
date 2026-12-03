// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.google.services) apply false
}

// Der Root-Build schreibt ebenfalls ausschließlich in den zentralen Ausgabeordner.
layout.buildDirectory.set(rootDir.resolve("../../build/bella-cucina/root"))