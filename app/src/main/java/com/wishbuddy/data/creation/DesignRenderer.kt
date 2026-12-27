package com.wishbuddy.data.creation

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import kotlin.math.sin
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.wishbuddy.R
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Art the user can place. Listed by id so resource shrinking keeps them. */
val artLibrary: Map<String, Int> = mapOf(
    "panda_thumbs" to R.drawable.panda_gallery, "panda_gift" to R.drawable.panda_gift,
    "panda_cool" to R.drawable.panda_banner, "panda_painter" to R.drawable.panda_painter,
    "panda_head" to R.drawable.panda_head, "heart" to R.drawable.icon_love, "cake" to R.drawable.icon_birthday,
    "gift" to R.drawable.icon_gift, "flowers" to R.drawable.icon_flowers, "sun" to R.drawable.icon_morning,
    "moon" to R.drawable.icon_night, "trophy" to R.drawable.icon_trophy, "mosque" to R.drawable.icon_mosque,
    "lantern" to R.drawable.icon_lantern, "rings" to R.drawable.icon_rings, "smiley" to R.drawable.icon_smiley,
    "laugh" to R.drawable.icon_funny, "cool" to R.drawable.icon_motivation, "sorry" to R.drawable.icon_sorry,
    "aid" to R.drawable.icon_getwell, "hands" to R.drawable.icon_friendship,
)

/** Draws a design. The editor preview and the exported file both come from here. */
class DesignRenderer(private val context: Context) {
    private val bitmaps = ConcurrentHashMap<String, Bitmap>()
    private val rounded by lazy { ResourcesCompat.getFont(context, R.font.baloo_da_2) ?: Typeface.DEFAULT }

    private fun bitmap(layer: Layer): Bitmap? = bitmaps[layer.content] ?: run {
        val decoded = when (layer.type) {
            LayerType.ART -> artLibrary[layer.content]?.let { BitmapFactory.decodeResource(context.resources, it) }
            LayerType.STICKER -> runCatching { context.assets.open(layer.content).use(BitmapFactory::decodeStream) }.getOrNull()
            else -> BitmapFactory.decodeFile(layer.content)
        }
        decoded?.also { bitmaps[layer.content] = it }
    }

