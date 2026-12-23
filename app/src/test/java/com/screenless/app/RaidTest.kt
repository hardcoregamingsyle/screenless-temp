package com.screenless.app

import com.screenless.app.data.Adventure
import com.screenless.app.data.CardRec
import com.screenless.app.data.Cards
import com.screenless.app.data.GameState
import com.screenless.app.data.Meta
import com.screenless.app.data.RaidState
import com.screenless.app.data.Rarity
import com.screenless.app.engine.Actions
import com.screenless.app.engine.AppClass
import com.screenless.app.engine.Codes
import com.screenless.app.engine.Engine
import com.screenless.app.engine.Raid
import com.screenless.app.engine.Rules
import com.screenless.app.engine.TrackEvent
import com.screenless.app.engine.TrackEvent.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.random.Random

class RaidTest {
    private val utc = ZoneOffset.UTC
    private val own = "com.screenless.app"

    private fun t(day: Int, h: Int, m: Int = 0): Long = LocalDateTime.of(2026, 3, day, h, m).toInstant(utc).toEpochMilli()

    private fun game(start: Long, trips: Int, raid: RaidState = RaidState(), call: Int = 0): GameState {
        val s = Engine.startTracking(GameState(meta = Meta(onboarded = true)), start, utc, own)
        return s.copy(
            track = s.track.copy(screenOn = false, keyguard = true, resumed = emptySet()),
            adv = Adventure(totalTrips = trips, callMin = call),
            raid = raid,
        )
    }

    /** Locks from [from] to [to], then unlocks. */
    private fun lock(s: GameState, to: Long): GameState = Engine({ AppClass.CORE }, utc).process(
        s, listOf(TrackEvent(to, Kind.SCREEN_ON, "", ""), TrackEvent(to + 1, Kind.KEYGUARD_HIDDEN, "", "")), to + 1000,
    )

    // ---- damage ----

    @Test
    fun oneLongLockBeatsTheSameTimeInPieces() {
        assertEquals(15.0, Raid.damage(15), 0.001)
        assertEquals(30.0, Raid.damage(30), 0.001)
        assertEquals(75.0, Raid.damage(60), 0.001)
        assertEquals(195.0, Raid.damage(120), 0.001)
        assertTrue(Raid.damage(60) > 4 * Raid.damage(15))
        assertEquals("damage stops at the trip cap", Raid.damage(240), Raid.damage(900), 0.001)
        for (m in 1..240) assertTrue(Raid.damage(m) > Raid.damage(m - 1))
    }

    @Test
    fun theFirstMinuteBeatsThePing() {
        val s = lock(game(t(10, 12), trips = 0), t(10, 12, 1))
        assertEquals(1, s.adv.totalTrips)
        assertEquals("first", s.adv.pending.single().kind)
        val (next, home) = Actions.comeHome(s, t(10, 12, 2))!!
        assertTrue(home.battle!!.blows.first().beaten)
        assertEquals(1, next.raid.wins)
        val card = home.loot.single().card!!
        assertTrue("the first card is Rare or better", Cards.byId.getValue(card.cardId).rarity != Rarity.COMMON)
        assertNull("nothing plays twice", Actions.comeHome(next, t(10, 12, 3)))
    }

    @Test
    fun theFirstMissionWorksAtBedtimeToo() {
        val start = t(10, 23)
        val s0 = game(start, trips = 0)
        assertTrue(s0.track.shield)
        val s = lock(s0, t(10, 23, 2))
        assertEquals(1, s.adv.totalTrips)
        assertEquals(1, Actions.comeHome(s, t(10, 23, 3))!!.first.raid.wins)
        // A whole night locked is still only the first mission.
        val slept = lock(s0, t(11, 7))
        assertTrue(slept.raid.queued <= Raid.hp(0) + Raid.NIGHT_DAMAGE + 1)
    }

