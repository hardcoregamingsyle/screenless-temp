package com.screenless.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.screenless.app.data.Account

private const val STEP_WELCOME = 0
private const val STEP_HOW = 1
private const val STEP_BASELINE = 2
private const val STEP_PERMS = 3
private const val STEP_ACCOUNT = 4
private const val STEP_DONE = 5

@Composable
fun Onboarding(
    usageOk: Boolean,
    notifOk: Boolean,
    locOk: Boolean,
    onOpenUsage: () -> Unit,
    onAskNotif: () -> Unit,
    onAskLoc: () -> Unit,
    onAccount: (Account) -> Unit,
    onGuest: () -> Unit,
    onFinish: (baselineHours: Int) -> Unit,
    startStep: Int = STEP_WELCOME,
) {
    var step by remember { mutableIntStateOf(startStep) }
    var baseline by remember { mutableIntStateOf(4) }

    Box(Modifier.fillMaxSize().background(C.bg), contentAlignment = Alignment.TopCenter) {
    Column(
        Modifier.widthIn(max = 560.dp).fillMaxSize().statusBarsPadding().navigationBarsPadding(),
    ) {
        if (step == STEP_ACCOUNT) {
            AuthScreen(
                onAccount = { onAccount(it); step = STEP_DONE },
                onGuest = { onGuest(); step = STEP_DONE },
                onBack = { step = STEP_PERMS },
            )
            return@Column
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (step > 0 && step < STEP_DONE) RoundGlyphButton("back", { step -= 1 })
            Bar((step + 1f) / (STEP_DONE + 1f), C.green, Modifier.weight(1f), height = 14.dp)
        }
        AnimatedContent(
            targetState = step,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                (slideInHorizontally(tween(320)) { it / 3 } + fadeIn(tween(260))) togetherWith
                    (slideOutHorizontally(tween(220)) { -it / 3 } + fadeOut(tween(160)))
            },
            label = "step",
        ) { st ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                when (st) {
                    STEP_WELCOME -> {
                        Moss(Mood.HYPE, 230.dp, wave = true)
                        Spacer(Modifier.height(8.dp))
                        T("Screenless", 42, C.green, FontWeight.Black)
                        T("Make yourself Screenless", 18, C.ink, FontWeight.ExtraBold, align = TextAlign.Center)
                        Spacer(Modifier.height(14.dp))
                        T(
                            "The Feed wrecked my valley and took the colour with it. I can win it back, but I only fight while your phone is locked. I'm Moss.",
                            16, C.sub, align = TextAlign.Center,
                        )
                    }
                    STEP_HOW -> {
                        T("How it works", 30, C.ink, FontWeight.Black)
                        Spacer(Modifier.height(14.dp))
                        Rule("trophy", "Every locked minute is a hit", "Eight bosses, one for each trick apps use to keep you looking. Beat one and a piece of the valley comes back.")
                    Rule("lock", "Lock it, get charge", "Phone locked: +1 charge every minute. 45 charge makes a Basic pack, and every +30 upgrades it up to Mythic.")
                        Rule("chest", "Moss goes exploring", "The longer it stays locked, the better the crate he drags home. Wood, silver, gold, crystal.")
                        Rule("star", "On but calm is half speed", "Home screen, lock screen or an allowed app: +0.5 a minute. Staring at Screenless earns nothing.")
                        Rule("shieldWarn", "Scrolling burns it", "A distracting app costs -2 a minute. Stay in one for 15 seconds and your charge and tiers wipe out.")
                        Rule("moon", "Sleep Shield", "From 10 PM until your first pick-up after 4 AM, sleeping earns nothing and using your phone costs charge.")
                        Rule("flame", "Hourly streaks", "Every hour without a slip grows your streak and your XP multiplier.")
                    }
                    STEP_BASELINE -> {
                        Moss(Mood.HAPPY, 130.dp)
                        Spacer(Modifier.height(6.dp))
                        T("Be honest. How long are you on your phone?", 24, C.ink, FontWeight.Black, align = TextAlign.Center)
                        T("No judgement. It just lets me show you how much time you get back.", 14, C.sub, align = TextAlign.Center)
                        Spacer(Modifier.height(16.dp))
                        for ((h, label) in listOf(2 to "1 to 2 hours a day", 4 to "3 to 4 hours a day", 6 to "5 to 6 hours a day", 8 to "7+ hours (ouch)")) {
                            val on = baseline == h
                            Card(
                                Modifier.padding(vertical = 4.dp),
                                color = if (on) C.greenTint else C.surface,
                                border = if (on) C.green else C.line,
                                edge = if (on) C.greenDk else C.lineDk,
                                pad = 16.dp,
                                onClick = { baseline = h },
                            ) {
                                T(label, 17, if (on) C.greenDk else C.ink, FontWeight.ExtraBold)
                            }
                        }
                    }
                    STEP_PERMS -> {
                        T("Let me see your screen time", 26, C.ink, FontWeight.Black, align = TextAlign.Center)
                        Spacer(Modifier.height(6.dp))
                        T("Everything stays on your phone. Nothing is uploaded.", 14, C.sub, align = TextAlign.Center)
                        Spacer(Modifier.height(16.dp))
                        PermCard("phone", "Usage Access", "Required. Lets Android tell me which app is open and when your screen turns on and off.", usageOk, "OPEN SETTINGS", onOpenUsage)
                        PermCard("bell", "Notifications", "Recommended. Tells you when you are about to slip. Never buzzes to call you back.", notifOk, "ALLOW", onAskNotif)
                        PermCard("info", "Rough location", "Optional. Double-checks your timezone so the Sleep Shield can't be dodged.", locOk, "ALLOW", onAskLoc)
                    }
                    else -> {
                        Moss(Mood.HYPE, 210.dp, hat = "flower", wave = true)
                        Spacer(Modifier.height(8.dp))
                        T("First mission", 34, C.green, FontWeight.Black)
                        Spacer(Modifier.height(6.dp))
                        T("Lock your phone for 60 seconds. That is all The Ping can take. You will bring back your first card.", 16, C.ink, align = TextAlign.Center)
                        if (!usageOk) {
                            Spacer(Modifier.height(12.dp))
                            T("Usage Access is still off, so nothing will charge yet. You can fix that from the Home tab.", 13, C.goldDk, FontWeight.Bold, align = TextAlign.Center)
                        }
                    }
                }
            }
        }
        val label = when (step) {
            STEP_WELCOME -> "GET STARTED"
            STEP_DONE -> "SEND MOSS"
            STEP_PERMS -> if (usageOk) "CONTINUE" else "CONTINUE ANYWAY"
            else -> "CONTINUE"
        }
        Chunky(
            label,
            { if (step == STEP_DONE) onFinish(baseline) else step += 1 },
            Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(top = 8.dp),
        )
        Spacer(Modifier.height(10.dp))
    }
    }
}

