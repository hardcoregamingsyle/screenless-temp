package com.screenless.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.screenless.app.data.GameState
import com.screenless.app.engine.Gatekeeper
import com.screenless.app.engine.Verdict
import com.screenless.app.track.AppClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private fun drawableToBitmap(ctx: Context, pkg: String): Bitmap? {
    return try {
        val d = ctx.packageManager.getApplicationIcon(pkg)
        val w = d.intrinsicWidth.coerceAtLeast(1).coerceAtMost(192)
        val h = d.intrinsicHeight.coerceAtLeast(1).coerceAtMost(192)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(bmp)
        d.setBounds(0, 0, w, h)
        d.draw(c)
        bmp
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun AppIcon(pkg: String, size: Int = 40) {
    val ctx = LocalContext.current
    val bmp by produceState<Bitmap?>(null, pkg) { value = withContext(Dispatchers.Default) { drawableToBitmap(ctx, pkg) } }
    val b = bmp
    if (b != null) {
        Image(b.asImageBitmap(), null, Modifier.size(size.dp))
    } else {
        Box(Modifier.size(size.dp).background(C.surface2, RoundedCornerShape(10.dp)))
    }
}

@Composable
fun GatekeeperScreen(s: GameState, onAllow: (String, Int) -> Unit, onDeny: (String, Int) -> Unit, onRemove: (String) -> Unit) {
    val ctx = LocalContext.current
    val apps by produceState(emptyList<AppClassifier.Launchable>()) {
        value = withContext(Dispatchers.Default) { AppClassifier.launchable(ctx) }
    }
    var query by remember { mutableStateOf("") }
    var scanning by remember { mutableStateOf<AppClassifier.Launchable?>(null) }

    val allowed = s.meta.allow
    val filtered = apps.filter {
        it.label.contains(query, ignoreCase = true) && it.pkg !in allowed && !AppClassifier.isCore(it.pkg)
    }
    val mine = apps.filter { it.pkg in allowed }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column {
                T("The Gatekeeper", 24, C.text, FontWeight.ExtraBold)
                Spacer(Modifier.height(4.dp))
                T(
                    "Every app that isn't whitelisted costs you charge. Ask the Gatekeeper to read an app's APK on your phone. If it's a real tool (study, banking, utilities) it gets whitelisted. Nothing leaves your phone.",
                    13, C.dim,
                )
            }
        }
        item {
            Panel {
                T("Core essentials  ·  always safe", 14, C.green, FontWeight.ExtraBold)
                Spacer(Modifier.height(8.dp))
                for (row in AppClassifier.CORE.chunked(4)) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        for (a in row) {
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                T(a.emoji, 24)
                                T(a.label, 11, C.dim, align = TextAlign.Center)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                T("Your lock screen, home screen and keyboard never cost anything either.", 12, C.dim)
            }
        }
        if (mine.isNotEmpty() || allowed.isNotEmpty()) {
            item { SectionTitle("Your allowlist") }
            val shown = if (mine.isNotEmpty()) mine.map { it.pkg to it.label } else allowed.map { it to it }
            items(shown, key = { "mine-" + it.first }) { (pkg, label) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(C.surface, RoundedCornerShape(16.dp))
                        .border(BorderStroke(2.dp, C.green.copy(alpha = 0.5f)), RoundedCornerShape(16.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(pkg)
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        T(label, 15, C.text, FontWeight.Bold, maxLines = 1)
                        T("✓ Passed the Gatekeeper", 12, C.green)
                    }
                    T("Remove", 13, C.red, FontWeight.ExtraBold, Modifier.clickable { onRemove(pkg) }.padding(8.dp))
                }
            }
        }
        item {
            SectionTitle("Ask the Gatekeeper")
            Spacer(Modifier.height(4.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(C.surface, RoundedCornerShape(14.dp))
                    .border(BorderStroke(2.dp, C.outline), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                androidx.compose.foundation.text.BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = C.text, fontSize = 15.sp),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(C.green),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        if (query.isEmpty()) T("Search your apps", 15, C.dim)
                        inner()
                    },
                )
            }
        }
        items(filtered, key = { "app-" + it.pkg }) { app ->
            val rec = s.meta.scans[app.pkg]
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(C.surface, RoundedCornerShape(16.dp))
                    .border(BorderStroke(2.dp, C.outline), RoundedCornerShape(16.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(app.pkg)
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    T(app.label, 15, C.text, FontWeight.Bold, maxLines = 1)
                    if (rec != null && !rec.pass) T("✗ Denied last time", 12, C.red) else T("Counts as scrolling", 12, C.dim)
                }
                Chunky("SCAN", { scanning = app }, color = C.blue, dark = C.blueDk, size = 13)
            }
        }
    }

    val target = scanning
    if (target != null) {
        ScanDialog(
            target,
            onPass = { score -> onAllow(target.pkg, score) },
            onFail = { score -> onDeny(target.pkg, score) },
            onClose = { scanning = null },
        )
    }
}

