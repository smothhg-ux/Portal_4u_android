package com.portalpasazera.ui.screens

import com.portalpasazera.data.MapPoint
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class SectionSpeedTest {
    private val t = Instant.parse("2026-12-24T23:30:00Z")
    private val path = listOf(MapPoint(0.0, 0.0), MapPoint(0.0, 0.5), MapPoint(0.5, 0.5))

    @Test fun followsTrackThroughMidnight() {
        assertEquals(111, sectionSpeedKmh(path, t, t.plusSeconds(3600)))
        assertEquals(56, sectionSpeedKmh(path, t, t.plusSeconds(7200)))
    }

    @Test fun suppressesInvalidEstimates() {
        assertNull(sectionSpeedKmh(path, t, t))
        assertNull(sectionSpeedKmh(path, t, t.minusSeconds(1)))
        assertNull(sectionSpeedKmh(path, t, t.plusSeconds(1)))
        assertNull(sectionSpeedKmh(path.take(1), t, t.plusSeconds(60)))
        assertNull(sectionSpeedKmh(listOf(path.first(), path.first()), t, t.plusSeconds(60)))
    }
}
