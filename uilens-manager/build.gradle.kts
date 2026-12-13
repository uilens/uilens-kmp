// The catalog's own UI, in common Compose code: the desktop app hosts it, and the web client will.
plugins {
    id("uilens.compose-library")
    id("org.jetbrains.kotlin.plugin.serialization")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":uilens-runtime"))
            implementation(libs.compose.foundation)
            // The colour wheel and its sliders, for the control of a colour arg.
            implementation(libs.colorpicker.compose)
        }
        // Compose UI tests run on the desktop toolkit, headless.
        jvmTest.dependencies {
            implementation(libs.compose.ui.test)
        }
    }
}