@Composable
private fun ScanDialog(app: AppClassifier.Launchable, onPass: (Int) -> Unit, onFail: (Int) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var verdict by remember { mutableStateOf<Verdict?>(null) }
    var shownChecks by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(app.pkg) {
        val facts = withContext(Dispatchers.Default) { Gatekeeper.inspect(ctx, app.pkg) }
        if (facts == null) {
            failed = true
            return@LaunchedEffect
        }
        delay(500)
        val v = Gatekeeper.evaluate(facts)
        verdict = v
        for (i in 1..v.checks.size) {
            shownChecks = i
            delay(420)
        }
        delay(300)
        if (v.pass) onPass(v.score) else onFail(v.score)
        if (v.pass) Haptics.success(ctx) else Haptics.error(ctx)
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .padding(16.dp)
                .background(C.bg, RoundedCornerShape(24.dp))
                .border(BorderStroke(2.dp, C.outline), RoundedCornerShape(24.dp))
                .padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app.pkg, 48)
                Spacer(Modifier.size(12.dp))
                Column {
                    T(app.label, 18, C.text, FontWeight.ExtraBold, maxLines = 1)
                    T(if (verdict == null && !failed) "Reading the APK..." else if (failed) "Couldn't read this app" else "Scan complete", 12, C.dim)
                }
            }
            Spacer(Modifier.height(12.dp))
            val v = verdict
            if (v != null) {
                for ((i, ch) in v.checks.withIndex()) {
                    if (i >= shownChecks) break
                    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                        T(if (ch.delta > 0) "✅" else if (ch.delta < 0) "⚠️" else "➖", 14)
                        Spacer(Modifier.size(8.dp))
                        Column(Modifier.weight(1f)) {
                            T(ch.title, 13, C.text, FontWeight.ExtraBold)
                            T(ch.detail, 12, C.dim)
                        }
                        if (ch.delta != 0) T(if (ch.delta > 0) "+${ch.delta}" else "${ch.delta}", 13, if (ch.delta > 0) C.green else C.red, FontWeight.ExtraBold)
                    }
                }
                if (shownChecks >= v.checks.size) {
                    Spacer(Modifier.height(10.dp))
                    if (v.pass) {
                        Panel(color = Color(0xFF12331A), border = C.green) {
                            T("🛡️ Approved (score ${v.score})", 16, C.green, FontWeight.ExtraBold)
                            T("${app.label} is now on your allowlist. It won't cost you charge.", 13, C.text)
                        }
                    } else {
                        Panel(color = Color(0xFF3A1519), border = C.red) {
                            T("🚫 Denied (score ${v.score})", 16, C.red, FontWeight.ExtraBold)
                            T(
                                if (v.hardFail) "This is a known time sink, so it stays off the list."
                                else "Not enough signs this is a tool, so it stays off the list.",
                                13, C.text,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Chunky("DONE", onClose, Modifier.fillMaxWidth())
                }
            } else if (failed) {
                Chunky("CLOSE", onClose, Modifier.fillMaxWidth())
            } else {
                Bar(0.4f, C.blue, height = 8.dp)
            }
        }
    }
}
