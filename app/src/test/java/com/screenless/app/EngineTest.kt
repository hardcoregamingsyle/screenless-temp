package com.screenless.app

import com.screenless.app.data.Adventure
import com.screenless.app.data.CardRec
import com.screenless.app.data.Cards
import com.screenless.app.data.Day
import com.screenless.app.data.Find
import com.screenless.app.data.Forge
import com.screenless.app.data.GameState
import com.screenless.app.data.Meta
import com.screenless.app.engine.Actions
import com.screenless.app.engine.AppClass
import com.screenless.app.engine.Engine
import com.screenless.app.auth.Auth
import com.screenless.app.engine.AppKnowledge
import com.screenless.app.engine.Gatekeeper
import com.screenless.app.engine.Kind as AppKind
import com.screenless.app.engine.Side
import com.screenless.app.engine.AppFacts
import com.screenless.app.engine.League
import com.screenless.app.engine.Packs
import com.screenless.app.engine.Quests
import com.screenless.app.engine.Rules
import com.screenless.app.engine.TrackEvent
import com.screenless.app.engine.TrackEvent.Kind
import com.screenless.app.engine.Zones
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.random.Random

class EngineTest {
    private val utc = ZoneOffset.UTC
    private val zone: ZoneId = utc
    private val own = "com.screenless.app"
    private val insta = "com.instagram.android"
    private val phone = "com.google.android.dialer"

    private val classify: (String) -> AppClass = { p ->
        when (p) {
            own -> AppClass.SELF
            phone -> AppClass.CORE
            else -> AppClass.DISTRACTING
        }
    }

    private fun t(day: Int, h: Int, m: Int = 0, s: Int = 0): Long =
        LocalDateTime.of(2026, 3, day, h, m, s).toInstant(utc).toEpochMilli()

    /** Fresh game, tracking starts at [start] with the phone locked (screen off). */
    private fun fresh(start: Long, screenOn: Boolean = false, shield: Boolean = false): GameState {
        val s = Engine.startTracking(GameState(meta = Meta(onboarded = true)), start, zone, own)
        // Past the first few trips, which have easier rules of their own (see RaidTest).
        return s.copy(
            track = s.track.copy(screenOn = screenOn, keyguard = !screenOn, resumed = emptySet(), shield = shield),
            adv = Adventure(totalTrips = 10),
        )
    }

    private fun run(s: GameState, ev: List<TrackEvent>, now: Long) = Engine(classify, zone).process(s, ev, now)

    private fun ev(ts: Long, k: Kind, pkg: String = "") = TrackEvent(ts, k, pkg, "")

    @Test
    fun lockedPhoneChargesOnePerMinute() {
        val s = run(fresh(t(10, 9)), emptyList(), t(10, 10))
        assertEquals(60.0, s.forge.charge, 0.01)
        assertEquals(0, Rules.tierOf(s.forge.charge))
    }

    @Test
    fun tiersUpgradeEveryThirtyMinutes() {
        assertEquals(-1, Rules.tierOf(44.9))
        assertEquals(0, Rules.tierOf(45.0))
        assertEquals(1, Rules.tierOf(75.0))
        assertEquals(2, Rules.tierOf(105.0))
        assertEquals(3, Rules.tierOf(135.0))
        val s = run(fresh(t(10, 9)), emptyList(), t(10, 13))
        assertEquals(Rules.MAX_CHARGE, s.forge.charge, 0.01) // capped
    }

    @Test
    fun phoneOnButCalmChargesHalfSpeed() {
        val start = t(10, 9)
        val s0 = fresh(start)
        // screen on, unlocked, sitting on the home screen for an hour
        val ev = listOf(ev(start, Kind.SCREEN_ON), ev(start, Kind.KEYGUARD_HIDDEN))
        val s = run(s0, ev, t(10, 10))
        assertEquals(30.0, s.forge.charge, 0.01)
    }

    @Test
    fun whitelistedAppChargesHalfSpeedAndKeepsStreak() {
        val start = t(10, 9)
        val ev = listOf(
            ev(start, Kind.SCREEN_ON), ev(start, Kind.KEYGUARD_HIDDEN), ev(start, Kind.RESUMED, phone),
        )
        val s = run(fresh(start), ev, t(10, 10))
        assertEquals(30.0, s.forge.charge, 0.01)
        assertEquals(0, s.day.slips)
        assertEquals(start, s.meta.cleanSince)
    }

