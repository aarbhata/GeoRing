package com.georinger.app.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.media.AudioManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.georinger.app.R
import com.georinger.app.audio.RingerModeController
import com.georinger.app.data.GeoRingerStore
import com.georinger.app.data.GeoZone
import com.georinger.app.location.DeviceLocationHelper
import com.georinger.app.location.WifiBssidScanner
import com.georinger.app.ui.GeoThemeManager
import com.georinger.app.ui.MainActivity
import com.georinger.app.widget.GeoRingWidgetProvider
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sqrt

class ZoneMonitorService : Service() {

    private data class TimedFix(
        val lat: Double,
        val lng: Double,
        val accuracy: Float,
        val speed: Float,
        val timeMs: Long
    )

    private data class SmoothedFix(
        val lat: Double,
        val lng: Double,
        val accuracy: Float,
        val maxSpeed: Float
    )

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val evalMutex = Mutex()
    private var monitorJob: Job? = null

    private lateinit var store: GeoRingerStore
    private lateinit var wifiScanner: WifiBssidScanner
    private lateinit var ringerController: RingerModeController
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var sensorManager: SensorManager? = null

    private val recentFixes = ArrayDeque<TimedFix>()

    @Volatile
    private var latestLocation: Location? = null
    @Volatile
    private var lastLocationCallbackTimeMs: Long = 0L
    @Volatile
    private var locationUpdatesRegistered = false

    // Lightweight motion detection so stationary indoor GPS drift never triggers false exits
    @Volatile
    private var hasMotionSensor = false
    @Volatile
    private var motionListenerRegistered = false
    @Volatile
    private var lastMotionDetectedMs: Long = 0L
    private var lastAccelMag: Float = 9.81f

    private var consecutiveOutsideScans = 0
    private var lastOutsideDistanceMeters: Float? = null
    private var lastZoneTransitionMs: Long = 0L
    private var locationOffNotified = false
    private var wifiOffNotified = false
    private var lastWifiTriggerMs = 0L


