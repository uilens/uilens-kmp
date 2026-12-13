// The story model and the index schema. No Compose dependency: the Gradle plugin, the KSP
// processor and the agent protocol read the model without a UI toolkit.
plugins {
    id("uilens.kmp-library")
    id("org.jetbrains.kotlin.plugin.serialization")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.serialization.json)
        }
    }
}
