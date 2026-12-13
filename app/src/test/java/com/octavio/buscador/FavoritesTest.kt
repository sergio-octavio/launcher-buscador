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

    @Test fun uninstalledFavoritesFreeTheirSlotWhenEditing() {
        val full = listOf("p.1/M", "p.2/M", "p.3/M", "p.4/M", "gone/X")
        val installed = setOf("p.1/M", "p.2/M", "p.3/M", "p.4/M", "p.6/M")
        assertEquals(listOf("p.1/M", "p.2/M", "p.3/M", "p.4/M", "p.6/M"), editFavorites(full, "p.6/M", installed))
    }
}
