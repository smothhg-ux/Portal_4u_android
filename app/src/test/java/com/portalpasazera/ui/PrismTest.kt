package com.portalpasazera.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class PrismTest {
    @Test fun currentPalettesStaySelected() {
        assertEquals(listOf("Crystal", "Obsidian", "Emerald", "Opal", "Citrine"), prisms.map { it.name })
        prisms.forEach { assertEquals(it, paletteFor(it.name)) }
    }

    @Test fun earlierChoicesUseAnAvailablePalette() {
        assertEquals("Emerald", paletteFor("Lagoon").name)
        assertEquals("Citrine", paletteFor("Golden Hour").name)
        assertEquals("Opal", paletteFor("Nebula").name)
        assertEquals("Obsidian", paletteFor("Black Diamond").name)
        assertEquals("Crystal", paletteFor("Glacier").name)
        assertEquals("Crystal", paletteFor("unknown").name)
    }
}
