// The desktop side of UILens KMP: what the Gradle plugin runs on the JVM against a project's stories.
plugins {
    id("uilens.jvm-library")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Test classes for the tests of the test adapter to discover and run: JUnit 4 and JUnit Jupiter
// tests, parameterised ones, ones with the same name, and a switchable failure. Gradle's test
// task does not run them; the adapter does, in a JVM of its own, with the probe of uilens-junit.
val fixture: SourceSet by sourceSets.creating

// The probe and its engines, resolved as the runtime classpath of this module is.
val probe: Configuration by configurations.creating {
    isCanBeConsumed = false
    val runtime = configurations.runtimeClasspath.get().attributes
    attributes {
        for (key in runtime.keySet()) {
            @Suppress("UNCHECKED_CAST")
            attribute(key as Attribute<Any>, runtime.getAttribute(key)!!)
        }
    }
}

dependencies {
    api(project(":uilens-runtime"))
    implementation(project(":uilens-manager"))
    implementation(libs.compose.foundation)
    // The window and its event loop.
    implementation(libs.compose.desktop)

    testImplementation(libs.compose.ui.test)
    probe(project(":uilens-junit"))
    // The Compose compiler is applied to every source set of the module and asks for the runtime.
    "fixtureImplementation"(libs.compose.runtime)
    "fixtureImplementation"(project(":uilens-annotations"))
    "fixtureImplementation"(project(":uilens-core"))
    "fixtureImplementation"(libs.junit4)
    "fixtureImplementation"(libs.junit.jupiter.params)
}

tasks.test {
    // -Puilens.liveSetup=<a project's build/uilens/tests.json> runs LiveTestsPanelTest on that project's tests.
    val liveSetup = providers.gradleProperty("uilens.liveSetup").orElse("")
    inputs.property("liveSetup", liveSetup)
    val fixtureClasses = fixture.output.classesDirs
    val childClasspath = fixture.runtimeClasspath + probe
    dependsOn(fixture.classesTaskName)
    inputs.files(childClasspath).withPropertyName("fixtureRuntime").withNormalizer(ClasspathNormalizer::class)
    doFirst {
        systemProperty("uilens.liveSetup", liveSetup.get())
        systemProperty("uilens.fixtureRoots", fixtureClasses.asPath)
        systemProperty("uilens.fixtureClasspath", childClasspath.asPath)
    }
}

publishJavaLibrary()
