package com.portalpasazera.data

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class BoardWindowTest {
    private val now = Instant.parse("2026-07-12T22:35:10.123Z")

    @Test fun liveBoardUsesWarsawDateAndWholeSeconds() {
        assertEquals(Instant.parse("2026-07-12T22:35:10Z"),
            GtfsAdapter.boardStart(LocalDate.parse("2026-07-13"), false, now))
    }

    @Test fun earlierTodayStartsAtLocalMidnight() {
        assertEquals(Instant.parse("2026-07-12T22:00:00Z"),
            GtfsAdapter.boardStart(LocalDate.parse("2026-07-13"), true, now))
    }

    @Test fun pastWinterDateUsesItsOwnOffset() {
        assertEquals(Instant.parse("2026-01-03T23:00:00Z"),
            GtfsAdapter.boardStart(LocalDate.parse("2026-01-04"), true, now))
    }

    @Test fun tomorrowIncludesEarlyDepartures() {
        assertEquals(Instant.parse("2026-07-13T22:00:00Z"),
            GtfsAdapter.boardStart(LocalDate.parse("2026-07-14"), false, now))
    }
}
