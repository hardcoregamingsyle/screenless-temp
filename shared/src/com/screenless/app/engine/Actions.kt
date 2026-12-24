package com.screenless.app.engine

import com.screenless.app.data.CardRec
import com.screenless.app.data.Cards
import com.screenless.app.data.Find
import com.screenless.app.data.FriendRec
import com.screenless.app.data.GameState
import com.screenless.app.data.Rarity
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/** Things the player does. All pure functions: state in, state out. */
object Actions {

    const val FREEZE_PRICE = 60
    const val GUARD_PRICE = 40
    const val MAX_FREEZES = 3
    const val MAX_GUARDS = 3

    data class Hat(val id: String, val name: String, val price: Int)

    val HATS = listOf(
        Hat("none", "Bare", 0),
        Hat("flower", "Daisy", 40),
        Hat("shades", "Shades", 80),
        Hat("crown", "Crown", 150),
    )

    fun completeOnboarding(s: GameState, baselineHours: Int): GameState =
        s.copy(meta = s.meta.copy(onboarded = true, baselineHours = baselineHours))

    /** Rip the pack that is currently charged. Returns null if there is no pack yet. */
    fun claimPack(s: GameState, rng: Random = Random.Default, now: Long = System.currentTimeMillis()): Pair<GameState, PackResult>? {
        val tier = Rules.tierOf(s.forge.charge)
        if (tier < 0) return null
        val rolled = Packs.roll(tier, s.col.cards, s.forge.packsSinceEpic, s.forge.packsSinceMythic, rng)
        val cards = s.col.cards.toMutableMap()
        var shards = s.col.shards
        var newCount = 0
        var rare = 0
        for (p in rolled.result.pulls) {
            val def = Cards.byId.getValue(p.cardId)
            addPull(cards, p, now)
            shards += p.shards
            if (p.isNew) newCount++
            if (def.rarity != Rarity.COMMON) rare = 1
        }
        val day = s.day.copy(packs = s.day.packs + 1, newCards = s.day.newCards + newCount, rareFinds = s.day.rareFinds + rare)
        val perks = Perks.from(s.col)
        val gemGain = (2 * perks.gemMult).roundToInt()
        val next = s.copy(
            forge = s.forge.copy(
                charge = 0.0,
                notifiedTier = -1,
                packsSinceEpic = rolled.sinceEpic,
                packsSinceMythic = rolled.sinceMythic,
                totalPacks = s.forge.totalPacks + 1,
            ),
            col = s.col.copy(cards = cards, shards = shards, totalPulled = s.col.totalPulled + rolled.result.pulls.size),
            day = day,
            meta = s.meta.copy(gems = s.meta.gems + gemGain),
        )
        return next to rolled.result
    }

    private fun addPull(cards: MutableMap<String, CardRec>, p: Pull, now: Long) {
        val cur = cards[p.cardId] ?: CardRec(first = now)
        val bestSerial = when {
            p.serial == 0 -> cur.bestSerial
            cur.bestSerial == 0 -> p.serial
            else -> min(cur.bestSerial, p.serial)
        }
        cards[p.cardId] = cur.copy(
            count = cur.count + 1,
            bestSerial = bestSerial,
            bestFinish = max(cur.bestFinish, p.finish),
            first = if (cur.count == 0) now else cur.first,
        )
    }

    /** Open everything Moss has waiting. Returns null if there is nothing. */
    fun collectFinds(s: GameState, now: Long = System.currentTimeMillis()): Pair<GameState, List<Loot>>? {
        if (s.adv.pending.isEmpty()) return null
        val perks = Perks.from(s.col)
        val cards = s.col.cards.toMutableMap()
        var shards = s.col.shards
        var pulled = s.col.totalPulled
        var gems = s.meta.gems
        val journal = s.adv.journal.toMutableMap()
        val out = ArrayList<Loot>()
        for (find in s.adv.pending) {
            val loot = Adventures.loot(find, journal, cards, perks.gemMult, s.meta.createdAt)
            gems += loot.gems
            shards += loot.shards
            val place = loot.place
            if (place != null) journal[place.id] = (journal[place.id] ?: 0) + 1
            val card = loot.card
            if (card != null) {
                addPull(cards, card, now)
                shards += card.shards
                pulled += 1
            }
            out.add(loot)
        }
        val next = s.copy(
            meta = s.meta.copy(gems = gems),
            col = s.col.copy(cards = cards, shards = shards, totalPulled = pulled),
            adv = s.adv.copy(pending = emptyList(), journal = journal),
        )
        return next to out
    }

