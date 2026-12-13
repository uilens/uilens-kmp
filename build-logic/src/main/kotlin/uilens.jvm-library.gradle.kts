// A library that runs on the JVM only: build tooling such as the KSP processor.
plugins {
    id("org.jetbrains.kotlin.jvm")
}

pluginManager.apply("shared.settings.ktlint")
pluginManager.apply("shared.settings.detekt")

group = "io.github.uilens.kmp"

publishToTestRepository()

val catalog = extensions.getByType<VersionCatalogsExtension>().named("libs")

kotlin {
    jvmToolchain(
        catalog
            .findVersion("jdk")
            .get()
            .requiredVersion
            .toInt(),
    )
    explicitApi()
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
}

dependencies {
    "testImplementation"(kotlin("test"))
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
