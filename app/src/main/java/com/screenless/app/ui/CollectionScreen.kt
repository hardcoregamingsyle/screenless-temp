package com.screenless.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.screenless.app.data.CardDef
import com.screenless.app.data.CardRec
import com.screenless.app.data.Cards
import com.screenless.app.data.GameState
import com.screenless.app.data.Power
import com.screenless.app.data.Rarity
import com.screenless.app.engine.Perks

@Composable
fun CollectionScreen(s: GameState, onCraft: (String) -> Unit) {
    var power by remember { mutableStateOf<Power?>(null) }
    var rarity by remember { mutableStateOf<Rarity?>(null) }
    var selected by remember { mutableStateOf<CardDef?>(null) }

    val owned = Cards.all.count { (s.col.cards[it.id]?.count ?: 0) > 0 }
    val shown = Cards.all.filter { (power == null || it.power == power) && (rarity == null || it.rarity == rarity) }

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        T("Evergreen Set", 24, C.text, FontWeight.ExtraBold)
                        T("$owned of ${Cards.all.size} cards", 13, C.dim)
                    }
                    Pill("🔷 ${s.col.shards} shards", C.surface2, C.text)
                }
                Spacer(Modifier.height(8.dp))
                Bar(owned / Cards.all.size.toFloat(), C.green)
                Spacer(Modifier.height(14.dp))
                T("Power sets", 15, C.text, FontWeight.ExtraBold)
                T("Collect 3, 6 or 9 cards of a power to unlock its perk.", 12, C.dim)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (p in Power.values()) {
                        PowerChip(p, s, power == p) { power = if (power == p) null else p }
                    }
                }
                val sel = power
                if (sel != null) {
                    Spacer(Modifier.height(8.dp))
                    val tier = Perks.tierOf(s.col, sel)
                    Panel(border = Color(sel.c1)) {
                        T("${sel.emoji} ${sel.label}: ${sel.perkName}", 15, Color(sel.c1), FontWeight.ExtraBold)
                        T(sel.perkText, 13, C.text)
                        T("Your perk level: $tier / 3", 12, C.dim)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip("All", rarity == null, C.green) { rarity = null }
                    for (r in Rarity.values()) {
                        FilterChip(r.label, rarity == r, Color(r.color)) { rarity = if (rarity == r) null else r }
                    }
                }
            }
        }
        items(shown, key = { it.id }) { def ->
            val rec = s.col.cards[def.id]
            val has = (rec?.count ?: 0) > 0
            Column(
                Modifier.clickable { selected = def },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box {
                    if (has && rec != null) {
                        CardFace(def, rec.bestFinish, rec.bestSerial, Modifier.fillMaxWidth(), compact = true)
                        if (rec.count > 1) {
                            Box(Modifier.align(Alignment.BottomEnd).padding(4.dp)) { Pill("×${rec.count}", C.bg, C.text) }
                        }
                    } else {
                        CardLocked(def, Modifier.fillMaxWidth(), craftable = s.col.shards >= def.rarity.craft)
                    }
                }
                Spacer(Modifier.height(4.dp))
                T(if (has) def.name else "???", 11, if (has) C.text else C.dim, FontWeight.Bold, align = TextAlign.Center, maxLines = 1)
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(24.dp)) }
    }

    val sel = selected
    if (sel != null) {
        CardDetail(sel, s.col.cards[sel.id], s.col.shards, onCraft = { onCraft(sel.id) }, onClose = { selected = null })
    }
}

@Composable
private fun PowerChip(p: Power, s: GameState, active: Boolean, onClick: () -> Unit) {
    val n = Cards.ofPower(p).count { (s.col.cards[it.id]?.count ?: 0) > 0 }
    val tier = Perks.tierOf(s.col, p)
    val col = Color(p.c1)
    Column(
        Modifier
            .width(72.dp)
            .background(if (active) col.copy(alpha = 0.22f) else C.surface, RoundedCornerShape(14.dp))
            .border(BorderStroke(2.dp, if (active) col else C.outline), RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        T(p.emoji, 22)
        T(p.label, 11, C.text, FontWeight.Bold)
        T("$n/9", 12, C.dim, FontWeight.ExtraBold)
        T("★".repeat(tier) + "☆".repeat(3 - tier), 10, C.gold)
    }
}

@Composable
private fun FilterChip(label: String, active: Boolean, color: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .background(if (active) color else C.surface, RoundedCornerShape(50))
            .border(BorderStroke(2.dp, if (active) color else C.outline), RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        T(label, 13, if (active) C.onGreen else C.text, FontWeight.ExtraBold)
    }
}

@Composable
private fun CardDetail(def: CardDef, rec: CardRec?, shards: Int, onCraft: () -> Unit, onClose: () -> Unit) {
    val has = (rec?.count ?: 0) > 0
    val sensor by rememberTilt(has)
    var drag by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current.density
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .padding(16.dp)
                .background(C.bg, RoundedCornerShape(24.dp))
                .border(BorderStroke(2.dp, Color(def.rarity.color)), RoundedCornerShape(24.dp))
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (has && rec != null) {
                val tl = Offset(sensor.x * 0.4f + drag.x, sensor.y * 0.4f + drag.y)
                Box(
                    Modifier
                        .width(250.dp)
                        .pointerInput(Unit) {
                            detectDragGestures(onDragEnd = { drag = Offset.Zero }) { _, d ->
                                drag = Offset((drag.x + d.x / 260f).coerceIn(-1f, 1f), (drag.y + d.y / 260f).coerceIn(-1f, 1f))
                            }
                        }
                        .graphicsLayer {
                            rotationY = drag.x * 18f
                            rotationX = -drag.y * 18f
                            cameraDistance = 14f * density
                        },
                ) {
                    CardFace(def, rec.bestFinish, rec.bestSerial, Modifier.fillMaxWidth(), tilt = tl)
                }
                Spacer(Modifier.height(4.dp))
                T("Drag the card or tilt your phone", 11, C.dim)
            } else {
                CardLocked(def, Modifier.width(220.dp), craftable = shards >= def.rarity.craft)
            }
            Spacer(Modifier.height(12.dp))
            T(if (has) def.name else "Unknown card", 20, C.text, FontWeight.ExtraBold, align = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(def.rarity.label, Color(def.rarity.color))
                Pill("${def.power.emoji} ${def.power.label}", Color(def.power.c1))
            }
            Spacer(Modifier.height(8.dp))
            if (has && rec != null) {
                T(def.flavor, 13, C.dim, align = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                val extra = buildString {
                    append("Owned ×${rec.count}")
                    if (def.rarity.run > 0 && rec.bestSerial > 0) append("  ·  Best print #${rec.bestSerial}/${def.rarity.run}")
                    val f = finishName(rec.bestFinish)
                    if (f.isNotEmpty()) append("  ·  $f")
                }
                T(extra, 12, C.text, align = TextAlign.Center)
            } else {
                T(
                    "Craft it with ${def.rarity.craft} shards. You get shards from duplicate cards. You have $shards.",
                    13, C.dim, align = TextAlign.Center,
                )
                Spacer(Modifier.height(10.dp))
                Chunky("CRAFT  ·  ${def.rarity.craft} shards", onCraft, Modifier.fillMaxWidth(), enabled = shards >= def.rarity.craft)
            }
            Spacer(Modifier.height(6.dp))
            T("Close", 14, C.dim, FontWeight.Bold, Modifier.clickable { onClose() }.padding(10.dp))
        }
    }
}
