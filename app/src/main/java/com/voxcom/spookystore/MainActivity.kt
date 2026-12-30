package com.voxcom.spookystore

import android.app.Activity
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Bundle

class MainActivity : Activity() {

    private val game = GameManager()

    private var music: MediaPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.getIntArray(KEY_GAME)?.let { game.restore(it) }
        setContentView(GameView(this, game))

        volumeControlStream = AudioManager.STREAM_MUSIC
        music = MediaPlayer.create(this, R.raw.bgm)?.apply {
            isLooping = true
            setVolume(0.6f, 0.6f)
            seekTo(savedInstanceState?.getInt(KEY_MUSIC) ?: 0)
        }
    }

    override fun onResume() {
        super.onResume()
        music?.start()
    }

    override fun onPause() {
        music?.pause()
        super.onPause()
    }

    override fun onDestroy() {
        music?.release()
        music = null
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putIntArray(KEY_GAME, game.save())
        music?.let { outState.putInt(KEY_MUSIC, it.currentPosition) }
    }

    private companion object {
        const val KEY_GAME = "game"
        const val KEY_MUSIC = "music"
    }
}