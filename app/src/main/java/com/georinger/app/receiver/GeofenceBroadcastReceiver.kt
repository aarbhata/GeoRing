package com.georinger.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.georinger.app.data.GeoRingerStore
import com.georinger.app.service.ZoneMonitorService
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent

class GeofenceBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError()) return

        val store = GeoRingerStore.getInstance(context)
        if (!store.config.value.monitoringEnabled) return

        val zoneNames = event.triggeringGeofences
            ?.mapNotNull { gf -> store.config.value.zones.find { it.id == gf.requestId }?.name }
            ?.joinToString(", ")
            .orEmpty()

        when (event.geofenceTransition) {
            Geofence.GEOFENCE_TRANSITION_ENTER -> {
                store.appendLog("Approaching $zoneNames — precision monitor started")
                ZoneMonitorService.start(context, ZoneMonitorService.ACTION_ENTERED_GEOFENCE)
            }
            Geofence.GEOFENCE_TRANSITION_EXIT -> {
                store.appendLog("Left vicinity of $zoneNames — verifying exit")
                ZoneMonitorService.start(context, ZoneMonitorService.ACTION_EXITED_GEOFENCE)
            }
        }
    }
}
