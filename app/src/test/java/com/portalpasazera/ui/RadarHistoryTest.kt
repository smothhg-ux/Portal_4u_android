package com.portalpasazera.ui

import org.junit.Assert.*
import org.junit.Test

class RadarHistoryTest {
    @Test fun rollingWindowRejectsStaleAndInvalidSamples() {
        val records = mapOf(radarSlot(48) to "24:73", radarSlot(47) to "47:bad", radarSlot(46) to "46:-1")
        assertEquals(List<Int?>(24) { null }, radarHistory(48, records::get))
    }

    @Test fun distinguishesZeroFromMissingAndKeepsChronologicalOrder() {
        val records = mapOf(radarSlot(25) to "25:18", radarSlot(48) to "48:0")
        assertEquals(listOf(18) + List<Int?>(22) { null } + 0, radarHistory(48, records::get))
    }
}