    @Test
    fun scrollingDrainsTwoPerMinuteWithinGrace() {
        val start = t(10, 9)
        val s0 = fresh(start).let { it.copy(forge = it.forge.copy(charge = 100.0)) }
        // 10 seconds in Instagram: under the 15 s grace
        val ev = listOf(
            ev(start, Kind.SCREEN_ON), ev(start, Kind.KEYGUARD_HIDDEN), ev(start, Kind.RESUMED, insta),
            ev(start + 10_000, Kind.PAUSED, insta), ev(start + 10_000, Kind.SCREEN_OFF),
        )
        val s = run(s0, ev, start + 10_000)
        assertEquals(0, s.day.slips)
        assertEquals(100.0 - 2.0 * (10.0 / 60.0), s.forge.charge, 0.01)
    }

    @Test
    fun fifteenSecondsInAScrollAppWipesChargeAndStreak() {
        val start = t(10, 9)
        val s0 = fresh(start).let { it.copy(forge = it.forge.copy(charge = 120.0), meta = it.meta.copy(cleanSince = start - 5 * 3_600_000L)) }
        val ev = listOf(
            ev(start, Kind.SCREEN_ON), ev(start, Kind.KEYGUARD_HIDDEN), ev(start, Kind.RESUMED, insta),
        )
        val s = run(s0, ev, start + 20_000)
        assertEquals(1, s.day.slips)
        // wipe to <= 0, then a few more seconds of -2/min
        assertTrue("charge should be wiped, was ${s.forge.charge}", s.forge.charge <= 0.0)
        assertTrue(s.forge.charge >= -31.0)
        assertEquals(-1, Rules.tierOf(s.forge.charge))
        // streak reset to the moment of the slip (15 s in)
        assertEquals(start + 15_000, s.meta.cleanSince)
        assertEquals(5, s.meta.bestStreakH)
    }

    @Test
    fun slipWithNoChargeCostsAtLeastThirty() {
        val start = t(10, 9)
        val ev = listOf(
            ev(start, Kind.SCREEN_ON), ev(start, Kind.KEYGUARD_HIDDEN), ev(start, Kind.RESUMED, insta),
        )
        val s = run(fresh(start), ev, start + 15_000)
        assertEquals(-30.0, s.forge.charge, 0.01)
    }

    @Test
    fun chargeGuardSoaksUpTheSlip() {
        val start = t(10, 9)
        val s0 = fresh(start).let { it.copy(forge = it.forge.copy(charge = 100.0), meta = it.meta.copy(guards = 1)) }
        val ev = listOf(
            ev(start, Kind.SCREEN_ON), ev(start, Kind.KEYGUARD_HIDDEN), ev(start, Kind.RESUMED, insta),
        )
        val s = run(s0, ev, start + 16_000)
        assertEquals(0, s.meta.guards)
        assertTrue(s.forge.charge > 99.0)
        assertTrue(s.forge.lastSlipGuarded)
    }

    @Test
    fun streakFreezeKeepsTheStreak() {
        val start = t(10, 9)
        val since = start - 3 * 3_600_000L
        val s0 = fresh(start).let { it.copy(meta = it.meta.copy(streakFreezes = 1, cleanSince = since)) }
        val ev = listOf(
            ev(start, Kind.SCREEN_ON), ev(start, Kind.KEYGUARD_HIDDEN), ev(start, Kind.RESUMED, insta),
        )
        val s = run(s0, ev, start + 20_000)
        assertEquals(0, s.meta.streakFreezes)
        assertEquals(since, s.meta.cleanSince)
    }

    @Test
    fun lockScreenGlanceNeverDrains() {
        val start = t(10, 9)
        val s0 = fresh(start).let { it.copy(forge = it.forge.copy(charge = 50.0)) }
        // screen turns on but the keyguard stays up, Instagram "resumed" in the background must be ignored
        val ev = listOf(ev(start, Kind.SCREEN_ON), ev(start, Kind.KEYGUARD_SHOWN), ev(start, Kind.RESUMED, insta))
        val s = run(s0, ev, start + 120_000)
        assertEquals(0, s.day.slips)
        assertTrue(s.forge.charge >= 50.0)
    }

    @Test
    fun sleepShieldBlocksOvernightFarming() {
        // Phone untouched from 21:00 to 07:00. Only 21:00-22:00 counts. Shield holds until first pick-up.
        val start = t(10, 21)
        val s = run(fresh(start), emptyList(), t(11, 7))
        assertEquals(60.0, s.forge.charge, 0.01)
        assertTrue(s.track.shield)
    }

    @Test
    fun shieldEndsAtFirstPickUpAfterFourAm() {
        val start = t(10, 21)
        val pick = t(11, 6, 30)
        val ev = listOf(ev(pick, Kind.SCREEN_ON), ev(pick, Kind.KEYGUARD_HIDDEN), ev(pick, Kind.RESUMED, phone))
        val s = run(fresh(start), ev, t(11, 7, 30))
        assertFalse(s.track.shield)
        // 60 (21-22) + 60 min of calm phone-on at 0.5/min = 90
        assertEquals(90.0, s.forge.charge, 0.05)
    }

