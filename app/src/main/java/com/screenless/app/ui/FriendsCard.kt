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

    Column(Modifier.fillMaxWidth()) {
        T("This week", 22, C.ink, FontWeight.ExtraBold)
        T("Real people. Swap codes to compare.", 14, C.sub)
        Spacer(Modifier.height(8.dp))
        for ((i, r) in rows.withIndex()) {
            if (i > 0) Spacer(Modifier.height(8.dp))
            // A friend's line is a key that opens "remove"; your own is only tinted and ringed.
            val toggle: (() -> Unit)? = if (r.you) null else ({ open = if (open == r.name) null else r.name })
            Card(
                color = if (r.you) C.mainTint else C.surface,
                border = if (r.you) C.main else C.line,
                pad = 8.dp,
                onClick = toggle,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    // An old code does not count this week, so it wins no medal.
                    PlaceMark(i + 1, r.fresh, if (r.you) C.mainInk else C.sub)
                    Avatar(r.avatar, 40.dp)
                    Column(Modifier.weight(1f)) {
                        T(if (r.you && r.name != "You") "${r.name} (you)" else r.name, 16, C.ink, FontWeight.ExtraBold, maxLines = 1)
                        T("${r.flame} day flame · ${Raid.restored(r.wins)}/${Raid.BOSSES.size} of the valley", 12, C.sub, maxLines = 1)
                    }
                    T(if (r.fresh) "${r.xp} XP" else "old code", 14, if (r.you) C.mainInk else C.sub, FontWeight.Bold)
                }
                AnimatedVisibility(open == r.name && !r.you) {
                    Quiet("Remove from my board", { open = null; onRemove(r.name) }, color = C.redDk)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        if (myName == null || naming) {
            // Codes are told apart by name, so nobody gets one without it.
            fun save() {
                if (onNick(nick)) {
                    naming = false
                    Feel.play("pop")
                } else Feel.nope()
            }
            T(if (myName == null) "Pick a name to get your code" else "Change your name", 16, C.ink, FontWeight.ExtraBold)
            Spacer(Modifier.height(8.dp))
            Field("What friends call you", nick, { nick = it }, ime = ImeAction.Done, onImeDone = { save() })
            T("Letters A to Z, the first ${Codes.NAME_MAX} are used.", 12, C.faint)
            Spacer(Modifier.height(8.dp))
            Solid("Save name", { save() }, Modifier.fillMaxWidth(), enabled = nick.isNotBlank())
        } else {
            T("Your code", 16, C.ink, FontWeight.ExtraBold)
            Spacer(Modifier.height(8.dp))
            CodeBox(code)
            Spacer(Modifier.height(8.dp))
            T("It holds your name, picture, XP, flame and bosses beaten. Nothing else.", 14, C.sub)
            Spacer(Modifier.height(8.dp))
            Solid(
                "Send my code",
                { share(ctx, "Beat this. ${s.league.weekXp.toInt()} XP off my phone this week and a ${s.adv.flame} day flame.\nMy Screenless code: $code") },
                Modifier.fillMaxWidth(),
            )
            Quiet("Change my name", { nick = myName; naming = true }, Modifier.fillMaxWidth(), color = C.mainInk)
        }
        Spacer(Modifier.height(24.dp))
        Field("Friend's code", text, { text = it; note = null }, ime = ImeAction.Done, onImeDone = { add() })
        Spacer(Modifier.height(8.dp))
        Solid("Add friend", { add() }, Modifier.fillMaxWidth(), tone = Tone.SOFT, enabled = text.isNotBlank(), size = 16, padV = 12.dp)
        note?.let { T(it, 14, if (it.startsWith("That code")) C.redDk else C.greenDk, FontWeight.Bold) }
    }
}

@Composable
fun CodeBox(code: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().background(C.bgSoft, RoundedCornerShape(Corner.card)).padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
        T(code, 18, C.ink, FontWeight.ExtraBold, spacing = 1.4f, align = TextAlign.Center)
    }
}

/** Where the laptop's daily code is typed in. How it works is behind the "?". */
@Composable
fun DeskCard(s: GameState, onRedeem: (String) -> Actions.DeskResult) {
    var text by remember { mutableStateOf("") }
    var note by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var how by remember { mutableStateOf(false) }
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
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                T("Your laptop fights too", 16, C.ink, FontWeight.ExtraBold)
                T(
                    if (s.desk.totalMin > 0) "${fmtMin(s.desk.totalMin.toDouble())} of laptop focus so far" else "Type the code from your computer.",
                    14, C.sub,
                )
            }
            InfoDot({ how = !how })
        }
        AnimatedVisibility(how) {
            T(DeskText.HOW, 14, C.sub, modifier = Modifier.padding(vertical = 8.dp))
        }
        Spacer(Modifier.height(8.dp))
        Field("Laptop code", text, { text = it; note = null }, ime = ImeAction.Done, onImeDone = { go() })
        Spacer(Modifier.height(8.dp))
        Solid("Land the hits", { go() }, Modifier.fillMaxWidth(), tone = Tone.SOFT, enabled = text.isNotBlank())
        note?.let { (t, ok) -> T(t, 14, if (ok) C.greenDk else C.redDk, FontWeight.Bold) }
    }
}
