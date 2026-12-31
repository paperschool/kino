package app.kino

/** A shelf of titles. [loader] runs only when the row is about to be seen. */
class Row(val title: String, var items: List<Item>? = null, val loader: () -> List<Item> = { emptyList() }) {
    var loading = false
}

private fun label(type: String) = when (type) { "movie" -> "film"; "series" -> "tv"; else -> type }

fun homeRows(addons: List<Addon>, unfinished: List<Item>, picked: Set<String> = emptySet()): List<Row> {
    val all = addons.flatMap { it.catalogs }
    val main = listOf("movie", "series").mapNotNull { t -> all.firstOrNull { it.type == t && it.browse } }
    val rows = ArrayList<Row>()
    if (unfinished.isNotEmpty()) rows += Row("Continue watching", unfinished)
    if (main.isNotEmpty()) rows += Row("Wildcard") { main.flatMap(::wildcard).shuffled().take(30) }
    all.filter { it.key in picked }.forEach { c -> rows += Row(c.name) { c.addon.catalog(c) } }
    main.forEach { c -> rows += Row("Popular ${label(c.type)}") { c.addon.catalog(c) } }
    main.forEach { c -> rows += Row("Top rated ${label(c.type)}") { topRated((0..150 step 50).flatMap { s -> if (s == 0 || c.skip) c.addon.catalog(c, skip = s) else emptyList() }) } }
    // Types without their own tab (anime, channels…) still need to be reachable.
    all.filter { it.browse && it.type != "movie" && it.type != "series" && it.key !in picked }.forEach { c -> rows += Row("${c.name} / ${label(c.type)}") { c.addon.catalog(c) } }
    return rows
}

/** A random genre, a random page. */
private fun wildcard(c: Catalog) =
    c.addon.catalog(c, genre = c.genres.randomOrNull(), skip = if (c.skip) (0..3).random() * 50 else 0)

/** No catalog is actually sorted by score, so rank the popular ones. */
fun topRated(items: List<Item>) = items.distinctBy { it.id }.filter { it.rating.toFloatOrNull() != null }
    .sortedByDescending { it.rating.toFloat() }.take(40)

/** Everything browsable of one type, then a row per genre. */
fun typeRows(addons: List<Addon>, type: String): List<Row> {
    val all = addons.flatMap { it.catalogs }.filter { it.type == type }
    val genres = all.firstOrNull { it.browse && it.genres.isNotEmpty() }
    return all.filter { it.browse }.map { c -> Row(c.name) { c.addon.catalog(c) } } +
        all.filter { it.needsGenre && it.genres.isNotEmpty() }.map { c -> Row("${c.name} ${c.genres[0]}") { c.addon.catalog(c, genre = c.genres[0]) } } +
        genres?.genres.orEmpty().map { g -> Row(g) { genres!!.addon.catalog(genres, genre = g) } }
}

fun searchRows(addons: List<Addon>, query: String) = addons.flatMap { it.catalogs }.filter { it.search }
    .map { c -> Row("${label(c.type)} / ${c.addon.name}") { c.addon.catalog(c, search = query) } }
