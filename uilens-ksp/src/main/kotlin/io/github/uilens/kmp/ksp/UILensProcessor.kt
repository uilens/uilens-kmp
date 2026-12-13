package io.github.uilens.kmp.ksp

import com.google.devtools.ksp.getDeclaredProperties
import com.google.devtools.ksp.getVisibility
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclarationContainer
import com.google.devtools.ksp.symbol.KSFile
import com.google.devtools.ksp.symbol.KSNode
import com.google.devtools.ksp.symbol.KSPropertyDeclaration
import com.google.devtools.ksp.symbol.Visibility
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.ksp.toClassName
import io.github.uilens.kmp.core.StoriesMeta
import io.github.uilens.kmp.core.StoryId
import io.github.uilens.kmp.core.TitlePath

private const val STORIES = "io.github.uilens.kmp.annotations.UILensStories"
private const val IGNORE = "io.github.uilens.kmp.annotations.UILensIgnore"
private const val META = "io.github.uilens.kmp.runtime.Meta"
private const val STORY = "io.github.uilens.kmp.runtime.Story"

/** A stories object as the registry needs it. */
internal class StoriesObject(
    val name: ClassName,
    val title: String,
    val tags: List<String>,
    val stories: List<String>,
    val ignored: List<String>,
    val file: KSFile?,
)

internal class UILensProcessor(
    private val codeGenerator: CodeGenerator,
    private val logger: KSPLogger,
    private val registry: String,
) : SymbolProcessor {
    private var generated = false
    private var failed = false

    override fun process(resolver: Resolver): List<KSAnnotated> {
        // User sources are all there in the first round; the registry is written once.
        if (!generated) {
            generated = true
            generate(resolver)
        }
        return emptyList()
    }

    private fun generate(resolver: Resolver) {
        val registryName = registryName() ?: return
        val objects =
            resolver
                .getNewFiles()
                .flatMap { it.classes() }
                .filterNot { it.has(IGNORE) }
                .mapNotNull { storiesObject(it) }
                // KSP gives the files in no promised order. Left as it comes, the registry, and the
                // index made from it, would differ from one machine to the next.
                .sortedWith(compareBy({ it.title }, { it.name.canonicalName }))
                .toList()
        reportRepeatedIds(objects)
        if (!failed) writeRegistry(codeGenerator, registryName, objects)
    }

    private fun fail(
        message: String,
        symbol: KSNode? = null,
    ) {
        failed = true
        logger.error(message, symbol)
    }

    /** The declaration as the registry lists it; null when it is not a stories object or is a faulty one. */
    private fun storiesObject(declaration: KSClassDeclaration): StoriesObject? {
        val annotation =
            declaration.annotations.firstOrNull {
                it.annotationType
                    .resolve()
                    .declaration.qualifiedName
                    ?.asString() == STORIES
            }
        val (listed, ignored) = declaration.storyProperties().partition { !it.has(IGNORE) }
        val problem = if (annotation == null) null else declaration.problem()
        return when {
            annotation == null -> {
                // Without the annotation the object has no place in the catalog, and its stories
                // would silently not appear.
                listed.forEach {
                    fail(
                        "Story \"${it.simpleName.asString()}\" is declared in ${declaration.label()}, which is not annotated " +
                            "with @UILensStories. Annotate it, or mark it with @UILensIgnore.",
                        it,
                    )
                }
                null
            }

            problem != null -> {
                fail(problem, declaration)
                null
            }

            else -> {
                StoriesObject(
                    declaration.toClassName(),
                    annotation.arguments.first { it.name?.asString() == "title" }.value as String,
                    (annotation.arguments.first { it.name?.asString() == "tags" }.value as List<*>).map { it as String },
                    listed.map { it.simpleName.asString() },
                    ignored.map { it.simpleName.asString() },
                    declaration.containingFile,
                )
            }
        }
    }

    private fun registryName(): ClassName? {
        val parts = registry.split('.')
        val valid = parts.size > 1 && parts.all { part -> part.isNotEmpty() && part.all { it.isLetterOrDigit() || it == '_' } }
        if (!valid) {
            fail(
                "The option ${UILensProcessorProvider.REGISTRY_OPTION} must be a package and an object name such as " +
                    "${UILensProcessorProvider.DEFAULT_REGISTRY}, not \"$registry\".",
            )
            return null
        }
        return ClassName(parts.dropLast(1).joinToString("."), parts.last())
    }

    /** Why the annotated declaration cannot be listed, or null when it can. */
    private fun KSClassDeclaration.problem(): String? =
        when {
            classKind != ClassKind.OBJECT -> {
                "@UILensStories is for objects; ${label()} is not an object."
            }

            superTypes.none {
                it
                    .resolve()
                    .declaration.qualifiedName
                    ?.asString() == META
            } -> {
                "${label()} is annotated with @UILensStories but does not extend Meta."
            }

            generateSequence(this) { it.parentDeclaration as? KSClassDeclaration }.any {
                it.getVisibility() != Visibility.PUBLIC && it.getVisibility() != Visibility.INTERNAL
            } -> {
                "${label()} must be public or internal, so that the generated registry can refer to it."
            }

            else -> {
                null
            }
        }

    private fun title(stories: StoriesObject): TitlePath? =
        try {
            TitlePath.parse(stories.title)
        } catch (invalid: IllegalArgumentException) {
            fail("${stories.name.canonicalName}: the title \"${stories.title}\" is not valid: ${invalid.message}")
            null
        }

    private fun metadata(stories: StoriesObject): StoriesMeta? {
        val title = title(stories) ?: return null
        return try {
            StoriesMeta(title, stories.tags)
        } catch (invalid: IllegalArgumentException) {
            fail("${stories.name.canonicalName}: ${invalid.message}")
            null
        }
    }

    /** Two stories with one id would shadow each other in links, goldens and the registry. */
    private fun reportRepeatedIds(objects: List<StoriesObject>) {
        val owners = mutableMapOf<StoryId, MutableList<String>>()
        for (stories in objects) {
            val title = metadata(stories)?.title ?: continue
            for (story in stories.stories) {
                val owner = "${stories.name.canonicalName}.$story"
                try {
                    owners.getOrPut(StoryId.of(title, story)) { mutableListOf() } += owner
                } catch (invalid: IllegalArgumentException) {
                    fail("$owner: ${invalid.message}")
                }
            }
        }
        for ((id, stories) in owners.filterValues { it.size > 1 }) {
            fail("The story id \"$id\" is used by ${stories.joinToString(" and ")}. Change a title or a story name.")
        }
    }
}

private fun KSDeclarationContainer.classes(): Sequence<KSClassDeclaration> =
    declarations.filterIsInstance<KSClassDeclaration>().flatMap { sequenceOf(it) + it.classes() }

/** Properties declared with `by story { }`. The type is resolved only for delegated properties. */
private fun KSClassDeclaration.storyProperties(): List<KSPropertyDeclaration> =
    getDeclaredProperties()
        .filter {
            it.isDelegated() && it.type
                .resolve()
                .declaration.qualifiedName
                ?.asString() == STORY
        }.toList()

private fun KSAnnotated.has(annotation: String): Boolean =
    annotations.any {
        it.annotationType
            .resolve()
            .declaration.qualifiedName
            ?.asString() == annotation
    }

private fun KSClassDeclaration.label(): String = qualifiedName?.asString() ?: simpleName.asString()
