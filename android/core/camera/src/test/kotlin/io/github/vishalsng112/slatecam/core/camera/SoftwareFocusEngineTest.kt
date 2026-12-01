package io.github.vishalsng112.slatecam.core.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SoftwareFocusEngineTest {

    private val maxDiopters = 10f
    private val frameMs = 66L
    private val settings = SoftwareFocusSettings(0.5f, 0.5f)

    private fun scoreAt(diopters: Float, peak: Float): Float =
        (1f - abs(diopters - peak) / maxDiopters).coerceAtLeast(0f)

    /**
     * Runs the engine against a controller that ramps toward its target at
     * [rampSpeed] D/s, sampling at the analysis rate.
     */
    private fun runSweep(
        peak: Float,
        rampSpeed: Float = 4f,
        start: Float = 0f,
        steps: Int = 300,
        sensitivity: Float = 0.5f,
        noise: Float = 0f,
        seed: Int = 1,
    ): Pair<Float, Long> {
        val engine = SoftwareFocusEngine()
        engine.reset(start)
        val random = kotlin.random.Random(seed)
        var current = start
        var now = 0L
        var lockedAt = -1L
        repeat(steps) {
            now += frameMs
            val jitter = if (noise > 0f) {
                random.nextFloat() * noise * 2f - noise
            } else {
                0f
            }
            val measured = (scoreAt(current, peak) + jitter).coerceIn(0f, 1f)
            val update = engine.update(
                measured,
                current,
                settled = true,
                nowMs = now,
                maxDiopters = maxDiopters,
                settings = SoftwareFocusSettings(sensitivity, 0.5f),
            )
            if (update.locked && lockedAt < 0L) lockedAt = now
            val maxStep = rampSpeed * frameMs / 1000f
            current += (update.targetDiopters - current).coerceIn(-maxStep, maxStep)
        }
        return current to lockedAt
    }

    @Test
    fun `continuous sweep converges on the sharpness peak`() {
        val (result, _) = runSweep(peak = 6f)
        assertTrue("expected near 6 D, was $result", abs(result - 6f) < 0.6f)
    }

    @Test
    fun `a faster ramp locks sooner than a slow ramp`() {
        val (_, fast) = runSweep(peak = 6f, rampSpeed = 6f)
        val (_, slow) = runSweep(peak = 6f, rampSpeed = 1.5f)
        assertTrue("fast=$fast slow=$slow", fast in 0..slow)
    }

    @Test
    fun `a flat scene does not hunt`() {
        val engine = SoftwareFocusEngine()
        engine.reset(3f)
        val update = engine.update(
            score = 0.0001f,
            currentDiopters = 3f,
            settled = true,
            nowMs = 0,
            maxDiopters = maxDiopters,
            settings = settings,
        )
        assertTrue(update.locked)
        assertEquals(3f, update.targetDiopters, 0.001f)
    }

    @Test
    fun `fixed focus lens holds`() {
        val engine = SoftwareFocusEngine()
        engine.reset(0f)
        val update = engine.update(
            score = 0.5f,
            currentDiopters = 0f,
            settled = true,
            nowMs = 0,
            maxDiopters = 0f,
            settings = settings,
        )
        assertTrue(update.locked)
        assertEquals(0f, update.targetDiopters, 0.001f)
    }

    /** Converge and return an engine locked near [peak]. */
    private fun lockedAt(peak: Float, sensitivity: Float): SoftwareFocusEngine {
        val engine = SoftwareFocusEngine()
        engine.reset(0f)
        var current = 0f
        var now = 0L
        repeat(400) {
            now += frameMs
            val update = engine.update(
                scoreAt(current, peak),
                current,
                settled = true,
                nowMs = now,
                maxDiopters = maxDiopters,
                settings = SoftwareFocusSettings(sensitivity, 0.5f),
            )
            val maxStep = 4f * frameMs / 1000f
            current += (update.targetDiopters - current).coerceIn(-maxStep, maxStep)
            if (update.locked && abs(current - peak) < 0.6f) return engine
        }
        error("engine did not lock near $peak, last $current")
    }

    @Test
    fun `high sensitivity starts a search after the lock cooldown and hold`() {
        val engine = lockedAt(peak = 5f, sensitivity = 0.9f)
        val start = 70_000L
        var now = start
        var searching = false
        repeat(40) {
            now += 100L
            val score = if (now - start < 1_500L) 1f else 0.4f
            val update = engine.update(
                score, 5f, true, now, maxDiopters,
                SoftwareFocusSettings(0.9f, 0.5f),
            )
            if (update.searching) searching = true
        }
        assertTrue(searching)
    }

    @Test
    fun `low sensitivity holds longer than high sensitivity`() {
        fun searchTime(sensitivity: Float): Long? {
            val engine = lockedAt(peak = 5f, sensitivity = sensitivity)
            val start = 70_000L
            var now = start
            repeat(120) {
                now += 100L
                val score = if (now - start < 1_500L) 1f else 0.4f
                val update = engine.update(
                    score, 5f, true, now, maxDiopters,
                    SoftwareFocusSettings(sensitivity, 0.5f),
                )
                if (update.searching) return now
            }
            return null
        }
        val high = searchTime(1f)
        val low = searchTime(0f)
        assertTrue("high sensitivity never searched", high != null)
        assertTrue("low sensitivity never searched", low != null)
        assertTrue("high=$high low=$low", high!! < low!!)
    }

    @Test
    fun `noisy sharpness still converges instead of hunting`() {
        val (result, _) = runSweep(peak = 6f, noise = 0.03f, seed = 7)
        assertTrue("expected near 6 D, was $result", abs(result - 6f) < 1f)
    }

    @Test
    fun `a peak beyond the range end still settles at the best sample`() {
        val engine = SoftwareFocusEngine()
        engine.reset(0f)
        var current = 0f
        var now = 0L
        repeat(200) {
            now += frameMs
            val update = engine.update(
                (1f - abs(current - 12f) / 20f).coerceAtLeast(0f),
                current,
                settled = true,
                nowMs = now,
                maxDiopters = maxDiopters,
                settings = settings,
            )
            val maxStep = 4f * frameMs / 1000f
            current += (update.targetDiopters - current).coerceIn(-maxStep, maxStep)
            if (update.locked) {
                assertTrue(
                    "expected the range end, was ${update.targetDiopters}",
                    update.targetDiopters >= maxDiopters - 0.2f,
                )
                return
            }
        }
        error("engine never locked at the range end")
    }
}