@Composable
private fun Rule(icon: String, title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(icon, 44.dp)
        Column(Modifier.weight(1f)) {
            T(title, 17, C.ink, FontWeight.Black)
            T(body, 14, C.sub)
        }
    }
}

@Composable
private fun PermCard(glyph: String, title: String, body: String, ok: Boolean, action: String, onClick: () -> Unit) {
    Card(
        Modifier.padding(vertical = 5.dp),
        color = if (ok) C.greenTint else C.surface,
        border = if (ok) C.green else C.line,
        edge = if (ok) C.greenDk else C.lineDk,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).background(if (ok) C.green else C.blueTint, CircleShape), contentAlignment = Alignment.Center) {
                if (ok) Glyph("check", 24.dp, Color.White, width = 3f) else Glyph(glyph, 24.dp, C.blueDk)
            }
            Column(Modifier.weight(1f)) {
                T(title, 17, C.ink, FontWeight.Black)
                T(body, 13, C.sub)
            }
        }
        if (!ok) {
            Spacer(Modifier.height(10.dp))
            Chunky(action, onClick, Modifier.fillMaxWidth(), C.blue, C.blueDk, size = 14, padV = 11.dp)
        }
    }
}

@Suppress("unused")
private val keepShape = RoundedCornerShape(0.dp)
