package com.screenless.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.screenless.app.data.Adventure
import com.screenless.app.data.CardRec
import com.screenless.app.data.Cards
import com.screenless.app.data.Forge
import com.screenless.app.data.GameState
import com.screenless.app.data.Meta
import com.screenless.app.data.NestState
import com.screenless.app.data.Pet
import com.screenless.app.data.Power
import com.screenless.app.data.RaidState
import com.screenless.app.data.Track
import com.screenless.app.engine.Nest
import com.screenless.app.engine.Raid
import com.screenless.app.ui.BattleScreen
import com.screenless.app.ui.BossArt
import com.screenless.app.ui.C
import com.screenless.app.ui.CrateArt
import com.screenless.app.ui.EggArt
import com.screenless.app.ui.GrowScreen
import com.screenless.app.ui.HatchScreen
import com.screenless.app.ui.LaunchScreen
import com.screenless.app.ui.PetArt
import com.screenless.app.ui.RaidHero
import com.screenless.app.ui.ScreenlessTheme
import com.screenless.app.ui.ValleyScene
import com.screenless.app.ui.hitsFor
import com.screenless.app.ui.rememberClock
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import java.io.File

private const val W = 540
private const val H = 1170

/** A stretch of a scene to keep as a moving picture: from and to in seconds, frames a second, and how wide. */
private class Clip(val from: Double, val to: Double, val fps: Int = 20, val wide: Int = 360)

/**
 * Plays a scene on a made-up clock and saves the frames asked for.
 * [at] seconds to save. [taps] seconds at which to tap, at [spot] (shares of the screen).
 * [clip] also saves every frame of a stretch, small, into a folder of its own.
 */
@OptIn(ExperimentalComposeUiApi::class)
private fun film(
    out: File, name: String, at: List<Double>, taps: List<Double> = emptyList(), w: Int = W, h: Int = H, scale: Float = 1.35f,
    spot: Offset = Offset(0.5f, 0.55f), clip: Clip? = null, content: @Composable () -> Unit,
) {
    val scene = ImageComposeScene(w, h, Density(scale)) { ScreenlessTheme { content() } }
    try {
        val fps = 40
        val end = (at + taps + listOfNotNull(clip?.to)).max()
        val stills = at.map { (it * fps).toInt() }.toSet()
        val touches = taps.map { (it * fps).toInt() }.toSet()
        val reel = clip?.let { File(out, "clips/$name").apply { mkdirs() } }
        var f = 0
        while (f <= end * fps + 1) {
            val img = scene.render(f * 1_000_000_000L / fps)
            // Some entrances wait on the real clock, so let a little of it pass.
            Thread.sleep(6)
            if (f in stills) {
                File(out, "%s_%04.1f.png".format(java.util.Locale.ROOT, name, f.toDouble() / fps)).writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            }
            if (clip != null && f >= clip.from * fps && f <= clip.to * fps && f % (fps / clip.fps) == 0) {
                val small = Surface.makeRasterN32Premul(clip.wide, clip.wide * h / w)
                small.canvas.drawImageRect(img, Rect.makeWH(w.toFloat(), h.toFloat()), Rect.makeWH(small.width.toFloat(), small.height.toFloat()), SamplingMode.LINEAR, null, true)
                File(reel, "%04d.jpg".format(java.util.Locale.ROOT, f)).writeBytes(small.makeImageSnapshot().encodeToData(EncodedImageFormat.JPEG, 88)!!.bytes)
                small.close()
            }
            if (f in touches) {
                val p = Offset(w * spot.x, h * spot.y)
                scene.sendPointerEvent(PointerEventType.Press, p)
                scene.sendPointerEvent(PointerEventType.Release, p)
            }
            f++
        }
        println("$name: ${f - 1} frames")
    } finally {
        scene.close()
    }
}

private fun battle(wins: Int, hurt: Int, queued: Double): Raid.Battle {
    val cards = Cards.all.filterIndexed { i, _ -> i % 2 == 0 }.associate { it.id to CardRec(count = 1) }
    return Raid.fight(RaidState(wins = wins, hurt = hurt, queued = queued), cards, 3L)!!.second
}

