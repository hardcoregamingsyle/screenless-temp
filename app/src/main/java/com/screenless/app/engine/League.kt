package com.screenless.app.engine

import kotlin.random.Random

/**
 * Weekly league. The other players are NPC rivals (characters, not real people).
 * Their XP is computed from a seeded formula, so it needs no server and is the same every time you look.
 */
object League {
    data class Tier(val name: String, val emoji: String, val base: Double)

    val TIERS = listOf(
        Tier("Sprout", "🌱", 3000.0),
        Tier("Fern", "🌿", 4000.0),
        Tier("Oak", "🌳", 5200.0),
        Tier("Redwood", "🌲", 6600.0),
        Tier("Evergreen", "🏆", 8200.0),
    )

    const val SIZE = 10
    const val PROMOTE = 3
    const val DEMOTE = 3

    data class Rival(val name: String, val emoji: String)

    val ROSTER = listOf(
        Rival("Captain Puddle", "🐸"), Rival("Dusk Fox", "🦊"), Rival("Prof. Pinecone", "🦉"),
        Rival("Sir Snoozealot", "🐢"), Rival("Bramble Bee", "🐝"), Rival("Lady Lichen", "🦔"),
        Rival("Grizzle", "🐻"), Rival("Count Midnight", "🦇"), Rival("Moonhop", "🐇"),
        Rival("Gecko Gus", "🦎"), Rival("Inkwell", "🦑"), Rival("Stagwyn", "🦌"),
        Rival("Ash Wolf", "🐺"), Rival("Skyra", "🦅"), Rival("Slow-Mo", "🐌"),
        Rival("Quackers", "🦆"), Rival("Nutkin", "🐿️"), Rival("Leo Sol", "🦁"),
    )

    data class Row(val name: String, val emoji: String, val xp: Double, val you: Boolean)

    /** Weeks run Monday to Sunday. Epoch day 4 (1970-01-05) was a Monday. */
    fun weekId(dayId: Long): Long = Math.floorDiv(dayId + 3, 7L)

    /**
     * @param progressDays how many days of the week have passed (0.0 .. 7.0)
     */
    fun standings(tier: Int, weekId: Long, yourXp: Double, progressDays: Double, yourName: String = "You"): List<Row> {
        val t = TIERS[tier.coerceIn(0, TIERS.size - 1)]
        val pickRnd = Random(weekId * 31L + tier)
        val picks = ROSTER.shuffled(pickRnd).take(SIZE - 1)
        val p = progressDays.coerceIn(0.0, 7.0)
        val rows = ArrayList<Row>()
        for ((i, r) in picks.withIndex()) {
            val rnd = Random(weekId * 1000L + tier * 50L + i)
            val skill = 0.55 + rnd.nextDouble() * 0.9
            val weights = DoubleArray(7) { 0.4 + rnd.nextDouble() * 1.2 }
            val total = weights.sum()
            val whole = p.toInt().coerceAtMost(6)
            var cum = 0.0
            for (d in 0 until whole) cum += weights[d]
            cum += weights[whole] * (p - whole).coerceIn(0.0, 1.0)
            if (p >= 7.0) cum = total
            rows.add(Row(r.name, r.emoji, t.base * skill * (cum / total), false))
        }
        rows.add(Row(yourName, "🙂", yourXp, true))
        return rows.sortedByDescending { it.xp }
    }

    fun rewardForRank(rank: Int): Int = when (rank) {
        1 -> 20
        2 -> 12
        3 -> 8
        else -> 0
    }
}
