package com.georinger.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.georinger.app.R
import com.georinger.app.audio.RingerModeController
import com.georinger.app.data.AppStateConfig
import com.georinger.app.data.GeoRingerStore
import com.georinger.app.data.GeoZone
import com.georinger.app.data.TargetRingerMode
import com.georinger.app.data.ZoneIconType
import com.georinger.app.location.DeviceLocationHelper
import com.georinger.app.location.GeofenceManager
import com.georinger.app.service.ZoneMonitorService
import com.georinger.app.update.GitHubUpdateChecker
import com.georinger.app.update.GitHubUpdateInfo
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class GeoScreen {
    HOME,
    ACTIVITY,
    PERMISSIONS,
    ABOUT
}

private data class PermissionEntry(
    val title: String,
    val subtitle: String,
    val granted: Boolean,
    val onGrant: () -> Unit
)

fun zoneIconVector(type: ZoneIconType): ImageVector = when (type) {
    ZoneIconType.CLASS -> Icons.Rounded.School
    ZoneIconType.EXAM -> Icons.Rounded.Shield
    ZoneIconType.LIBRARY -> Icons.Rounded.MenuBook
    ZoneIconType.LAB -> Icons.Rounded.Science
    ZoneIconType.BUILDING -> Icons.Rounded.Apartment
    ZoneIconType.PIN -> Icons.Rounded.Place
}

fun modeIconVector(mode: TargetRingerMode): ImageVector = when (mode) {
    TargetRingerMode.VIBRATE -> Icons.Rounded.Vibration
    TargetRingerMode.SILENT -> Icons.Rounded.NotificationsOff
    TargetRingerMode.RING -> Icons.Rounded.NotificationsActive
}

fun modeAccentColor(mode: TargetRingerMode): Color = when (mode) {
    TargetRingerMode.VIBRATE -> GeoColors.NothingRed
    TargetRingerMode.SILENT -> GeoColors.NothingRed
    TargetRingerMode.RING -> Color(0xFFE5E7EB)
}

