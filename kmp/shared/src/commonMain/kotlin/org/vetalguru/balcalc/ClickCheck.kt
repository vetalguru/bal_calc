package org.vetalguru.balcalc

/**
 * A tall-target check of a turret: [clicks] dialled moved the hits
 * [shiftM] apart at [distanceM]; a click says [nominalRad]. Returns what a
 * click really turns over what it says, or null without the numbers.
 */
fun clickScale(clicks: Double, shiftM: Double, distanceM: Double, nominalRad: Double): Double? {
    if (!(clicks > 0 && shiftM > 0 && distanceM > 0 && nominalRad > 0)) return null
    return kotlin.math.atan(shiftM / distanceM) / clicks / nominalRad
}
