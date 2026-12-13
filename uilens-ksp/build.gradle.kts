// The KSP processor that finds stories and generates their registry.
plugins {
    id("uilens.jvm-library")
}

dependencies {
    implementation(libs.ksp.api)
    implementation(libs.kotlinpoet.ksp)
    // Story ids and title paths are derived here exactly as the runtime derives them.
    implementation(project(":uilens-core"))

    testImplementation(libs.ksp.aa.embeddable)
    testImplementation(libs.ksp.common.deps)
    // The sources under test are resolved against these.
    testImplementation(project(":uilens-runtime"))
}

publishJavaLibrary()
