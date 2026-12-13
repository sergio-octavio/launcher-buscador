package com.octavio.buscador

import android.content.Context

const val MAX_FAVORITES = 5

/** Quita [key] si ya es favorito; si no, lo añade al final mientras quepa. */
fun toggleFavorite(current: List<String>, key: String): List<String> = when {
    key in current -> current - key
    current.size < MAX_FAVORITES -> current + key
    else -> current
}

/**
 * Cambio de favorito hecho por el usuario: antes de aplicar el límite se descartan
 * las claves de apps que ya no están instaladas, para que no ocupen hueco.
 */
fun editFavorites(current: List<String>, key: String, installedKeys: Set<String>): List<String> =
    toggleFavorite(current.filter { it in installedKeys }, key)

/** Las apps favoritas en el orden guardado, omitiendo las que ya no están instaladas. */
fun resolveFavorites(keys: List<String>, installed: List<AppEntry>): List<AppEntry> {
    val byKey = installed.associateBy { it.key }
    return keys.mapNotNull { byKey[it] }
}

/** Con la búsqueda vacía, los favoritos van primero (en su orden) y después el resto. */
fun favoritesFirst(results: List<AppEntry>, favoriteKeys: List<String>, query: String): List<AppEntry> {
    if (normalize(query).isNotEmpty()) return results
    val favorites = resolveFavorites(favoriteKeys, results)
    val favoriteSet = favorites.mapTo(HashSet()) { it.key }
    return favorites + results.filter { it.key !in favoriteSet }
}

/** Guarda las claves de los favoritos en SharedPreferences. */
class FavoritesStore(context: Context) {
    private val prefs = context.getSharedPreferences("buscador", Context.MODE_PRIVATE)

    fun load(): List<String> =
        prefs.getString("favorites", null)?.split('\n')?.filter { it.isNotEmpty() } ?: emptyList()

    fun save(keys: List<String>) {
        prefs.edit().putString("favorites", keys.joinToString("\n")).apply()
    }
}
