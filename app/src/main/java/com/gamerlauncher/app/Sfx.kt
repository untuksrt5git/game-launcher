package com.gamerlauncher.app

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool

class Sfx(ctx: Context) {
    var enabled = true

    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        ).build()

    private val ids = mapOf(
        TAP to pool.load(ctx, R.raw.sfx_tap, 1),
        SELECT to pool.load(ctx, R.raw.sfx_select, 1),
        LAUNCH to pool.load(ctx, R.raw.sfx_launch, 1),
        LEVELUP to pool.load(ctx, R.raw.sfx_levelup, 1),
    )

    fun play(key: String, volume: Float = 1f) {
        if (!enabled) return
        ids[key]?.let { pool.play(it, volume, volume, 1, 0, 1f) }
    }

    fun release() = pool.release()

    companion object {
        const val TAP = "tap"
        const val SELECT = "select"
        const val LAUNCH = "launch"
        const val LEVELUP = "levelup"
    }
}
