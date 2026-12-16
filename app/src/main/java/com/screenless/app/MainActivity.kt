package com.screenless.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.screenless.app.data.Store
import com.screenless.app.engine.Actions
import com.screenless.app.engine.PackResult
import com.screenless.app.engine.QuestDef
import com.screenless.app.engine.Rules
import com.screenless.app.track.Locator
import com.screenless.app.track.ServiceStarter
import com.screenless.app.track.Sync
import com.screenless.app.track.UsageReader
import com.screenless.app.track.Workers
import com.screenless.app.ui.C
import com.screenless.app.ui.CollectionScreen
import com.screenless.app.ui.GatekeeperScreen
import com.screenless.app.ui.Haptics
import com.screenless.app.ui.HomeScreen
import com.screenless.app.ui.LeagueScreen
import com.screenless.app.ui.Onboarding
import com.screenless.app.ui.PackOpening
import com.screenless.app.ui.ScreenlessTheme
import com.screenless.app.ui.T
import com.screenless.app.ui.ToastBanner
import com.screenless.app.ui.YouActions
import com.screenless.app.ui.YouScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        Store.init(this)
        setContent { ScreenlessTheme { Root() } }
    }

    override fun onResume() {
        super.onResume()
        val app = applicationContext
        if (Store.state.value.meta.onboarded) {
            ServiceStarter.start(app)
            Workers.ensure(app)
        }
        Thread {
            try {
                Locator.refresh(app)
                Sync.run(app, "resume")
            } catch (_: Exception) {
            }
        }.start()
    }

    override fun onPause() {
        super.onPause()
        Store.flush()
    }
}

private fun notificationsGranted(ctx: Context): Boolean =
    Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun openUsageSettings(ctx: Context) {
    val withPkg = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:" + ctx.packageName))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        ctx.startActivity(withPkg)
    } catch (_: Exception) {
        try {
            ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
        }
    }
}

private fun openBatterySettings(ctx: Context) {
    try {
        ctx.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    } catch (_: Exception) {
    }
}

@Composable
private fun Root() {
    val ctx = LocalContext.current
    val s by Store.state.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var pack by remember { mutableStateOf<PackResult?>(null) }
    var usageOk by remember { mutableStateOf(UsageReader.hasPermission(ctx)) }
    var notifOk by remember { mutableStateOf(notificationsGranted(ctx)) }
    var locOk by remember { mutableStateOf(Locator.hasPermission(ctx)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        usageOk = UsageReader.hasPermission(ctx)
        notifOk = notificationsGranted(ctx)
        locOk = Locator.hasPermission(ctx)
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifOk = it }
    val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        locOk = ok
        if (ok) Thread { Locator.refresh(ctx) }.start()
    }
    val askNotif = {
        if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else openBatterySettings(ctx)
    }
    val askLoc = { locLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }

    if (!s.meta.onboarded) {
        Onboarding(
            usageOk = usageOk,
            notifOk = notifOk,
            locOk = locOk,
            onOpenUsage = { openUsageSettings(ctx) },
            onAskNotif = askNotif,
            onAskLoc = askLoc,
            onFinish = { baseline ->
                Store.update { Actions.completeOnboarding(it, baseline) }
                ServiceStarter.start(ctx)
                Workers.ensure(ctx)
                Thread { Sync.run(ctx, "onboarded") }.start()
            },
        )
        return
    }

    val onRip = {
        var res: PackResult? = null
        Store.tryUpdate { cur ->
            val r = Actions.claimPack(cur)
            if (r != null) res = r.second
            r?.first
        }
        val r = res
        if (r != null) pack = r
    }

    val youActions = YouActions(
        buyFreeze = { if (Store.tryUpdate { Actions.buyFreeze(it) }) Haptics.success(ctx) else Haptics.error(ctx) },
        buyGuard = { if (Store.tryUpdate { Actions.buyGuard(it) }) Haptics.success(ctx) else Haptics.error(ctx) },
        hat = { id -> if (Store.tryUpdate { Actions.buyOrEquipHat(it, id) }) Haptics.click(ctx) else Haptics.error(ctx) },
        setNotify = { on -> Store.update { Actions.setNotify(it, on) } },
        openUsage = { openUsageSettings(ctx) },
        askNotifications = askNotif,
        askLocation = askLoc,
        openBattery = { openBatterySettings(ctx) },
        lab = { key ->
            Store.update {
                when (key) {
                    "c45" -> Actions.labAddCharge(it, 45.0)
                    "c135" -> Actions.labAddCharge(it, 135.0)
                    "cm60" -> Actions.labAddCharge(it, -60.0)
                    "g100" -> Actions.labAddGems(it, 100)
                    "s500" -> Actions.labAddShards(it, 500)
                    else -> it
                }
            }
        },
    )

    Box(Modifier.fillMaxSize().background(C.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> HomeScreen(
                        s = s,
                        hasUsage = usageOk,
                        onRip = onRip,
                        onOpenUsage = { openUsageSettings(ctx) },
                        onClaimQuest = { q: QuestDef ->
                            Store.update { Actions.claimQuest(it, q) }
                            Haptics.success(ctx)
                        },
                        onClaimChest = {
                            Store.update { Actions.claimChest(it) }
                            Haptics.success(ctx)
                        },
                    )
                    1 -> CollectionScreen(s) { id ->
                        if (Store.tryUpdate { Actions.craft(it, id) }) Haptics.reveal(ctx, com.screenless.app.data.Rarity.EPIC) else Haptics.error(ctx)
                    }
                    2 -> GatekeeperScreen(
                        s = s,
                        onAllow = { pkg, score -> Store.update { Actions.allow(it, pkg, score) } },
                        onDeny = { pkg, score -> Store.update { Actions.deny(it, pkg, score) } },
                        onRemove = { pkg -> Store.update { Actions.removeAllow(it, pkg) } },
                    )
                    3 -> LeagueScreen(s)
                    else -> YouScreen(s, usageOk, locOk, notifOk, youActions)
                }
                Box(Modifier.align(Alignment.TopCenter).padding(top = 8.dp)) {
                    ToastBanner(
                        message = s.toasts.firstOrNull(),
                        onDone = { Store.update(false) { it.copy(toasts = it.toasts.drop(1)) } },
                    )
                }
            }
            BottomNav(tab, ready = Rules.tierOf(s.forge.charge) >= 0) { tab = it }
        }
        val p = pack
        if (p != null) PackOpening(p) { pack = null }
    }
}

@Composable
private fun BottomNav(selected: Int, ready: Boolean, onSelect: (Int) -> Unit) {
    val items = listOf("🔥" to "Forge", "🃏" to "Cards", "🛡️" to "Gate", "🏆" to "League", "🙂" to "You")
    Row(
        Modifier
            .fillMaxWidth()
            .background(C.surface)
            .padding(top = 6.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceAround,
    ) {
        for ((i, it) in items.withIndex()) {
            val on = i == selected
            Column(
                Modifier
                    .weight(1f)
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onSelect(i) }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box {
                    T(it.first, if (on) 26 else 22, if (on) C.text else C.dim)
                    if (i == 0 && ready) {
                        Box(Modifier.align(Alignment.TopEnd).size(10.dp).background(C.red, CircleShape))
                    }
                }
                T(it.second, 11, if (on) C.green else C.dim, if (on) FontWeight.ExtraBold else FontWeight.Medium)
            }
        }
    }
}
