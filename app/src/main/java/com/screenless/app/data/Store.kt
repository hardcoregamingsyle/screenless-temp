package com.screenless.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * The single source of truth. The service, the worker, alarms and the UI all share this one object,
 * because they all run in the same process.
 *
 * Because the tracker re-reads the system's own usage log from [Track.lastEventTs], losing a few seconds
 * of unsaved state never double-counts or loses time: the next sync just replays it.
 */
object Store {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val flow = MutableStateFlow(GameState())
    val state: StateFlow<GameState> = flow

    private var file: File? = null
    private var lastWrite = 0L
    private var dirty = false
    private val lock = Any()

    fun init(ctx: Context) {
        synchronized(lock) {
            if (file != null) return
            val f = File(ctx.applicationContext.filesDir, "state.json")
            file = f
            if (f.exists()) {
                try {
                    flow.value = json.decodeFromString<GameState>(f.readText())
                } catch (e: Exception) {
                    // Corrupt file: keep a copy and start fresh rather than crash.
                    runCatching { f.copyTo(File(f.parentFile, "state.broken.json"), overwrite = true) }
                }
            }
        }
    }

    /** Apply [f] to the state. [important] writes to disk immediately; otherwise writes are throttled to every 20 s. */
    fun update(important: Boolean = true, f: (GameState) -> GameState) {
        synchronized(lock) {
            flow.value = f(flow.value)
            val now = System.currentTimeMillis()
            if (important || now - lastWrite > 20_000L) write(now) else dirty = true
        }
    }

    /** For user actions that may refuse (return null). Returns true if applied. */
    fun tryUpdate(f: (GameState) -> GameState?): Boolean {
        synchronized(lock) {
            val n = f(flow.value) ?: return false
            flow.value = n
            write(System.currentTimeMillis())
            return true
        }
    }

    fun flush() {
        synchronized(lock) { if (dirty) write(System.currentTimeMillis()) }
    }

    private fun write(now: Long) {
        val f = file ?: return
        try {
            val tmp = File(f.parentFile, "state.json.tmp")
            tmp.writeText(json.encodeToString(flow.value))
            if (!tmp.renameTo(f)) {
                f.writeText(tmp.readText())
                tmp.delete()
            }
            lastWrite = now
            dirty = false
        } catch (_: Exception) {
        }
    }
}