    @Test
    fun phoneUseBeforeFourAmDoesNotEndTheShield() {
        val start = t(10, 21)
        val peek = t(11, 2)
        val ev = listOf(
            ev(peek, Kind.SCREEN_ON), ev(peek, Kind.KEYGUARD_HIDDEN), ev(peek, Kind.RESUMED, own),
            ev(peek + 60_000, Kind.PAUSED, own), ev(peek + 60_000, Kind.SCREEN_OFF),
        )
        val s = run(fresh(start), ev, t(11, 3))
        assertTrue(s.track.shield)
        // a minute of calm phone-on at night: -2
        assertEquals(60.0 - 2.0, s.forge.charge, 0.05)
    }

    @Test
    fun nightScrollingBurnsFourPerMinuteAndGoesIntoDebt() {
        val start = t(10, 23)
        val s0 = fresh(start, shield = true)
        val ev = listOf(
            ev(start, Kind.SCREEN_ON), ev(start, Kind.KEYGUARD_HIDDEN), ev(start, Kind.RESUMED, insta),
        )
        val s = run(s0, ev, start + 10 * 60_000L)
        assertTrue("expected debt, was ${s.forge.charge}", s.forge.charge < 0.0)
        assertTrue(s.forge.charge >= Rules.DEBT_FLOOR)
        assertEquals(1, s.day.slips)
    }

    @Test
    fun debtCanBeEarnedBackBeforeNewPacks() {
        val start = t(11, 9)
        val s0 = fresh(start).let { it.copy(forge = it.forge.copy(charge = -30.0)) }
        val s = run(s0, emptyList(), start + 40 * 60_000L)
        assertEquals(10.0, s.forge.charge, 0.05)
        assertEquals(-1, Rules.tierOf(s.forge.charge))
    }

    @Test
    fun duplicateEventsAreNotCountedTwice() {
        val start = t(10, 9)
        val e = listOf(ev(start + 1000, Kind.SCREEN_ON), ev(start + 1000, Kind.SCREEN_ON), ev(start + 1000, Kind.KEYGUARD_HIDDEN))
        val once = run(fresh(start), e, start + 60_000)
        val again = run(once, e, start + 120_000)
        // 1 minute locked (minus 1 s) + then phone on idle for the rest; no double credit
        assertTrue(again.forge.charge < 3.0)
    }

    @Test
    fun syncingTwiceGivesTheSameAnswerAsOnce() {
        val start = t(10, 9)
        val once = run(fresh(start), emptyList(), t(10, 11))
        val twice = run(run(fresh(start), emptyList(), t(10, 10)), emptyList(), t(10, 11))
        assertEquals(once.forge.charge, twice.forge.charge, 0.001)
    }

    @Test
    fun hourlyStreakEarnsGems() {
        val start = t(10, 9)
        val s = run(fresh(start), emptyList(), start + 3 * 3_600_000L + 1000)
        // milestones at 1h (+1) and 3h (+2)
        assertEquals(10 + 1 + 2, s.meta.gems)
        assertEquals(3, s.meta.rewardedH)
    }

    @Test
    fun streakMultiplierRisesWithCleanHours() {
        assertEquals(1.0, Rules.streakMult(0), 0.0)
        assertEquals(1.5, Rules.streakMult(12), 0.0)
        assertEquals(2.0, Rules.streakMult(100), 0.0)
    }

    @Test
    fun midnightRollsTheDayAndKeepsHistory() {
        val start = t(10, 23)
        val s = run(fresh(start, shield = false), emptyList(), t(11, 1))
        assertEquals(1, s.history.size)
        assertTrue(s.history.first().charged > 0.0)
    }

    @Test
    fun timezoneCheatIsDetectedByLongitude() {
        val sydney = ZoneId.of("Australia/Sydney")
        // User is physically in London (lon ~0) but set the phone to Sydney.
        val z = Zones.resolve(-0.1, sydney, t(10, 12))
        assertEquals(0, z.rules.getOffset(java.time.Instant.ofEpochMilli(t(10, 12))).totalSeconds)
        // Honest case: phone says Sydney and the user really is in Sydney.
        val ok = Zones.resolve(151.2, sydney, t(10, 12))
        assertEquals(sydney, ok)
    }

    // ---- while the phone is locked ----

    private fun unlock(ts: Long) = listOf(ev(ts, Kind.SCREEN_ON), ev(ts, Kind.KEYGUARD_HIDDEN))

    /** 20 seconds in Instagram, then the phone is locked again. */
    private fun slipAndLock(start: Long): List<TrackEvent> {
        val end = start + 20_000L
        return listOf(
            ev(start, Kind.SCREEN_ON), ev(start, Kind.KEYGUARD_HIDDEN), ev(start, Kind.RESUMED, insta),
            ev(end, Kind.PAUSED, insta), ev(end, Kind.SCREEN_OFF), ev(end, Kind.KEYGUARD_SHOWN),
        )
    }

