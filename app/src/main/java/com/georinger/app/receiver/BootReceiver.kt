package com.georinger.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.georinger.app.data.GeoRingerStore
import com.georinger.app.location.GeofenceManager
import com.georinger.app.service.ZoneMonitorService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val store = GeoRingerStore.getInstance(context)
        val cfg = store.config.value
        if (!cfg.monitoringEnabled || !cfg.hasAnyConfiguredZone) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching {
                    GeofenceManager(context).registerZones(cfg.zones)
                }
                val serviceResult = runCatching {
                    ZoneMonitorService.start(context, ZoneMonitorService.ACTION_START_MONITORING)
                }
                if (serviceResult.isSuccess) {
                    store.appendLog("Phone restarted — GeoRing resumed automatically")
                } else {
                    store.appendLog("Phone restarted — geofences restored; open GeoRing if live monitoring paused")
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
