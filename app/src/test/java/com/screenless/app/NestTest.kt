package com.screenless.app

import com.screenless.app.data.Adventure
import com.screenless.app.data.Cards
import com.screenless.app.data.GameState
import com.screenless.app.data.Meta
import com.screenless.app.data.NestState
import com.screenless.app.data.Pet
import com.screenless.app.data.RaidState
import com.screenless.app.data.Rarity
import com.screenless.app.engine.Actions
import com.screenless.app.engine.AppClass
import com.screenless.app.engine.Engine
import com.screenless.app.engine.Nest
import com.screenless.app.engine.TrackEvent
import com.screenless.app.engine.TrackEvent.Kind
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class NestTest {
    private val utc = ZoneOffset.UTC
    private val engine = Engine({ AppClass.CORE }, utc)

    private fun t(day: Int, h: Int, m: Int = 0): Long = LocalDateTime.of(2026, 3, day, h, m).toInstant(utc).toEpochMilli()

    private fun game(start: Long, nest: NestState = NestState(), locked: Boolean = true): GameState {
        val s = Engine.startTracking(GameState(meta = Meta(onboarded = true, createdAt = 77L)), start, utc, "com.screenless.app")
        return s.copy(
            track = s.track.copy(screenOn = !locked, keyguard = locked, resumed = emptySet()),
            adv = Adventure(totalTrips = 9),
            nest = nest,
        )
    }

    private fun unlock(s: GameState, to: Long) = engine.process(s, listOf(TrackEvent(to, Kind.SCREEN_ON, "", ""), TrackEvent(to + 1, Kind.KEYGUARD_HIDDEN, "", "")), to + 1000)

    private fun lockAgain(s: GameState) = s.copy(track = s.track.copy(screenOn = false, keyguard = true))

    private fun hatch(s: GameState, now: Long = 1L): Pair<GameState, Nest.Hatched> {
        val (next, h, _) = Nest.settle(s.copy(nest = s.nest.copy(warm = Nest.need(s.nest.no).toDouble())), now)
        return next to h.single()
    }

    @Test
    fun onlyALockedPhoneKeepsItWarm() {
        assertEquals(25.0, unlock(game(t(10, 12)), t(10, 12, 25)).nest.warm, 0.05)
        assertEquals("phone in use", 0.0, engine.process(game(t(10, 12), locked = false), emptyList(), t(10, 13)).nest.warm, 0.0)
        var s = unlock(game(t(10, 12)), t(10, 12, 20))
        s = unlock(lockAgain(s), t(10, 12, 50))
        assertEquals("two locks add up, and nothing is counted twice", 50.0, s.nest.warm, 0.1)
    }

    @Test
    fun checkingInWhileLockedDoesNotCountMinutesTwice() {
        var s = game(t(10, 12))
        for (m in 1..40) s = engine.process(s, emptyList(), t(10, 12, m))
        assertEquals(40.0, unlock(s, t(10, 12, 40) + 1).nest.warm, 0.1)
    }

    @Test
    fun aQuietNightWarmsItAndSleepingInDoesNot() {
        val s = unlock(game(t(10, 21, 30)), t(11, 7))
        assertEquals("half an hour of evening and one quiet night", 30.0 + Nest.NIGHT_WARM, s.nest.warm, 1.0)
    }

    @Test
    fun theFirstEggOpensAfterTenMinutesAndIsRareOrBetter() {
        val s = unlock(game(t(10, 12)), t(10, 12, 10))
        assertTrue(Nest.ready(s.nest))
        val (next, home) = Actions.comeHome(s, t(10, 12, 11))!!
        val got = home.hatched.single()
        assertTrue(Cards.byId.getValue(got.id).rarity.ordinal >= Rarity.RARE.ordinal)
        assertEquals(listOf(got.id), next.nest.pets.map { it.id })
        assertEquals(2, next.nest.no)
        assertFalse(Nest.ready(next.nest))
        assertNull("and it opens once", Actions.comeHome(next, t(10, 12, 12)))
        for (seed in 1L..300L) {
            val h = Nest.inside(GameState(meta = Meta(createdAt = seed)))
            assertTrue(Cards.byId.getValue(h.id).rarity.ordinal >= Rarity.RARE.ordinal)
        }
    }

    @Test
    fun whatIsInsideCannotBeRolledAgain() {
        val s = GameState(meta = Meta(createdAt = 5L), nest = NestState(no = 7))
        val a = Nest.inside(s)
        repeat(20) { assertEquals(a, Nest.inside(s.copy(nest = s.nest.copy(warm = it * 5.0), meta = s.meta.copy(gems = it, xp = it * 3.0)))) }
        assertEquals("and it is the colour it said", Nest.power(s), Cards.byId.getValue(a.id).power)
    }

    @Test
    fun theOddsAreTheOnesPrinted() {
        val n = 20_000
        val count = IntArray(4)
        for (seed in 1L..n.toLong()) count[Cards.byId.getValue(Nest.inside(GameState(meta = Meta(createdAt = seed), nest = NestState(no = 3))).id).rarity.ordinal]++
        assertEquals(100.0, Nest.ODDS.sum(), 1e-9)
        for (r in 0..3) assertEquals("rarity $r", Nest.ODDS[r], count[r] * 100.0 / n, 1.5)
    }

    @Test
    fun everyoneHatchesExactlyOnceAndThenItIsGems() {
        var s = GameState(meta = Meta(createdAt = 9L))
        val seen = HashSet<String>()
        repeat(Cards.all.size) {
            val (next, h) = hatch(s, it.toLong())
            assertTrue("a new one every time, not ${h.id} again", h.isNew && seen.add(h.id))
            assertTrue(next.nest.pets.count { p -> p.out } <= Nest.MAX_OUT)
            assertTrue("the newest is out where you can see it", next.nest.pets.last().out)
            s = next
        }
        val gems = s.meta.gems
        val (next, twin) = hatch(s)
        assertFalse(twin.isNew)
        assertEquals(Cards.all.size, next.nest.pets.size)
        assertEquals(gems + Nest.TWIN_GEMS, next.meta.gems)
    }

    @Test
    fun itMakesNoDifferenceHowOftenTheAppIsOpened() {
        var often = GameState(meta = Meta(createdAt = 3L))
        repeat(4) { often = Nest.settle(often.copy(nest = often.nest.copy(warm = often.nest.warm + 60)), 1L).first }
        val (once, hatched, _) = Nest.settle(GameState(meta = Meta(createdAt = 3L), nest = NestState(warm = 240.0)), 1L)
        assertEquals(4, hatched.size)
        assertEquals(often.nest, once.nest)
        assertEquals("nothing is lost", 240.0 - 10 - 30 - 60 - 90, once.nest.warm, 1e-9)
    }

    @Test
    fun theEggWaitsUntilTheLockIsSettled() {
        // The app looks in on a locked phone every few minutes, so the egg can be warm before the lock is over.
        var s = game(t(10, 12))
        for (m in 1..25) s = engine.process(s, emptyList(), t(10, 12, m))
        assertTrue(Nest.ready(s.nest))
        assertNull("still locked", Actions.comeHome(s, t(10, 12, 25)))
        val home = Actions.comeHome(unlock(s, t(10, 12, 26)), t(10, 12, 27))!!.second
        assertNotNull("the fight and the egg come together", home.battle)
        assertEquals(1, home.hatched.size)
        assertTrue(home.loot.isNotEmpty())
    }

    @Test
    fun petsGrowOnLockedTimeAndEachStageIsShownOnce() {
        val pet = Pet("vol1", bornMin = 100.0)
        assertEquals(0, Nest.stage(pet, 100.0 + Nest.GROWN_MIN - 1))
        assertEquals(1, Nest.stage(pet, 100.0 + Nest.GROWN_MIN))
        assertEquals(2, Nest.stage(pet, 100.0 + Nest.GOLD_MIN))
        val s = GameState(adv = Adventure(lockedTotalMin = 100.0 + Nest.GROWN_MIN), nest = NestState(pets = listOf(pet, pet.copy(id = "sol1"))), raid = RaidState(queued = 60.0))
        val (one, home) = Actions.comeHome(s, 1L)!!
        assertEquals(Nest.Grew("vol1", 1), home.grew)
        val (two, _, second) = Nest.settle(one, 2L)
        assertEquals("one at a time", Nest.Grew("sol1", 1), second)
        assertNull(Nest.settle(two, 3L).third)
    }

    @Test
    fun onlyFourAreOutAtOnce() {
        var s = GameState(nest = NestState(pets = Cards.all.take(6).mapIndexed { i, c -> Pet(c.id, out = i < 4) }))
        s = Nest.toggle(s, Cards.all[5].id)
        assertEquals(4, s.nest.pets.count { it.out })
        assertTrue(s.nest.pets[5].out)
        assertFalse("the first one out goes in", s.nest.pets[0].out)
        s = Nest.toggle(s, Cards.all[5].id)
        assertEquals(3, s.nest.pets.count { it.out })
        assertEquals(s, Nest.toggle(s, "nobody"))
    }

    @Test
    fun thePetYouJustCalledStaysOut() {
        val ids = Cards.all.take(5).map { it.id }
        var s = GameState(nest = NestState(pets = ids.mapIndexed { i, id -> Pet(id, out = i > 0, turn = i) }))
        s = Nest.toggle(s, ids[0])
        assertFalse("the longest out goes in", s.nest.pets[1].out)
        s = Nest.toggle(s, ids[1])
        assertTrue("not the one called a moment ago", s.nest.pets[0].out)
        assertFalse(s.nest.pets[2].out)
    }

    @Test
    fun oldSavesGetAnEgg() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val old = json.decodeFromString(GameState.serializer(), """{"meta":{"onboarded":true}}""")
        assertEquals(NestState(), old.nest)
        val now = old.copy(nest = NestState(3, 12.5, listOf(Pet("lun5", 4L, 60.0, 1, false))))
        assertEquals(now, json.decodeFromString(GameState.serializer(), json.encodeToString(GameState.serializer(), now)))
    }
}
