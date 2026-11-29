package io.github.lakelight.sound

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** The background loops: one for the home screen and one per world. Names match the worlds. */
enum class Ambience(val label: String) {
    HOME("Evening"),
    WORKSHOP("Workshop"),
    GARDEN("Birdsong"),
    SNOW_GLOBE("Music box"),
    LIBRARY("Quiet piano"),
    ART_STUDIO("Marimba"),
    MUSIC_ROOM("Arpeggios"),
    TRAIL("Steady beat"),
    KITCHEN("Simmering"),
    OBSERVATORY("Starlight"),
    DEEP_SEA("Waves"),
    VOYAGE("Sea waltz"),
    CLOCKWORK("Clockwork");

    companion object {
        /**
         * What a goal plays. [choice] is empty to match the world, [SILENT] for nothing, or
         * the name of another loop. Null means silence.
         */
        fun forGoal(world: String, choice: String): Ambience? = when (choice) {
            SILENT -> null
            else -> entries.firstOrNull { it.name == choice }
                ?: entries.firstOrNull { it.name == world }
                ?: WORKSHOP
        }
    }
}

const val SILENT = "SILENT"

enum class Effect { OPEN, PRACTICE, SAVE, FANFARE }

/**
 * Every sound is made here from sine waves, so the project ships no audio files and has no
 * licences to track. Plain Kotlin with no Android code, so it can be tested.
 */
object Synth {
    const val RATE = 22050
    const val LOOP_SECONDS = 16

    private fun note(semitonesFromA4: Int) = 440.0 * Math.pow(2.0, semitonesFromA4 / 12.0)

    /** Adds one tone. With [wrap], a tail running past the end carries on at the start. */
    private fun FloatArray.tone(
        at: Double,
        length: Double,
        frequency: Double,
        volume: Double,
        attack: Double = 0.01,
        decay: Double = 3.0,
        wrap: Boolean = false,
        glideTo: Double = frequency
    ) {
        val start = (at * RATE).toInt()
        val count = (length * RATE).toInt()
        var phase = 0.0
        for (i in 0 until count) {
            val position = start + i
            if (position >= size && !wrap) break
            val t = i.toDouble() / RATE
            // Fading both ends to zero avoids clicks.
            val envelope = min(1.0, t / attack) * exp(-decay * t) * min(1.0, (length - t) / 0.05)
            phase += 2 * PI * (frequency + (glideTo - frequency) * i / count) / RATE
            this[position % size] += (sin(phase) * envelope * volume).toFloat()
        }
    }

    /** A held chord whose pitches fit the loop a whole number of times, so it has no seam. */
    private fun FloatArray.pad(notes: List<Int>, volume: Double) {
        notes.forEachIndexed { index, semitones ->
            val frequency = (note(semitones) * LOOP_SECONDS).roundToInt().toDouble() / LOOP_SECONDS
            for (i in indices) {
                val t = i.toDouble() / RATE
                val swell = 0.75 + 0.25 * sin(2 * PI * (index + 1) * t / LOOP_SECONDS)
                this[i] += (sin(2 * PI * frequency * t) * swell * volume).toFloat()
            }
        }
    }

    /** Sparse music box notes at fixed, repeatable moments. */
    private fun FloatArray.melody(scale: List<Int>, every: Double, volume: Double, decay: Double, seed: Int) {
        val random = Random(seed)
        var at = 0.5
        while (at < LOOP_SECONDS) {
            val semitones = scale[random.nextInt(scale.size)]
            tone(at, 2.5, note(semitones), volume, decay = decay, wrap = true)
            // A quiet octave above gives each note some sparkle.
            tone(at, 1.2, note(semitones + 12), volume * 0.25, decay = decay * 2, wrap = true)
            at += every * (0.75 + random.nextDouble() * 0.5)
        }
    }

    /**
     * Soft filtered noise for water, wind, brushes and the like. [shape] gives the loudness at
     * each moment. [softness] near 1 is a deep rumble, near 0 a bright hiss.
     */
    private fun FloatArray.noise(at: Double, length: Double, softness: Double, volume: Double, seed: Int, shape: (Double) -> Double) {
        val random = Random(seed)
        val raw = FloatArray((length * RATE).toInt()) { random.nextFloat() * 2 - 1 }
        val start = (at * RATE).toInt()
        var level = 0.0
        // The first pass only settles the filter, so a loop-long sound joins up with itself.
        repeat(2) { pass ->
            for (i in raw.indices) {
                level = level * softness + raw[i] * (1 - softness)
                if (pass == 1) this[(start + i) % size] += (level * volume * shape(i.toDouble() / raw.size)).toFloat()
            }
        }
    }

