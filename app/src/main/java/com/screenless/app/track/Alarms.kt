package com.screenless.app.track

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.screenless.app.data.GameState
import com.screenless.app.engine.Rules
import kotlin.math.max
import kotlin.math.min

/**
 * Wakes the app at the moment something is about to happen (a pack reaching its next tier, a streak
 * milestone) even if the phone has been asleep. Inexact alarms: no special permission needed.
 */
object Alarms {
    fun schedule(ctx: Context, s: GameState, now: Long) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        var next = now + 30 * 60_000L
        if (s.track.permitted) {
            if (!s.track.screenOn && !s.track.shield) {
                val th = Rules.TIER_AT.firstOrNull { it > s.forge.charge }
                if (th != null) next = min(next, now + ((th - s.forge.charge) * 60_000.0).toLong() + 2_000L)
            }
            // Refresh the quiet status when Moss reaches his next stop.
            if ((!s.track.screenOn || s.track.keyguard) && !s.track.shield) {
                val stop = Rules.TRIP_BANDS.firstOrNull { it > s.adv.tripMin.toInt() }
                if (stop != null) next = min(next, now + ((stop - s.adv.tripMin) * 60_000.0).toLong() + 2_000L)
            }
            val h = Rules.streakHours(s.meta.cleanSince, now)
            val nm = Rules.MILESTONES.firstOrNull { it > h }
            if (nm != null && s.meta.cleanSince > 0L) next = min(next, s.meta.cleanSince + nm * 3_600_000L + 2_000L)
        }
        next = max(next, now + 60_000L)
        val pi = PendingIntent.getBroadcast(
            ctx, 7, Intent(ctx, AlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
        } catch (_: SecurityException) {
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pr = goAsync()
        Thread {
            try {
                Sync.run(context, "alarm")
            } finally {
                pr.finish()
            }
        }.start()
    }
}
