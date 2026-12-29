package io.github.toaakash.timeline.ui

import io.github.toaakash.timeline.timeline.CardWeather
import io.github.toaakash.timeline.timeline.WeatherLevels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherMotionTest {
    private val frame = 1 / 60f

    @Test
    fun `weather eases in and settles exactly on its target`() {
        val motion = WeatherMotion()
        val storm = CardWeather.Storm.levels
        motion.step(frame, storm)
        assertTrue(motion.levels.rain > 0f && motion.levels.rain < storm.rain / 2)
        repeat(60 * 6) { motion.step(frame, storm) }
        assertEquals(storm, motion.levels)
        repeat(60 * 6) { motion.step(frame, WeatherLevels.None) }
        assertEquals(WeatherLevels.None, motion.levels)
    }

    @Test
    fun `a long pause does not make the weather jump`() {
        val motion = WeatherMotion()
        motion.step(3600f, CardWeather.Rain.levels)
        assertEquals(0.05f, motion.seconds, 0.0001f)
    }

    @Test
    fun `lightning never flashes more than three times in any second`() {
        val flashes = ArrayList<Float>()
        var before = 0f
        for (i in 0..60 * 120) {
            val now = flashAt(i * frame)
            // A flash is any rise in brightness.
            if (now > before) flashes.add(i * frame)
            before = now
        }
        assertTrue(flashes.size > 10)
        flashes.forEach { start -> assertTrue(flashes.count { it in start..start + 1f } <= 3) }
    }

    @Test
    fun `a storm does not start with a flash`() = assertEquals(0f, flashAt(0f), 0f)
}
