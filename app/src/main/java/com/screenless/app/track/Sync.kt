package com.screenless.app.track

import android.content.Context
import com.screenless.app.data.GameState
import com.screenless.app.data.Store
import com.screenless.app.engine.AppClass
import com.screenless.app.engine.Engine
import com.screenless.app.engine.Perks
import com.screenless.app.engine.Rules
import com.screenless.app.engine.Zones
import com.screenless.app.ui.StepInActivity
import java.time.Instant
import kotlin.math.max

/**
 * Catches the game up with what the phone has been doing. Safe to call from anywhere, any time:
 * it replays Android's usage log from where it last stopped, so extra calls never double count.
 */
object Sync {
    private val lock = Any()
    private const val MAX_BACKFILL_MS = 72L * 3_600_000L

    fun run(ctx: Context, reason: String = ""): GameState {
        val app = ctx.applicationContext
        Store.init(app)
        synchronized(lock) {
            val s0 = Store.state.value
            if (!s0.meta.onboarded) return s0
            val now = System.currentTimeMillis()

            if (!UsageReader.hasPermission(app)) {
                if (s0.track.permitted) Store.update { it.copy(track = it.track.copy(permitted = false)) }
                return Store.state.value
            }

            AutoScan.maybeRun(app, now)
            val zone = Zones.resolve(s0.meta.lon)

            // First run, or Usage Access just came back: start fresh from now. No backfill, so it can't be gamed.
            if (!s0.track.permitted || s0.track.cursor == 0L) {
                Store.update { Engine.startTracking(it, now, zone, app.packageName) }
                val s = Store.state.value
                Alarms.schedule(app, s, now)
                return s
            }

            val floor = now - MAX_BACKFILL_MS
            val from = max(s0.track.lastEventTs, floor)
            val events = try {
                UsageReader.read(app, from, now + 1_000L)
            } catch (_: Exception) {
                emptyList()
            }
            val classify = AppClassifier.build(app, s0.meta)
            val engine = Engine(classify, zone)

            var before: GameState = s0
            var after: GameState = s0
            Store.update(false) { cur0 ->
                var cur = cur0
                if (cur.track.cursor < floor) {
                    cur = cur.copy(
                        track = cur.track.copy(cursor = floor, lastEventTs = max(cur.track.lastEventTs, floor)),
                        // What happened in the gap is unknown, so no trip or night carries across it.
                        adv = cur.adv.copy(tripMin = 0.0, nightStart = 0),
                    )
                }
                before = cur
                var res = engine.process(cur, events, now)
                // Remember which pack tier we've already told the player about.
                val t = Rules.tierOf(res.forge.charge)
                val nt = when {
                    t < 0 -> -1
                    t > res.forge.notifiedTier -> t
                    t < res.forge.notifiedTier -> t
                    else -> res.forge.notifiedTier
                }
                if (nt != res.forge.notifiedTier) res = res.copy(forge = res.forge.copy(notifiedTier = nt))
                after = res
                res
            }

            val slipped = after.forge.lastSlipAt > before.forge.lastSlipAt
            val tier = Rules.tierOf(after.forge.charge)
            val tierUp = tier >= 0 && tier > before.forge.notifiedTier
            // Pack tiers and streak milestones stay silent on purpose: a buzz while the phone is locked
            // is an invitation to pick it up. The quiet status notification and the app show them.
            if (slipped) {
                Notifier.cancelRescue(app)
                Notifier.slip(app, after.forge.lastSlipLost, after.forge.lastSlipGuarded, after.adv.comeback != null, after.track.shield)
            }
            val tr = after.track
            val msLeft = ((Perks.from(after.col).graceSec - tr.burstMin * 60.0) * 1000.0).toLong()
            val atRisk = tr.screenOn && !tr.keyguard && !tr.penalized && msLeft > 1_500L &&
                tr.resumed.any { classify(it) == AppClass.DISTRACTING }
            if (atRisk) {
                val pkg = tr.resumed.first { classify(it) == AppClass.DISTRACTING }
                val asked = after.meta.stepInOn && StepInActivity.show(app, label(app, pkg))
                if (!asked) Notifier.rescue(app, msLeft, Notifier.stakeText(after, now))
            } else {
                Notifier.cancelRescue(app)
            }

            val clock = Instant.ofEpochMilli(now).atZone(zone)
            if (clock.hour == 21 && clock.minute >= 30 && !after.track.shield && tr.screenOn && !tr.keyguard) {
                Notifier.shieldWarning(app)
            }

            if (slipped || tierUp) Store.flush()
            Notifier.updateForge(app, after)
            Alarms.schedule(app, after, now)
            return after
        }
    }

    private fun label(ctx: Context, pkg: String): String = try {
        ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Exception) {
        "this app"
    }
}
