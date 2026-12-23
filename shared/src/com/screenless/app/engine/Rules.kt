package com.screenless.app.engine

import com.screenless.app.data.GameState

/**
 * Every number that defines the game lives here, so balancing is a one-file job.
 *
 * Charge is measured in "charge minutes".
 *  - Phone locked / screen off (outside the Sleep Shield):      +1.0 per minute
 *  - Phone on but calm (home, lock screen, whitelisted app):     +0.5 per minute
 *  - Phone on in a non-whitelisted app:                          -2.0 per minute
 *  - ...and 15 seconds into that app, a SLIP: charge wipes to 0 (at least -30 debt)
 *  - Sleep Shield (10 PM until first pick-up at/after 4 AM):
 *      phone locked = nothing counts, whitelisted/idle = -2/min, non-whitelisted = -4/min
 */
object Rules {
    val TIER_AT = doubleArrayOf(45.0, 75.0, 105.0, 135.0)
    val TIER_NAMES = listOf("Basic", "Rare", "Epic", "Mythic")
    const val MAX_CHARGE = 135.0
    const val DEBT_FLOOR = -120.0

    const val RATE_OFF = 1.0
    const val RATE_ON_CALM = 0.5
    const val RATE_DISTRACT = 2.0
    const val RATE_NIGHT_APP = 4.0
    const val RATE_NIGHT_CALM = 2.0

    const val GRACE_SEC = 15.0
    const val SLIP_BASE = 30.0
    /** Minutes without distracting use before the next distracting app counts as a fresh episode. */
    const val QUIET_RESET_MIN = 5.0

    const val SHIELD_START_HOUR = 22
    const val SHIELD_END_HOUR = 4

    val MILESTONES = intArrayOf(1, 3, 6, 12, 24, 48, 72, 120, 168)

    fun milestoneGems(h: Int): Int = when {
        h <= 1 -> 1
        h <= 3 -> 2
        h <= 6 -> 3
        h <= 12 -> 5
        h <= 24 -> 10
        h <= 48 -> 15
        h <= 72 -> 20
        h <= 120 -> 30
        else -> 50
    }

    /** -1 = no pack yet, 0..3 = Basic..Mythic */
    fun tierOf(charge: Double): Int {
        var t = -1
        for (i in TIER_AT.indices) if (charge >= TIER_AT[i]) t = i
        return t
    }

    fun streakMult(hours: Int): Double = when {
        hours < 2 -> 1.0
        hours < 6 -> 1.25
        hours < 24 -> 1.5
        hours < 72 -> 1.75
        else -> 2.0
    }

    fun streakHours(cleanSince: Long, t: Long): Int =
        if (cleanSince <= 0L || t < cleanSince) 0 else ((t - cleanSince) / 3_600_000L).toInt()

    // ---------- Adventures: Moss heads out while the phone stays locked ----------

    /** Minutes of unbroken lock that take Moss to each distance. */
    val TRIP_BANDS = intArrayOf(15, 30, 60, 120)

    /** Locked time past this stops counting, so a phone left in a drawer for a week is not a jackpot. */
    const val TRIP_CAP = 240.0

    /** -1 = too short to bring anything back, 0..3 = how far Moss got. */
    fun bandOf(minutes: Int): Int {
        var b = -1
        for (i in TRIP_BANDS.indices) if (minutes >= TRIP_BANDS[i]) b = i
        return b
    }

    /** The first few trips pay out sooner, so the first evening already has something to show. */
    const val EASY_TRIPS = 4
    const val EASY_MIN = 5

    fun leastTrip(totalTrips: Int): Int = if (totalTrips < EASY_TRIPS) EASY_MIN else TRIP_BANDS[0]

    /** Targets a player can call before locking. */
    val CALLS = intArrayOf(15, 30, 60, 120)

    /** Minutes a call may still be short of when bedtime ends it: tapping the button and locking takes a moment. */
    const val CALL_SLACK = 10

    /** A call has to fit in before the Sleep Shield. [hour] is the local time, 21.5 = half past nine. */
    fun callFits(minutes: Int, hour: Float): Boolean = hour + minutes / 60f <= SHIELD_START_HOUR

    // ---------- Turning back at the door of a scroll app ----------
    const val TURN_BACK_DAMAGE = 10.0
    const val TURN_BACKS_PER_DAY = 3

    // ---------- The laptop ----------
    /** A focus minute on the laptop hits half as hard as a locked phone minute. */
    const val DESK_DAMAGE = 0.5
    const val DESK_CAP_MIN = 180
    const val DESK_BONUS_GEMS = 5
    const val DESK_BONUS_FOCUS = 30
    const val DESK_BONUS_DISTRACT = 30

    // ---------- Daily flame ----------

    /** The player picks one: the unbroken lock that lights today's flame. */
    val FLAME_GOALS = intArrayOf(30, 45, 60, 90)
    const val REST_DAYS_PER_WEEK = 2

    /** The weekly trail card: [TRAIL_STAMPS] stamps, [TRAIL_FREE] of them given at the start. */
    const val TRAIL_STAMPS = 7
    const val TRAIL_FREE = 2
    const val TRAIL_DAYS = TRAIL_STAMPS - TRAIL_FREE

    fun flameGems(days: Int): Int = when (days) {
        3 -> 10
        7 -> 25
        14 -> 40
        30 -> 80
        66 -> 150
        100 -> 250
        else -> 0
    }

    // ---------- Comeback after a slip ----------
    const val COMEBACK_MIN = 30.0
    const val COMEBACK_WINDOW_MS = 6 * 3_600_000L
    const val COMEBACK_SHARE = 0.5

    // ---------- A phone-free night ----------
    const val NIGHT_OK_MIN = 5.0
    const val NIGHT_MIN_MS = 6 * 3_600_000L
    const val NIGHT_MAX_MS = 18 * 3_600_000L

    /** Whether leaving the phone alone from here till morning still brings a dream. */
    fun dreamPossible(s: GameState): Boolean = s.track.shield && s.adv.nightStart > 0L && s.adv.nightUse <= NIGHT_OK_MIN
}
