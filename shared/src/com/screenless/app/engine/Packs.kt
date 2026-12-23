package com.screenless.app.engine

import com.screenless.app.data.CardDef
import com.screenless.app.data.CardRec
import com.screenless.app.data.Cards
import com.screenless.app.data.Rarity
import kotlin.random.Random

data class Pull(
    val cardId: String,
    /** 0 Standard, 1 Foil, 2 Holo */
    val finish: Int,
    val serial: Int,
    val isNew: Boolean,
    val shards: Int,
)

data class PackResult(val tier: Int, val pulls: List<Pull>)

data class Rolled(val result: PackResult, val sinceEpic: Int, val sinceMythic: Int)

object Packs {
    const val CARDS_PER_PACK = 5
    const val EPIC_PITY = 8
    const val MYTHIC_PITY = 30

    // Order: Common, Rare, Epic, Mythic (percent weights). Index = pack tier (Basic..Mythic).
    private val NORMAL = arrayOf(
        doubleArrayOf(78.0, 18.0, 3.4, 0.6),
        doubleArrayOf(66.0, 27.0, 6.0, 1.0),
        doubleArrayOf(52.0, 33.0, 12.5, 2.5),
        doubleArrayOf(38.0, 38.0, 19.0, 5.0),
    )

    // The last card in every pack is guaranteed Rare or better.
    private val LAST = arrayOf(
        doubleArrayOf(0.0, 82.0, 15.5, 2.5),
        doubleArrayOf(0.0, 74.0, 22.0, 4.0),
        doubleArrayOf(0.0, 62.0, 30.0, 8.0),
        doubleArrayOf(0.0, 48.0, 38.0, 14.0),
    )

    // Chance of Standard / Foil / Holo by rarity
    private val FINISH = mapOf(
        Rarity.COMMON to doubleArrayOf(92.0, 7.5, 0.5),
        Rarity.RARE to doubleArrayOf(88.0, 10.0, 2.0),
        Rarity.EPIC to doubleArrayOf(80.0, 16.0, 4.0),
        Rarity.MYTHIC to doubleArrayOf(60.0, 30.0, 10.0),
    )

    fun odds(tier: Int, last: Boolean): DoubleArray = (if (last) LAST else NORMAL)[tier.coerceIn(0, 3)]

    private fun pick(w: DoubleArray, rng: Random): Int {
        val total = w.sum()
        var x = rng.nextDouble() * total
        for (i in w.indices) {
            x -= w[i]
            if (x < 0) return i
        }
        return w.indices.last { w[it] > 0 }
    }

    /** One card on its own, for trip finds and the trail card. */
    fun single(weights: DoubleArray, owned: Map<String, CardRec>, rng: Random): Pull {
        val pool = Cards.ofRarity(Rarity.values()[pick(weights, rng)])
        val def = pool[rng.nextInt(pool.size)]
        val finish = pick(FINISH.getValue(def.rarity), rng)
        val run = def.rarity.run
        val serial = if (run > 0) rng.nextInt(run) + 1 else 0
        val isNew = (owned[def.id]?.count ?: 0) == 0
        return Pull(def.id, finish, serial, isNew, if (isNew) 0 else def.rarity.shards)
    }

    fun roll(
        tier: Int,
        owned: Map<String, CardRec>,
        sinceEpic: Int,
        sinceMythic: Int,
        rng: Random = Random.Default,
    ): Rolled {
        val seen = owned.filterValues { it.count > 0 }.keys.toMutableSet()
        val picked = mutableListOf<CardDef>()
        val rarities = Rarity.values()
        for (slot in 0 until CARDS_PER_PACK) {
            val last = slot == CARDS_PER_PACK - 1
            var ri = pick(odds(tier, last), rng)
            if (last) {
                if (sinceMythic + 1 >= MYTHIC_PITY) ri = 3
                else if (sinceEpic + 1 >= EPIC_PITY && ri < 2) ri = 2
            }
            val pool = Cards.ofRarity(rarities[ri])
            picked.add(pool[rng.nextInt(pool.size)])
        }
        // Show the best card last: stable sort by rarity.
        picked.sortBy { it.rarity.ordinal }

        val pulls = picked.map { def ->
            val finish = pick(FINISH.getValue(def.rarity), rng)
            val run = def.rarity.run
            val serial = if (run > 0) rng.nextInt(run) + 1 else 0
            val isNew = seen.add(def.id)
            Pull(def.id, finish, serial, isNew, if (isNew) 0 else def.rarity.shards)
        }
        val best = picked.maxOf { it.rarity.ordinal }
        val nextEpic = if (best >= 2) 0 else sinceEpic + 1
        val nextMythic = if (best >= 3) 0 else sinceMythic + 1
        return Rolled(PackResult(tier, pulls), nextEpic, nextMythic)
    }
}
