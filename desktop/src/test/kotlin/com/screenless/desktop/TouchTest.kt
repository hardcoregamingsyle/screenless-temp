package com.screenless.desktop

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.screenless.app.data.CardRec
import com.screenless.app.data.Cards
import com.screenless.app.data.GameState
import com.screenless.app.data.RaidState
import com.screenless.app.engine.Nest
import com.screenless.app.engine.Raid
import com.screenless.app.ui.BattleScreen
import com.screenless.app.ui.Fx
import com.screenless.app.ui.FxLayer
import com.screenless.app.ui.GrowScreen
import com.screenless.app.ui.HatchScreen
import com.screenless.app.ui.HoldButton
import com.screenless.app.ui.PetArt
import com.screenless.app.ui.RaidHero
import com.screenless.app.ui.Face
import com.screenless.app.ui.ScreenlessTheme
import com.screenless.app.ui.rememberClock
import org.jetbrains.skia.Bitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plays a finger on the real controls, with no phone needed. */
@OptIn(ExperimentalComposeUiApi::class)
class TouchTest {
    init {
        Face.family = Nunito
    }

    private class Finger(private val scene: ImageComposeScene) {
        private var ms = 0L

        fun wait(forMs: Int) {
            val end = ms + forMs
            while (ms < end) {
                ms += 16
                scene.render(ms * 1_000_000)
            }
        }

        fun press(y: Float) = send(PointerEventType.Press, y)
        fun release(y: Float) = send(PointerEventType.Release, y)

        fun drag(from: Float, to: Float) {
            press(from)
            wait(32)
            for (i in 1..20) {
                send(PointerEventType.Move, from + (to - from) * i / 20)
                wait(16)
            }
            release(to)
            wait(600)
        }

        fun tap(x: Float, y: Float) {
            send(PointerEventType.Press, y, x)
            wait(32)
            send(PointerEventType.Release, y, x)
        }

        private fun send(type: PointerEventType, y: Float, x: Float = 200f) =
            scene.sendPointerEvent(type, Offset(x, y), timeMillis = ms, type = PointerType.Touch)
    }

