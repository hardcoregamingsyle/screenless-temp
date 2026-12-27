package com.screenless.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.screenless.app.data.CardDef
import com.screenless.app.data.Cards
import com.screenless.app.data.GameState
import com.screenless.app.data.Power
import com.screenless.app.data.Rarity

@Composable
fun CollectionScreen(s: GameState, onCraft: (String) -> Unit) {
    var power by remember { mutableStateOf(Power.SOLAR) }
    var shown by remember { mutableStateOf<CardDef?>(null) }
    var open by remember { mutableStateOf(false) }
    var rules by remember { mutableStateOf(false) }
    val owned = Cards.all.count { (s.col.cards[it.id]?.count ?: 0) > 0 }
    BackHandler(enabled = open || rules) { open = false; rules = false }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                T("Cards", 28, C.ink, FontWeight.ExtraBold, Modifier.weight(1f))
                // Only read, never pressed: a flat tint with no edge.
                Row(
                    Modifier.background(C.goldTint, RoundedCornerShape(50)).padding(start = 10.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon("star", 22.dp)
                    T("${s.col.shards} shards", 16, C.goldDk, FontWeight.ExtraBold, maxLines = 1)
                }
                InfoDot({ rules = true })
            }
            Spacer(Modifier.height(16.dp))
            PowerRow(power) { power = it }
            Spacer(Modifier.height(16.dp))
            PerkBar(s, power)
            Spacer(Modifier.height(24.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (row in Cards.ofPower(power).chunked(3)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (d in row) {
                            val rec = s.col.cards[d.id]
                            Box(Modifier.weight(1f).bouncy({ shown = d; open = true })) {
                                if ((rec?.count ?: 0) > 0) {
                                    CardFace(d, Modifier.fillMaxWidth(), finish = rec?.bestFinish ?: 0, serial = rec?.bestSerial ?: 0)
                                } else {
                                    CardLocked(d, Modifier.fillMaxWidth(), craftable = s.col.shards >= d.rarity.craft)
                                }
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        BottomSheet(open && shown != null, { open = false }) {
            val d = shown
            if (d != null) TallSheet { CardDetail(s, d, onCraft) }
        }
        BottomSheet(rules, { rules = false }) {
            TallSheet {
                SheetTitle("About cards")
                Fact("$owned of ${Cards.all.size} found.")
                Fact("Own 3, 6 and 9 cards of one power to grow its perk. Perks stack as you collect.")
                Fact("A duplicate turns into shards: " + Rarity.entries.joinToString(", ") { "${it.label} ${it.shards}" } + ".")
                Fact("Shards craft a missing card: " + Rarity.entries.joinToString(", ") { "${it.label} ${it.craft}" } + ".")
                Fact("Packs can't be bought. You earn them by putting your phone down.")
            }
        }
    }
}

/** The seven powers in one row of keys. The picked one is tinted and ringed in green, like everything picked. */
@Composable
private fun PowerRow(chosen: Power, onPick: (Power) -> Unit) {
    val shape = RoundedCornerShape(Corner.tile)
    Row(Modifier.widthIn(max = 420.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        for (p in Power.entries) {
            val on = p == chosen
            val line = if (on) C.main else C.line
            Box(
                Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .bouncy({ onPick(p) })
                    .padding(bottom = 2.dp)
                    .ledge(line, 2.dp, Corner.tile)
                    .background(if (on) C.mainTint else C.surface, shape)
                    .border(2.dp, line, shape)
                    .semantics {
                        contentDescription = "${p.label} cards"
                        selected = on
                    },
                contentAlignment = Alignment.Center,
            ) { PowerEmblem(p, 24.dp, tint = p.deep()) }
        }
    }
}

/** The perk of the picked power, with one bar in three steps: 3, 6 and 9 cards. */
@Composable
private fun PerkBar(s: GameState, p: Power) {
    val n = Cards.ofPower(p).count { (s.col.cards[it.id]?.count ?: 0) > 0 }
    Column(Modifier.fillMaxWidth().background(C.bgSoft, RoundedCornerShape(Corner.card)).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            T("${p.label}: ${p.perkName} perk", 16, C.ink, FontWeight.ExtraBold, Modifier.weight(1f))
            T("$n of 9", 14, C.sub, FontWeight.Bold)
        }
        T(p.perkText, 14, C.sub)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (step in 0..2) Bar(((n - step * 3) / 3f).coerceIn(0f, 1f), C.gold, Modifier.weight(1f), height = 12.dp, track = C.surface)
        }
    }
}

/** Everything about one card. Its name is on the card, so it is not said again. */
@Composable
private fun CardDetail(s: GameState, d: CardDef, onCraft: (String) -> Unit) {
    val rec = s.col.cards[d.id]
    val have = (rec?.count ?: 0) > 0
    val finish = rec?.bestFinish ?: 0
    val tilt = rememberTilt(have)
    if (have) {
        CardFace(d, Modifier.width(210.dp), finish = finish, serial = rec?.bestSerial ?: 0, tilt = tilt)
    } else {
        CardLocked(d, Modifier.width(210.dp), craftable = s.col.shards >= d.rarity.craft, label = false)
    }
    Spacer(Modifier.height(16.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PowerEmblem(d.power, 16.dp, tint = d.power.deep())
        T(
            listOfNotNull(d.rarity.label, d.power.label, if (have && finish > 0) (if (finish == 2) "Holo" else "Foil") else null).joinToString(" · "),
            14, C.sub, FontWeight.Bold,
        )
    }
    Spacer(Modifier.height(8.dp))
    if (have) {
        T("\"${d.flavor}\"", 16, C.ink, align = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat(d.might, "Might")
            Stat(d.calm, "Calm")
        }
        Spacer(Modifier.height(16.dp))
        val serial = rec?.bestSerial ?: 0
        T(
            (if (d.rarity.run > 0 && serial > 0) "Best serial #$serial of ${d.rarity.run} · " else "") + "You own ${rec?.count}",
            14, C.faint, FontWeight.Bold,
        )
    } else {
        T("Not found yet. Open packs or craft it.", 16, C.sub, align = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        val can = s.col.shards >= d.rarity.craft
        Solid(
            if (can) "Craft for ${d.rarity.craft} shards" else "Needs ${d.rarity.craft} shards",
            { onCraft(d.id) }, Modifier.fillMaxWidth(), enabled = can,
        )
        if (!can) T("You have ${s.col.shards}.", 14, C.sub, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun Stat(value: Int, label: String) {
    Column(
        Modifier.width(112.dp).background(C.bgSoft, RoundedCornerShape(Corner.card)).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        T("$value", 22, C.ink, FontWeight.ExtraBold)
        T(label, 12, C.sub, FontWeight.Bold)
    }
}
