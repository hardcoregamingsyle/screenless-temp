package com.screenless.app.track

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.screenless.app.MainActivity
import com.screenless.app.R
import com.screenless.app.data.GameState
import com.screenless.app.data.Store
import com.screenless.app.engine.Raid
import com.screenless.app.engine.Rules
import kotlin.math.roundToInt

/** Moss's voice: caring, a little dramatic. */
object Notifier {
    const val CH_FORGE = "forge"
    const val CH_ALERT = "alerts"
    const val ID_FORGE = 1
    private val CRATE_NAMES = listOf("Wooden", "Silver", "Golden", "Crystal")
    private const val ID_RESCUE = 50

    /** When the running rescue countdown ends; 0 = none showing. */
    @Volatile private var rescueUntil = 0L

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        val forge = NotificationChannel(CH_FORGE, "Charge status", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Quiet live status while Screenless watches your screen time"
            setShowBadge(false)
        }
        val alerts = NotificationChannel(CH_ALERT, "Moss alerts", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "A heads-up before a slip, and comebacks after one"
            enableVibration(true)
        }
        nm.createNotificationChannel(forge)
        nm.createNotificationChannel(alerts)
    }

    private fun canPost(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun open(ctx: Context): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(ctx, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    /** Locked outside the Sleep Shield: Moss is on a trip. */
    private fun isAway(s: GameState): Boolean =
        s.track.permitted && !s.track.shield && (!s.track.screenOn || s.track.keyguard)

    fun statusText(s: GameState): String {
        val c = s.forge.charge
        val t = Rules.tierOf(c)
        val h = Rules.streakHours(s.meta.cleanSince, System.currentTimeMillis())
        val streak = " · ${h}h streak"
        val away = isAway(s) && c >= 0
        val gone = s.adv.tripMin.toInt()
        val stop = Rules.TRIP_BANDS.firstOrNull { it > gone }
        return when {
            !s.track.permitted -> "Turn on Usage Access so I can see your screen time"
            Rules.dreamPossible(s) -> "Sleep Shield on · leave the phone till morning and Moss brings back a dream$streak"
            s.track.shield -> "Sleep Shield on · charging starts again in the morning$streak"
            away && stop != null -> "${CRATE_NAMES[Rules.TRIP_BANDS.indexOf(stop)]} crate at $stop min · ${c.roundToInt()} charge$streak"
            away -> "Crystal crate earned · ${c.roundToInt()} charge$streak"
            c < 0 -> "In debt ${c.roundToInt()} · lock your phone to earn it back$streak"
            t >= 0 -> "${c.roundToInt()} charge · ${Rules.TIER_NAMES[t]} pack ready$streak"
            else -> "${c.roundToInt()} / 45 to your next pack$streak"
        }
    }

    fun forgeNotification(ctx: Context, s: GameState): Notification {
        val away = isAway(s)
        // Past the cap the trip stops growing, so a running counter would jump back.
        val counting = away && s.adv.tripMin < Rules.TRIP_CAP
        val b = NotificationCompat.Builder(ctx, CH_FORGE)
            .setSmallIcon(R.drawable.ic_stat_tuft)
            .setContentTitle(if (away) "Moss is fighting ${Raid.boss(s.raid.wins).name}" else "Screenless is charging your packs")
            .setContentText(statusText(s))
            .setStyle(NotificationCompat.BigTextStyle().bigText(statusText(s)))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open(ctx))
        if (counting) {
            // A live "gone for 12:34" counter on the lock screen, with nothing to keep updating.
            b.setWhen(System.currentTimeMillis() - (s.adv.tripMin * 60_000.0).toLong())
                .setShowWhen(true)
                .setUsesChronometer(true)
        } else {
            b.setShowWhen(false)
        }
        return b.build()
    }

    fun updateForge(ctx: Context, s: GameState) {
        if (!canPost(ctx)) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        try {
            nm.notify(ID_FORGE, forgeNotification(ctx, s))
        } catch (_: SecurityException) {
        }
    }

    /** Fire an alert at most once per [cooldownMs] for this [key]. */
    fun fire(ctx: Context, key: String, id: Int, title: String, text: String, cooldownMs: Long = 60_000L) {
        val s = Store.state.value
        if (!s.meta.notifyOn || !canPost(ctx)) return
        val now = System.currentTimeMillis()
        val last = s.meta.notified[key] ?: 0L
        if (now - last < cooldownMs) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        val n = NotificationCompat.Builder(ctx, CH_ALERT)
            .setSmallIcon(R.drawable.ic_stat_tuft)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open(ctx))
            .build()
        try {
            nm.notify(id, n)
            Store.update(false) { it.copy(meta = it.meta.copy(notified = it.meta.notified + (key to now))) }
        } catch (_: SecurityException) {
        }
    }

    private fun goHome(ctx: Context): PendingIntent {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(ctx, 1, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    /** What stepping out right now would save. */
    fun stakeText(s: GameState, now: Long): String {
        val c = s.forge.charge.roundToInt()
        val h = Rules.streakHours(s.meta.cleanSince, now)
        val keep = listOfNotNull(
            if (s.meta.guards > 0) "your Charge Guard" else if (c > 0) "$c charge" else null,
            if (h < 1) null else if (s.meta.streakFreezes > 0) "your Streak Freeze" else "your ${h}h streak",
        )
        return if (keep.isEmpty()) "Step out now and you stay out of debt." else "Step out now to keep ${keep.joinToString(" and ")}."
    }

    /**
     * A countdown shown while a scroll app is open and the slip has not happened yet, with one tap home.
     * Posted once per visit; the system counts it down and removes it.
     */
    fun rescue(ctx: Context, msLeft: Long, text: String) {
        val now = System.currentTimeMillis()
        if (rescueUntil > now) return
        if (!Store.state.value.meta.notifyOn || !canPost(ctx)) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        val n = NotificationCompat.Builder(ctx, CH_ALERT)
            .setSmallIcon(R.drawable.ic_stat_tuft)
            .setContentTitle("Still time to step out")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setWhen(now + msLeft)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setTimeoutAfter(msLeft)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(goHome(ctx))
            .addAction(R.drawable.ic_stat_tuft, "GO HOME", goHome(ctx))
            .build()
        try {
            nm.notify(ID_RESCUE, n)
            rescueUntil = now + msLeft
        } catch (_: SecurityException) {
        }
    }

    fun cancelRescue(ctx: Context) {
        if (rescueUntil == 0L) return
        rescueUntil = 0L
        ctx.getSystemService(NotificationManager::class.java)?.cancel(ID_RESCUE)
    }

    fun slip(ctx: Context, lost: Double, guarded: Boolean, comeback: Boolean, night: Boolean) {
        val text = when {
            comeback && night -> "Sleep now. In the morning, a ${Rules.COMEBACK_MIN.toInt()}-minute lock wins some of it back."
            comeback -> "Lock the phone for ${Rules.COMEBACK_MIN.toInt()} minutes and win some of it back."
            guarded -> "Your Charge Guard took the hit. Your charge is safe."
            else -> "Charge reset (−${lost.roundToInt()}). Lock the phone and we start again."
        }
        fire(ctx, "slip", 20, if (comeback) "Your comeback is open" else "Slip", text, 30_000L)
    }

    fun shieldWarning(ctx: Context) {
        fire(
            ctx, "shieldwarn", 40, "Sleep Shield starts at 10 PM",
            "After 10, phone-on time costs −2/min (−4 in distracting apps) so put it down before then. Leave it till morning and Moss brings back a dream.",
            20 * 3_600_000L,
        )
    }
}
