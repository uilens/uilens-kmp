// What runs a project's tests for the catalog on the JVM: a small program that the catalog starts
// in a JVM of its own, on the project's test classpath, and that drives the JUnit Platform
// launcher. It writes the launcher's own events as JSON lines; the catalog reads nothing else.
// Its tests are in uilens-desktop, next to the side that starts it.
plugins {
    id("uilens.jvm-library")
    id("org.jetbrains.kotlin.plugin.serialization")
}

dependencies {
    api(project(":uilens-core"))
    // The probe reads @StoryTest from the test classes it finds.
    implementation(project(":uilens-annotations"))
    implementation(libs.junit.platform.launcher)
    // JUnit 4 tests, such as the ones kotlin-test-junit gives a Kotlin Multiplatform project,
    // run on the platform through the Vintage engine; JUnit Jupiter tests through their own.
    runtimeOnly(libs.junit.jupiter.engine)
    runtimeOnly(libs.junit.vintage.engine)
}

publishJavaLibrary()
