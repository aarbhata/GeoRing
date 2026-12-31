package com.georinger.app.location

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.georinger.app.data.GeoZone
import com.georinger.app.receiver.GeofenceBroadcastReceiver
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingClient
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.tasks.await

class GeofenceManager(context: Context) {

    private val appContext = context.applicationContext
    private val geofencingClient: GeofencingClient =
        LocationServices.getGeofencingClient(appContext)

    private val geofencePendingIntent: PendingIntent by lazy {
        val intent = Intent(appContext, GeofenceBroadcastReceiver::class.java)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        PendingIntent.getBroadcast(appContext, REQUEST_CODE, intent, flags)
    }

    @SuppressLint("MissingPermission")
    suspend fun registerZones(zones: List<GeoZone>): Result<Unit> {
        val hasFine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine) {
            return Result.failure(SecurityException("Fine location permission missing"))
        }

        val geofences = zones
            .filter { it.enabled && it.isGpsConfigured }
            .take(90)
            .mapNotNull { zone ->
                val center = zone.effectiveCenter() ?: return@mapNotNull null
                val wakeRadius = maxOf(zone.wakeGeofenceRadiusMeters, zone.effectiveBoundingRadiusMeters() + 60f, 120f)
                Geofence.Builder()
                    .setRequestId(zone.id)
                    .setCircularRegion(center.first, center.second, wakeRadius)
                    .setExpirationDuration(Geofence.NEVER_EXPIRE)
                    .setTransitionTypes(
                        Geofence.GEOFENCE_TRANSITION_ENTER or Geofence.GEOFENCE_TRANSITION_EXIT
                    )
                    .setNotificationResponsiveness(1_000)
                    .setLoiteringDelay(2_000)
                    .build()
            }

        return runCatching {
            geofencingClient.removeGeofences(geofencePendingIntent).await()
            if (geofences.isNotEmpty()) {
                val request = GeofencingRequest.Builder()
                    .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
                    .addGeofences(geofences)
                    .build()
                geofencingClient.addGeofences(request, geofencePendingIntent).await()
            }
            Unit
        }
    }

    suspend fun unregisterAll(): Result<Unit> {
        return runCatching {
            geofencingClient.removeGeofences(geofencePendingIntent).await()
            Unit
        }
    }

    companion object {
        private const val REQUEST_CODE = 2048
    }
}
