package com.georinger.app.data

import android.location.Location
import java.util.UUID
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max

enum class TargetRingerMode(val label: String, val priority: Int) {
    RING("Ring", 0),
    VIBRATE("Vibrate", 1),
    SILENT("Silent", 2)
}

enum class ZoneIconType(val label: String) {
    CLASS("Class"),
    EXAM("Exam"),
    LIBRARY("Library"),
    LAB("Lab"),
    BUILDING("Building"),
    PIN("Other")
}

data class GeoPoint(
    val latitude: Double,
    val longitude: Double
)

data class ActivityLogEntry(
    val timestampMs: Long,
    val message: String,
    val mode: TargetRingerMode? = null
)

data class GeoZone(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val iconType: ZoneIconType = ZoneIconType.PIN,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val triggerRadiusMeters: Float = 35f,
    val wakeGeofenceRadiusMeters: Float = 150f,
    val polygonPoints: List<GeoPoint> = emptyList(),
    val bssids: Set<String> = emptySet(),
    val rssiThresholdDbm: Int = -75,
    val targetMode: TargetRingerMode = TargetRingerMode.VIBRATE,
    val jammerSafeHold: Boolean = false,
    val enabled: Boolean = true
) {
    val isPolygonZone: Boolean
        get() = polygonPoints.size >= 3

    val isGpsConfigured: Boolean
        get() = (latitude != null && longitude != null) || isPolygonZone

    val isWifiConfigured: Boolean
        get() = bssids.isNotEmpty()

    val isConfigured: Boolean
        get() = isGpsConfigured || isWifiConfigured

    fun effectiveCenter(): Pair<Double, Double>? {
        if (isPolygonZone) {
            val avgLat = polygonPoints.map { it.latitude }.average()
            val avgLng = polygonPoints.map { it.longitude }.average()
            return avgLat to avgLng
        }
        return if (latitude != null && longitude != null) latitude to longitude else null
    }

    fun effectiveBoundingRadiusMeters(): Float {
        if (!isPolygonZone) return triggerRadiusMeters
        val center = effectiveCenter() ?: return triggerRadiusMeters
        val out = FloatArray(1)
        var maxDist = 15f
        for (pt in polygonPoints) {
            Location.distanceBetween(center.first, center.second, pt.latitude, pt.longitude, out)
            if (out[0] > maxDist) maxDist = out[0]
        }
        return max(triggerRadiusMeters, maxDist + 15f)
    }

    /** Ray-casting point-in-polygon check (returns false if not a polygon zone). */
    fun containsPoint(lat: Double, lng: Double): Boolean {
        if (!isPolygonZone) return false
        var inside = false
        val n = polygonPoints.size
        var j = n - 1
        for (i in 0 until n) {
            val yi = polygonPoints[i].latitude
            val xi = polygonPoints[i].longitude
            val yj = polygonPoints[j].latitude
            val xj = polygonPoints[j].longitude
            val intersects = ((yi > lat) != (yj > lat)) &&
                (lng < (xj - xi) * (lat - yi) / ((yj - yi).takeIf { it != 0.0 } ?: 1e-12) + xi)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    /** Exact WGS-84 distance in metres from the reference center (average of all corners for an outline). */
    fun distanceFromCenterMeters(lat: Double, lng: Double): Float {
        val center = effectiveCenter() ?: return Float.MAX_VALUE
        val res = FloatArray(1)
        Location.distanceBetween(lat, lng, center.first, center.second, res)
        return res[0]
    }

    /**
     * Exact distance in metres:
     * - Polygon zone: 0f if inside the building outline, otherwise shortest distance to any edge.
     * - Circle zone: WGS-84 distance from the center pin.
     */
    fun distanceToBoundaryMeters(lat: Double, lng: Double): Float {
        if (isPolygonZone) {
            if (containsPoint(lat, lng)) return 0f
            val metersPerDegLat = 111_320.0
            val metersPerDegLng = 111_320.0 * cos(Math.toRadians(lat)).coerceAtLeast(0.01)
            var minDist = Double.MAX_VALUE
            val n = polygonPoints.size
            for (i in 0 until n) {
                val a = polygonPoints[i]
                val b = polygonPoints[(i + 1) % n]
                val ax = (a.longitude - lng) * metersPerDegLng
                val ay = (a.latitude - lat) * metersPerDegLat
                val bx = (b.longitude - lng) * metersPerDegLng
                val by = (b.latitude - lat) * metersPerDegLat
                val dx = bx - ax
                val dy = by - ay
                val lenSq = dx * dx + dy * dy
                val t = if (lenSq > 1e-9) {
                    ((-ax * dx - ay * dy) / lenSq).coerceIn(0.0, 1.0)
                } else 0.0
                val projX = ax + t * dx
                val projY = ay + t * dy
                val d = hypot(projX, projY)
                if (d < minDist) minDist = d
            }
            return minDist.toFloat()
        }
        if (latitude != null && longitude != null) {
            val res = FloatArray(1)
            Location.distanceBetween(lat, lng, latitude, longitude, res)
            return res[0]
        }
        return Float.MAX_VALUE
    }
}

data class AppStateConfig(
    val zones: List<GeoZone> = defaultZones(),
    val outsideMode: TargetRingerMode = TargetRingerMode.RING,
    val exitDebounceScans: Int = 2,
    val monitoringEnabled: Boolean = false,
    val vibrateOnModeSwitch: Boolean = true,
    val activeZoneId: String? = null,
    val activeZoneLabel: String = "Outside All Zones",
    val lastStatusDetail: String = "Ready to check",
    val activityLog: List<ActivityLogEntry> = emptyList(),
    val nearestZoneName: String? = null,
    val nearestZoneDistanceMeters: Int? = null,
    val lastGpsAccuracyMeters: Int? = null,
    val zoneDistancesMeters: Map<String, Int> = emptyMap(),
    val isRefreshingLocation: Boolean = false,
    val snoozeUntilMs: Long = 0L
) {
    val hasAnyConfiguredZone: Boolean
        get() = zones.any { it.enabled && it.isConfigured }

    companion object {
        fun defaultZones(): List<GeoZone> = emptyList()
    }
}
