package com.screenless.app.engine

import com.screenless.app.data.Cards
import com.screenless.app.data.Col
import com.screenless.app.data.Comeback
import com.screenless.app.data.Day
import com.screenless.app.data.DayRec
import com.screenless.app.data.Find
import com.screenless.app.data.GameState
import com.screenless.app.data.LeagueState
import com.screenless.app.data.Power
import com.screenless.app.data.RaidState
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** One thing that happened on the phone, in the order the system reported it. */
data class TrackEvent(
    val ts: Long,
    val type: Kind,
    val pkg: String = "",
    val cls: String = "",
) {
    enum class Kind { SCREEN_ON, SCREEN_OFF, KEYGUARD_SHOWN, KEYGUARD_HIDDEN, RESUMED, PAUSED, SHUTDOWN, STARTUP }

    val key: String get() = "${type.ordinal}|$pkg|$cls"
}

/** [SELF] is Screenless itself: never a penalty, and it earns nothing. */
enum class AppClass { SELF, SYSTEM, CORE, ALLOWED, DISTRACTING }

/** Bonuses from completing power sets (3 / 6 / 9 cards of one power). */
data class Perks(
    val xpMult: Double = 1.0,
    val chargeMult: Double = 1.0,
    val slipBase: Double = Rules.SLIP_BASE,
    val debtFloor: Double = Rules.DEBT_FLOOR,
    val gemMult: Double = 1.0,
    val graceSec: Double = Rules.GRACE_SEC,
    val nightMult: Double = 1.0,
) {
    companion object {
        fun tierOf(col: Col, p: Power): Int {
            val n = Cards.ofPower(p).count { (col.cards[it.id]?.count ?: 0) > 0 }
            return when {
                n >= 9 -> 3
                n >= 6 -> 2
                n >= 3 -> 1
                else -> 0
            }
        }

        fun from(col: Col): Perks {
            val solar = tierOf(col, Power.SOLAR)
            val wind = tierOf(col, Power.WIND)
            val hydro = tierOf(col, Power.HYDRO)
            val terra = tierOf(col, Power.TERRA)
            val flora = tierOf(col, Power.FLORA)
            val volt = tierOf(col, Power.VOLT)
            val lunar = tierOf(col, Power.LUNAR)
            return Perks(
                xpMult = 1.0 + 0.1 * solar,
                chargeMult = 1.0 + 0.05 * wind,
                slipBase = Rules.SLIP_BASE - 5.0 * hydro,
                debtFloor = Rules.DEBT_FLOOR + 20.0 * terra,
                gemMult = 1.0 + 0.2 * flora,
                graceSec = Rules.GRACE_SEC + 5.0 * volt,
                nightMult = 1.0 - 0.1 * lunar,
            )
        }
    }
}

/**
 * Pure game logic. No Android in here, so it can be unit-tested on a laptop.
 *
 * Feed it the phone's events and the current time; it replays them and returns the new [GameState].
 */