@Composable
private fun brandSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = GeoColors.NothingRed,
    uncheckedThumbColor = Color(0xFFB5B7BF),
    uncheckedTrackColor = Color(0xFF242529),
    uncheckedBorderColor = Color(0xFF383A40)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeoRingerApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val store = remember { GeoRingerStore.getInstance(context) }
    val config by store.config.collectAsState()
    val ringerController = remember { RingerModeController(context) }
    val hasVibrationMotor = remember { ringerController.hasVibrationMotor() }
    val geofenceManager = remember { GeofenceManager(context) }

    var currentScreen by rememberSaveable { mutableStateOf(GeoScreen.HOME) }
    var exitArmed by remember { mutableStateOf(false) }
    var exitToast by remember { mutableStateOf<Toast?>(null) }
    var availableUpdate by remember { mutableStateOf<GitHubUpdateInfo?>(null) }

    LaunchedEffect(Unit) {
        availableUpdate = GitHubUpdateChecker.checkForUpdate(context)
    }

    LaunchedEffect(exitArmed) {
        if (exitArmed) {
            delay(2200L)
            exitArmed = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            exitToast?.cancel()
        }
    }

    BackHandler(enabled = currentScreen != GeoScreen.HOME || !exitArmed) {
        if (currentScreen != GeoScreen.HOME) {
            currentScreen = GeoScreen.HOME
            exitArmed = false
        } else {
            exitArmed = true
            exitToast?.cancel()
            val toast = Toast.makeText(
                context,
                "Go back again to exit GeoRing",
                Toast.LENGTH_SHORT
            )
            exitToast = toast
            toast.show()
        }
    }

    var refreshKey by remember { mutableIntStateOf(0) }
    var currentPhoneMode by remember { mutableStateOf(ringerController.getCurrentMode()) }
    var isDeviceLocationOn by remember {
        mutableStateOf(DeviceLocationHelper.isDeviceLocationEnabled(context))
    }

    var isAddingNewZone by rememberSaveable { mutableStateOf(false) }
    var editingZoneId by rememberSaveable { mutableStateOf<String?>(null) }
    val editingZoneWrapper: Pair<Boolean, GeoZone?>? = when {
        isAddingNewZone -> true to null
        editingZoneId != null -> config.zones.find { it.id == editingZoneId }?.let { false to it }
        else -> null
    }
    fun closeZoneEditor() {
        isAddingNewZone = false
        editingZoneId = null
    }
    fun openNewZoneEditor() {
        editingZoneId = null
        isAddingNewZone = true
    }
    fun openEditZoneEditor(zone: GeoZone) {
        isAddingNewZone = false
        editingZoneId = zone.id
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshKey++
                currentPhoneMode = ringerController.getCurrentMode()
                isDeviceLocationOn = DeviceLocationHelper.isDeviceLocationEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                isDeviceLocationOn = DeviceLocationHelper.isDeviceLocationEnabled(context)
            }
        }
        val filter = IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION)
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val hasFineLocation = remember(refreshKey) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }
    val hasBackgroundLocation = remember(refreshKey) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }
    val hasNotificationPermission = remember(refreshKey) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }
    val hasDndPermission = remember(refreshKey) {
        ringerController.hasDndPermission()
    }
    val isBatteryExempt = remember(refreshKey) {
        val pm = context.getSystemService(PowerManager::class.java)
        pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshKey++
    }

    val locationResolutionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) {
        isDeviceLocationOn = DeviceLocationHelper.isDeviceLocationEnabled(context)
    }

    fun requestTurnOnDeviceLocation() {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 10_000L).build()
        val settingsRequest = LocationSettingsRequest.Builder()
            .addLocationRequest(locationRequest)
            .setAlwaysShow(true)
            .build()

        LocationServices.getSettingsClient(context)
            .checkLocationSettings(settingsRequest)
            .addOnSuccessListener {
                isDeviceLocationOn = DeviceLocationHelper.isDeviceLocationEnabled(context)
            }
            .addOnFailureListener { exception ->
                if (exception is ResolvableApiException) {
                    runCatching {
                        val intentSenderRequest = IntentSenderRequest.Builder(exception.resolution).build()
                        locationResolutionLauncher.launch(intentSenderRequest)
                    }.onFailure {
                        context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    }
                } else {
                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }
            }
    }

    val permissionsList = buildList {
        add(
            PermissionEntry(
                title = "Fine Location",
                subtitle = "GPS & passive Wi-Fi AP scanning",
                granted = hasFineLocation,
                onGrant = {
                    val perms = mutableListOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        perms.add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    permissionLauncher.launch(perms.toTypedArray())
                }
            )
        )
        add(
            PermissionEntry(
                title = "Background Location",
                subtitle = "Select 'Allow all the time'",
                granted = hasBackgroundLocation,
                onGrant = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION))
                    }
                }
            )
        )
        add(
            PermissionEntry(
                title = "Do Not Disturb Access",
                subtitle = "Switch between Vibrate, Silent & Ring",
                granted = hasDndPermission,
                onGrant = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                }
            )
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(
                PermissionEntry(
                    title = "Notifications",
                    subtitle = "Keeps background monitoring alive",
                    granted = hasNotificationPermission,
                    onGrant = {
                        permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                    }
                )
            )
        }
        add(
            PermissionEntry(
                title = "Ignore Battery Optimization",
                subtitle = "Prevents Android from pausing GeoRing",
                granted = isBatteryExempt,
                onGrant = {
                    @SuppressLint("BatteryLife")
                    val intent = Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:${context.packageName}")
                    )
                    context.startActivity(intent)
                }
            )
        )
    }

    val allPermissionsGranted = permissionsList.all { it.granted }

    editingZoneWrapper?.let { (isNew, targetZone) ->
        ZoneEditorSheet(
            initialZone = if (isNew) null else targetZone,
            hasFineLocation = hasFineLocation,
            hasVibrationMotor = hasVibrationMotor,
            onDismiss = { closeZoneEditor() },
            onSave = { savedZone ->
                val updated = if (isNew) {
                    store.addZone(savedZone)
                } else {
                    store.updateZone(savedZone.id) { savedZone }
                }
                if (updated.monitoringEnabled) {
                    scope.launch { geofenceManager.registerZones(updated.zones) }
                }
                store.appendLog(
                    if (isNew) "Added location: ${savedZone.name}" else "Updated location: ${savedZone.name}"
                )
                closeZoneEditor()
                scope.launch {
                    snackbarHostState.showSnackbar("Saved ${savedZone.name}")
                }
            },
            onDelete = if (!isNew && targetZone != null) {
                { id ->
                    val updated = store.deleteZone(id)
                    if (updated.monitoringEnabled) {
                        scope.launch { geofenceManager.registerZones(updated.zones) }
                    }
                    store.appendLog("Deleted location: ${targetZone.name}")
                    closeZoneEditor()
                    scope.launch {
                        snackbarHostState.showSnackbar("Deleted ${targetZone.name}")
                    }
                }
            } else null
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LiquidGlassBackdrop(isMonitoringActive = config.monitoringEnabled)
        Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                ),
                title = {
                    val activeTheme = GeoColors.activeTheme
                    val ringGlowColor = when (activeTheme) {
                        AppAccentTheme.RED -> Color(0xFFFF6B72)
                        AppAccentTheme.PURPLE -> Color(0xFFC084FC)
                        AppAccentTheme.YELLOW -> Color(0xFFFACC15)
                        AppAccentTheme.GREEN -> Color(0xFF4ADE80)
                        AppAccentTheme.DARK_BLUE -> Color(0xFF60A5FA)
                    }
                    val logoContrastFilter = remember {
                        ColorFilter.colorMatrix(
                            ColorMatrix(
                                floatArrayOf(
                                    1.22f, 0f, 0f, 0f, 22f,
                                    0f, 1.22f, 0f, 0f, 22f,
                                    0f, 0f, 1.22f, 0f, 22f,
                                    0f, 0f, 0f, 1f, 0f
                                )
                            )
                        )
                    }
                    val glassChromeBrush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFFFFFF),
                            Color(0xFFE5EAF3),
                            Color(0xFFA8B3C5)
                        )
                    )
                    val accentGlassBrush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFFFFFF),
                            activeTheme.onDarkContainerColor,
                            ringGlowColor
                        )
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                currentScreen = GeoScreen.HOME
                                exitArmed = false
                            }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            ringGlowColor.copy(alpha = 0.28f),
                                            Color(0xFF20242E)
                                        )
                                    )
                                )
                                .border(
                                    width = 1.4.dp,
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.62f),
                                            ringGlowColor.copy(alpha = 0.72f),
                                            Color.White.copy(alpha = 0.24f)
                                        )
                                    ),
                                    shape = CircleShape
                                )
                                .padding(1.5.dp)
                                .clip(CircleShape)
                        ) {
                            Image(
                                painter = painterResource(id = GeoColors.LogoRes),
                                contentDescription = "GeoRing Home",
                                contentScale = ContentScale.Crop,
                                colorFilter = logoContrastFilter,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .scale(1.14f)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(
                                        SpanStyle(
                                            brush = glassChromeBrush,
                                            fontWeight = FontWeight.ExtraBold,
                                            shadow = Shadow(
                                                color = Color.White.copy(alpha = 0.28f),
                                                offset = Offset(0f, 1f),
                                                blurRadius = 8f
                                            )
                                        )
                                    ) {
                                        append("Geo")
                                    }
                                    withStyle(
                                        SpanStyle(
                                            brush = accentGlassBrush,
                                            fontWeight = FontWeight.ExtraBold,
                                            shadow = Shadow(
                                                color = activeTheme.accentColor.copy(alpha = 0.55f),
                                                offset = Offset(0f, 1f),
                                                blurRadius = 12f
                                            )
                                        )
                                    ) {
                                        append("Ring")
                                    }
                                },
                                fontSize = 23.sp,
                                lineHeight = 24.sp,
                                letterSpacing = (-0.6).sp
                            )
                            Text(
                                text = "by Prajwal R Bhat",
                                fontSize = 9.5.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.2.sp,
                                color = Color(0xFFB4BAC8),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    ThemeColorDropdownButton(
                        activeTheme = GeoColors.activeTheme,
                        onSelectTheme = { chosen ->
                            GeoThemeManager.select(context, chosen)
                        },
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(50),
                        accentTint = if (config.monitoringEnabled) GeoColors.NothingRed else null,
                        highlighted = config.monitoringEnabled,
                        modifier = Modifier.padding(end = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (config.monitoringEnabled) GeoColors.NothingRed
                                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    )
                            )
                            Text(
                                text = if (config.monitoringEnabled) "LIVE" else "IDLE",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp,
                                color = if (config.monitoringEnabled) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (currentScreen == GeoScreen.HOME) {
                Button(
                    onClick = { openNewZoneEditor() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GeoColors.NothingRed,
                        contentColor = GeoColors.OnAccent
                    ),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add Location",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        "ADD LOCATION",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.3.sp
                    )
                }
            }
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(top = 6.dp)
            ) {
                GeoRingerBottomBar(
                    selectedTab = currentScreen.name,
                    allPermissionsGranted = allPermissionsGranted,
                    onSelectHome = { currentScreen = GeoScreen.HOME },
                    onSelectActivity = { currentScreen = GeoScreen.ACTIVITY },
                    onSelectPermissions = { currentScreen = GeoScreen.PERMISSIONS },
                    onSelectAbout = { currentScreen = GeoScreen.ABOUT }
                )
            }
        }
    ) { innerPadding ->
        when (currentScreen) {
            GeoScreen.HOME -> HomeScreenContent(
                modifier = Modifier.padding(innerPadding),
                config = config,
                currentPhoneMode = currentPhoneMode,
                hasVibrationMotor = hasVibrationMotor,
                isDeviceLocationOn = isDeviceLocationOn,
                onTurnOnLocation = { requestTurnOnDeviceLocation() },
                availableUpdate = availableUpdate,
                onDownloadUpdate = { update ->
                    val opened = runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(update.downloadUrl)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }.isSuccess
                    if (!opened) {
                        scope.launch {
                            snackbarHostState.showSnackbar("Could not open browser for update link.")
                        }
                    }
                },
                onDismissUpdate = { update ->
                    GitHubUpdateChecker.dismissUpdate(context, update.tagName)
                    availableUpdate = null
                },
                permissionsList = permissionsList,
                allPermissionsGranted = allPermissionsGranted,
                onToggleMonitoring = { enable ->
                    scope.launch {
                        if (enable) {
                            if (!isDeviceLocationOn) {
                                snackbarHostState.showSnackbar("Turn on device location first.")
                                return@launch
                            }
                            if (!hasFineLocation || !hasDndPermission) {
                                snackbarHostState.showSnackbar("Grant required permissions first.")
                                return@launch
                            }
                            if (!config.hasAnyConfiguredZone) {
                                snackbarHostState.showSnackbar("Pin at least one location first.")
                                return@launch
                            }
                            store.update { it.copy(monitoringEnabled = true) }
                            geofenceManager.registerZones(store.config.value.zones)
                            ZoneMonitorService.start(context, ZoneMonitorService.ACTION_START_MONITORING)
                            store.appendLog("GeoRing enabled")
                        } else {
                            store.update {
                                it.copy(
                                    monitoringEnabled = false,
                                    activeZoneId = null,
                                    activeZoneLabel = "Monitoring Paused"
                                )
                            }
                            geofenceManager.unregisterAll()
                            ZoneMonitorService.stop(context)
                            store.appendLog("GeoRing paused")
                        }
                    }
                },
                onCheckNow = {
                    if (!isDeviceLocationOn) {
                        scope.launch {
                            snackbarHostState.showSnackbar("Device location is turned off.")
                        }
                    } else if (!hasFineLocation || !hasDndPermission) {
                        scope.launch {
                            snackbarHostState.showSnackbar("Grant required permissions first.")
                        }
                    } else if (!config.isRefreshingLocation) {
                        ZoneMonitorService.start(context, ZoneMonitorService.ACTION_CHECK_ONCE)
                        scope.launch {
                            delay(1_200)
                            currentPhoneMode = ringerController.getCurrentMode()
                            delay(2_500)
                            currentPhoneMode = ringerController.getCurrentMode()
                        }
                    }
                },
                onToggleZone = { zone, enabled ->
                    val updated = store.updateZone(zone.id) { it.copy(enabled = enabled) }
                    if (updated.monitoringEnabled) {
                        scope.launch { geofenceManager.registerZones(updated.zones) }
                    }
                },
                onEditZone = { zone -> openEditZoneEditor(zone) },
                onAddLocation = { openNewZoneEditor() },
                onSelectHome = { currentScreen = GeoScreen.HOME },
                onSelectActivity = { currentScreen = GeoScreen.ACTIVITY },
                onSelectPermissions = { currentScreen = GeoScreen.PERMISSIONS },
                onOpenAbout = { currentScreen = GeoScreen.ABOUT },
                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
            )

            GeoScreen.ACTIVITY -> ActivityScreenContent(
                modifier = Modifier.padding(innerPadding),
                config = config,
                allPermissionsGranted = allPermissionsGranted,
                onClearLog = { store.clearLog() },
                onSelectHome = { currentScreen = GeoScreen.HOME },
                onSelectActivity = { currentScreen = GeoScreen.ACTIVITY },
                onSelectPermissions = { currentScreen = GeoScreen.PERMISSIONS },
                onOpenAbout = { currentScreen = GeoScreen.ABOUT },
                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
            )

            GeoScreen.PERMISSIONS -> PermissionsScreenContent(
                modifier = Modifier.padding(innerPadding),
                permissionsList = permissionsList,
                allPermissionsGranted = allPermissionsGranted,
                isDeviceLocationOn = isDeviceLocationOn,
                onTurnOnLocation = { requestTurnOnDeviceLocation() },
                onSelectHome = { currentScreen = GeoScreen.HOME },
                onSelectActivity = { currentScreen = GeoScreen.ACTIVITY },
                onSelectPermissions = { currentScreen = GeoScreen.PERMISSIONS },
                onOpenAbout = { currentScreen = GeoScreen.ABOUT },
                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
            )

            GeoScreen.ABOUT -> AboutScreenContent(
                modifier = Modifier.padding(innerPadding),
                allPermissionsGranted = allPermissionsGranted,
                onSelectHome = { currentScreen = GeoScreen.HOME },
                onSelectActivity = { currentScreen = GeoScreen.ACTIVITY },
                onSelectPermissions = { currentScreen = GeoScreen.PERMISSIONS },
                onSelectAbout = { currentScreen = GeoScreen.ABOUT },
                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
            )
        }
        }
    }
}

