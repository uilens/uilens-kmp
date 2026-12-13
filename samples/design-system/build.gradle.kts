import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    id("org.jetbrains.kotlin.multiplatform") version libs.versions.kotlin
    id("org.jetbrains.kotlin.plugin.compose") version libs.versions.kotlin
    id("org.jetbrains.compose") version libs.versions.compose
    // No version: the plugin comes from the build included in settings.gradle.kts.
    id("io.github.uilens.kmp")
}

kotlin {
    jvmToolchain(
        libs.versions.jdk
            .get()
            .toInt(),
    )

    jvm {
        // The test renders the stories, so it has to see them. Stories are not part of "main".
        val stories = compilations.getByName("stories")
        compilations.named("test") { associateWith(stories) }
    }
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        // The sample's tests render the stories on the JVM; there is nothing to run in a browser.
        browser { testTask { enabled = false } }
    }
    iosArm64()
    iosSimulatorArm64()

    compilerOptions {
        allWarningsAsErrors.set(true)
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.foundation)
        }
        jvmTest.dependencies {
            implementation(kotlin("test"))
            // The off-screen renderer that uilensIndex uses and the catalog as the window shows it:
            // one test renders the stories with the first, another uses them through the second.
            implementation("io.github.uilens.kmp:uilens-desktop")
            // The manager on its own, for the test that times a change.
            implementation("io.github.uilens.kmp:uilens-manager")
            implementation(libs.compose.ui.test)
        }
    }
}

// Compose asks for a browser bundle for the wasmJs tests, and the sample has none to run.
tasks.matching { it.name == "checkComposeUiTestConfigurationForWasmJs" }.configureEach {
    enabled = false
}

// The UI tests of uilens-manager drive the manager on a copy of this sample's index. A test here
// compares the copy with the real thing, so the two cannot part.
tasks.named<Test>("jvmTest") {
    val copy = layout.projectDirectory.file("../../uilens-manager/src/jvmTest/resources/sample-index.json")
    inputs.file(copy).withPropertyName("managerTestIndex").withPathSensitivity(PathSensitivity.NONE)
    systemProperty("uilens.managerTestIndex", copy.asFile.path)
    // -Puilens.record=true writes the goldens of the screenshot checks instead of comparing.
    val record = providers.gradleProperty("uilens.record").orElse("false")
    inputs.property("record", record)
    inputs.files(fileTree("src/jvmTest/goldens")).withPropertyName("goldens").withPathSensitivity(PathSensitivity.RELATIVE)
    doFirst { systemProperty("uilens.record", record.get()) }
}