class Engine(
    private val classify: (String) -> AppClass,
    private val zone: ZoneId = ZoneId.systemDefault(),
) {

    fun process(s: GameState, events: List<TrackEvent>, now: Long): GameState {
        if (s.track.cursor == 0L) return s
        val w = Work(s, classify, zone)
        for (e in events.sortedBy { it.ts }) {
            if (e.ts > now) continue
            if (e.ts < w.lastEventTs) continue
            if (e.ts == w.lastEventTs && e.key in w.lastKeys) continue
            if (e.ts > w.cursor) w.advance(e.ts)
            w.apply(e)
            if (e.ts > w.lastEventTs) {
                w.lastEventTs = e.ts
                w.lastKeys.clear()
            }
            w.lastKeys.add(e.key)
        }
        if (now > w.cursor) w.advance(now)
        return w.build(now)
    }

    companion object {
        fun isNightClock(ts: Long, zone: ZoneId): Boolean {
            val h = Instant.ofEpochMilli(ts).atZone(zone).hour
            return h >= Rules.SHIELD_START_HOUR || h < Rules.SHIELD_END_HOUR
        }

        fun dayId(ts: Long, zone: ZoneId): Long =
            Instant.ofEpochMilli(ts).atZone(zone).toLocalDate().toEpochDay()

        /** Starts tracking from [now]. Called once, after the user grants Usage Access. */
        fun startTracking(s: GameState, now: Long, zone: ZoneId, ownPkg: String): GameState {
            val id = dayId(now, zone)
            return s.copy(
                track = s.track.copy(
                    permitted = true,
                    cursor = now,
                    lastEventTs = now,
                    lastKeys = emptySet(),
                    screenOn = true,
                    keyguard = false,
                    resumed = setOf(ownPkg),
                    shield = isNightClock(now, zone),
                    burstMin = 0.0,
                    quietMin = 0.0,
                    penalized = false,
                    lastSyncAt = now,
                ),
                meta = s.meta.copy(
                    cleanSince = now,
                    rewardedH = 0,
                    createdAt = if (s.meta.createdAt == 0L) now else s.meta.createdAt,
                ),
                day = if (s.day.id == 0L) Day(id = id) else s.day,
                adv = s.adv.copy(tripMin = 0.0, nightStart = 0, nightUse = 0.0),
                league = if (s.league.weekId == 0L) s.league.copy(weekId = League.weekId(id)) else s.league,
            )
        }
    }
}

/** Anti-cheat: if the phone's timezone is far from where the longitude says you are, trust the longitude. */
object Zones {
    fun resolve(lon: Double?, system: ZoneId = ZoneId.systemDefault(), now: Long = System.currentTimeMillis()): ZoneId {
        if (lon == null) return system
        val sysH = system.rules.getOffset(Instant.ofEpochMilli(now)).totalSeconds / 3600.0
        val solarH = lon / 15.0
        if (abs(sysH - solarH) <= 4.5) return system
        val halfHours = Math.round(solarH * 2).toInt()
        return ZoneOffset.ofTotalSeconds(halfHours * 1800)
    }
}

private class DayAcc(d: Day) {
    var id = d.id
    var charged = d.charged
    var screenOn = d.screenOn
    var distract = d.distract
    var drain = d.drain
    var nightScreen = d.nightScreen
    var slips = d.slips
    var bestH = d.bestStreakH
    var packs = d.packs
    var newCards = d.newCards
    var rare = d.rareFinds
    var scans = d.scans
    var claimed: Set<String> = d.claimed
    val perApp: MutableMap<String, Double> = d.perApp.toMutableMap()
    var trips = d.trips
    var bestTrip = d.bestTripMin
    var turnBacks = d.turnBacks

    fun reset(newId: Long) {
        id = newId; charged = 0.0; screenOn = 0.0; distract = 0.0; drain = 0.0; nightScreen = 0.0
        slips = 0; bestH = 0; packs = 0; newCards = 0; rare = 0; scans = 0
        claimed = emptySet(); perApp.clear(); trips = 0; bestTrip = 0; turnBacks = 0
    }

    fun toDay() = Day(
        id, charged, screenOn, distract, drain, nightScreen, slips, bestH, packs, newCards, rare, scans,
        claimed, perApp.toMap(), trips, bestTrip, turnBacks,
    )
}

private enum class Boundary { SHIELD_START, SHIELD_END, MIDNIGHT }

