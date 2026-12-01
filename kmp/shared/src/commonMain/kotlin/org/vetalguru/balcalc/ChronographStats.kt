package org.vetalguru.balcalc

import kotlin.math.sqrt

/** A string of chronograph velocities summed up (m/s): mean, standard deviation (n − 1), extreme spread. */
data class ChronographStats(val count: Int, val mean: Double, val sd: Double, val es: Double, val min: Double, val max: Double) {
    companion object {
        /** Null for none; a single shot has no spread. */
        fun of(velocities: List<Double>): ChronographStats? {
            if (velocities.isEmpty()) return null
            val n = velocities.size
            val mean = velocities.sum() / n
            val sd = if (n < 2) 0.0 else sqrt(velocities.sumOf { (it - mean) * (it - mean) } / (n - 1))
            val min = velocities.min()
            val max = velocities.max()
            return ChronographStats(n, mean, sd, max - min, min, max)
        }
    }
}

/** A speed unit of the tools: its key and how many m/s it is. */
enum class SpeedUnit(val key: String, val mps: Double) {
    MPS("mps", 1.0), FPS("fps", 0.3048);

    companion object {
        fun of(key: String) = entries.firstOrNull { it.key == key } ?: MPS
    }
}
