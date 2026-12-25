package com.portalpasazera.ui

import org.junit.Assert.*
import org.junit.Test

class PortalHapticsTest {
    @Test fun offAndInvalidLevelsAreSilent() {
        assertNull(touchPulse("0", true))
        assertNull(touchPulse("invalid", true))
    }

    @Test fun respectsSystemPreference() {
        for (level in listOf("1", "2")) assertNull(touchPulse(level, false))
    }

    @Test fun strongIsLongerEvenWithoutAmplitudeControl() {
        val light = requireNotNull(touchPulse("1", true))
        val strong = requireNotNull(touchPulse("2", true))
        assertTrue(light.durationMs in 1L until strong.durationMs)
        assertTrue(light.amplitude in 1 until strong.amplitude)
        assertTrue(strong.amplitude <= 255)
    }
}
