package com.wishbuddy.data.repository

import com.wishbuddy.data.local.StickerFormat
import com.wishbuddy.data.local.StickerLanguage
import java.text.Normalizer

data class Sticker(
    val id: String,
    val name: String,
    val category: String,
    val language: StickerLanguage,
    val assetPath: String,
    val format: StickerFormat,
    val tags: String,
    val isFavorite: Boolean,
    val isPopular: Boolean,
    val createdAt: Long,
    val lastUsedAt: Long?,
) {
    val mimeType get() = when (format) {
        StickerFormat.GIF -> "image/gif"
        StickerFormat.PNG -> "image/png"
        StickerFormat.WEBP -> "image/webp"
    }
}

/** The mock's "Professional" chip groups the work-safe categories. */
const val PROFESSIONAL = "professional"
private val professional = setOf("congratulations", "thank_you", "motivation")

data class StickerFilter(
    val query: String = "",
    val category: String? = null,
    val language: StickerLanguage? = null,
    val favoritesOnly: Boolean = false,
) {
    val isEmpty get() = this == StickerFilter()
}

// Bangla vowel signs can be typed composed or decomposed, so both sides are normalised.
private fun String.searchable() = Normalizer.normalize(this, Normalizer.Form.NFC).lowercase()

/** Every word of the query must appear; a language filter also keeps mixed stickers. */
fun List<Sticker>.matching(filter: StickerFilter): List<Sticker> {
    val words = filter.query.searchable().split(' ').filter { it.isNotBlank() }
    return filter { sticker ->
        val text = "${sticker.name} ${sticker.tags} ${sticker.category.replace('_', ' ')}".searchable()
        (filter.category == null || sticker.category == filter.category ||
            (filter.category == PROFESSIONAL && sticker.category in professional)) &&
            (filter.language == null || sticker.language == filter.language || sticker.language == StickerLanguage.MIXED) &&
            (!filter.favoritesOnly || sticker.isFavorite) &&
            words.all { it in text }
    }
}
