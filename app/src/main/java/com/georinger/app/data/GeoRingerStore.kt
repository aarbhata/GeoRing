package com.georinger.app.data

import com.georinger.app.BuildConfig

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import com.georinger.app.widget.GeoRingWidgetProvider
import org.json.JSONObject

class GeoRingerStore private constructor(context: Context) {

    private val appContext: Context = context.applicationContext

    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(loadFromPrefs())
    val config: StateFlow<AppStateConfig> = _config.asStateFlow()

    private fun loadFromPrefs(): AppStateConfig {
        val hasSavedZones = prefs.contains(KEY_ZONES)
        val zones = if (hasSavedZones) {
            parseZones(prefs.getString(KEY_ZONES, null))
        } else {
            AppStateConfig.defaultZones()
        }
        val outsideMode = runCatching {
            TargetRingerMode.valueOf(
                prefs.getString(KEY_OUTSIDE_MODE, TargetRingerMode.RING.name)!!
            )
        }.getOrDefault(TargetRingerMode.RING)

        return AppStateConfig(
            zones = zones,
            outsideMode = outsideMode,
            exitDebounceScans = prefs.getInt(KEY_EXIT_DEBOUNCE, 2),
            monitoringEnabled = prefs.getBoolean(KEY_ENABLED, false),
            vibrateOnModeSwitch = prefs.getBoolean(KEY_VIBRATE_ON_SWITCH, true),
            snoozeUntilMs = prefs.getLong(KEY_SNOOZE_UNTIL, 0L),
            activeZoneId = prefs.getString(KEY_ACTIVE_ZONE_ID, null),
            activeZoneLabel = prefs.getString(KEY_ACTIVE_ZONE_LABEL, "Outside All Zones")
                ?: "Outside All Zones",
            lastStatusDetail = prefs.getString(KEY_LAST_DETAIL, "Ready to check")
                ?: "Ready to check",
            nearestZoneName = prefs.getString(KEY_NEAREST_ZONE_NAME, null),
            nearestZoneDistanceMeters = if (prefs.contains(KEY_NEAREST_ZONE_DIST)) {
                prefs.getInt(KEY_NEAREST_ZONE_DIST, 0)
            } else null,
            activityLog = parseLog(prefs.getString(KEY_LOG, null))
        )
    }

    @Synchronized
    fun update(transform: (AppStateConfig) -> AppStateConfig): AppStateConfig {
        val updated = transform(_config.value)
        saveToPrefs(updated)
        _config.value = updated
        GeoRingWidgetProvider.updateAllWidgets(appContext)
        return updated
    }

    @Synchronized
    fun addZone(zone: GeoZone): AppStateConfig {
        return update { state ->
            state.copy(zones = state.zones + zone)
        }
    }

    @Synchronized
    fun updateZone(zoneId: String, transform: (GeoZone) -> GeoZone): AppStateConfig {
        return update { state ->
            state.copy(
                zones = state.zones.map { zone ->
                    if (zone.id == zoneId) transform(zone) else zone
                }
            )
        }
    }

    @Synchronized
    fun deleteZone(zoneId: String): AppStateConfig {
        return update { state ->
            state.copy(
                zones = state.zones.filterNot { it.id == zoneId },
                activeZoneId = if (state.activeZoneId == zoneId) null else state.activeZoneId
            )
        }
    }

    @Synchronized
    fun appendLog(message: String, mode: TargetRingerMode? = null) {
        update { current ->
            val newLog = (listOf(ActivityLogEntry(System.currentTimeMillis(), message, mode)) + current.activityLog)
                .take(MAX_LOG_ENTRIES)
            current.copy(activityLog = newLog)
        }
    }

    @Synchronized
    fun clearLog() {
        update { it.copy(activityLog = emptyList()) }
    }

    @Synchronized
    fun exportBackupJson(): String {
        val cfg = _config.value
        val root = JSONObject().apply {
            put("app", "GeoRing")
            put("appVersion", BuildConfig.VERSION_NAME)
            put("exportedAtMs", System.currentTimeMillis())
            put("outsideMode", cfg.outsideMode.name)
            put("vibrateOnModeSwitch", cfg.vibrateOnModeSwitch)
            put("zones", JSONArray(serializeZones(cfg.zones)))
        }
        return root.toString(2)
    }

