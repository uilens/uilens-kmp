// The desktop side of UILens KMP: what the Gradle plugin runs on the JVM against a project's stories.
plugins {
    id("uilens.jvm-library")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

dependencies {
    api(project(":uilens-runtime"))
    implementation(project(":uilens-manager"))
    implementation(libs.compose.foundation)
    // The window and its event loop.
    implementation(libs.compose.desktop)

    testImplementation(libs.compose.ui.test)
}

publishJavaLibrary()
