package com.georinger.app.ui

import android.annotation.SuppressLint
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.georinger.app.data.GeoPoint
import com.georinger.app.data.GeoZone
import com.georinger.app.data.TargetRingerMode
import com.georinger.app.data.ZoneIconType
import com.georinger.app.location.WifiBssidScanner
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZoneEditorSheet(
    initialZone: GeoZone?,
    hasFineLocation: Boolean,
    hasVibrationMotor: Boolean = true,
    onDismiss: () -> Unit,
    onSave: (GeoZone) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val wifiScanner = remember { WifiBssidScanner(context) }

    val isNew = initialZone == null
    var name by remember { mutableStateOf(initialZone?.name ?: "") }
    var iconType by remember { mutableStateOf(initialZone?.iconType ?: ZoneIconType.PIN) }
    val initialModeResolved = when {
        initialZone?.targetMode == TargetRingerMode.VIBRATE && !hasVibrationMotor -> TargetRingerMode.SILENT
        initialZone != null -> initialZone.targetMode
        hasVibrationMotor -> TargetRingerMode.VIBRATE
        else -> TargetRingerMode.SILENT
    }
    var targetMode by remember { mutableStateOf(initialModeResolved) }
    var lat by remember { mutableStateOf(initialZone?.latitude) }
    var lng by remember { mutableStateOf(initialZone?.longitude) }
    var coordsInput by remember {
        mutableStateOf(
            if (initialZone?.latitude != null && initialZone.longitude != null) {
                "${"%.6f".format(initialZone.latitude)}, ${"%.6f".format(initialZone.longitude)}"
            } else ""
        )
    }
    var radius by remember { mutableFloatStateOf(initialZone?.triggerRadiusMeters ?: 30f) }
    var polygonPoints by remember { mutableStateOf(initialZone?.polygonPoints ?: emptyList()) }
    var jammerSafe by remember { mutableStateOf(initialZone?.jammerSafeHold ?: false) }
    var bssids by remember { mutableStateOf(initialZone?.bssids ?: emptySet()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var showMapPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var isRecordingWifi by remember { mutableStateOf(false) }
    var wifiOffWarningVisible by remember { mutableStateOf(false) }
    var recordingSecondsLeft by remember { mutableIntStateOf(0) }
    var recordingJob by remember { mutableStateOf<Job?>(null) }

    val saveCurrentZone: () -> Unit = {
        val cleanName = name.trim().ifBlank { "Unnamed Zone" }
        val parsed = parseCoordinatesOrMapsUrl(coordsInput)
        val finalLat = lat ?: parsed?.first
        val finalLng = lng ?: parsed?.second
        val resultZone = (initialZone ?: GeoZone(name = cleanName)).copy(
            name = cleanName,
            iconType = iconType,
            targetMode = targetMode,
            latitude = finalLat,
            longitude = finalLng,
            triggerRadiusMeters = radius,
            polygonPoints = polygonPoints,
            jammerSafeHold = jammerSafe,
            bssids = bssids
        )
        recordingJob?.cancel()
        onSave(resultZone)
    }

    if (showMapPicker) {
        MapPickerDialog(
            zoneName = name.ifBlank { "New Location" },
            initialLat = lat,
            initialLng = lng,
            radiusMeters = radius,
            initialPolygon = polygonPoints,
            onDismiss = { showMapPicker = false },
            onConfirm = { newLat, newLng, newPolygon ->
                lat = newLat
                lng = newLng
                polygonPoints = newPolygon
                coordsInput = "${"%.6f".format(newLat)}, ${"%.6f".format(newLng)}"
                statusMessage = if (newPolygon.size >= 3) {
                    "Building outline saved (${newPolygon.size} corners)."
                } else {
                    "Location pinned on map."
                }
                showMapPicker = false
            }
        )
    }

    if (showDeleteConfirm && !isNew && onDelete != null && initialZone != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = Color(0xFF151820),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFD0D5E0),
            title = {
                Text(
                    text = "Delete ${name.ifBlank { initialZone.name }}?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text("This saved location and its boundary will be permanently removed from GeoRing.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        recordingJob?.cancel()
                        onDelete(initialZone.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = Color(0xFFC4C7D0))
                }
            }
        )
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            containerColor = Color(0xFF151820),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFD0D5E0),
            title = {
                Text(
                    text = if (isNew) "Discard new location?" else "Discard changes?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    if (isNew) {
                        "Your unsaved location details will be lost if you exit now."
                    } else {
                        "Any unsaved edits to this location will be lost if you exit now."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirm = false
                        recordingJob?.cancel()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Exit", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text("Keep Editing", color = Color(0xFFC4C7D0))
                }
            }
        )
    }

    Dialog(
        onDismissRequest = { showExitConfirm = true },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Pinned top header bar: Add Location [Cancel] [Save]  |  Edit Location [Delete] [Cancel] [Save]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isNew) "Add Location" else "Edit Location",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!isNew && onDelete != null) {
                        OutlinedButton(
                            onClick = { showDeleteConfirm = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 0.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Delete location",
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { showExitConfirm = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color(0xFFD5D9E2)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text(
                            text = "Cancel",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    Button(
                        onClick = saveCurrentZone,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GeoColors.activeTheme.accentColor,
                            contentColor = GeoColors.OnAccent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text(
                            text = "Save",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(top = 14.dp, bottom = 64.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Location Name") },
                placeholder = { Text("e.g. Library, Lab Block, Exam Hall") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                "Category",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ZoneIconType.entries.forEach { type ->
                    FilterChip(
                        selected = iconType == type,
                        onClick = { iconType = type },
                        label = { Text(type.label) },
                        leadingIcon = {
                            Icon(
                                imageVector = zoneIconVector(type),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }

            Text(
                "Switch Phone Mode To",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    TargetRingerMode.VIBRATE,
                    TargetRingerMode.SILENT,
                    TargetRingerMode.RING
                ).forEach { mode ->
                    val modeSupported = mode != TargetRingerMode.VIBRATE || hasVibrationMotor
                    FilterChip(
                        selected = targetMode == mode && modeSupported,
                        enabled = modeSupported,
                        onClick = { if (modeSupported) targetMode = mode },
                        label = { Text(mode.label, maxLines = 1) },
                        leadingIcon = {
                            Icon(
                                imageVector = modeIconVector(mode),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (!hasVibrationMotor) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF231D12),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Vibration mode is not available on this device (no vibration motor detected). Silent and Ring modes work normally.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFDE68A),
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Set GPS Coordinates",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showMapPicker = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pick on Map")
                        }

                        OutlinedButton(
                            onClick = {
                                if (!hasFineLocation) {
                                    statusMessage = "Grant Fine Location permission first."
                                } else {
                                    scope.launch {
                                        @SuppressLint("MissingPermission")
                                        val loc = runCatching {
                                            LocationServices.getFusedLocationProviderClient(context)
                                                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                                                .await()
                                        }.getOrNull()
                                        if (loc != null) {
                                            lat = loc.latitude
                                            lng = loc.longitude
                                            coordsInput = "${"%.6f".format(loc.latitude)}, ${"%.6f".format(loc.longitude)}"
                                            statusMessage = "Captured current GPS (±${loc.accuracy.toInt()} m)."
                                        } else {
                                            statusMessage = "No GPS fix right now. Use Pick on Map instead."
                                        }
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Current GPS")
                        }
                    }

                    OutlinedTextField(
                        value = coordsInput,
                        onValueChange = { raw ->
                            coordsInput = raw
                            val parsed = parseCoordinatesOrMapsUrl(raw)
                            if (parsed != null) {
                                lat = parsed.first
                                lng = parsed.second
                                statusMessage = "Coordinates recognized."
                            }
                        },
                        label = { Text("Or paste Lat, Lng / Google Maps link") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (polygonPoints.size >= 3) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Building Outline Active",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = GeoColors.activeTheme.accentColor
                                )
                                Text(
                                    "${polygonPoints.size} corners pinned on map",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { polygonPoints = emptyList() }) {
                                Text("Use Radius Instead", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Trigger Radius", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "${radius.roundToInt()} m",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    val radiusStops = remember {
                        listOf(0, 5, 10, 15, 20, 30, 40, 50, 60, 70, 80, 90, 100, 125, 150, 175, 200, 225, 250)
                    }
                    val currentRadiusInt = radius.roundToInt().coerceIn(0, 250)
                    val selectedIdx = radiusStops.indices.minByOrNull {
                        kotlin.math.abs(radiusStops[it] - currentRadiusInt)
                    } ?: 0
                    val snappedRadius = radiusStops[selectedIdx]

                    Slider(
                        value = selectedIdx.toFloat(),
                        onValueChange = { rawIdx ->
                            val idx = rawIdx.roundToInt().coerceIn(0, radiusStops.lastIndex)
                            radius = radiusStops[idx].toFloat()
                        },
                        valueRange = 0f..radiusStops.lastIndex.toFloat(),
                        steps = radiusStops.size - 2
                    )
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                    ) {
                        val fraction = selectedIdx.toFloat() / radiusStops.lastIndex.toFloat()
                        val badgeWidth = 54.dp
                        val thumbInset = 10.dp
                        val usableWidth = (maxWidth - thumbInset * 2).coerceAtLeast(0.dp)
                        val thumbCenterX = thumbInset + usableWidth * fraction
                        val badgeX = (thumbCenterX - badgeWidth / 2)
                            .coerceIn(0.dp, (maxWidth - badgeWidth).coerceAtLeast(0.dp))

                        if (selectedIdx > 2) {
                            Text(
                                "0 m",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterStart)
                            )
                        }
                        if (selectedIdx < radiusStops.lastIndex - 2) {
                            Text(
                                "250 m",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                text = "$snappedRadius m",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = GeoColors.OnAccent,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                            )
                        }
                    }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = GeoColors.Coral,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Jammer-Safe Hold", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Stay ${targetMode.label} if GPS signal drops indoors",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(checked = jammerSafe, onCheckedChange = { jammerSafe = it })
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Passive Wi-Fi Boost (${bssids.size} APs saved)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Increases indoor accuracy when GPS weakens. Your phone's Wi-Fi needs to be switched ON for scanning, though you don't need to connect to any network.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (wifiOffWarningVisible) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF2B2006),
                            border = BorderStroke(1.dp, Color(0xFFFACC15).copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = Color(0xFFFACC15),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Phone Wi-Fi is off — switch on Wi-Fi (no connection needed) for better and more accurate results.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFFFFF3B0),
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                    if (isRecordingWifi) {
                        LinearProgressIndicator(
                            progress = { (45 - recordingSecondsLeft) / 45f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                recordingJob?.cancel()
                                isRecordingWifi = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Stop (${recordingSecondsLeft}s left • ${bssids.size} APs)")
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (!hasFineLocation) {
                                        statusMessage = "Grant Fine Location permission first."
                                    } else {
                                        val wifiOn = wifiScanner.isWifiEnabled()
                                        wifiOffWarningVisible = !wifiOn
                                        if (!wifiOn) {
                                            val msg = "Wi-Fi is off — switch on phone Wi-Fi for better and more accurate results."
                                            statusMessage = msg
                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                        } else {
                                            statusMessage = null
                                        }
                                        isRecordingWifi = true
                                        recordingSecondsLeft = 45
                                        recordingJob = scope.launch {
                                            val collected = bssids.toMutableSet()
                                            for (sec in 45 downTo 1) {
                                                recordingSecondsLeft = sec
                                                val currentlyOn = wifiScanner.isWifiEnabled()
                                                wifiOffWarningVisible = !currentlyOn
                                                if (sec % 5 == 0 || sec == 45) wifiScanner.triggerScan()
                                                wifiScanner.getVisibleAccessPoints(-75)
                                                    .forEach { collected.add(it.bssid) }
                                                bssids = collected.toSet()
                                                delay(1_000)
                                            }
                                            isRecordingWifi = false
                                            statusMessage = "Saved ${bssids.size} Wi-Fi APs."
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Scan Wi-Fi")
                            }
                            if (bssids.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { bssids = emptySet() },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Clear")
                                }
                            }
                        }
                    }
                }
            }

            if (statusMessage != null) {
                Text(
                    text = statusMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            }
        }
        }
    }
}

fun parseCoordinatesOrMapsUrl(input: String): Pair<Double, Double>? {
    val regex = Regex("(-?\\d{1,2}\\.\\d{3,})\\s*,\\s*(-?\\d{1,3}\\.\\d{3,})")
    val match = regex.find(input) ?: return null
    val lat = match.groupValues[1].toDoubleOrNull() ?: return null
    val lng = match.groupValues[2].toDoubleOrNull() ?: return null
    if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
    return lat to lng
}
