package com.screenless.app.engine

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
}
