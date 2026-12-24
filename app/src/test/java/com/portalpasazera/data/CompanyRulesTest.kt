package com.portalpasazera.data

import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class CompanyRulesTest {
    private val station = Station("s", "Station", "City")
    private fun entry(id: String, category: TrainCategory, actual: Int): StationBoardEntry {
        val time = LocalTime.of(10, actual)
        val train = TrainService(id, id, null, category, Carrier("pkp", "PKP Intercity", "PKP"),
            station, station, LocalTime.of(10, 0), time, "")
        return StationBoardEntry(train, train.scheduledTime, time, "Station", "", false, actual,
            ServiceStatus.DELAYED, emptyList())
    }

    @Test fun groupedLimitUsesEffectiveTime() {
        val entries = listOf(entry("late", TrainCategory.IC, 20), entry("early", TrainCategory.EIP, 5))
        val result = CompanyRules.process(entries, CompanyProcessing(limitPerCompany = 1))
        assertEquals(listOf("early"), result.map { it.train.id })
    }

    @Test fun splitGroupsHaveIndependentLimits() {
        val entries = listOf(entry("a", TrainCategory.IC, 20), entry("b", TrainCategory.EIP, 5))
        val result = CompanyRules.process(entries, CompanyProcessing(splitIntercity = true, limitPerCompany = 1))
        assertEquals(listOf("b", "a"), result.map { it.train.id })
    }

    @Test fun companyFilterAppliesBeforeLimit() {
        val result = CompanyRules.process(listOf(entry("a", TrainCategory.IC, 20)),
            CompanyProcessing(visibleCompanyIds = setOf("pr"), limitPerCompany = 1))
        assertTrue(result.isEmpty())
    }
}
