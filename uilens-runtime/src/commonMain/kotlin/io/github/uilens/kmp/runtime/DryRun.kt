package io.github.uilens.kmp.runtime

import androidx.compose.runtime.Applier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionContext
import androidx.compose.runtime.ControlledComposition
import androidx.compose.runtime.snapshots.Snapshot

/**
 * Composes [content] without showing it, and returns what it threw, or null.
 *
 * Compose has no way to catch an exception inside a composition and carry on: the exception
 * leaves the recomposer in an error state that it keeps for good, and every composition under
 * it stops updating. So a story is composed here first, in a composition of its own that no
 * recomposer drives and whose changes are thrown away. Nothing is emitted and no effect starts;
 * only the composable bodies and their `remember` initialisers run.
 *
 * @param parent a context no composition is shown under; it only gives the composition a place
 * to hang from.
 */
internal fun failureOf(
    parent: CompositionContext,
    content: @Composable () -> Unit,
): Throwable? {
    val composition = ControlledComposition(DiscardingApplier, parent)
    return try {
        // Without this the caller would be subscribed to every state the story reads.
        Snapshot.withoutReadObservation { composition.composeContent(content) }
        null
    } catch (failure: AssertionError) {
        // Failed assertions belong to the story. Other Errors can signal a broken runtime.
        failure
    } catch (
        @Suppress("TooGenericExceptionCaught") failure: Exception,
    ) {
        failure
    } finally {
        composition.abandonChanges()
        composition.dispose()
    }
}

/** The changes of a dry run are never applied, so this is never asked to build anything. */
private object DiscardingApplier : Applier<Any?> {
    override val current: Any? get() = null

    override fun down(node: Any?) = Unit

    override fun up() = Unit

    override fun insertTopDown(
        index: Int,
        instance: Any?,
    ) = Unit

    override fun insertBottomUp(
        index: Int,
        instance: Any?,
    ) = Unit

    override fun remove(
        index: Int,
        count: Int,
    ) = Unit

    override fun move(
        from: Int,
        to: Int,
        count: Int,
    ) = Unit

    override fun clear() = Unit
}
