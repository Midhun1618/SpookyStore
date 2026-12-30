package com.voxcom.spookystore

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.SoundEffectConstants
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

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

    private val bitmaps: Map<Int, Bitmap> = MagicalItem.values()
        .flatMap { it.images.toList() }
        .associateWith { loadBitmap(it) }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    /** The swap being animated: the moved item hops to [to] while the other slides to [from]. */
    private class Move(val from: Cell, val to: Cell) {
        var progress = 0f
    }

    private var move: Move? = null
    private var animator: ValueAnimator? = null

    // Sounds are looked up by name, so the game still builds before the files are added.
    private val sounds = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val moveSound = loadSound("sfx_move")
    private val connectSound = loadSound("sfx_connect")
    private val giggleSound = loadSound("sfx_giggle")

    private var wave: Float? = null
    private var waveAnimator: ValueAnimator? = null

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
        if (game.state == GameState.WON && move == null && wave == null) drawVictory(canvas, l)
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

        val moving = move
        val resting = (0 until Board.CELL_COUNT).map { Cell.fromIndex(it) }
            .filter { moving == null || (it != moving.from && it != moving.to) }
        for (cell in resting) {
            giggling(canvas, l, cell) { drawBack(canvas, l, cell, l.cellBox(cell), cell == game.selected) }
        }
        val links = links().filter { it.first in resting && it.second in resting }
        for ((first, second) in links) drawLink(canvas, l, first, second)
        for (cell in resting) {
            giggling(canvas, l, cell) { drawItem(canvas, l, cell, l.cellBox(cell), cell == game.selected) }
        }
        if (moving != null) drawMove(canvas, l, moving)
        // Keeps the sparkles travelling along the links.
        if (links.isNotEmpty() && game.state != GameState.WON) postInvalidateOnAnimation()
    }

    /** Draws the item now stored at [cell] inside [box], which may be away from its cell. */
    private fun drawTile(canvas: Canvas, l: ScreenLayout, cell: Cell, box: Box, isSelected: Boolean) {
        drawBack(canvas, l, cell, box, isSelected)
        drawItem(canvas, l, cell, box, isSelected)
    }

    private fun drawBack(canvas: Canvas, l: ScreenLayout, cell: Cell, box: Box, isSelected: Boolean) {
        val u = l.unit
        val gap = l.cellSize * 0.05f
        val inner = Box(box.left + gap, box.top + gap, box.right - gap, box.bottom - gap)
        val corner = l.cellSize * 0.18f

        panel(canvas, inner, game.itemAt(cell).tint.toInt(), lavender, corner, 1 * u)
        if (isSelected) {
            // Two rings, dark inside gold, so the selection shows on every cell colour.
            outline(canvas, inner, gold, corner, l.cellSize * 0.09f)
            val d = l.cellSize * 0.07f
            val ring = Box(inner.left + d, inner.top + d, inner.right - d, inner.bottom - d)
            outline(canvas, ring, burgundy, corner * 0.7f, l.cellSize * 0.045f)
        }
    }

    private fun drawItem(canvas: Canvas, l: ScreenLayout, cell: Cell, box: Box, isSelected: Boolean) {
        val size = l.cellSize * if (isSelected) 0.84f else 0.76f
        drawImage(canvas, bitmaps.getValue(game.imageAt(cell)), box.centerX, box.centerY, size)
    }

    /** Every pair of side-by-side or stacked cells that hold the same kind of item. */
    private fun links(): List<Pair<Cell, Cell>> {
        val cells = (0 until Board.CELL_COUNT).map { Cell.fromIndex(it) }
        return cells.flatMap { a ->
            cells.filter { b ->
                val right = b.row == a.row && b.col == a.col + 1
                val below = b.col == a.col && b.row == a.row + 1
                (right || below) && game.itemAt(a) == game.itemAt(b)
            }.map { a to it }
        }
    }

    private fun drawLink(canvas: Canvas, l: ScreenLayout, first: Cell, second: Cell) {
        val a = l.cellBox(first)
        val b = l.cellBox(second)
        val size = l.cellSize
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        // Wide faint strokes under a thin bright one give a glow.
        for ((color, width) in listOf(0x559B5CFF to 0.24f, 0xAAC9A0FF.toInt() to 0.13f, 0xFFFFF4C2.toInt() to 0.05f)) {
            paint.color = color
            paint.strokeWidth = size * width
            canvas.drawLine(a.centerX, a.centerY, b.centerX, b.centerY, paint)
        }
        paint.style = Paint.Style.FILL
        paint.color = 0xFFFFFFFF.toInt()
        val time = SystemClock.uptimeMillis() % 900 / 900f
        for (i in 0..2) {
            val p = (time + i / 3f) % 1f
            val twinkle = size * 0.035f * sin(p * PI.toFloat())
            canvas.drawCircle(
                a.centerX + (b.centerX - a.centerX) * p,
                a.centerY + (b.centerY - a.centerY) * p,
                twinkle,
                paint,
            )
        }
        paint.strokeCap = Paint.Cap.BUTT
    }

    /** Runs [draw] with the victory giggle applied, as it ripples from the top left to the bottom right. */
    private inline fun giggling(canvas: Canvas, l: ScreenLayout, cell: Cell, draw: () -> Unit) {
        val progress = wave
        if (progress == null) {
            draw()
            return
        }
        // The far corner (row 4 + column 4) starts last.
        val p = phase(progress, (cell.row + cell.col) / 8f * 0.6f, (cell.row + cell.col) / 8f * 0.6f + 0.4f)
        val fade = sin(p * PI.toFloat())
        val shake = sin(p * 6 * PI.toFloat()) * fade
        val box = l.cellBox(cell)
        canvas.save()
        canvas.translate(0f, -l.cellSize * 0.25f * fade)
        canvas.rotate(12f * shake, box.centerX, box.centerY)
        canvas.scale(1 + 0.15f * fade + 0.08f * shake, 1 + 0.15f * fade - 0.08f * shake, box.centerX, box.centerY)
        draw()
        canvas.restore()
    }

    private fun startWave() {
        play(giggleSound)
        wave = 0f
        waveAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = WAVE_MILLIS
            interpolator = LinearInterpolator()
            addUpdateListener {
                val value = it.animatedValue as Float
                wave = if (value < 1f) value else null
                invalidate()
            }
            start()
        }
    }

    private fun loadSound(name: String): Int {
        val id = resources.getIdentifier(name, "raw", context.packageName)
        return if (id == 0) 0 else sounds.load(context, id, 1)
    }

    private fun play(sound: Int) {
        if (sound != 0) sounds.play(sound, 1f, 1f, 1, 0, 1f)
    }

    private fun drawMove(canvas: Canvas, l: ScreenLayout, m: Move) {
        val t = m.progress
        val start = l.cellBox(m.from)
        val end = l.cellBox(m.to)
        val size = l.cellSize

        val lift = phase(t, 0f, LIFT_END)
        val travel = smooth(phase(t, LIFT_END, TRAVEL_END))
        val drop = phase(t, TRAVEL_END, DROP_END)
        val settle = phase(t, DROP_END, 1f)

        // The other item slides underneath to the vacated cell.
        val otherX = end.left + (start.left - end.left) * travel
        val otherY = end.top + (start.top - end.top) * travel
        drawTile(canvas, l, m.from, Box(otherX, otherY, otherX + size, otherY + size), false)

        // Height above the shelf: springs up with a little overshoot, then falls faster and faster.
        val overshoot = 1 + 2.7f * (lift - 1) * (lift - 1) * (lift - 1) +
                1.7f * (lift - 1) * (lift - 1)
        val height = overshoot * (1 - drop * drop)

        val x = start.left + (end.left - start.left) * travel
        val y = start.top + (end.top - start.top) * travel

        // Shadow left on the shelf, smaller and fainter the higher the tile is.
        val radius = size * (0.42f - 0.1f * height)
        val shadowY = y + size * 0.86f
        rect.set(x + size / 2 - radius, shadowY - radius / 4, x + size / 2 + radius, shadowY + radius / 4)
        paint.style = Paint.Style.FILL
        paint.color = 0x66000000
        canvas.drawOval(rect, paint)

        // Damped oscillation after landing: wide and flat, then tall and thin, dying away.
        val wobble = if (settle > 0f) {
            0.28f * exp(-3.5f * settle) * sin(settle * 6 * PI.toFloat()) * (1 - settle)
        } else {
            0f
        }
        // Stretch while falling, so the impact reads as cartoon squash and stretch.
        val stretch = 0.14f * sin(drop * PI.toFloat() / 2) * (if (settle > 0f) 0f else 1f)
        val grow = 1 + 0.25f * height
        val tilt = (if (m.to.col < m.from.col) -14f else 14f) * sin(travel * PI.toFloat())
        val swing = 7f * sin(settle * 5 * PI.toFloat()) * (1 - settle) * (1 - settle)

        val centerX = x + size / 2
        val bottom = y + size - size * 0.55f * height
        canvas.save()
        canvas.rotate(tilt + swing, centerX, bottom - size / 2)
        // Scaling around the bottom edge keeps the tile planted while it squashes.
        canvas.scale(grow * (1 + wobble - stretch), grow * (1 - wobble + stretch), centerX, bottom)
        drawTile(canvas, l, m.to, Box(x, bottom - size, x + size, bottom), false)
        canvas.restore()
    }

    /** How far [t] has got through the stage from [begin] to [end], from 0 to 1. */
    private fun phase(t: Float, begin: Float, end: Float) = ((t - begin) / (end - begin)).coerceIn(0f, 1f)

    private fun smooth(p: Float) = (1 - cos(p * PI.toFloat())) / 2

    private fun startMove(from: Cell, to: Cell, connects: Boolean) {
        stopMove()
        val next = Move(from, to)
        move = next
        play(moveSound)
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = MOVE_MILLIS
            interpolator = LinearInterpolator()
            addUpdateListener {
                next.progress = it.animatedValue as Float
                if (next.progress >= 1f && move === next) {
                    move = null
                    if (connects) play(connectSound)
                    if (game.state == GameState.WON) startWave()
                }
                invalidate()
            }
            start()
        }
    }

    private fun stopMove() {
        animator?.cancel()
        animator = null
        move = null
        waveAnimator?.cancel()
        waveAnimator = null
        wave = null
    }

    override fun onDetachedFromWindow() {
        stopMove()
        sounds.release()
        super.onDetachedFromWindow()
    }

    /** Draws [bitmap] centred on (x, y), fitted inside a square of side [size]. */
    private fun drawImage(canvas: Canvas, bitmap: Bitmap, x: Float, y: Float, size: Float) {
        val scale = size / maxOf(bitmap.width, bitmap.height)
        val halfW = bitmap.width * scale / 2
        val halfH = bitmap.height * scale / 2
        rect.set(x - halfW, y - halfH, x + halfW, y + halfH)
        canvas.drawBitmap(bitmap, null, rect, bitmapPaint)
    }

    /** Decodes a drawable at roughly cell size, so large artwork does not exhaust memory. */
    private fun loadBitmap(id: Int): Bitmap {
        val options = BitmapFactory.Options().apply {
            inScaled = false
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeResource(resources, id, options)
        var sample = 1
        while (maxOf(options.outWidth, options.outHeight) / (sample * 2) >= 256) sample *= 2
        options.inSampleSize = sample
        options.inJustDecodeBounds = false
        return BitmapFactory.decodeResource(resources, id, options)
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
            stopMove()
            if (button == Button.RESTART) game.restart() else game.newShelf()
            playSoundEffect(SoundEffectConstants.CLICK)
        } else if (cell != null) {
            val movesBefore = game.moves
            val selectedBefore = game.selected
            val linksBefore = links().map { it to game.itemAt(it.first) }.toSet()
            var from = cell
            var to = cell
            when (val gesture = Gesture.classify(x - downX, y - downY, l.cellSize)) {
                Gesture.Tap -> {
                    from = selectedBefore ?: cell
                    game.tap(cell)
                }
                is Gesture.Swipe -> {
                    to = cell.step(gesture.direction)
                    game.swipe(cell, gesture.direction)
                }
                Gesture.Rejected -> return
            }
            if (game.moves != movesBefore) {
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                val connects = links().any { (it to game.itemAt(it.first)) !in linksBefore }
                startMove(from, to, connects)
            }
        }
        invalidate()
    }

    private fun buttonAt(l: ScreenLayout, x: Float, y: Float): Button? = when {
        game.state == GameState.WON ->
            Button.PLAY_AGAIN.takeIf { move == null && wave == null && l.playAgainButton.contains(x, y) }
        l.restartButton.contains(x, y) -> Button.RESTART
        l.newShelfButton.contains(x, y) -> Button.NEW_SHELF
        else -> null
    }

    private fun resetTouch() {
        pointerId = MotionEvent.INVALID_POINTER_ID
        downCell = null
        downButton = null
    }

    private companion object {
        // Total length of a swap, and where each stage ends as a fraction of it.
        const val MOVE_MILLIS = 850L
        const val LIFT_END = 0.18f
        const val TRAVEL_END = 0.48f
        const val DROP_END = 0.60f
        const val WAVE_MILLIS = 1600L
    }
}