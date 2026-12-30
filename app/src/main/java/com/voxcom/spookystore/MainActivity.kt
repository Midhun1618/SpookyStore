package com.voxcom.spookystore

import android.app.Activity
import android.os.Bundle

class MainActivity : Activity() {

    private val game = GameManager()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.getIntArray(KEY_GAME)?.let { game.restore(it) }
        setContentView(GameView(this, game))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putIntArray(KEY_GAME, game.save())
    }

    private companion object {
        const val KEY_GAME = "game"
    }
}
