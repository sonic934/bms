package com.sonic934.jbdbms.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.sonic934.jbdbms.trip.GpsDriveStatus
import com.sonic934.jbdbms.trip.GpsMotionSample
import com.sonic934.jbdbms.trip.GpsSpeedEstimator

class GpsTracker(private val context: Context) {
    private val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val estimator = GpsSpeedEstimator()
    private val mainHandler = Handler(Looper.getMainLooper())

    var lastLocation: Location? = null
        private set
    var speedKmh: Double = 0.0
        private set
    var status: GpsDriveStatus = GpsDriveStatus.idle()
        private set
    var onUpdate: ((GpsTracker) -> Unit)? = null

    private var started = false
    private var listening = false
    private var satellitesUsed: Int? = null
    private var satellitesVisible: Int? = null

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            lastLocation = location
            val timeMs = if (location.elapsedRealtimeNanos > 0L) {
                location.elapsedRealtimeNanos / 1_000_000L
            } else {
                location.time
            }
            val sample = GpsMotionSample(
                latitude = location.latitude,
                longitude = location.longitude,
                timeMs = timeMs,
                speedMps = if (location.hasSpeed()) location.speed.toDouble() else null,
                accuracyM = if (location.hasAccuracy()) location.accuracy else null,
            )
            speedKmh = estimator.onSample(sample).speedKmh
            publishFix()
        }

        @Deprecated("Deprecated in Java")
        @Suppress("DEPRECATION")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

        override fun onProviderEnabled(provider: String) {
            if (started) {
                listening = false
                start()
            }
        }

        override fun onProviderDisabled(provider: String) {
            if (!locationEnabled()) {
                stopUpdates()
                publish(GpsDriveStatus.locationOff())
            }
        }
    }

    private val gnssCallback = object : GnssStatus.Callback() {
        override fun onSatelliteStatusChanged(status: GnssStatus) {
            var used = 0
            for (i in 0 until status.satelliteCount) {
                if (status.usedInFix(i)) used++
            }
            satellitesVisible = status.satelliteCount
            satellitesUsed = used
            if (lastLocation != null) publishFix() else publishSearching()
        }
    }

    fun hasFinePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun hasCoarsePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun hasPermission(): Boolean = hasFinePermission()

    fun locationEnabled(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            manager.isLocationEnabled
        } else {
            providerEnabled(LocationManager.GPS_PROVIDER) || providerEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

    @SuppressLint("MissingPermission")
    fun start() {
        started = true
        when {
            !hasFinePermission() && hasCoarsePermission() -> {
                stopUpdates()
                publish(GpsDriveStatus.needPrecise())
                return
            }
            !hasFinePermission() -> {
                stopUpdates()
                publish(GpsDriveStatus.noPermission())
                return
            }
            !locationEnabled() -> {
                stopUpdates()
                publish(GpsDriveStatus.locationOff())
                return
            }
        }

        // GPS first: network fixes jump and spoil speed. Network is only a fallback
        // when the GPS provider is off but the system location toggle is still on.
        val providers = buildList {
            if (providerEnabled(LocationManager.GPS_PROVIDER)) {
                add(LocationManager.GPS_PROVIDER)
            } else if (providerEnabled(LocationManager.NETWORK_PROVIDER)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
        }
        if (providers.isEmpty()) {
            stopUpdates()
            publish(GpsDriveStatus.locationOff())
            return
        }

        if (listening) {
            if (lastLocation != null) publishFix() else publishSearching()
            return
        }

        stopUpdates()
        estimator.reset()
        speedKmh = 0.0
        lastLocation = null
        providers.forEach { provider ->
            runCatching {
                manager.requestLocationUpdates(provider, 500L, 0f, listener, Looper.getMainLooper())
            }
        }
        runCatching {
            manager.registerGnssStatusCallback(gnssCallback, mainHandler)
        }
        listening = true
        providers.firstOrNull()?.let { provider ->
            runCatching { manager.getLastKnownLocation(provider) }.getOrNull()?.let { last ->
                if (ageMs(last) <= 15_000L) listener.onLocationChanged(last)
            }
        }
        if (lastLocation == null) publishSearching()
    }

    fun stop() {
        started = false
        stopUpdates()
        estimator.reset()
        speedKmh = 0.0
        lastLocation = null
        satellitesUsed = null
        satellitesVisible = null
        publish(GpsDriveStatus.idle())
    }

    fun refresh() {
        if (started) start()
    }

    private fun stopUpdates() {
        listening = false
        runCatching { manager.removeUpdates(listener) }
        runCatching { manager.unregisterGnssStatusCallback(gnssCallback) }
    }

    private fun publishFix() {
        val loc = lastLocation
        publish(
            GpsDriveStatus.fix(
                accuracyM = loc?.takeIf { it.hasAccuracy() }?.accuracy,
                satellitesUsed = satellitesUsed,
                satellitesVisible = satellitesVisible,
            ),
        )
    }

    private fun publishSearching() {
        publish(
            GpsDriveStatus.searching(
                satellitesUsed = satellitesUsed,
                satellitesVisible = satellitesVisible,
            ),
        )
    }

    private fun publish(next: GpsDriveStatus) {
        status = next
        onUpdate?.invoke(this)
    }

    private fun providerEnabled(provider: String): Boolean =
        runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)

    private fun ageMs(location: Location): Long {
        val nowElapsed = android.os.SystemClock.elapsedRealtimeNanos()
        return if (location.elapsedRealtimeNanos > 0L) {
            ((nowElapsed - location.elapsedRealtimeNanos) / 1_000_000L).coerceAtLeast(0L)
        } else {
            (System.currentTimeMillis() - location.time).coerceAtLeast(0L)
        }
    }
}