private class Work(
    /** Anything the engine never touches (cards, friends, the laptop) is carried through from here. */
    private val base: GameState,
    private val classify: (String) -> AppClass,
    private val zone: ZoneId,
) {
    private val s = base
    private val meta = s.meta
    private val perks = Perks.from(s.col)

    var cursor = s.track.cursor
    var lastEventTs = s.track.lastEventTs
    val lastKeys: MutableSet<String> = s.track.lastKeys.toMutableSet()

    private var screenOn = s.track.screenOn
    private var keyguard = s.track.keyguard
    private var shield = s.track.shield
    private val resumed: MutableSet<String> = s.track.resumed.toMutableSet()
    private var burst = s.track.burstMin
    private var quiet = s.track.quietMin
    private var penalized = s.track.penalized

    private var charge = s.forge.charge
    private var forge = s.forge
    private var xp = meta.xp
    private var gems = meta.gems
    private var guards = meta.guards
    private var freezes = meta.streakFreezes
    private var cleanSince = meta.cleanSince
    private var rewardedH = meta.rewardedH
    private var bestH = meta.bestStreakH
    private var totalSlips = meta.totalSlips

    private val d = DayAcc(s.day)
    private var adv = s.adv
    private var raid: RaidState = s.raid
    private var nest = s.nest
    private var history = s.history
    private var league = s.league
    private var leagueXp = s.league.weekXp
    private val toasts: MutableList<String> = s.toasts.toMutableList()

    init {
        if (d.id == 0L) d.id = Engine.dayId(cursor, zone)
        if (league.weekId == 0L) league = league.copy(weekId = League.weekId(d.id))
        if (adv.restWeek == 0L) adv = adv.copy(restWeek = League.weekId(d.id))
        val today = Engine.dayId(cursor, zone)
        if (today > d.id) rollDay(today)
    }

    // ---------- events ----------

    fun apply(e: TrackEvent) {
        val wasAway = !screenOn || keyguard
        when (e.type) {
            TrackEvent.Kind.SCREEN_ON -> {
                screenOn = true
                // The Sleep Shield ends at the first phone-on that happens outside the 10 PM - 4 AM window.
                if (shield && !Engine.isNightClock(e.ts, zone)) {
                    shield = false
                    endNight(e.ts)
                }
            }
            TrackEvent.Kind.SCREEN_OFF -> {
                screenOn = false
                resumed.clear()
            }
            TrackEvent.Kind.KEYGUARD_SHOWN -> keyguard = true
            TrackEvent.Kind.KEYGUARD_HIDDEN -> keyguard = false
            TrackEvent.Kind.RESUMED -> if (e.pkg.isNotEmpty()) resumed.add(e.pkg)
            TrackEvent.Kind.PAUSED -> resumed.remove(e.pkg)
            TrackEvent.Kind.SHUTDOWN, TrackEvent.Kind.STARTUP -> {
                screenOn = false
                keyguard = true
                resumed.clear()
            }
        }
        if (wasAway && screenOn && !keyguard) bankTrip(e.ts)
    }

    // ---------- time ----------

    fun advance(to: Long) {
        while (cursor < to) {
            val (bt, kind) = nextBoundary(cursor)
            val end = min(bt, to)
            seg(cursor, end)
            cursor = end
            if (end == bt) {
                when (kind) {
                    Boundary.SHIELD_START -> {
                        bankTrip(bt, bedtime = !screenOn || keyguard)
                        shield = true
                        adv = adv.copy(callMin = 0, nightStart = bt, nightUse = 0.0, comeback = adv.comeback?.takeIf { bt < it.until })
                    }
                    Boundary.SHIELD_END -> if (screenOn && shield) {
                        shield = false
                        endNight(bt)
                    }
                    Boundary.MIDNIGHT -> rollDay(Engine.dayId(bt, zone))
                }
            }
        }
        streakTick()
    }

    private fun nextBoundary(t: Long): Pair<Long, Boundary> {
        val date = Instant.ofEpochMilli(t).atZone(zone).toLocalDate()
        fun ms(dt: LocalDateTime): Long = dt.atZone(zone).toInstant().toEpochMilli()
        val cands = listOf(
            ms(date.atTime(Rules.SHIELD_END_HOUR, 0)) to Boundary.SHIELD_END,
            ms(date.atTime(Rules.SHIELD_START_HOUR, 0)) to Boundary.SHIELD_START,
            ms(date.plusDays(1).atStartOfDay()) to Boundary.MIDNIGHT,
        )
        return cands.filter { it.first > t }.minByOrNull { it.first }!!
    }

    /** Credit or debit the time between [a] and [b], according to what the phone was doing. */
    private fun seg(a: Long, b: Long) {
        val dur = (b - a) / 60_000.0
        if (dur <= 0.0) return
        if (screenOn) d.screenOn += dur
        if (shield && screenOn) adv = adv.copy(nightUse = adv.nightUse + dur)
        if (!screenOn || keyguard) {
            if (!shield) awayTick(dur, b)
            // Someone who installs at bedtime still gets their first mission, just not a whole night's worth of it.
            else if (adv.totalTrips == 0 && adv.tripMin < FIRST_NIGHT_CAP) adv = adv.copy(tripMin = min(FIRST_NIGHT_CAP, adv.tripMin + dur))
        }

        if (!screenOn) {
            if (!shield) credit(dur * Rules.RATE_OFF, a)
            quietTick(dur)
            return
        }

        val bad: List<String> = if (keyguard) emptyList<String>() else resumed.filter { classify(it) == AppClass.DISTRACTING }
        if (bad.isNotEmpty()) {
            distract(a, dur, bad)
        } else {
            if (shield) {
                d.nightScreen += dur
                debit(Rules.RATE_NIGHT_CALM, dur)
            } else if (keyguard || resumed.none { classify(it) == AppClass.SELF }) {
                // Looking at Screenless itself earns nothing, so nothing in here is worth staring at.
                credit(dur * Rules.RATE_ON_CALM, a)
            }
            quietTick(dur)
        }
    }

    private fun quietTick(dur: Double) {
        if (burst == 0.0 && !penalized) return
        quiet += dur
        if (quiet >= Rules.QUIET_RESET_MIN) {
            burst = 0.0
            quiet = 0.0
            penalized = false
        }
    }

    // ---------- while the phone is locked ----------

    private fun wholeMin(m: Double): Int = (m + 1e-6).toInt()

    private val FIRST_NIGHT_CAP = 5.0

    /** Locked time moves the trip, the egg, the flame and any comeback forward. */
    private fun awayTick(dur: Double, end: Long) {
        val trip = min(Rules.TRIP_CAP, adv.tripMin + dur)
        val minutes = wholeMin(trip)
        nest = nest.copy(warm = nest.warm + (trip - adv.tripMin).coerceAtLeast(0.0))
        adv = adv.copy(
            tripMin = trip,
            lockedTotalMin = adv.lockedTotalMin + dur,
            longestMin = max(adv.longestMin, minutes),
        )
        if (minutes > d.bestTrip) d.bestTrip = minutes
        if (minutes >= adv.goalMin && adv.flameDay < d.id) lightFlame(end)
        comebackTick(dur, end)
    }

    /** The trip is over: the phone was unlocked, or it is [bedtime] and still locked, which settles a running call as made. */
    private fun bankTrip(t: Long, bedtime: Boolean = false) {
        val minutes = wholeMin(adv.tripMin)
        if (minutes >= 1) {
            // The very first lock always wins something, even after a single minute, so nobody waits to see how this works.
            val first = adv.totalTrips == 0
            // A call that never had a chance to fit in before bedtime is no call at all: no bonus, and no miss either.
            val call = if (bedtime && adv.callMin > minutes + Rules.CALL_SLACK) 0 else adv.callMin
            val made = call > 0 && (bedtime || minutes >= call)
            var dmg = Raid.damage(minutes) * (if (made) 1.0 + Raid.CALL_BONUS else 1.0)
            if (first && raid.wins == 0) dmg = max(dmg, (Raid.hp(0) - raid.hurt).toDouble())
            raid = raid.copy(queued = raid.queued + dmg)
            if (first || minutes >= Rules.leastTrip(adv.totalTrips)) {
                d.trips += 1
                val find = Find(at = t, minutes = minutes, kind = if (first) "first" else "trip", call = call, made = made)
                adv = adv.copy(pending = adv.pending + find, totalTrips = adv.totalTrips + 1)
            }
            if (call > 0) adv = adv.copy(callMin = 0, calls = adv.calls + 1, callHits = adv.callHits + (if (made) 1 else 0))
        }
        if (adv.tripMin > 0.0) adv = adv.copy(tripMin = 0.0)
    }

    /** The shield just lifted. If the phone was left alone all night, Moss brings back a dream. */
    private fun endNight(t: Long) {
        // Locked time does not count at night, so a comeback gets its full window from the morning.
        adv.comeback?.let { adv = adv.copy(comeback = it.copy(until = t + Rules.COMEBACK_WINDOW_MS)) }
        val start = adv.nightStart
        if (start > 0L && t - start in Rules.NIGHT_MIN_MS..Rules.NIGHT_MAX_MS && adv.nightUse <= Rules.NIGHT_OK_MIN) {
            adv = adv.copy(pending = adv.pending + Find(at = t, kind = "night"))
            raid = raid.copy(queued = raid.queued + Raid.NIGHT_DAMAGE)
            nest = nest.copy(warm = nest.warm + Nest.NIGHT_WARM)
        }
        adv = adv.copy(nightStart = 0, nightUse = 0.0)
    }

    private fun lightFlame(t: Long) {
        val flame = adv.flame + 1
        val week = League.weekId(d.id)
        val days = adv.flameDays.filter { League.weekId(it) == week }.toSet() + d.id
        adv = adv.copy(flame = flame, bestFlame = max(adv.bestFlame, flame), flameDay = d.id, flameDays = days)
        val g = (Rules.flameGems(flame) * perks.gemMult).roundToInt()
        gems += g
        toast("Day $flame of your flame is lit." + if (g > 0) " +$g gems" else "")
        if (days.size >= Rules.TRAIL_DAYS && adv.trailWeek != week) {
            adv = adv.copy(trailWeek = week, pending = adv.pending + Find(at = t, kind = "trail"))
            toast("Trail card full. A guaranteed Epic is waiting.")
        }
    }

    private fun comebackTick(dur: Double, end: Long) {
        val cb = adv.comeback ?: return
        val need = Rules.COMEBACK_MIN - cb.doneMin
        if (dur + 1e-6 < need) {
            adv = adv.copy(comeback = if (end >= cb.until) null else cb.copy(doneMin = cb.doneMin + dur))
            return
        }
        val finishedAt = end - ((dur - need) * 60_000.0).toLong()
        if (finishedAt > cb.until) {
            adv = adv.copy(comeback = null)
            return
        }
        charge = min(Rules.MAX_CHARGE, charge + cb.charge)
        if (cb.streakHours > 0) {
            cleanSince -= cb.streakHours * 3_600_000L
            // These milestones were paid before the slip.
            rewardedH = max(rewardedH, cb.rewardedH)
        }
        adv = adv.copy(comeback = null, comebackDay = d.id)
        toast("Comeback done. You won some of it back.")
    }

    private fun offerComeback(t: Long, lost: Double, hours: Int, rewarded: Int) {
        val open = adv.comeback?.takeIf { shield || t < it.until }
        if (open != null) {
            // Going back a second time gives up the streak; only the charge can still be won.
            val kept = open.copy(doneMin = 0.0, streakHours = 0, rewardedH = 0)
            adv = adv.copy(comeback = if (kept.charge >= 1.0) kept else null)
        } else if (adv.comebackDay != d.id && (hours >= 1 || lost >= 20.0)) {
            adv = adv.copy(
                comeback = Comeback(
                    until = t + Rules.COMEBACK_WINDOW_MS,
                    charge = lost * Rules.COMEBACK_SHARE,
                    streakHours = hours,
                    rewardedH = rewarded,
                ),
            )
        }
    }

    // ---------- charge ----------

    private fun credit(raw: Double, t: Long) {
        if (raw <= 0.0) return
        charge = min(Rules.MAX_CHARGE, charge + raw * perks.chargeMult)
        d.charged += raw
        val gain = raw * Rules.streakMult(Rules.streakHours(cleanSince, t)) * perks.xpMult
        xp += gain
        leagueXp += gain
    }

    /** [perMin] is how many charge minutes are lost per minute of phone time. */
    private fun debit(perMin: Double, dur: Double) {
        val amt = perMin * dur * (if (shield) perks.nightMult else 1.0)
        val before = charge
        charge = max(perks.debtFloor, charge - amt)
        d.drain += max(0.0, before - charge)
    }

    private fun distract(a: Long, dur: Double, pkgs: List<String>) {
        d.distract += dur
        if (shield) d.nightScreen += dur
        val share = dur / pkgs.size
        for (p in pkgs) d.perApp[p] = (d.perApp[p] ?: 0.0) + share
        quiet = 0.0

        val perMin = if (shield) Rules.RATE_NIGHT_APP else Rules.RATE_DISTRACT
        var left = dur
        if (!penalized) {
            val need = max(0.0, perks.graceSec / 60.0 - burst)
            if (left >= need) {
                // The slip itself replaces the drain for the last stretch of grace time,
                // so "no charge" costs exactly the -30 base.
                burst += need
                left -= need
                penalized = true
                slip(a + (need * 60_000.0).toLong())
            }
        }
        debit(perMin, left)
        burst += left
    }

    /** The big one. Opening a non-whitelisted app for more than the grace time. */
    private fun slip(t: Long) {
        d.slips += 1
        totalSlips += 1
        val hours = Rules.streakHours(cleanSince, t)
        val tierBefore = Rules.tierOf(charge)
        val rewardedBefore = rewardedH
        var brokeHours = 0

        var lost = 0.0
        var guarded = false
        if (guards > 0) {
            guards -= 1
            guarded = true
            toast("Charge Guard soaked up the slip. Your charge is safe.")
        } else {
            val before = charge
            // Wipe to zero, but never less than a -30 hit when you had little or no charge.
            charge = max(perks.debtFloor, min(0.0, charge - perks.slipBase))
            lost = before - charge
            d.drain += lost
            val tierMsg = if (tierBefore >= 0) " Your ${Rules.TIER_NAMES[tierBefore]} pack is gone." else ""
            toast("Slip! Charge reset.$tierMsg")
        }

        if (freezes > 0 && hours >= 1) {
            freezes -= 1
            toast("Streak Freeze saved your ${hours}h streak.")
        } else {
            brokeHours = hours
            if (hours > bestH) bestH = hours
            if (hours >= 1) toast("Your ${hours}h streak ended.")
            cleanSince = t
            rewardedH = 0
        }
        forge = forge.copy(lastSlipAt = t, lastSlipLost = lost, lastSlipGuarded = guarded)
        offerComeback(t, lost, brokeHours, rewardedBefore)
    }

    private fun streakTick() {
        val h = Rules.streakHours(cleanSince, cursor)
        if (h > d.bestH) d.bestH = h
        if (h > bestH) bestH = h
        for (m in Rules.MILESTONES) {
            if (m > rewardedH && m <= h) {
                rewardedH = m
                val g = (Rules.milestoneGems(m) * perks.gemMult).roundToInt()
                gems += g
                toast("$m-hour streak! +$g gems")
            }
        }
    }

    // ---------- day / week ----------

    private fun rollDay(newId: Long) {
        if (d.id != 0L && d.id != newId) {
            // Count the streak up to midnight before judging the day.
            streakTick()
            // A day the screen never came on is the best day there can be.
            if (d.screenOn == 0.0 && adv.flameDay < d.id) lightFlame(cursor)
            collectQuests()
            settleFlame(newId)
            val top = d.perApp.entries.sortedByDescending { it.value }.take(5).associate { it.key to it.value }
            history = (history + DayRec(d.id, d.charged, d.screenOn, d.distract, d.slips, d.drain, top)).takeLast(60)
        }
        d.reset(newId)
        val wk = League.weekId(newId)
        if (league.weekId != wk) resolveLeague(wk)
    }

    /** Finished quests are paid even if never tapped: nothing is lost for staying off the app. */
    private fun collectQuests() {
        val day = d.toDay()
        val quests = Quests.forDay(day.id)
        var claimed = day.claimed
        var g = 0
        for (q in quests) {
            if (q.id !in claimed && Quests.done(q, day)) {
                g += (q.reward * perks.gemMult).roundToInt()
                claimed = claimed + q.id
            }
        }
        if (Quests.CHEST_ID !in claimed && quests.all { it.id in claimed }) g += Quests.CHEST_REWARD
        if (g > 0) {
            gems += g
            toast("Yesterday's quest gems were collected for you: +$g")
        }
    }

    /** Days that went by without lighting the flame use a rest day; with none left the flame goes out. */
    private fun settleFlame(newId: Long) {
        var flame = adv.flame
        var rest = adv.restLeft
        var week = adv.restWeek
        var day = d.id
        while (day < newId) {
            val w = League.weekId(day)
            if (w != week) {
                week = w
                rest = Rules.REST_DAYS_PER_WEEK
            }
            if (adv.flameDay < day && flame > 0) {
                if (rest > 0) rest -= 1 else flame = 0
            }
            day += 1
        }
        val nowWeek = League.weekId(newId)
        if (nowWeek != week) {
            week = nowWeek
            rest = Rules.REST_DAYS_PER_WEEK
        }
        if (flame == 0 && adv.flame > 0) toast("Your flame went out. One long lock lights a new one.")
        else if (rest < adv.restLeft) toast("Rest day used. Your flame is still lit.")
        adv = adv.copy(flame = flame, restLeft = rest, restWeek = week)
        if (adv.nextGoalMin > 0) adv = adv.copy(goalMin = adv.nextGoalMin, nextGoalMin = 0)
    }

    private fun resolveLeague(newWeek: Long) {
        val rows = League.standings(league.tier, league.weekId, leagueXp, 7.0)
        val rank = rows.indexOfFirst { it.you } + 1
        var tier = league.tier
        val msg: String
        if (rank <= League.PROMOTE && tier < League.TIERS.size - 1) {
            tier += 1
            msg = "Finished #$rank. Promoted to ${League.TIERS[tier].name}!"
        } else if (rank > League.SIZE - League.DEMOTE && tier > 0) {
            tier -= 1
            msg = "Finished #$rank. Dropped to ${League.TIERS[tier].name}."
        } else {
            msg = "Finished #$rank in ${League.TIERS[tier].name}."
        }
        val g = League.rewardForRank(rank)
        if (g > 0) gems += g
        toast("League week over. $msg" + if (g > 0) " +$g gems" else "")
        league = LeagueState(tier = tier, weekId = newWeek, weekXp = 0.0, lastResult = msg)
        leagueXp = 0.0
    }

    private fun toast(m: String) {
        toasts.add(m)
        while (toasts.size > 8) toasts.removeAt(0)
    }

    fun build(now: Long): GameState = base.copy(
        meta = meta.copy(
            xp = xp,
            gems = gems,
            guards = guards,
            streakFreezes = freezes,
            cleanSince = cleanSince,
            rewardedH = rewardedH,
            bestStreakH = bestH,
            totalSlips = totalSlips,
        ),
        track = com.screenless.app.data.Track(
            permitted = true,
            cursor = cursor,
            lastEventTs = lastEventTs,
            lastKeys = lastKeys.toSet(),
            screenOn = screenOn,
            keyguard = keyguard,
            resumed = resumed.toSet(),
            shield = shield,
            burstMin = burst,
            quietMin = quiet,
            penalized = penalized,
            lastSyncAt = now,
        ),
        forge = forge.copy(charge = charge),
        day = d.toDay(),
        history = history,
        league = league.copy(weekXp = leagueXp),
        toasts = toasts.toList(),
        adv = adv.copy(comeback = adv.comeback?.takeIf { shield || now < it.until }),
        raid = raid,
        nest = nest,
    )
}
