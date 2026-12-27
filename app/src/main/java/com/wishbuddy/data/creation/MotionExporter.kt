package com.wishbuddy.data.creation

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.media.MediaCodec
import android.media.MediaCodecInfo.CodecCapabilities
import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt
import kotlinx.coroutines.ensureActive

private const val GIF_WIDTH = 360
private const val GIF_FPS = 12
private const val VIDEO_FPS = 30
private const val WAIT_US = 10_000L

/** Turns an animated design into a file. [progress] runs from 0 to 1; cancelling the coroutine stops the work. */
class MotionExporter(private val renderer: DesignRenderer) {

    private fun render(bitmap: Bitmap, design: Design, time: Float) {
        // Neither format keeps a transparent background well, so empty areas are white.
        bitmap.eraseColor(Color.WHITE)
        renderer.draw(Canvas(bitmap), bitmap.width, design, time)
    }

    suspend fun gif(design: Design, file: File, progress: (Float) -> Unit) {
        val height = (GIF_WIDTH / design.ratio).roundToInt()
        val bitmap = Bitmap.createBitmap(GIF_WIDTH, height, Bitmap.Config.ARGB_8888)
        fun pixels(time: Float): IntArray {
            render(bitmap, design, time)
            return IntArray(GIF_WIDTH * height).also { bitmap.getPixels(it, 0, GIF_WIDTH, 0, 0, GIF_WIDTH, height) }
        }
        val frames = design.duration * GIF_FPS
        file.outputStream().buffered().use { out ->
            // Colours are picked from moments spread over the clip.
            val encoder = GifEncoder(out, GIF_WIDTH, height, palette(List(6) { pixels(design.duration * (it + 0.5f) / 6) }))
            for (i in 0 until frames) {
                coroutineContext.ensureActive()
                // 8 and 9 hundredths alternate so the total length stays right.
                encoder.add(pixels(i.toFloat() / GIF_FPS), (i + 1) * 100 / GIF_FPS - i * 100 / GIF_FPS)
                progress((i + 1f) / frames)
            }
            encoder.finish()
        }
    }

    private class Sample(val data: ByteArray, val time: Long, val flags: Int)

    private fun MediaCodec.BufferInfo.sample(buffer: ByteBuffer): Sample {
        val data = ByteArray(size)
        buffer.position(offset)
        buffer.get(data)
        return Sample(data, presentationTimeUs, flags)
    }

    private fun MediaMuxer.write(track: Int, sample: Sample) {
        val info = MediaCodec.BufferInfo().apply { set(0, sample.data.size, sample.time, sample.flags) }
        writeSampleData(track, ByteBuffer.wrap(sample.data), info)
    }

    /** AAC in memory; 15 seconds of mono sound is well under a megabyte. */
    private suspend fun audio(music: Music, seconds: Int): Pair<MediaFormat, List<Sample>> {
        val pcm = synthesize(music, seconds)
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, SAMPLE_RATE, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 96_000)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            val samples = mutableListOf<Sample>()
            var output: MediaFormat? = null
            val info = MediaCodec.BufferInfo()
            var sent = 0
            var inputDone = false
            while (true) {
                coroutineContext.ensureActive()
                if (!inputDone) {
                    val index = codec.dequeueInputBuffer(WAIT_US)
                    if (index >= 0) {
                        val buffer = codec.getInputBuffer(index)!!
                        val count = minOf(buffer.capacity() / 2, pcm.size - sent)
                        buffer.asShortBuffer().put(pcm, sent, count)
                        inputDone = count == 0
                        codec.queueInputBuffer(index, 0, count * 2, sent * 1_000_000L / SAMPLE_RATE, if (inputDone) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                        sent += count
                    }
                }
                val index = codec.dequeueOutputBuffer(info, WAIT_US)
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) output = codec.outputFormat
                if (index < 0) continue
                if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) samples += info.sample(codec.getOutputBuffer(index)!!)
                codec.releaseOutputBuffer(index, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
            return (output ?: throw IOException("No audio format")) to samples
        } finally {
            codec.release()
        }
    }

    /** Full size where the phone can encode it, otherwise two thirds. */
    private fun videoSize(design: Design): Pair<Int, Int> {
        val encoders = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            .filter { it.isEncoder && MediaFormat.MIMETYPE_VIDEO_AVC in it.supportedTypes }
        fun even(value: Int) = value / 16 * 16
        val full = design.width to design.height
        val supported = encoders.any { it.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC).videoCapabilities?.isSizeSupported(full.first, full.second) == true }
        return if (supported) full else even(design.width * 2 / 3) to even(design.height * 2 / 3)
    }

    suspend fun video(design: Design, file: File, progress: (Float) -> Unit) {
        val sound = if (design.music == Music.NONE) null else audio(design.music, design.duration)
        val (width, height) = videoSize(design)
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, width * height * 4)
            setInteger(MediaFormat.KEY_FRAME_RATE, VIDEO_FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        var muxer: MediaMuxer? = null
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val surface = codec.createInputSurface()
            codec.start()
            val output = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = output
            var track = -1
            var soundTrack = -1
            var written = 0
            val info = MediaCodec.BufferInfo()

            fun drain(untilEnd: Boolean) {
                while (true) {
                    val index = codec.dequeueOutputBuffer(info, if (untilEnd) WAIT_US else 0)
                    if (index == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        if (untilEnd) continue else return
                    }
                    if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        track = output.addTrack(codec.outputFormat)
                        sound?.let { soundTrack = output.addTrack(it.first) }
                        output.start()
                    }
                    if (index < 0) continue
                    if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                        // A drawn surface is stamped with the wall clock; restate it as frame time.
                        info.presentationTimeUs = written++ * 1_000_000L / VIDEO_FPS
                        output.writeSampleData(track, codec.getOutputBuffer(index)!!, info)
                    }
                    codec.releaseOutputBuffer(index, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
            }

            val frames = design.duration * VIDEO_FPS
            for (i in 0 until frames) {
                coroutineContext.ensureActive()
                val canvas = surface.lockHardwareCanvas()
                try {
                    canvas.drawColor(Color.WHITE)
                    renderer.draw(canvas, width, design, i.toFloat() / VIDEO_FPS)
                } finally {
                    surface.unlockCanvasAndPost(canvas)
                }
                drain(false)
                progress((i + 1f) / frames)
            }
            codec.signalEndOfInputStream()
            drain(true)
            sound?.second?.forEach { output.write(soundTrack, it) }
            output.stop()
        } finally {
            muxer?.release()
            codec.release()
        }
    }
}
