package com.screenless.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

/** What goes in a bottom sheet. It scrolls, so nothing is lost on a short screen or with large letters. */
@Composable
internal fun ColumnScope.TallSheet(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/** The heading of a sheet of rules. */
@Composable
internal fun SheetTitle(text: String) {
    T(text, 22, C.ink, FontWeight.ExtraBold, Modifier.padding(bottom = 8.dp), TextAlign.Center)
}

/** One rule or piece of fine print in a sheet, so that screens do not have to carry them. */
@Composable
internal fun Fact(text: String) {
    T(text, 16, C.sub, FontWeight.Medium, Modifier.fillMaxWidth().padding(vertical = 4.dp))
}

/** Everyone who has hatched. Who they are, and sending them out or calling them in, is a tap away. */
@Composable
fun PetsScreen(s: GameState, onToggle: (String) -> Unit, onClose: () -> Unit) {
    val clock = rememberClock()
    val pets = s.nest.pets.asReversed()
    val out = pets.count { it.out }
    val missing = remember(s.nest.pets.size) { Cards.all.filter { c -> pets.none { it.id == c.id } } }
    var rest by remember { mutableStateOf(false) }
    var rules by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf(false) }
    BackHandler(enabled = open || rules) { open = false; rules = false }

    Box(Modifier.fillMaxSize().background(C.bg).pointerInput(Unit) { detectTapGestures { } }) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.widthIn(max = 480.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RoundGlyphButton("back", onClose)
                T("Pets", 28, C.ink, FontWeight.ExtraBold, Modifier.weight(1f))
                T("${pets.size} of ${Cards.all.size}", 16, C.sub, FontWeight.Bold)
                InfoDot({ rules = true })
            }
            Spacer(Modifier.height(8.dp))
            LazyVerticalGrid(
                GridCells.Fixed(3), Modifier.widthIn(max = 480.dp).fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) { NestRow(s, clock) }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    T(
                        if (pets.isEmpty()) "Nobody has hatched yet. Lock your phone." else "$out of ${Nest.MAX_OUT} out in the valley",
                        14, C.sub, FontWeight.Bold, Modifier.padding(top = 8.dp),
                    )
                }
                items(pets, key = { it.id }) { p ->
                    PetTile(p, s.adv.lockedTotalMin, clock) { chosen = p.id; open = true }
                }
                // Everyone still to come is one line, with their shapes behind it.
                if (missing.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                    Card(Modifier.padding(top = 8.dp), pad = 0.dp, onClick = { rest = !rest }) {
                        ListRow("${missing.size} still to hatch", Modifier.padding(horizontal = 16.dp)) {
                            Glyph(if (rest) "chevD" else "chevR", 24.dp, C.sub)
                        }
                    }
                }
                if (rest) items(missing, key = { "?" + it.id }) { c -> Unknown(c) }
                item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(24.dp)) }
            }
        }

        val pet = pets.firstOrNull { it.id == chosen }
        BottomSheet(open && pet != null, { open = false }) {
            if (pet != null) TallSheet {
                PetDetail(pet, s.adv.lockedTotalMin, out >= Nest.MAX_OUT, clock) {
                    chirp(pet.id)
                    onToggle(pet.id)
                    open = false
                }
            }
        }
        BottomSheet(rules, { rules = false }) { TallSheet { PetRules() } }
    }
}

private fun chirp(id: String) {
    Feel.play("chirp", rate = 0.8f + (id.hashCode() and 7) * 0.06f)
}

/** How far to the next stage, 0..1. Golden has nowhere left to go, so its bar is full. */
private fun growth(p: Pet, lockedTotalMin: Double): Float =
    if (p.shown >= 2) 1f
    else ((lockedTotalMin - p.bornMin) / (if (p.shown == 0) Nest.GROWN_MIN else Nest.GOLD_MIN)).toFloat().coerceIn(0f, 1f)

/** The egg that is warming, as one plain line. */
@Composable
private fun NestRow(s: GameState, clock: State<Float>) {
    val power = Nest.power(s)
    val left = Nest.left(s.nest)
    val share = Nest.share(s.nest)
    // Only read, never pressed: a flat tile with no edge. The bar is gold, the egg's colour everywhere.
    Row(
        Modifier.fillMaxWidth().background(C.bgSoft, RoundedCornerShape(Corner.card)).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        EggArt(power, clock, Modifier.width(48.dp), warm = share)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            T(
                if (left == 0) "It is about to hatch!" else "Hatches in $left locked ${if (left == 1) "minute" else "minutes"}",
                16, C.ink, FontWeight.ExtraBold,
            )
            Bar(share, C.gold, track = C.surface)
        }
    }
}

private val SHADOW = ColorFilter.tint(C.faint, BlendMode.SrcIn)