    @Test
    fun staringAtScreenlessEarnsNothing() {
        val start = t(10, 9)
        val ev = listOf(ev(start, Kind.SCREEN_ON), ev(start, Kind.KEYGUARD_HIDDEN), ev(start, Kind.RESUMED, own))
        val s = run(fresh(start), ev, t(10, 10))
        assertEquals(0.0, s.forge.charge, 0.01)
    }

    @Test
    fun aLockedStretchBringsSomethingHomeOnUnlock() {
        val start = t(10, 9)
        val back = start + 75 * 60_000L
        val s = run(fresh(start), unlock(back), back)
        assertEquals(1, s.adv.pending.size)
        assertEquals(75, s.adv.pending.first().minutes)
        assertEquals(1, s.day.trips)
        assertEquals(0.0, s.adv.tripMin, 0.0)
    }

    @Test
    fun aShortLockBringsNothing() {
        val start = t(10, 9)
        val back = start + 10 * 60_000L
        assertTrue(run(fresh(start), unlock(back), back).adv.pending.isEmpty())
    }

    @Test
    fun aLockScreenGlanceDoesNotEndTheTrip() {
        val start = t(10, 9)
        val glance = start + 20 * 60_000L
        val ev = listOf(ev(glance, Kind.SCREEN_ON), ev(glance + 5_000L, Kind.SCREEN_OFF))
        val s = run(fresh(start), ev, start + 40 * 60_000L)
        assertTrue(s.adv.pending.isEmpty())
        assertEquals(40.0, s.adv.tripMin, 0.01)
    }

    @Test
    fun theFlameLightsOnceADayAtTheGoal() {
        val start = t(10, 9)
        val s = run(fresh(start), emptyList(), start + 3 * 3_600_000L)
        assertEquals(1, s.adv.flame)
        assertEquals(Engine.dayId(start, zone), s.adv.flameDay)
    }

    @Test
    fun twoRestDaysCoverMissesAndTheThirdPutsTheFlameOut() {
        val start = t(10, 9)
        // Tuesday: light the flame, then pick the phone up and leave the screen on for days.
        val lit = run(fresh(start), emptyList(), t(10, 12))
        val covered = run(lit, unlock(t(10, 12)), t(13, 1))
        assertEquals(1, covered.adv.flame)
        assertEquals(0, covered.adv.restLeft)
        val out = run(covered, emptyList(), t(14, 1))
        assertEquals(0, out.adv.flame)
    }

    @Test
    fun anEasierGoalWaitsUntilTomorrow() {
        val hard = Actions.setGoal(GameState(), 90)
        assertEquals(90, hard.adv.goalMin)
        val easier = Actions.setGoal(hard, 30)
        assertEquals(90, easier.adv.goalMin)
        assertEquals(30, easier.adv.nextGoalMin)
    }

    @Test
    fun aComebackLockReturnsHalfTheChargeAndTheStreak() {
        val start = t(10, 9)
        val s0 = fresh(start).let {
            it.copy(forge = it.forge.copy(charge = 100.0), meta = it.meta.copy(cleanSince = start - 5 * 3_600_000L, rewardedH = 3))
        }
        val locked = start + 20_000L
        val slipped = run(s0, slipAndLock(start), locked)
        assertNotNull(slipped.adv.comeback)
        val back = run(slipped, emptyList(), locked + 31 * 60_000L)
        assertEquals(null, back.adv.comeback)
        // 31 locked minutes, plus half of the 100 that was lost, minus the last 5 seconds of scrolling
        assertEquals(31.0 + 50.0 - 2.0 * (5.0 / 60.0), back.forge.charge, 0.05)
        assertEquals(start + 15_000L - 5 * 3_600_000L, back.meta.cleanSince)
        assertEquals("milestones are not paid twice", 10, back.meta.gems)
    }

    @Test
    fun aQuietNightBringsADream() {
        val start = t(10, 21)
        val s = run(fresh(start), unlock(t(11, 7)), t(11, 7))
        assertEquals(1, s.adv.pending.count { it.kind == "night" })
    }

    @Test
    fun usingThePhoneAtNightMeansNoDream() {
        val start = t(10, 21)
        val late = t(10, 23)
        val until = late + 10 * 60_000L
        val ev = listOf(
            ev(late, Kind.SCREEN_ON), ev(late, Kind.KEYGUARD_HIDDEN), ev(late, Kind.RESUMED, phone),
            ev(until, Kind.PAUSED, phone), ev(until, Kind.SCREEN_OFF), ev(until, Kind.KEYGUARD_SHOWN),
        ) + unlock(t(11, 7))
        val s = run(fresh(start), ev, t(11, 7))
        assertEquals(0, s.adv.pending.count { it.kind == "night" })
    }