    @Test
    fun earlyTripsOnlyNeedFiveMinutes() {
        assertEquals(1, lock(game(t(10, 12), trips = 1), t(10, 12, 5)).adv.pending.size)
        assertEquals(0, lock(game(t(10, 12), trips = 1), t(10, 12, 4)).adv.pending.size)
        assertEquals(0, lock(game(t(10, 12), trips = 4), t(10, 12, 14)).adv.pending.size)
        assertEquals(1, lock(game(t(10, 12), trips = 4), t(10, 12, 15)).adv.pending.size)
    }

    @Test
    fun makingTheCallHitsHarderAndMissingItCostsNothing() {
        val plain = lock(game(t(10, 12), trips = 9), t(10, 12, 30))
        val made = lock(game(t(10, 12), trips = 9, call = 30), t(10, 12, 30))
        val missed = lock(game(t(10, 12), trips = 9, call = 60), t(10, 12, 30))
        assertEquals(30.0, plain.raid.queued, 0.01)
        assertEquals(37.5, made.raid.queued, 0.01)
        assertEquals(30.0, missed.raid.queued, 0.01)
        assertEquals(1, made.adv.callHits)
        assertEquals(0, missed.adv.callHits)
        assertEquals("a call is used up either way", 0, missed.adv.callMin)
        assertEquals(60, missed.adv.pending.single().call)
    }

    @Test
    fun shortLocksAddUpQuietly() {
        var s = game(t(10, 12), trips = 9)
        s = lock(s, t(10, 12, 8))
        assertNull("8 damage is not worth a cutscene", Actions.comeHome(s, t(10, 12, 8)))
        s = s.copy(track = s.track.copy(screenOn = false, keyguard = true))
        s = lock(s, t(10, 12, 17))
        assertNotNull(Actions.comeHome(s, t(10, 12, 18)))
    }

    // ---- fights ----

    @Test
    fun leftoverDamageCarriesIntoTheNextBoss() {
        val (r, b) = Raid.fight(RaidState(queued = 160.0), emptyMap(), 1L)!!
        assertEquals(1, r.wins)
        assertEquals(100, r.hurt)
        assertEquals(0.0, r.queued, 0.0)
        assertEquals(listOf(0, 1), b.blows.map { it.wins })
        assertEquals(160, b.damage)
        assertEquals(1, b.trophies.size)
    }

    @Test
    fun strongCardsHelpButOnlyTheBestThree() {
        val all = Cards.all.associate { it.id to CardRec(count = 1) }
        val crew = Raid.crew(all)
        assertEquals(3, crew.size)
        assertEquals(Cards.all.map { it.might }.sortedDescending().take(3), crew.map { it.might })
        assertTrue(Raid.bonus(crew) in 0.05..0.6)
        assertEquals(0.0, Raid.bonus(Raid.crew(emptyMap())), 0.0)
        val r = Raid.fight(RaidState(wins = 7, queued = 100.0), all, 1L)!!
        assertEquals((100 * (1 + Raid.bonus(crew))).toInt().toDouble(), r.second.damage.toDouble(), 1.0)
    }

    @Test
    fun bossesNeverRunOut() {
        var r = RaidState()
        repeat(60) { r = Raid.fight(r.copy(queued = 9000.0), emptyMap(), it.toLong())!!.first }
        assertTrue(r.wins > 20)
        assertTrue(r.hurt < Raid.hp(r.wins))
        assertEquals(8, Raid.restored(r.wins))
        assertTrue(Raid.hp(9) > Raid.hp(1))
    }

    @Test
    fun trophiesAreKeptOnce() {
        val s = GameState(meta = Meta(onboarded = true), raid = RaidState(queued = 60.0))
        val (next, home) = Actions.comeHome(s, 1L)!!
        val tr = home.battle!!.trophies.single()
        assertEquals(1, next.col.cards.getValue(tr.card.cardId).count)
        assertEquals(s.meta.gems + tr.gems, next.meta.gems)
        assertEquals(0.0, next.raid.queued, 0.0)
    }

    @Test
    fun turningBackPaysThreeTimesADay() {
        var s = GameState()
        repeat(5) { s = Actions.turnBack(s) }
        assertEquals(5, s.day.turnBacks)
        assertEquals(Rules.TURN_BACK_DAMAGE * Rules.TURN_BACKS_PER_DAY, s.raid.queued, 0.001)
    }

