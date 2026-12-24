package com.screenless.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale

/** The vocabulary of touches. Each platform turns these into whatever its hardware does best. */
enum class Buzz { TICK, SOFT, CLICK, HIT, HEAVY, RIP, HEART, LAUNCH, COMMON, RARE, EPIC, MYTHIC, WIN, NOPE }

/** What a platform has to provide. */
interface FeelDriver {
    /** [rate] 0.5..2 bends the pitch. Returns a handle for [stop], or 0. */
    fun play(name: String, rate: Float, volume: Float): Int
    fun stop(handle: Int)
    fun buzz(kind: Buzz, strength: Float)
}

/**
 * Sound and touch for the whole game, called in the same frame as the thing you see.
 *
 * Two rules keep it from turning into noise. Everyday taps stay almost silent, so the big moments stand out.
 * And how big a moment gets depends on what was earned, never on luck dressed up as a win.
 */
object Feel {
    var driver: FeelDriver? = null
    var soundOn: Boolean = true
    var buzzOn: Boolean = true

    /** Less motion: no shaking, no flashing, small bursts. */
    var calm: Boolean by mutableStateOf(false)

    fun play(name: String, rate: Float = 1f, volume: Float = 1f): Int =
        if (soundOn) driver?.play(name, rate.coerceIn(0.5f, 2f), volume.coerceIn(0f, 1f)) ?: 0 else 0

    fun stop(handle: Int) {
        if (handle != 0) driver?.stop(handle)
    }

    fun buzz(kind: Buzz, strength: Float = 1f) {
        if (buzzOn) driver?.buzz(kind, strength.coerceIn(0f, 1f))
    }

    /** The light tap under every button. */
    fun tap() {
        play("tap", volume = 0.45f)
        buzz(Buzz.TICK)
    }

    fun nope() {
        play("nope", volume = 0.7f)
        buzz(Buzz.NOPE)
    }

    fun win() {
        play("win")
        buzz(Buzz.WIN)
    }

    /** Climbs a five-note scale, so a run of hits turns into a tune. Holds at the top. */
    fun step(i: Int): Float = SCALE[i.coerceIn(0, SCALE.lastIndex)]
    private val SCALE = floatArrayOf(0.749f, 0.841f, 0.944f, 1f, 1.122f, 1.26f, 1.498f, 1.682f, 1.888f, 2f)
}

/**
 * For motion that carries time and not only looks, like holding a button or the beat of a fight.
 * It runs at its real speed even when the phone's animations are switched off, where others jump to the end.
 */
object RealTime : MotionDurationScale {
    override val scaleFactor = 1f
}

/** Waits on the frame clock, so timelines stay in step with what is drawn. */
suspend fun pause(ms: Int) {
    if (ms <= 0) return
    val start = withFrameNanos { it }
    while (withFrameNanos { it } - start < ms * 1_000_000L) Unit
}

/** The sound and touch that belong to each rarity. */
fun rarityFeel(ordinal: Int) {
    val names = listOf("common", "rare", "epic", "mythic")
    val kinds = listOf(Buzz.COMMON, Buzz.RARE, Buzz.EPIC, Buzz.MYTHIC)
    val i = ordinal.coerceIn(0, 3)
    Feel.play(names[i])
    Feel.buzz(kinds[i])
}
