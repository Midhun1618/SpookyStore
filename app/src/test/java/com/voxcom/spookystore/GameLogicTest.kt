package com.voxcom.spookystore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameLogicTest {

    /** A solved shelf: items laid row by row in a zig-zag. */
    private fun solved(): List<MagicalItem> {
        val run = MagicalItem.values().flatMap { item -> List(item.copies) { item } }
        return List(Board.CELL_COUNT) { i ->
            val row = i / 5
            val col = i % 5
            run[row * 5 + if (row % 2 == 0) col else 4 - col]
        }
    }

    @Test
    fun itemCountsFillTheShelf() {
        assertEquals(Board.CELL_COUNT, MagicalItem.values().sumOf { it.copies })
    }

    @Test
    fun everyPuzzleIsValidUnsolvedAndSolvable() {
        repeat(2000) { seed ->
            val puzzle = PuzzleGenerator(Random(seed)).generate()
            MagicalItem.values().forEach { item ->
                assertEquals(item.copies, puzzle.start.count { it == item })
            }
            assertTrue(puzzle.scramble.size in 100..200)
            val game = GameManager()
            game.load(puzzle.start)
            assertEquals(GameState.PLAYING, game.state)

            // Undo the scramble through the same swap path the player uses.
            for ((a, b) in puzzle.scramble.asReversed()) {
                if (game.state == GameState.WON) break
                assertTrue(game.trySwap(a, b))
            }
            assertEquals(GameState.WON, game.state)
        }
    }

    @Test
    fun diagonallyTouchingItemsAreNotConnected() {
        val items = MutableList(Board.CELL_COUNT) { MagicalItem.HERB }
        items[Cell(0, 0).index] = MagicalItem.POTION
        items[Cell(1, 1).index] = MagicalItem.POTION
        assertFalse(Board(items).isConnected(MagicalItem.POTION))
        items[Cell(0, 1).index] = MagicalItem.POTION
        assertTrue(Board(items).isConnected(MagicalItem.POTION))
    }

    @Test
    fun twoSeparatePairsAreNotOneGroup() {
        val items = MutableList(Board.CELL_COUNT) { MagicalItem.HERB }
        listOf(Cell(0, 0), Cell(0, 1), Cell(4, 3), Cell(4, 4))
            .forEach { items[it.index] = MagicalItem.CRYSTAL }
        assertFalse(Board(items).isConnected(MagicalItem.CRYSTAL))
    }

    @Test
    fun rowsDoNotWrapAround() {
        val items = MutableList(Board.CELL_COUNT) { MagicalItem.HERB }
        items[Cell(0, 4).index] = MagicalItem.SKULL
        items[Cell(1, 0).index] = MagicalItem.SKULL
        assertFalse(Board(items).isConnected(MagicalItem.SKULL))
    }

    private fun unsolved() = PuzzleGenerator(Random(7)).generate().start

    /** First horizontal pair holding two different items. */
    private fun GameManager.differingPair(): Pair<Cell, Cell> =
        (0 until Board.CELL_COUNT).map { Cell.fromIndex(it) }
            .filter { it.col < 4 }
            .map { it to it.step(Direction.RIGHT) }
            .first { itemAt(it.first) != itemAt(it.second) }

    @Test
    fun tapSelectsDeselectsReselectsAndSwaps() {
        val game = GameManager().apply { load(unsolved()) }
        val (a, b) = game.differingPair()

        game.tap(a)
        assertEquals(a, game.selected)
        game.tap(a)
        assertNull(game.selected)

        game.tap(Cell(0, 0))
        game.tap(Cell(1, 1)) // diagonal: moves the selection
        assertEquals(Cell(1, 1), game.selected)
        game.tap(Cell(4, 4)) // far away: moves the selection
        assertEquals(Cell(4, 4), game.selected)
        assertEquals(0, game.moves)

        game.tap(Cell(4, 4))
        val first = game.itemAt(a)
        val second = game.itemAt(b)
        game.tap(a)
        game.tap(b)
        assertEquals(second, game.itemAt(a))
        assertEquals(first, game.itemAt(b))
        assertEquals(1, game.moves)
        assertNull(game.selected)
    }

    @Test
    fun illegalSwapsAreRejected() {
        val game = GameManager().apply { load(unsolved()) }
        assertFalse(game.trySwap(Cell(0, 0), Cell(1, 1)))
        assertFalse(game.trySwap(Cell(0, 0), Cell(0, 2)))
        assertFalse(game.trySwap(Cell(0, 0), Cell(0, 0)))
        game.swipe(Cell(0, 0), Direction.UP)
        game.swipe(Cell(4, 4), Direction.RIGHT)
        assertEquals(0, game.moves)
    }

    @Test
    fun wonGameIgnoresInput() {
        val game = GameManager().apply { load(solved()) }
        assertEquals(GameState.WON, game.state)
        game.tap(Cell(0, 0))
        game.swipe(Cell(0, 1), Direction.DOWN)
        assertNull(game.selected)
        assertEquals(0, game.moves)
    }

    @Test
    fun restartAndSaveRestoreKeepThePuzzle() {
        val game = GameManager().apply { load(unsolved()) }
        val (a, b) = game.differingPair()
        game.trySwap(a, b)

        val copy = GameManager().apply { restore(game.save()) }
        assertEquals(game.save().toList(), copy.save().toList())

        copy.restart()
        assertEquals(0, copy.moves)
        unsolved().forEachIndexed { i, item -> assertEquals(item, copy.itemAt(Cell.fromIndex(i))) }
    }

    @Test
    fun gesturesAreClassified() {
        val cell = 100f
        assertEquals(Gesture.Tap, Gesture.classify(5f, -8f, cell))
        assertEquals(Gesture.Swipe(Direction.RIGHT), Gesture.classify(90f, 20f, cell))
        assertEquals(Gesture.Swipe(Direction.LEFT), Gesture.classify(-60f, 0f, cell))
        assertEquals(Gesture.Swipe(Direction.UP), Gesture.classify(10f, -100f, cell))
        assertEquals(Gesture.Swipe(Direction.DOWN), Gesture.classify(0f, 140f, cell))
        assertEquals(Gesture.Rejected, Gesture.classify(70f, 70f, cell))
        assertEquals(Gesture.Rejected, Gesture.classify(220f, 0f, cell))
    }

    @Test
    fun layoutFitsPortraitScreensAndMapsTouches() {
        val screens = listOf(320 to 480, 480 to 800, 720 to 1280, 1080 to 2400, 1600 to 2560)
        for ((w, h) in screens) {
            val l = ScreenLayout(Box(0f, 0f, w.toFloat(), h.toFloat()))
            assertTrue(l.grid.left >= 0 && l.grid.right <= w)
            assertTrue(l.instructionY < l.grid.top)
            assertTrue(l.restartButton.top > l.grid.bottom)
            assertTrue(l.restartButton.left >= 0 && l.newShelfButton.right <= w)
            assertTrue(l.secondHelpY < h)
            for (i in 0 until Board.CELL_COUNT) {
                val box = l.cellBox(Cell.fromIndex(i))
                assertEquals(Cell.fromIndex(i), l.cellAt(box.centerX, box.centerY))
            }
            assertNull(l.cellAt(l.grid.left - 1, l.grid.top + 20))
        }
    }
}
