package io.github.yashkasera.alohomora.common

/** Repeats of one failure: same reason thrown from the same place. [latest] is the newest. */
data class ErrorGroup(
    val latest: Error,
    /** Every repeat, so opening the group can mark all of them seen. */
    val ids: List<Long>,
    val count: Int,
    val isViewed: Boolean,
    val isFatal: Boolean,
)

/**
 * Collapses a newest-first list into one entry per reason and place, keeping that order.
 * Both consoles group through this so they agree on what counts as a repeat.
 */
fun List<Error>.groupedByCause(): List<ErrorGroup> =
    groupBy { it.reason to it.place }.values.map { repeats ->
        ErrorGroup(
            latest = repeats.maxBy { it.time },
            ids = repeats.map { it.id },
            count = repeats.size,
            isViewed = repeats.all { it.isViewed },
            isFatal = repeats.any { it.isFatal },
        )
    }