    @Synchronized
    fun importBackupJson(rawJson: String): Result<Int> {
        return runCatching {
            val trimmed = rawJson.trim()
            if (trimmed.isEmpty()) {
                throw IllegalArgumentException("Backup file is empty.")
            }
            var restoredOutsideMode: TargetRingerMode? = null
            var restoredVibrate: Boolean? = null
            val zonesRaw: String = if (trimmed.startsWith("[")) {
                trimmed
            } else {
                val root = JSONObject(trimmed)
                if (root.has("outsideMode")) {
                    restoredOutsideMode = runCatching {
                        TargetRingerMode.valueOf(root.getString("outsideMode"))
                    }.getOrNull()
                }
                if (root.has("vibrateOnModeSwitch")) {
                    restoredVibrate = root.optBoolean("vibrateOnModeSwitch", true)
                }
                val zArr = root.optJSONArray("zones")
                    ?: throw IllegalArgumentException("No saved locations found in this backup file.")
                zArr.toString()
            }

            val incomingZones = parseZones(zonesRaw)
            if (incomingZones.isEmpty()) {
                throw IllegalArgumentException("Backup file contains 0 valid locations.")
            }

            var addedOrUpdated = 0
            update { current ->
                val merged = current.zones.toMutableList()
                for (inc in incomingZones) {
                    val idxById = merged.indexOfFirst { it.id == inc.id }
                    val idxByNameAndSpot = if (idxById < 0) {
                        merged.indexOfFirst { existing ->
                            existing.name.equals(inc.name, ignoreCase = true) &&
                                existing.latitude == inc.latitude &&
                                existing.longitude == inc.longitude &&
                                existing.polygonPoints.size == inc.polygonPoints.size
                        }
                    } else -1

                    when {
                        idxById >= 0 -> {
                            merged[idxById] = inc
                            addedOrUpdated++
                        }
                        idxByNameAndSpot >= 0 -> {
                            merged[idxByNameAndSpot] = inc.copy(id = merged[idxByNameAndSpot].id)
                            addedOrUpdated++
                        }
                        else -> {
                            merged.add(inc)
                            addedOrUpdated++
                        }
                    }
                }
                current.copy(
                    zones = merged,
                    outsideMode = restoredOutsideMode ?: current.outsideMode,
                    vibrateOnModeSwitch = restoredVibrate ?: current.vibrateOnModeSwitch
                )
            }
            appendLog("Restored $addedOrUpdated location${if (addedOrUpdated == 1) "" else "s"} from backup")
            addedOrUpdated
        }
    }

    private fun saveToPrefs(cfg: AppStateConfig) {
        prefs.edit().apply {
            putString(KEY_ZONES, serializeZones(cfg.zones))
            putString(KEY_OUTSIDE_MODE, cfg.outsideMode.name)
            putInt(KEY_EXIT_DEBOUNCE, cfg.exitDebounceScans)
            putBoolean(KEY_ENABLED, cfg.monitoringEnabled)
            putBoolean(KEY_VIBRATE_ON_SWITCH, cfg.vibrateOnModeSwitch)
            putLong(KEY_SNOOZE_UNTIL, cfg.snoozeUntilMs)
            if (cfg.activeZoneId != null) {
                putString(KEY_ACTIVE_ZONE_ID, cfg.activeZoneId)
            } else {
                remove(KEY_ACTIVE_ZONE_ID)
            }
            putString(KEY_ACTIVE_ZONE_LABEL, cfg.activeZoneLabel)
            putString(KEY_LAST_DETAIL, cfg.lastStatusDetail)
            if (cfg.nearestZoneName != null) {
                putString(KEY_NEAREST_ZONE_NAME, cfg.nearestZoneName)
            } else {
                remove(KEY_NEAREST_ZONE_NAME)
            }
            if (cfg.nearestZoneDistanceMeters != null) {
                putInt(KEY_NEAREST_ZONE_DIST, cfg.nearestZoneDistanceMeters)
            } else {
                remove(KEY_NEAREST_ZONE_DIST)
            }
            putString(KEY_LOG, serializeLog(cfg.activityLog))
            apply()
        }
    }

