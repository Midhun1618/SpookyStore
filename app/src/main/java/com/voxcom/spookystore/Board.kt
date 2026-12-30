package com.voxcom.spookystore

import kotlin.math.abs

data class Cell(val row: Int, val col: Int) {
    val index: Int get() = row * Board.SIZE + col

    val isOnBoard: Boolean get() = row in 0 until Board.SIZE && col in 0 until Board.SIZE

    /** True only for horizontal or vertical neighbours; diagonals do not count. */
    fun isAdjacentTo(other: Cell): Boolean = abs(row - other.row) + abs(col - other.col) == 1

    fun step(direction: Direction): Cell = Cell(row + direction.dRow, col + direction.dCol)

    /** The on-board cells directly above, below, left and right of this one. */
    fun neighbours(): List<Cell> = Direction.values().map { step(it) }.filter { it.isOnBoard }

    companion object {
        fun fromIndex(index: Int) = Cell(index / Board.SIZE, index % Board.SIZE)
    }
}

enum class Direction(val dRow: Int, val dCol: Int) {
    UP(-1, 0), DOWN(1, 0), LEFT(0, -1), RIGHT(0, 1)
}

/** The 5x5 shelf, stored row by row. */
class Board(items: List<MagicalItem>) {
    private val cells: MutableList<MagicalItem> = items.toMutableList()

    init {
        require(cells.size == CELL_COUNT) { "A board needs $CELL_COUNT items, got ${cells.size}" }
    }

    operator fun get(cell: Cell): MagicalItem = cells[cell.index]

    fun snapshot(): List<MagicalItem> = cells.toList()

    fun swap(a: Cell, b: Cell) {
        val held = cells[a.index]
        cells[a.index] = cells[b.index]
        cells[b.index] = held
    }

    /** Win condition: every kind of item on the board forms one connected group. */
    fun isSolved(): Boolean = cells.distinct().all { isConnected(it) }

    /** Breadth-first flood fill from one copy of [item], then checks that it reached them all. */
    fun isConnected(item: MagicalItem): Boolean {
        val start = cells.indexOf(item)
        if (start < 0) return true

        val visited = BooleanArray(CELL_COUNT)
        val queue = ArrayDeque<Cell>()
        visited[start] = true
        queue.add(Cell.fromIndex(start))
        var reached = 0

        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            reached++
            for (next in cell.neighbours()) {
                if (!visited[next.index] && this[next] == item) {
                    visited[next.index] = true
                    queue.add(next)
                }
            }
        }
        return reached == cells.count { it == item }
    }

    companion object {
        const val SIZE = 5
        const val CELL_COUNT = SIZE * SIZE
    }
}
