package com.octavio.buscador

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Unit tests for the favorites logic: the 5-item limit, handling of uninstalled apps
 * and the "favorites first" ordering of an empty search.
 */
class FavoritesTest {
    @Test fun addsWhenAbsent() =
        assertEquals(listOf("a", "b"), toggleFavorite(listOf("a"), "b"))

    @Test fun removesWhenPresent() =
        assertEquals(listOf("b"), toggleFavorite(listOf("a", "b"), "a"))

    @Test fun ignoresAddBeyondMax() =
        assertEquals(listOf("1", "2", "3", "4", "5"), toggleFavorite(listOf("1", "2", "3", "4", "5"), "6"))

    @Test fun uninstalledFavoritesAreDropped() {
        val a = AppEntry("A", "p.a", "M")
        val b = AppEntry("B", "p.b", "M")
        assertEquals(listOf(b, a), resolveFavorites(listOf(b.key, "gone/X", a.key), listOf(a, b)))
    }

    @Test fun uninstalledFavoritesFreeTheirSlotWhenEditing() {
        val full = listOf("p.1/M", "p.2/M", "p.3/M", "p.4/M", "gone/X")
        val installed = setOf("p.1/M", "p.2/M", "p.3/M", "p.4/M", "p.6/M")
        assertEquals(listOf("p.1/M", "p.2/M", "p.3/M", "p.4/M", "p.6/M"), editFavorites(full, "p.6/M", installed))
    }

    private val a = AppEntry("A", "p.a", "M")
    private val b = AppEntry("B", "p.b", "M")
    private val c = AppEntry("C", "p.c", "M")

    @Test fun favoritesComeFirstWhenQueryIsEmpty() =
        assertEquals(listOf(c, a, b), favoritesFirst(listOf(a, b, c), listOf(c.key, "gone/X", a.key), "  "))

    @Test fun favoritesDoNotReorderARealSearch() =
        assertEquals(listOf(a, b, c), favoritesFirst(listOf(a, b, c), listOf(c.key), "p"))
}