    // ---- codes ----

    @Test
    fun friendCodesSurviveTheTrip() {
        val rng = Random(4)
        repeat(300) {
            val name = (1..(1 + rng.nextInt(8))).map { 'A' + rng.nextInt(26) }.joinToString("")
            val f = Codes.Friend(name, rng.nextInt(12), rng.nextInt(16), rng.nextInt(2047) * 10, rng.nextInt(128), rng.nextInt(256))
            val code = Codes.friend(f)
            assertEquals(20, code.length)
            val back = Codes.readFriend("Beat this!\nMy Screenless code: ${code.lowercase()} :)")
            assertEquals(f.copy(name = name.lowercase().replaceFirstChar { it.uppercase() }), back)
        }
    }

    @Test
    fun typosAreCaught() {
        val abc = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
        val desk = Codes.desk(Codes.Desk(20, 95, 12, 1, 9))
        val friend = Codes.friend(Codes.Friend("Maya", 3, 4, 2110, 8, 4))
        for (code in listOf(desk, friend)) {
            var slipped = 0
            var tried = 0
            for (i in code.indices) for (c in abc) {
                if (code[i] == '-' || code[i] == c) continue
                tried++
                val bad = code.substring(0, i) + c + code.substring(i + 1)
                if (Codes.readDesk(bad) != null || Codes.readFriend(bad) != null) slipped++
            }
            assertTrue("$slipped of $tried single typos got through", slipped <= tried / 50)
        }
        assertNull(Codes.readDesk(""))
        assertNull(Codes.readFriend("hello there"))
        assertNull("a friend code is not a laptop code", Codes.readDesk(friend))
    }

    @Test
    fun theSameLaptopMinutesNeverPayTwice() {
        val today = 20_500L
        fun code(day: Long, focus: Int, distract: Int = 0) = Codes.desk(Codes.Desk((day and 63).toInt(), focus, distract, 0, 5))
        var r = Actions.redeemDesk(GameState(), code(today, 50), today)
        assertEquals(25.0, r.state!!.raid.queued, 0.001)
        assertEquals(Rules.DESK_BONUS_GEMS, r.gems)
        val s = r.state!!
        assertNull("same code again", Actions.redeemDesk(s, code(today, 50), today).state)
        r = Actions.redeemDesk(s, code(today, 80), today)
        assertEquals("only the 30 new minutes count", 40.0, r.state!!.raid.queued, 0.001)
        assertEquals("the clean day bonus is once a day", 0, r.gems)
        assertNull("yesterday, after today was used", Actions.redeemDesk(s, code(today - 1, 60), today).state)
        assertNotNull(Actions.redeemDesk(GameState(), code(today - 1, 60), today).state)
        assertNull("a week old", Actions.redeemDesk(GameState(), code(today - 7, 60), today).state)
        val big = Actions.redeemDesk(GameState(), code(today, 900, 200), today)
        assertEquals("capped", Rules.DESK_CAP_MIN * Rules.DESK_DAMAGE, big.state!!.raid.queued, 0.001)
        assertEquals("no bonus on a scrolling day", 0, big.gems)
        val typo = Actions.redeemDesk(GameState(), "ABC-DEF-GHJ", today)
        assertNull(typo.state)
        assertTrue(typo.text.isNotEmpty())
    }

    @Test
    fun friendsUpdateInPlace() {
        fun code(name: String, xp: Int) = Codes.friend(Codes.Friend(name, 1, 1, xp, 1, 1))
        var s = Actions.addFriend(GameState(), code("Theo", 100), 1L)!!
        s = Actions.addFriend(s, code("Maya", 200), 2L)!!
        s = Actions.addFriend(s, code("Theo", 900), 3L)!!
        assertEquals(2, s.friends.size)
        assertEquals(900, s.friends.first { it.name == "Theo" }.xp)
        assertNull(Actions.addFriend(s, "nonsense", 4L))
        assertFalse(Actions.removeFriend(s, "Theo").friends.any { it.name == "Theo" })
        assertNotNull(Codes.readFriend(Actions.myCode(s)))
    }
}
