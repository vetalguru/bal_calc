package org.vetalguru.balcalc

/**
 * The unit converter's quantities and their units, each by its key with
 * the way to and from the quantity's base unit (the first one).
 */
class ConvUnit(val key: String, val toBase: (Double) -> Double, val fromBase: (Double) -> Double) {
    companion object {
        /** A unit that is [factor] base units. */
        fun scaled(key: String, factor: Double) = ConvUnit(key, { it * factor }, { it / factor })
    }
}

enum class Quantity(val units: List<ConvUnit>, val step: Double) {
    /** Base: MRAD. IPHY is an inch at 100 yards. */
    ANGLE(
        listOf(
            ConvUnit.scaled("mrad", 1.0),
            ConvUnit.scaled("moa", 1.0 / GroupStats.MOA_PER_MRAD),
            ConvUnit.scaled("iphy", 0.0254 / 91.44 * 1000.0),
            ConvUnit.scaled("cm100m", 0.1),
        ),
        0.1,
    ),
    LENGTH(
        listOf(
            ConvUnit.scaled("m", 1.0), ConvUnit.scaled("cm", 0.01), ConvUnit.scaled("mm", 0.001),
            ConvUnit.scaled("yd", 0.9144), ConvUnit.scaled("ft", 0.3048), ConvUnit.scaled("in", 0.0254),
        ),
        1.0,
    ),
    SPEED(
        listOf(
            ConvUnit.scaled("mps", 1.0), ConvUnit.scaled("fps", 0.3048),
            ConvUnit.scaled("kmh", 1.0 / 3.6), ConvUnit.scaled("mph", 0.44704),
        ),
        1.0,
    ),
    /** Base: gram; a grain is 64.79891 mg exactly. */
    MASS(listOf(ConvUnit.scaled("g", 1.0), ConvUnit.scaled("gr", 0.06479891), ConvUnit.scaled("kg", 1000.0)), 1.0),
    ENERGY(listOf(ConvUnit.scaled("j", 1.0), ConvUnit.scaled("ftlbf", 1.3558179483314004)), 10.0),
    PRESSURE(
        listOf(
            ConvUnit.scaled("hpa", 1.0), ConvUnit.scaled("mmhg", 1013.25 / 760.0),
            ConvUnit.scaled("inhg", 33.8638866667), ConvUnit.scaled("psi", 68.94757293168361),
        ),
        1.0,
    ),
    /** Base: °C. */
    TEMPERATURE(
        listOf(
            ConvUnit("c", { it }, { it }),
            ConvUnit("f", { (it - 32.0) * 5.0 / 9.0 }, { it * 9.0 / 5.0 + 32.0 }),
            ConvUnit("k", { it - 273.15 }, { it + 273.15 }),
        ),
        1.0,
    );

    fun unit(key: String) = units.firstOrNull { it.key == key } ?: units.first()

    /** [value] in [from] expressed in [to]. */
    fun convert(value: Double, from: String, to: String) = unit(to).fromBase(unit(from).toBase(value))
}
