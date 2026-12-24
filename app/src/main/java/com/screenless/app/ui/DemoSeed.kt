package com.screenless.app.ui

import com.screenless.app.data.Account
import com.screenless.app.data.Adventure
import com.screenless.app.data.CardRec
import com.screenless.app.data.Cards
import com.screenless.app.data.Col
import com.screenless.app.data.Day
import com.screenless.app.data.DayRec
import com.screenless.app.data.Find
import com.screenless.app.data.Forge
import com.screenless.app.data.FriendRec
import com.screenless.app.data.GameState
import com.screenless.app.data.LeagueState
import com.screenless.app.data.Meta
import com.screenless.app.data.NestState
import com.screenless.app.data.Pet
import com.screenless.app.data.RaidState
import com.screenless.app.data.Track
import com.screenless.app.engine.Engine
import com.screenless.app.engine.League
import java.time.ZoneId

/**
 * Fake progress for screenshots. Only used by debug builds, when MainActivity is started with
 * `--es shot <name>`. It never runs for a normal launch.
 */
object DemoSeed {
    val SHOTS = mapOf("raid" to 0, "ko" to 0, "crate" to 0, "hatch" to 0, "grow" to 0, "pets" to 0, "launch" to 0, "mission" to 0, "home" to 0, "debt" to 0, "night" to 0, "back" to 0, "journal" to 0, "cards" to 1, "apps" to 2, "league" to 3, "you" to 4)

    fun state(now: Long, onboarded: Boolean = true, charge: Double = 82.0, shield: Boolean = false, finds: Boolean = false, hurt: Int = 420, brandNew: Boolean = false, egg: Double = 58.0): GameState {
        val zone = ZoneId.systemDefault()
        val dayId = Engine.dayId(now, zone)
        val owned = HashMap<String, CardRec>()
        Cards.all.forEachIndexed { i, d ->
            if (i % 3 != 1 || i < 9) {
                owned[d.id] = CardRec(
                    count = if (i % 4 == 0) 2 else 1,
                    bestSerial = if (d.rarity.run > 0) 40 + i * 7 else 0,
                    bestFinish = if (i % 11 == 0) 2 else if (i % 5 == 0) 1 else 0,
                    first = now - i * 3_600_000L,
                )
            }
        }
        return GameState(
            meta = Meta(
                onboarded = onboarded,
                baselineHours = 5,
                gems = 124,
                xp = 6840.0,
                streakFreezes = 1,
                guards = 2,
                cleanSince = now - (7 * 60 + 20) * 60_000L,
                rewardedH = 6,
                bestStreakH = 31,
                account = Account("Alex", "alex@example.com", "email", now),
                avatar = 3,
                hat = "flower",
                hats = setOf("none", "flower"),
                createdAt = now - 9 * 86_400_000L,
                totalSlips = 4,
            ),
            track = Track(permitted = true, cursor = now, lastEventTs = now, shield = shield),
            forge = Forge(charge = charge, totalPacks = 11),
            day = Day(
                id = dayId, charged = 212.0, screenOn = 64.0, distract = 9.0, drain = 18.0,
                slips = 0, packs = 2, newCards = 3, scans = 1, trips = 2, bestTripMin = 75,
            ),
            history = (6 downTo 1).map { DayRec(dayId - it, 300.0, 140.0 + it * 45.0, 12.0, 0, 20.0) },
            adv = Adventure(
                journal = mapOf("porch" to 2, "puddle" to 1, "orchard" to 3, "mill" to 1, "pines" to 1, "peak" to 1),
                totalTrips = if (brandNew) 0 else 14,
                callMin = if (brandNew) 0 else 60,
                longestMin = 131,
                lockedTotalMin = 3120.0,
                flame = 5,
                bestFlame = 9,
                flameDay = dayId,
                flameDays = setOf(dayId, dayId - 1, dayId - 2),
                restLeft = 1,
                restWeek = League.weekId(dayId),
                plan = "Homework",
                nightStart = if (shield) now - 3_600_000L else 0L,
                pending = if (finds) listOf(Find(now - 60_000L, 75, call = 60, made = true), Find(now - 30_000L, kind = "night")) else emptyList(),
            ),
            raid = if (brandNew) RaidState() else RaidState(wins = 3, hurt = hurt, queued = if (finds) 131.0 else 0.0, total = 1480),
            nest = if (brandNew) NestState() else NestState(
                no = 6, warm = egg,
                pets = listOf(
                    // This one has grown but nobody has seen it yet.
                    Pet("ter7", now - 5 * 86_400_000L, bornMin = 2900.0, out = false),
                    Pet("vol1", now - 8 * 86_400_000L, bornMin = 300.0, shown = 2),
                    Pet("flo2", now - 6 * 86_400_000L, bornMin = 2300.0, shown = 1),
                    Pet("hyd2", now - 3 * 86_400_000L, bornMin = 2980.0),
                    Pet("lun5", now - 86_400_000L, bornMin = 3060.0),
                ),
            ),
            friends = listOf(
                FriendRec("Maya", 5, (League.weekId(dayId) and 15L).toInt(), 2110, 8, 4, now - 3_600_000L),
                FriendRec("Theo", 1, (League.weekId(dayId) and 15L).toInt(), 930, 2, 1, now - 7_200_000L),
            ),
            col = Col(cards = owned, shards = 64, totalPulled = 55),
            league = LeagueState(tier = 1, weekId = League.weekId(dayId), weekXp = 1480.0),
        )
    }
}
