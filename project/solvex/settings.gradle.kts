pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    versionCatalogs {
        create("androidCommon") {
            from(files("../gradle/android.versions.toml"))
        }
    }
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Solvex"
include(":app")
include(":wear")

// Gemeinsamer Wear-Vertrag beider installierbarer Apps. Flacher Gradle-Name,
// verschachteltes Verzeichnis – siehe docs/ARCHITEKTUR.md, Entscheidungen.
include(":core-wear-contract")
project(":core-wear-contract").projectDir = file("core/wear-contract")
