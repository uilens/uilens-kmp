import org.jetbrains.kotlin.gradle.dsl.ExplicitApiMode

// A multiplatform project that uses the processor the way a user's project does: stories in a
// source set every target shares, and the registry generated once per target.
plugins {
    id("uilens.compose-library")
    id("com.google.devtools.ksp")
}

kotlin {
    // Stories are written here as in a user's project, which is an app and has no public API.
    explicitApi = ExplicitApiMode.Disabled

    sourceSets {
        commonMain.dependencies {
            implementation(project(":uilens-runtime"))
            implementation(libs.compose.foundation)
        }
        jvmTest.dependencies {
            implementation(libs.compose.ui.test)
        }
    }
}

dependencies {
    // Not kspCommonMainMetadata: its output would join the shared source set, and every target
    // would then see the registry twice, once from there and once from its own run.
    listOf("kspJvm", "kspWasmJs", "kspAndroid", "kspIosArm64", "kspIosSimulatorArm64").forEach {
        add(it, project(":uilens-ksp"))
    }
}

ksp {
    arg("uilens.registry", "io.github.uilens.kmp.ksp.fixture.FixtureRegistry")
}
