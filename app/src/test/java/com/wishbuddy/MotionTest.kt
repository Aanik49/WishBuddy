package com.wishbuddy

import com.wishbuddy.data.creation.Anim
import com.wishbuddy.data.creation.GifEncoder
import com.wishbuddy.data.creation.Music
import com.wishbuddy.data.creation.SAMPLE_RATE
import com.wishbuddy.data.creation.palette
import com.wishbuddy.data.creation.pose
import com.wishbuddy.data.creation.synthesize
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class MotionTest {
    @Test
    fun itemsStartHiddenAndEndAtRest() {
        assertEquals(-1f, pose(Anim.SLIDE, 0, 0f, 5, 1f).dx, 0.001f)
        assertEquals(0f, pose(Anim.SLIDE, 0, 2f, 5, 1f).dx, 0.001f)
        assertEquals(0f, pose(Anim.ZOOM, 2, 0.1f, 5, 1f).alpha, 0f)
        assertEquals(0f, pose(Anim.FADE, 0, 5f, 5, 1f).alpha, 0.001f)
        assertEquals(1f, pose(Anim.REVEAL, 0, 4f, 5, 1f).reveal, 0f)
    }

    @Test
    fun tuneLastsAsLongAsTheClipAndEndsQuietly() {
        val samples = synthesize(Music.PARTY, 5)
        assertEquals(5 * SAMPLE_RATE, samples.size)
        assertTrue(samples.any { it > 1000 })
        assertTrue(kotlin.math.abs(samples.last().toInt()) < 100)
    }

    /** Noise fills the LZW table several times over, which is where code widths go wrong. */
    @Test
    fun gifDecodesBackToTheSamePixels() {
        val colours = intArrayOf(0xFF0000, 0x00FF00, 0x0000FF, 0xFFFFFF, 0x000000)
        val random = java.util.Random(7)
        val first = IntArray(100 * 80) { colours[random.nextInt(colours.size)] or (0xFF shl 24) }
        val second = first.copyOf().also { for (i in 0 until 3000) it[i] = 0xFF0000FF.toInt() }
        val bytes = ByteArrayOutputStream()
        val used = palette(listOf(first))
        GifEncoder(bytes, 100, 80, used).apply { add(first, 8); add(second, 8); finish() }
        val frames = decodeGif(bytes.toByteArray())
        assertEquals(2, frames.size)
        assertArrayEquals(first.map { it and 0xFFFFFF }.toIntArray(), frames[0])
        assertArrayEquals(second.map { it and 0xFFFFFF }.toIntArray(), frames[1])
    }

    /** Just enough of GIF89a to check the encoder: full-size frames over a global palette. */
    private fun decodeGif(data: ByteArray): List<IntArray> {
        var at = 6
        fun byte() = data[at++].toInt() and 255
        fun short() = byte() or (byte() shl 8)
        val width = short()
        val height = short()
        at += 3
        val table = IntArray(256) { (byte() shl 16) or (byte() shl 8) or byte() }
        val canvas = IntArray(width * height)
        val frames = mutableListOf<IntArray>()
        var transparent = -1
        while (true) {
            when (byte()) {
                0x3B -> return frames
                0x21 -> {
                    val label = byte()
                    if (label == 0xF9) {
                        byte()
                        val flags = byte()
                        short()
                        val index = byte()
                        transparent = if (flags and 1 == 1) index else -1
                        byte()
                    } else {
                        var n = byte()
                        while (n != 0) { at += n; n = byte() }
                    }
                }
                0x2C -> {
                    at += 9
                    byte()
                    val stream = ByteArrayOutputStream()
                    var n = byte()
                    while (n != 0) { stream.write(data, at, n); at += n; n = byte() }
                    unpack(stream.toByteArray()).forEachIndexed { i, v -> if (v != transparent) canvas[i] = table[v] }
                    frames += canvas.copyOf()
                }
            }
        }
    }

    private fun unpack(data: ByteArray): List<Int> {
        val out = mutableListOf<Int>()
        var size = 9
        var bits = 0
        var have = 0
        var at = 0
        var table = MutableList(258) { listOf(it) }
        var previous: List<Int>? = null
        while (true) {
            while (have < size) { bits = bits or ((data[at++].toInt() and 255) shl have); have += 8 }
            val code = bits and ((1 shl size) - 1)
            bits = bits ushr size
            have -= size
            if (code == 257) return out
            if (code == 256) { table = MutableList(258) { listOf(it) }; size = 9; previous = null; continue }
            val entry = if (code < table.size) table[code] else previous!! + previous!!.first()
            out += entry
            previous?.let {
                if (table.size < 4096) table.add(it + entry.first())
                if (table.size == (1 shl size) && size < 12) size++
            }
            previous = entry
        }
    }
}
