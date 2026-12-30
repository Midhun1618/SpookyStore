package com.voxcom.spookystore

import kotlin.math.floor
import kotlin.math.min

data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top
    val centerX get() = (left + right) / 2
    val centerY get() = (top + bottom) / 2
    fun contains(x: Float, y: Float) = x >= left && x < right && y >= top && y < bottom
}

/**
 * Works out where everything goes inside the usable screen area. The design is measured in
 * units of a 360 x 640 portrait screen and scaled to fit, so nothing overlaps on short phones.
 */
class ScreenLayout(area: Box) {
    val unit = min(area.width / 360f, area.height / 640f)

    private val gridSize = min(area.width - 24 * unit, area.height - (HEADER + FOOTER) * unit)
    private val top = area.top + (area.height - gridSize - (HEADER + FOOTER) * unit) / 2
    private val centerX = area.centerX

    val titleY = top + 40 * unit
    val subtitleY = top + 70 * unit
    val dividerY = top + 90 * unit
    val movesBox = box(top + 102 * unit, 140f, 38f)
    val instructionY = top + 162 * unit

    val grid = Box(
        centerX - gridSize / 2, top + HEADER * unit,
        centerX + gridSize / 2, top + HEADER * unit + gridSize,
    )
    private val frame = 8 * unit
    val cellSize = (gridSize - frame * 2) / Board.SIZE

    val restartButton = Box(
        centerX - 156 * unit, grid.bottom + 24 * unit,
        centerX - 8 * unit, grid.bottom + 76 * unit,
    )
    val newShelfButton = Box(
        centerX + 8 * unit, restartButton.top,
        centerX + 156 * unit, restartButton.bottom,
    )
    val helpY = grid.bottom + 104 * unit
    val secondHelpY = grid.bottom + 126 * unit

    val victoryPanel = Box(
        centerX - 150 * unit, area.centerY - 140 * unit,
        centerX + 150 * unit, area.centerY + 140 * unit,
    )
    val playAgainButton = box(victoryPanel.bottom - 80 * unit, 200f, 54f)

    fun cellBox(cell: Cell): Box {
        val left = grid.left + frame + cell.col * cellSize
        val top = grid.top + frame + cell.row * cellSize
        return Box(left, top, left + cellSize, top + cellSize)
    }

    /** Converts a touch position to a board cell, or null if it is outside the cells. */
    fun cellAt(x: Float, y: Float): Cell? {
        val col = floor((x - grid.left - frame) / cellSize).toInt()
        val row = floor((y - grid.top - frame) / cellSize).toInt()
        return Cell(row, col).takeIf { it.isOnBoard }
    }

    private fun box(top: Float, widthUnits: Float, heightUnits: Float) = Box(
        centerX - widthUnits * unit / 2, top,
        centerX + widthUnits * unit / 2, top + heightUnits * unit,
    )

    private companion object {
        const val HEADER = 180f
        const val FOOTER = 140f
    }
}
