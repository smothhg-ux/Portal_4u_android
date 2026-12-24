package com.portalpasazera.ui

import com.portalpasazera.data.*
import org.junit.Assert.*
import org.junit.Test

class BoardChoicesTest {
    private val a = Station("a", "Central", "City", latitude = 52.0, longitude = 21.0)

    @Test fun exactStationFirstAndPlatformSpacingIgnored() {
        val station = a.copy(name = "Central Park")
        val other = a.copy(id = "other", name = "North Central Park")
        val duplicate = station.copy(id = "platform", name = " CENTRAL  Park ")
        assertEquals(listOf(station, other), stationSuggestions("central park", listOf(other, station, duplicate)))
    }

    private fun entry(id: String, category: TrainCategory): StationBoardEntry {
        val time = java.time.LocalTime.NOON
        val train = TrainService(id, id, null, category, Carrier(id, id, id), a, a, time, time, "")
        return StationBoardEntry(train, time, time, "Central", "", false, 0, ServiceStatus.ON_TIME, emptyList())
    }

    @Test fun hideAllAndCarrierDuplicates() {
        val ic = entry("a", TrainCategory.IC)
        assertTrue(categoryChoices(listOf(ic, entry("b", TrainCategory.IC)), emptySet()).isEmpty())
        assertTrue(categoryChoices(listOf(ic, entry("b", TrainCategory.EIP)), emptySet()).isEmpty())
        assertEquals(setOf(TrainCategory.IC, TrainCategory.EIP),
            categoryChoices(listOf(ic, entry("a", TrainCategory.EIP)), emptySet()).toSet())
    }

    @Test fun nearbyDuplicatesOnly() {
        val b = a.copy(id = "b", latitude = 51.0)
        assertEquals(listOf(a,b), stationSuggestions("C", listOf(a,a.copy(id = "p"),b)))
    }

    @Test fun blankSearchIsEmpty() {
        assertTrue(stationSuggestions(" ", listOf(a)).isEmpty())
    }

    @Test fun selectedCategoryRemainsRemovable() {
        assertEquals(listOf(TrainCategory.IC), categoryChoices(emptyList(), setOf(TrainCategory.IC)))
    }
}
