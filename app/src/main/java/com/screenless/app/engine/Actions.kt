package com.screenless.app.engine

import com.screenless.app.data.CardRec
import com.screenless.app.data.Cards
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
}
