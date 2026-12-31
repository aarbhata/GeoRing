package com.georinger.app.service

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.georinger.app.data.GeoRingerStore
import com.georinger.app.location.GeofenceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class GeoRingTileService : TileService() {

    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()
        val store = GeoRingerStore.getInstance(this)
        val currentlyEnabled = store.config.value.monitoringEnabled
        val nextEnabled = !currentlyEnabled

        if (nextEnabled) {
            store.update {
                it.copy(
                    monitoringEnabled = true,
                    lastStatusDetail = "Resumed from Quick Settings"
                )
            }
            store.appendLog("GeoRing resumed (Quick Settings)")
            ZoneMonitorService.start(this, ZoneMonitorService.ACTION_START_MONITORING)
            val zonesSnapshot = store.config.value.zones
            tileScope.launch {
                GeofenceManager(this@GeoRingTileService).registerZones(zonesSnapshot)
            }
        } else {
            store.update {
                it.copy(
                    monitoringEnabled = false,
                    lastStatusDetail = "Paused from Quick Settings"
                )
            }
            store.appendLog("GeoRing paused (Quick Settings)")
            ZoneMonitorService.stop(this)
            tileScope.launch {
                GeofenceManager(this@GeoRingTileService).unregisterAll()
            }
        }

        refreshTileState()
    }

    private fun refreshTileState() {
        val tile = qsTile ?: return
        val cfg = GeoRingerStore.getInstance(this).config.value
        tile.label = "GeoRing"
        tile.state = if (cfg.monitoringEnabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val now = System.currentTimeMillis()
            tile.subtitle = when {
                !cfg.monitoringEnabled -> "Paused"
                cfg.snoozeUntilMs > now -> {
                    val mins = maxOf(1L, ((cfg.snoozeUntilMs - now) + 59_999L) / 60_000L)
                    "Snoozed (${mins}m)"
                }
                cfg.activeZoneId != null -> cfg.activeZoneLabel
                else -> "Live"
            }
        }
        tile.updateTile()
    }

    override fun onDestroy() {
        tileScope.cancel()
        super.onDestroy()
    }

    companion object {
        fun requestSync(context: Context) {
            runCatching {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, GeoRingTileService::class.java)
                )
            }
        }
    }
}