@Composable
private fun LocationOffAlertCard(
    onTurnOnLocation: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = GeoColors.Coral.copy(alpha = 0.13f),
        border = BorderStroke(1.2.dp, GeoColors.Coral.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(GeoColors.Coral.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.LocationOff,
                        contentDescription = null,
                        tint = GeoColors.Coral,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Device Location Is Turned Off",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Turn on Location so GeoRing can detect your saved zones automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = onTurnOnLocation,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GeoColors.Coral,
                    contentColor = GeoColors.OnAccent
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Text("Turn On Location", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun UpdateAvailableBanner(
    update: GitHubUpdateInfo,
    onDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = GeoColors.NothingRed.copy(alpha = 0.14f),
        border = BorderStroke(1.2.dp, GeoColors.NothingRed.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(GeoColors.NothingRed.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Download,
                        contentDescription = null,
                        tint = GeoColors.NothingRed,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Update Available • ${update.tagName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = update.releaseNotes.ifBlank {
                            "A newer build of GeoRing is ready to download from GitHub."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD0D6E2),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onDownload,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GeoColors.NothingRed,
                        contentColor = GeoColors.OnAccent
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Text("Download Update", fontWeight = FontWeight.SemiBold)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.height(44.dp)
                ) {
                    Text("Later", color = Color(0xFFD0D6E2))
                }
            }
        }
    }
}

@Composable
private fun NoVibrationMotorCard() {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF1F1A10),
        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF59E0B).copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Vibration,
                    contentDescription = null,
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Vibration Mode Not Available",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "This device has no vibration motor. Vibrate mode is disabled—GeoRing uses Silent and Ring modes instead.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFDE68A),
                    lineHeight = 16.sp
                )
            }
        }
    }
}