    /** A hold button from y=300 down, on a page long enough to scroll. */
    private fun button(act: (Finger) -> Unit): Pair<Int, Int> {
        var sent = 0
        val scroll = ScrollState(0)
        val scene = ImageComposeScene(400, 700, Density(1f)) {
            ScreenlessTheme {
                Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                    Spacer(Modifier.height(300.dp))
                    HoldButton("HOLD", "HOLDING", { sent++ }, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(2000.dp))
                }
            }
        }
        try {
            act(Finger(scene).also { it.wait(100) })
        } finally {
            scene.close()
        }
        return sent to scroll.value
    }

    @Test
    fun aFullHoldGoesOffOnce() = assertEquals(1 to 0, button { it.press(325f); it.wait(1600); it.release(325f); it.wait(400) })

    @Test
    fun lettingGoEarlyDoesNothing() = assertEquals(0 to 0, button { it.press(325f); it.wait(500); it.release(325f); it.wait(1500) })

    @Test
    fun aThumbThatStartsOnTheButtonCanStillScroll() {
        val (sent, moved) = button { it.drag(325f, 60f) }
        assertEquals(0, sent)
        assertTrue("moved $moved", moved > 150)
    }

    @Test
    fun theFightCardScrollsFromAnywhere() {
        for (from in 120..640 step 40) {
            var sent = 0
            val scroll = ScrollState(0)
            val scene = ImageComposeScene(400, 700, Density(1f)) {
                ScreenlessTheme {
                    Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                        RaidHero(GameState(), 0L, 14f, {}, { sent++ })
                        Spacer(Modifier.height(2000.dp))
                    }
                }
            }
            try {
                val finger = Finger(scene)
                finger.wait(400)
                finger.drag(from.toFloat(), from - 110f)
            } finally {
                scene.close()
            }
            assertEquals("sent from $from", 0, sent)
            assertTrue("from $from it moved only ${scroll.value}", scroll.value > 40)
        }
    }

    private fun battle(hurt: Int) = Raid.fight(RaidState(wins = 3, hurt = hurt, queued = 131.0), Cards.all.take(12).associate { it.id to CardRec(count = 1) }, 3L)!!.second

    /** Plays [content] with a tap at (x, y) at each of the given times, in ms. */
    private fun play(taps: List<Triple<Int, Float, Float>>, until: Int, content: @Composable () -> Unit) {
        val scene = ImageComposeScene(400, 800, Density(1f)) { ScreenlessTheme { content() } }
        try {
            val finger = Finger(scene)
            var now = 0
            for ((at, x, y) in taps) {
                finger.wait(at - now)
                finger.tap(x, y)
                now = at + 32
            }
            finger.wait(until - now)
        } finally {
            scene.close()
        }
    }

    @Test
    fun aFightLeftAloneWaitsAtTheEnd() {
        var done = 0
        play(emptyList(), 20_000) { BattleScreen(battle(420), 14f, "", emptyList()) { done++ } }
        assertEquals("it does not run off by itself", 0, done)
        play(listOf(Triple(20_000, 200f, 500f)), 21_000) { BattleScreen(battle(420), 14f, "", emptyList()) { done++ } }
        assertEquals("one tap goes on", 1, done)
    }

    @Test
    fun tappingFastThrowsHitsAndDoesNotSkipTheFight() {
        var done = 0
        val mash = (0 until 22).map { Triple(900 + it * 100, 200f, 500f) }
        play(mash, 3_200) { BattleScreen(battle(420), 14f, "", emptyList()) { done++ } }
        assertEquals("still fighting", 0, done)
        play(mash + Triple(12_000, 200f, 500f), 13_000) { BattleScreen(battle(420), 14f, "", emptyList()) { done++ } }
        assertEquals(1, done)
    }

    @Test
    fun skipGoesToTheResult() {
        var done = 0
        // The button sits in the bottom corner.
        play(listOf(Triple(1_200, 356f, 770f), Triple(4_000, 200f, 500f)), 4_600) { BattleScreen(battle(420), 14f, "", emptyList()) { done++ } }
        assertEquals(1, done)
    }

    @Test
    fun anEggOpensByItselfAndTheButtonEndsItOnce() {
        var done = 0
        play(listOf(Triple(16_000, 200f, 755f), Triple(17_000, 200f, 300f)), 18_000) { HatchScreen(Nest.Hatched("sol9")) { done++ } }
        assertEquals(1, done)
        done = 0
        play(listOf(Triple(16_000, 200f, 755f)), 17_000) { GrowScreen(Nest.Grew("vol1", 2)) { done++ } }
        assertEquals(1, done)
    }

    @Test
    fun everyPetCanBeDrawnAtEveryStage() {
        val scene = ImageComposeScene(400, 400, Density(1f)) {
            val clock = rememberClock()
            // On top of each other, because a column would run out of room and leave most of them out.
            Box {
                for (c in Cards.all) for (stage in 0..2) PetArt(c.id, stage, 40.dp, clock)
                // Every strength of the white glow, down to one too faint to see.
                for (ghost in listOf(1f, 0.5f, 0.011f, 0.009f, 0.001f, 0.00001f, 0f, -0.1f)) for (stage in 0..2) PetArt("vol1", stage, 40.dp, clock, ghost = { ghost })
            }
        }
        try {
            scene.render(0)
            scene.render(1_000_000_000)
        } finally {
            scene.close()
        }
    }

    /** The layer with the sparks keeps clear of the system bars, but a flash has to light the whole screen. */
    @Test
    fun theFlashReachesEveryCorner() {
        val fx = Fx(1)
        val scene = ImageComposeScene(400, 800, Density(1f)) {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                Box(fx.shaken(Modifier.padding(top = 40.dp, bottom = 60.dp, start = 90.dp, end = 90.dp).fillMaxSize())) { FxLayer(fx) }
            }
        }
        try {
            scene.render(0)
            fx.flash(0.5f)
            val shot = Bitmap.makeFromImage(scene.render(16_000_000))
            for ((x, y) in listOf(1 to 1, 398 to 1, 1 to 798, 398 to 798, 200 to 400)) {
                val red = (shot.getColor(x, y) shr 16) and 0xFF
                assertTrue("dark at $x, $y: $red", red > 80)
            }
        } finally {
            scene.close()
        }
    }
}