    /** Everything waiting at the door: what Moss carried home, and the fight he had out there. */
    data class Homecoming(
        val loot: List<Loot>,
        val battle: Raid.Battle?,
        val minutes: Int,
        /** The longest call that was made on these trips, 0 if none was. */
        val call: Int,
        /** That call was cut short by bedtime and still counted. */
        val callAtBedtime: Boolean = false,
        /** The eggs that hatched, and a pet that grew up. */
        val hatched: List<Nest.Hatched> = emptyList(),
        val grew: Nest.Grew? = null,
    )

    /**
     * Whether there is anything worth showing yet. The egg warms while the phone is still locked, so it waits for
     * the lock to be settled. Otherwise it would open first and the fight for the same lock would come as a second page.
     */
    fun waiting(s: GameState): Boolean = s.adv.pending.isNotEmpty() || s.raid.queued >= Raid.MIN_SHOW || (Nest.ready(s.nest) && s.adv.tripMin == 0.0)

    /** Opens finds, lands waiting hits and hatches the egg in one go. Returns null if there is nothing worth showing yet. */
    fun comeHome(s: GameState, now: Long = System.currentTimeMillis()): Pair<GameState, Homecoming>? {
        if (!waiting(s)) return null
        val trips = s.adv.pending.filter { it.minutes > 0 }
        val opened = collectFinds(s, now)
        var next = opened?.first ?: s
        var fight = Raid.fight(next.raid, next.col.cards, s.meta.createdAt + s.raid.total, s.col.cards)
        if (fight != null) {
            // Scaled here, so the number on the trophy is the number that lands in the bag.
            val mult = Perks.from(s.col).gemMult
            fight = fight.first to fight.second.copy(trophies = fight.second.trophies.map { it.copy(gems = (it.gems * mult).roundToInt()) })
            val cards = next.col.cards.toMutableMap()
            var shards = next.col.shards
            var gems = next.meta.gems
            for (tr in fight.second.trophies) {
                addPull(cards, tr.card, now)
                shards += tr.card.shards
                gems += tr.gems
            }
            next = next.copy(
                raid = fight.first,
                meta = next.meta.copy(gems = gems),
                col = next.col.copy(cards = cards, shards = shards, totalPulled = next.col.totalPulled + fight.second.trophies.size),
            )
        }
        val called = trips.filter { it.made }.maxByOrNull { it.call }
        val (settled, hatched, grew) = if (next.adv.tripMin == 0.0) Nest.settle(next, now) else Triple(next, emptyList<Nest.Hatched>(), null)
        next = settled
        return next to Homecoming(
            opened?.second ?: emptyList(), fight?.second, trips.sumOf { it.minutes },
            called?.call ?: 0, called != null && called.minutes < called.call, hatched, grew,
        )
    }

    /** The player calls how long the next lock will last. */
    fun call(s: GameState, minutes: Int): GameState = s.copy(adv = s.adv.copy(callMin = minutes.coerceIn(0, Rules.TRIP_CAP.toInt())))

    /** A scroll app was opened and closed again when Moss stepped in. The first few a day hit the boss. */
    fun turnBack(s: GameState): GameState {
        val paid = s.day.turnBacks < Rules.TURN_BACKS_PER_DAY
        return s.copy(
            day = s.day.copy(turnBacks = s.day.turnBacks + 1),
            raid = if (paid) s.raid.copy(queued = s.raid.queued + Rules.TURN_BACK_DAMAGE) else s.raid,
        )
    }

    /** What typing in a laptop code did. [state] is null when the code was refused; [text] always says why or what. */
    data class DeskResult(val state: GameState?, val text: String, val damage: Int = 0, val gems: Int = 0)

