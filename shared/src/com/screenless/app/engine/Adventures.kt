package com.screenless.app.engine

import com.screenless.app.data.CardRec
import com.screenless.app.data.Find
import com.screenless.app.data.Power
import kotlin.math.roundToInt
import kotlin.random.Random

/** Somewhere Moss can reach. [band] says how long the phone has to stay locked (see [Rules.TRIP_BANDS]). */
data class Place(val id: String, val name: String, val band: Int, val power: Power, val story: String)

/** What one [Find] turned out to hold. */
data class Loot(val find: Find, val place: Place?, val story: String, val gems: Int, val shards: Int, val card: Pull?)

/**
 * Moss goes exploring while your phone is locked and brings something home when you unlock it.
 * The longer the lock, the further he gets; checking early only brings him home early.
 */
object Adventures {
    /** By distance. One long trip always beats several short ones. */
    val GEMS = intArrayOf(1, 2, 5, 12)
    val SHARDS = intArrayOf(0, 1, 4, 10)

    /** Chance that a trip also turns up a card. Shown to the player. */
    val CARD_CHANCE = doubleArrayOf(0.05, 0.10, 0.20, 0.40)

    /** Added on top of the furthest stop, growing evenly up to [Rules.TRIP_CAP]. */
    private const val LONG_GEMS = 14
    private const val LONG_SHARDS = 12
    private const val LONG_CARD_CHANCE = 0.5

    const val NIGHT_GEMS = 5
    const val NIGHT_SHARDS = 5
    const val NIGHT_CARD_CHANCE = 0.25
    const val TRAIL_GEMS = 20
    const val FIRST_GEMS = 5

    // Card rarity weights: Common, Rare, Epic, Mythic
    private val TRIP_WEIGHTS = arrayOf(
        doubleArrayOf(85.0, 13.0, 2.0, 0.0),
        doubleArrayOf(75.0, 20.0, 4.5, 0.5),
        doubleArrayOf(60.0, 30.0, 9.0, 1.0),
        doubleArrayOf(0.0, 75.0, 21.0, 4.0),
    )
    private val NIGHT_WEIGHTS = doubleArrayOf(60.0, 30.0, 9.0, 1.0)
    private val FIRST_WEIGHTS = doubleArrayOf(0.0, 88.0, 11.0, 1.0)
    private val TRAIL_WEIGHTS = doubleArrayOf(0.0, 0.0, 85.0, 15.0)

    val PLACES = listOf(
        Place("porch", "The Back Porch", 0, Power.FLORA, "Moss sat on the top step and counted ants. He got to forty and lost his place."),
        Place("puddle", "Puddle Lane", 0, Power.HYDRO, "A puddle was holding the whole sky. He did not splash it, this time."),
        Place("bench", "The Warm Bench", 0, Power.SOLAR, "Someone left a sunny bench unattended. Moss attended to it."),
        Place("hedge", "Hedge Gap", 0, Power.TERRA, "Through the hedge: one snail, going somewhere important."),
        Place("orchard", "Crooked Orchard", 1, Power.FLORA, "The pears were not ready. He waited a while to be sure."),
        Place("mill", "The Old Windmill", 1, Power.WIND, "He hung from a sail for one slow lap. Best ride of his life."),
        Place("creek", "Stepping Stones", 1, Power.HYDRO, "Eleven stones across. He only fell in at the twelfth."),
        Place("market", "Lantern Market", 1, Power.VOLT, "He traded one good leaf for one good story."),
        Place("pines", "Whispering Pines", 2, Power.WIND, "The trees talk if you stay quiet long enough. Moss is very good at quiet."),
        Place("cliffs", "Amber Cliffs", 2, Power.TERRA, "From the top the whole valley looked nap sized."),
        Place("lake", "Glass Lake", 2, Power.HYDRO, "A heron stood still for an hour. Moss respected that."),
        Place("meadow", "Thunder Meadow", 2, Power.VOLT, "He watched the storm from under a giant leaf and stayed mostly dry."),
        Place("peak", "Sunrise Peak", 3, Power.SOLAR, "It took all day. The sun met him there as if it had been waiting."),
        Place("caves", "Glowworm Caves", 3, Power.LUNAR, "A ceiling full of tiny lights. He took no picture. He just looked."),
        Place("isle", "Moon Island", 3, Power.LUNAR, "He rafted out on driftwood and came back with sand in his fur."),
        Place("elder", "The Elder Tree", 3, Power.FLORA, "The oldest sloth alive lives here. Her advice: no hurry."),
    )

    val byId = PLACES.associateBy { it.id }

    private val DREAMS = listOf(
        "Moss slept when you did and dreamed of a river made of clouds.",
        "A quiet night. Moss dreamed he could sprint, and chose not to.",
        "You both slept through. He woke up with a new sprout.",
    )

    /**
     * Works out what a find holds. The same find always holds the same thing, so reopening the app
     * can never re-roll it.
     */
    fun loot(find: Find, journal: Map<String, Int>, owned: Map<String, CardRec>, gemMult: Double, seed: Long): Loot {
        val rng = Random(find.at * 31L + find.minutes * 7L + seed)
        fun gems(n: Int) = (n * gemMult).roundToInt()
        fun card(chance: Double, weights: DoubleArray): Pull? =
            if (rng.nextDouble() < chance) Packs.single(weights, owned, rng) else null

        return when (find.kind) {
            "night" -> Loot(
                find, null, DREAMS[rng.nextInt(DREAMS.size)], gems(NIGHT_GEMS), NIGHT_SHARDS,
                card(NIGHT_CARD_CHANCE, NIGHT_WEIGHTS),
            )
            "first" -> {
                val place = PLACES.first()
                Loot(find, place, place.story, gems(FIRST_GEMS), 0, Packs.single(FIRST_WEIGHTS, owned, rng))
            }
            "trail" -> Loot(
                find, null, "Five flame days in one week. Moss planted a flag.", gems(TRAIL_GEMS), 0,
                Packs.single(TRAIL_WEIGHTS, owned, rng),
            )
            else -> {
                val band = Rules.bandOf(find.minutes).coerceAtLeast(0)
                val here = PLACES.filter { it.band == band }
                val fresh = here.filter { it.id !in journal }
                // Lean towards places not in the journal yet.
                val from = if (fresh.isNotEmpty() && rng.nextDouble() < 0.75) fresh else here
                val place = from[rng.nextInt(from.size)]
                val last = Rules.TRIP_BANDS.last()
                val extra = ((find.minutes - last).coerceAtLeast(0) / (Rules.TRIP_CAP - last)).coerceAtMost(1.0)
                Loot(
                    find, place, place.story,
                    gems(GEMS[band] + (extra * LONG_GEMS).roundToInt()),
                    SHARDS[band] + (extra * LONG_SHARDS).roundToInt(),
                    card(CARD_CHANCE[band] + extra * LONG_CARD_CHANCE, TRIP_WEIGHTS[band]),
                )
            }
        }
    }
}
