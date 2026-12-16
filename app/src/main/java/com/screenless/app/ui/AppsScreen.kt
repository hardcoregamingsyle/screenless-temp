package com.screenless.app.ui

import android.util.LruCache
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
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
        kind = runCatching { Kind.valueOf(rec.kind) }.getOrDefault(Kind.UNKNOWN)
        side = runCatching { Side.valueOf(rec.side) }.getOrDefault(Side.UNSURE)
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

    val allowed = rows.filter { it.effective == Side.ALLOW }
    val unsure = rows.filter { it.effective == Side.UNSURE }
    val blocked = rows.filter { it.effective == Side.BLOCK }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    T("Apps", 28, C.ink, FontWeight.Black)
                    T("Every app on your phone is checked automatically.", 14, C.sub)
                }
                Icon("shield", 48.dp)
            }

            val p = progress
            Card(color = C.greenTint, border = C.green.copy(alpha = 0.35f), edge = C.green.copy(alpha = 0.5f), pad = 14.dp) {
                if (p != null) {
                    T("Checking your apps…  ${p.first} of ${p.second}", 15, C.ink, FontWeight.Black)
                    Spacer(Modifier.height(8.dp))
                    Bar(if (p.second == 0) 0f else p.first.toFloat() / p.second, C.green, height = 12.dp)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            T("${rows.size} apps checked", 16, C.ink, FontWeight.Black)
                            T("New installs are checked within seconds.", 13, C.sub)
                        }
                        Chunky("CHECK AGAIN", { AutoScan.run(ctx, true) }, color = C.green, dark = C.greenDk, size = 12, padV = 9.dp)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Tally("Allowed", allowed.size, C.green, C.greenTint, Modifier.weight(1f))
                Tally("Not sure", unsure.size, C.goldDk, C.goldTint, Modifier.weight(1f))
                Tally("Blocked", blocked.size, C.red, C.redTint, Modifier.weight(1f))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((i, n) in listOf("All", "Allowed", "Not sure", "Blocked").withIndex()) {
                    val on = filter == i
                    Box(
                        Modifier
                            .background(if (on) C.ink else C.bgSoft, RoundedCornerShape(50))
                            .bouncy({ filter = i })
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) { T(n, 13, if (on) Color.White else C.sub, FontWeight.ExtraBold) }
                }
            }

            if (filter == 0 || filter == 2) Group("Needs your call", unsure, C.goldDk, "These count as distracting until you decide.") { shown = it; open = true }
            if (filter == 0 || filter == 3) Group("Blocked", blocked, C.red, null) { shown = it; open = true }
            if (filter == 0 || filter == 1) Group("Allowed", allowed, C.greenDk, null) { shown = it; open = true }

            Card(pad = 14.dp) {
                T("Always allowed", 16, C.ink, FontWeight.Black)
                Spacer(Modifier.height(4.dp))
                T(
                    AppClassifier.CORE.joinToString(", ") { it.label } + ". Your phone's own system screens never count against you.",
                    13, C.sub,
                )
            }
            Spacer(Modifier.height(24.dp))
        }

        BottomSheet(open && shown != null, { open = false }) {
            val r = shown
            if (r != null) AppDetail(r, onAllow = { onAllow(r.pkg); open = false }, onBlock = { onBlock(r.pkg); open = false }, onClear = { onClear(r.pkg); open = false })
        }
    }
}

@Composable
private fun Tally(label: String, n: Int, fg: Color, bg: Color, modifier: Modifier) {
    Column(modifier.background(bg, RoundedCornerShape(16.dp)).padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CountText(n, 26, fg)
        T(label, 12, fg, FontWeight.ExtraBold)
    }
}

