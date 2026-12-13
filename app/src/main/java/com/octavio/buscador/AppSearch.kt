package com.octavio.buscador

import java.text.Normalizer

/** Una actividad lanzable instalada en el móvil. */
data class AppEntry(val label: String, val packageName: String, val activityName: String) {
    val key: String get() = "$packageName/$activityName"
}

private val diacritics = Regex("\\p{Mn}+")

/** Minúsculas, sin tildes y sin espacios alrededor: "  Cámara " -> "camara". */
fun normalize(text: String): String =
    Normalizer.normalize(text.trim().lowercase(), Normalizer.Form.NFD).replace(diacritics, "")

/**
 * Apps cuyo nombre coincide con [query], ordenadas por relevancia:
 * primero las que empiezan por la consulta, luego las que tienen una palabra que
 * empieza por ella y al final las que la contienen. Con la consulta vacía, todas.
 */
fun filterApps(apps: List<AppEntry>, query: String): List<AppEntry> {
    val q = normalize(query)
    return apps
        .map { app -> app to normalize(app.label) }
        .mapNotNull { (app, label) -> rank(label, q)?.let { Triple(it, label, app) } }
        .sortedWith(compareBy({ it.first }, { it.second }, { it.third.key }))
        .map { it.third }
}

private fun rank(label: String, query: String): Int? = when {
    query.isEmpty() || label.startsWith(query) -> 0
    label.split(' ').any { it.startsWith(query) } -> 1
    label.contains(query) -> 2
    else -> null
}
