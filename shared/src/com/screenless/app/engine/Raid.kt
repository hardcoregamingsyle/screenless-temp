package com.screenless.app.engine

import com.screenless.app.data.CardDef
import com.screenless.app.data.CardRec
import com.screenless.app.data.Cards
import com.screenless.app.data.RaidState
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * The Feed wrecked Moss's valley. Every minute the phone stays locked, Moss is out there hitting back.
 * Each boss is one real trick that apps use to keep people looking, and beating it brings a piece of the valley home.
 *
 * Nothing here can be lost: a slip never heals a boss, and hits wait until you are ready to see them.
 */
object Raid {
    data class Boss(
        val id: String,
        val name: String,
        val hp: Int,
        /** Name of the piece in ui.ValleyScene that comes back. */
        val piece: String,
        val pieceName: String,
        /** What the real-world trick is, in one plain line. */
        val trick: String,
        val taunts: List<String>,
        val lastWords: String,
    )

    val BOSSES = listOf(
        Boss(
            "ping", "The Ping", 60, "river", "The river",
            "Buzzes at random moments, so you check just in case.",
            listOf("Bzz. Look. Look! LOOK!", "Could be important. It never is.", "I buzzed so you would touch it."),
            "You didn't even look...",
        ),
        Boss(
            "autoplay", "Autoplay", 300, "windmill", "The old windmill",
            "Starts the next one before you get to decide.",
            listOf("Next one starts in 3... 2...", "Just one more. Then one more.", "Deciding is hard. Let me."),
            "Wait. You pressed STOP?",
        ),
        Boss(
            "scroll", "Endless Scroll", 700, "orchard", "The orchard",
            "Hides the bottom of the page, so there is never a good place to stop.",
            listOf("There is no bottom. I checked.", "Keep going. It gets good soon.", "Your thumb works for me now."),
            "So this is what an ending feels like.",
        ),
        Boss(
            "leech", "Streak Leech", 1200, "camp", "The campfire",
            "Threatens to take something away if you don't show up.",
            listOf("Come back or the fire goes out.", "Nice streak. Shame if you slept.", "Rest days? I don't do rest days."),
            "You can just... rest?",
        ),
        Boss(
            "goblin", "Like Goblin", 1800, "lighthouse", "The lighthouse",
            "Hands out hearts now and then, so you keep checking for more.",
            listOf("Maybe there's a heart this time.", "Eleven people saw it. Eleven!", "Post it. Count it. Feel weird."),
            "Zero hearts. Actually kind of peaceful.",
        ),
        Boss(
            "fomo", "Fog of Missing Out", 2600, "balloon", "The balloons",
            "Shows you the party you weren't at.",
            listOf("Everyone is there. Everyone.", "You had to see it. You didn't.", "They're laughing. Is it at you?"),
            "They were all on their phones too...",
        ),
        Boss(
            "algorithm", "The Algorithm", 3600, "whale", "The sky whale",
            "Learns what keeps you looking, which is not the same as what you like.",
            listOf("I know what you'll tap next.", "You paused for 0.4 seconds. Noted.", "Look away. I dare you."),
            "I did not predict this.",
        ),
        Boss(
            "feed", "The Feed", 5000, "elder", "The Elder Tree",
            "All of them at once, wearing a crown.",
            listOf("I am made of your afternoons.", "You'll be back. They all come back.", "I ate the ping. I ate them all."),
            "What will you even DO with all that time?",
        ),
    )

    fun boss(wins: Int): Boss = BOSSES[Math.floorMod(wins, BOSSES.size)]

    /** 0 = first time through. After The Feed falls they come back angrier. */
    fun round(wins: Int): Int = wins / BOSSES.size

    fun hp(wins: Int): Int = (boss(wins).hp * (1.0 + 0.5 * min(round(wins), 6))).roundToInt()

    /** How many pieces of the valley are home. */
    fun restored(wins: Int): Int = min(wins, BOSSES.size)

