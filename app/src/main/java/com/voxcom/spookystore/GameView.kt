package com.voxcom.spookystore

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.SoundEffectConstants
import android.view.View

/** Draws the game on a Canvas and turns touch events into game actions. */
class GameView(context: Context, private val game: GameManager) : View(context) {

    private enum class Button { RESTART, NEW_SHELF, PLAY_AGAIN }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var layout: ScreenLayout? = null

    private val plum = context.getColor(R.color.deep_plum)
    private val brown = context.getColor(R.color.dark_brown)
    private val burgundy = context.getColor(R.color.burgundy)
    private val gold = context.getColor(R.color.antique_gold)
    private val cream = context.getColor(R.color.cream)
    private val lavender = context.getColor(R.color.lavender)
    private val overlay = context.getColor(R.color.overlay)

    private val serif = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
    private val serifBold = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    private val serifItalic = Typeface.create(Typeface.SERIF, Typeface.ITALIC)

    private val glyphs: Map<MagicalItem, String> = MagicalItem.values().associateWith {
        if (Paint().hasGlyph(it.emoji)) it.emoji else it.fallbackEmoji
    }

    // The finger currently being tracked, and where it went down.
    private var pointerId = MotionEvent.INVALID_POINTER_ID
    private var downX = 0f
    private var downY = 0f
    private var downCell: Cell? = null
    private var downButton: Button? = null

    private var insetLeft = 0
    private var insetTop = 0
    private var insetRight = 0
    private var insetBottom = 0

