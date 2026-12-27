package com.screenless.app.ui

import androidx.compose.foundation.horizontalScroll
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.screenless.app.data.GameState
import com.screenless.app.engine.AppFacts
import com.screenless.app.engine.Check
import com.screenless.app.engine.Gatekeeper
import com.screenless.app.engine.Kind
import com.screenless.app.engine.Side
import com.screenless.app.track.AppClassifier
import com.screenless.app.track.AutoScan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val iconCache = LruCache<String, ImageBitmap>(160)

/** The app's real icon, loaded off the main thread. */
@Composable
fun AppIcon(pkg: String, label: String, size: Dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(iconCache.get(pkg), pkg) {
        if (value == null) {
            val b = withContext(Dispatchers.IO) {
                try {
                    ctx.packageManager.getApplicationIcon(pkg).toBitmap(112, 112).asImageBitmap()
                } catch (_: Exception) {
                    null
                }
            }
            if (b != null) iconCache.put(pkg, b)
            value = b
        }
    }
    val shape = RoundedCornerShape(size * 0.24f)
    val b = bmp
    if (b != null) {
        Image(b, null, modifier.size(size).clip(shape))
    } else {
        Box(modifier.size(size).clip(shape).background(C.bgSoft), contentAlignment = Alignment.Center) {
            T(label.take(1).uppercase(), (size.value * 0.42f).toInt(), C.faint, FontWeight.Black)
        }
    }
}

private data class AppRow(
    val pkg: String,
    val label: String,
    val kind: Kind,
    val side: Side,
    val why: String,
    /** Set when the player pinned it, which beats the checker. */
    val pinned: Side?,
) {
    /** What it actually counts as. */
    val effective: Side get() = pinned ?: side
}

private fun toRow(a: AppClassifier.Launchable, s: GameState): AppRow {
    val rec = s.meta.scans[a.pkg]
    val kind: Kind
    val side: Side
    val why: String
    if (rec != null && rec.kind.isNotEmpty()) {
        kind = runCatching { Kind.valueOf(rec.kind) }.getOrDefault(Kind.PLAIN)
        side = runCatching { Side.valueOf(rec.side) }.getOrDefault(Side.BLOCK)
        why = rec.why
    } else {
        val v = Gatekeeper.evaluate(AppFacts(a.pkg, a.label, -1, false, null, emptyList(), emptyList(), emptyList(), 0.0))
        kind = v.kind; side = v.side; why = v.why
    }
    val pin = when {
        a.pkg in s.meta.block -> Side.BLOCK
        a.pkg in s.meta.allow -> Side.ALLOW
        else -> null
    }
    return AppRow(a.pkg, a.label, kind, side, why, pin)
}

@Composable
fun AppsScreen(
    s: GameState,
    onAllow: (String) -> Unit,
    onBlock: (String) -> Unit,
    onClear: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val progress by AutoScan.progress.collectAsState()
    val apps by produceState(emptyList<AppClassifier.Launchable>(), s.meta.scanAt) {
        value = withContext(Dispatchers.IO) { AppClassifier.launchable(ctx) }
    }
    val rows = remember(apps, s.meta.scans, s.meta.allow, s.meta.block) { apps.map { toRow(it, s) } }
    var filter by remember { mutableStateOf(0) }
    var shown by remember { mutableStateOf<AppRow?>(null) }
    var open by remember { mutableStateOf(false) }
    var rules by remember { mutableStateOf(false) }
    BackHandler(enabled = open || rules) { open = false; rules = false }

    val allowed = rows.filter { it.effective == Side.ALLOW }
    val blocked = rows.filter { it.effective == Side.BLOCK }
    // Blocked first: they are the ones that cost something.
    val list = when (filter) {
        1 -> allowed
        2 -> blocked
        else -> blocked + allowed
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            val p = progress
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                T("Apps", 28, C.ink, FontWeight.ExtraBold, Modifier.weight(1f))
                if (p == null) Quiet("Check again", { AutoScan.run(ctx, true) }, color = C.mainInk)
                InfoDot({ rules = true })
            }
            if (p == null) {
                T("Tap an app to allow or block it.", 14, C.sub)
            } else {
                T("Checking your apps… ${p.first} of ${p.second}", 14, C.ink, FontWeight.ExtraBold)
                Spacer(Modifier.height(8.dp))
                Bar(if (p.second == 0) 0f else p.first.toFloat() / p.second, C.green)
            }
            Spacer(Modifier.height(16.dp))
            // Scrolls sideways when large letters or big counts make the three too wide.
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((i, n) in listOf("All ${rows.size}", "Allowed ${allowed.size}", "Blocked ${blocked.size}").withIndex()) {
                    Choice(n, filter == i, { filter = i })
                }
            }
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (r in list) AppRowView(r) { shown = r; open = true }
            }
            if (list.isEmpty() && rows.isNotEmpty()) {
                T(if (filter == 2) "Nothing is blocked." else "Nothing is allowed.", 16, C.sub, modifier = Modifier.padding(vertical = 24.dp))
            }
            Spacer(Modifier.height(24.dp))
        }

        BottomSheet(open && shown != null, { open = false }) {
            val r = shown
            if (r != null) TallSheet {
                AppDetail(r, onAllow = { onAllow(r.pkg); open = false }, onBlock = { onBlock(r.pkg); open = false }, onClear = { onClear(r.pkg); open = false })
            }
        }
        BottomSheet(rules, { rules = false }) {
            TallSheet {
                SheetTitle("How checking works")
                Fact("Every app on your phone is checked automatically. New installs are checked within seconds.")
                Fact("The checker runs on your phone and uploads nothing.")
                Fact("Blocked apps drain your charge. Tap any app to change it.")
                Fact("Always allowed: " + AppClassifier.CORE.joinToString(", ") { it.label } + ". Your phone's own system screens never count against you.")
            }
        }
    }
}

