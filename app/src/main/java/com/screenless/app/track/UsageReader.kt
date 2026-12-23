package com.screenless.app.track

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import com.screenless.app.engine.TrackEvent

/** Reads Android's own usage log. The system records this even when Screenless isn't running. */
object UsageReader {

    fun hasPermission(ctx: Context): Boolean {
        val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    // UsageEvents.Event type codes (written as numbers so older compile targets don't matter)
    private const val ACTIVITY_RESUMED = 1
    private const val ACTIVITY_PAUSED = 2
    private const val SCREEN_INTERACTIVE = 15
    private const val SCREEN_NON_INTERACTIVE = 16
    private const val KEYGUARD_SHOWN = 17
    private const val KEYGUARD_HIDDEN = 18
    private const val DEVICE_SHUTDOWN = 26
    private const val DEVICE_STARTUP = 27

    fun read(ctx: Context, from: Long, to: Long): List<TrackEvent> {
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val out = ArrayList<TrackEvent>()
        val ev = UsageEvents.Event()
        val q = usm.queryEvents(from, to) ?: return out
        while (q.hasNextEvent()) {
            q.getNextEvent(ev)
            val kind = when (ev.eventType) {
                ACTIVITY_RESUMED -> TrackEvent.Kind.RESUMED
                // Not ACTIVITY_STOPPED (23): Android logs it for a screen the app has already left, after the
                // app's next screen is up, which would make the whole app look closed.
                ACTIVITY_PAUSED -> TrackEvent.Kind.PAUSED
                SCREEN_INTERACTIVE -> TrackEvent.Kind.SCREEN_ON
                SCREEN_NON_INTERACTIVE -> TrackEvent.Kind.SCREEN_OFF
                KEYGUARD_SHOWN -> TrackEvent.Kind.KEYGUARD_SHOWN
                KEYGUARD_HIDDEN -> TrackEvent.Kind.KEYGUARD_HIDDEN
                DEVICE_SHUTDOWN -> TrackEvent.Kind.SHUTDOWN
                DEVICE_STARTUP -> TrackEvent.Kind.STARTUP
                else -> null
            } ?: continue
            out.add(TrackEvent(ev.timeStamp, kind, ev.packageName ?: "", ev.className ?: ""))
        }
        return out
    }
}