    /** A short event that fades in and out. */
    private fun swell(position: Double) = sin(PI * position).let { it * it }

    private fun FloatArray.waves(volume: Double, perLoop: Int) =
        noise(0.0, LOOP_SECONDS.toDouble(), 0.93, volume, seed = 11) { 0.2 + 0.8 * swell((it * perLoop) % 1.0) }

    private fun FloatArray.bubbles(volume: Double, count: Int, seed: Int) {
        val random = Random(seed)
        repeat(count) {
            val from = 350.0 + random.nextInt(500)
            tone(random.nextDouble() * (LOOP_SECONDS - 0.3), 0.09, from, volume, 0.01, 8.0, glideTo = from * 2)
        }
    }

    fun ambience(which: Ambience): ShortArray {
        val sound = FloatArray(RATE * LOOP_SECONDS)
        when (which) {
            Ambience.HOME -> {
                sound.pad(listOf(-21, -14, -9), 0.07)
                sound.melody(listOf(-9, -5, -2, 0, 3), every = 2.4, volume = 0.10, decay = 1.8, seed = 1)
            }
            Ambience.WORKSHOP -> {
                sound.pad(listOf(-26, -19, -14), 0.08)
                sound.melody(listOf(-14, -10, -7, -5, -2), every = 1.3, volume = 0.13, decay = 4.0, seed = 2)
                // A slow wooden tick, like a clock on the wall.
                for (beat in 0 until LOOP_SECONDS) {
                    sound.tone(beat.toDouble(), 0.08, if (beat % 2 == 0) 900.0 else 700.0, 0.05, 0.002, 60.0)
                }
            }
            Ambience.GARDEN -> {
                sound.pad(listOf(-17, -10, -5), 0.06)
                sound.melody(listOf(-2, 0, 3, 5, 7), every = 1.8, volume = 0.09, decay = 2.5, seed = 3)
                // Birdsong: short rising whistles in little groups.
                listOf(1.8, 6.4, 11.1, 13.7).forEach { at ->
                    repeat(3) { sound.tone(at + it * 0.14, 0.09, 2400.0, 0.04, 0.02, 4.0, glideTo = 3300.0) }
                }
            }
            Ambience.SNOW_GLOBE -> {
                sound.pad(listOf(-12, -5, -1), 0.045)
                sound.melody(listOf(7, 10, 12, 14, 17), every = 1.1, volume = 0.08, decay = 2.2, seed = 4)
            }
            Ambience.LIBRARY -> {
                sound.pad(listOf(-24, -17, -12), 0.06)
                sound.melody(listOf(-12, -9, -5, -2, 0), every = 2.7, volume = 0.12, decay = 1.4, seed = 5)
                // Now and then, a page turns.
                listOf(4.3, 12.6).forEach { sound.noise(it, 0.45, 0.35, 0.07, seed = 6, shape = ::swell) }
            }
            Ambience.ART_STUDIO -> {
                sound.pad(listOf(-14, -10, -3), 0.05)
                sound.melody(listOf(-5, -2, 0, 2, 5, 7), every = 0.9, volume = 0.11, decay = 7.0, seed = 7)
                listOf(2.0, 7.5, 10.9).forEach { sound.noise(it, 1.1, 0.55, 0.09, seed = 8, shape = ::swell) }
            }
            Ambience.MUSIC_ROOM -> {
                // Four chords, four seconds each.
                val chords = listOf(listOf(-9, -5, -2), listOf(-12, -9, -5), listOf(-16, -12, -9), listOf(-14, -10, -7))
                chords.forEachIndexed { bar, chord ->
                    val notes = chord + (chord[0] + 12) + chord[2] + chord[1]
                    for (step in 0 until 12) {
                        sound.tone(bar * 4.0 + step / 3.0, 1.0, note(notes[step % notes.size]), 0.09, decay = 4.0, wrap = true)
                    }
                    sound.tone(bar * 4.0, 3.8, note(chord[0] - 12), 0.12, 0.05, 0.7, wrap = true)
                }
            }
            Ambience.TRAIL -> {
                // A walking pace of 105 steps a minute fits the loop exactly.
                for (beat in 0 until 28) {
                    val at = beat * LOOP_SECONDS / 28.0
                    sound.tone(at, 0.18, 110.0, if (beat % 4 == 0) 0.28 else 0.16, 0.004, 22.0, glideTo = 55.0)
                    sound.noise(at + LOOP_SECONDS / 56.0, 0.06, 0.1, 0.05, seed = beat, shape = ::swell)
                }
                sound.melody(listOf(0, 2, 5, 7, 9), every = 1.6, volume = 0.08, decay = 1.8, seed = 9)
                sound.noise(0.0, LOOP_SECONDS.toDouble(), 0.9, 0.09, seed = 10) { 0.5 + 0.5 * swell((it * 2) % 1.0) }
            }
            Ambience.KITCHEN -> {
                val bass = listOf(-21, -21, -14, -16, -19, -19, -14, -17)
                bass.forEachIndexed { index, semitones ->
                    sound.tone(index * 2.0, 0.9, note(semitones), 0.16, 0.01, 3.0)
                    sound.tone(index * 2.0 + 1.25, 0.5, note(semitones + 7), 0.10, 0.01, 6.0)
                }
                sound.melody(listOf(-5, -2, 0, 3, 7), every = 1.5, volume = 0.08, decay = 5.0, seed = 12)
                sound.bubbles(0.04, count = 40, seed = 13)
            }
            Ambience.OBSERVATORY -> {
                sound.pad(listOf(-33, -26, -21, -14), 0.07)
                sound.melody(listOf(14, 17, 19, 22, 24), every = 2.2, volume = 0.06, decay = 1.2, seed = 14)
                listOf(5.0, 13.0).forEach { sound.tone(it, 2.4, 300.0, 0.05, 0.8, 0.5, glideTo = 900.0) }
            }
            Ambience.DEEP_SEA -> {
                sound.pad(listOf(-29, -22, -17), 0.05)
                sound.waves(0.5, perLoop = 3)
                sound.bubbles(0.05, count = 12, seed = 15)
                sound.melody(listOf(-5, 0, 2, 7), every = 3.5, volume = 0.05, decay = 0.9, seed = 16)
            }
            Ambience.VOYAGE -> {
                sound.waves(0.22, perLoop = 4)
                // A waltz: one low note then two light chords, eight bars of two seconds.
                val roots = listOf(-9, -9, -4, -4, -2, -2, -9, -9)
                roots.forEachIndexed { bar, root ->
                    sound.tone(bar * 2.0, 0.7, note(root - 12), 0.15, 0.02, 3.0)
                    for (beat in 1..2) {
                        listOf(root + 4, root + 7).forEach {
                            sound.tone(bar * 2.0 + beat * 2.0 / 3, 0.35, note(it), 0.06, 0.03, 5.0)
                        }
                    }
                }
                sound.melody(listOf(3, 7, 8, 10, 12), every = 1.3, volume = 0.07, decay = 2.0, seed = 17)
            }
            Ambience.CLOCKWORK -> {
                for (tick in 0 until LOOP_SECONDS * 2) {
                    sound.tone(tick / 2.0, 0.05, if (tick % 2 == 0) 1700.0 else 1300.0, 0.07, 0.001, 90.0)
                }
                val turn = listOf(-9, -5, -2, 3, -2, -5)
                for (step in 0 until 24) {
                    sound.tone(step * 2.0 / 3, 0.9, note(turn[step % turn.size]), 0.09, decay = 4.5, wrap = true)
                }
                for (bar in 0 until 4) sound.tone(bar * 4.0, 0.5, 70.0, 0.18, 0.005, 9.0)
                sound.pad(listOf(-21, -14), 0.04)
            }
        }
        return sound.toPcm()
    }

    fun effect(which: Effect): ShortArray {
        val sound = FloatArray((RATE * if (which == Effect.FANFARE) 1.6 else 0.5).toInt())
        when (which) {
            Effect.OPEN -> {
                sound.tone(0.0, 0.25, note(-5), 0.20, decay = 10.0)
                sound.tone(0.08, 0.4, note(2), 0.20, decay = 8.0)
            }
            Effect.PRACTICE -> sound.tone(0.0, 0.3, note(-2), 0.35, 0.005, 12.0, glideTo = note(10))
            Effect.SAVE -> {
                sound.tone(0.0, 0.3, note(3), 0.25, decay = 9.0)
                sound.tone(0.1, 0.4, note(10), 0.25, decay = 7.0)
            }
            Effect.FANFARE -> {
                listOf(3, 7, 10, 15).forEachIndexed { index, semitones ->
                    sound.tone(index * 0.12, 0.9, note(semitones), 0.22, decay = 3.5)
                }
                listOf(3, 10, 15, 19).forEach { sound.tone(0.55, 1.0, note(it), 0.11, decay = 2.5) }
            }
        }
        return sound.toPcm()
    }

    private fun FloatArray.toPcm() = ShortArray(size) { (this[it].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort() }
}
