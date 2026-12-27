package com.wishbuddy

import com.wishbuddy.data.local.StickerFormat
import com.wishbuddy.data.local.StickerLanguage
import com.wishbuddy.data.repository.Sticker
import com.wishbuddy.data.repository.StickerFilter
import com.wishbuddy.data.repository.matching
import org.junit.Assert.assertEquals
import org.junit.Test

class StickerFilterTest {
    private fun sticker(id: String, category: String, language: StickerLanguage, tags: String, favorite: Boolean = false) =
        Sticker(id, id, category, language, "$id.webp", StickerFormat.WEBP, tags, favorite, false, 0, null)

    private val all = listOf(
        sticker("bn", "good_morning", StickerLanguage.BANGLA, "শুভ সকাল sunrise"),
        sticker("en", "birthday", StickerLanguage.ENGLISH, "Happy Birthday জন্মদিন", favorite = true),
        sticker("mix", "birthday", StickerLanguage.MIXED, "Happy জন্মদিন"),
    )

    private fun ids(filter: StickerFilter) = all.matching(filter).map { it.id }

    @Test
    fun searchesBanglaAndEnglishIgnoringCase() {
        assertEquals(listOf("bn"), ids(StickerFilter(query = "সকাল")))
        // The category name is searchable too, so the mixed birthday sticker matches.
        assertEquals(listOf("en", "mix"), ids(StickerFilter(query = "  happy BIRTHDAY ")))
        assertEquals(listOf("bn"), ids(StickerFilter(query = "good morning")))
    }

    @Test
    fun combinesCategoryLanguageAndFavorite() {
        assertEquals(listOf("en", "mix"), ids(StickerFilter(language = StickerLanguage.ENGLISH)))
        assertEquals(listOf("mix"), ids(StickerFilter(category = "birthday", language = StickerLanguage.BANGLA)))
        assertEquals(listOf("en"), ids(StickerFilter(favoritesOnly = true)))
    }
}
