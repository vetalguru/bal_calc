package org.vetalguru.balcalc

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChronographStatsTest {
    @Test
    fun meanSampleSdAndSpread() {
        val s = ChronographStats.of(listOf(800.0, 810.0, 790.0))!!
        assertEquals(3, s.count)
        assertEquals(800.0, s.mean, 1e-9)
        assertEquals(10.0, s.sd, 1e-9) // n - 1: sqrt(200 / 2)
        assertEquals(20.0, s.es, 1e-9)
        assertEquals(0.0, ChronographStats.of(listOf(800.0))!!.sd) // one shot: no spread
        assertNull(ChronographStats.of(emptyList()))
    }
}
