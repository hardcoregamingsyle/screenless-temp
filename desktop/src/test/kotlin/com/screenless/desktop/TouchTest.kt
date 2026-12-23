package com.screenless.desktop

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.screenless.app.data.GameState
import com.screenless.app.ui.HoldButton
import com.screenless.app.ui.RaidHero
import com.screenless.app.ui.ScreenlessTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plays a finger on the real controls, with no phone needed. */
@OptIn(ExperimentalComposeUiApi::class)
class TouchTest {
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

        private fun send(type: PointerEventType, y: Float) =
            scene.sendPointerEvent(type, Offset(200f, y), timeMillis = ms, type = PointerType.Touch)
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
}
