package com.wishbuddy.feature.motion

import com.wishbuddy.R
import com.wishbuddy.data.creation.Anim
import com.wishbuddy.data.creation.Design
import com.wishbuddy.data.creation.Effect
import com.wishbuddy.data.creation.Layer
import com.wishbuddy.data.creation.LayerType
import com.wishbuddy.data.creation.Music
import com.wishbuddy.feature.stickereditor.PosterTemplate

private fun words(text: String, ink: Long, y: Float, size: Float, anim: Anim) =
    Layer(0, LayerType.TEXT, text, y = y, size = size, color = ink.toInt(), anim = anim)

private fun art(key: String, anim: Anim, y: Float = 0.52f, size: Float = 0.7f) =
    Layer(0, LayerType.ART, key, y = y, size = size, anim = anim)

private fun clip(top: Long, bottom: Long, effect: Effect, music: Music, vararg layers: Layer) =
    layers.fold(
        Design(top.toInt(), width = 1080, height = 1920, background2 = bottom.toInt(), duration = 5, effect = effect, music = music),
    ) { made, layer -> made.add(layer) }

val motionTemplates: List<PosterTemplate> = listOf(
    PosterTemplate(R.string.blank_canvas, clip(-1, -1, Effect.NONE, Music.NONE)),
    PosterTemplate(
        R.string.cat_birthday,
        clip(0xFF3B1E9C, 0xFFB65BE0, Effect.CONFETTI, Music.PARTY,
            words("Happy Birthday!", 0xFFFFD34D, 0.18f, 0.12f, Anim.ZOOM), art("panda_gift", Anim.BOUNCE), words("শুভ জন্মদিন", -1, 0.84f, 0.11f, Anim.REVEAL)),
    ),
    PosterTemplate(
        R.string.poster_anniversary,
        clip(0xFFFF9AB5, 0xFFB0245A, Effect.HEARTS, Music.GENTLE,
            words("Happy Anniversary", -1, 0.18f, 0.095f, Anim.FADE), art("heart", Anim.ZOOM), words("শুভ বার্ষিকী", -1, 0.84f, 0.11f, Anim.SLIDE)),
    ),
    PosterTemplate(
        R.string.poster_wedding,
        clip(0xFFFFF4E0, 0xFFFFD1D1, Effect.HEARTS, Music.GENTLE,
            words("শুভ বিবাহ", 0xFFB0245A, 0.18f, 0.13f, Anim.REVEAL), art("rings", Anim.FLOAT), words("Best Wishes", 0xFFB0245A, 0.84f, 0.1f, Anim.FADE)),
    ),
    PosterTemplate(
        R.string.poster_eid,
        clip(0xFF064E3B, 0xFF0F766E, Effect.STARS, Music.CHEER,
            words("ঈদ মোবারক", 0xFFFFE08A, 0.18f, 0.13f, Anim.ZOOM), art("mosque", Anim.FADE), words("Eid Mubarak", -1, 0.84f, 0.1f, Anim.SLIDE)),
    ),
    PosterTemplate(
        R.string.cat_love,
        clip(0xFF7A0C2E, 0xFFE11D48, Effect.HEARTS, Music.GENTLE,
            words("Love You!", -1, 0.18f, 0.14f, Anim.ZOOM), art("heart", Anim.BOUNCE), words("ভালোবাসি", -1, 0.84f, 0.12f, Anim.REVEAL)),
    ),
    PosterTemplate(
        R.string.cat_friendship,
        clip(0xFF0F3D8A, 0xFF38BDF8, Effect.STARS, Music.PARTY,
            words("Best Friends", -1, 0.18f, 0.12f, Anim.SLIDE), art("hands", Anim.FLOAT), words("সবসময় পাশে আছি", 0xFFFFE08A, 0.84f, 0.085f, Anim.REVEAL)),
    ),
    PosterTemplate(
        R.string.poster_congrats,
        clip(0xFF7C2D12, 0xFFF97316, Effect.CONFETTI, Music.CHEER,
            words("Congratulations!", -1, 0.18f, 0.105f, Anim.ZOOM), art("trophy", Anim.BOUNCE), words("অভিনন্দন", 0xFFFFE08A, 0.84f, 0.12f, Anim.FADE)),
    ),
    PosterTemplate(
        R.string.poster_new_year,
        clip(0xFF1E1B4B, 0xFF7C3AED, Effect.CONFETTI, Music.CHEER,
            words("Happy New Year!", 0xFFFFD34D, 0.18f, 0.11f, Anim.REVEAL), art("panda_cool", Anim.ZOOM), words("শুভ নববর্ষ", -1, 0.84f, 0.12f, Anim.SLIDE)),
    ),
)
