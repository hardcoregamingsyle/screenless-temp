package com.screenless.app.track

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.screenless.app.data.Store
import com.screenless.app.ui.AndroidFeel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

/**
 * The always-on part. Wakes on every screen on/off, and while the screen is on, checks every 3 seconds so
 * a slip is caught the moment the 15 seconds are up. While the screen is off it sleeps.
 */
class ForgeService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private var job: Job? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF && System.currentTimeMillis() < AndroidFeel.armedUntil) {
                // Answers the power button the moment it is pressed: two soft steps, and Moss is gone.
                AndroidFeel.armedUntil = 0L
                AndroidFeel.apply(Store.state.value)
                AndroidFeel.init(this@ForgeService).sendOff()
            }
            wake.trySend(Unit)
        }
    }

    private val pkgReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            AutoScan.run(this@ForgeService, force = false)
        }
    }

    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Notifier.createChannels(this)
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, receiver, f, ContextCompat.RECEIVER_NOT_EXPORTED)
        val pf = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, pkgReceiver, pf, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val n = Notifier.forgeNotification(this, Store.state.value)
        if (Build.VERSION.SDK_INT >= 34) {
            ServiceCompat.startForeground(this, Notifier.ID_FORGE, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(Notifier.ID_FORGE, n)
        }
        if (job == null) job = scope.launch { loop() }
        return START_STICKY
    }

    private suspend fun loop() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        while (scope.isActive) {
            try {
                Sync.run(this, "service")
            } catch (_: Exception) {
            }
            if (pm.isInteractive) {
                delay(3_000L)
            } else {
                val woke = withTimeoutOrNull(10 * 60_000L) { wake.receive() }
                // Give Android a moment to write the screen event into its log before reading it.
                if (woke != null) delay(1_500L)
            }
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(receiver) }
        runCatching { unregisterReceiver(pkgReceiver) }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

object ServiceStarter {
    fun start(ctx: Context) {
        try {
            ContextCompat.startForegroundService(ctx, Intent(ctx, ForgeService::class.java))
        } catch (_: Exception) {
            // Android refused a background start. The 15-minute worker still keeps things in sync.
        }
    }
}

class SyncWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        Locator.refresh(applicationContext)
        Sync.run(applicationContext, "worker")
        return Result.success()
    }
}

object Workers {
    fun ensure(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(ctx.applicationContext)
            .enqueueUniquePeriodicWork("screenless-sync", ExistingPeriodicWorkPolicy.KEEP, req)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        Store.init(context)
        if (!Store.state.value.meta.onboarded) return
        ServiceStarter.start(context)
        Workers.ensure(context)
    }
}
