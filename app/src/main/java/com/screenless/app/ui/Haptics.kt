package com.screenless.app.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import com.screenless.app.data.Rarity

/**
 * The feel of the game. Every rarity has its own pattern, so you can tell what you pulled with your eyes closed.
 */
object Haptics {

    private fun vib(ctx: Context): Vibrator? {
        return try {
            if (Build.VERSION.SDK_INT >= 31) {
                (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Timings in ms alternate off, on, off, on... Amplitudes are 0..255 for each step. */
    private fun wave(ctx: Context, timings: LongArray, amps: IntArray) {
        val v = vib(ctx) ?: return
        if (!v.hasVibrator()) return
        try {
            if (v.hasAmplitudeControl()) {
                v.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
            } else {
                v.vibrate(VibrationEffect.createWaveform(timings, -1))
            }
        } catch (_: Exception) {
        }
    }

    /** The tiny tap under every button. Uses the phone's own tuned effect, so it feels native. */
    fun tap(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    /** A crisp tick for scrubbing, counting and selection changes. */
    fun detent(view: View) {
        view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else HapticFeedbackConstants.CLOCK_TICK)
    }

    fun confirm(view: View) {
        view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun reject(view: View) {
        view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
    }

    /** One short pulse. [amp] 1..255. */
    fun tick(ctx: Context, amp: Int = 120) {
        val v = vib(ctx) ?: return
        if (!v.hasVibrator()) return
        try {
            val a = if (v.hasAmplitudeControl()) amp.coerceIn(1, 255) else VibrationEffect.DEFAULT_AMPLITUDE
            v.vibrate(VibrationEffect.createOneShot(14, a))
        } catch (_: Exception) {
        }
    }

    fun click(ctx: Context) {
        val v = vib(ctx) ?: return
        try {
            if (Build.VERSION.SDK_INT >= 29) v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            else tick(ctx, 140)
        } catch (_: Exception) {
        }
    }

    /** The pack tears open. A rising rumble ending in a thump. */
    fun rip(ctx: Context) {
        wave(
            ctx,
            longArrayOf(0, 30, 20, 40, 20, 60, 20, 90, 25, 160),
            intArrayOf(0, 80, 0, 120, 0, 170, 0, 220, 0, 255),
        )
    }

    /** The slow build before a big card flips. */
    fun buildup(ctx: Context, r: Rarity) {
        if (r == Rarity.MYTHIC) {
            wave(
                ctx,
                longArrayOf(0, 40, 90, 40, 260, 45, 70, 45, 220, 50, 60, 50, 160, 60, 50, 60, 120, 400),
                intArrayOf(0, 90, 0, 140, 0, 110, 0, 170, 0, 140, 0, 200, 0, 170, 0, 230, 0, 255),
            )
        } else {
            wave(
                ctx,
                longArrayOf(0, 35, 110, 40, 90, 45, 70, 90),
                intArrayOf(0, 90, 0, 130, 0, 170, 0, 220),
            )
        }
    }

    /** When a card lands face-up. Rarer means richer. */
    fun reveal(ctx: Context, r: Rarity) {
        when (r) {
            Rarity.COMMON -> tick(ctx, 70)
            Rarity.RARE -> wave(ctx, longArrayOf(0, 22, 45, 34), intArrayOf(0, 130, 0, 190))
            Rarity.EPIC -> wave(ctx, longArrayOf(0, 28, 40, 38, 40, 70), intArrayOf(0, 150, 0, 210, 0, 255))
            Rarity.MYTHIC -> wave(
                ctx,
                longArrayOf(0, 60, 50, 60, 50, 80, 60, 140, 40, 420),
                intArrayOf(0, 200, 0, 230, 0, 255, 0, 255, 0, 180),
            )
        }
    }

    fun success(ctx: Context) {
        wave(ctx, longArrayOf(0, 20, 40, 30, 40, 60), intArrayOf(0, 120, 0, 170, 0, 230))
    }

    fun error(ctx: Context) {
        wave(ctx, longArrayOf(0, 60, 60, 60), intArrayOf(0, 200, 0, 200))
    }
}
