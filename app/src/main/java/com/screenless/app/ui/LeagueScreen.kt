package com.screenless.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.screenless.app.data.GameState
import com.screenless.app.engine.League
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
fun LeagueScreen(s: GameState) {
    val zone = ZoneId.systemDefault()
    val now = System.currentTimeMillis()
    val today = LocalDate.now(zone)
    val weekStart = today.minusDays((today.dayOfWeek.value - 1).toLong())
    val startMs = weekStart.atStartOfDay(zone).toInstant().toEpochMilli()
    val progressDays = ((now - startMs) / 86_400_000.0).coerceIn(0.0, 7.0)
    val daysLeft = (7.0 - progressDays)
    val tier = League.TIERS[s.league.tier.coerceIn(0, League.TIERS.size - 1)]
    val rows = League.standings(s.league.tier, s.league.weekId, s.league.weekXp, progressDays)
    val rank = rows.indexOfFirst { it.you } + 1

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T(tier.emoji, 44)
            Spacer(Modifier.size(12.dp))
            Column {
                T("${tier.name} League", 24, C.text, FontWeight.ExtraBold)
                T(
                    if (daysLeft >= 1) "${daysLeft.toInt()} days left" else "${(daysLeft * 24).roundToInt()} hours left",
                    13, C.dim,
                )
            }
        }
        Panel {
            T("You're #$rank of ${League.SIZE}", 18, if (rank <= League.PROMOTE) C.green else if (rank > League.SIZE - League.DEMOTE) C.red else C.text, FontWeight.ExtraBold)
            T(
                when {
                    rank <= League.PROMOTE && s.league.tier < League.TIERS.size - 1 -> "You're in the promotion zone. Hold it!"
                    rank > League.SIZE - League.DEMOTE && s.league.tier > 0 -> "Danger: bottom ${League.DEMOTE} drop a league."
                    else -> "Top ${League.PROMOTE} move up. Bottom ${League.DEMOTE} move down."
                },
                13, C.dim,
            )
            if (s.league.lastResult.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                T("Last week: ${s.league.lastResult}", 12, C.dim)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((i, r) in rows.withIndex()) {
                val promo = i < League.PROMOTE
                val demo = i >= League.SIZE - League.DEMOTE
                val edge = when {
                    r.you -> C.gold
                    promo -> C.green.copy(alpha = 0.6f)
                    demo -> C.red.copy(alpha = 0.5f)
                    else -> C.outline
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(if (r.you) Color(0xFF2B2A12) else C.surface, RoundedCornerShape(16.dp))
                        .border(BorderStroke(2.dp, edge), RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    T("${i + 1}", 16, if (promo) C.green else if (demo) C.red else C.dim, FontWeight.ExtraBold, Modifier.size(28.dp))
                    T(r.emoji, 26)
                    Spacer(Modifier.size(10.dp))
                    T(r.name, 15, if (r.you) C.gold else C.text, FontWeight.Bold, Modifier.weight(1f), maxLines = 1)
                    T("${r.xp.roundToInt()} XP", 14, C.text, FontWeight.ExtraBold)
                }
            }
        }
        Panel {
            T("How XP works", 15, C.text, FontWeight.ExtraBold)
            Spacer(Modifier.height(4.dp))
            T(
                "You earn XP for every charge minute you bank. The longer your clean streak, the bigger the multiplier (up to ×2). A slip doesn't cost XP, but it resets your streak multiplier.",
                13, C.dim,
            )
            Spacer(Modifier.height(6.dp))
            T(
                "Rivals are NPC characters for now. Real online leagues need a server, which isn't built yet.",
                12, C.dim,
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}
