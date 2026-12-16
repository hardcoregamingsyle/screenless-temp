package com.screenless.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.screenless.app.data.CardDef
import com.screenless.app.data.Cards
import com.screenless.app.data.GameState
import com.screenless.app.data.Power
import com.screenless.app.data.Rarity
import com.screenless.app.engine.Perks

@Composable
fun CollectionScreen(s: GameState, onCraft: (String) -> Unit) {
    var power by remember { mutableStateOf(Power.SOLAR) }
    var shown by remember { mutableStateOf<CardDef?>(null) }
    var open by remember { mutableStateOf(false) }
    val owned = Cards.all.count { (s.col.cards[it.id]?.count ?: 0) > 0 }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    T("Collection", 28, C.ink, FontWeight.Black)
                    T("$owned of ${Cards.all.size} found", 14, C.sub, FontWeight.Bold)
                }
                Row(
                    Modifier.background(C.goldTint, RoundedCornerShape(50)).padding(start = 8.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon("star", 22.dp)
                    T("${s.col.shards} shards", 14, C.goldDk, FontWeight.Black)
                }
            }
            Bar(owned.toFloat() / Cards.all.size, C.purple)

            // power tabs
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (p in Power.values()) {
                    val n = Cards.ofPower(p).count { (s.col.cards[it.id]?.count ?: 0) > 0 }
                    val on = p == power
                    Row(
                        Modifier
                            .background(if (on) p.main() else C.bgSoft, RoundedCornerShape(50))
                            .bouncy({ power = p })
                            .padding(start = 8.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.size(28.dp).background(if (on) Color.White.copy(alpha = 0.9f) else p.main().copy(alpha = 0.2f), CircleShape), contentAlignment = Alignment.Center) {
                            PowerEmblem(p, 18.dp, tint = if (on) p.deep() else p.deep())
                        }
                        T(p.label, 14, if (on) Color.White else C.ink, FontWeight.ExtraBold)
                        T("$n/9", 12, if (on) Color.White.copy(alpha = 0.85f) else C.faint, FontWeight.Bold)
                    }
                }
            }

            PerkCard(s, power)

            val list = Cards.ofPower(power)
            for (row in list.chunked(3)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (d in row) {
                        val rec = s.col.cards[d.id]
                        val have = (rec?.count ?: 0) > 0
                        Box(Modifier.weight(1f).bouncy({ shown = d; open = true })) {
                            if (have) {
                                CardFace(d, Modifier.fillMaxWidth(), finish = rec?.bestFinish ?: 0, serial = rec?.bestSerial ?: 0)
                                if ((rec?.count ?: 0) > 1) {
                                    Box(
                                        Modifier.align(Alignment.BottomEnd).padding(5.dp).background(C.ink, RoundedCornerShape(50)).padding(horizontal = 7.dp, vertical = 2.dp),
                                    ) { T("x${rec?.count}", 11, Color.White, FontWeight.Black) }
                                }
                            } else {
                                CardLocked(d, Modifier.fillMaxWidth(), craftable = s.col.shards >= d.rarity.craft)
                            }
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        BottomSheet(open && shown != null, { open = false }) {
            val d = shown
            if (d != null) CardDetail(s, d, onCraft)
        }
    }
}

@Composable
private fun PerkCard(s: GameState, p: Power) {
    val n = Cards.ofPower(p).count { (s.col.cards[it.id]?.count ?: 0) > 0 }
    val t = Perks.tierOf(s.col, p)
    Card(color = p.main().copy(alpha = 0.12f), border = p.main().copy(alpha = 0.45f), edge = p.main().copy(alpha = 0.55f), pad = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(52.dp).background(p.main(), CircleShape), contentAlignment = Alignment.Center) {
                PowerEmblem(p, 32.dp, tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                T("${p.perkName} perk", 16, C.ink, FontWeight.Black)
                T(p.perkText, 13, C.sub)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            for ((i, need) in listOf(3, 6, 9).withIndex()) {
                val got = t > i
                Row(
                    Modifier.weight(1f).background(if (got) p.main() else Color.White, RoundedCornerShape(12.dp)).padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (got) Glyph("check", 16.dp, Color.White, width = 3f) else Icon("lock", 16.dp, alpha = 0.6f)
                    Spacer(Modifier.width(5.dp))
                    T("$need cards", 12, if (got) Color.White else C.sub, FontWeight.ExtraBold)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        T("You own $n of 9. Perks stack as you collect.", 12, C.sub)
    }
}

@Composable
private fun CardDetail(s: GameState, d: CardDef, onCraft: (String) -> Unit) {
    val rec = s.col.cards[d.id]
    val have = (rec?.count ?: 0) > 0
    val tilt = rememberTilt(have)
    if (have) {
        CardFace(d, Modifier.width(210.dp), finish = rec?.bestFinish ?: 0, serial = rec?.bestSerial ?: 0, tilt = tilt)
    } else {
        CardLocked(d, Modifier.width(210.dp), craftable = s.col.shards >= d.rarity.craft)
    }
    Spacer(Modifier.height(14.dp))
    T(if (have) d.name else "???", 24, C.ink, FontWeight.Black, align = TextAlign.Center)
    Spacer(Modifier.height(4.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill(d.rarity.label, d.rarity.tint())
        Pill(d.power.label, d.power.main(), textColor = Color.White)
        val f = rec?.bestFinish ?: 0
        if (have && f > 0) Pill(if (f == 2) "Holo" else "Foil", C.ink)
    }
    Spacer(Modifier.height(10.dp))
    if (have) {
        T("\"${d.flavor}\"", 14, C.sub, align = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("bolt", d.might.toString(), "Might", Modifier.weight(1f))
            StatTile("moon", d.calm.toString(), "Calm", Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        val serial = rec?.bestSerial ?: 0
        T(
            (if (d.rarity.run > 0 && serial > 0) "Best serial #$serial of ${d.rarity.run}  ·  " else "") + "You own ${rec?.count}",
            13, C.faint, FontWeight.Bold,
        )
    } else {
        T("Not found yet. Open packs to find it, or craft it with shards.", 14, C.sub, align = TextAlign.Center)
        Spacer(Modifier.height(14.dp))
        val can = s.col.shards >= d.rarity.craft
        Chunky(
            if (can) "CRAFT FOR ${d.rarity.craft} SHARDS" else "NEED ${d.rarity.craft} SHARDS  (YOU HAVE ${s.col.shards})",
            { onCraft(d.id) }, Modifier.fillMaxWidth(), C.gold, C.goldDk, C.ink, enabled = can, icon = "star",
        )
    }
    Spacer(Modifier.height(6.dp))
}

@Suppress("unused")
private val keepRarity: Rarity = Rarity.COMMON
