package com.octavio.buscador

import org.junit.Assert.assertEquals
import org.junit.Test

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
}