    /**
     * Damage from one unbroken lock: 1 a minute at first, 1.5 after half an hour, 2 after an hour.
     * One long lock therefore always beats the same time chopped up.
     */
    fun damage(minutes: Int): Double {
        val m = minutes.coerceIn(0, Rules.TRIP_CAP.toInt())
        return min(m, 30) * 1.0 + (min(m, 60) - 30).coerceAtLeast(0) * 1.5 + (m - 60).coerceAtLeast(0) * 2.0
    }

    /** A phone-free night. */
    const val NIGHT_DAMAGE = 90.0

    /** Smaller hits wait and add up, so a quick look at the app is not a cutscene. */
    const val MIN_SHOW = 15.0

    /** Extra damage for calling a target before the lock and making it. */
    const val CALL_BONUS = 0.25

    /** The three strongest cards you own fight beside Moss. */
    fun crew(cards: Map<String, CardRec>): List<CardDef> =
        Cards.all.filter { (cards[it.id]?.count ?: 0) > 0 }.sortedWith(compareByDescending<CardDef> { it.might }.thenBy { it.id }).take(3)

    /** Extra damage from the crew, as a share: 0.0 with no cards, up to about 0.5. */
    fun bonus(crew: List<CardDef>): Double = crew.sumOf { it.might } / 600.0

    /** The part of a battle against one boss. [from] and [to] are damage taken so far, out of [hp]. */
    data class Blow(val wins: Int, val hp: Int, val from: Int, val to: Int) {
        val beaten: Boolean get() = to >= hp
        val dealt: Int get() = to - from
    }

    data class Trophy(val wins: Int, val gems: Int, val card: Pull)

    data class Battle(val blows: List<Blow>, val crew: List<String>, val bonusPct: Int, val trophies: List<Trophy>) {
        val damage: Int get() = blows.sumOf { it.dealt }
    }

    private fun trophyWeights(wins: Int): DoubleArray = when (Math.floorMod(wins, BOSSES.size)) {
        0, 1 -> doubleArrayOf(0.0, 80.0, 18.0, 2.0)
        in 2..6 -> doubleArrayOf(0.0, 0.0, 92.0, 8.0)
        else -> doubleArrayOf(0.0, 0.0, 0.0, 100.0)
    }

    fun trophyGems(wins: Int): Int = 10 + 5 * Math.floorMod(wins, BOSSES.size)

    /**
     * Lands every waiting hit. Leftover damage carries on into the next boss.
     * [team] is who fights; [cards] is everything owned, to tell new trophies from duplicates.
     */
    fun fight(r: RaidState, cards: Map<String, CardRec>, seed: Long, team: Map<String, CardRec> = cards): Pair<RaidState, Battle>? {
        if (r.queued < 1.0) return null
        val crew = crew(team)
        val bonus = bonus(crew)
        var left = (r.queued * (1.0 + bonus)).roundToInt()
        val dealt = left
        var wins = r.wins
        var hurt = r.hurt
        val blows = ArrayList<Blow>()
        val trophies = ArrayList<Trophy>()
        val owned = cards.toMutableMap()
        while (left > 0) {
            val hp = hp(wins)
            val hit = min(left, hp - hurt)
            blows.add(Blow(wins, hp, hurt, hurt + hit))
            hurt += hit
            left -= hit
            if (hurt >= hp) {
                val card = Packs.single(trophyWeights(wins), owned, Random(seed * 31L + wins))
                owned[card.cardId] = (owned[card.cardId] ?: CardRec()).let { it.copy(count = it.count + 1) }
                trophies.add(Trophy(wins, trophyGems(wins), card))
                wins += 1
                hurt = 0
            }
        }
        val next = r.copy(wins = wins, hurt = hurt, queued = 0.0, total = r.total + dealt)
        return next to Battle(blows, crew.map { it.id }, (bonus * 100).roundToInt(), trophies)
    }
}
