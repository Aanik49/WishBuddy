package com.wishbuddy

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.wishbuddy.data.creation.Design
import com.wishbuddy.data.creation.Layer
import com.wishbuddy.data.creation.LayerType
import com.wishbuddy.data.creation.TextSide
import com.wishbuddy.data.local.StickerEntity
import com.wishbuddy.data.local.StickerFormat
import com.wishbuddy.data.local.StickerLanguage
import com.wishbuddy.data.local.WishBuddyDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseTest {
    private val db = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext,
        WishBuddyDatabase::class.java,
    ).addCallback(WishBuddyDatabase.SeedWishTypes).build()

    @After
    fun close() = db.close()

    @Test
    fun defaultWishTypesAreSeeded() = runBlocking {
        val keys = db.buddyDao().observeWishTypes().first().map { it.builtInKey }
        assertEquals(7, keys.size)
        assertEquals("birthday", keys.first())
    }

    @Test
    fun reimportingCatalogKeepsFavorite() = runBlocking {
        val sticker = StickerEntity(
            "a", "শুভ জন্মদিন", "birthday", StickerLanguage.BANGLA, "stickers/a.webp",
            StickerFormat.WEBP, "জন্মদিন,birthday", createdAt = 1,
        )
        db.stickerDao().insertNew(listOf(sticker))
        db.stickerDao().setFavorite("a", true)
        db.stickerDao().insertNew(listOf(sticker))

        val stored = db.stickerDao().observeAll().first().single()
        assertTrue(stored.isFavorite)
        assertEquals("শুভ জন্মদিন", stored.name)
    }

    @Test
    fun designSurvivesSavingAsJson() {
        val design = Design(-256).add(Layer(0, LayerType.TEXT, "ঈদ মোবারক\nEid", x = 0.25f, rotation = 12.5f, side = TextSide.LEFT))
        assertEquals(design, Design.fromJson(design.toJson()))
    }

    @Test
    fun posterFieldsSurviveAndOldProjectsStillOpen() {
        val poster = Design(-256, width = 1080, height = 1920, poster = true, background2 = -1, frame = -65536)
        assertEquals(poster, Design.fromJson(poster.toJson()))
        assertEquals(Design(-1), Design.fromJson("""{"background":-1,"layers":[]}"""))
    }
}
