package com.wishbuddy.feature.keyboard

/**
 * The type to hand a text field for a sticker: its own when accepted, PNG when the field only takes
 * that (never for animations), or null when the field takes no such picture.
 */
fun pickMime(sticker: String, accepted: Array<String>): String? {
    fun takes(mime: String) = accepted.any { it == mime || it == "*/*" || it == "image/*" }
    return when {
        takes(sticker) -> sticker
        sticker != "image/gif" && takes("image/png") -> "image/png"
        else -> null
    }
}