    private fun textLayout(layer: Layer, canvasSize: Int): Pair<StaticLayout, TextPaint> {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = layer.size * canvasSize
            color = layer.color
            typeface = when (layer.font) {
                TextFont.ROUNDED -> Typeface.create(rounded, Typeface.BOLD)
                TextFont.SANS -> Typeface.DEFAULT_BOLD
                TextFont.SERIF -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
                TextFont.HANDWRITTEN -> Typeface.create("cursive", Typeface.BOLD)
            }
        }
        // As wide as the longest line, so alignment only matters between lines.
        val width = layer.content.split('\n').maxOf { ceil(paint.measureText(it)).toInt() }.coerceAtLeast(1)
        val align = when (layer.side) {
            TextSide.LEFT -> Layout.Alignment.ALIGN_NORMAL
            TextSide.CENTER -> Layout.Alignment.ALIGN_CENTER
            TextSide.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }
        val layout = StaticLayout.Builder.obtain(layer.content, 0, layer.content.length, paint, width).setAlignment(align).build()
        return layout to paint
    }

    /** Unrotated box of a layer in canvas pixels; used for drawing and for tapping. */
    fun bounds(layer: Layer, canvasSize: Int, canvasHeight: Int): RectF {
        val (width, height) = if (layer.type == LayerType.TEXT || layer.type == LayerType.EMOJI) {
            textLayout(layer, canvasSize).first.let { it.width.toFloat() to it.height.toFloat() }
        } else {
            val image = bitmap(layer)
            val width = layer.size * canvasSize
            width to if (image == null) width else width * image.height / image.width
        }
        val cx = layer.x * canvasSize
        val cy = layer.y * canvasHeight
        return RectF(cx - width / 2, cy - height / 2, cx + width / 2, cy + height / 2)
    }

    /** [canvasSize] is the width; the height follows the design's shape. */
    /**
     * [canvasSize] is the width; the height follows the design's shape. [time] is the moment of an
     * animated design in seconds; null draws it at rest.
     */
    fun draw(canvas: Canvas, canvasSize: Int, design: Design, time: Float? = null) {
        val canvasHeight = (canvasSize / design.ratio).roundToInt()
        val filtered = tintPaint(design.tint)?.let { canvas.saveLayer(0f, 0f, canvasSize.toFloat(), canvasHeight.toFloat(), it) }
        if (design.background != 0) {
            val paint = Paint().apply {
                color = design.background
                if (design.background2 != 0) {
                    shader = LinearGradient(0f, 0f, 0f, canvasHeight.toFloat(), design.background, design.background2, Shader.TileMode.CLAMP)
                }
            }
            canvas.drawRect(0f, 0f, canvasSize.toFloat(), canvasHeight.toFloat(), paint)
        }
        if (time != null) particles(canvas, canvasSize, canvasHeight, design, time)
        design.layers.forEachIndexed { index, layer ->
            val pose = if (time == null) Pose() else pose(layer.anim, index, time, design.duration, design.speed)
            if (pose.alpha <= 0f || pose.reveal <= 0f) return@forEachIndexed
            val box = bounds(layer, canvasSize, canvasHeight)
            canvas.save()
            canvas.translate(pose.dx * canvasSize, pose.dy * canvasHeight)
            canvas.scale(pose.scale, pose.scale, box.centerX(), box.centerY())
            if (pose.alpha < 1f) {
                canvas.saveLayerAlpha(0f, 0f, canvasSize.toFloat(), canvasHeight.toFloat(), (pose.alpha * 255).toInt())
            }
            // Room for the outline, which reaches past the text box.
            if (pose.reveal < 1f) canvas.clipRect(0f, 0f, box.left - box.height() * 0.2f + (box.width() + box.height() * 0.4f) * pose.reveal, canvasHeight.toFloat())
            canvas.rotate(layer.rotation, box.centerX(), box.centerY())
            if (layer.type == LayerType.TEXT || layer.type == LayerType.EMOJI) {
                val (layout, paint) = textLayout(layer, canvasSize)
                canvas.translate(box.left, box.top)
                if (layer.outline && layer.type == LayerType.TEXT) {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = paint.textSize * 0.18f
                    paint.strokeJoin = Paint.Join.ROUND
                    // Light letters need a dark edge to stay readable.
                    paint.color = if (Color.luminance(layer.color) > 0.5f) OUTLINE_DARK else WHITE
                    layout.draw(canvas)
                    paint.style = Paint.Style.FILL
                    paint.color = layer.color
                }
                layout.draw(canvas)
            } else {
                bitmap(layer)?.let { canvas.drawBitmap(it, null, box, Paint(Paint.FILTER_BITMAP_FLAG)) }
            }
            if (pose.alpha < 1f) canvas.restore()
            canvas.restore()
        }
        if (design.frame != 0) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = canvasSize * 0.035f
                color = design.frame
            }
            val inset = paint.strokeWidth
            canvas.drawRoundRect(inset, inset, canvasSize - inset, canvasHeight - inset, inset, inset, paint)
        }
        filtered?.let(canvas::restoreToCount)
    }

    private fun tintPaint(tint: Tint): Paint? {
        val matrix = when (tint) {
            Tint.NONE -> return null
            Tint.MONO -> ColorMatrix().apply { setSaturation(0f) }
            Tint.WARM -> ColorMatrix().apply { setScale(1.1f, 1f, 0.82f, 1f) }
            Tint.COOL -> ColorMatrix().apply { setScale(0.85f, 1f, 1.15f, 1f) }
        }
        return Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
    }

    /** Positions come from the index alone, so preview and export show the same thing. */
    private fun particles(canvas: Canvas, width: Int, height: Int, design: Design, time: Float) {
        if (design.effect == Effect.NONE) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
        for (i in 0 until PARTICLES) {
            val x = (i * 37 % 101) / 101f * width
            val start = (i * 53 % 97) / 97f
            val fall = (start + time * design.speed * (0.08f + i % 5 * 0.02f)) % 1f
            // Hearts rise, confetti falls, stars stay and twinkle.
            val y = when (design.effect) {
                Effect.HEARTS -> (1f - fall) * height
                Effect.STARS -> start * height
                else -> fall * height
            }
            paint.color = particleColours[i % particleColours.size]
            val size = width * (0.022f + i % 3 * 0.008f)
            when (design.effect) {
                Effect.CONFETTI -> {
                    canvas.save()
                    canvas.rotate(i * 40f + time * 180f, x, y)
                    canvas.drawRect(x - size / 3, y - size / 2, x + size / 3, y + size / 2, paint)
                    canvas.restore()
                }
                Effect.HEARTS -> {
                    paint.textSize = size * 2
                    paint.color = if (i % 2 == 0) 0xFFFF4D6D.toInt() else 0xFFFFB3C1.toInt()
                    canvas.drawText("\u2665", x, y, paint)
                }
                else -> {
                    paint.textSize = size * 1.8f
                    paint.color = 0xFFFFD34D.toInt()
                    paint.alpha = (140 + 115 * sin(time * 4 + i)).toInt()
                    canvas.drawText("\u2605", x, y, paint)
                }
            }
        }
    }

    private companion object {
        const val PARTICLES = 28
        val particleColours = intArrayOf(0xFFFFD34D.toInt(), 0xFFFF6FA5.toInt(), 0xFF6FF0C8.toInt(), 0xFF5BC0FF.toInt())
        const val WHITE = -1
        const val OUTLINE_DARK = 0xFF17124F.toInt()
    }
}
