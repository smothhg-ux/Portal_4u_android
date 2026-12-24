package com.portalpasazera.ui.screens

import com.portalpasazera.data.MapPoint
import com.portalpasazera.data.MapTrips
import com.portalpasazera.data.StopState
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class RailRadarTest {
    private val t = Instant.parse("2026-12-24T23:59:00Z")
    private val legs = listOf(t to t.plusSeconds(180), t.plusSeconds(300) to t.plusSeconds(600))

    @Test fun pastMidnight() {
        assertEquals(listOf(StopState.PASSED, StopState.NEXT, StopState.PLANNED),
            timelineStates(legs, t.plusSeconds(90)))
    }

    @Test fun dwellAndTerminus() {
        assertEquals(StopState.CURRENT, timelineStates(legs, t.plusSeconds(180))[1])
        assertEquals(StopState.NEXT, timelineStates(legs, t.plusSeconds(300))[2])
        assertTrue(timelineStates(legs, t.plusSeconds(600)).all { it == StopState.PASSED })
    }

    @Test fun repeatedStationInTravelOrder() {
        val path = listOf(0,1,2,1,0).map { MapPoint(52.0, 20.0 + it * .1) }
        assertEquals(listOf(0,1,3,4), MapTrips.routeCuts(path, listOf(path[0],path[1],path[3],path[4])))
        assertTrue(MapTrips.routeCuts(path, listOf(path[0], MapPoint(48.0,2.0), path[4])).isEmpty())
    }

    @Test fun operatorCodes() {
        assertEquals(RailInk.IC,railInk("train_PLK_IC_2027_1"))
        assertEquals(RailInk.SKM,railInk("train_PLK_SKM_2027_1"))
        assertEquals(RailInk.KM,railInk("train_PLK_KM_2027_1"))
        assertEquals(RailInk.OTHER,railInk("unknown"))
    }
}
