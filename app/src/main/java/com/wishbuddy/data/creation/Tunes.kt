package com.wishbuddy.data.creation

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

const val SAMPLE_RATE = 44100

private const val REST = -99

/** Short original melodies, synthesised here so there is no third-party music to license. Semitones from middle C. */
private class Tune(val beat: Float, val melody: List<Int>, val bass: List<Int>)

private fun tune(music: Music) = when (music) {
    Music.PARTY -> Tune(0.22f, listOf(12, 16, 19, 16, 21, 19, 16, REST, 14, 17, 21, 17, 19, 16, 12, REST), listOf(0, 5, 7, 0))
    Music.GENTLE -> Tune(0.42f, listOf(7, 12, 11, 9, 7, 4, 5, REST, 9, 12, 14, 12, 11, 7, 12, REST), listOf(0, -3, -7, -5))
    else -> Tune(0.18f, listOf(12, 12, 14, 16, REST, 16, 19, 24, 23, 19, 21, REST, 19, 16, 14, 12), listOf(0, 0, 5, 7))
}

/** Mono 16 bit samples lasting [seconds], fading out at the end. */
fun synthesize(music: Music, seconds: Int): ShortArray {
    val song = tune(music)
    val total = SAMPLE_RATE * seconds
    val mix = FloatArray(total)
    fun note(semitone: Int, start: Int, length: Int, volume: Float) {
        if (semitone == REST) return
        val step = 2 * PI * 261.63 * 2.0.pow(semitone / 12.0) / SAMPLE_RATE
        for (i in 0 until minOf(length, total - start)) {
            val envelope = minOf(1f, i / 400f) * exp(-3f * i / length)
            mix[start + i] += (sin(step * i) + 0.3 * sin(2 * step * i)).toFloat() * envelope * volume
        }
    }
    val beat = (song.beat * SAMPLE_RATE).toInt()
    var index = 0
    while (index * beat < total) {
        note(song.melody[index % song.melody.size], index * beat, beat * 2, 0.28f)
        if (index % 4 == 0) note(song.bass[index / 4 % song.bass.size] - 12, index * beat, beat * 4, 0.22f)
        index++
    }
    val fade = SAMPLE_RATE
    return ShortArray(total) { i ->
        val gain = minOf(1f, (total - i).toFloat() / fade)
        (mix[i].coerceIn(-1f, 1f) * gain * Short.MAX_VALUE).toInt().toShort()
    }
}
