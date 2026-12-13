// A multiplatform library that declares or calls composables.
plugins {
    id("uilens.kmp-library")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Compose UI on wasmJs loads the Skiko runtime, which only a browser can do, and the wasmJs tests
// run under Node. So the tests of a Compose module are compiled for wasmJs and run on the other
// targets; the check below asks for the browser bundle such tests would need.
tasks.matching { it.name == "wasmJsNodeTest" || it.name == "checkComposeUiTestConfigurationForWasmJs" }.configureEach {
    enabled = false
}