    @Test
    fun finishedQuestsArePaidAtMidnightEvenIfNeverTapped() {
        val start = t(10, 9)
        val s0 = fresh(start).let {
            it.copy(day = it.day.copy(packs = 3, trips = 5, charged = 500.0, bestTripMin = 200, bestStreakH = 5))
        }
        val s = run(s0, emptyList(), t(11, 0, 30))
        // 10 to start, 11 from the 1h/3h/6h/12h streak milestones, then the three quests and the chest
        val quests = Quests.forDay(s0.day.id).sumOf { it.reward } + Quests.CHEST_REWARD
        assertEquals(10 + 11 + quests, s.meta.gems)
    }

    @Test
    fun openingFindsPaysOnceAndFillsTheJournal() {
        val s0 = GameState(adv = Adventure(pending = listOf(Find(at = 1000L, minutes = 120))))
        val (s, loot) = Actions.collectFinds(s0, 2000L)!!
        assertEquals(1, loot.size)
        assertEquals(3, loot.first().place!!.band)
        assertEquals(10 + 12, s.meta.gems)
        assertTrue(s.adv.pending.isEmpty())
        assertEquals(1, s.adv.journal.size)
        assertEquals(null, Actions.collectFinds(s, 3000L))
    }

    @Test
    fun theShieldEndsTheTripSoLastEveningDoesNotCountTwice() {
        val start = t(10, 20)
        val s = run(fresh(start), unlock(t(11, 7)), t(11, 7))
        assertEquals(listOf(120), s.adv.pending.filter { it.kind == "trip" }.map { it.minutes })
        assertEquals(1, s.adv.flame)
        assertEquals(0, s.day.bestTripMin)
    }

    @Test
    fun aDayTheScreenNeverCameOnStillLightsTheFlame() {
        val s = run(fresh(t(10, 21)), emptyList(), t(12, 0, 1))
        assertEquals(2, s.adv.flame)
    }

    @Test
    fun aSecondSlipGivesUpTheStreakPartOfTheComeback() {
        val start = t(10, 9)
        val again = start + 10 * 60_000L
        val s0 = fresh(start).let {
            it.copy(forge = it.forge.copy(charge = 100.0), meta = it.meta.copy(cleanSince = start - 5 * 3_600_000L))
        }
        val s = run(s0, slipAndLock(start) + slipAndLock(again), again + 20_000L)
        assertEquals(0, s.adv.comeback!!.streakHours)
        assertEquals(50.0, s.adv.comeback!!.charge, 0.01)
    }

    @Test
    fun aSlipAtNightCanStillBeWonBackInTheMorning() {
        val start = t(10, 23)
        val s0 = fresh(start, shield = true).let { it.copy(forge = it.forge.copy(charge = 100.0)) }
        val wake = t(11, 7)
        val lock = t(11, 7, 1)
        val ev = slipAndLock(start) + unlock(wake) + listOf(ev(lock, Kind.SCREEN_OFF), ev(lock, Kind.KEYGUARD_SHOWN))
        val s = run(s0, ev, t(11, 7, 40))
        assertEquals(null, s.adv.comeback)
        assertEquals(Engine.dayId(wake, zone), s.adv.comebackDay)
        assertTrue("half the lost charge came back, was ${s.forge.charge}", s.forge.charge > 80.0)
    }

    // ---- packs ----

    @Test
    fun packsHaveFiveCardsAndALastCardOfRareOrBetter() {
        val rng = Random(42)
        repeat(300) {
            val tier = it % 4
            val r = Packs.roll(tier, emptyMap(), 0, 0, rng).result
            assertEquals(5, r.pulls.size)
            val best = r.pulls.maxOf { p -> Cards.byId.getValue(p.cardId).rarity.ordinal }
            assertTrue(best >= 1)
        }
    }

    @Test
    fun mythicPityKicksIn() {
        val rolled = Packs.roll(0, emptyMap(), 0, Packs.MYTHIC_PITY - 1, Random(1))
        val best = rolled.result.pulls.maxOf { Cards.byId.getValue(it.cardId).rarity.ordinal }
        assertEquals(3, best)
        assertEquals(0, rolled.sinceMythic)
    }

    @Test
    fun higherTiersDropRarerCards() {
        fun mythicRate(tier: Int): Double {
            val rng = Random(7)
            var n = 0
            val trials = 4000
            repeat(trials) {
                val r = Packs.roll(tier, emptyMap(), 0, 0, rng).result
                n += r.pulls.count { p -> Cards.byId.getValue(p.cardId).rarity.ordinal == 3 }
            }
            return n.toDouble() / trials
        }
        assertTrue(mythicRate(3) > mythicRate(0))
    }

