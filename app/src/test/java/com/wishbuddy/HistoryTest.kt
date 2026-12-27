package com.wishbuddy

import com.wishbuddy.data.creation.Design
import com.wishbuddy.data.creation.History
import com.wishbuddy.data.creation.Layer
import com.wishbuddy.data.creation.LayerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HistoryTest {
    @Test
    fun undoThenRedoReturnsToSameState() {
        val history = History<Int>().record(1).record(2)
        val (afterUndo, undone) = history.undo(3)!!
        assertEquals(2, undone)
        assertEquals(3, afterUndo.redo(undone)!!.second)
        assertNull(History<Int>().undo(0))
    }

    @Test
    fun newChangeForgetsRedo() {
        val (undone, _) = History<Int>().record(1).undo(2)!!
        assertNull(undone.record(1).redo(5))
    }

    @Test
    fun layersGetUniqueIdsAndCanMoveToFront() {
        val layer = Layer(0, LayerType.TEXT, "শুভ")
        val design = Design().add(layer).add(layer)
        assertEquals(listOf(1L, 2L), design.layers.map { it.id })
        assertEquals(listOf(2L, 1L), design.toFront(1).layers.map { it.id })
        assertEquals(listOf(2L), design.remove(1).layers.map { it.id })
    }
}
