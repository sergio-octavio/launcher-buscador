package com.octavio.buscador

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * Unit tests for [filterApps] and [AppEntry]: matching rules and result order.
 *
 * Labels are Spanish on purpose ("Cámara", "Calculadora") because accent-insensitive
 * matching is the main thing being verified.
 */
class AppSearchTest {
    private val camara = AppEntry("Cámara", "com.android.camera", "Camera")
    private val calc = AppEntry("Calculadora", "com.miui.calculator", "Calc")
    private val gcam = AppEntry("Google Cámara", "com.google.camera", "Main")
    private val notas = AppEntry("Notas", "com.miui.notes", "Notes")
    private val notas2 = AppEntry("Notas", "com.other.notes", "Main")
    private val all = listOf(notas, gcam, calc, camara, notas2)

    @Test fun emptyQueryReturnsAllSortedByLabel() =
        assertEquals(
            listOf("Calculadora", "Cámara", "Google Cámara", "Notas", "Notas"),
            filterApps(all, "").map { it.label },
        )

    @Test fun ignoresCaseAccentsAndSurroundingSpaces() =
        assertEquals(listOf(camara, gcam), filterApps(all, "  CAMARA "))

    @Test fun prefixMatchesBeforeWordStartBeforeContains() =
        assertEquals(listOf(camara, gcam), filterApps(all, "cam"))

    @Test fun containsMatchesComeLast() =
        assertEquals(listOf(calc), filterApps(all, "culad"))

    @Test fun noMatchesReturnsEmpty() =
        assertEquals(emptyList<AppEntry>(), filterApps(all, "zzz"))

    @Test fun sameLabelAppsAreBothKept() =
        assertEquals(2, filterApps(all, "notas").size)

    @Test fun distinctKeysForSameLabel() =
        assertNotEquals(notas.key, notas2.key)
}