/** Someone who has not hatched yet: only a shape, the colour of its egg, and how rare it is. */
@Composable
private fun Unknown(c: CardDef) {
    Column(
        Modifier.fillMaxWidth().background(C.bgSoft, RoundedCornerShape(Corner.card)).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(56.dp)) {
            val px = size.width / 200f
            scale(px, Offset.Zero) { stamp("c.${c.id}", Art.creature(c.id), CREATURE_COLORS, px, 0.55f, SHADOW) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            PowerEmblem(c.power, 16.dp, tint = c.power.deep())
            T(c.rarity.label, 12, C.sub, FontWeight.Bold)
        }
    }
}

/** A pet in the grid: its picture, its name and how far it has grown. Tinted and ringed in green means it is out. */
@Composable
private fun PetTile(p: Pet, lockedTotalMin: Double, clock: State<Float>, onTap: () -> Unit) {
    val card = Cards.byId[p.id] ?: return
    val scope = rememberCoroutineScope()
    val jump = remember { Animatable(0f) }
    // Every name gets the room of two lines, so that the tiles in a row stand level.
    val nameRoom = with(LocalDensity.current) { 38.sp.toDp() }
    Card(
        color = if (p.out) C.mainTint else C.surface,
        border = if (p.out) C.main else C.line,
        pad = 8.dp,
        onClick = {
            chirp(p.id)
            scope.launch { hop(jump) }
            onTap()
        },
    ) {
        PetArt(
            p.id, p.shown, 88.dp, clock,
            Modifier.align(Alignment.CenterHorizontally).graphicsLayer { translationY = -jump.value.coerceAtLeast(0f) * 16f * density },
            squash = { -jump.value * 0.5f },
        )
        Box(Modifier.fillMaxWidth().height(nameRoom), contentAlignment = Alignment.Center) {
            T(card.name, 14, C.ink, FontWeight.ExtraBold, align = TextAlign.Center, maxLines = 2)
        }
        Spacer(Modifier.height(4.dp))
        Bar(growth(p, lockedTotalMin), if (p.shown < 2) C.green else C.gold, height = 10.dp, track = if (p.out) C.surface else C.locked)
    }
}

/** One pet, up close. [full] says every place in the valley is taken. */
@Composable
private fun PetDetail(p: Pet, lockedTotalMin: Double, full: Boolean, clock: State<Float>, onToggle: () -> Unit) {
    val card = Cards.byId[p.id] ?: return
    val age = lockedTotalMin - p.bornMin
    val goal = if (p.shown == 0) Nest.GROWN_MIN else Nest.GOLD_MIN
    PetArt(p.id, p.shown, 144.dp, clock)
    T(card.name, 22, C.ink, FontWeight.ExtraBold, align = TextAlign.Center)
    T(
        "${Nest.STAGES[p.shown.coerceIn(0, 2)]} · ${card.rarity.label} ${card.power.label} · ${if (p.out) "in the valley" else "napping"}",
        14, C.sub, FontWeight.Bold, align = TextAlign.Center,
    )
    Spacer(Modifier.height(16.dp))
    Bar(growth(p, lockedTotalMin), if (p.shown < 2) C.green else C.gold)
    Spacer(Modifier.height(8.dp))
    T(
        when {
            p.shown >= 2 -> "Fully grown"
            age >= goal -> "Ready to grow"
            else -> "${ceil((goal - age) / 60).toInt()} h of locked phone to go"
        },
        14, C.sub, FontWeight.Bold,
    )
    Spacer(Modifier.height(16.dp))
    if (p.out) {
        Solid("Call it in", onToggle, Modifier.fillMaxWidth(), tone = Tone.SOFT)
    } else {
        Solid("Send to the valley", onToggle, Modifier.fillMaxWidth())
        if (full) T("Whoever has been out longest goes in for a nap.", 14, C.sub, modifier = Modifier.padding(top = 8.dp), align = TextAlign.Center)
    }
}

/** How eggs and pets work, odds and all. */
@Composable
private fun PetRules() {
    SheetTitle("How eggs work")
    Fact("Only locked time warms the egg, and it never goes cold. A quiet night adds ${Nest.NIGHT_WARM.toInt()} minutes.")
    Fact("Who is inside was settled when the egg was laid.")
    Spacer(Modifier.height(8.dp))
    for (r in Rarity.entries) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(12.dp).background(r.tint(), CircleShape))
            T(r.label, 16, C.ink, FontWeight.Bold, Modifier.weight(1f))
            T("${Nest.ODDS[r.ordinal].toInt()}%", 16, C.ink, FontWeight.ExtraBold)
        }
    }
    Spacer(Modifier.height(8.dp))
    Fact("Your first egg is Rare or better.")
    Fact("No pet comes twice: when a colour runs out of a rarity you get the next one up, or if there is none, down.")
    Fact("Once every pet is home, an egg brings ${Nest.TWIN_GEMS} gems instead.")
    Fact("A pet grows up ${Nest.GROWN_MIN / 60} locked hours after it hatches, and turns golden at ${Nest.GOLD_MIN / 60}.")
    Fact("${Nest.MAX_OUT} pets fit in the valley. Send out one more and whoever has been out longest naps.")
    Fact("Pets are company: they change nothing about your luck or your damage.")
}
