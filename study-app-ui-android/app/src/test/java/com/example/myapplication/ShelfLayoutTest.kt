package com.example.myapplication

import com.example.myapplication.feature.study.domain.ShelfBook
import com.example.myapplication.feature.subjects.ui.ShelfLayout
import com.example.myapplication.feature.subjects.ui.ShelfView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShelfLayoutTest {
    @Test
    fun fewBooksKeepTheirSizeInOneRow() {
        val arrangement = ShelfLayout.arrange(listOf(this.books(2), emptyList()), ShelfView.Year, BLOCK_WIDTH)

        assertEquals(1f, arrangement.scale)
        assertEquals(1, arrangement.rowCount)
        assertEquals(ShelfView.Year.shelfHeight, arrangement.rowHeight)
        assertEquals(listOf(1, 0), arrangement.blocks.map { it.size })
    }

    @Test
    fun fullestBlockDecidesTheSizeForAll() {
        val books = this.books(12)
        val arrangement = ShelfLayout.arrange(listOf(this.books(1), books), ShelfView.SixMonths, SIX_MONTHS_WIDTH)

        assertTrue(arrangement.scale < 1f)
        assertEquals(2, arrangement.rowCount)
        assertEquals(arrangement.rowCount, arrangement.blocks[1].size)
        assertEquals(books, arrangement.blocks[1].flatten())

        arrangement.blocks[1].forEach { row ->
            val width = row.map { ShelfLayout.size(it, ShelfView.SixMonths, arrangement.scale).width }.sum()
            assertTrue(width + (row.size - 1) * ShelfLayout.BOOK_GAP <= SIX_MONTHS_WIDTH)
        }

        assertTrue(arrangement.rowHeight * arrangement.rowCount <= ShelfView.SixMonths.shelfHeight)
    }

    @Test
    fun shelfGrowsWhenBooksReachTheSmallestSize() {
        val arrangement = ShelfLayout.arrange(listOf(this.books(60)), ShelfView.Year, BLOCK_WIDTH)
        val size = ShelfLayout.size(this.books(1).single(), ShelfView.Year, arrangement.scale)

        assertTrue(arrangement.rowHeight * arrangement.rowCount > ShelfView.Year.shelfHeight)
        assertTrue(size.width >= ShelfView.Year.minBookWidth)
        assertEquals(60, arrangement.blocks.single().sumOf { it.size })
    }

    @Test
    fun smallBookKeepsItsProportion() {
        val book = this.books(1).single()
        val normal = ShelfLayout.size(book, ShelfView.Month, scale = 1f)
        val small = ShelfLayout.size(book, ShelfView.Month, scale = 0.75f)

        assertEquals(normal.width / normal.height, small.width / small.height, 0.001f)
    }

    private fun books(count: Int) = List(count) { ShelfBook("assunto $it", "Assunto $it", it, 25, null) }

    private companion object {
        const val BLOCK_WIDTH = 108f
        const val SIX_MONTHS_WIDTH = 168f
    }
}
