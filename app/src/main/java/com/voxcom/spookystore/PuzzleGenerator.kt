package com.voxcom.spookystore

import kotlin.random.Random

/**
 * @param start the scrambled shelf given to the player.
 * @param scramble the swaps that produced it from a solved shelf. Replaying them in reverse
 *   order solves the puzzle, which is the proof that every puzzle is solvable.
 */
data class Puzzle(val start: List<MagicalItem>, val scramble: List<Pair<Cell, Cell>>)

class PuzzleGenerator(private val random: Random = Random.Default) {

    fun generate(): Puzzle {
        while (true) {
            val board = Board(solvedArrangement())
            val scramble = scramble(board)
            if (!board.isSolved()) return Puzzle(board.snapshot(), scramble)
        }
    }

    /**
     * Cuts a random path that visits every cell once into one run per item. Consecutive path
     * cells are neighbours, so every run is a connected group, often with an irregular shape.
     */
    fun solvedArrangement(): List<MagicalItem> {
        val run = randomCounts().flatMap { (item, copies) -> List(copies) { item } }
        val cells = MutableList(Board.CELL_COUNT) { run[0] }
        randomPath().forEachIndexed { i, cell -> cells[cell.index] = run[i] }
        return cells
    }

    /** Picks which kinds appear and how many of each. The counts always fill the shelf. */
    private fun randomCounts(): List<Pair<MagicalItem, Int>> {
        val kinds = MagicalItem.values().toList()
            .shuffled(random)
            .take(random.nextInt(MIN_KINDS, MagicalItem.values().size + 1))
        val counts = IntArray(kinds.size) { MIN_COPIES }
        repeat(Board.CELL_COUNT - counts.sum()) {
            val open = counts.indices.filter { counts[it] < MAX_COPIES }
            counts[open.random(random)]++
        }
        return kinds.mapIndexed { i, item -> item to counts[i] }
    }

    /** Starts with a zig-zag path and randomises it with "backbite" moves. */
    private fun randomPath(): List<Cell> {
        val path = MutableList(Board.CELL_COUNT) { i ->
            val row = i / Board.SIZE
            val col = i % Board.SIZE
            Cell(row, if (row % 2 == 0) col else Board.SIZE - 1 - col)
        }
        repeat(PATH_SHUFFLES) {
            if (random.nextBoolean()) path.reverse()
            // Link the path's head to a random neighbour, then reverse the part before it.
            val index = path.indexOf(path.first().neighbours().random(random))
            if (index > 1) path.subList(0, index).reverse()
        }
        return path
    }

    private fun scramble(board: Board): List<Pair<Cell, Cell>> {
        val pairs = (0 until Board.CELL_COUNT).map { Cell.fromIndex(it) }.flatMap { cell ->
            listOf(cell.step(Direction.RIGHT), cell.step(Direction.DOWN))
                .filter { it.isOnBoard }
                .map { cell to it }
        }
        val count = random.nextInt(MIN_SWAPS, MAX_SWAPS + 1)
        val done = ArrayList<Pair<Cell, Cell>>(count)
        while (done.size < count) {
            val pair = pairs.random(random)
            // Skip swaps that change nothing or simply undo the previous one.
            if (board[pair.first] == board[pair.second] || pair == done.lastOrNull()) continue
            board.swap(pair.first, pair.second)
            done.add(pair)
        }
        return done
    }

    companion object {
        const val MIN_SWAPS = 100
        const val MAX_SWAPS = 200
        const val MIN_KINDS = 5
        const val MIN_COPIES = 2
        const val MAX_COPIES = 6
        private const val PATH_SHUFFLES = 500
    }
}