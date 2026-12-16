package com.screenless.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun Onboarding(
    usageOk: Boolean,
    notifOk: Boolean,
    locOk: Boolean,
    onOpenUsage: () -> Unit,
    onAskNotif: () -> Unit,
    onAskLoc: () -> Unit,
    onFinish: (baselineHours: Int) -> Unit,
) {
    var step by remember { mutableIntStateOf(0) }
    var baseline by remember { mutableIntStateOf(4) }
    val last = 4

    Column(
        Modifier
            .fillMaxSize()
            .background(C.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            for (i in 0..last) {
                Box(
                    Modifier
                        .padding(3.dp)
                        .size(if (i == step) 22.dp else 8.dp, 8.dp)
                        .background(if (i <= step) C.green else C.outline, CircleShape),
                )
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            when (step) {
                0 -> {
                    Tuft(Mood.HYPE, 190.dp)
                    Spacer(Modifier.height(10.dp))
                    T("Screenless", 40, C.green, FontWeight.ExtraBold)
                    T("Make yourself Screenless", 18, C.text, FontWeight.Bold, align = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    T(
                        "Put your phone down and charge card packs. Open a scroll app and watch them burn. I'm Tuft, and I'll be watching. 👀",
                        15, C.dim, align = TextAlign.Center,
                    )
                }
                1 -> {
                    T("How it works", 28, C.text, FontWeight.ExtraBold)
                    Spacer(Modifier.height(14.dp))
                    Rule("🔒", "Lock it, get charge", "Phone locked: +1 charge every minute. 45 charge makes a Basic pack, and every +30 upgrades it up to Mythic.")
                    Rule("📱", "On but calm is half speed", "Home screen, lock screen or a whitelisted app: +0.5 a minute.")
                    Rule("💥", "Scrolling burns it", "A non-whitelisted app costs −2 a minute. Stay in one for 15 seconds and your charge and tiers wipe out.")
                    Rule("🌙", "Sleep Shield", "From 10 PM until your first pick-up after 4 AM, sleeping earns nothing and using your phone costs charge.")
                    Rule("🔥", "Hourly streaks", "Every hour without a slip grows your streak and your XP multiplier.")
                }
                2 -> {
                    Tuft(Mood.HAPPY, 120.dp)
                    Spacer(Modifier.height(8.dp))
                    T("Be honest. How long are you on your phone?", 22, C.text, FontWeight.ExtraBold, align = TextAlign.Center)
                    T("No judgement. This is just so I can show you how much you get back.", 13, C.dim, align = TextAlign.Center)
                    Spacer(Modifier.height(14.dp))
                    for ((h, label) in listOf(2 to "1 to 2 hours a day", 4 to "3 to 4 hours a day", 6 to "5 to 6 hours a day", 8 to "7+ hours (ouch)")) {
                        val on = baseline == h
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .background(if (on) C.green.copy(alpha = 0.18f) else C.surface, RoundedCornerShape(16.dp))
                                .border(BorderStroke(2.dp, if (on) C.green else C.outline), RoundedCornerShape(16.dp))
                                .clickable { baseline = h }
                                .padding(16.dp),
                        ) {
                            T(label, 16, if (on) C.green else C.text, FontWeight.ExtraBold)
                        }
                    }
                }
                3 -> {
                    T("Let me see your screen time", 26, C.text, FontWeight.ExtraBold, align = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    T("Everything stays on your phone. Nothing is uploaded.", 13, C.dim, align = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    PermCard("📊", "Usage Access", "Required. Lets Android tell me which app is open and when your screen turns on and off.", usageOk, "OPEN SETTINGS", onOpenUsage)
                    PermCard("🔔", "Notifications", "Recommended. Pack ready, slips and streak pings.", notifOk, "ALLOW", onAskNotif)
                    PermCard("📍", "Rough location", "Optional. Double-checks your timezone so the Sleep Shield can't be dodged.", locOk, "ALLOW", onAskLoc)
                }
                else -> {
                    Tuft(Mood.HYPE, 170.dp)
                    Spacer(Modifier.height(8.dp))
                    T("You're set!", 30, C.green, FontWeight.ExtraBold)
                    Spacer(Modifier.height(6.dp))
                    T("Your first pack is 45 minutes of locked phone away. Put it down and go touch some grass. 🌱", 16, C.text, align = TextAlign.Center)
                    if (!usageOk) {
                        Spacer(Modifier.height(10.dp))
                        T("Usage Access is still off, so nothing will charge yet. You can fix that from the Forge tab.", 13, C.gold, align = TextAlign.Center)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        val label = when (step) {
            0 -> "GET STARTED"
            last -> "START CHARGING"
            3 -> if (usageOk) "CONTINUE" else "CONTINUE ANYWAY"
            else -> "CONTINUE"
        }
        Chunky(
            label,
            {
                if (step == last) {
                    onFinish(baseline)
                } else {
                    step += 1
                }
            },
            Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun Rule(emoji: String, title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.Top) {
        T(emoji, 28)
        Spacer(Modifier.size(12.dp))
        Column {
            T(title, 16, C.text, FontWeight.ExtraBold)
            T(body, 13, C.dim)
        }
    }
}

@Composable
private fun PermCard(emoji: String, title: String, body: String, ok: Boolean, action: String, onClick: () -> Unit) {
    Panel(Modifier.padding(vertical = 5.dp), border = if (ok) C.green else C.outline) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T(emoji, 28)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                T(title, 16, C.text, FontWeight.ExtraBold)
                T(body, 12, C.dim)
            }
        }
        Spacer(Modifier.height(8.dp))
        if (ok) T("✓ Done", 15, C.green, FontWeight.ExtraBold) else Chunky(action, onClick, Modifier.fillMaxWidth(), size = 14)
    }
}
