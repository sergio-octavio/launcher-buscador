package com.octavio.buscador

import android.content.Context

/** Maximum number of favorite apps. Kept small so favorites fit on screen above the keyboard. */
const val MAX_FAVORITES = 5

/**
 * Toggles [key] in the favorites list.
 *
 * - If [key] is already a favorite, it is removed.
 * - Otherwise it is appended at the end, but only while there are fewer than [MAX_FAVORITES].
 * - When the list is full, the list is returned unchanged (the caller tells the user why).
 */
fun toggleFavorite(current: List<String>, key: String): List<String> = when {
    key in current -> current - key
    current.size < MAX_FAVORITES -> current + key
    else -> current
}

/**
 * Applies a favorite toggle made by the user.
 *
 * Favorites are stored by key, so an app that has since been uninstalled (or whose launcher
 * activity was renamed by an update) would keep occupying one of the [MAX_FAVORITES] slots
 * while being invisible, and the user could never remove it. To avoid that, keys that are not
 * in [installedKeys] are dropped *before* the limit is checked.
 *
 * Pruning only happens on an explicit edit, not on load, so a favorite whose app is
 * temporarily unavailable (disabled, on an unmounted SD card…) comes back when the app does.
 */
fun editFavorites(current: List<String>, key: String, installedKeys: Set<String>): List<String> =
    toggleFavorite(current.filter { it in installedKeys }, key)

/**
 * Turns stored favorite [keys] into apps, keeping the saved order and silently skipping
 * keys whose app is not in [installed].
 */
fun resolveFavorites(keys: List<String>, installed: List<AppEntry>): List<AppEntry> {
    val byKey = installed.associateBy { it.key }
    return keys.mapNotNull { byKey[it] }
}

/**
 * Moves favorites to the top of [results] when the user has not typed anything yet.
 *
 * With an empty [query] the user sees their favorites first (in their saved order) followed by
 * every other app. As soon as they type, [results] is returned untouched so relevance ranking
 * from [filterApps] wins.
 */
fun favoritesFirst(results: List<AppEntry>, favoriteKeys: List<String>, query: String): List<AppEntry> {
    if (normalize(query).isNotEmpty()) return results
    val favorites = resolveFavorites(favoriteKeys, results)
    val favoriteSet = favorites.mapTo(HashSet()) { it.key }
    return favorites + results.filter { it.key !in favoriteSet }
}

/**
 * Persists favorite keys in the app's private [android.content.SharedPreferences].
 *
 * Keys are stored as a single newline-separated string under `favorites` in the `buscador`
 * preferences file. Newlines cannot appear in package or class names, so no escaping is needed.
 */
class FavoritesStore(context: Context) {
    private val prefs = context.getSharedPreferences("buscador", Context.MODE_PRIVATE)

    /** Returns the saved keys in order, or an empty list if nothing was saved yet. */
    fun load(): List<String> =
        prefs.getString("favorites", null)?.split('\n')?.filter { it.isNotEmpty() } ?: emptyList()

    /** Saves [keys] asynchronously (the in-memory state is already up to date). */
    fun save(keys: List<String>) {
        prefs.edit().putString("favorites", keys.joinToString("\n")).apply()
    }
}
