import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

// Applied by every multiplatform library module, so targets, warnings and style cannot drift
// between modules.
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
}

// ktlint and detekt come from the workspace's shared-settings build, which the root script puts on
// the classpath; build-logic cannot name them in the plugins block above.
pluginManager.apply("shared.settings.ktlint")
pluginManager.apply("shared.settings.detekt")

group = "io.github.uilens.kmp"

publishToTestRepository()

val catalog = extensions.getByType<VersionCatalogsExtension>().named("libs")

fun version(name: String): String = catalog.findVersion(name).get().requiredVersion

kotlin {
    jvmToolchain(version("jdk").toInt())

    // Every target is on from the first module: a JVM-only API in common code fails the build at
    // once, not when the web client or a mobile agent first needs the module.
    jvm()
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        // Browser tests need a headless Chrome; the tests run under Node instead.
        browser { testTask { enabled = false } }
        nodejs()
    }
    android {
        namespace = "io.github.uilens.kmp." + project.name.removePrefix("uilens-").replace('-', '.')
        compileSdk {
            version =
                release(version("android-compileSdk").toInt()) {
                    minorApiLevel = version("android-compileSdkMinor").toInt()
                }
        }
        minSdk = version("android-minSdk").toInt()
        // Runs commonTest on the host JVM against the Android variant.
        withHostTest {}
    }
    iosArm64()
    iosSimulatorArm64()

    // Users compile against every module, so nothing becomes public by accident.
    explicitApi()

    compilerOptions {
        allWarningsAsErrors.set(true)
    }

    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
