import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    id("uilens.jvm-library")
    `java-gradle-plugin`
}

kotlin {
    compilerOptions {
        // A plugin runs on the Kotlin library that Gradle carries, which is older than the one
        // this build compiles with.
        apiVersion.set(KotlinVersion.KOTLIN_2_4)
        languageVersion.set(KotlinVersion.KOTLIN_2_4)
    }
}

// The plugins a fixture project applies next to UILens KMP. TestKit loads them with the plugin under
// test, as one `plugins` block does in a real build, so the fixture names them without a version.
val testPlugins = configurations.create("testPlugins")

// What the fixture projects resolve from the test repository; the tests run again when it changes.
val fixtureLibraries =
    configurations.create("fixtureLibraries") {
        isCanBeConsumed = false
    }

dependencies {
    // The project that applies UILens KMP brings its own Kotlin plugin; only its API is needed here.
    compileOnly(libs.kotlin.gradle.plugin)
    implementation(libs.ksp.gradle.plugin)
    // The task type `uilensRun` starts the stories with. The plugin itself reaches the build
    // with the Compose plugin of the project that applies UILens KMP.
    compileOnly(libs.hot.reload.gradle.plugin)

    testImplementation(gradleTestKit())
    // To read the index a fixture build writes.
    testImplementation(project(":uilens-core"))
    testPlugins(libs.kotlin.gradle.plugin)
    testPlugins(libs.kotlin.compose.plugin)
    testPlugins(libs.compose.gradle.plugin)
    fixtureLibraries(project(":uilens-runtime"))
    fixtureLibraries(project(":uilens-ksp"))
    fixtureLibraries(project(":uilens-desktop"))
    fixtureLibraries(project(":uilens-junit"))
}

gradlePlugin {
    plugins {
        create("uilens") {
            id = "io.github.uilens.kmp"
            implementationClass = "io.github.uilens.kmp.gradle.UILensPlugin"
        }
    }
}

// The plugin adds the UILens KMP libraries of its own version to the project that applies it.
tasks.processResources {
    val version = project.version.toString()
    inputs.property("version", version)
    filesMatching("io/github/uilens/kmp/gradle/uilens.properties") {
        expand("version" to version)
    }
}

tasks.pluginUnderTestMetadata {
    pluginClasspath.from(testPlugins)
}

tasks.test {
    val modules = listOf(":uilens-annotations", ":uilens-core", ":uilens-manager", ":uilens-runtime")
    dependsOn(modules.map { "$it:publishJvmPublicationToTestRepository" })
    dependsOn(modules.map { "$it:publishKotlinMultiplatformPublicationToTestRepository" })
    dependsOn(
        ":uilens-ksp:publishMavenPublicationToTestRepository",
        ":uilens-desktop:publishMavenPublicationToTestRepository",
        ":uilens-junit:publishMavenPublicationToTestRepository",
    )
    inputs.files(fixtureLibraries).withPropertyName("fixtureLibraries").withNormalizer(ClasspathNormalizer::class)
    systemProperty("uilens.testRepository", rootDir.resolve("build/test-repo").path)
    systemProperty("uilens.composeVersion", libs.versions.compose.get())

    // The end-to-end tests take the plugin itself from the repository too, as a user's build does.
    dependsOn("publishPluginMavenPublicationToTestRepository", "publishUilensPluginMarkerMavenPublicationToTestRepository")
    systemProperty("uilens.version", version.toString())
    systemProperty("uilens.kotlinVersion", libs.versions.kotlin.get())
    // Compose Hot Reload builds with the wrapper script of the build it runs in; a project that a
    // test makes has none and borrows this one.
    systemProperty("uilens.wrapper", rootDir.resolve("gradlew").path)
    // The home of a JetBrains Runtime, which hot reload needs. Without one its test is skipped,
    // and fails in CI.
    providers
        .gradleProperty("uilens.jbr")
        .orElse(providers.environmentVariable("UILENS_JBR"))
        .orNull
        ?.let { systemProperty("uilens.jbr", it) }
}
