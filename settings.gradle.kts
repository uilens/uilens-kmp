pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
    // Shared builds live in the workspace's packages/. Every ancestor is searched, so the build works
    // from the main checkout and from a worktree nested deeper (e.g. .rtok/worktrees/); an env variable
    // points elsewhere (CI checks out pyrlyn/packages and sets it). Defined here because
    // pluginManagement cannot see the rest of the script.
    fun sharedBuild(name: String, env: String): String =
        System.getenv(env)?.let { settingsDir.resolve(it).path }
            ?: generateSequence(settingsDir.parentFile) { it.parentFile }
                .map { it.resolve("packages/$name") }
                .firstOrNull { it.isDirectory }
                ?.path
            ?: error("packages/$name not found above $settingsDir; set $env")

    // Shared build settings (repositories, ktlint, detekt).
    val sharedSettings = sharedBuild("shared-settings", "SHARED_SETTINGS_DIR")
    includeBuild(sharedSettings)
    includeBuild("$sharedSettings/settings-plugin")
}

plugins {
    id("shared.settings")
}

rootProject.name = "uilens-kmp"

// Modules are named uilens-<role>.
include(":uilens-annotations")
include(":uilens-core")
include(":uilens-desktop")
include(":uilens-gradle-plugin")
include(":uilens-junit")
include(":uilens-ksp")
include(":uilens-ksp:fixture")
include(":uilens-manager")
include(":uilens-runtime")
