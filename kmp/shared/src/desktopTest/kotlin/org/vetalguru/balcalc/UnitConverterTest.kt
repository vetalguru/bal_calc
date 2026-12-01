package org.vetalguru.balcalc

import kotlin.test.Test
import kotlin.test.assertEquals

class UnitConverterTest {
    @Test
    fun anglesShootersUse() {
        val a = Quantity.ANGLE
        assertEquals(3.4377, a.convert(1.0, "mrad", "moa"), 1e-4)
        assertEquals(1.0472, a.convert(1.0, "moa", "iphy"), 1e-4) // a MOA is 1.047 in at 100 yd
        assertEquals(10.0, a.convert(1.0, "mrad", "cm100m"), 1e-9) // a mil is 10 cm at 100 m
    }

    @Test
    fun lengthSpeedMassEnergy() {
        assertEquals(1093.61, Quantity.LENGTH.convert(1000.0, "m", "yd"), 0.01)
        assertEquals(3.28084, Quantity.SPEED.convert(1.0, "mps", "fps"), 1e-5)
        assertEquals(15.4324, Quantity.MASS.convert(1.0, "g", "gr"), 1e-4)
        assertEquals(0.737562, Quantity.ENERGY.convert(1.0, "j", "ftlbf"), 1e-6)
    }

    @Test
    fun pressureAndTemperature() {
        assertEquals(760.0, Quantity.PRESSURE.convert(1013.25, "hpa", "mmhg"), 1e-9)
        assertEquals(29.92, Quantity.PRESSURE.convert(1013.25, "hpa", "inhg"), 0.005)
        assertEquals(14.696, Quantity.PRESSURE.convert(1013.25, "hpa", "psi"), 0.001)
        assertEquals(212.0, Quantity.TEMPERATURE.convert(100.0, "c", "f"), 1e-9)
        assertEquals(-40.0, Quantity.TEMPERATURE.convert(-40.0, "f", "c"), 1e-9)
        assertEquals(273.15, Quantity.TEMPERATURE.convert(0.0, "c", "k"), 1e-9)
        // There and back.
        for (q in Quantity.entries) for (u in q.units) assertEquals(12.5, q.convert(q.convert(12.5, q.units.first().key, u.key), u.key, q.units.first().key), 1e-9)
    }
}
