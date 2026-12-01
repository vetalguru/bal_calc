package org.vetalguru.balcalc

import kotlin.math.tan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ClickCheckTest {
    @Test
    fun theTrueClickOverWhatItSays() {
        // 50 clicks of 0.1 mrad that turn 3 % more: the hits 51.5 cm apart at 100 m.
        val shift = tan(50 * 1e-4 * 1.03) * 100.0
        assertEquals(1.03, clickScale(50.0, shift, 100.0, 1e-4)!!, 1e-9)
        assertEquals(1.0, clickScale(40.0, tan(40 * 1e-4) * 91.44, 91.44, 1e-4)!!, 1e-9)
        assertNull(clickScale(0.0, 0.5, 100.0, 1e-4))
        assertNull(clickScale(50.0, 0.0, 100.0, 1e-4))
    }
}