@Composable
private fun Group(title: String, rows: List<AppRow>, color: Color, note: String?, onOpen: (AppRow) -> Unit) {
    if (rows.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            T(title, 18, C.ink, FontWeight.Black)
            Pill("${rows.size}", color, size = 12)
        }
        if (note != null) T(note, 13, C.sub)
        Card(pad = 4.dp, radius = 20.dp) {
            rows.forEachIndexed { i, r ->
                AppRowView(r) { onOpen(r) }
                if (i != rows.lastIndex) Box(Modifier.fillMaxWidth().padding(start = 62.dp).height(1.dp).background(C.line))
            }
        }
    }
}

@Composable
private fun AppRowView(r: AppRow, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().bouncy(onClick, pressedScale = 0.985f).padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppIcon(r.pkg, r.label, 44.dp)
        Column(Modifier.weight(1f)) {
            T(r.label, 15, C.ink, FontWeight.Bold, maxLines = 1)
            T(r.kind.label + if (r.pinned != null) "  ·  set by you" else "", 12, C.sub, maxLines = 1)
        }
        SideBadge(r.effective)
    }
}

@Composable
private fun SideBadge(side: Side) {
    val (txt, fg, bg) = when (side) {
        Side.ALLOW -> Triple("Allowed", C.greenDk, C.greenTint)
        Side.BLOCK -> Triple("Blocked", C.redDk, C.redTint)
        Side.UNSURE -> Triple("Not sure", C.goldDk, C.goldTint)
    }
    Box(Modifier.background(bg, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 5.dp)) {
        T(txt, 12, fg, FontWeight.ExtraBold)
    }
}

@Composable
private fun AppDetail(r: AppRow, onAllow: () -> Unit, onBlock: () -> Unit, onClear: () -> Unit) {
    val ctx = LocalContext.current
    // Read the app's own files again so the reasons are fresh. Falls back to the saved reason.
    val checks by produceState<List<Check>>(emptyList(), r.pkg) {
        value = withContext(Dispatchers.IO) {
            val f = Gatekeeper.inspect(ctx, r.pkg)
            if (f != null) Gatekeeper.evaluate(f.copy(label = r.label)).checks else emptyList()
        }
    }
    AppIcon(r.pkg, r.label, 72.dp)
    Spacer(Modifier.height(10.dp))
    T(r.label, 22, C.ink, FontWeight.Black, align = TextAlign.Center)
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        SideBadge(r.effective)
        T(r.kind.label, 13, C.sub, FontWeight.Bold)
    }
    Spacer(Modifier.height(10.dp))
    T(r.kind.blurb, 14, C.sub, align = TextAlign.Center)
    Spacer(Modifier.height(12.dp))
    Card(color = C.bgSoft, border = C.bgSoft, edge = C.bgSoft, pad = 12.dp) {
        T("Why", 13, C.faint, FontWeight.Black, spacing = 0.6f)
        Spacer(Modifier.height(6.dp))
        val shownChecks = if (checks.isNotEmpty()) checks else listOf(Check("Checked", r.why, 0))
        for (c in shownChecks.take(5)) {
            Row(Modifier.padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                Box(
                    Modifier.padding(top = 5.dp).size(8.dp).background(if (c.delta > 0) C.green else if (c.delta < 0) C.red else C.faint, CircleShape),
                )
                Column {
                    T(c.title, 13, C.ink, FontWeight.Bold)
                    T(c.detail, 12, C.sub)
                }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    if (r.pinned != Side.ALLOW) Chunky("ALLOW THIS APP", onAllow, Modifier.fillMaxWidth(), C.green, C.greenDk)
    if (r.pinned != Side.BLOCK) {
        Spacer(Modifier.height(4.dp))
        Chunky("BLOCK THIS APP", onBlock, Modifier.fillMaxWidth(), C.red, C.redDk)
    }
    if (r.pinned != null) {
        Spacer(Modifier.height(4.dp))
        Chunky("GO BACK TO AUTOMATIC", onClear, Modifier.fillMaxWidth(), C.bgSoft, C.line, C.ink)
    }
    Spacer(Modifier.width(1.dp))
}
