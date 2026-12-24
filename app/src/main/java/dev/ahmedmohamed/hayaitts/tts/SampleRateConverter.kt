package dev.ahmedmohamed.hayaitts.tts

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Windowed-sinc sample-rate conversion. The framework fixes one rate per
 * request at `SynthesisCallback.start()`, but voices differ (16, 22.05, 24,
 * 44.1 kHz). The filter drops what the lower rate can't carry, which plain
 * interpolation would fold back as noise.
 */
object SampleRateConverter {

    fun convert(samples: FloatArray, from: Int, to: Int): FloatArray {
        if (from == to || samples.isEmpty()) return samples
        val step = from.toDouble() / to
        val cutoff = minOf(1.0, 1.0 / step)
        val reach = ZERO_CROSSINGS / cutoff
        val out = FloatArray((samples.size.toLong() * to / from).toInt().coerceAtLeast(1))
        for (i in out.indices) {
            val center = i * step
            val first = ceil(center - reach).toInt().coerceAtLeast(0)
            val last = floor(center + reach).toInt().coerceAtMost(samples.size - 1)
            var sum = 0.0
            var weights = 0.0
            for (n in first..last) {
                val x = n - center
                val w = sinc(x * cutoff) * (0.5 + 0.5 * cos(PI * x / reach))
                sum += samples[n] * w
                weights += w
            }
            out[i] = if (abs(weights) < 1e-9) 0f else (sum / weights).toFloat()
        }
        return out
    }

    private fun sinc(x: Double): Double = if (abs(x) < 1e-9) 1.0 else sin(PI * x) / (PI * x)

    private const val ZERO_CROSSINGS = 16
}
