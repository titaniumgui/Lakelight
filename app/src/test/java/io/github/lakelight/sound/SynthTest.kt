package io.github.lakelight.sound

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SynthTest {
    private fun check(name: String, samples: ShortArray) {
        val peak = samples.maxOf { abs(it.toInt()) }
        assertTrue("$name is nearly silent ($peak)", peak > 2000)
        assertTrue("$name clips ($peak)", peak < Short.MAX_VALUE)
    }

    @Test fun everyLoopIsAudibleUnclippedAndTheRightLength() = Ambience.entries.forEach {
        val loop = Synth.ambience(it)
        assertEquals(Synth.RATE * Synth.LOOP_SECONDS, loop.size)
        check(it.name, loop)
    }

    @Test fun loopsJoinWithoutAClick() = Ambience.entries.forEach {
        val loop = Synth.ambience(it)
        val jump = abs(loop.first() - loop.last())
        // No bigger than the steps found inside the loop itself.
        val usual = (1 until loop.size).maxOf { i -> abs(loop[i] - loop[i - 1]) }
        assertTrue("$it jumps by $jump", jump <= usual)
    }

    @Test fun everyLoopSoundsDifferent() {
        val all = Ambience.entries.map { Synth.ambience(it).contentHashCode() }
        assertEquals(all.size, all.toSet().size)
    }

    @Test fun aGoalPlaysItsWorldUnlessToldOtherwise() {
        assertEquals(Ambience.LIBRARY, Ambience.forGoal("LIBRARY", ""))
        assertEquals(Ambience.DEEP_SEA, Ambience.forGoal("LIBRARY", "DEEP_SEA"))
        assertEquals(null, Ambience.forGoal("LIBRARY", SILENT))
        // Names this version does not know fall back rather than fail.
        assertEquals(Ambience.WORKSHOP, Ambience.forGoal("FUTURE_WORLD", "FUTURE_SOUND"))
    }
    @Test fun effectsStartAndEndQuietly() = Effect.entries.forEach {
        val effect = Synth.effect(it)
        check(it.name, effect)
        assertTrue(abs(effect.first().toInt()) < 500)
        assertTrue(abs(effect.last().toInt()) < 500)
    }
}
