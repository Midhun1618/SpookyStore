package com.voxcom.spookystore

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

sealed class Gesture {
    object Tap : Gesture()
    data class Swipe(val direction: Direction) : Gesture()
    object Rejected : Gesture()

    companion object {
        // Distances are fractions of one cell, so the feel is the same on every screen.
        private const val TAP_LIMIT = 0.3f
        private const val MULTI_CELL_LIMIT = 1.5f
        // tan(30 degrees): a swipe must be within 30 degrees of straight.
        private const val MAX_SLANT = 0.577f

        fun classify(dx: Float, dy: Float, cellSize: Float): Gesture {
            if (hypot(dx, dy) < cellSize * TAP_LIMIT) return Tap
            val long = max(abs(dx), abs(dy))
            val short = min(abs(dx), abs(dy))
            if (short > long * MAX_SLANT || long > cellSize * MULTI_CELL_LIMIT) return Rejected
            val direction = if (abs(dx) > abs(dy)) {
                if (dx > 0) Direction.RIGHT else Direction.LEFT
            } else {
                if (dy > 0) Direction.DOWN else Direction.UP
            }
            return Swipe(direction)
        }
    }
}