    /**
     * The laptop's focus time for today or yesterday, in either order. The same minutes are never paid twice,
     * and two laptops on one day both count, up to one day's limit together.
     */
    fun redeemDesk(s: GameState, code: String, today: Long): DeskResult {
        val d = Codes.readDesk(code) ?: return DeskResult(null, "That code has a typo in it. Check it once more.")
        val day = when (d.day) {
            (today and 63L).toInt() -> today
            ((today - 1) and 63L).toInt() -> today - 1
            else -> return DeskResult(null, "That code is from another day. Get a fresh one from the laptop.")
        }
        val old = s.desk
        val key = "$day/${d.laptop}"
        val paid = old.paid.filterKeys { (it.substringBefore('/').toLongOrNull() ?: 0L) >= today - 1 }
        val before = paid[key] ?: 0
        val room = (Rules.DESK_CAP_MIN - paid.filterKeys { it.startsWith("$day/") }.values.sum()).coerceAtLeast(0)
        val fresh = min(d.focusMin - before, room).coerceAtLeast(0)
        val clean = d.focusMin >= Rules.DESK_BONUS_FOCUS && d.distractMin <= Rules.DESK_BONUS_DISTRACT
        val bonus = clean && day !in old.bonusDays
        if (fresh == 0 && !bonus) {
            return DeskResult(
                null,
                if (room == 0) "That day already has its ${Rules.DESK_CAP_MIN} laptop minutes. That is the limit for one day."
                else "Those minutes are already in. Do another focus block first.",
            )
        }
        val dmg = fresh * Rules.DESK_DAMAGE
        val gems = if (bonus) Rules.DESK_BONUS_GEMS else 0
        val next = s.copy(
            desk = old.copy(
                paid = paid + (key to before + fresh),
                bonusDays = old.bonusDays.filter { it >= today - 1 }.toSet() + (if (bonus) setOf(day) else emptySet<Long>()),
                totalMin = old.totalMin + fresh,
            ),
            raid = s.raid.copy(queued = s.raid.queued + dmg),
            meta = s.meta.copy(gems = s.meta.gems + gems),
        )
        val what = listOfNotNull(
            if (fresh > 0) "$fresh focus minutes hit ${Raid.boss(s.raid.wins).name}" else null,
            if (bonus) "+$gems gems for a clean laptop day" else null,
        ).joinToString(", ")
        return DeskResult(next, "$what.", dmg.roundToInt(), gems)
    }

    const val MAX_FRIENDS = 20

    /** The name friends see, or null if there is none yet that a code could carry (it only has room for A to Z). */
    fun friendName(s: GameState): String? =
        listOf(s.meta.nick, s.meta.account?.name?.substringBefore(' ') ?: "").firstOrNull { n -> n.any { it.uppercaseChar() in 'A'..'Z' } }

    /** Null = nothing in it that a code could carry. */
    fun setNick(s: GameState, name: String): GameState? =
        if (name.none { it.uppercaseChar() in 'A'..'Z' }) null else s.copy(meta = s.meta.copy(nick = name.trim().take(24)))

    /** Your own result as a code a friend can type in. */
    fun myCode(s: GameState): String = Codes.friend(
        Codes.Friend(
            name = friendName(s) ?: "",
            avatar = s.meta.avatar,
            week = (s.league.weekId and 15L).toInt(),
            xp = s.league.weekXp.toInt(),
            flame = s.adv.flame,
            wins = s.raid.wins,
        ),
    )

    /** Adds a friend, or updates them if the name is already on the board. Null = the code is wrong. */
    fun addFriend(s: GameState, text: String, now: Long = System.currentTimeMillis()): GameState? {
        val f = Codes.readFriend(text) ?: return null
        val rec = FriendRec(f.name, f.avatar, f.week, f.xp, f.flame, f.wins, now)
        val rest = s.friends.filter { it.name != rec.name }
        return s.copy(friends = (listOf(rec) + rest).take(MAX_FRIENDS))
    }

    fun removeFriend(s: GameState, name: String): GameState = s.copy(friends = s.friends.filter { it.name != name })

    fun setSound(s: GameState, on: Boolean): GameState = s.copy(meta = s.meta.copy(soundOn = on))

    fun setBuzz(s: GameState, on: Boolean): GameState = s.copy(meta = s.meta.copy(buzzOn = on))

    fun setCalm(s: GameState, on: Boolean): GameState = s.copy(meta = s.meta.copy(calmOn = on))

    fun setStepIn(s: GameState, on: Boolean): GameState = s.copy(meta = s.meta.copy(stepInOn = on))

    /** A harder flame goal counts at once; an easier one waits until tomorrow, so it can't rescue today. */
    fun setGoal(s: GameState, minutes: Int): GameState {
        if (minutes !in Rules.FLAME_GOALS) return s
        return if (minutes >= s.adv.goalMin) s.copy(adv = s.adv.copy(goalMin = minutes, nextGoalMin = 0))
        else s.copy(adv = s.adv.copy(nextGoalMin = minutes))
    }

    /** Tapping the chosen plan again clears it. */
    fun setPlan(s: GameState, plan: String): GameState =
        s.copy(adv = s.adv.copy(plan = if (s.adv.plan == plan) "" else plan))

    fun craft(s: GameState, cardId: String, now: Long = System.currentTimeMillis()): GameState? {
        val def = Cards.byId[cardId] ?: return null
        if ((s.col.cards[cardId]?.count ?: 0) > 0) return null
        if (s.col.shards < def.rarity.craft) return null
        val cards = s.col.cards.toMutableMap()
        cards[cardId] = CardRec(count = 1, bestSerial = 0, bestFinish = 0, first = now)
        return s.copy(col = s.col.copy(cards = cards, shards = s.col.shards - def.rarity.craft))
    }

