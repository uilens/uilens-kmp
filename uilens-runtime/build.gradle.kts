// What a story is made of at run time: the DSL that declares one, the state of its args, and
// the host that shows it.
plugins {
    id("uilens.compose-library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":uilens-core"))
            // A stories file needs the annotations next to the DSL.
            api(project(":uilens-annotations"))
            api(libs.compose.runtime)
            // Colour and alignment args are Compose UI types.
            api(libs.compose.ui)
            implementation(libs.compose.foundation)
        }
        // Compose UI tests run on the desktop toolkit, headless.
        jvmTest.dependencies {
            implementation(libs.compose.ui.test)
        }
    }
}
