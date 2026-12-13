// A build of its own that uses UILens KMP the way a project outside this repository would. The only
// difference is where UILens KMP comes from: the repository is included as a build, so the plugin
// and the libraries are built from source instead of downloaded.
pluginManagement {
    includeBuild("../..")
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
    }
    // The sample builds with the versions UILens KMP itself is built with.
    versionCatalogs {
        create("libs") {
            from(files("../../gradle/libs.versions.toml"))
        }
    }
}

// Once more, outside pluginManagement: the first one resolves the plugin, this one the libraries
// the plugin adds (io.github.uilens.kmp:uilens-runtime and the others).
includeBuild("../..")

rootProject.name = "design-system"