    fun buyFreeze(s: GameState): GameState? {
        if (s.meta.gems < FREEZE_PRICE || s.meta.streakFreezes >= MAX_FREEZES) return null
        return s.copy(meta = s.meta.copy(gems = s.meta.gems - FREEZE_PRICE, streakFreezes = s.meta.streakFreezes + 1))
    }

    fun buyGuard(s: GameState): GameState? {
        if (s.meta.gems < GUARD_PRICE || s.meta.guards >= MAX_GUARDS) return null
        return s.copy(meta = s.meta.copy(gems = s.meta.gems - GUARD_PRICE, guards = s.meta.guards + 1))
    }

    fun buyOrEquipHat(s: GameState, id: String): GameState? {
        val hat = HATS.firstOrNull { it.id == id } ?: return null
        if (id in s.meta.hats) return s.copy(meta = s.meta.copy(hat = id))
        if (s.meta.gems < hat.price) return null
        return s.copy(meta = s.meta.copy(gems = s.meta.gems - hat.price, hats = s.meta.hats + id, hat = id))
    }

    fun claimQuest(s: GameState, q: QuestDef): GameState {
        if (q.id in s.day.claimed || !Quests.done(q, s.day)) return s
        val g = (q.reward * Perks.from(s.col).gemMult).roundToInt()
        return s.copy(
            day = s.day.copy(claimed = s.day.claimed + q.id),
            meta = s.meta.copy(gems = s.meta.gems + g),
        )
    }

    fun claimChest(s: GameState): GameState {
        val qs = Quests.forDay(s.day.id)
        if (Quests.CHEST_ID in s.day.claimed) return s
        if (!qs.all { it.id in s.day.claimed }) return s
        return s.copy(
            day = s.day.copy(claimed = s.day.claimed + Quests.CHEST_ID),
            meta = s.meta.copy(gems = s.meta.gems + Quests.CHEST_REWARD),
        )
    }

    /** The player pins an app as allowed. Beats the checker. */
    fun allow(s: GameState, pkg: String, now: Long = System.currentTimeMillis()): GameState =
        s.copy(
            meta = s.meta.copy(allow = s.meta.allow + pkg, block = s.meta.block - pkg),
            day = s.day.copy(scans = s.day.scans + 1),
        )

    /** The player pins an app as blocked. Beats the checker. */
    fun block(s: GameState, pkg: String, now: Long = System.currentTimeMillis()): GameState =
        s.copy(
            meta = s.meta.copy(block = s.meta.block + pkg, allow = s.meta.allow - pkg),
            day = s.day.copy(scans = s.day.scans + 1),
        )

    /** Back to whatever the checker says. */
    fun clearPin(s: GameState, pkg: String): GameState =
        s.copy(meta = s.meta.copy(allow = s.meta.allow - pkg, block = s.meta.block - pkg))

    fun signIn(s: GameState, acct: com.screenless.app.data.Account): GameState =
        s.copy(meta = s.meta.copy(account = acct, guest = false))

    fun setAvatar(s: GameState, i: Int): GameState = s.copy(meta = s.meta.copy(avatar = Math.floorMod(i, 12)))

    fun signOut(s: GameState): GameState = s.copy(meta = s.meta.copy(account = null))

    fun continueAsGuest(s: GameState): GameState = s.copy(meta = s.meta.copy(guest = true))

    fun clearToasts(s: GameState): GameState = if (s.toasts.isEmpty()) s else s.copy(toasts = emptyList())

    fun setNotify(s: GameState, on: Boolean): GameState = s.copy(meta = s.meta.copy(notifyOn = on))

    fun markNotified(s: GameState, key: String, now: Long): GameState =
        s.copy(meta = s.meta.copy(notified = s.meta.notified + (key to now)))

    // ---- Debug-only helpers for the Test Lab ----

    fun labAddCharge(s: GameState, amount: Double): GameState =
        s.copy(forge = s.forge.copy(charge = (s.forge.charge + amount).coerceIn(Rules.DEBT_FLOOR, Rules.MAX_CHARGE)))

    fun labAddGems(s: GameState, amount: Int): GameState = s.copy(meta = s.meta.copy(gems = s.meta.gems + amount))

    fun labAddShards(s: GameState, amount: Int): GameState = s.copy(col = s.col.copy(shards = s.col.shards + amount))

    fun labAddFind(s: GameState, now: Long = System.currentTimeMillis()): GameState =
        s.copy(
            adv = s.adv.copy(pending = s.adv.pending + Find(at = now, minutes = 75, call = 60, made = true), lockedTotalMin = s.adv.lockedTotalMin + 75),
            raid = s.raid.copy(queued = s.raid.queued + Raid.damage(75)),
            nest = s.nest.copy(warm = s.nest.warm + 75),
        )
}
