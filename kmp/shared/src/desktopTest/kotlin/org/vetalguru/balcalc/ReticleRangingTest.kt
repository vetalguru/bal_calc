package org.vetalguru.balcalc

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Range and size from the reticle: the mil rule, MOA, yards and inches, a second-plane reticle. */
class ReticleRangingTest {
    @Test
    fun aMilIsAMetreAtAThousand() {
        assertEquals(500.0, rangeFromReticle(0.5, 1.0, "mrad")!!, 1e-9)
        assertEquals(625.0, rangeFromReticle(0.5, 0.8, "mrad")!!, 1e-9)
        assertEquals(0.5, sizeFromReticle(1000.0, 0.5, "mrad")!!, 1e-9)
        assertNull(rangeFromReticle(0.5, 0.0, "mrad")) // nothing read yet
        assertNull(sizeFromReticle(0.0, 1.0, "mrad"))
    }

    @Test
    fun moaInYardsAndInches() {
        // 18 in at 2.5 MOA: 18 x 95.5 / 2.5 = 687.5 yd (1 MOA = 1.047 in at 100 yd).
        val yd = rangeFromReticle(18 * LengthUnit.IN.metres, 2.5, "moa")!! / LengthUnit.YD.metres
        assertEquals(687.5, yd, 0.3)
        // The same thing in mrad: the range does not change with the unit read in.
        val mrad = 2.5 / GroupStats.MOA_PER_MRAD
        assertEquals(rangeFromReticle(0.4572, 2.5, "moa")!!, rangeFromReticle(0.4572, mrad, "mrad")!!, 1e-6)
    }

    @Test
    fun aSecondPlaneReticleCountsTheMagnification() {
        // True at 20x, read at 10x: a mark is twice its value, the thing half as far.
        val scale = reticleScale("sfp", currentScale = 1.0, currentMag = 20.0, mag = 10.0)
        assertEquals(2.0, scale, 1e-12)
        assertEquals(312.5, rangeFromReticle(0.5, 0.8, "mrad", scale)!!, 1e-9)
        // From what the solution says now (12x on a 20x reticle: 20/12) to 20x: true.
        assertEquals(1.0, reticleScale("sfp", 20.0 / 12.0, 12.0, 20.0), 1e-12)
        // A first-plane reticle is true at every magnification.
        assertEquals(1.0, reticleScale("ffp", 1.0, 12.0, 5.0), 1e-12)
    }
}
