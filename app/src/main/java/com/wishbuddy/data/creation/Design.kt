package com.wishbuddy.data.creation

import org.json.JSONArray
import org.json.JSONObject

enum class LayerType { TEXT, EMOJI, ART, PHOTO, STICKER }

enum class TextFont { ROUNDED, SANS, SERIF, HANDWRITTEN }

enum class TextSide { LEFT, CENTER, RIGHT }

/**
 * One thing on the canvas. [x]/[y] are the centre and [size] the text height or picture width,
 * all as fractions of the canvas, so preview and export match at any resolution.
 * [content] is the text, the art key, or the photo's file path.
 */
data class Layer(
    val id: Long,
    val type: LayerType,
    val content: String,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val size: Float = 0.5f,
    val rotation: Float = 0f,
    val color: Int = 0xFF6C2BD9.toInt(),
    val font: TextFont = TextFont.ROUNDED,
    val side: TextSide = TextSide.CENTER,
    val outline: Boolean = true,
)

const val STICKER_PIXELS = 512

/**
 * A colour of 0 means none: transparent [background], no gradient towards [background2], no [frame].
 * [width] and [height] are the exported pixels. Later layers are drawn on top.
 */
data class Design(
    val background: Int = 0,
    val layers: List<Layer> = emptyList(),
    val width: Int = STICKER_PIXELS,
    val height: Int = STICKER_PIXELS,
    val poster: Boolean = false,
    val background2: Int = 0,
    val frame: Int = 0,
) {
    val ratio get() = width.toFloat() / height

    /** Changes the canvas shape, shrinking items when the canvas gets shorter than it is wide. */
    fun resized(newWidth: Int, newHeight: Int): Design {
        val factor = minOf(1f, newHeight.toFloat() / newWidth) / minOf(1f, height.toFloat() / width)
        return copy(width = newWidth, height = newHeight, layers = layers.map { it.copy(size = it.size * factor) })
    }

    val nextId get() = (layers.maxOfOrNull { it.id } ?: 0) + 1

    fun add(layer: Layer) = copy(layers = layers + layer.copy(id = nextId))

    fun replace(layer: Layer) = copy(layers = layers.map { if (it.id == layer.id) layer else it })

    fun remove(id: Long) = copy(layers = layers.filterNot { it.id == id })

    fun toFront(id: Long) = copy(layers = layers.sortedBy { it.id == id })

    fun toJson(): String = JSONObject()
        .put("background", background)
        .put("width", width).put("height", height).put("poster", poster)
        .put("background2", background2).put("frame", frame)
        .put(
            "layers",
            JSONArray(
                layers.map {
                    JSONObject().put("id", it.id).put("type", it.type.name).put("content", it.content)
                        .put("x", it.x.toDouble()).put("y", it.y.toDouble()).put("size", it.size.toDouble())
                        .put("rotation", it.rotation.toDouble()).put("color", it.color).put("font", it.font.name)
                        .put("side", it.side.name).put("outline", it.outline)
                },
            ),
        )
        .toString()

    companion object {
        fun fromJson(text: String): Design {
            val json = JSONObject(text)
            val layers = json.getJSONArray("layers")
            return Design(
                json.getInt("background"),
                List(layers.length()) { i ->
                    val item = layers.getJSONObject(i)
                    Layer(
                        item.getLong("id"), LayerType.valueOf(item.getString("type")), item.getString("content"),
                        item.getDouble("x").toFloat(), item.getDouble("y").toFloat(), item.getDouble("size").toFloat(),
                        item.getDouble("rotation").toFloat(), item.getInt("color"), TextFont.valueOf(item.getString("font")),
                        TextSide.valueOf(item.getString("side")), item.getBoolean("outline"),
                    )
                },
                // Projects saved before posters existed have none of these.
                json.optInt("width", STICKER_PIXELS), json.optInt("height", STICKER_PIXELS), json.optBoolean("poster"),
                json.optInt("background2"), json.optInt("frame"),
            )
        }
    }
}

/** Undo and redo. [record] is called with the state being left behind. */
data class History<T>(val past: List<T> = emptyList(), val future: List<T> = emptyList()) {
    fun record(previous: T) = History((past + previous).takeLast(LIMIT), emptyList())

    fun undo(current: T): Pair<History<T>, T>? =
        past.lastOrNull()?.let { History(past.dropLast(1), future + current) to it }

    fun redo(current: T): Pair<History<T>, T>? =
        future.lastOrNull()?.let { History(past + current, future.dropLast(1)) to it }

    private companion object {
        const val LIMIT = 50
    }
}
