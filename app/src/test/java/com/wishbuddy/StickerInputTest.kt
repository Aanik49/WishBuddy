package com.wishbuddy

import com.wishbuddy.feature.keyboard.pickMime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StickerInputTest {
    @Test
    fun `keeps the sticker's own type when the field takes it`() {
        assertEquals("image/webp", pickMime("image/webp", arrayOf("image/*")))
        assertEquals("image/gif", pickMime("image/gif", arrayOf("image/gif", "image/png")))
    }

    @Test
    fun `falls back to png for still stickers only`() {
        assertEquals("image/png", pickMime("image/webp", arrayOf("image/png")))
        assertNull(pickMime("image/gif", arrayOf("image/png")))
        assertNull(pickMime("image/webp", arrayOf()))
    }
}
