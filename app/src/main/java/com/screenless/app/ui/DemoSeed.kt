package com.screenless.app.ui

import com.screenless.app.data.Account
import com.screenless.app.data.CardRec
import com.screenless.app.data.Cards
import com.screenless.app.data.Col
import com.screenless.app.data.Day
import com.screenless.app.data.Forge
import com.screenless.app.data.GameState
import com.screenless.app.data.LeagueState
import com.screenless.app.data.Meta
import com.screenless.app.data.Track
import com.screenless.app.engine.Engine
import com.screenless.app.engine.League
import java.time.ZoneId

/**
 * Fake progress for screenshots. Only used by debug builds, when MainActivity is started with
 * `--es shot <name>`. It never runs for a normal launch.
 */
object DemoSeed {
    val SHOTS = mapOf("home" to 0, "debt" to 0, "night" to 0, "cards" to 1, "apps" to 2, "league" to 3, "you" to 4)

    fun state(now: Long, onboarded: Boolean = true, charge: Double = 82.0, shield: Boolean = false): GameState {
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
                slips = 0, packs = 2, newCards = 3, scans = 1,
            ),
            col = Col(cards = owned, shards = 64, totalPulled = 55),
            league = LeagueState(tier = 1, weekId = League.weekId(dayId), weekXp = 1480.0),
        )
    }
}
