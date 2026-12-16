package com.screenless.app.track

import android.content.Context
import com.screenless.app.data.ScanRec
import com.screenless.app.data.Store
import com.screenless.app.engine.AppFacts
import com.screenless.app.engine.Gatekeeper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Checks every app on the phone by itself. Nobody has to tap "scan".
 *
 * It runs when the app opens, when a new app is installed, and now and then in the background.
 * An app is checked again when the rules change (see [Gatekeeper.VERSION]) or after two weeks.
 */
object AutoScan {
    private val busy = AtomicBoolean(false)
    @Volatile private var lastLook = 0L

    private val _progress = MutableStateFlow<Pair<Int, Int>?>(null)
    /** (done, total) while a scan is running, null otherwise. */
    val progress: StateFlow<Pair<Int, Int>?> = _progress

    private const val LOOK_EVERY_MS = 5 * 60_000L
    private const val STALE_MS = 14L * 24 * 3_600_000L

    /** Cheap to call often. Starts a scan on a background thread only when something needs checking. */
    fun maybeRun(ctx: Context, now: Long = System.currentTimeMillis()) {
        if (now - lastLook < LOOK_EVERY_MS) return
        lastLook = now
        run(ctx, force = false)
    }

    fun run(ctx: Context, force: Boolean) {
        if (!busy.compareAndSet(false, true)) return
        val app = ctx.applicationContext
        Thread {
            try {
                scan(app, force)
            } catch (_: Exception) {
            } finally {
                _progress.value = null
                busy.set(false)
            }
        }.start()
    }

    private fun scan(app: Context, force: Boolean) {
        Store.init(app)
        val now = System.currentTimeMillis()
        val apps = AppClassifier.launchable(app)
        val have = Store.state.value.meta.scans
        val todo = apps.filter { a ->
            val r = have[a.pkg]
            force || r == null || r.ver < Gatekeeper.VERSION || now - r.at > STALE_MS
        }
        if (todo.isEmpty()) return
        val fresh = HashMap<String, ScanRec>()
        var done = 0
        _progress.value = 0 to todo.size
        for (a in todo) {
            val facts = Gatekeeper.inspect(app, a.pkg)
                ?: AppFacts(a.pkg, a.label, -1, false, null, emptyList(), emptyList(), emptyList(), 0.0)
            val v = Gatekeeper.evaluate(facts.copy(label = a.label))
            fresh[a.pkg] = ScanRec(
                pass = v.pass, score = v.score, at = now, kind = v.kind.name, side = v.side.name,
                label = a.label, why = v.why, ver = Gatekeeper.VERSION,
            )
            done++
            if (done % 8 == 0) _progress.value = done to todo.size
        }
        Store.update { s ->
            // Keep scans for apps that are not on the launcher (so history stays), refresh the rest.
            s.copy(meta = s.meta.copy(scans = s.meta.scans + fresh, scanAt = now))
        }
    }
}
