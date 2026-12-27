package com.wishbuddy.feature.stickereditor

import com.wishbuddy.R
import com.wishbuddy.data.creation.Design
import com.wishbuddy.data.creation.Layer
import com.wishbuddy.data.creation.LayerType

private fun words(text: String, color: Long, y: Float = 0.16f, size: Float = 0.14f) =
    Layer(0, LayerType.TEXT, text, y = y, size = size, color = color.toInt())

private fun art(key: String, x: Float = 0.5f, y: Float = 0.62f, size: Float = 0.66f) =
    Layer(0, LayerType.ART, key, x = x, y = y, size = size)

private fun design(background: Long, vararg layers: Layer) =
    layers.fold(Design(background.toInt())) { made, layer -> made.add(layer) }

/** Starting points. The first is blank; every text in the others can be edited. */
val stickerTemplates: List<Design> = listOf(
    Design(),
    design(0, words("শুভ জন্মদিন", 0xFFE8327A), art("panda_gift")),
    design(0, words("Happy Birthday!", 0xFF7B3FF2, size = 0.125f), art("cake")),
    design(0, words("শুভ সকাল", 0xFFF97316), art("sun", 0.78f, 0.36f, 0.24f), art("panda_thumbs")),
    design(0, words("Good Night", 0xFF1E2A78), art("moon")),
    design(0, words("Thank You", 0xFF0F9D8A), art("flowers")),
    design(0, words("ঈদ মোবারক", 0xFF047857), art("mosque")),
    design(0, words("Love You!", 0xFFE11D48), art("heart")),
    design(0xFFFFE9A8, words("অভিনন্দন!", 0xFF7C3AED), art("trophy")),
    design(0, words("Too Cool!", 0xFFEA580C), art("panda_cool")),
)

class PosterTemplate(val label: Int, val design: Design)

private fun poster(label: Int, top: Long, bottom: Long, ink: Long, title: String, line: String, picture: String) = PosterTemplate(
    label,
    design(
        top,
        words(title, ink, y = 0.15f, size = 0.11f),
        art(picture, y = 0.53f, size = 0.6f),
        words(line, ink, y = 0.87f, size = 0.055f),
    ).copy(width = 1080, height = 1080, poster = true, background2 = bottom.toInt()),
)

val posterTemplates: List<PosterTemplate> = listOf(
    PosterTemplate(R.string.blank_canvas, Design(-1, width = 1080, height = 1080, poster = true)),
    poster(R.string.cat_birthday, 0xFFFFD6EC, 0xFFD9C8FF, 0xFF6C2BD9, "Happy Birthday!", "Wishing you a wonderful year", "cake"),
    poster(R.string.poster_wedding, 0xFFFFF4E0, 0xFFFFD1D1, 0xFFB0245A, "শুভ বিবাহ", "সুখী হোক তোমাদের জীবন", "rings"),
    poster(R.string.poster_anniversary, 0xFFFFE3E8, 0xFFFFB3C6, 0xFF9F1239, "Happy Anniversary", "Here is to many more years", "heart"),
    poster(R.string.poster_eid, 0xFF064E3B, 0xFF0F766E, 0xFFFFE08A, "ঈদ মোবারক", "Eid Mubarak", "mosque"),
    poster(R.string.poster_ramadan, 0xFF0B1446, 0xFF2E2A7A, 0xFFFFD36E, "Ramadan Kareem", "রমজান মোবারক", "lantern"),
    poster(R.string.poster_valentine, 0xFFFF9AB5, 0xFFE11D48, 0xFF7A0C2E, "Be My Valentine", "ভালোবাসা দিবসের শুভেচ্ছা", "heart"),
    poster(R.string.poster_new_year, 0xFF1E1B4B, 0xFF7C3AED, 0xFFFFD34D, "Happy New Year!", "শুভ নববর্ষ", "gift"),
    poster(R.string.poster_congrats, 0xFFFFF3B0, 0xFFFFC15E, 0xFF7C2D12, "Congratulations!", "You did it", "trophy"),
    poster(R.string.cat_friendship, 0xFFCDEBFF, 0xFFB8F2E6, 0xFF0F3D8A, "Best Friends", "সবসময় পাশে আছি", "hands"),
    poster(R.string.poster_thanks, 0xFFE9FBE5, 0xFFC7F0DB, 0xFF0F6B4F, "Thank You", "অনেক অনেক ধন্যবাদ", "flowers"),
)

/** A starting design carrying the buddy's name and the greeting for their occasion. */
fun buddyDesign(typeKey: String?, greeting: String, name: String, poster: Boolean): Design {
    val picture = when (typeKey) {
        "birthday" -> "cake"
        "wedding_anniversary", "relationship_anniversary" -> "heart"
        "marriage" -> "rings"
        "friendship_day" -> "hands"
        "graduation", "work_anniversary" -> "trophy"
        else -> "gift"
    }
    val made = design(
        if (poster) 0xFFFFD6EC else 0,
        words(greeting, 0xFF6C2BD9, y = 0.14f, size = 0.09f),
        art(picture, y = 0.52f, size = 0.55f),
        words(name, 0xFFE8327A, y = 0.87f, size = 0.11f),
    )
    return if (poster) made.copy(width = 1080, height = 1080, poster = true, background2 = 0xFFD9C8FF.toInt()) else made
}
