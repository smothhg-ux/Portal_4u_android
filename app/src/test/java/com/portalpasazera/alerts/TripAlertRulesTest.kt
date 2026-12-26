package com.portalpasazera.alerts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TripAlertRulesTest {
    @Test fun cancellationSupersedesDepartureAndPlatformChanges() {
        assertEquals(listOf("cancelled"),TripAlertRules.events(0,15,"1","2",8,true).map { it.key })
    }
    @Test fun thresholdAndPlatformChange() {
        val events = TripAlertRules.events(3, 8, "2", "4", 15)
        assertEquals(listOf("delay:8", "platform:4", "departure"), events.map { it.key })
    }

    @Test fun noEventsForSmallChangesOrMissingData() {
        assertTrue(TripAlertRules.events(3, 7, "", "4", null).isEmpty())
        assertTrue(TripAlertRules.events(8, 8, "4", "4", -1).isEmpty())
    }
}
