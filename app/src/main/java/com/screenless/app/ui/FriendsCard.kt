package com.screenless.app.ui

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.screenless.app.data.GameState
import com.screenless.app.engine.Actions
import com.screenless.app.engine.Codes
import com.screenless.app.engine.DeskText
import com.screenless.app.engine.Raid

private class BoardRow(val name: String, val avatar: Int, val xp: Int, val flame: Int, val wins: Int, val you: Boolean, val fresh: Boolean)

private fun share(ctx: Context, text: String) {
    try {
        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
    } catch (_: Exception) {
    }
}

/** A board of real people. Results travel as short codes the players send each other, so there is no server. */
@Composable
fun FriendsCard(s: GameState, onAdd: (String) -> Boolean, onRemove: (String) -> Unit, onNick: (String) -> Boolean) {
    val ctx = LocalContext.current
    val code = Actions.myCode(s)
    val myName = Actions.friendName(s)
    var naming by remember { mutableStateOf(false) }
    var nick by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<String?>(null) }
    val thisWeek = (s.league.weekId and 15L).toInt()
    val me = BoardRow(
        myName?.let { n -> Codes.shortName(n).lowercase().replaceFirstChar { it.uppercase() } } ?: "You",
        s.meta.avatar, s.league.weekXp.toInt() / 10 * 10, s.adv.flame, s.raid.wins, you = true, fresh = true)
    // An old code still shows what the friend did, but it does not count for this week.
    val rows = (s.friends.map { BoardRow(it.name, it.avatar, it.xp, it.flame, it.wins, false, it.week == thisWeek) } + me)
        .sortedWith(compareByDescending<BoardRow> { it.fresh }.thenByDescending { it.xp })

    fun add() {
        val who = Codes.readFriend(text)?.name
        val known = s.friends.any { it.name == who }
        if (onAdd(text)) {
            Feel.play("code")
            Feel.buzz(Buzz.WIN)
            note = if (known) "$who is up to date. Two friends called $who? One of them needs another name." else "Added $who to your board."
            text = ""
        } else {
            Feel.nope()
            note = "That code has a typo in it. Check it once more."
        }
    }

    Card(pad = 14.dp) {
        T("Friends this week", 20, C.ink, FontWeight.Black)
        T("Real people. Send your code, type in theirs, and swap again whenever you want to compare.", 13, C.sub)
        Spacer(Modifier.height(10.dp))
        for ((i, r) in rows.withIndex()) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    .background(if (r.you) C.greenTint else C.bgSoft, RoundedCornerShape(16.dp))
                    .then(if (r.you) Modifier else Modifier.bouncy({ open = if (open == r.name) null else r.name }, pressedScale = 0.98f))
                    .padding(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    T("${i + 1}", 16, if (i == 0) C.goldDk else C.sub, FontWeight.Black, Modifier.width(20.dp), TextAlign.Center)
                    Avatar(r.avatar, 38.dp)
                    Column(Modifier.weight(1f)) {
                        T(if (r.you && r.name != "You") "${r.name} (you)" else r.name, 15, C.ink, FontWeight.ExtraBold, maxLines = 1)
                        T("${r.flame} day flame · ${Raid.restored(r.wins)}/${Raid.BOSSES.size} of the valley", 12, C.sub, maxLines = 1)
                    }
                    T(if (r.fresh) "${r.xp} XP" else "old code", 13, C.sub, FontWeight.ExtraBold)
                }
                AnimatedVisibility(open == r.name && !r.you) {
                    T("Remove from my board", 13, C.redDk, FontWeight.ExtraBold, Modifier.bouncy({ open = null; onRemove(r.name) }).padding(top = 8.dp, start = 30.dp, bottom = 4.dp))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (myName == null || naming) {
            // Codes are told apart by name, so nobody gets one without it.
            fun save() {
                if (onNick(nick)) {
                    naming = false
                    Feel.play("pop")
                } else Feel.nope()
            }
            T(if (myName == null) "Pick a name to get your code" else "Change your name", 14, C.ink, FontWeight.Black)
            Spacer(Modifier.height(6.dp))
            Field("What friends call you", nick, { nick = it }, ime = ImeAction.Done, onImeDone = { save() })
            T("Letters A to Z, the first ${Codes.NAME_MAX} are used.", 12, C.faint)
            Spacer(Modifier.height(8.dp))
            Chunky("SAVE NAME", { save() }, Modifier.fillMaxWidth(), C.blue, C.blueDk, enabled = nick.isNotBlank(), size = 14, padV = 11.dp)
        } else {
            T("Your code", 14, C.ink, FontWeight.Black)
            Spacer(Modifier.height(6.dp))
            CodeBox(code)
            Spacer(Modifier.height(8.dp))
            Chunky(
                "SEND MY CODE",
                { share(ctx, "Beat this. ${s.league.weekXp.toInt()} XP off my phone this week and a ${s.adv.flame} day flame.\nMy Screenless code: $code") },
                Modifier.fillMaxWidth(), C.blue, C.blueDk, size = 14, padV = 11.dp,
            )
            T("The code holds your name, picture, XP, flame and bosses beaten. Nothing else.", 12, C.faint)
            T("Change my name", 13, C.blueDk, FontWeight.ExtraBold, Modifier.bouncy({ nick = myName; naming = true }).padding(vertical = 6.dp))
        }
        Spacer(Modifier.height(12.dp))
        Field("Friend's code", text, { text = it; note = null }, ime = ImeAction.Done, onImeDone = { add() })
        Spacer(Modifier.height(8.dp))
        Chunky("ADD FRIEND", { add() }, Modifier.fillMaxWidth(), enabled = text.isNotBlank(), size = 14, padV = 11.dp)
        note?.let { T(it, 13, if (it.startsWith("That code")) C.redDk else C.greenDk, FontWeight.Bold) }
    }
}

@Composable
fun CodeBox(code: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().background(C.bgSoft, RoundedCornerShape(14.dp)).padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        T(code, 18, C.ink, FontWeight.Black, spacing = 1.4f, align = TextAlign.Center)
    }
}

/** Where the laptop's daily code is typed in. */
@Composable
fun DeskCard(s: GameState, onRedeem: (String) -> Actions.DeskResult) {
    var text by remember { mutableStateOf("") }
    var note by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    fun go() {
        val r = onRedeem(text)
        note = r.text to (r.state != null)
        if (r.state != null) {
            text = ""
            Feel.play("code")
            Feel.buzz(Buzz.WIN)
        } else {
            Feel.nope()
        }
    }
    Card {
        T("Your laptop fights too", 18, C.ink, FontWeight.Black)
        T(DeskText.HOW, 13, C.sub)
        if (s.desk.totalMin > 0) {
            Spacer(Modifier.height(6.dp))
            T("${fmtMin(s.desk.totalMin.toDouble())} of laptop focus so far", 13, C.greenDk, FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(12.dp))
        Field("Laptop code", text, { text = it; note = null }, ime = ImeAction.Done, onImeDone = { go() })
        Spacer(Modifier.height(8.dp))
        Chunky("LAND THE HITS", { go() }, Modifier.fillMaxWidth(), C.purple, C.purpleDk, enabled = text.isNotBlank(), size = 14, padV = 11.dp)
        note?.let { (t, ok) -> T(t, 13, if (ok) C.greenDk else C.redDk, FontWeight.Bold) }
    }
}
