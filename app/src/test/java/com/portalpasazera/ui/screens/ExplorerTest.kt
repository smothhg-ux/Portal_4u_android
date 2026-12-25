package com.portalpasazera.ui.screens

import com.portalpasazera.data.MapPoint
import org.junit.Assert.*
import org.junit.Test

class ExplorerTest {
    private val a=MapPoint(50.0,18.0)
    private val b=MapPoint(52.0,20.0)

    @Test fun plkCoordinatesRoundTrip() {
        val point=geographic(mercatorX(21.0122),mercatorY(52.2297))
        assertEquals(52.2297,point.lat,1e-7)
        assertEquals(21.0122,point.lon,1e-7)
    }

    @Test fun replayUsesTenSecondSamples() {
        assertEquals(a,interpolate(listOf(a,b),0f))
        assertEquals(MapPoint(51.0,19.0),interpolate(listOf(a,b),5f))
        assertEquals(b,interpolate(listOf(a,b),10f))
    }

    @Test fun replayDoesNotBridgeMissingFrames() {
        assertNull(interpolate(emptyList(),0f))
        assertNull(interpolate(listOf(a,b),-1f))
        assertNull(interpolate(listOf(a,b),20f))
        assertNull(interpolate(listOf(a,b),Float.NaN))
    }

    @Test fun pointInRegionWorksWithEitherWinding() {
        val box=listOf(a,MapPoint(52.0,18.0),b,MapPoint(50.0,20.0))
        for (ring in listOf(box,box.reversed())) {
            assertTrue(inside(MapPoint(51.0,19.0),ring))
            assertFalse(inside(MapPoint(51.0,21.0),ring))
            assertFalse(inside(MapPoint(19.0,51.0),ring))
        }
    }

    @Test fun concaveBoundaryExcludesInlet() {
        val ring=listOf(a,MapPoint(52.0,18.0),MapPoint(51.0,19.0),b,MapPoint(50.0,20.0))
        assertFalse(inside(MapPoint(51.5,19.0),ring))
        assertTrue(inside(MapPoint(50.5,19.0),ring))
        assertFalse(inside(a,emptyList()))
    }
}