package com.screenless.desktop

import com.screenless.app.engine.Codes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeskTest {
    private val day = 20_500L
    private val clean = Seen()
    private val tube = Seen("youtube")

    private fun run(s: DeskState, seconds: Int, seen: Seen): Step {
        var st = Step(s)
        for (i in 0 until seconds) {
            st = Desk.tick(st.state, 1.0, seen, day)
            if (st.ended != Ended.NONE) return st
        }
        return st
    }

    private fun started(goal: Int = 25) = Desk.start(DeskState(day = day, pick = goal, laptop = 3))

    @Test
    fun aFinishedBlockKeepsEveryMinute() {
        val st = run(started(), 25 * 60 + 5, clean)
        assertEquals(Ended.FINISHED, st.ended)
        assertEquals(25, st.keptMin)
        assertEquals(1, st.state.blocks)
        assertNull(st.state.block)
        assertEquals(25, Codes.readDesk(Desk.code(st.state))!!.focusMin)
    }

    @Test
    fun aQuickWrongClickIsFineButStayingIsNot() {
        var st = run(started(), 600, clean)
        st = run(st.state, 14, tube)
        assertEquals(Ended.NONE, st.ended)
        assertNotNull(st.state.block)
        st = run(st.state, 60, clean)
        st = run(st.state, 14, tube)
        assertEquals("the grace had refilled", Ended.NONE, st.ended)
        st = run(st.state, 5, tube)
        assertEquals(Ended.BROKEN, st.ended)
        assertEquals(1, st.state.slips)
        assertEquals("half of about 11 minutes", 5, st.keptMin)
    }

    @Test
    fun hoppingInAndOutIsNotFreeScrolling() {
        var s = started(90)
        repeat(20) {
            val a = run(s, 5, tube)
            if (a.ended == Ended.BROKEN) return
            s = run(a.state, 5, clean).state
        }
        throw AssertionError("half the time was spent scrolling and the block survived")
    }

    @Test
    fun beingAwayPausesAndSleepIsIgnored() {
        val s = started()
        assertEquals(0.0, run(s, 100, Seen(idleSec = 900)).state.block!!.doneSec, 0.0)
        assertEquals(0.0, Desk.tick(s, 8 * 3600.0, clean, day).state.block!!.doneSec, 0.0)
        assertEquals("a video left running with nobody there", 0.0, run(s, 100, Seen("youtube", 2 * 3600)).state.distractMin, 0.0)
        assertEquals("watching without touching anything still counts", 2.0, run(DeskState(day = day), 120, Seen("youtube", 1200)).state.distractMin, 0.01)
    }

    @Test
    fun switchedOffDistractionsDoNotCount() {
        val s = Desk.flip(started(), "youtube")
        val st = run(s, 60, tube)
        assertEquals(Ended.NONE, st.ended)
        assertEquals(60.0, st.state.block!!.doneSec, 0.01)
        assertEquals(0.0, st.state.distractMin, 0.0)
        assertTrue(Desk.counts(Desk.flip(s, "youtube"), "youtube"))
        assertTrue("Discord is off until switched on", !Desk.counts(DeskState(), "discord"))
    }

    @Test
    fun aNewDayStartsFromZero() {
        val s = run(started(15), 15 * 60 + 1, clean).state
        val next = Desk.tick(s, 1.0, clean, day + 1).state
        assertEquals(0.0, next.focusMin, 0.0)
        assertEquals(15.0, next.totalMin, 0.01)
    }

    @Test
    fun yesterdaysCodeIsStillThereInTheMorning() {
        val s = run(started(50), 50 * 60 + 1, clean).state
        val next = Desk.tick(s, 1.0, clean, day + 1).state
        val d = Codes.readDesk(Desk.yesterdaysCode(next)!!)!!
        assertEquals(50, d.focusMin)
        assertEquals((day and 63).toInt(), d.day)
        assertEquals(25, Desk.yesterdaysHits(next))
        assertNull("two days later it is gone", Desk.yesterdaysCode(Desk.roll(next, day + 2)))
        assertNull("a laptop left off for a week", Desk.yesterdaysCode(Desk.roll(s, day + 7)))
    }

    @Test
    fun hidingBehindTheQuestionDoesNotHelp() {
        val mine = Seen(own = true)
        assertEquals("youtube", Desk.behind(mine, "youtube").distraction)
        assertNull("no question up, so it is just our own window", Desk.behind(mine, null).distraction)
        assertNull("went back to work", Desk.behind(clean, "youtube").distraction)
        assertEquals(Ended.BROKEN, run(started(), 16, Desk.behind(mine, "youtube")).ended)
    }

    /** Runs on Windows, Mac and Linux in the cloud, so the calls into each system are really made. */
    @Test
    fun lookingWorksOnThisComputer() {
        val watch = Watch.forThisComputer()
        repeat(3) { assertTrue(watch.look().idleSec >= 0) }
        if ("mac" in System.getProperty("os.name").lowercase()) assertNotNull("a Mac tells how long it was left alone", macIdleSec())
    }

    // Titles as real browsers write them.
    @Test
    fun sitesAreFoundInRealTitles() {
        fun chrome(t: String) = Distractions.find("C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe", "$t - Google Chrome")
        assertEquals("youtube", chrome("YouTube"))
        assertEquals("youtube", chrome("(12) Top 10 fails - YouTube"))
        assertEquals("instagram", chrome("Instagram"))
        assertEquals("instagram", chrome("Some One (@someone) \u2022 Instagram photos and videos"))
        assertEquals("tiktok", chrome("TikTok - Make Your Day"))
        assertEquals("tiktok", chrome("funny cat | TikTok"))
        assertEquals("reddit", chrome("Reddit - Dive into anything"))
        assertEquals("reddit", chrome("What is this bug? : r/whatsthisbug"))
        assertEquals("x", chrome("(3) Home / X"))
        assertEquals("facebook", chrome("(1) Facebook"))
        assertEquals("twitch", chrome("somebody - Twitch"))
        assertEquals("netflix", chrome("Netflix"))
        assertEquals("youtube", Distractions.find("msedge.exe", "Lofi beats - YouTube and 3 more pages - Personal - Microsoft\u200b Edge"))
        assertEquals("youtube", Distractions.find("msedge.exe", "Lofi beats - YouTube - Microsoft\u200b Edge"))
        assertEquals("x", Distractions.find("msedge.exe", "(2) Home / X and 1 more page - Personal - Microsoft\u200b Edge"))
        assertEquals("youtube", Distractions.find("firefox.exe", "Lofi beats - YouTube \u2014 Mozilla Firefox"))
        assertEquals("youtube", chrome("Wikipedia explained - YouTube"))
        assertEquals("games", Distractions.find("C:\\Games\\RobloxPlayerBeta.exe", "Roblox"))
        assertEquals("games", Distractions.find("C:\\runtime\\bin\\javaw.exe", "Minecraft 1.21.4 - Singleplayer"))
        assertEquals("games", Distractions.find("Minecraft.Windows.exe", "Minecraft"))
    }

    @Test
    fun workIsLeftAlone() {
        fun chrome(t: String) = Distractions.find("chrome.exe", "$t - Google Chrome")
        assertNull(chrome("YouTube and teenagers essay - Google Docs"))
        assertNull(chrome("How to use the Instagram API - Stack Overflow"))
        assertNull(chrome("Solve for X - Khan Academy"))
        assertNull(Distractions.find("msedge.exe", "Homework plan and 2 more pages - Personal - Microsoft\u200b Edge"))
        assertNull(chrome("New Tab"))
        assertNull(chrome(""))
        assertNull(chrome("YouTube - Wikipedia"))
        assertNull(chrome("youtube - Google Search"))
        assertNull(Distractions.find("brave.exe", "youtube - Brave Search - Brave"))
        assertEquals("youtube", Distractions.find("firefox.exe", "Lofi beats - YouTube \u2014 Firefox Developer Edition"))
        assertEquals("youtube", Distractions.find("firefox.exe", "Lofi beats - YouTube \u2014 Firefox Nightly Private Browsing"))
        assertNull(chrome("Instagram - Google Docs"))
        assertNull(Distractions.find("msedge.exe", "YouTube - Wikipedia - Personal - Microsoft\u200b Edge"))
        assertNull(Distractions.find("msedge.exe", "YouTube - Wikipedia - Microsoft\u200b Edge"))
        assertNull(Distractions.find("javaw.exe", "My project - IntelliJ"))
        assertNull(Distractions.find("WINWORD.EXE", "YouTube - Word"))
        assertNull(Distractions.find("", ""))
    }
}
