package com.screenless.app.ui

import android.animation.ValueAnimator
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition
import android.os.Vibrator
import android.os.VibratorManager
import com.screenless.app.R
import com.screenless.app.data.GameState

/** Sound and touch on a phone. Sounds follow the ringer: on silent or vibrate, nothing plays. */
class AndroidFeel private constructor(ctx: Context) : FeelDriver {
    private val audio = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val vib: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= 31) {
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Exception) {
        null
    }?.takeIf { it.hasVibrator() }

    private val pool = SoundPool.Builder()
        .setMaxStreams(10)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val ids: Map<String, Int> = SOUNDS.mapValues { pool.load(ctx, it.value, 1) }

    override fun play(name: String, rate: Float, volume: Float): Int {
        val id = ids[name] ?: return 0
        val am = audio
        if (am != null && am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return 0
        // Somebody else's music keeps the stage.
        val v = volume * (if (am?.isMusicActive == true) 0.5f else 0.9f)
        return pool.play(id, v, v, 1, 0, rate)
    }

    override fun stop(handle: Int) = pool.stop(handle)

    // ---------- touch ----------

    private class P(val prim: Int, val scale: Float, val wait: Int = 0)

    private val touch: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()

    /** Android ignores touch vibration from an app that is not on screen, so the send-off uses this one. */
    private val outside: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()

    private fun send(e: VibrationEffect, background: Boolean = false) {
        val v = vib ?: return
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                val use = if (background) VibrationAttributes.USAGE_NOTIFICATION else VibrationAttributes.USAGE_TOUCH
                v.vibrate(e, VibrationAttributes.createForUsage(use))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(e, if (background) outside else touch)
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Three grades of motor. Good ones play tuned primitives. Middling ones get the same rhythm as short pulses of
     * different strength. Cheap ones can only do on and off, so there strength becomes spacing and pulses stay very
     * short: a long buzz on a weak motor just feels broken.
     */
    private fun compose(strength: Float, ps: List<P>, timings: LongArray, amps: IntArray, simple: Int, background: Boolean = false) {
        val v = vib ?: return
        if (Build.VERSION.SDK_INT >= 31) {
            val need = ps.map { it.prim }.distinct().toIntArray()
            if (v.areAllPrimitivesSupported(*need)) {
                val c = VibrationEffect.startComposition()
                for (p in ps) c.addPrimitive(p.prim, (p.scale * strength).coerceIn(0.05f, 1f), p.wait)
                return send(c.compose(), background)
            }
        }
        if (v.hasAmplitudeControl()) {
            val a = IntArray(amps.size) { if (amps[it] == 0) 0 else (amps[it] * strength).toInt().coerceIn(20, 255) }
            return send(VibrationEffect.createWaveform(timings, a, -1), background)
        }
        if (strength < 0.4f) return
        if (Build.VERSION.SDK_INT >= 29) send(VibrationEffect.createPredefined(simple), background)
        else send(VibrationEffect.createOneShot(18, VibrationEffect.DEFAULT_AMPLITUDE), background)
    }

    override fun buzz(kind: Buzz, strength: Float) {
        if (vib == null) return
        val s = strength
        when (kind) {
            Buzz.TICK -> compose(s, listOf(P(TICK, 0.55f)), longArrayOf(0, 10), intArrayOf(0, 90), E_TICK)
            Buzz.SOFT -> compose(s, listOf(P(LOW, 0.7f)), longArrayOf(0, 16), intArrayOf(0, 80), E_TICK)
            Buzz.CLICK -> compose(s, listOf(P(CLICK, 0.75f)), longArrayOf(0, 14), intArrayOf(0, 170), E_CLICK)
            Buzz.HIT -> compose(s, listOf(P(CLICK, 0.9f)), longArrayOf(0, 16), intArrayOf(0, 210), E_CLICK)
            Buzz.HEAVY -> compose(s, listOf(P(THUD, 1f), P(TICK, 0.4f, 60)), longArrayOf(0, 34, 40, 14), intArrayOf(0, 255, 0, 110), E_HEAVY)
            Buzz.RIP -> compose(
                s, listOf(P(RISE, 0.8f), P(THUD, 1f), P(TICK, 0.5f, 50), P(TICK, 0.25f, 45)),
                longArrayOf(0, 18, 18, 22, 14, 26, 10, 40), intArrayOf(0, 90, 0, 150, 0, 210, 0, 255), E_HEAVY,
            )
            Buzz.HEART -> compose(s, listOf(P(THUD, 0.6f), P(LOW, 0.8f, 80)), longArrayOf(0, 24, 90, 18), intArrayOf(0, 170, 0, 110), E_CLICK)
            Buzz.LAUNCH -> compose(
                s, listOf(P(RISE, 1f), P(CLICK, 1f), P(TICK, 0.5f, 60), P(TICK, 0.3f, 80), P(TICK, 0.15f, 100)),
                longArrayOf(0, 26, 12, 34, 60, 12, 80, 10), intArrayOf(0, 160, 0, 255, 0, 120, 0, 60), E_HEAVY,
            )
            Buzz.COMMON -> compose(s, listOf(P(CLICK, 0.45f)), longArrayOf(0, 12), intArrayOf(0, 100), E_TICK)
            Buzz.RARE -> compose(s, listOf(P(CLICK, 0.7f), P(CLICK, 0.95f, 80)), longArrayOf(0, 16, 75, 22), intArrayOf(0, 160, 0, 220), E_DOUBLE)
            Buzz.EPIC -> compose(
                s, listOf(P(RISE, 0.8f), P(THUD, 1f), P(TICK, 0.6f, 70), P(TICK, 0.4f, 60)),
                longArrayOf(0, 20, 30, 28, 20, 42, 60, 14), intArrayOf(0, 140, 0, 200, 0, 255, 0, 120), E_HEAVY,
            )
            Buzz.MYTHIC -> compose(
                s,
                listOf(P(RISE, 1f), P(THUD, 1f), P(TICK, 0.7f, 90), P(TICK, 0.55f, 70), P(TICK, 0.4f, 70), P(THUD, 0.5f, 120)),
                longArrayOf(0, 24, 24, 45, 70, 16, 60, 14, 60, 12, 90, 30), intArrayOf(0, 180, 0, 255, 0, 170, 0, 140, 0, 110, 0, 170), E_HEAVY,
            )
            Buzz.WIN -> compose(
                s, listOf(P(CLICK, 0.5f), P(CLICK, 0.7f, 70), P(CLICK, 1f, 70)),
                longArrayOf(0, 14, 65, 16, 65, 24), intArrayOf(0, 120, 0, 170, 0, 235), E_DOUBLE,
            )
            Buzz.NOPE -> compose(s, listOf(P(LOW, 0.9f), P(LOW, 0.9f, 60)), longArrayOf(0, 18, 60, 18), intArrayOf(0, 140, 0, 140), E_DOUBLE)
        }
    }

    /** Two soft steps walking away, played by the service in the moment the screen goes dark. */
    fun sendOff() {
        if (Feel.buzzOn) {
            compose(1f, listOf(P(CLICK, 0.8f), P(TICK, 0.5f, 130)), longArrayOf(0, 20, 130, 14), intArrayOf(0, 190, 0, 90), E_DOUBLE, background = true)
        }
        Feel.play("away", volume = 0.7f)
    }

    companion object {
        private const val E_TICK = 2 // VibrationEffect.EFFECT_TICK
        private const val E_CLICK = 0 // VibrationEffect.EFFECT_CLICK
        private const val E_HEAVY = 5 // VibrationEffect.EFFECT_HEAVY_CLICK
        private const val E_DOUBLE = 1 // VibrationEffect.EFFECT_DOUBLE_CLICK

        private const val CLICK = Composition.PRIMITIVE_CLICK
        private const val TICK = Composition.PRIMITIVE_TICK
        private const val RISE = Composition.PRIMITIVE_QUICK_RISE
        private const val THUD = Composition.PRIMITIVE_THUD
        private const val LOW = Composition.PRIMITIVE_LOW_TICK

        private val SOUNDS = mapOf(
            "tap" to R.raw.tap, "tick" to R.raw.tick, "pop" to R.raw.pop, "swish" to R.raw.swish, "moss" to R.raw.moss,
            "nope" to R.raw.nope, "charge" to R.raw.charge, "launch" to R.raw.launch, "away" to R.raw.away, "hit" to R.raw.hit,
            "crit" to R.raw.crit, "roar" to R.raw.roar, "ko" to R.raw.ko, "drop" to R.raw.drop, "crack" to R.raw.crack,
            "upgrade" to R.raw.upgrade, "burst" to R.raw.burst, "rip" to R.raw.rip, "flip" to R.raw.flip, "common" to R.raw.common,
            "rare" to R.raw.rare, "epic" to R.raw.epic, "mythic" to R.raw.mythic, "suspense" to R.raw.suspense, "gem" to R.raw.gem,
            "win" to R.raw.win, "flame" to R.raw.flame, "grow" to R.raw.grow, "slip" to R.raw.slip, "dream" to R.raw.dream,
            "code" to R.raw.code,
        )

        @Volatile private var one: AndroidFeel? = null

        /** Moss was sent off; a lock before this time gets the send-off steps. */
        @Volatile var armedUntil = 0L

        /** Loads the sounds once and hooks them up. Cheap to call again. */
        fun init(ctx: Context): AndroidFeel = one ?: synchronized(this) {
            one ?: AndroidFeel(ctx.applicationContext).also {
                one = it
                Feel.driver = it
            }
        }

        fun apply(s: GameState) {
            Feel.soundOn = s.meta.soundOn
            Feel.buzzOn = s.meta.buzzOn
            // Someone who switched animations off for the whole phone means here too.
            Feel.calm = s.meta.calmOn || !ValueAnimator.areAnimatorsEnabled()
        }
    }
}

/** The sound and touch that belong to each rarity. */
fun rarityFeel(ordinal: Int) {
    val names = listOf("common", "rare", "epic", "mythic")
    val kinds = listOf(Buzz.COMMON, Buzz.RARE, Buzz.EPIC, Buzz.MYTHIC)
    val i = ordinal.coerceIn(0, 3)
    Feel.play(names[i])
    Feel.buzz(kinds[i])
}
