package dev.ahmedmohamed.hayaitts.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

class SampleRateConverterTest {

    private fun tone(hz: Int, rate: Int) = FloatArray(rate / 2) { sin(2 * PI * hz * it / rate).toFloat() }

    private fun rms(samples: FloatArray): Double {
        val middle = samples.copyOfRange(samples.size / 4, samples.size * 3 / 4)
        return sqrt(middle.sumOf { it.toDouble() * it } / middle.size)
    }

    @Test
    fun `speech frequencies keep duration, level and pitch at every rate`() {
        for ((from, to) in listOf(24_000 to 22_050, 44_100 to 16_000, 16_000 to 22_050, 22_050 to 44_100)) {
            val out = SampleRateConverter.convert(tone(1_000, from), from, to)
            assertEquals(to / 2, out.size)
            val expected = tone(1_000, to)
            for (i in out.size / 4 until out.size * 3 / 4) assertEquals(expected[i], out[i], 0.01f)
        }
    }

    @Test
    fun `what the lower rate cannot carry is dropped, not folded back`() {
        val out = SampleRateConverter.convert(tone(10_000, 24_000), 24_000, 16_000)
        assertTrue("rms ${rms(out)}", rms(out) < 0.01)
    }

    @Test
    fun `same rate returns the input untouched`() {
        val input = tone(440, 16_000)
        assertSame(input, SampleRateConverter.convert(input, 16_000, 16_000))
    }
}