    @Test
    fun claimingResetsChargeAndStoresCards() {
        val s0 = GameState(forge = Forge(charge = 80.0))
        val (s, res) = Actions.claimPack(s0, Random(3), 1000L)!!
        assertEquals(1, res.tier)
        assertEquals(0.0, s.forge.charge, 0.0)
        assertEquals(5, s.col.totalPulled)
        assertEquals(1, s.day.packs)
        assertNotNull(s.col.cards.values.firstOrNull())
    }

    @Test
    fun cannotClaimBelowFortyFive() {
        assertEquals(null, Actions.claimPack(GameState(forge = Forge(charge = 44.0))))
    }

    @Test
    fun craftingNeedsEnoughShards() {
        val def = Cards.ofRarity(com.screenless.app.data.Rarity.COMMON).first()
        val poor = GameState(col = com.screenless.app.data.Col(shards = 5))
        assertEquals(null, Actions.craft(poor, def.id))
        val rich = GameState(col = com.screenless.app.data.Col(shards = 50))
        val s = Actions.craft(rich, def.id)!!
        assertEquals(1, s.col.cards.getValue(def.id).count)
        assertEquals(50 - def.rarity.craft, s.col.shards)
    }

    @Test
    fun powerSetsGiveBonuses() {
        val solar = Cards.ofPower(com.screenless.app.data.Power.SOLAR).take(6)
        val col = com.screenless.app.data.Col(cards = solar.associate { it.id to CardRec(count = 1) })
        val perks = com.screenless.app.engine.Perks.from(col)
        assertEquals(1.2, perks.xpMult, 0.001)
        assertEquals(1.0, perks.chargeMult, 0.001)
    }

    @Test
    fun catalogHasNineCardsPerPower() {
        for (p in com.screenless.app.data.Power.values()) assertEquals(9, Cards.ofPower(p).size)
        assertEquals(63, Cards.all.size)
        assertEquals(Cards.all.size, Cards.all.map { it.id }.toSet().size)
    }

    @Test
    fun leagueStandingsAreStableAndIncludeYou() {
        val a = League.standings(0, 2900, 1500.0, 3.0)
        val b = League.standings(0, 2900, 1500.0, 3.0)
        assertEquals(a, b)
        assertEquals(League.SIZE, a.size)
        assertEquals(1, a.count { it.you })
    }

    // ---- app checker ----

    private fun facts(
        pkg: String,
        label: String = pkg,
        cat: Int = -1,
        comps: List<String> = emptyList(),
        libs: List<String> = emptyList(),
        installer: String? = "com.android.vending",
        perms: List<String> = emptyList(),
        screens: List<String> = emptyList(),
        sdks: Set<String> = emptySet(),
        media: Boolean = false,
        mb: Double = 20.0,
    ) = AppFacts(
        pkg, label, cat, false, installer, comps, libs, perms, mb,
        screens = screens, sdks = sdks, mediaService = media, codeRead = sdks.isNotEmpty(),
    )

    private fun sideOf(pkg: String, label: String = pkg, cat: Int = -1, comps: List<String> = emptyList(), libs: List<String> = emptyList()) =
        Gatekeeper.evaluate(facts(pkg, label, cat, comps, libs)).side

    @Test
    fun knownTimeSinksAreBlocked() {
        for (p in listOf("com.instagram.android", "com.zhiliaoapp.musically", "com.google.android.youtube", "com.snapchat.android", "com.netflix.mediaclient")) {
            assertEquals(p, Side.BLOCK, sideOf(p))
        }
        assertFalse(Gatekeeper.evaluate(facts("com.instagram.android")).pass)
    }

    @Test
    fun musicAndBankingAppsAreAllowed() {
        val allowed = listOf(
            "com.spotify.music", "com.google.android.apps.youtube.music",
            "com.snapwork.hdfc", "com.sbi.SBIFreedomPlus", "net.one97.paytm", "com.phonepe.app", "com.chase.sig.android",
        )
        for (p in allowed) assertEquals(p, Side.ALLOW, sideOf(p))
    }

    @Test
    fun youtubeMusicIsAllowedEvenThoughYoutubeIsBlocked() {
        assertEquals(AppKind.MUSIC, AppKnowledge.lookup("com.google.android.apps.youtube.music.foo"))
        assertEquals(AppKind.VIDEO, AppKnowledge.lookup("com.google.android.youtube"))
        assertEquals(Side.ALLOW, sideOf("com.google.android.apps.youtube.music"))
        assertEquals(Side.BLOCK, sideOf("com.google.android.youtube"))
    }

