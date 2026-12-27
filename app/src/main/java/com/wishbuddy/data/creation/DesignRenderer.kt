package com.wishbuddy.data.creation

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
    fun draw(canvas: Canvas, canvasSize: Int, design: Design) {
        val canvasHeight = (canvasSize / design.ratio).roundToInt()
        if (design.background != 0) {
            val paint = Paint().apply {
                color = design.background
                if (design.background2 != 0) {
                    shader = LinearGradient(0f, 0f, 0f, canvasHeight.toFloat(), design.background, design.background2, Shader.TileMode.CLAMP)
                }
            }
            canvas.drawRect(0f, 0f, canvasSize.toFloat(), canvasHeight.toFloat(), paint)
        }
        design.layers.forEach { layer ->
            val box = bounds(layer, canvasSize, canvasHeight)
            canvas.save()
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
    }

    private companion object {
        const val WHITE = -1
        const val OUTLINE_DARK = 0xFF17124F.toInt()
    }
}