/** One app, as a white row that can be tapped. Only the blocked ones are marked. */
@Composable
private fun AppRowView(r: AppRow, onClick: () -> Unit) {
    Card(pad = 12.dp, onClick = onClick) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppIcon(r.pkg, r.label, 40.dp)
            Column(Modifier.weight(1f)) {
                T(r.label, 16, C.ink, FontWeight.ExtraBold, maxLines = 1)
                T(r.kind.label + if (r.pinned != null) "  ·  set by you" else "", 14, C.sub, maxLines = 1)
            }
            if (r.effective == Side.BLOCK) Pill("Blocked", C.redTint, C.redDk)
        }
    }
}

@Composable
private fun AppDetail(r: AppRow, onAllow: () -> Unit, onBlock: () -> Unit, onClear: () -> Unit) {
    val ctx = LocalContext.current
    // Read the app's own files again, deeper if it was a close call, so the reasons are fresh.
    val checks by produceState<List<Check>>(emptyList(), r.pkg) {
        value = withContext(Dispatchers.IO) {
            Gatekeeper.check(ctx, r.pkg, r.label).checks
        }
    }
    val blocked = r.effective == Side.BLOCK
    AppIcon(r.pkg, r.label, 64.dp)
    Spacer(Modifier.height(8.dp))
    T(r.label, 22, C.ink, FontWeight.ExtraBold, align = TextAlign.Center)
    T(r.kind.label, 14, C.sub, FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    if (blocked) Pill("Blocked", C.redTint, C.redDk) else Pill("Allowed", C.greenTint, C.greenDk)
    Spacer(Modifier.height(8.dp))
    T(r.kind.blurb, 16, C.sub, align = TextAlign.Center)
    // For an app known by name the only reason is that it is known, which the lines above already say.
    // Nothing is shown until the reasons are read, so the block does not flash up and vanish.
    if (checks.isNotEmpty() && !(checks.size == 1 && checks[0].title.startsWith("Recognised"))) {
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth().background(C.bgSoft, RoundedCornerShape(Corner.card)).padding(14.dp)) {
            T("Why", 16, C.ink, FontWeight.ExtraBold, Modifier.fillMaxWidth())
            Spacer(Modifier.height(4.dp))
            for (c in checks.take(5)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    Box(
                        Modifier.padding(top = 4.dp).size(8.dp).background(if (c.delta > 0) C.green else if (c.delta < 0) C.red else C.faint, CircleShape),
                    )
                    Column {
                        T(c.title, 14, C.ink, FontWeight.Bold)
                        T(c.detail, 12, C.sub)
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    // One button: the opposite of what the app counts as right now.
    if (blocked) {
        Solid("Allow this app", onAllow, Modifier.fillMaxWidth())
    } else {
        Solid("Block this app", onBlock, Modifier.fillMaxWidth(), tone = Tone.DANGER)
    }
    if (r.pinned != null) Quiet("Go back to automatic", onClear, Modifier.fillMaxWidth())
}
