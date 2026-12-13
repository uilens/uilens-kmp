package io.github.uilens.kmp.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** What the stories of one file share: where they sit in the catalog and their common tags. */
@Serializable
public data class StoriesMeta(
    val title: TitlePath,
    val tags: List<String> = emptyList(),
) {
    init {
        requireTags(tags)
    }
}

/**
 * One story as the catalog lists it, without running it.
 *
 * [id] is written to the index so that other tools can read it, and it is checked on the way
 * in: an entry whose id does not follow from its [title] and [name] is rejected.
 *
 * [viewport] is the screen the story is laid out on; null for a component, which takes the
 * room the catalog gives it.
 */
@Serializable
public data class StoryEntry(
    val title: TitlePath,
    val name: String,
    val tags: List<String> = emptyList(),
    val state: StoryState = StoryState.Default,
    val args: List<ArgSpec> = emptyList(),
    val id: StoryId = StoryId.of(title, name),
    val viewport: Viewport? = null,
) {
    init {
        require(id == StoryId.of(title, name)) {
            "Story id \"$id\" does not match \"${StoryId.of(title, name)}\", derived from its title and name"
        }
        requireTags(tags)
        val names = args.map { it.name }
        require(names.toSet().size == names.size) { "Story \"$id\" declares an arg twice: $names" }
    }

    public constructor(
        meta: StoriesMeta,
        name: String,
        tags: List<String> = emptyList(),
        state: StoryState = StoryState.Default,
        args: List<ArgSpec> = emptyList(),
        viewport: Viewport? = null,
    ) : this(meta.title, name, (meta.tags + tags).distinct(), state, args, viewport = viewport)
}

/** Describes every story of a project. The catalog builds its sidebar and search from this. */
@Serializable
public data class StoryIndex(
    val stories: List<StoryEntry>,
    val schemaVersion: Int = SCHEMA_VERSION,
) {
    init {
        if (schemaVersion != SCHEMA_VERSION) throw UnsupportedSchemaVersionException(schemaVersion)
        val repeated =
            stories
                .groupingBy { it.id }
                .eachCount()
                .filterValues { it > 1 }
                .keys
        require(repeated.isEmpty()) { "Story ids repeat: $repeated" }
    }

    /** The index as JSON, with stable formatting so that a stored index diffs line by line. */
    public fun encode(): String = json.encodeToString(serializer(), this)

    public companion object {
        /** The version of the JSON layout this build writes, and the only one it reads. */
        public const val SCHEMA_VERSION: Int = 1

        private val json =
            Json {
                encodeDefaults = true
                prettyPrint = true
            }

        /**
         * Reads an index written by [encode].
         *
         * @throws UnsupportedSchemaVersionException when the text names another schema version,
         * or none.
         * @throws IllegalArgumentException when the text is not a valid index.
         */
        public fun decode(text: String): StoryIndex {
            // The version is read on its own first: the rest of another version's layout need
            // not parse at all, and that must not hide which version it was.
            val root = requireNotNull(json.parseToJsonElement(text) as? JsonObject) { "A story index is a JSON object" }
            val version = (root["schemaVersion"] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
            if (version != SCHEMA_VERSION) throw UnsupportedSchemaVersionException(version)
            return json.decodeFromJsonElement(serializer(), root)
        }
    }
}

/** The index was written with a schema version this build does not read. */
public class UnsupportedSchemaVersionException(
    /** The version the index names; null when it names none. */
    public val found: Int?,
) : IllegalArgumentException(
        "Story index schema version ${found ?: "is missing"}; this build reads version ${StoryIndex.SCHEMA_VERSION} only",
    )

private fun requireTags(tags: List<String>) {
    require(tags.none { it.isBlank() }) { "A tag must not be blank: $tags" }
}