    private val ringerModeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.RINGER_MODE_CHANGED_ACTION) {
                GeoRingWidgetProvider.updateAllWidgets(context)
            }
        }
    }
    private var ringerReceiverRegistered = false

    private val motionListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]
            val mag = sqrt(x * x + y * y + z * z)
            val moving = if (event.sensor.type == Sensor.TYPE_LINEAR_ACCELERATION) {
                mag >= LINEAR_ACCEL_MOTION_THRESHOLD
            } else {
                val delta = abs(mag - lastAccelMag)
                lastAccelMag = mag
                delta >= RAW_ACCEL_DELTA_THRESHOLD
            }
            if (moving) {
                lastMotionDetectedMs = System.currentTimeMillis()
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val fresh = result.lastLocation ?: return
            latestLocation = fresh
            lastLocationCallbackTimeMs = System.currentTimeMillis()
            if (fresh.hasSpeed() && fresh.speed >= GPS_WALKING_SPEED_MPS) {
                lastMotionDetectedMs = System.currentTimeMillis()
            }
            if (store.config.value.monitoringEnabled) {
                serviceScope.launch {
                    evaluateAllZones(fresh, forceFresh = false)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        store = GeoRingerStore.getInstance(this)
        wifiScanner = WifiBssidScanner(this)
        ringerController = RingerModeController(this)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        lastMotionDetectedMs = System.currentTimeMillis()
        createNotificationChannels()
        runCatching {
            ContextCompat.registerReceiver(
                this,
                ringerModeReceiver,
                IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            ringerReceiverRegistered = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START_MONITORING

        if (action == ACTION_STOP) {
            stopMonitoringAndSelf()
            return START_NOT_STICKY
        }

        startForegroundCompat(buildMonitorNotification("Monitoring your saved zones..."))
        GeoRingTileService.requestSync(this)

        when (action) {
            ACTION_SNOOZE_30M -> {
                applySnooze(30 * 60_000L, "30 min")
                startRealtimeMonitoring()
            }
            ACTION_SNOOZE_1H -> {
                applySnooze(60 * 60_000L, "1 hour")
                startRealtimeMonitoring()
            }
            ACTION_SNOOZE_CUSTOM -> {
                val mins = (intent?.getIntExtra(EXTRA_SNOOZE_MINUTES, 30) ?: 30).coerceIn(15, 1440)
                val label = when {
                    mins < 60 -> "$mins min"
                    mins % 60 == 0 -> if (mins == 60) "1 hr" else "${mins / 60} hrs"
                    else -> "${mins / 60}h ${mins % 60}m"
                }
                applySnooze(mins * 60_000L, label)
                startRealtimeMonitoring()
            }
            ACTION_RESUME_SNOOZE -> {
                serviceScope.launch {
                    resumeFromSnooze(manual = true)
                    if (store.config.value.monitoringEnabled) {
                        startRealtimeMonitoring()
                    }
                }
            }
            ACTION_CHECK_ONCE -> {
                serviceScope.launch {
                    store.update {
                        it.copy(
                            isRefreshingLocation = true,
                            lastStatusDetail = "Refreshing GPS position..."
                        )
                    }
                    try {
                        evaluateAllZones(null, forceFresh = true)
                    } finally {
                        store.update { it.copy(isRefreshingLocation = false) }
                    }
                    if (!store.config.value.monitoringEnabled) {
                        stopMonitoringAndSelf()
                    } else if (monitorJob == null || monitorJob?.isActive == false) {
                        startRealtimeMonitoring()
                    }
                }
            }
            else -> {
                startRealtimeMonitoring()
            }
        }

        return START_STICKY
    }

    private fun applySnooze(durationMs: Long, label: String) {
        val cfg = store.config.value
        val untilMs = System.currentTimeMillis() + durationMs
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.getDefault())
        val untilStr = timeFmt.format(Date(untilMs))
        val mins = (durationMs / 60_000L).toInt()

        // Immediately switch to outsideMode (Ring) so urgent calls/deliveries come through
        ringerController.applyMode(cfg.outsideMode, cfg.vibrateOnModeSwitch)
        store.update {
            it.copy(
                snoozeUntilMs = untilMs,
                activeZoneId = null,
                activeZoneLabel = "Snoozed ($label)",
                lastStatusDetail = "Paused for ${mins}m (until $untilStr)"
            )
        }
        store.appendLog("Snoozed for $label (until $untilStr) → ${cfg.outsideMode.label}", cfg.outsideMode)
        updateMonitorNotification("Snoozed • ${mins}m left (until $untilStr)", isSnoozed = true)
        GeoRingTileService.requestSync(this)
    }

    private suspend fun resumeFromSnooze(manual: Boolean) {
        val wasSnoozed = store.config.value.snoozeUntilMs > 0L
        store.update {
            it.copy(
                snoozeUntilMs = 0L,
                lastStatusDetail = "Resuming auto mode..."
            )
        }
        if (wasSnoozed) {
            val msg = if (manual) "Snooze cancelled — resumed auto mode" else "Snooze ended — resumed auto mode"
            store.appendLog(msg)
        }
        GeoRingTileService.requestSync(this)
        evaluateAllZones(null, forceFresh = true)
    }

    private fun startMotionSensor() {
        if (motionListenerRegistered) return
        val sm = sensorManager ?: return
        val sensor = sm.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
            ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            ?: return
        hasMotionSensor = true
        runCatching {
            sm.registerListener(motionListener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
            motionListenerRegistered = true
        }
    }

    private fun stopMotionSensor() {
        if (!motionListenerRegistered) return
        runCatching {
            sensorManager?.unregisterListener(motionListener)
        }
        motionListenerRegistered = false
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        if (locationUpdatesRegistered) return
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, FAST_UPDATE_INTERVAL_MS)
            .setMinUpdateIntervalMillis(MIN_UPDATE_INTERVAL_MS)
            .setMaxUpdateDelayMillis(MAX_UPDATE_DELAY_MS)
            .setWaitForAccurateLocation(false)
            .build()

        runCatching {
            fusedLocationClient.requestLocationUpdates(
                request,
                locationCallback,
                Looper.getMainLooper()
            )
            locationUpdatesRegistered = true
        }
    }

    private fun stopLocationUpdates() {
        if (!locationUpdatesRegistered) return
        runCatching {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        }
        locationUpdatesRegistered = false
    }

    private fun startRealtimeMonitoring() {
        startMotionSensor()
        startLocationUpdates()
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            evaluateAllZones(latestLocation, forceFresh = false)
            while (isActive) {
                delay(WATCHDOG_INTERVAL_MS)
                val cfg = store.config.value
                if (!cfg.monitoringEnabled) {
                    stopMonitoringAndSelf()
                    break
                }
                val sinceCallback = System.currentTimeMillis() - lastLocationCallbackTimeMs
                if (!DeviceLocationHelper.isDeviceLocationEnabled(this@ZoneMonitorService) ||
                    sinceCallback >= WATCHDOG_INTERVAL_MS ||
                    cfg.zones.any { it.enabled && it.isWifiConfigured }
                ) {
                    evaluateAllZones(latestLocation, forceFresh = false)
                }
            }
        }
    }

    private fun addAndSmoothFix(raw: Location, forceReset: Boolean): SmoothedFix {
        val now = System.currentTimeMillis()
        val speed = if (raw.hasSpeed()) raw.speed else 0f
        if (forceReset) {
            recentFixes.clear()
        }

        // Prune stale fixes older than SMOOTH_WINDOW_MS
        while (recentFixes.isNotEmpty() && now - recentFixes.first().timeMs > SMOOTH_WINDOW_MS) {
            recentFixes.removeFirst()
        }

        // Ignore extreme outlier fixes (> 65m accuracy) if we already have sharper recent fixes
        val isSevereOutlier = !forceReset && raw.accuracy > MAX_SMOOTH_ACCEPT_ACCURACY_M && recentFixes.isNotEmpty()
        if (!isSevereOutlier) {
            recentFixes.addLast(
                TimedFix(
                    lat = raw.latitude,
                    lng = raw.longitude,
                    accuracy = raw.accuracy.coerceAtLeast(3f),
                    speed = speed,
                    timeMs = now
                )
            )
            while (recentFixes.size > MAX_SMOOTH_SAMPLES) {
                recentFixes.removeFirst()
            }
        }

        if (recentFixes.isEmpty()) {
            return SmoothedFix(raw.latitude, raw.longitude, raw.accuracy, speed)
        }

        // Inverse-variance (1 / accuracy^2) weighted average so tight fixes dominate noisy ones
        var sumW = 0.0
        var sumLat = 0.0
        var sumLng = 0.0
        var bestAcc = Float.MAX_VALUE
        var maxSpd = 0f

        for (fix in recentFixes) {
            val acc = max(fix.accuracy, 4f).toDouble()
            val w = 1.0 / (acc * acc)
            sumW += w
            sumLat += fix.lat * w
            sumLng += fix.lng * w
            if (fix.accuracy < bestAcc) bestAcc = fix.accuracy
            if (fix.speed > maxSpd) maxSpd = fix.speed
        }

        return SmoothedFix(
            lat = sumLat / sumW,
            lng = sumLng / sumW,
            accuracy = bestAcc,
            maxSpeed = maxSpd
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun evaluateAllZones(
        callbackLocation: Location?,
        forceFresh: Boolean = false
    ) = evalMutex.withLock {
        val cfg = store.config.value
        val evalNow = System.currentTimeMillis()
        if (cfg.snoozeUntilMs > 0L && !forceFresh) {
            if (evalNow < cfg.snoozeUntilMs) {
                val minsLeft = max(1L, ((cfg.snoozeUntilMs - evalNow) + 59_999L) / 60_000L)
                val untilStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(cfg.snoozeUntilMs))
                val snoozeMsg = "Snoozed • ${minsLeft}m left (until $untilStr)"
                store.update { it.copy(lastStatusDetail = snoozeMsg) }
                updateMonitorNotification(snoozeMsg, isSnoozed = true)
                return@withLock
            } else {
                // Snooze timer expired naturally — resume normal automatic switching
                store.update { it.copy(snoozeUntilMs = 0L) }
                store.appendLog("Snooze ended — resumed auto mode")
                GeoRingTileService.requestSync(this)
            }
        } else if (cfg.snoozeUntilMs > 0L && forceFresh) {
            // Manual Refresh clears snooze only if already expired
            if (evalNow >= cfg.snoozeUntilMs) {
                store.update { it.copy(snoozeUntilMs = 0L) }
            } else {
                val minsLeft = max(1L, ((cfg.snoozeUntilMs - evalNow) + 59_999L) / 60_000L)
                val untilStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(cfg.snoozeUntilMs))
                val snoozeMsg = "Snoozed • ${minsLeft}m left (until $untilStr)"
                store.update { it.copy(lastStatusDetail = snoozeMsg) }
                updateMonitorNotification(snoozeMsg, isSnoozed = true)
                return@withLock
            }
        }
        val activeZones = cfg.zones.filter { it.enabled && it.isConfigured }
        val gpsZones = cfg.zones.filter { it.isGpsConfigured }
        if (activeZones.isEmpty() && !(forceFresh && gpsZones.isNotEmpty())) {
            if (forceFresh) {
                store.update { it.copy(lastStatusDetail = "Add a saved location first") }
            }
            return@withLock
        }

        if (!DeviceLocationHelper.isDeviceLocationEnabled(this)) {
            if (!locationOffNotified) {
                locationOffNotified = true
                showLocationOffAlert()
                store.appendLog("Device location is turned off — waiting for location to be enabled")
            }
            val previouslyActiveZone = cfg.zones.find { it.id == cfg.activeZoneId }
            val statusMsg = if (previouslyActiveZone != null && previouslyActiveZone.jammerSafeHold) {
                "Location is off — holding ${previouslyActiveZone.targetMode.label}"
            } else {
                "Device location is turned off"
            }
            store.update { it.copy(lastStatusDetail = statusMsg) }
            updateMonitorNotification(statusMsg)
            return@withLock
        } else if (locationOffNotified) {
            locationOffNotified = false
            clearLocationOffAlert()
            startLocationUpdates()
        }

        val now = System.currentTimeMillis()
        if (activeZones.any { it.isWifiConfigured }) {
            if (!wifiScanner.isWifiEnabled()) {
                if (!wifiOffNotified) {
                    wifiOffNotified = true
                    showWifiOffAlert()
                }
            } else {
                if (wifiOffNotified) {
                    wifiOffNotified = false
                    clearWifiOffAlert()
                }
                if (now - lastWifiTriggerMs >= WIFI_RESCAN_COOLDOWN_MS) {
                    lastWifiTriggerMs = now
                    wifiScanner.triggerScan()
                }
            }
        } else if (wifiOffNotified) {
            wifiOffNotified = false
            clearWifiOffAlert()
        }

        val rawLocation: Location? = if (forceFresh) {
            runCatching {
                val cts = CancellationTokenSource()
                try {
                    withTimeoutOrNull(MANUAL_REFRESH_TIMEOUT_MS) {
                        fusedLocationClient.getCurrentLocation(
                            Priority.PRIORITY_HIGH_ACCURACY,
                            cts.token
                        ).await()
                    }
                } finally {
                    cts.cancel()
                }
            }.getOrNull()?.also { fresh ->
                latestLocation = fresh
                lastLocationCallbackTimeMs = System.currentTimeMillis()
            } ?: latestLocation ?: runCatching {
                fusedLocationClient.lastLocation.await()
            }.getOrNull()
        } else {
            callbackLocation ?: latestLocation?.takeIf {
                (System.currentTimeMillis() - lastLocationCallbackTimeMs) <= MAX_FIX_AGE_MS
            } ?: runCatching {
                withTimeoutOrNull(QUICK_FIX_TIMEOUT_MS) {
                    fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null).await()
                } ?: fusedLocationClient.lastLocation.await()
            }.getOrNull()
        }

        val smoothedFix = rawLocation?.let { addAndSmoothFix(it, forceReset = forceFresh) }

        // Compute exact WGS-84 geodesic distance in metres from every GPS reference zone
        val computedDistances = mutableMapOf<String, Int>()
        var nearestZone: GeoZone? = null
        var nearestDistMeters: Int? = null
        if (smoothedFix != null) {
            for (z in gpsZones) {
                val d = z.distanceFromCenterMeters(
                    smoothedFix.lat,
                    smoothedFix.lng
                ).roundToInt().coerceAtLeast(0)
                computedDistances[z.id] = d
                if (nearestDistMeters == null || d < nearestDistMeters) {
                    nearestDistMeters = d
                    nearestZone = z
                }
            }
            store.update {
                it.copy(
                    zoneDistancesMeters = computedDistances,
                    nearestZoneName = nearestZone?.name,
                    nearestZoneDistanceMeters = nearestDistMeters,
                    lastGpsAccuracyMeters = smoothedFix.accuracy.roundToInt()
                )
            }
        }

        if (activeZones.isEmpty()) {
            val detail = if (nearestZone != null && nearestDistMeters != null) {
                "${nearestDistMeters} m from ${nearestZone.name}"
            } else {
                "No enabled zones"
            }
            store.update { it.copy(lastStatusDetail = detail) }
            return@withLock
        }

        val hasConfidentGps = smoothedFix != null && smoothedFix.accuracy <= MAX_CONFIDENT_ACCURACY_M
        val hasExitGradeGps = smoothedFix != null && smoothedFix.accuracy <= MAX_EXIT_ACCURACY_M
        val hasRecentMotion = !hasMotionSensor ||
            (now - lastMotionDetectedMs <= STATIONARY_HOLD_WINDOW_MS) ||
            (smoothedFix != null && smoothedFix.maxSpeed >= GPS_WALKING_SPEED_MPS)

        data class ZoneMatch(val zone: GeoZone, val reason: String)
        val matchedZones = mutableListOf<ZoneMatch>()

        for (zone in activeZones) {
            if (zone.isWifiConfigured) {
                val wifiMatch = wifiScanner.evaluateBuildingPresence(zone.bssids, zone.rssiThresholdDbm)
                if (wifiMatch.isInsideBuilding) {
                    matchedZones.add(
                        ZoneMatch(
                            zone,
                            "${wifiMatch.matchedBssids.size} Wi-Fi APs (${wifiMatch.strongestMatchedRssi ?: "--"} dBm)"
                        )
                    )
                    continue
                }
            }

            if (zone.isGpsConfigured && smoothedFix != null) {
                val isCurrentlyInThisZone = cfg.activeZoneId == zone.id
                if (zone.isPolygonZone) {
                    val insideOutline = zone.containsPoint(smoothedFix.lat, smoothedFix.lng)
                    val distToEdge = if (insideOutline) 0f else zone.distanceToBoundaryMeters(smoothedFix.lat, smoothedFix.lng)
                    val adaptiveBuffer = (smoothedFix.accuracy * 0.45f).coerceIn(ADAPTIVE_HYSTERESIS_MIN_M, ADAPTIVE_POLY_HYSTERESIS_MAX_M)
                    val shouldMatchPoly = if (isCurrentlyInThisZone && !forceFresh) {
                        insideOutline || distToEdge <= adaptiveBuffer
                    } else {
                        (forceFresh || hasConfidentGps) && (insideOutline || distToEdge <= 2f)
                    }
                    if (shouldMatchPoly) {
                        val centerDist = zone.distanceFromCenterMeters(smoothedFix.lat, smoothedFix.lng).roundToInt()
                        val reasonText = "GPS $centerDist m (±${smoothedFix.accuracy.roundToInt()} m)"
                        matchedZones.add(ZoneMatch(zone, reasonText))
                    }
                } else {
                    val dist = zone.distanceToBoundaryMeters(smoothedFix.lat, smoothedFix.lng)
                    // Adaptive hysteresis: tight buffer (~6-8m) on small zones with strong GPS, expanding smoothly when noisy
                    val adaptiveBuffer = (zone.triggerRadiusMeters * 0.25f + smoothedFix.accuracy * 0.45f)
                        .coerceIn(ADAPTIVE_HYSTERESIS_MIN_M, ADAPTIVE_HYSTERESIS_MAX_M)
                    val effectiveRadius = if (isCurrentlyInThisZone && !forceFresh) {
                        zone.triggerRadiusMeters + adaptiveBuffer
                    } else {
                        zone.triggerRadiusMeters
                    }

                    val canEnter = forceFresh || hasConfidentGps || dist <= (zone.triggerRadiusMeters * 0.6f)
                    val shouldMatchGps = if (!zone.isWifiConfigured) {
                        if (isCurrentlyInThisZone) {
                            dist <= effectiveRadius
                        } else {
                            canEnter && dist <= effectiveRadius
                        }
                    } else {
                        if (isCurrentlyInThisZone) {
                            dist <= effectiveRadius
                        } else {
                            hasConfidentGps && dist <= (zone.triggerRadiusMeters * 0.8f)
                        }
                    }

                    if (shouldMatchGps) {
                        matchedZones.add(
                            ZoneMatch(zone, "GPS ${dist.roundToInt()} m (±${smoothedFix.accuracy.roundToInt()} m)")
                        )
                    }
                }
            }
        }

        val winningMatch = matchedZones.maxByOrNull { it.zone.targetMode.priority }

        if (winningMatch != null) {
            consecutiveOutsideScans = 0
            lastOutsideDistanceMeters = null
            val zone = winningMatch.zone
            val isNewZone = cfg.activeZoneId != zone.id
            val changed = if (isNewZone || forceFresh) {
                ringerController.applyMode(zone.targetMode, cfg.vibrateOnModeSwitch)
            } else {
                false
            }
            if (changed || isNewZone) {
                lastZoneTransitionMs = now
                store.appendLog("Entered ${zone.name} (${winningMatch.reason}) → ${zone.targetMode.label}", zone.targetMode)
            }
            store.update {
                it.copy(
                    activeZoneId = zone.id,
                    activeZoneLabel = zone.name,
                    lastStatusDetail = "${zone.targetMode.label} • ${winningMatch.reason}"
                )
            }
            updateMonitorNotification("${zone.name} • ${zone.targetMode.label}")
            return@withLock
        }

        // --- Outside all zones candidate: apply anti-jitter guards before exiting ---
        val previouslyActiveZone = cfg.zones.find { it.id == cfg.activeZoneId }
        if (previouslyActiveZone != null && !forceFresh) {
            // Guard 1: Weak or noisy GPS fix must NEVER kick you out of an active zone
            if (!hasExitGradeGps) {
                val holdText = if (previouslyActiveZone.jammerSafeHold) {
                    "Weak GPS — holding ${previouslyActiveZone.targetMode.label}"
                } else {
                    "GPS accuracy low (±${smoothedFix?.accuracy?.roundToInt() ?: "--"} m) — holding ${previouslyActiveZone.targetMode.label}"
                }
                store.update { it.copy(lastStatusDetail = holdText) }
                updateMonitorNotification("${previouslyActiveZone.name} • ${previouslyActiveZone.targetMode.label}")
                return@withLock
            }

            // Guard 2: Anti-flap cooldown right after entering a zone
            if (now - lastZoneTransitionMs < ANTI_FLAP_COOLDOWN_MS) {
                return@withLock
            }

            // Guard 3: Stationary guard — if phone hasn't physically moved, ignore indoor GPS drift
            if (!hasRecentMotion && smoothedFix != null && previouslyActiveZone.isGpsConfigured) {
                val distFromPrev = previouslyActiveZone.distanceToBoundaryMeters(
                    smoothedFix.lat,
                    smoothedFix.lng
                )
                val hardEscapeThreshold = if (previouslyActiveZone.isPolygonZone) {
                    ADAPTIVE_POLY_HYSTERESIS_MAX_M + STATIONARY_EXTRA_BUFFER_M
                } else {
                    previouslyActiveZone.triggerRadiusMeters + ADAPTIVE_HYSTERESIS_MAX_M + STATIONARY_EXTRA_BUFFER_M
                }
                if (distFromPrev < hardEscapeThreshold || smoothedFix.accuracy > 20f) {
                    consecutiveOutsideScans = 0
                    lastOutsideDistanceMeters = null
                    val holdText = "${previouslyActiveZone.targetMode.label} • Stationary lock (${distFromPrev.roundToInt()} m)"
                    store.update { it.copy(lastStatusDetail = holdText) }
                    return@withLock
                }
            }
        }

        val currentPrevDist = if (previouslyActiveZone != null && smoothedFix != null && previouslyActiveZone.isGpsConfigured) {
            previouslyActiveZone.distanceToBoundaryMeters(smoothedFix.lat, smoothedFix.lng)
        } else null
        val isMovingOutward = currentPrevDist != null &&
            lastOutsideDistanceMeters != null &&
            currentPrevDist > lastOutsideDistanceMeters!! + 1.5f
        val isActivelyWalkingAway = hasRecentMotion && hasExitGradeGps &&
            ((smoothedFix?.maxSpeed ?: 0f) >= GPS_WALKING_SPEED_MPS || isMovingOutward)
        lastOutsideDistanceMeters = currentPrevDist

        val requiredExitScans = if (isActivelyWalkingAway) {
            FAST_WALK_EXIT_SCANS
        } else {
            max(EXIT_CONFIRM_SCANS, cfg.exitDebounceScans)
        }
        consecutiveOutsideScans = if (forceFresh) requiredExitScans else consecutiveOutsideScans + 1

        if (consecutiveOutsideScans >= requiredExitScans) {
            val wasInsideZone = cfg.activeZoneId != null
            val changed = if (wasInsideZone) {
                ringerController.applyMode(cfg.outsideMode, cfg.vibrateOnModeSwitch)
            } else {
                false
            }
            val detail = when {
                nearestZone != null && nearestDistMeters != null && smoothedFix != null ->
                    "${nearestDistMeters} m from ${nearestZone.name} • GPS ±${smoothedFix.accuracy.roundToInt()} m"
                smoothedFix != null ->
                    "Outside saved zones • GPS ±${smoothedFix.accuracy.roundToInt()} m"
                else ->
                    "Outside saved zones"
            }
            if (wasInsideZone) {
                lastZoneTransitionMs = now
                val leftName = previouslyActiveZone?.name
                val exitLog = if (leftName != null) {
                    "Left $leftName → ${cfg.outsideMode.label}"
                } else {
                    "Outside all zones → ${cfg.outsideMode.label}"
                }
                store.appendLog(exitLog, cfg.outsideMode)
            }
            store.update {
                it.copy(
                    activeZoneId = null,
                    activeZoneLabel = "Outside All Zones",
                    lastStatusDetail = detail
                )
            }
            updateMonitorNotification("Outside all zones • ${cfg.outsideMode.label}")
        } else {
            val pendingText = "Confirming exit ($consecutiveOutsideScans/$requiredExitScans)"
            store.update { it.copy(lastStatusDetail = pendingText) }
            updateMonitorNotification(pendingText)
        }
    }

    private fun showLocationOffAlert() {
        val locationIntent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        val pendingIntent = PendingIntent.getActivity(
            this,
            10,
            locationIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_qs_georing)
            .setColor(Color.parseColor(GeoThemeManager.load(this).hex))
            .setContentTitle("Device Location Is Turned Off")
            .setContentText("GeoRing needs Location turned on to switch ringer modes automatically.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(
                android.R.drawable.ic_menu_mylocation,
                "Turn On Location",
                pendingIntent
            )
            .build()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(ALERT_NOTIFICATION_ID, notification)
    }

    private fun clearLocationOffAlert() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(ALERT_NOTIFICATION_ID)
    }

    private fun showWifiOffAlert() {
        val wifiIntent = Intent(Settings.ACTION_WIFI_SETTINGS)
        val pendingIntent = PendingIntent.getActivity(
            this,
            11,
            wifiIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_qs_georing)
            .setColor(Color.parseColor(GeoThemeManager.load(this).hex))
            .setContentTitle("Turn On Wi-Fi for Better Indoor Accuracy")
            .setContentText("A saved zone uses Passive Wi-Fi Boost. Switch Wi-Fi ON (no connection needed) to scan nearby routers.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(
                android.R.drawable.ic_menu_manage,
                "Turn On Wi-Fi",
                pendingIntent
            )
            .build()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(WIFI_ALERT_NOTIFICATION_ID, notification)
    }

    private fun clearWifiOffAlert() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(WIFI_ALERT_NOTIFICATION_ID)
    }

    private fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val results = FloatArray(1)
        Location.distanceBetween(lat1, lon1, lat2, lon2, results)
        return results[0]
    }

    private fun stopMonitoringAndSelf() {
        monitorJob?.cancel()
        stopMotionSensor()
        stopLocationUpdates()
        clearLocationOffAlert()
        clearWifiOffAlert()
        wifiOffNotified = false
        GeoRingTileService.requestSync(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateMonitorNotification(statusText: String, isSnoozed: Boolean = false) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildMonitorNotification(statusText, isSnoozed))
    }

    private fun serviceActionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, ZoneMonitorService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildMonitorNotification(contentText: String, isSnoozed: Boolean = false): Notification {
        val launchIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_qs_georing)
            .setColor(Color.parseColor(GeoThemeManager.load(this).hex))
            .setContentTitle(if (isSnoozed) "GeoRing Snoozed" else "GeoRing Active")
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)

        if (isSnoozed) {
            builder.addAction(
                android.R.drawable.ic_media_play,
                "Resume Now",
                serviceActionPendingIntent(ACTION_RESUME_SNOOZE, 303)
            )
        } else {
            builder.addAction(
                android.R.drawable.ic_media_pause,
                "Pause 30m",
                serviceActionPendingIntent(ACTION_SNOOZE_30M, 301)
            )
            builder.addAction(
                android.R.drawable.ic_media_pause,
                "Pause 1h",
                serviceActionPendingIntent(ACTION_SNOOZE_1H, 302)
            )
        }
        return builder.build()
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val monitorChannel = NotificationChannel(
            CHANNEL_ID,
            "GeoRing Background Monitor",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps location-based ringer automation active in the background."
            setShowBadge(false)
        }
        val alertChannel = NotificationChannel(
            ALERT_CHANNEL_ID,
            "GeoRing Location Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifies you when device location is turned off."
        }
        nm.createNotificationChannel(monitorChannel)
        nm.createNotificationChannel(alertChannel)
    }

    override fun onDestroy() {
        if (ringerReceiverRegistered) {
            runCatching { unregisterReceiver(ringerModeReceiver) }
            ringerReceiverRegistered = false
        }
        stopMotionSensor()
        stopLocationUpdates()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START_MONITORING = "com.georinger.app.START_MONITORING"
        const val ACTION_ENTERED_GEOFENCE = "com.georinger.app.ENTERED_GEOFENCE"
        const val ACTION_EXITED_GEOFENCE = "com.georinger.app.EXITED_GEOFENCE"
        const val ACTION_CHECK_ONCE = "com.georinger.app.CHECK_ONCE"
        const val ACTION_STOP = "com.georinger.app.STOP"
        const val ACTION_SNOOZE_30M = "com.georinger.app.SNOOZE_30M"
        const val ACTION_SNOOZE_1H = "com.georinger.app.SNOOZE_1H"
        const val ACTION_SNOOZE_CUSTOM = "com.georinger.app.SNOOZE_CUSTOM"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
        const val ACTION_RESUME_SNOOZE = "com.georinger.app.RESUME_SNOOZE"

        private const val CHANNEL_ID = "georinger_monitor_channel"
        private const val ALERT_CHANNEL_ID = "georinger_alert_channel"
        private const val NOTIFICATION_ID = 5201
        private const val ALERT_NOTIFICATION_ID = 5202
        private const val WIFI_ALERT_NOTIFICATION_ID = 5203

        // Fast continuous GPS stream + stability filters
        private const val FAST_UPDATE_INTERVAL_MS = 1_500L
        private const val MIN_UPDATE_INTERVAL_MS = 1_000L
        private const val MAX_UPDATE_DELAY_MS = 2_000L
        private const val WATCHDOG_INTERVAL_MS = 3_000L
        private const val MAX_FIX_AGE_MS = 4_000L
        private const val QUICK_FIX_TIMEOUT_MS = 2_000L
        private const val MANUAL_REFRESH_TIMEOUT_MS = 4_500L
        private const val WIFI_RESCAN_COOLDOWN_MS = 8_000L

        // Accuracy & anti-jitter parameters
        private const val MAX_CONFIDENT_ACCURACY_M = 40f
        private const val MAX_EXIT_ACCURACY_M = 35f
        private const val MAX_SMOOTH_ACCEPT_ACCURACY_M = 65f
        private const val MAX_SMOOTH_SAMPLES = 4
        private const val SMOOTH_WINDOW_MS = 10_000L
        private const val ADAPTIVE_HYSTERESIS_MIN_M = 6f
        private const val ADAPTIVE_HYSTERESIS_MAX_M = 18f
        private const val ADAPTIVE_POLY_HYSTERESIS_MAX_M = 16f
        private const val STATIONARY_EXTRA_BUFFER_M = 28f
        private const val STATIONARY_HOLD_WINDOW_MS = 20_000L
        private const val LINEAR_ACCEL_MOTION_THRESHOLD = 0.85f
        private const val RAW_ACCEL_DELTA_THRESHOLD = 1.05f
        private const val GPS_WALKING_SPEED_MPS = 0.75f
        private const val FAST_WALK_EXIT_SCANS = 2
        private const val EXIT_CONFIRM_SCANS = 3
        private const val ANTI_FLAP_COOLDOWN_MS = 8_000L

        fun start(context: Context, action: String = ACTION_START_MONITORING) {
            val intent = Intent(context, ZoneMonitorService::class.java).apply {
                this.action = action
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun startSnooze(context: Context, durationMinutes: Int) {
            val intent = Intent(context, ZoneMonitorService::class.java).apply {
                this.action = ACTION_SNOOZE_CUSTOM
                putExtra(EXTRA_SNOOZE_MINUTES, durationMinutes)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, ZoneMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
