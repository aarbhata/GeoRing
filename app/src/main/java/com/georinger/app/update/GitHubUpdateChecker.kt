package com.georinger.app.update

import android.content.Context
import com.georinger.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class GitHubUpdateInfo(
    val tagName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val downloadUrl: String
)

object GitHubUpdateChecker {

    // Update GITHUB_REPO if you choose a different repository name under github.com/aarbhata
    const val GITHUB_OWNER = "aarbhata"
    const val GITHUB_REPO = "GeoRing"

    private const val PREFS_NAME = "georing_update_prefs"
    private const val KEY_LAST_CHECK_MS = "last_check_ms"
    private const val KEY_DISMISSED_TAG = "dismissed_tag"
    private const val KEY_CACHED_TAG = "cached_tag"
    private const val KEY_CACHED_TITLE = "cached_title"
    private const val KEY_CACHED_NOTES = "cached_notes"
    private const val KEY_CACHED_URL = "cached_url"

    private const val CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L // 12 hours
    private const val CONNECT_TIMEOUT_MS = 5_000
    private const val READ_TIMEOUT_MS = 5_000

    suspend fun checkForUpdate(
        context: Context,
        forceRefresh: Boolean = false
    ): GitHubUpdateInfo? = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val lastCheck = prefs.getLong(KEY_LAST_CHECK_MS, 0L)
        val dismissedTag = prefs.getString(KEY_DISMISSED_TAG, null)

        if (!forceRefresh && (now - lastCheck) < CHECK_INTERVAL_MS) {
            return@withContext readCachedUpdateIfValid(prefs, dismissedTag)
        }

        val fetched = runCatching { fetchLatestRelease() }.getOrNull()
        if (fetched == null) {
            // Silent failure if offline, rate-limited, or no release published yet
            return@withContext readCachedUpdateIfValid(prefs, dismissedTag)
        }

        prefs.edit()
            .putLong(KEY_LAST_CHECK_MS, now)
            .putString(KEY_CACHED_TAG, fetched.tagName)
            .putString(KEY_CACHED_TITLE, fetched.releaseTitle)
            .putString(KEY_CACHED_NOTES, fetched.releaseNotes)
            .putString(KEY_CACHED_URL, fetched.downloadUrl)
            .apply()

        if (isUpdateEligible(fetched.tagName, dismissedTag)) fetched else null
    }

    fun dismissUpdate(context: Context, tagName: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DISMISSED_TAG, tagName)
            .apply()
    }

    private fun readCachedUpdateIfValid(
        prefs: android.content.SharedPreferences,
        dismissedTag: String?
    ): GitHubUpdateInfo? {
        val tag = prefs.getString(KEY_CACHED_TAG, null) ?: return null
        val url = prefs.getString(KEY_CACHED_URL, null) ?: return null
        if (!isUpdateEligible(tag, dismissedTag)) return null
        return GitHubUpdateInfo(
            tagName = tag,
            releaseTitle = prefs.getString(KEY_CACHED_TITLE, "").orEmpty(),
            releaseNotes = prefs.getString(KEY_CACHED_NOTES, "").orEmpty(),
            downloadUrl = url
        )
    }

    private fun isUpdateEligible(remoteTag: String, dismissedTag: String?): Boolean {
        if (remoteTag.isBlank()) return false
        if (remoteTag.equals(dismissedTag, ignoreCase = true)) return false
        return isRemoteNewer(remoteTag, BuildConfig.VERSION_NAME)
    }

    private fun fetchLatestRelease(): GitHubUpdateInfo? {
        val apiUrl = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
        val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "GeoRing-Android")
        }

        return try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)

            if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
                return null
            }

            val tagName = json.optString("tag_name", "").trim()
            if (tagName.isBlank()) return null

            val htmlUrl = json.optString("html_url", "").trim()
            var apkDownloadUrl: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val url = asset.optString("browser_download_url", "").trim()
                    if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                        apkDownloadUrl = url
                        break
                    }
                }
            }

            val downloadUrl = apkDownloadUrl ?: htmlUrl
            if (downloadUrl.isBlank()) return null

            val rawBody = json.optString("body", "").trim()
            val cleanedNotes = rawBody
                .lineSequence()
                .map { it.trim().removePrefix("- ").removePrefix("* ").removePrefix("#").trim() }
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString(" • ")
                .take(160)

            GitHubUpdateInfo(
                tagName = tagName,
                releaseTitle = json.optString("name", "").trim(),
                releaseNotes = cleanedNotes,
                downloadUrl = downloadUrl
            )
        } finally {
            conn.disconnect()
        }
    }

    internal fun isRemoteNewer(remoteTag: String, currentVersion: String): Boolean {
        val remoteParts = parseSemVer(remoteTag)
        val currentParts = parseSemVer(currentVersion)
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun parseSemVer(raw: String): List<Int> {
        val clean = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        return clean.split('.').map { part ->
            part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
    }
}
