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
import com.screenless.app.engine.Rules
import kotlin.math.roundToInt

/** Tuft's voice: caring, a little dramatic. */
object Notifier {
    const val CH_FORGE = "forge"
    const val CH_ALERT = "alerts"
    const val ID_FORGE = 1

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        val forge = NotificationChannel(CH_FORGE, "Forge status", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Quiet live status while Screenless watches your screen time"
            setShowBadge(false)
        }
        val alerts = NotificationChannel(CH_ALERT, "Tuft alerts", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Packs ready, slips, streak milestones"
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

    fun statusText(s: GameState): String {
        val c = s.forge.charge
        val t = Rules.tierOf(c)
        val h = Rules.streakHours(s.meta.cleanSince, System.currentTimeMillis())
        val streak = " · 🔥 ${h}h"
        return when {
            !s.track.permitted -> "Turn on Usage Access so I can see your screen time"
            s.track.shield -> "🌙 Sleep Shield on · nothing counts until your first pick-up after 4 AM$streak"
            c < 0 -> "In debt ${c.roundToInt()} · lock your phone to earn it back$streak"
            t >= 0 -> "⚡ ${c.roundToInt()} · ${Rules.TIER_NAMES[t]} pack ready$streak"
            else -> "⚡ ${c.roundToInt()} / 45 to your next pack$streak"
        }
    }

    fun forgeNotification(ctx: Context, s: GameState): Notification =
        NotificationCompat.Builder(ctx, CH_FORGE)
            .setSmallIcon(R.drawable.ic_stat_tuft)
            .setContentTitle("Screenless is charging your Forge")
            .setContentText(statusText(s))
            .setStyle(NotificationCompat.BigTextStyle().bigText(statusText(s)))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(open(ctx))
            .build()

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

    fun packReady(ctx: Context, tier: Int) {
        val name = Rules.TIER_NAMES[tier]
        val next = if (tier < 3) "Keep it locked and it upgrades to ${Rules.TIER_NAMES[tier + 1]} in 30 min." else "That's the best it gets. Rip it!"
        val title = if (tier == 0) "📦 Your Basic pack is ready" else "⬆️ Pack upgraded to $name"
        fire(ctx, "tier$tier", 10 + tier, title, next + " One slip and it's gone.", 5_000L)
    }

    fun slip(ctx: Context, lost: Double, guarded: Boolean) {
        val text = if (guarded) "Your Charge Guard took the hit. Close the app, I'm watching 👀"
        else "Charge reset (−${lost.roundToInt()}). Put the phone down and we start again."
        fire(ctx, "slip", 20, "💥 Slip! Tuft saw that.", text, 30_000L)
    }

    fun streak(ctx: Context, hours: Int) {
        fire(ctx, "streak$hours", 30, "🔥 $hours-hour streak!", "You've stayed clean for $hours hours. Don't blow it now.", 5_000L)
    }

    fun shieldWarning(ctx: Context) {
        fire(
            ctx, "shieldwarn", 40, "🌙 Sleep Shield starts at 10 PM",
            "After 10, phone-on time costs −2/min (−4 in non-whitelisted apps) and sleeping earns nothing. Wind down!",
            20 * 3_600_000L,
        )
    }
}
