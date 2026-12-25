package com.screenless.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.screenless.app.data.CardDef
import com.screenless.app.data.Cards
import com.screenless.app.data.GameState
import com.screenless.app.data.Pet
import com.screenless.app.data.Rarity
import com.screenless.app.engine.Nest
import kotlinx.coroutines.launch
import kotlin.math.ceil

/** The odds of an egg in words, for everywhere they are printed. */
fun eggOdds(): String = "Common ${Nest.ODDS[0].toInt()} / Rare ${Nest.ODDS[1].toInt()} / Epic ${Nest.ODDS[2].toInt()} / Mythic ${Nest.ODDS[3].toInt()}, in %. " +
    "You never get the same pet twice: once a colour has none of a rarity left, you get the next one up, or if there is none, down"

/** Everyone who has hatched, how far they have grown, and who is out in the valley. */
@Composable
fun PetsScreen(s: GameState, onToggle: (String) -> Unit, onClose: () -> Unit) {
    val clock = rememberClock()
    val pets = s.nest.pets.asReversed()
    val out = pets.count { it.out }
    val missing = remember(s.nest.pets.size) { Cards.all.filter { c -> pets.none { it.id == c.id } } }
    Column(
        Modifier.fillMaxSize().background(C.bg).pointerInput(Unit) { detectTapGestures { } }
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(8.dp))
        Row(Modifier.widthIn(max = 680.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RoundGlyphButton("back", onClose)
            Column(Modifier.weight(1f)) {
                T("Your pets", 24, C.ink, FontWeight.Black)
                T("${pets.size} of ${Cards.all.size} hatched", 12, C.sub, FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyVerticalGrid(
            GridCells.Adaptive(104.dp), Modifier.widthIn(max = 680.dp).weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Card(color = Color(0xFF1C2350), border = Color(0xFF2E3873), edge = Color(0xFF0E1230), pad = 12.dp) {
                    EggRow(s)
                    Spacer(Modifier.height(8.dp))
                    T("Only locked time warms it, and it never goes cold. Who is inside was settled when it was laid.", 13, Color(0xFFCBD3FF), FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    // Two by two when the letters are set large, or the names would break.
                    for (some in Rarity.entries.chunked(if (LocalDensity.current.fontScale > 1.15f) 2 else 4)) Row(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (r in some) {
                            Column(
                                Modifier.weight(1f).background(r.tint(), RoundedCornerShape(12.dp)).padding(vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                T("${Nest.ODDS[r.ordinal].toInt()}%", 15, C.ink, FontWeight.Black)
                                T(r.label, 11, C.ink, FontWeight.ExtraBold)
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    T("Your first egg is Rare or better. No pet comes twice: when a colour runs out of a rarity you get the next one up, or if there is none, down.", 11, Color(0xFFAEB8F0), FontWeight.Bold)
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                T(
                    if (pets.isEmpty()) "Nobody has hatched yet. Lock your phone and the first egg opens after ${Nest.need(1)} minutes."
                    else "Tap a pet to send it out or call it in. $out of ${Nest.MAX_OUT} places in the valley are taken.",
                    13, C.sub, FontWeight.Bold, Modifier.fillMaxWidth(), TextAlign.Center,
                )
            }
            items(pets, key = { it.id }) { p -> PetTile(p, s.adv.lockedTotalMin, clock) { onToggle(p.id) } }
            if (missing.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                T("${missing.size} still to hatch", 18, C.ink, FontWeight.Black, Modifier.padding(top = 10.dp))
            }
            items(missing, key = { "?" + it.id }) { c -> Unknown(c) }
            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(20.dp)) }
        }
    }
}

private val SHADOW = ColorFilter.tint(Color(0xFF5A6590), BlendMode.SrcIn)

/** Someone who has not hatched yet: only a shape, the colour of its egg, and how rare it is. */
@Composable
private fun Unknown(c: CardDef) {
    Column(
        Modifier.background(c.power.main().lighten(0.78f), RoundedCornerShape(20.dp)).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(62.dp)) {
            val px = size.width / 200f
            scale(px, Offset.Zero) { stamp("c.${c.id}", Art.creature(c.id), CREATURE_COLORS, px, 0.55f, SHADOW) }
        }
        T("???", 13, C.ink.copy(alpha = 0.7f), FontWeight.Black)
        T(c.rarity.label, 11, C.ink.copy(alpha = 0.7f), FontWeight.ExtraBold)
    }
}

@Composable
private fun PetTile(p: Pet, lockedTotalMin: Double, clock: State<Float>, onTap: () -> Unit) {
    val card = Cards.byId[p.id] ?: return
    val scope = rememberCoroutineScope()
    val jump = remember { Animatable(0f) }
    val age = lockedTotalMin - p.bornMin
    val goal = if (p.shown == 0) Nest.GROWN_MIN else Nest.GOLD_MIN
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.background(Brush.verticalGradient(listOf(card.power.main().lighten(0.72f), card.power.main().lighten(0.4f))), shape)
            .border(if (p.out) 3.dp else 1.5.dp, if (p.out) C.green else card.power.main(), shape)
            .bouncy({
                Feel.play("chirp", rate = 0.8f + (p.id.hashCode() and 7) * 0.06f)
                scope.launch { hop(jump) }
                onTap()
            }).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PetArt(p.id, p.shown, 78.dp, clock, Modifier.graphicsLayer { translationY = -jump.value.coerceAtLeast(0f) * 16f * density }, squash = { -jump.value * 0.5f })
        T(card.name, 12, C.ink, FontWeight.Black, align = TextAlign.Center, maxLines = 1)
        T(Nest.STAGES[p.shown.coerceIn(0, 2)], 11, C.ink.copy(alpha = 0.75f), FontWeight.ExtraBold)
        Spacer(Modifier.height(5.dp))
        if (p.shown < 2) {
            Bar((age / goal).toFloat(), card.power.deep(), height = 7.dp, track = Color.White.copy(alpha = 0.6f))
            val h = ceil((goal - age).coerceAtLeast(0.0) / 60).toInt()
            T(if (age >= goal) "Ready to grow" else "$h h locked to go", 10, C.ink.copy(alpha = 0.75f), FontWeight.Bold)
        } else {
            T("Fully grown", 10, C.ink.copy(alpha = 0.75f), FontWeight.Bold)
        }
        Spacer(Modifier.height(5.dp))
        Box(Modifier.background(if (p.out) C.green else Color.White.copy(alpha = 0.75f), RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 3.dp)) {
            T(if (p.out) "In the valley" else "Napping", 10, if (p.out) Color.White else C.sub, FontWeight.ExtraBold)
        }
    }
}
