package com.octavio.buscador

import java.text.Normalizer

/**
 * One launchable app as shown in the search list.
 *
 * An app can expose more than one launcher activity (and two different apps can share a
 * label), so an entry is identified by its component, not by its label.
 *
 * @property label the user-visible name, as the launcher shows it (e.g. "Cámara").
 * @property packageName the app's package, e.g. `com.android.camera`.
 * @property activityName the fully qualified class of the launcher activity.
 */
data class AppEntry(val label: String, val packageName: String, val activityName: String) {
    /**
     * Stable identifier in the form `package/activity`.
     *
     * Used as the list key in the UI and as the value persisted for favorites, so it must not
     * depend on the label (labels change with the system language).
     */
    val key: String get() = "$packageName/$activityName"
}

/** Matches combining marks (the accents left over after NFD decomposition). */
private val diacritics = Regex("\\p{Mn}+")

/**
 * Normalizes text for accent- and case-insensitive matching.
 *
 * Steps: trim surrounding whitespace, lowercase (locale-invariant, so Turkish dotted/dotless
 * "i" does not break matching), decompose with Unicode NFD and strip the combining marks.
 *
 * Example: `normalize("  Cámara ")` returns `"camara"`.
 */
fun normalize(text: String): String =
    Normalizer.normalize(text.trim().lowercase(), Normalizer.Form.NFD).replace(diacritics, "")

/**
 * Returns the apps whose label matches [query], best matches first.
 *
 * Matching ignores case, accents and surrounding spaces (see [normalize]). Results are ranked:
 * 1. the label **starts with** the query ("cam" → "Cámara");
 * 2. a **word** in the label starts with the query ("cam" → "Google Cámara");
 * 3. the label merely **contains** the query ("culad" → "Calculadora").
 *
 * Inside each rank, apps are sorted alphabetically by normalized label and then by [AppEntry.key],
 * so the order is deterministic even for apps that share a label. An empty (or blank) query
 * returns every app in that alphabetical order.
 *
 * This function is pure (no Android dependencies), which keeps it fast to unit test.
 */
fun filterApps(apps: List<AppEntry>, query: String): List<AppEntry> {
    val q = normalize(query)
    return apps
        .map { app -> app to normalize(app.label) }
        .mapNotNull { (app, label) -> rank(label, q)?.let { Triple(it, label, app) } }
        .sortedWith(compareBy({ it.first }, { it.second }, { it.third.key }))
        .map { it.third }
}

/**
 * Relevance rank of a normalized [label] for a normalized [query]: lower is better,
 * `null` means "does not match at all".
 */
private fun rank(label: String, query: String): Int? = when {
    query.isEmpty() || label.startsWith(query) -> 0
    label.split(' ').any { it.startsWith(query) } -> 1
    label.contains(query) -> 2
    else -> null
}