    @Test
    fun unknownBankingAppsAreAllowedByName() {
        assertEquals(Side.ALLOW, sideOf("com.fancy.regionalbank.app", "Regional Bank"))
        assertEquals(Side.ALLOW, sideOf("com.example.xyz", "Super UPI Wallet"))
    }

    @Test
    fun aiAssistantsAreNotPunishedForHavingFeedScreens() {
        assertEquals(Side.ALLOW, sideOf("com.anthropic.claude"))
        assertEquals(Side.ALLOW, sideOf("com.openai.chatgpt"))
        // An AI app we have never heard of, with feed-shaped and discover-shaped screens.
        val screens = listOf("com.example.ui.FeedActivity", "com.example.ui.DiscoverFragment", "com.example.ui.ChatActivity")
        assertEquals(Side.ALLOW, sideOf("com.example.assistant", "Claude", comps = screens))
        assertEquals(Side.ALLOW, sideOf("com.example.assistant2", "ChatGPT", comps = screens))
        assertEquals(Side.ALLOW, sideOf("com.example.assistant3", "Gemini", comps = screens))
    }

    @Test
    fun messengersAreAllowed() {
        assertEquals(Side.ALLOW, sideOf("com.whatsapp"))
        assertEquals(Side.ALLOW, sideOf("org.telegram.messenger"))
    }

    @Test
    fun noAppIsEverLeftUndecided() {
        // The checker has two answers only. This guards against a "maybe" creeping back in.
        assertEquals(setOf(Side.ALLOW, Side.BLOCK), Side.values().toSet())
        assertEquals(setOf(Side.ALLOW, Side.BLOCK), AppKind.values().map { it.side }.toSet())
    }

    @Test
    fun browsersAndErrandAppsAreAllowedAndFeedsAreBlocked() {
        assertEquals(Side.ALLOW, sideOf("com.android.chrome"))
        assertEquals(Side.ALLOW, sideOf("com.application.zomato"))
        assertEquals(Side.ALLOW, sideOf("in.swiggy.android"))
        assertEquals(Side.BLOCK, sideOf("com.discord"))
        assertEquals(Side.BLOCK, sideOf("com.amazon.mShop.android.shopping"))
        assertEquals(Side.BLOCK, sideOf("com.zerodha.kite3"))
        assertEquals(Side.BLOCK, sideOf("com.nis.app"))
    }

    @Test
    fun productivityToolsAreAllowed() {
        val v = Gatekeeper.evaluate(facts("com.example.studynotes", cat = Gatekeeper.CAT_PRODUCTIVITY))
        assertTrue(v.pass)
    }

    @Test
    fun adLoadedGamesAreBlocked() {
        val v = Gatekeeper.evaluate(
            facts("com.studio.runner", cat = Gatekeeper.CAT_GAME, comps = listOf("com.applovin.adview.AppLovinFullscreenActivity", "com.unity3d.ads.adunit.AdUnitActivity"), libs = listOf("libunity.so")),
        )
        assertEquals(Side.BLOCK, v.side)
        assertFalse(v.pass)
    }

    @Test
    fun appsWithNoCluesAreAllowedAsPlainTools() {
        val v = Gatekeeper.evaluate(facts("com.zzz.qwerty", "Qwerty"))
        assertEquals(Side.ALLOW, v.side)
        assertEquals(AppKind.PLAIN, v.kind)
        assertFalse(v.sure)
    }

    @Test
    fun anAdAndPurchaseLoadedAppWithNoToolCluesIsBlocked() {
        val ads = listOf("com.applovin.adview.X", "com.ironsource.sdk.Y", "com.chartboost.sdk.Z")
        val v = Gatekeeper.evaluate(facts("com.zzz.fun", "Fun Thing", comps = ads, perms = listOf("com.android.vending.BILLING")))
        assertEquals(Side.BLOCK, v.side)
        assertEquals(AppKind.HOOKY, v.kind)
    }

    @Test
    fun aToolWithAdsIsNotBlockedBecauseOfThem() {
        val ads = listOf("com.applovin.adview.X", "com.ironsource.sdk.Y", "com.chartboost.sdk.Z")
        val v = Gatekeeper.evaluate(facts("com.zzz.pdfthing", "PDF Scanner", comps = ads, perms = listOf("com.android.vending.BILLING")))
        assertEquals(Side.ALLOW, v.side)
    }

    @Test
    fun aCloseCallStillPicksASideAndSaysItWasAGuess() {
        // "quiz" says learning (5), "arcade" says game (6): too close, so the stronger evidence wins.
        val v = Gatekeeper.evaluate(facts("com.zz.quizarcade", "Quiz Arcade"))
        assertEquals(Side.BLOCK, v.side)
        assertFalse(v.sure)
        assertEquals("Best guess", v.checks.first().title)
    }

