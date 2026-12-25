package io.github.jhuebel.homeshelf.ui

/** What a grid shows. */
enum class GridKind { Books, Series, Authors, Collections, CollectionBooks }

/** A place within the signed-in app. The back stack is a list of these. */
sealed interface Route {
    object Home : Route
    object Search : Route
    object Settings : Route
    object Stats : Route
    object Player : Route
    data class Detail(val itemId: String) : Route
    data class Grid(
        val kind: GridKind,
        val title: String,
        val sort: String = "media.metadata.title",
        val filter: String? = null,
        val collectionId: String? = null,
        val seriesName: String? = null,
    ) : Route
}