    init {
        // Keep content clear of the status and navigation bars (edge-to-edge on Android 15+).
        @Suppress("DEPRECATION")
        setOnApplyWindowInsetsListener { _, insets ->
            insetLeft = insets.systemWindowInsetLeft
            insetTop = insets.systemWindowInsetTop
            insetRight = insets.systemWindowInsetRight
            insetBottom = insets.systemWindowInsetBottom
            updateLayout()
            insets
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = updateLayout()

    private fun updateLayout() {
        val area = Box(
            insetLeft.toFloat(), insetTop.toFloat(),
            (width - insetRight).toFloat(), (height - insetBottom).toFloat(),
        )
        if (area.width > 0 && area.height > 0) {
            layout = ScreenLayout(area)
            invalidate()
        }
    }

    // ---- Drawing ----

    override fun onDraw(canvas: Canvas) {
        val l = layout ?: return
        canvas.drawColor(plum)
        drawHeader(canvas, l)
        drawInfo(canvas, l)
        drawShelf(canvas, l)
        drawFooter(canvas, l)
        if (game.state == GameState.WON) drawVictory(canvas, l)
    }

    private fun drawHeader(canvas: Canvas, l: ScreenLayout) {
        val u = l.unit
        val x = l.grid.centerX
        text(canvas, string(R.string.title), x, l.titleY, 32 * u, gold, serifBold, 280 * u)
        text(canvas, string(R.string.subtitle), x, l.subtitleY, 16 * u, lavender, serifItalic, 320 * u)

        paint.color = gold
        paint.strokeWidth = 1.5f * u
        canvas.drawLine(x - 120 * u, l.dividerY, x - 18 * u, l.dividerY, paint)
        canvas.drawLine(x + 18 * u, l.dividerY, x + 120 * u, l.dividerY, paint)
        text(canvas, "\u2726", x, l.dividerY, 18 * u, gold)
        text(canvas, "\u263D", x - 162 * u, l.titleY - 8 * u, 26 * u, lavender)
        text(canvas, "\u2727", x + 162 * u, l.titleY - 8 * u, 24 * u, lavender)
    }

    private fun drawInfo(canvas: Canvas, l: ScreenLayout) {
        val u = l.unit
        panel(canvas, l.movesBox, burgundy, gold, 19 * u, 1.5f * u)
        text(
            canvas, context.getString(R.string.moves, game.moves),
            l.movesBox.centerX, l.movesBox.centerY, 18 * u, cream, serifBold,
        )
        text(
            canvas, string(R.string.instruction), l.grid.centerX, l.instructionY,
            14 * u, cream, serif, 340 * u,
        )
    }

    private fun drawShelf(canvas: Canvas, l: ScreenLayout) {
        val u = l.unit
        panel(canvas, l.grid, brown, gold, 12 * u, 2 * u)

        for (index in 0 until Board.CELL_COUNT) {
            val cell = Cell.fromIndex(index)
            val box = l.cellBox(cell)
            val item = game.itemAt(cell)
            val gap = l.cellSize * 0.05f
            val inner = Box(box.left + gap, box.top + gap, box.right - gap, box.bottom - gap)
            val corner = l.cellSize * 0.18f
            val isSelected = cell == game.selected

            panel(canvas, inner, item.tint.toInt(), lavender, corner, 1 * u)
            if (isSelected) {
                // Two rings, dark inside gold, so the selection shows on every cell colour.
                outline(canvas, inner, gold, corner, l.cellSize * 0.09f)
                val d = l.cellSize * 0.07f
                val ring = Box(inner.left + d, inner.top + d, inner.right - d, inner.bottom - d)
                outline(canvas, ring, burgundy, corner * 0.7f, l.cellSize * 0.045f)
            }
            text(
                canvas, glyphs.getValue(item), box.centerX, box.centerY,
                l.cellSize * if (isSelected) 0.58f else 0.52f, brown,
            )
        }
    }

    private fun drawFooter(canvas: Canvas, l: ScreenLayout) {
        val u = l.unit
        button(canvas, l.restartButton, string(R.string.restart), brown, u)
        button(canvas, l.newShelfButton, string(R.string.new_shelf), burgundy, u)
        val x = l.grid.centerX
        text(canvas, string(R.string.help_tap), x, l.helpY, 13 * u, lavender, serif, 340 * u)
        text(canvas, string(R.string.help_swipe), x, l.secondHelpY, 13 * u, lavender, serif, 340 * u)
    }

    private fun drawVictory(canvas: Canvas, l: ScreenLayout) {
        val u = l.unit
        paint.style = Paint.Style.FILL
        paint.color = overlay
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

        val box = l.victoryPanel
        val x = box.centerX
        panel(canvas, box, brown, gold, 20 * u, 3 * u)
        text(canvas, "\u2726  \u263D  \u2726", x, box.top + 38 * u, 24 * u, gold)
        text(canvas, string(R.string.victory_title), x, box.top + 86 * u, 34 * u, gold, serifBold, 260 * u)
        text(canvas, string(R.string.victory_message), x, box.top + 128 * u, 16 * u, lavender, serifItalic)
        text(
            canvas, context.getString(R.string.victory_moves, game.moves),
            x, box.top + 166 * u, 20 * u, cream, serif, 260 * u,
        )
        button(canvas, l.playAgainButton, string(R.string.play_again), burgundy, u)
    }

    private fun button(canvas: Canvas, box: Box, label: String, fill: Int, u: Float) {
        panel(canvas, box, fill, gold, 14 * u, 2 * u)
        text(canvas, label, box.centerX, box.centerY, 19 * u, cream, serifBold, box.width - 12 * u)
    }

    private fun panel(canvas: Canvas, box: Box, fill: Int, border: Int, corner: Float, stroke: Float) {
        rect.set(box.left, box.top, box.right, box.bottom)
        paint.style = Paint.Style.FILL
        paint.color = fill
        canvas.drawRoundRect(rect, corner, corner, paint)
        outline(canvas, box, border, corner, stroke)
    }

    private fun outline(canvas: Canvas, box: Box, color: Int, corner: Float, stroke: Float) {
        rect.set(box.left, box.top, box.right, box.bottom)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.color = color
        canvas.drawRoundRect(rect, corner, corner, paint)
        paint.style = Paint.Style.FILL
    }

    /** Draws text centred on (x, y), shrinking it if it is wider than [maxWidth]. */
    private fun text(
        canvas: Canvas, value: String, x: Float, y: Float, size: Float, color: Int,
        face: Typeface = serif, maxWidth: Float = Float.MAX_VALUE,
    ) {
        paint.style = Paint.Style.FILL
        paint.color = color
        paint.typeface = face
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = size
        val measured = paint.measureText(value)
        if (measured > maxWidth) paint.textSize = size * maxWidth / measured
        canvas.drawText(value, x, y - (paint.ascent() + paint.descent()) / 2, paint)
    }

    private fun string(id: Int): String = context.getString(id)

    // ---- Input ----

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val l = layout ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pointerId = event.getPointerId(0)
                downX = event.x
                downY = event.y
                downButton = buttonAt(l, downX, downY)
                downCell = if (game.state == GameState.PLAYING) l.cellAt(downX, downY) else null
            }
            // Only the first finger counts; this runs when it lifts, even if others are down.
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val index = event.actionIndex
                if (event.getPointerId(index) == pointerId) {
                    release(l, event.getX(index), event.getY(index))
                    resetTouch()
                }
            }
            MotionEvent.ACTION_CANCEL -> resetTouch()
        }
        return true
    }

    private fun release(l: ScreenLayout, x: Float, y: Float) {
        val button = downButton
        val cell = downCell
        if (button != null) {
            if (buttonAt(l, x, y) != button) return
            if (button == Button.RESTART) game.restart() else game.newShelf()
            playSoundEffect(SoundEffectConstants.CLICK)
        } else if (cell != null) {
            val movesBefore = game.moves
            when (val gesture = Gesture.classify(x - downX, y - downY, l.cellSize)) {
                Gesture.Tap -> game.tap(cell)
                is Gesture.Swipe -> game.swipe(cell, gesture.direction)
                Gesture.Rejected -> return
            }
            if (game.moves != movesBefore) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
        invalidate()
    }

    private fun buttonAt(l: ScreenLayout, x: Float, y: Float): Button? = when {
        game.state == GameState.WON ->
            Button.PLAY_AGAIN.takeIf { l.playAgainButton.contains(x, y) }
        l.restartButton.contains(x, y) -> Button.RESTART
        l.newShelfButton.contains(x, y) -> Button.NEW_SHELF
        else -> null
    }

    private fun resetTouch() {
        pointerId = MotionEvent.INVALID_POINTER_ID
        downCell = null
        downButton = null
    }
}
