package org.vetalguru.balcalc

/**
 * Ranging with the reticle: a thing of known size that takes so much of
 * the reticle is that far; or, the range known, that big. A mil is a
 * metre at 1000 m (the small-angle rule shooters use).
 */

/** A length unit of the tools: its key and how many metres it is. */
enum class LengthUnit(val key: String, val metres: Double) {
    M("m", 1.0), CM("cm", 0.01), YD("yd", 0.9144), IN("in", 0.0254);

    companion object {
        fun of(key: String) = entries.firstOrNull { it.key == key } ?: M
    }
}

/**
 * How many times larger a reticle mark looks than its value: 1 for a
 * first-plane reticle; for a second-plane one, the scale at [currentMag]
 * ([currentScale], from the solution) taken to [mag]: marks grow as the
 * zoom goes down.
 */
fun reticleScale(focalPlane: String, currentScale: Double, currentMag: Double, mag: Double): Double =
    if (focalPlane != "sfp" || !(currentMag > 0) || !(mag > 0)) currentScale.takeIf { it > 0 } ?: 1.0
    else currentScale * currentMag / mag

/** The true angle, rad, of [reading] marks in [unit] ("mrad" | "moa") at [scale]. */
private fun angleRad(reading: Double, unit: String, scale: Double) = reading * mradPer(unit) * scale / 1000.0

/** Range, m, to a thing [sizeM] metres across that takes [reading] marks; null without a reading. */
fun rangeFromReticle(sizeM: Double, reading: Double, unit: String, scale: Double = 1.0): Double? {
    val a = angleRad(reading, unit, scale)
    return if (a > 0 && sizeM > 0) sizeM / a else null
}

/** Size, m, of a thing [rangeM] away that takes [reading] marks; null without a reading. */
fun sizeFromReticle(rangeM: Double, reading: Double, unit: String, scale: Double = 1.0): Double? {
    val a = angleRad(reading, unit, scale)
    return if (a > 0 && rangeM > 0) rangeM * a else null
}

/** Sizes to range on, m: a standing man, a torso, a head, an A4 sheet (tall), an IPSC target (tall). */
val RangingPresets = listOf("person" to 1.7, "chest" to 0.5, "head" to 0.25, "a4" to 0.297, "ipsc" to 0.76)
