package com.georinger.app.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat

data class WifiAccessPoint(
    val bssid: String,
    val ssid: String,
    val rssiDbm: Int
)

data class BuildingWifiMatch(
    val isInsideBuilding: Boolean,
    val matchedBssids: Set<String>,
    val strongestMatchedRssi: Int?,
    val totalVisibleAps: Int
)

class WifiBssidScanner(context: Context) {

    private val appContext = context.applicationContext
    private val wifiManager =
        appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isWifiEnabled(): Boolean = wifiManager.isWifiEnabled && wifiManager.wifiState == WifiManager.WIFI_STATE_ENABLED

    @Suppress("DEPRECATION")
    fun triggerScan(): Boolean {
        if (!wifiManager.isWifiEnabled) return false
        return runCatching { wifiManager.startScan() }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun getVisibleAccessPoints(minRssiDbm: Int): List<WifiAccessPoint> {
        if (!hasLocationPermission()) return emptyList()

        val resultMap = LinkedHashMap<String, WifiAccessPoint>()

        getConnectedWifiInfo()?.let { info ->
            val bssid = info.bssid?.lowercase()
            if (!bssid.isNullOrBlank() && bssid != INVALID_BSSID && info.rssi >= minRssiDbm) {
                val cleanSsid = info.ssid?.trim('"').orEmpty()
                resultMap[bssid] = WifiAccessPoint(bssid, cleanSsid, info.rssi)
            }
        }

        val scanResults = runCatching { wifiManager.scanResults }.getOrDefault(emptyList())
        for (sr in scanResults) {
            val bssid = sr.BSSID?.lowercase() ?: continue
            if (bssid == INVALID_BSSID || sr.level < minRssiDbm) continue

            val ssid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                sr.wifiSsid?.toString()?.trim('"').orEmpty()
            } else {
                @Suppress("DEPRECATION")
                sr.SSID.orEmpty()
            }

            val existing = resultMap[bssid]
            if (existing == null || sr.level > existing.rssiDbm) {
                resultMap[bssid] = WifiAccessPoint(bssid, ssid, sr.level)
            }
        }

        return resultMap.values.sortedByDescending { it.rssiDbm }
    }

    fun evaluateBuildingPresence(
        savedBuildingBssids: Set<String>,
        rssiThresholdDbm: Int
    ): BuildingWifiMatch {
        if (savedBuildingBssids.isEmpty()) {
            return BuildingWifiMatch(
                isInsideBuilding = false,
                matchedBssids = emptySet(),
                strongestMatchedRssi = null,
                totalVisibleAps = 0
            )
        }

        val normalizedSaved = savedBuildingBssids.map { it.lowercase() }.toSet()
        val visible = getVisibleAccessPoints(rssiThresholdDbm)
        val matched = visible.filter { it.bssid in normalizedSaved }

        return BuildingWifiMatch(
            isInsideBuilding = matched.isNotEmpty(),
            matchedBssids = matched.map { it.bssid }.toSet(),
            strongestMatchedRssi = matched.maxOfOrNull { it.rssiDbm },
            totalVisibleAps = visible.size
        )
    }

    @Suppress("DEPRECATION")
    private fun getConnectedWifiInfo(): WifiInfo? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val network = connectivityManager.activeNetwork ?: return null
            val caps = connectivityManager.getNetworkCapabilities(network) ?: return null
            if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return null
            caps.transportInfo as? WifiInfo
        } else {
            wifiManager.connectionInfo
        }
    }

    companion object {
        private const val INVALID_BSSID = "02:00:00:00:00:00"
    }
}
