package com.georinger.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.georinger.app.R
import com.georinger.app.audio.RingerModeController
import com.georinger.app.data.GeoRingerStore
import com.georinger.app.data.TargetRingerMode
import com.georinger.app.location.GeofenceManager
import com.georinger.app.service.GeoRingTileService
import com.georinger.app.service.ZoneMonitorService
import com.georinger.app.ui.AppAccentTheme
import com.georinger.app.ui.GeoThemeManager
import com.georinger.app.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class GeoRingWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_WIDGET_TOGGLE_PAUSE -> handleTogglePause(context)
            ACTION_WIDGET_TOGGLE_VIBRATE -> handleToggleVibrate(context)
            ACTION_WIDGET_RESET -> handleReset(context)
        }
    }

    private fun handleTogglePause(context: Context) {
        val appContext = context.applicationContext
        val store = GeoRingerStore.getInstance(appContext)
        val cfg = store.config.value
        val now = System.currentTimeMillis()
        val isSnoozed = cfg.snoozeUntilMs > now
        val isEffectivelyPaused = !cfg.monitoringEnabled || isSnoozed

        if (isEffectivelyPaused) {
            // Resume monitoring (and clear any snooze)
            store.update {
                it.copy(
                    monitoringEnabled = true,
                    snoozeUntilMs = 0L,
                    lastStatusDetail = "Resumed from widget"
                )
            }
            store.appendLog("GeoRing resumed (Widget)")
            ZoneMonitorService.start(appContext, ZoneMonitorService.ACTION_START_MONITORING)
            val zonesSnapshot = store.config.value.zones
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { GeofenceManager(appContext).registerZones(zonesSnapshot) }
            }
        } else {
            // Pure Pause (no 1-hour snooze; user opens app for timed snoozes)
            store.update {
                it.copy(
                    monitoringEnabled = false,
                    snoozeUntilMs = 0L,
                    lastStatusDetail = "Paused from widget"
                )
            }
            store.appendLog("GeoRing paused (Widget)")
            ZoneMonitorService.stop(appContext)
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { GeofenceManager(appContext).unregisterAll() }
            }
        }
        GeoRingTileService.requestSync(appContext)
        updateAllWidgets(appContext)
    }

    private fun handleToggleVibrate(context: Context) {
        val appContext = context.applicationContext
        val store = GeoRingerStore.getInstance(appContext)
        val next = !store.config.value.vibrateOnModeSwitch
        store.update { it.copy(vibrateOnModeSwitch = next) }
        store.appendLog(
            if (next) "Switch vibration enabled (Widget)" else "Switch vibration disabled (Widget)"
        )
        if (next) {
            RingerModeController(appContext).playSwitchConfirmationHaptic(respectCooldown = false)
        }
        updateAllWidgets(appContext)
    }

    private fun handleReset(context: Context) {
        val appContext = context.applicationContext
        val store = GeoRingerStore.getInstance(appContext)
        store.update {
            it.copy(
                monitoringEnabled = true,
                snoozeUntilMs = 0L,
                isRefreshingLocation = true,
                lastStatusDetail = "Resetting & refreshing GPS..."
            )
        }
        store.appendLog("GeoRing reset & refreshed (Widget)")
        ZoneMonitorService.start(appContext, ZoneMonitorService.ACTION_CHECK_ONCE)
        val zonesSnapshot = store.config.value.zones
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { GeofenceManager(appContext).registerZones(zonesSnapshot) }
        }
        GeoRingTileService.requestSync(appContext)
        updateAllWidgets(appContext)
    }

    companion object {
        const val ACTION_WIDGET_TOGGLE_PAUSE = "com.georinger.app.widget.ACTION_TOGGLE_PAUSE"
        const val ACTION_WIDGET_TOGGLE_VIBRATE = "com.georinger.app.widget.ACTION_TOGGLE_VIBRATE"
        const val ACTION_WIDGET_RESET = "com.georinger.app.widget.ACTION_RESET"

        fun updateAllWidgets(context: Context) {
            runCatching {
                val appContext = context.applicationContext
                val manager = AppWidgetManager.getInstance(appContext)
                val ids = manager.getAppWidgetIds(
                    ComponentName(appContext, GeoRingWidgetProvider::class.java)
                )
                if (ids.isEmpty()) return
                for (id in ids) {
                    updateWidget(appContext, manager, id)
                }
            }
        }

        private fun formatDistanceMeters(meters: Int): String {
            return if (meters >= 1000) {
                String.format("%.1f km", meters / 1000.0)
            } else {
                "$meters m"
            }
        }

        private fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_georing)
            val theme = GeoThemeManager.load(context)
            val cfg = GeoRingerStore.getInstance(context).config.value
            val currentMode = runCatching {
                RingerModeController(context).getCurrentMode()
            }.getOrDefault(TargetRingerMode.RING)

            val now = System.currentTimeMillis()
            val isSnoozed = cfg.snoozeUntilMs > now
            val isLive = cfg.monitoringEnabled && !isSnoozed

            val bgRes = when (theme) {
                AppAccentTheme.RED -> R.drawable.widget_bg_red
                AppAccentTheme.PURPLE -> R.drawable.widget_bg_purple
                AppAccentTheme.YELLOW -> R.drawable.widget_bg_yellow
                AppAccentTheme.GREEN -> R.drawable.widget_bg_green
                AppAccentTheme.DARK_BLUE -> R.drawable.widget_bg_blue
            }
            val circleAccentRes = when (theme) {
                AppAccentTheme.RED -> R.drawable.widget_circle_accent_red
                AppAccentTheme.PURPLE -> R.drawable.widget_circle_accent_purple
                AppAccentTheme.YELLOW -> R.drawable.widget_circle_accent_yellow
                AppAccentTheme.GREEN -> R.drawable.widget_circle_accent_green
                AppAccentTheme.DARK_BLUE -> R.drawable.widget_circle_accent_blue
            }
            val accentBtnRes = when (theme) {
                AppAccentTheme.RED -> R.drawable.widget_btn_accent_red
                AppAccentTheme.PURPLE -> R.drawable.widget_btn_accent_purple
                AppAccentTheme.YELLOW -> R.drawable.widget_btn_accent_yellow
                AppAccentTheme.GREEN -> R.drawable.widget_btn_accent_green
                AppAccentTheme.DARK_BLUE -> R.drawable.widget_btn_accent_blue
            }
            val tintedBtnRes = when (theme) {
                AppAccentTheme.RED -> R.drawable.widget_btn_tinted_red
                AppAccentTheme.PURPLE -> R.drawable.widget_btn_tinted_purple
                AppAccentTheme.YELLOW -> R.drawable.widget_btn_tinted_yellow
                AppAccentTheme.GREEN -> R.drawable.widget_btn_tinted_green
                AppAccentTheme.DARK_BLUE -> R.drawable.widget_btn_tinted_blue
            }
            val accentPillRes = when (theme) {
                AppAccentTheme.RED -> R.drawable.widget_pill_accent_red
                AppAccentTheme.PURPLE -> R.drawable.widget_pill_accent_purple
                AppAccentTheme.YELLOW -> R.drawable.widget_pill_accent_yellow
                AppAccentTheme.GREEN -> R.drawable.widget_pill_accent_green
                AppAccentTheme.DARK_BLUE -> R.drawable.widget_pill_accent_blue
            }
            val brightAccentColor = when (theme) {
                AppAccentTheme.RED -> Color.parseColor("#FFFF8A90")
                AppAccentTheme.PURPLE -> Color.parseColor("#FFD8B4FE")
                AppAccentTheme.YELLOW -> Color.parseColor("#FFFDE047")
                AppAccentTheme.GREEN -> Color.parseColor("#FF4ADE80")
                AppAccentTheme.DARK_BLUE -> Color.parseColor("#FF93C5FD")
            }
            val onAccentTextColor = if (theme == AppAccentTheme.YELLOW) {
                Color.parseColor("#FF0A0A0A")
            } else {
                Color.WHITE
            }
            val mutedTextColor = Color.parseColor("#FFA4AAB8")

            // Outer obsidian-glass frame & themed logo
            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
            views.setImageViewResource(R.id.widget_logo, theme.logoRes)

            // Top-right status pill (mirrors app TopAppBar pill)
            when {
                isLive -> {
                    views.setTextViewText(R.id.widget_status_pill, "• LIVE")
                    views.setInt(R.id.widget_status_pill, "setBackgroundResource", accentPillRes)
                    views.setTextColor(R.id.widget_status_pill, brightAccentColor)
                }
                isSnoozed -> {
                    val mins = maxOf(1L, ((cfg.snoozeUntilMs - now) + 59_999L) / 60_000L)
                    val snoozeTag = if (mins >= 60L) "• ${mins / 60}h ${mins % 60}m" else "• ${mins}m"
                    views.setTextViewText(R.id.widget_status_pill, snoozeTag)
                    views.setInt(R.id.widget_status_pill, "setBackgroundResource", accentPillRes)
                    views.setTextColor(R.id.widget_status_pill, brightAccentColor)
                }
                else -> {
                    views.setTextViewText(R.id.widget_status_pill, "• PAUSED")
                    views.setInt(R.id.widget_status_pill, "setBackgroundResource", R.drawable.widget_pill_muted_bg)
                    views.setTextColor(R.id.widget_status_pill, mutedTextColor)
                }
            }

            // Hero Zone Name & Distance from Reference Location
            val zoneTitle = cfg.activeZoneLabel.ifBlank { "Outside All Zones" }
            views.setTextViewText(R.id.widget_zone_name, zoneTitle)
            views.setInt(R.id.widget_zone_pin, "setColorFilter", brightAccentColor)

            val refDist = cfg.nearestZoneDistanceMeters
            val refName = cfg.nearestZoneName
            val distanceLine = when {
                refDist != null && !refName.isNullOrBlank() ->
                    "Distance: ${formatDistanceMeters(refDist)} from $refName"
                cfg.zones.isEmpty() ->
                    "No reference zones saved"
                else ->
                    "Distance: tap Reset to check"
            }
            views.setTextViewText(R.id.widget_distance_text, distanceLine)

            val statusSub = when {
                cfg.isRefreshingLocation -> "Refreshing GPS position..."
                isSnoozed -> {
                    val mins = maxOf(1L, ((cfg.snoozeUntilMs - now) + 59_999L) / 60_000L)
                    if (mins >= 60L) "Snoozed • ${mins / 60}h ${mins % 60}m left" else "Snoozed • ${mins}m left"
                }
                !cfg.monitoringEnabled -> "Paused • tap Resume to monitor"
                cfg.activeZoneId != null -> "Inside saved zone"
                else -> cfg.lastStatusDetail.ifBlank { "Monitoring active" }
            }
            views.setTextViewText(R.id.widget_zone_sub, statusSub)

            // Right Circular Ringer Mode Emblem (mirrors Home Hero 56dp circle)
            val (modeIconRes, modeLabel) = when (currentMode) {
                TargetRingerMode.RING -> R.drawable.ic_widget_ring to "RING"
                TargetRingerMode.VIBRATE -> R.drawable.ic_widget_vibrate to "VIBRATE"
                TargetRingerMode.SILENT -> R.drawable.ic_widget_silent to "SILENT"
            }
            views.setImageViewResource(R.id.widget_mode_icon, modeIconRes)
            views.setTextViewText(R.id.widget_mode_label, modeLabel)
            if (isLive) {
                views.setInt(R.id.widget_mode_circle, "setBackgroundResource", circleAccentRes)
                views.setInt(R.id.widget_mode_icon, "setColorFilter", onAccentTextColor)
                views.setTextColor(R.id.widget_mode_label, brightAccentColor)
            } else {
                views.setInt(R.id.widget_mode_circle, "setBackgroundResource", R.drawable.widget_circle_muted_bg)
                views.setInt(R.id.widget_mode_icon, "setColorFilter", Color.WHITE)
                views.setTextColor(R.id.widget_mode_label, mutedTextColor)
            }

            // Button 1: Pure Pause / Resume
            if (!isLive) {
                views.setInt(R.id.widget_btn_pause, "setBackgroundResource", accentBtnRes)
                views.setImageViewResource(R.id.widget_btn_pause_icon, R.drawable.ic_widget_play)
                views.setInt(R.id.widget_btn_pause_icon, "setColorFilter", onAccentTextColor)
                views.setTextViewText(R.id.widget_btn_pause_label, "Resume")
                views.setTextColor(R.id.widget_btn_pause_label, onAccentTextColor)
            } else {
                views.setInt(R.id.widget_btn_pause, "setBackgroundResource", R.drawable.widget_btn_idle_bg)
                views.setImageViewResource(R.id.widget_btn_pause_icon, R.drawable.ic_widget_pause)
                views.setInt(R.id.widget_btn_pause_icon, "setColorFilter", Color.WHITE)
                views.setTextViewText(R.id.widget_btn_pause_label, "Pause")
                views.setTextColor(R.id.widget_btn_pause_label, Color.WHITE)
            }

            // Button 2: Switch Vibration Toggle
            if (cfg.vibrateOnModeSwitch) {
                views.setInt(R.id.widget_btn_vibrate, "setBackgroundResource", tintedBtnRes)
                views.setInt(R.id.widget_btn_vibrate_icon, "setColorFilter", brightAccentColor)
                views.setTextViewText(R.id.widget_btn_vibrate_label, "Mode Switch Vibration")
                views.setTextColor(R.id.widget_btn_vibrate_label, Color.WHITE)
            } else {
                views.setInt(R.id.widget_btn_vibrate, "setBackgroundResource", R.drawable.widget_btn_idle_bg)
                views.setInt(R.id.widget_btn_vibrate_icon, "setColorFilter", mutedTextColor)
                views.setTextViewText(R.id.widget_btn_vibrate_label, "Mode Switch Vibration")
                views.setTextColor(R.id.widget_btn_vibrate_label, mutedTextColor)
            }

            // Button 3: Reset (clears pause/snooze + fresh GPS re-sync)
            views.setInt(R.id.widget_btn_reset, "setBackgroundResource", R.drawable.widget_btn_idle_bg)
            views.setInt(R.id.widget_btn_reset_icon, "setColorFilter", brightAccentColor)
            views.setTextViewText(R.id.widget_btn_reset_label, "Reset")
            views.setTextColor(R.id.widget_btn_reset_label, Color.WHITE)

            // Click Intents
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPending = PendingIntent.getActivity(
                context,
                1001,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_header_row, openAppPending)
            views.setOnClickPendingIntent(R.id.widget_zone_strip, openAppPending)

            views.setOnClickPendingIntent(
                R.id.widget_btn_pause,
                actionPendingIntent(context, ACTION_WIDGET_TOGGLE_PAUSE, 2001)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_vibrate,
                actionPendingIntent(context, ACTION_WIDGET_TOGGLE_VIBRATE, 2002)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_reset,
                actionPendingIntent(context, ACTION_WIDGET_RESET, 2003)
            )

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun actionPendingIntent(
            context: Context,
            action: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, GeoRingWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
