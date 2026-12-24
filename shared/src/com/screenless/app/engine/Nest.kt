package com.screenless.app.engine

import com.screenless.app.data.Cards
import com.screenless.app.data.GameState
import com.screenless.app.data.NestState
import com.screenless.app.data.Pet
import com.screenless.app.data.Power
import com.screenless.app.data.Rarity
import kotlin.math.ceil
import kotlin.random.Random

/**
 * There is always one egg in the valley, and only a locked phone keeps it warm. What is inside was settled when it
 * was laid, so nothing you do later can re-roll it. The colour gives away the power; the rest is a surprise.
 *
 * What hatches moves into the valley and grows up on locked minutes. Nothing here can go cold, get sad or die.
 */
object Nest {
    /** Locked minutes for the first eggs. Every later one takes [NEED_LATER]. */
    private val NEED = intArrayOf(10, 30, 60, 90)
    private const val NEED_LATER = 120

    /** What a phone-free night adds. */
    const val NIGHT_WARM = 30.0

    /** Common, Rare, Epic, Mythic, in percent. Shown to the player. The first egg is Rare or better. */
    val ODDS = doubleArrayOf(66.0, 25.0, 8.0, 1.0)
    private val FIRST_ODDS = doubleArrayOf(0.0, 88.0, 11.0, 1.0)

    /** Locked minutes since hatching until a pet is grown, and until it turns golden. */
    const val GROWN_MIN = 180
    const val GOLD_MIN = 900
    val STAGES = listOf("Baby", "Grown", "Golden")

    /** Pets walking around at once. The rest wait in the pet book. */
    const val MAX_OUT = 4

    /** For an egg that hatches after every pet has been found. */
    const val TWIN_GEMS = 25

    data class Hatched(val id: String, val gems: Int = 0) {
        val isNew: Boolean get() = gems == 0
    }

    data class Grew(val id: String, val stage: Int)

    fun need(no: Int): Int = NEED.getOrElse(no - 1) { NEED_LATER }

    fun ready(n: NestState): Boolean = n.warm + 1e-6 >= need(n.no)

    /** Whole locked minutes to go. */
    fun left(n: NestState): Int = ceil(need(n.no) - n.warm - 1e-6).toInt().coerceAtLeast(0)

    /** 0..1 */
    fun share(n: NestState): Float = (n.warm / need(n.no)).toFloat().coerceIn(0f, 1f)

    /** 0 baby, 1 grown, 2 golden. */
    fun stage(p: Pet, lockedTotalMin: Double): Int {
        val age = lockedTotalMin - p.bornMin
        return if (age >= GOLD_MIN) 2 else if (age >= GROWN_MIN) 1 else 0
    }

    private fun missing(s: GameState, p: Power) = Cards.ofPower(p).filter { c -> s.nest.pets.none { it.id == c.id } }

    /** The power of the egg in the nest, which is its colour. Skips a power whose pets are all home. */
    fun power(s: GameState): Power {
        val all = Power.values()
        val from = Random(s.meta.createdAt * 131L + s.nest.no * 7919L).nextInt(all.size)
        return all.indices.map { all[(from + it) % all.size] }.firstOrNull { missing(s, it).isNotEmpty() } ?: all[from]
    }

    /** What is inside the egg in the nest. */
    fun inside(s: GameState): Hatched {
        val rng = Random(s.meta.createdAt * 977L + s.nest.no * 104_729L)
        val odds = if (s.nest.no <= 1) FIRST_ODDS else ODDS
        var x = rng.nextDouble() * odds.sum()
        var r = odds.indexOfFirst { w -> x -= w; x < 0 }
        if (r < 0) r = odds.indices.last { odds[it] > 0 }
        val power = power(s)
        val pool = missing(s, power)
        // With none of that rarity left it is the next one up, and only then the next one down.
        val order = (r..3).toList() + (r - 1 downTo 0).toList()
        for (k in order) {
            val fit = pool.filter { it.rarity == Rarity.values()[k] }
            if (fit.isNotEmpty()) return Hatched(fit[rng.nextInt(fit.size)].id)
        }
        val any = Cards.ofPower(power)
        return Hatched(any[rng.nextInt(any.size)].id, TWIN_GEMS)
    }

    /**
     * Hatches every egg that is warm enough and lays the next, and lets one pet at a time show that it grew.
     * No warmth is ever lost, so it makes no difference how often the app is opened.
     */
    fun settle(s: GameState, now: Long): Triple<GameState, List<Hatched>, Grew?> {
        var next = s
        val out = ArrayList<Hatched>()
        val total = s.adv.lockedTotalMin
        val older = s.nest.pets.firstOrNull { stage(it, total) > it.shown }
        val grew = older?.let { Grew(it.id, stage(it, total)) }
        if (older != null && grew != null) {
            next = next.copy(nest = next.nest.copy(pets = next.nest.pets.map { if (it.id == older.id) it.copy(shown = grew.stage) else it }))
        }
        while (ready(next.nest)) {
            val n = next.nest
            val h = inside(next)
            val pets = if (h.isNew) room(n.pets) + Pet(h.id, now, total, turn = lastTurn(n.pets) + 1) else n.pets
            next = next.copy(
                nest = n.copy(no = n.no + 1, warm = (n.warm - need(n.no)).coerceAtLeast(0.0), pets = pets),
                meta = next.meta.copy(gems = next.meta.gems + h.gems),
            )
            out += h
        }
        return Triple(next, out, grew)
    }

    /** Makes space for one more in the valley: whoever has been out there longest goes in for a nap. */
    private fun room(pets: List<Pet>): List<Pet> {
        if (pets.count { it.out } < MAX_OUT) return pets
        val first = pets.filter { it.out }.minBy { it.turn }.id
        return pets.map { if (it.id == first) it.copy(out = false) else it }
    }

    /** Calls a pet out into the valley, or sends it in. */
    fun toggle(s: GameState, id: String): GameState {
        val p = s.nest.pets.firstOrNull { it.id == id } ?: return s
        val pets = if (p.out) s.nest.pets else room(s.nest.pets)
        return s.copy(nest = s.nest.copy(pets = pets.map { if (it.id == id) it.copy(out = !p.out, turn = lastTurn(pets) + 1) else it }))
    }

    private fun lastTurn(pets: List<Pet>): Int = pets.maxOfOrNull { it.turn } ?: 0
}
