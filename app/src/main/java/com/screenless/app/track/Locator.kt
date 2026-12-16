package com.screenless.app.track

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.screenless.app.data.Store

/**
 * Remembers roughly where you are (longitude only) so the Sleep Shield can't be dodged by faking the
 * phone's timezone. Uses the last location the phone already has, so it costs no battery.
 */
object Locator {
    fun hasPermission(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun refresh(ctx: Context) {
        if (!hasPermission(ctx)) return
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
        var best: Location? = null
        for (p in listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.GPS_PROVIDER)) {
            val l: Location? = try {
                lm.getLastKnownLocation(p)
            } catch (_: Exception) {
                null
            }
            if (l != null && (best == null || l.time > best.time)) best = l
        }
        val b = best ?: return
        Store.update(false) { it.copy(meta = it.meta.copy(lon = b.longitude, lonAt = b.time)) }
    }
}
