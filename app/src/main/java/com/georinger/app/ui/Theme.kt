package com.georinger.app.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.georinger.app.R
import com.georinger.app.widget.GeoRingWidgetProvider

enum class AppAccentTheme(
    val key: String,
    val label: String,
    val accentColor: Color,
    val onAccentColor: Color,
    val darkContainerColor: Color,
    val onDarkContainerColor: Color,
    val hex: String,
    val rgba22: String,
    @DrawableRes val logoRes: Int,
    val launcherAliasName: String
) {
    RED(
        key = "red",
        label = "Red",
        accentColor = Color(0xFFD71921),
        onAccentColor = Color.White,
        darkContainerColor = Color(0xFF2B0B0D),
        onDarkContainerColor = Color(0xFFFFD5D7),
        hex = "#D71921",
        rgba22 = "rgba(215, 25, 33, 0.22)",
        logoRes = R.drawable.georinger_logo_red,
        launcherAliasName = "com.georinger.app.LauncherRed"
    ),
    PURPLE(
        key = "purple",
        label = "Purple",
        accentColor = Color(0xFFA855F7),
        onAccentColor = Color.White,
        darkContainerColor = Color(0xFF241136),
        onDarkContainerColor = Color(0xFFECD5FF),
        hex = "#A855F7",
        rgba22 = "rgba(168, 85, 247, 0.22)",
        logoRes = R.drawable.georinger_logo_purple,
        launcherAliasName = "com.georinger.app.LauncherPurple"
    ),
    YELLOW(
        key = "yellow",
        label = "Yellow",
        accentColor = Color(0xFFFACC15),
        onAccentColor = Color(0xFF0A0A0A),
        darkContainerColor = Color(0xFF2E2605),
        onDarkContainerColor = Color(0xFFFFF3B0),
        hex = "#FACC15",
        rgba22 = "rgba(250, 204, 21, 0.22)",
        logoRes = R.drawable.georinger_logo_yellow,
        launcherAliasName = "com.georinger.app.LauncherYellow"
    ),
    GREEN(
        key = "green",
        label = "Green",
        accentColor = Color(0xFF1B9E4B),
        onAccentColor = Color.White,
        darkContainerColor = Color(0xFF0A2915),
        onDarkContainerColor = Color(0xFFC8F7D6),
        hex = "#1B9E4B",
        rgba22 = "rgba(27, 158, 75, 0.22)",
        logoRes = R.drawable.georinger_logo_green,
        launcherAliasName = "com.georinger.app.LauncherGreen"
    ),
    DARK_BLUE(
        key = "dark_blue",
        label = "Dark Blue",
        accentColor = Color(0xFF1E50D8),
        onAccentColor = Color.White,
        darkContainerColor = Color(0xFF0B193D),
        onDarkContainerColor = Color(0xFFCFDEFF),
        hex = "#1E50D8",
        rgba22 = "rgba(30, 80, 216, 0.22)",
        logoRes = R.drawable.georinger_logo_blue,
        launcherAliasName = "com.georinger.app.LauncherBlue"
    );

    companion object {
        fun fromKey(key: String?): AppAccentTheme =
            entries.firstOrNull { it.key == key } ?: RED
    }
}

object GeoThemeManager {
    private const val PREFS_NAME = "georing_theme_prefs"
    private const val KEY_ACCENT_THEME = "accent_theme"
    private const val KEY_APPLIED_ICON_THEME = "applied_icon_theme"

    fun load(context: Context): AppAccentTheme {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = AppAccentTheme.fromKey(prefs.getString(KEY_ACCENT_THEME, AppAccentTheme.RED.key))
        GeoColors.activeTheme = saved
        return saved
    }