    @Test
    fun readingTheCodeRecognisesAnUnknownBank() {
        val sdks = setOf("org.npci.upi.security.services", "com.example.ui")
        val v = Gatekeeper.evaluate(facts("com.zz.app", "Zz", sdks = sdks))
        assertEquals(Side.ALLOW, v.side)
        assertEquals(AppKind.BANKING, v.kind)
    }

    @Test
    fun readingTheCodeRecognisesAnUnknownGame() {
        val sdks = setOf("com.unity3d.player", "com.unity3d.ads.adunit", "com.applovin.sdk")
        val v = Gatekeeper.evaluate(facts("com.zz.app", "Zz", sdks = sdks, perms = listOf("com.android.vending.BILLING")))
        assertEquals(Side.BLOCK, v.side)
        assertEquals(AppKind.GAME, v.kind)
    }

    @Test
    fun screenTitlesAndMediaPlayersAreClues() {
        val bank = Gatekeeper.evaluate(facts("com.zz.a", "Zz", screens = listOf("Transfer money", "Beneficiaries")))
        assertEquals(AppKind.BANKING, bank.kind)
        val player = Gatekeeper.evaluate(facts("com.zz.b", "Zy", media = true))
        assertEquals(AppKind.MUSIC, player.kind)
        assertEquals(Side.ALLOW, player.side)
    }

    @Test
    fun dexReaderListsThePackagesInsideTheCode() {
        // A tiny hand-made classes.dex with two classes, laid out the way the real format does it.
        val names = listOf("Lcom/unity3d/player/UnityPlayer;", "Lorg/npci/upi/Lib;")
        val head = 112
        val strIds = head
        val typeIds = strIds + names.size * 4
        var dataOff = typeIds + names.size * 4
        val body = java.io.ByteArrayOutputStream()
        val offs = ArrayList<Int>()
        for (n in names) {
            offs.add(dataOff + body.size())
            body.write(n.length)             // length (short enough for one byte)
            body.write(n.toByteArray())
            body.write(0)
        }
        val dex = ByteArray(dataOff + body.size())
        fun put(o: Int, v: Int) { for (i in 0..3) dex[o + i] = ((v shr (8 * i)) and 0xFF).toByte() }
        "dex\n035\u0000".toByteArray().copyInto(dex)
        put(56, names.size); put(60, strIds)
        put(64, names.size); put(68, typeIds)
        for (i in names.indices) { put(strIds + i * 4, offs[i]); put(typeIds + i * 4, i) }
        body.toByteArray().copyInto(dex, dataOff)
        val found = com.screenless.app.engine.DexReader.packages(dex)
        assertEquals(setOf("com.unity3d.player", "org.npci.upi"), found)
        assertTrue(com.screenless.app.engine.DexReader.has(found, "com.unity3d"))
        assertFalse(com.screenless.app.engine.DexReader.has(found, "com.unity"))
        assertTrue(com.screenless.app.engine.DexReader.packages(ByteArray(10)).isEmpty())
    }

    @Test
    fun everyVerdictExplainsItself() {
        for (p in listOf("com.instagram.android", "com.spotify.music", "com.zzz.qwerty", "com.android.chrome")) {
            val v = Gatekeeper.evaluate(facts(p))
            assertTrue(p, v.checks.isNotEmpty())
            assertTrue(p, v.why.isNotBlank())
        }
    }

    // ---- email accounts ----

    @Test
    fun emailValidation() {
        assertTrue(Auth.validEmail("  Alex@Example.com "))
        assertFalse(Auth.validEmail("alex@"))
        assertFalse(Auth.validEmail("alex@example"))
        assertFalse(Auth.validEmail("a b@example.com"))
        assertFalse(Auth.validEmail("a@@example.com"))
        assertEquals("alex@example.com", Auth.cleanEmail("  Alex@Example.com "))
    }

    @Test
    fun passwordRules() {
        assertNotNull(Auth.passwordProblem("short1"))
        assertNotNull(Auth.passwordProblem("123456789"))
        assertNotNull(Auth.passwordProblem("password1"))
        assertEquals(null, Auth.passwordProblem("moss-eats-leaves"))
    }

    @Test
    fun passwordHashIsSaltedAndChecks() {
        val salt = ByteArray(16) { it.toByte() }
        val other = ByteArray(16) { (it + 1).toByte() }
        val h = Auth.makeHash("moss-eats-leaves", salt)
        assertTrue(Auth.matches("moss-eats-leaves", Auth.makeSalt(salt), h))
        assertFalse(Auth.matches("moss-eats-leaf", Auth.makeSalt(salt), h))
        assertFalse(h == Auth.makeHash("moss-eats-leaves", other))
    }

    @Test
    fun defaultsAreSane() {
        assertEquals(0.0, Day().charged, 0.0)
        assertEquals(135.0, Rules.MAX_CHARGE, 0.0)
    }
}
