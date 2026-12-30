package com.voxcom.spookystore

import kotlin.random.Random

enum class GameState { PLAYING, WON }

/** Owns all game data. The view only reads from here and reports what the player did. */
class GameManager(private val generator: PuzzleGenerator = PuzzleGenerator()) {

    private var start: List<MagicalItem> = emptyList()
    private lateinit var board: Board

    // Which picture each cell shows. It moves with its item and has no effect on the rules.
    private var looks = IntArray(Board.CELL_COUNT)
    private var lookShift = 0

    var moves = 0
        private set
    var selected: Cell? = null
        private set
    var state = GameState.PLAYING
        private set

    init {
        newShelf()
    }

    fun itemAt(cell: Cell): MagicalItem = board[cell]

    fun imageAt(cell: Cell): Int {
        val images = board[cell].images
        return images[looks[cell.index] % images.size]
    }

    /** Generates a new puzzle. */
    fun newShelf() {
        lookShift = Random.nextInt(12)
        load(generator.generate().start)
    }

    /** Puts the current puzzle back to how it began. */
    fun restart() = load(start)

    fun tap(cell: Cell) {
        if (state != GameState.PLAYING || !cell.isOnBoard) return
        val first = selected
        when {
            first == null -> selected = cell
            first == cell -> selected = null
            !trySwap(first, cell) -> selected = cell
        }
    }

    fun swipe(from: Cell, direction: Direction) {
        trySwap(from, from.step(direction))
    }

    /**
     * The single place where swaps are validated and applied, shared by tapping and swiping.
     * Swapping two identical items changes nothing, so it is not counted as a move.
     */
    fun trySwap(a: Cell, b: Cell): Boolean {
        if (state != GameState.PLAYING) return false
        if (!a.isOnBoard || !b.isOnBoard || !a.isAdjacentTo(b)) return false
        if (board[a] == board[b]) return false

        board.swap(a, b)
        looks[a.index] = looks[b.index].also { looks[b.index] = looks[a.index] }
        moves++
        selected = null
        if (board.isSolved()) state = GameState.WON
        return true
    }

    /** Everything needed to rebuild the game if Android recreates the activity. */
    fun save(): IntArray =
        (start + board.snapshot()).map { it.ordinal }.toIntArray() + looks + lookShift + moves

    fun restore(saved: IntArray) {
        if (saved.size != Board.CELL_COUNT * 3 + 2) return
        val items = saved.take(Board.CELL_COUNT * 2).map { MagicalItem.values()[it] }
        load(items.take(Board.CELL_COUNT))
        board = Board(items.drop(Board.CELL_COUNT))
        looks = saved.copyOfRange(Board.CELL_COUNT * 2, Board.CELL_COUNT * 3)
        lookShift = saved[saved.size - 2]
        moves = saved.last()
        if (board.isSolved()) state = GameState.WON
    }

    /** Also used by tests to set up a known shelf. */
    fun load(items: List<MagicalItem>) {
        start = items.toList()
        board = Board(items)
        // The first copy of a kind gets one picture, the second the next, and so on.
        looks = IntArray(items.size) { i -> lookShift + items.take(i).count { it == items[i] } }
        moves = 0
        selected = null
        state = if (board.isSolved()) GameState.WON else GameState.PLAYING
    }
}