    fun select(context: Context, theme: AppAccentTheme) {
        if (GeoColors.activeTheme == theme) return
        GeoColors.activeTheme = theme
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACCENT_THEME, theme.key)
            .apply()
        GeoRingWidgetProvider.updateAllWidgets(context)
        // Do NOT toggle PackageManager launcher aliases while in foreground,
        // because Android terminates the foreground task when disabling the active launcher alias.
        // Instead, MainActivity.onUserLeaveHint() / onStop() applies the atomic swap on exit.
    }

    private val iconSyncLock = Any()

    fun applyPendingLauncherIconIfNeeded(context: Context) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val desiredKey = prefs.getString(KEY_ACCENT_THEME, AppAccentTheme.RED.key) ?: AppAccentTheme.RED.key
        val appliedKey = prefs.getString(KEY_APPLIED_ICON_THEME, AppAccentTheme.RED.key) ?: AppAccentTheme.RED.key
        if (desiredKey == appliedKey) return

        // Execute the single atomic PackageManager swap immediately when leaving the app so the
        // launcher receives one unified PACKAGE_CHANGED broadcast during the swipe-home animation
        // instead of two staggered broadcasts after the home screen is already visible.
        synchronized(iconSyncLock) {
            val latestDesired = prefs.getString(KEY_ACCENT_THEME, AppAccentTheme.RED.key) ?: AppAccentTheme.RED.key
            val latestApplied = prefs.getString(KEY_APPLIED_ICON_THEME, AppAccentTheme.RED.key) ?: AppAccentTheme.RED.key
            if (latestDesired == latestApplied) return

            val target = AppAccentTheme.fromKey(latestDesired)
            val previous = AppAccentTheme.fromKey(latestApplied)
            val success = runCatching {
                val pm = appCtx.packageManager
                val pkg = appCtx.packageName
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val updates = buildList {
                        add(
                            PackageManager.ComponentEnabledSetting(
                                ComponentName(pkg, target.launcherAliasName),
                                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                                PackageManager.DONT_KILL_APP
                            )
                        )
                        AppAccentTheme.entries.forEach { entry ->
                            if (entry != target) {
                                val cn = ComponentName(pkg, entry.launcherAliasName)
                                val state = pm.getComponentEnabledSetting(cn)
                                if (state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                                    add(
                                        PackageManager.ComponentEnabledSetting(
                                            cn,
                                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                                            PackageManager.DONT_KILL_APP
                                        )
                                    )
                                }
                            }
                        }
                    }
                    pm.setComponentEnabledSettings(updates)
                } else {
                    pm.setComponentEnabledSetting(
                        ComponentName(pkg, target.launcherAliasName),
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                        PackageManager.DONT_KILL_APP
                    )
                    if (previous != target) {
                        pm.setComponentEnabledSetting(
                            ComponentName(pkg, previous.launcherAliasName),
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP
                        )
                    }
                }
            }.isSuccess

            if (success) {
                prefs.edit().putString(KEY_APPLIED_ICON_THEME, target.key).apply()
            }
        }
    }
}

object GeoColors {
    // Dynamic user-selected accent theme (black surfaces always stay pure OLED black)
    var activeTheme by mutableStateOf(AppAccentTheme.RED)

    val NothingRed: Color get() = activeTheme.accentColor
    val Coral: Color get() = activeTheme.accentColor
    val OnAccent: Color get() = activeTheme.onAccentColor
    val LogoRes: Int get() = activeTheme.logoRes

    val CoralDeep = Color(0xFFB81219)
    val CoralSoft = Color(0xFFFF4D54)
    val PureWhite = Color(0xFFFFFFFF)
    val Mint = Color(0xFF22C55E)
    val Amber = Color(0xFFF59E0B)
    val Danger = Color(0xFFD71921)

    // True OLED dark surfaces (always retained black)
    val ObsidianBg = Color(0xFF000000)
    val CharcoalSurface = Color(0xFF141416)
    val CarbonHigh = Color(0xFF1E1F23)
    val GraphiteBorder = Color(0xFF2A2B30)
    val MutedText = Color(0xFFC4C7D0)

    // Minimalist industrial light surfaces
    val LightBg = Color(0xFFF2F3F5)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceHigh = Color(0xFFE7E9ED)
    val LightBorder = Color(0xFFD8DBE2)
}

@Composable
fun GeoRingerTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val accent = GeoColors.activeTheme
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = accent.accentColor,
            onPrimary = accent.onAccentColor,
            primaryContainer = accent.darkContainerColor,
            onPrimaryContainer = accent.onDarkContainerColor,
            secondary = GeoColors.PureWhite,
            onSecondary = Color(0xFF000000),
            background = GeoColors.ObsidianBg,
            onBackground = GeoColors.PureWhite,
            surface = GeoColors.CharcoalSurface,
            onSurface = GeoColors.PureWhite,
            surfaceVariant = GeoColors.CarbonHigh,
            onSurfaceVariant = GeoColors.MutedText,
            outline = GeoColors.GraphiteBorder,
            error = GeoColors.Danger
        )
    } else {
        lightColorScheme(
            primary = accent.accentColor,
            onPrimary = accent.onAccentColor,
            primaryContainer = accent.onDarkContainerColor,
            onPrimaryContainer = accent.darkContainerColor,
            secondary = Color(0xFF0A0A0C),
            onSecondary = Color.White,
            background = GeoColors.LightBg,
            onBackground = Color(0xFF0A0A0C),
            surface = GeoColors.LightSurface,
            onSurface = Color(0xFF0A0A0C),
            surfaceVariant = GeoColors.LightSurfaceHigh,
            onSurfaceVariant = Color(0xFF5A5D66),
            outline = GeoColors.LightBorder,
            error = GeoColors.Danger
        )
    }

    val currentDensity = LocalDensity.current
    val clampedDensity = Density(
        density = currentDensity.density,
        fontScale = currentDensity.fontScale.coerceIn(0.85f, 1.12f)
    )
    CompositionLocalProvider(LocalDensity provides clampedDensity) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