    private fun serializeZones(zones: List<GeoZone>): String {
        val arr = JSONArray()
        zones.forEach { z ->
            val bssidArr = JSONArray()
            z.bssids.forEach { bssidArr.put(it) }
            val polyArr = JSONArray()
            z.polygonPoints.forEach { pt ->
                polyArr.put(JSONObject().apply {
                    put("lat", pt.latitude)
                    put("lng", pt.longitude)
                })
            }
            arr.put(
                JSONObject().apply {
                    put("id", z.id)
                    put("name", z.name)
                    put("icon", z.iconType.name)
                    if (z.latitude != null) put("lat", z.latitude)
                    if (z.longitude != null) put("lng", z.longitude)
                    put("triggerRadius", z.triggerRadiusMeters.toDouble())
                    put("wakeRadius", z.wakeGeofenceRadiusMeters.toDouble())
                    if (polyArr.length() >= 3) put("polygon", polyArr)
                    put("bssids", bssidArr)
                    put("rssi", z.rssiThresholdDbm)
                    put("mode", z.targetMode.name)
                    put("jammerSafe", z.jammerSafeHold)
                    put("enabled", z.enabled)
                }
            )
        }
        return arr.toString()
    }

    private fun parseZones(raw: String?): List<GeoZone> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val bssidSet = linkedSetOf<String>()
                    val bArr = obj.optJSONArray("bssids")
                    if (bArr != null) {
                        for (j in 0 until bArr.length()) {
                            bssidSet.add(bArr.getString(j))
                        }
                    }
                    val mode = runCatching {
                        TargetRingerMode.valueOf(obj.optString("mode", TargetRingerMode.VIBRATE.name))
                    }.getOrDefault(TargetRingerMode.VIBRATE)

                    val icon = runCatching {
                        ZoneIconType.valueOf(obj.optString("icon", ZoneIconType.PIN.name))
                    }.getOrDefault(ZoneIconType.PIN)

                    val polyList = buildList {
                        val pArr = obj.optJSONArray("polygon")
                        if (pArr != null) {
                            for (j in 0 until pArr.length()) {
                                val pObj = pArr.optJSONObject(j) ?: continue
                                if (pObj.has("lat") && pObj.has("lng")) {
                                    add(GeoPoint(pObj.getDouble("lat"), pObj.getDouble("lng")))
                                }
                            }
                        }
                    }

                    add(
                        GeoZone(
                            id = obj.getString("id"),
                            name = obj.optString("name", "Location"),
                            iconType = icon,
                            latitude = if (obj.has("lat")) obj.getDouble("lat") else null,
                            longitude = if (obj.has("lng")) obj.getDouble("lng") else null,
                            triggerRadiusMeters = obj.optDouble("triggerRadius", 35.0).toFloat(),
                            wakeGeofenceRadiusMeters = obj.optDouble("wakeRadius", 150.0).toFloat(),
                            polygonPoints = polyList,
                            bssids = bssidSet,
                            rssiThresholdDbm = obj.optInt("rssi", -75),
                            targetMode = mode,
                            jammerSafeHold = obj.optBoolean("jammerSafe", false),
                            enabled = obj.optBoolean("enabled", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeLog(entries: List<ActivityLogEntry>): String {
        val arr = JSONArray()
        entries.forEach { entry ->
            arr.put(
                JSONObject().apply {
                    put("t", entry.timestampMs)
                    put("m", entry.message)
                    if (entry.mode != null) put("mode", entry.mode.name)
                }
            )
        }
        return arr.toString()
    }

    private fun parseLog(raw: String?): List<ActivityLogEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val mode = if (obj.has("mode")) {
                        runCatching { TargetRingerMode.valueOf(obj.getString("mode")) }.getOrNull()
                    } else null
                    add(ActivityLogEntry(obj.getLong("t"), obj.getString("m"), mode))
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val PREFS_NAME = "georinger_prefs"
        private const val KEY_ZONES = "geo_zones"
        private const val KEY_OUTSIDE_MODE = "outside_mode"
        private const val KEY_EXIT_DEBOUNCE = "exit_debounce"
        private const val KEY_ENABLED = "monitoring_enabled"
        private const val KEY_VIBRATE_ON_SWITCH = "vibrate_on_mode_switch"
        private const val KEY_SNOOZE_UNTIL = "snooze_until_ms"
        private const val KEY_ACTIVE_ZONE_ID = "active_zone_id"
        private const val KEY_ACTIVE_ZONE_LABEL = "active_zone_label"
        private const val KEY_LAST_DETAIL = "last_status_detail"
        private const val KEY_NEAREST_ZONE_NAME = "nearest_zone_name"
        private const val KEY_NEAREST_ZONE_DIST = "nearest_zone_dist"
        private const val KEY_LOG = "activity_log"
        private const val MAX_LOG_ENTRIES = 30

        @Volatile
        private var instance: GeoRingerStore? = null

        fun getInstance(context: Context): GeoRingerStore {
            return instance ?: synchronized(this) {
                instance ?: GeoRingerStore(context).also { instance = it }
            }
        }
    }
}