@Composable
private fun HomeScreenContent(
    modifier: Modifier,
    config: AppStateConfig,
    currentPhoneMode: TargetRingerMode,
    hasVibrationMotor: Boolean,
    isDeviceLocationOn: Boolean,
    onTurnOnLocation: () -> Unit,
    availableUpdate: GitHubUpdateInfo?,
    onDownloadUpdate: (GitHubUpdateInfo) -> Unit,
    onDismissUpdate: (GitHubUpdateInfo) -> Unit,
    permissionsList: List<PermissionEntry>,
    allPermissionsGranted: Boolean,
    onToggleMonitoring: (Boolean) -> Unit,
    onCheckNow: () -> Unit,
    onToggleZone: (GeoZone, Boolean) -> Unit,
    onEditZone: (GeoZone) -> Unit,
    onAddLocation: () -> Unit,
    onSelectHome: () -> Unit,
    onSelectActivity: () -> Unit,
    onSelectPermissions: () -> Unit,
    onOpenAbout: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val activeAccent = if (config.monitoringEnabled) GeoColors.Coral else Color(0xFFC4C7D0)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val minViewportHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = minViewportHeight),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
        if (!isDeviceLocationOn) {
            LocationOffAlertCard(onTurnOnLocation = onTurnOnLocation)
        }

        if (availableUpdate != null) {
            UpdateAvailableBanner(
                update = availableUpdate,
                onDownload = { onDownloadUpdate(availableUpdate) },
                onDismiss = { onDismissUpdate(availableUpdate) }
            )
        }

        if (!hasVibrationMotor) {
            NoVibrationMotorCard()
        }

        // HERO LIVE STATUS WIDGET — Liquid Glass + Nothing Dot-Matrix
            LiquidGlassSurface(
                shape = RoundedCornerShape(28.dp),
                accentTint = if (config.monitoringEnabled) GeoColors.NothingRed else null,
                highlighted = config.monitoringEnabled,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    NothingDotGridBackdrop(
                        modifier = Modifier.matchParentSize(),
                        dotColor = Color.White.copy(alpha = 0.055f),
                        spacing = 14.dp
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (config.monitoringEnabled) GeoColors.NothingRed
                                            else Color(0xFF5A5D66)
                                        )
                                )
                                Text(
                                    text = if (config.monitoringEnabled) "MONITOR ACTIVE" else "MONITOR PAUSED",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.6.sp,
                                    color = Color(0xFFB5B7BF)
                                )
                            }

                            Switch(
                                checked = config.monitoringEnabled,
                                onCheckedChange = onToggleMonitoring,
                                colors = brandSwitchColors()
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = currentPhoneMode.label,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.6).sp,
                                    color = Color.White
                                )
                                Text(
                                    text = config.activeZoneLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = config.lastStatusDetail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFC4C7D0),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val refDist = config.nearestZoneDistanceMeters
                                val refName = config.nearestZoneName
                                if (refDist != null && refName != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Place,
                                            contentDescription = null,
                                            tint = GeoColors.activeTheme.onDarkContainerColor,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = run {
                                                val formattedDist = if (refDist >= 1000) {
                                                    String.format(Locale.US, "%.2f km", refDist / 1000.0)
                                                } else {
                                                    "$refDist m"
                                                }
                                                "Distance: $formattedDist from $refName"
                                            },
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.width(12.dp))

                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (config.monitoringEnabled) GeoColors.NothingRed
                                        else Color(0xFF222328)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = modeIconVector(currentPhoneMode),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.06f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
                            ) {
                                Text(
                                    text = "ZONES: %02d".format(config.zones.size),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.3.sp,
                                    color = Color(0xFFD1D3DA),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(enabled = !config.isRefreshingLocation) { onCheckNow() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (config.isRefreshingLocation) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(13.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.Black
                                        )
                                    } else {
                                        Icon(
                                            Icons.Rounded.Refresh,
                                            contentDescription = "Refresh",
                                            tint = Color.Black,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Text(
                                        text = if (config.isRefreshingLocation) "REFRESHING" else "REFRESH",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp,
                                        color = Color.Black
                                    )
                                }
                            }
                        }

                        if (config.monitoringEnabled) {
                            val snoozeContext = LocalContext.current
                            var clockTick by remember { mutableIntStateOf(0) }
                            LaunchedEffect(config.snoozeUntilMs) {
                                while (config.snoozeUntilMs > System.currentTimeMillis()) {
                                    delay(15_000L)
                                    clockTick++
                                }
                            }
                            @Suppress("UNUSED_EXPRESSION")
                            clockTick
                            val nowMs = System.currentTimeMillis()
                            val isSnoozed = config.snoozeUntilMs > nowMs

                            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                            if (isSnoozed) {
                                val minsLeft = maxOf(1L, ((config.snoozeUntilMs - nowMs) + 59_999L) / 60_000L)
                                val untilStr = remember(config.snoozeUntilMs) {
                                    SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(config.snoozeUntilMs))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Snooze,
                                            contentDescription = null,
                                            tint = GeoColors.activeTheme.onDarkContainerColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        val remText = if (minsLeft >= 60L) {
                                            val h = minsLeft / 60L
                                            val m = minsLeft % 60L
                                            if (m == 0L) "${h}h left" else "${h}h ${m}m left"
                                        } else {
                                            "${minsLeft}m left"
                                        }
                                        Text(
                                            text = "Paused • $remText (until $untilStr)",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = GeoColors.NothingRed,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable {
                                                ZoneMonitorService.start(
                                                    snoozeContext,
                                                    ZoneMonitorService.ACTION_RESUME_SNOOZE
                                                )
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Resume",
                                                tint = GeoColors.OnAccent,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "RESUME",
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 1.sp,
                                                color = GeoColors.OnAccent
                                            )
                                        }
                                    }
                                }
                            } else {
                                val snoozeOptions = remember {
                                    listOf(
                                        15 to "15m",
                                        30 to "30m",
                                        45 to "45m",
                                        60 to "1h",
                                        120 to "2h",
                                        180 to "3h",
                                        360 to "6h",
                                        540 to "9h",
                                        720 to "12h",
                                        1440 to "24h"
                                    )
                                }
                                var snoozeStepIndex by rememberSaveable { mutableIntStateOf(1) }
                                val clampedIndex = snoozeStepIndex.coerceIn(0, snoozeOptions.lastIndex)
                                val (selectedMinutes, selectedLabel) = snoozeOptions[clampedIndex]

                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Snooze,
                                                contentDescription = null,
                                                tint = GeoColors.activeTheme.onDarkContainerColor,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = "Pause / Snooze",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFFD0D4DE)
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = GeoColors.activeTheme.accentColor,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .clickable {
                                                    ZoneMonitorService.startSnooze(
                                                        snoozeContext,
                                                        selectedMinutes
                                                    )
                                                }
                                        ) {
                                            Text(
                                                text = "PAUSE $selectedLabel",
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.9.sp,
                                                color = GeoColors.OnAccent,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }

                                    Slider(
                                        value = clampedIndex.toFloat(),
                                        onValueChange = { snoozeStepIndex = it.roundToInt().coerceIn(0, snoozeOptions.lastIndex) },
                                        valueRange = 0f..snoozeOptions.lastIndex.toFloat(),
                                        steps = snoozeOptions.size - 2
                                    )

                                    BoxWithConstraints(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(24.dp)
                                    ) {
                                        val fraction = clampedIndex.toFloat() / snoozeOptions.lastIndex.toFloat()
                                        val badgeWidth = 48.dp
                                        val thumbInset = 10.dp
                                        val usableWidth = (maxWidth - thumbInset * 2).coerceAtLeast(0.dp)
                                        val thumbCenterX = thumbInset + usableWidth * fraction
                                        val badgeX = (thumbCenterX - badgeWidth / 2)
                                            .coerceIn(0.dp, (maxWidth - badgeWidth).coerceAtLeast(0.dp))

                                        if (clampedIndex > 1) {
                                            Text(
                                                "15m",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF9EA4B2),
                                                modifier = Modifier.align(Alignment.CenterStart)
                                            )
                                        }
                                        if (clampedIndex < snoozeOptions.lastIndex - 1) {
                                            Text(
                                                "24h",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF9EA4B2),
                                                modifier = Modifier.align(Alignment.CenterEnd)
                                            )
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = GeoColors.activeTheme.accentColor,
                                            modifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .offset(x = badgeX)
                                                .width(badgeWidth)
                                        ) {
                                            Text(
                                                text = selectedLabel,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = GeoColors.OnAccent,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

        // PERMISSIONS CARD ON HOME (shown ONLY when any permission is not granted)
        if (!allPermissionsGranted) {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    accentTint = GeoColors.NothingRed,
                    highlighted = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Permissions Needed",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Grant these to enable automatic mode switching. Once granted, they move to Menu → Permissions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        permissionsList.filter { !it.granted }.forEach { perm ->
                            PermissionItemRow(entry = perm)
                        }
                    }
                }
        }

        // SAVED LOCATIONS HEADER
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, start = 4.dp, end = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NothingSectionTag(
                    label = "SAVED ZONES",
                    trailing = "%02d".format(config.zones.size)
                )
                Text(
                    text = if (config.zones.isEmpty()) "NONE YET" else "TAP TO EDIT",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    letterSpacing = 1.2.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

        if (config.zones.isEmpty()) {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        NothingDotGridBackdrop(
                            modifier = Modifier.matchParentSize(),
                            dotColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.045f),
                            spacing = 14.dp
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(GeoColors.NothingRed.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Place,
                                    contentDescription = null,
                                    tint = GeoColors.NothingRed,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                text = "No Locations Yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                "Pin your classes, exam halls, or quiet spaces to switch ringer modes automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onAddLocation,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    "ADD FIRST LOCATION",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp
                                )
                            }
                        }
                    }
                }
        }

        // ZONE CARDS
        config.zones.forEach { zone ->
            val accent = modeAccentColor(zone.targetMode)
            val isCurrentlyActive = config.activeZoneId == zone.id

            LiquidGlassSurface(
                shape = RoundedCornerShape(26.dp),
                accentTint = if (isCurrentlyActive) GeoColors.NothingRed else null,
                highlighted = isCurrentlyActive,
                onClick = { onEditZone(zone) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (zone.enabled) GeoColors.Coral.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.surfaceVariant
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = zoneIconVector(zone.iconType),
                            contentDescription = null,
                            tint = if (zone.enabled) GeoColors.Coral else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(Modifier.width(14.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = zone.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = accent.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = zone.targetMode.label,
                                    color = accent,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }

                        val liveDistM = config.zoneDistancesMeters[zone.id]
                        val subtitle = buildString {
                            if (zone.isGpsConfigured) {
                                if (zone.isPolygonZone) {
                                    append("Outline (${zone.polygonPoints.size} corners)")
                                    if (liveDistM != null) {
                                        append(" • $liveDistM m away")
                                    }
                                } else {
                                    append("${zone.triggerRadiusMeters.roundToInt()} m radius")
                                    if (liveDistM != null) {
                                        append(" • $liveDistM m away")
                                    }
                                }
                            } else {
                                append("Tap to pin location")
                            }
                            if (zone.isWifiConfigured) {
                                append(" • ${zone.bssids.size} Wi-Fi APs")
                            }
                            if (zone.jammerSafeHold) {
                                append(" • Jammer-Safe")
                            }
                        }

                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    Switch(
                        checked = zone.enabled,
                        onCheckedChange = { checked -> onToggleZone(zone, checked) },
                        colors = brandSwitchColors()
                    )
                }
            }
        }

            }

            Spacer(Modifier.height(72.dp))
        }
    }
}

