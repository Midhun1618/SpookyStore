package com.voxcom.spookystore

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** A looping music-box tune built in code, so the app needs no audio file. */
class MusicPlayer(context: Context) {

    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var track: AudioTrack? = null
    private var active = false
    private var released = false

    var enabled = prefs.getBoolean("music", true)
        private set

    init {
        val main = Handler(Looper.getMainLooper())
        thread {
            val samples = compose()
            main.post { if (!released) prepare(samples) }
        }
    }

    fun toggle() {
        enabled = !enabled
        prefs.edit().putBoolean("music", enabled).apply()
        update()
    }

    fun resume() {
        active = true
        update()
    }

    fun pause() {
        active = false
        update()
    }

    fun release() {
        released = true
        track?.release()
        track = null
    }

    private fun update() {
        val t = track ?: return
        if (active && enabled) t.play() else if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.pause()
    }

    private fun prepare(samples: ShortArray) {
        val t = AudioTrack(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build(),
            AudioFormat.Builder()
                .setSampleRate(RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build(),
            samples.size * 2,
            AudioTrack.MODE_STATIC,
            AudioManager.AUDIO_SESSION_ID_GENERATE,
        )
        t.write(samples, 0, samples.size)
        t.setLoopPoints(0, samples.size, -1)
        track = t
        // Don't talk over music the player already has on.
        if (!audio.isMusicActive) update()
    }

    private fun compose(): ShortArray {
        val beat = RATE * 2 / 5
        val mix = FloatArray(beat * MELODY.size)

        // Notes that ring past the end wrap to the start, so the loop has no click.
        fun note(midi: Int, start: Int, seconds: Float, volume: Float, decay: Float) {
            val step = 2 * PI * 440 * 2.0.pow((midi - 69) / 12.0) / RATE
            val length = (seconds * RATE).toInt()
            for (i in 0 until length) {
                val attack = min(1f, i / 200f)
                val fade = min(1f, (length - i) / 400f)
                val envelope = attack * fade * exp(-decay * i / RATE)
                val wave = sin(step * i) + 0.3 * sin(step * i * 2) + 0.1 * sin(step * i * 3)
                mix[(start + i) % mix.size] += (wave * envelope * volume).toFloat()
            }
        }

        MELODY.forEachIndexed { i, midi -> if (midi > 0) note(midi, i * beat, 1.2f, 0.16f, 3.5f) }
        BASS.forEachIndexed { bar, midi ->
            note(midi, bar * 6 * beat, 2.4f, 0.14f, 1.2f)
            note(midi + 7, (bar * 6 + 3) * beat, 1.2f, 0.07f, 2f)
        }
        return ShortArray(mix.size) { (mix[it].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort() }
    }

    private companion object {
        const val RATE = 22050

        // A slow waltz in A minor as MIDI note numbers; 0 is a rest.
        val MELODY = intArrayOf(
            76, 0, 81, 0, 84, 83, 81, 0, 76, 0, 0, 0,
            77, 0, 81, 0, 86, 84, 83, 0, 80, 0, 0, 0,
            76, 0, 81, 0, 84, 86, 88, 0, 87, 88, 84, 0,
            83, 0, 80, 0, 76, 80, 81, 0, 0, 0, 0, 0,
        )
        val BASS = intArrayOf(45, 45, 50, 52, 45, 48, 52, 45)
    }
}