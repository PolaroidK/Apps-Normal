plugins {
    `kotlin-dsl`
}

layout.buildDirectory.set(layout.projectDirectory.dir("../../../build/plansync/build-logic"))

group = "de.solvex.plansync.buildlogic"

dependencies {
    implementation(libs.android.gradle.plugin)
}

gradlePlugin {
    plugins {
        register("storeScreenshots") {
            id = "plansync.store-screenshots"
            implementationClass = "de.solvex.plansync.buildlogic.StoreScreenshotsPlugin"
        }
        register("buildLayout") {
            id = "plansync.build-layout"
            implementationClass = "de.solvex.plansync.buildlogic.BuildLayoutPlugin"
        }
    }
}
