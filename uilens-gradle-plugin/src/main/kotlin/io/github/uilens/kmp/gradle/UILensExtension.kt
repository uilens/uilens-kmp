package io.github.uilens.kmp.gradle

import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property

/** The `uilens { }` block of a project that applies the plugin. */
public abstract class UILensExtension {
    /**
     * The package and name of the object UILens KMP generates with every story of the project.
     * Give each module its own when several modules of one app have stories.
     */
    public abstract val registry: Property<String>

    /** The file `uilensIndex` writes. */
    public abstract val indexFile: RegularFileProperty

    internal companion object {
        const val NAME = "uilens"
        const val DEFAULT_REGISTRY = "uilens.generated.UILensRegistry"
        const val DEFAULT_INDEX = "uilens/index.json"
    }
}
