package com.wishbuddy.data.creation

import java.io.OutputStream

private const val TRANSPARENT = 255
private const val BINS = 1 shl 15
private val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

// Ordered dithering hides banding in gradients. The pattern is fixed to the pixel, so still areas
// stay identical between frames and keep compressing as transparent.
private fun dither(argb: Int, x: Int, y: Int): Int {
    val offset = BAYER[(y and 3) * 4 + (x and 3)] - 8
    fun channel(shift: Int) = (((argb shr shift) and 255) + offset).coerceIn(0, 255)
    return (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}

private fun bin(argb: Int) = ((argb shr 19) and 31 shl 10) or ((argb shr 11) and 31 shl 5) or ((argb shr 3) and 31)

/** Median cut over the colours of [samples]; returns at most 255 RGB values. */
fun palette(samples: List<IntArray>): IntArray {
    val count = IntArray(BINS)
    samples.forEach { frame -> frame.forEach { count[bin(it)]++ } }
    fun channel(colour: Int, shift: Int) = (colour shr shift) and 31
    var boxes = listOf((0 until BINS).filter { count[it] > 0 })
    while (boxes.size < TRANSPARENT) {
        // Split the box that spreads the most pixels over the widest colour range.
        var best: Triple<Long, Int, Int>? = null
        boxes.forEachIndexed { i, box ->
            if (box.size < 2) return@forEachIndexed
            val shift = intArrayOf(10, 5, 0).maxBy { s -> box.maxOf { channel(it, s) } - box.minOf { channel(it, s) } }
            val score = box.sumOf { count[it].toLong() } * (box.maxOf { channel(it, shift) } - box.minOf { channel(it, shift) })
            if (best == null || score > best!!.first) best = Triple(score, i, shift)
        }
        val (_, index, shift) = best ?: break
        val sorted = boxes[index].sortedBy { channel(it, shift) }
        val half = sorted.sumOf { count[it].toLong() } / 2
        var seen = 0L
        var cut = 0
        while (cut < sorted.size - 1 && seen < half) seen += count[sorted[cut++]]
        cut = cut.coerceIn(1, sorted.size - 1)
        boxes = boxes.filterIndexed { i, _ -> i != index } + listOf(sorted.subList(0, cut), sorted.subList(cut, sorted.size))
    }
    return IntArray(boxes.size) { i ->
        val total = boxes[i].sumOf { count[it].toLong() }.coerceAtLeast(1)
        fun average(s: Int) = (boxes[i].sumOf { channel(it, s).toLong() * count[it] } * 255 / (31 * total)).toInt()
        (average(10) shl 16) or (average(5) shl 8) or average(0)
    }
}

/**
 * A looping GIF89a. Android has no encoder of its own. Pixels that did not change since the last
 * frame are written as transparent, which compresses far better than repeating them.
 */
class GifEncoder(private val out: OutputStream, private val width: Int, private val height: Int, private val colours: IntArray) {
    private val nearest = ShortArray(BINS) { -1 }
    private var previous: ByteArray? = null

    init {
        out.write("GIF89a".toByteArray())
        short(width)
        short(height)
        out.write(0xF7) // global table of 256 colours
        out.write(0)
        out.write(0)
        for (i in 0 until 256) {
            val c = colours.getOrElse(i) { 0 }
            out.write(c shr 16)
            out.write(c shr 8)
            out.write(c)
        }
        out.write(byteArrayOf(0x21, 0xFF.toByte(), 11))
        out.write("NETSCAPE2.0".toByteArray())
        out.write(byteArrayOf(3, 1, 0, 0, 0))
    }

    private fun index(argb: Int): Byte {
        val key = bin(argb)
        if (nearest[key] < 0) {
            val r = (argb shr 16) and 255
            val g = (argb shr 8) and 255
            val b = argb and 255
            nearest[key] = colours.indices.minBy {
                val dr = r - ((colours[it] shr 16) and 255)
                val dg = g - ((colours[it] shr 8) and 255)
                val db = b - (colours[it] and 255)
                dr * dr * 2 + dg * dg * 4 + db * db
            }.toShort()
        }
        return nearest[key].toByte()
    }

    /** [delay] is in hundredths of a second. */
    fun add(pixels: IntArray, delay: Int) {
        val frame = ByteArray(width * height) { index(dither(pixels[it], it % width, it / width)) }
        val last = previous
        val changes = if (last == null) frame else ByteArray(frame.size) { if (frame[it] == last[it]) TRANSPARENT.toByte() else frame[it] }
        previous = frame
        out.write(byteArrayOf(0x21, 0xF9.toByte(), 4))
        out.write(if (last == null) 0x04 else 0x05) // keep the frame underneath; transparency after the first
        short(delay)
        out.write(TRANSPARENT)
        out.write(0)
        out.write(0x2C)
        short(0)
        short(0)
        short(width)
        short(height)
        out.write(0)
        compress(changes)
    }

    fun finish() {
        out.write(0x3B)
        out.flush()
    }

    private fun short(value: Int) {
        out.write(value and 255)
        out.write((value shr 8) and 255)
    }

    private fun compress(data: ByteArray) {
        val clear = 256
        val block = ByteArray(255)
        var used = 0
        var bits = 0
        var pending = 0
        var size = 9
        var next = clear + 2
        val table = HashMap<Int, Int>(8192)
        fun flush() {
            if (used > 0) {
                out.write(used)
                out.write(block, 0, used)
                used = 0
            }
        }
        fun emit(code: Int) {
            bits = bits or (code shl pending)
            pending += size
            while (pending >= 8) {
                block[used++] = bits.toByte()
                if (used == block.size) flush()
                bits = bits ushr 8
                pending -= 8
            }
        }
        out.write(8)
        emit(clear)
        var prefix = data[0].toInt() and 255
        for (i in 1 until data.size) {
            val pixel = data[i].toInt() and 255
            val key = (prefix shl 8) or pixel
            val code = table[key]
            if (code != null) {
                prefix = code
                continue
            }
            emit(prefix)
            if (next == 4096) {
                emit(clear)
                table.clear()
                next = clear + 2
                size = 9
            } else {
                // The decoder adds its entry one code later, so the width grows after this one is taken.
                if (next == (1 shl size)) size++
                table[key] = next++
            }
            prefix = pixel
        }
        emit(prefix)
        emit(clear + 1)
        if (pending > 0) block[used++] = bits.toByte()
        flush()
        out.write(0)
    }
}