private fun game(wins: Int, trips: Int = 9, call: Int = 60) = GameState(
    meta = Meta(onboarded = true),
    track = Track(permitted = true, cursor = 1),
    forge = Forge(charge = 62.0),
    adv = Adventure(totalTrips = trips, callMin = call),
    raid = RaidState(wins = wins, hurt = Raid.hp(wins) / 3),
    nest = if (trips == 0) NestState() else NestState(6, 71.0, listOf(Pet("vol1", shown = 2), Pet("flo2", shown = 1), Pet("hyd2"), Pet("lun5"))),
)

fun main(args: Array<String>) {
    val out = File(args.firstOrNull() ?: "previews").apply { mkdirs() }

    film(out, "valley", listOf(1.0), w = 1000, h = 1500, scale = 1f) {
        val clock = rememberClock()
        Column {
            for ((hour, wins) in listOf(6.5f to 0, 13f to 3, 18.6f to 6, 23f to 8)) {
                Row {
                    ValleyScene(wins, hour, clock, Modifier.weight(1f), boss = if (wins == 8) null else Raid.boss(wins).id)
                    ValleyScene((wins + 2).coerceAtMost(8), hour, clock, Modifier.weight(1f))
                }
            }
        }
    }
    film(out, "bosses", listOf(1.3), w = 1000, h = 1020, scale = 1f) {
        val clock = rememberClock()
        Column(Modifier.fillMaxSize().background(Color(0xFF6EC3FF))) {
            for (row in Raid.BOSSES.chunked(4)) {
                Row { for (b in row) BossArt(b.id, 250.dp, clock) }
                Row { for (b in row) BossArt(b.id, 250.dp, clock, hurt = true) }
            }
        }
    }
    film(out, "crates", listOf(1.0), w = 1000, h = 750, scale = 1f) {
        val clock = rememberClock()
        Column(Modifier.fillMaxSize().background(Color(0xFF3A2A50))) {
            Row { for (t in 0..3) CrateArt(t, 0f, clock, Modifier.weight(1f)) }
            Row { for (t in 0..3) CrateArt(t, 0.3f + t * 0.23f, clock, Modifier.weight(1f)) }
            Row { for (t in 0..3) CrateArt(t, 1f, clock, Modifier.weight(1f), open = 0.25f + t * 0.25f) }
        }
    }
    film(out, "eggs", listOf(1.0), w = 1000, h = 1130, scale = 1f) {
        val clock = rememberClock()
        Column(Modifier.fillMaxSize().background(Color(0xFF283169)).padding(20.dp)) {
            Row { for (p in Power.values()) EggArt(p, clock, Modifier.weight(1f).padding(6.dp), warm = 0.9f, crack = p.ordinal % 4) }
            for (ids in listOf(listOf("vol1", "flo2", "hyd2", "lun5"), listOf("sol6", "ter7", "win9", "vol8"))) for (stage in 0..2) {
                Row { for (id in ids) PetArt(id, stage, 150.dp, clock, Modifier.padding(start = 60.dp)) }
            }
        }
    }
    film(out, "hero_first", listOf(1.5)) { Box(Modifier.background(C.bg).fillMaxSize().padding(16.dp)) { RaidHero(game(0, trips = 0, call = 0), 0L, 9f, {}, {}) } }
    film(out, "hero", listOf(1.5, 4.0), taps = listOf(2.2, 3.0), spot = Offset(0.865f, 0.3f), clip = Clip(0.5, 6.0)) { Box(Modifier.background(C.bg).fillMaxSize().padding(16.dp)) { RaidHero(game(3), 0L, 17f, {}, {}, onNest = {}) } }
    film(out, "hero_night", listOf(2.0)) { Box(Modifier.background(C.bg).fillMaxSize().padding(16.dp)) { RaidHero(game(5), 0L, 23f, {}, {}, onNest = {}) } }
    // Thrown by hand, with the last one timed. The ring appears once the last leaf has landed and fits 1.04 seconds later.
    val fought = battle(3, 420, 131.0)
    val throws = (0 until hitsFor(fought.damage) - 1).map { 1.0 + it * 0.16 }
    val fit = throws.last() + 0.24 + 1.04
    film(out, "fight", listOf(1.0, 1.6, 2.2, 2.8, 3.2, fit - 0.7, fit - 0.1, fit + 0.2, fit + 0.4, fit + 0.6, fit + 2.0), taps = throws + fit, clip = Clip(0.3, fit + 2.6)) {
        BattleScreen(fought, 14f, "While your phone was locked for 1h 15m", listOf("You called 60 minutes and made it: +25%")) {}
    }
    film(out, "win", listOf(3.0, 4.4, 5.0, 5.6, 6.2, 6.8, 7.4, 8.0, 8.8, 9.6, 11.0), clip = Clip(3.0, 11.0)) {
        BattleScreen(battle(1, 240, 90.0), 17.6f, "While your phone was locked for 45m", emptyList()) {}
    }
    // A short phone, a wide tablet, and the middle of the night.
    film(out, "small", listOf(2.4, 4.2, 6.6), w = 480, h = 852, scale = 1.5f) {
        BattleScreen(battle(3, 420, 131.0), 23f, "While your phone was locked for 1h 15m", listOf("You called 60 minutes and made it: +25%", "Your cards helped: +8%")) {}
    }
    film(out, "wide", listOf(2.4, 10.5), w = 1280, h = 800, scale = 1f) {
        BattleScreen(battle(1, 240, 90.0), 10f, "While your phone was locked for 45m", emptyList()) {}
    }
    film(out, "late", listOf(2.4)) { BattleScreen(battle(7, 100, 220.0), 19.2f, "While your phone was locked for 2h 05m", emptyList()) {} }
    film(out, "hatch", listOf(0.6, 1.4, 2.2, 3.0, 3.4, 3.8, 4.4, 5.5), taps = listOf(1.0, 1.7, 2.4, 6.0), clip = Clip(0.2, 7.0)) { HatchScreen(Nest.Hatched("vol8")) {} }
    film(out, "hatch_small", listOf(1.0, 9.0), w = 480, h = 852, scale = 1.5f) { HatchScreen(Nest.Hatched("flo2")) {} }
    film(out, "hatch_twin", listOf(9.0)) { HatchScreen(Nest.Hatched("sol4", 25)) {} }
    film(out, "grow", listOf(0.6, 1.8, 2.6, 3.4, 4.0, 5.0), clip = Clip(0.3, 6.0)) { GrowScreen(Nest.Grew("ter7", 1)) {} }
    film(out, "gold", listOf(3.4, 5.0)) { GrowScreen(Nest.Grew("lun5", 2)) {} }
    film(out, "launch", listOf(0.3, 0.6, 0.9, 1.2, 1.5, 1.8, 2.1, 2.4, 3.6), clip = Clip(0.1, 4.0)) { LaunchScreen(15f, "Now press the power button", "See you in 60 minutes.", "none", {}, {}, stars = 3) }
    film(out, "launch_night", listOf(0.9, 1.5, 3.6)) { LaunchScreen(22.5f, "Good night", "Leave the phone till morning. Moss will bring back a dream.", "none", {}, {}) }

    val day = DeskState(day = 20_500, focusMin = 75.0, distractMin = 6.0, blocks = 3, laptop = 9, yesterday = PastDay(20_499, 50.0, 12.0, 1))
    val noop = {}
    @Composable
    fun desk(s: DeskState, e: Step?) = DeskScreen(s, e, true, {}, noop, noop, noop, noop, {}, noop, noop, hour = 11f)
    film(out, "laptop_ready", listOf(1.5), w = 860, h = 1900, scale = 2f) { desk(day, null) }
    film(out, "laptop_running", listOf(1.5), w = 860, h = 1580, scale = 2f) { desk(day.copy(block = Block(25, 700.0, 4.0)), null) }
    film(out, "laptop_done", listOf(0.5, 1.4, 3.5), w = 860, h = 1580, scale = 2f) { desk(day, Step(day, Ended.FINISHED, 25)) }
    film(out, "laptop_popup", listOf(1.5), w = 940, h = 860, scale = 2f) { StepOut("YouTube", true, {}, {}) }
}