@Composable
private fun ActivityScreenContent(
    modifier: Modifier,
    config: AppStateConfig,
    allPermissionsGranted: Boolean,
    onClearLog: () -> Unit,
    onSelectHome: () -> Unit,
    onSelectActivity: () -> Unit,
    onSelectPermissions: () -> Unit,
    onOpenAbout: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val fmt = remember { SimpleDateFormat("hh:mm:ss a • dd MMM", Locale.getDefault()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp)
    ) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(GeoColors.Coral)
                                )
                                Text(
                                    text = "Recent Activity",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (config.activityLog.isNotEmpty()) {
                                TextButton(onClick = onClearLog) {
                                    Text("Clear", color = GeoColors.Coral, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        if (config.activityLog.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = GeoColors.Coral,
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = "No activity yet",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Automatic ringer switches and location checks will appear here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                            val entries = config.activityLog
                            entries.forEachIndexed { idx, entry ->
                                val prevOlder = entries.getOrNull(idx + 1)
                                val elapsedText = prevOlder?.let { older ->
                                    val deltaSec = ((entry.timestampMs - older.timestampMs) / 1000L).coerceAtLeast(0L)
                                    when {
                                        deltaSec < 60L -> "+${deltaSec}s"
                                        deltaSec < 3600L -> "+${deltaSec / 60}m ${deltaSec % 60}s"
                                        else -> "+${deltaSec / 3600}h ${(deltaSec % 3600) / 60}m"
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.White.copy(alpha = 0.05f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 11.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 6.dp)
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(GeoColors.Coral)
                                        )
                                        Spacer(Modifier.width(11.dp))
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = entry.message,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color.White,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (entry.mode != null) {
                                                    Spacer(Modifier.width(8.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = GeoColors.activeTheme.accentColor.copy(alpha = 0.22f),
                                                        border = BorderStroke(
                                                            1.dp,
                                                            GeoColors.activeTheme.onDarkContainerColor.copy(alpha = 0.45f)
                                                        )
                                                    ) {
                                                        Text(
                                                            text = entry.mode.label.uppercase(),
                                                            fontFamily = FontFamily.Monospace,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            letterSpacing = 0.8.sp,
                                                            color = GeoColors.activeTheme.onDarkContainerColor,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Schedule,
                                                    contentDescription = null,
                                                    tint = GeoColors.activeTheme.onDarkContainerColor,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = if (elapsedText != null) {
                                                        "${fmt.format(Date(entry.timestampMs))} • $elapsedText"
                                                    } else {
                                                        fmt.format(Date(entry.timestampMs))
                                                    },
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 11.sp,
                                                    color = Color(0xFFD0D4DE)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            }
                        }
            }
        }
    }
}

@Composable
private fun PermissionsScreenContent(
    modifier: Modifier,
    permissionsList: List<PermissionEntry>,
    allPermissionsGranted: Boolean,
    isDeviceLocationOn: Boolean,
    onTurnOnLocation: () -> Unit,
    onSelectHome: () -> Unit,
    onSelectActivity: () -> Unit,
    onSelectPermissions: () -> Unit,
    onOpenAbout: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val minViewportHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = minViewportHeight),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
        if (!isDeviceLocationOn) {
            LocationOffAlertCard(onTurnOnLocation = onTurnOnLocation)
        }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = if (allPermissionsGranted) {
                    Color(0xFF0E2218)
                } else {
                    Color(0xFF261214)
                },
                contentColor = Color.White,
                border = BorderStroke(
                    1.dp,
                    if (allPermissionsGranted) GeoColors.Mint.copy(alpha = 0.45f)
                    else GeoColors.Coral.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (allPermissionsGranted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = if (allPermissionsGranted) GeoColors.Mint else GeoColors.Coral,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (allPermissionsGranted) {
                                "All Permissions Granted"
                            } else {
                                "Action Required"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = if (allPermissionsGranted) {
                                "Every required permission is active and confirmed."
                            } else {
                                "Grant the remaining permissions below so GeoRing can run reliably."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD0D6E2)
                        )
                    }
                }
            }

            LiquidGlassSurface(
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    permissionsList.forEach { perm ->
                        PermissionItemRow(entry = perm, showGrantedBadge = true)
                    }
                }
            }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PermissionItemRow(
    entry: PermissionEntry,
    showGrantedBadge: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = if (entry.granted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (entry.granted) GeoColors.Mint else GeoColors.Coral,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(entry.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(
                    entry.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (!entry.granted) {
            OutlinedButton(
                onClick = entry.onGrant,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, GeoColors.Coral)
            ) {
                Text("Grant", color = GeoColors.Coral, fontWeight = FontWeight.SemiBold)
            }
        } else if (showGrantedBadge) {
            Surface(
                shape = RoundedCornerShape(50),
                color = GeoColors.Mint.copy(alpha = 0.15f)
            ) {
                Text(
                    text = "Granted",
                    color = GeoColors.Mint,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}


@Composable
private fun ThemeColorDropdownButton(
    activeTheme: AppAccentTheme,
    onSelectTheme: (AppAccentTheme) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(50),
            accentTint = activeTheme.accentColor,
            highlighted = expanded,
            onClick = { expanded = true }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(activeTheme.accentColor)
                        .border(1.dp, Color.White.copy(alpha = 0.75f), CircleShape)
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Theme Colour",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.width(262.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFA111318),
                shadowElevation = 14.dp,
                border = BorderStroke(
                    width = 1.25.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.30f),
                            activeTheme.accentColor.copy(alpha = 0.45f),
                            Color.White.copy(alpha = 0.14f)
                        )
                    )
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)) {
                        NothingSectionTag(
                            label = "THEME COLOUR",
                            dotColor = activeTheme.accentColor
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                    AppAccentTheme.entries.forEach { theme ->
                        val isSelected = theme == activeTheme
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) Color(0xFF1D2230) else Color(0xFF181B22),
                            border = BorderStroke(
                                if (isSelected) 1.5.dp else 1.dp,
                                if (isSelected) {
                                    theme.accentColor.copy(alpha = 0.85f)
                                } else {
                                    Color.White.copy(alpha = 0.12f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    expanded = false
                                    onSelectTheme(theme)
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(theme.accentColor)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.45f),
                                            shape = CircleShape
                                        )
                                )
                                Text(
                                    text = theme.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = theme.onDarkContainerColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.padding(vertical = 2.dp)
                    )

                    Text(
                        text = "Changing the theme colour updates the app immediately and syncs your home-screen app icon in the background.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD0D4DE),
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
