package com.georinger.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.location.Geocoder
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Undo
import com.georinger.app.data.GeoPoint
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

private data class PlaceSuggestion(
    val title: String,
    val subtitle: String,
    val lat: Double,
    val lng: Double
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapPickerDialog(
    zoneName: String,
    initialLat: Double?,
    initialLng: Double?,
    radiusMeters: Float,
    initialPolygon: List<GeoPoint> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (Double, Double, List<GeoPoint>) -> Unit
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val scope = rememberCoroutineScope()

    var isOutlineMode by remember { mutableStateOf(initialPolygon.size >= 3) }
    var polygonPoints by remember { mutableStateOf(initialPolygon) }
    val startLat = initialLat ?: initialPolygon.takeIf { it.isNotEmpty() }?.map { it.latitude }?.average() ?: 12.9716
    val startLng = initialLng ?: initialPolygon.takeIf { it.isNotEmpty() }?.map { it.longitude }?.average() ?: 77.5946

    var pickedLat by remember { mutableDoubleStateOf(startLat) }
    var pickedLng by remember { mutableDoubleStateOf(startLng) }
    var hasUserPicked by remember { mutableStateOf(initialLat != null && initialLng != null) }
    var isSatellite by remember { mutableStateOf(initialPolygon.size >= 3) }

    var searchQuery by remember { mutableStateOf("") }
    var suppressNextAutocomplete by remember { mutableStateOf(false) }
    var isSearching by remember { mutableStateOf(false) }
    var suggestions by remember { mutableStateOf<List<PlaceSuggestion>>(emptyList()) }
    var showDropdown by remember { mutableStateOf(false) }
    var searchStatus by remember {
        mutableStateOf(
            if (initialPolygon.size >= 3) {
                "Tap 3+ corners around the building roof to outline it."
            } else {
                "Search a place or pan the map, then tap the exact building."
            }
        )
    }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    // If no initial coordinates, try centering on the phone's last known location
    LaunchedEffect(Unit) {
        if (initialLat == null || initialLng == null) {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                runCatching {
                    val loc = LocationServices.getFusedLocationProviderClient(context)
                        .lastLocation
                        .await()
                    if (loc != null) {
                        pickedLat = loc.latitude
                        pickedLng = loc.longitude
                        webViewRef?.evaluateJavascript(
                            "centerMap(${loc.latitude}, ${loc.longitude}, 16, false);",
                            null
                        )
                    }
                }
            }
        }
    }

    // Live Google Maps-style autocomplete suggestions as the user types
    LaunchedEffect(searchQuery) {
        if (suppressNextAutocomplete) {
            suppressNextAutocomplete = false
            return@LaunchedEffect
        }
        val trimmed = searchQuery.trim()
        if (trimmed.length < 2) {
            suggestions = emptyList()
            showDropdown = false
            isSearching = false
            return@LaunchedEffect
        }
        delay(320)
        isSearching = true
        val results = fetchPlaceSuggestions(context, trimmed, pickedLat, pickedLng)
        suggestions = results
        showDropdown = results.isNotEmpty()
        isSearching = false
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                webViewRef?.stopLoading()
                webViewRef?.destroy()
            }
            webViewRef = null
        }
    }

    fun selectSuggestion(place: PlaceSuggestion) {
        suppressNextAutocomplete = true
        searchQuery = place.title
        suggestions = emptyList()
        showDropdown = false
        keyboardController?.hide()
        pickedLat = place.lat
        pickedLng = place.lng
        if (!isOutlineMode) {
            hasUserPicked = true
            searchStatus = "Pinned ${place.title}. Tap the map to fine-tune if needed."
        } else {
            searchStatus = "Centered on ${place.title}. Tap 3+ corners of the building."
        }
        val placePin = if (isOutlineMode) "false" else "true"
        webViewRef?.evaluateJavascript(
            "centerMap(${place.lat}, ${place.lng}, 19, $placePin);",
            null
        )
    }

    fun performManualSearch() {
        val q = searchQuery.trim()
        if (q.isEmpty()) return
        keyboardController?.hide()
        isSearching = true
        searchStatus = "Searching..."
        scope.launch {
            val results = fetchPlaceSuggestions(context, q, pickedLat, pickedLng)
            isSearching = false
            if (results.isNotEmpty()) {
                suggestions = results
                showDropdown = true
                searchStatus = "Select a matching place below."
            } else {
                suggestions = emptyList()
                showDropdown = false
                searchStatus = "No match found. Try adding your city name or pan manually."
            }
        }
    }

    fun jumpToMyLocation() {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) {
            searchStatus = "Grant Fine Location permission to center on your current spot."
            return
        }
        scope.launch {
            val loc = runCatching {
                LocationServices.getFusedLocationProviderClient(context).lastLocation.await()
            }.getOrNull()
            if (loc != null) {
                pickedLat = loc.latitude
                pickedLng = loc.longitude
                if (!isOutlineMode) hasUserPicked = true
                showDropdown = false
                searchStatus = if (isOutlineMode) {
                    "Centered on your location. Tap 3+ corners around the building."
                } else {
                    "Centered on your current location."
                }
                val placePin = if (isOutlineMode) "false" else "true"
                webViewRef?.evaluateJavascript(
                    "centerMap(${loc.latitude}, ${loc.longitude}, 19, $placePin);",
                    null
                )
            } else {
                searchStatus = "Could not read GPS right now. Ensure Location is ON."
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Column {
                            Text(
                                text = "Pin $zoneName",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isOutlineMode) {
                                    if (polygonPoints.size >= 3) {
                                        "Building outline • ${polygonPoints.size} corners"
                                    } else {
                                        "Tap ${3 - polygonPoints.size} more corner${if (3 - polygonPoints.size == 1) "" else "s"} on map"
                                    }
                                } else if (hasUserPicked) {
                                    "${"%.5f".format(pickedLat)}, ${"%.5f".format(pickedLng)} • ${radiusMeters.toInt()} m"
                                } else {
                                    "Zone radius: ${radiusMeters.toInt()} m"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close")
                        }
                    },
                    actions = {
                        val canConfirm = if (isOutlineMode) polygonPoints.size >= 3 else hasUserPicked
                        Button(
                            onClick = {
                                if (isOutlineMode && polygonPoints.size >= 3) {
                                    val cLat = polygonPoints.map { it.latitude }.average()
                                    val cLng = polygonPoints.map { it.longitude }.average()
                                    onConfirm(cLat, cLng, polygonPoints)
                                } else {
                                    onConfirm(pickedLat, pickedLng, emptyList())
                                }
                            },
                            enabled = canConfirm,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GeoColors.Coral,
                                contentColor = GeoColors.OnAccent
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.padding(end = 10.dp)
                        ) {
                            Text("Confirm", fontWeight = FontWeight.SemiBold)
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Search Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search place, college, or address...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GeoColors.Coral,
                            cursorColor = GeoColors.Coral
                        ),
                        trailingIcon = {
                            if (isSearching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = GeoColors.Coral
                                )
                            } else if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        searchQuery = ""
                                        suggestions = emptyList()
                                        showDropdown = false
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { performManualSearch() }),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { performManualSearch() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GeoColors.Coral,
                            contentColor = GeoColors.OnAccent
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search")
                    }
                }

                // Shape mode switcher: Circle (Radius) vs Building Outline (Polygon)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = {
                            if (isOutlineMode) {
                                isOutlineMode = false
                                searchStatus = "Tap anywhere on the map to pin the center."
                                webViewRef?.evaluateJavascript("setMode('circle');", null)
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (!isOutlineMode) GeoColors.Coral else GeoColors.CharcoalSurface,
                        border = BorderStroke(1.dp, if (!isOutlineMode) GeoColors.Coral else GeoColors.GraphiteBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Circle (Radius)",
                            color = if (!isOutlineMode) GeoColors.OnAccent else Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        onClick = {
                            if (!isOutlineMode) {
                                isOutlineMode = true
                                if (!isSatellite) {
                                    isSatellite = true
                                    webViewRef?.evaluateJavascript("setLayer('y');", null)
                                }
                                searchStatus = "Tap 3+ corners around the building roof to outline it."
                                webViewRef?.evaluateJavascript("setMode('polygon');", null)
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isOutlineMode) GeoColors.Coral else GeoColors.CharcoalSurface,
                        border = BorderStroke(1.dp, if (isOutlineMode) GeoColors.Coral else GeoColors.GraphiteBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Building Outline",
                            color = if (isOutlineMode) GeoColors.OnAccent else Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Text(
                    text = searchStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )

                // Embedded Google Maps Tile Viewer + Floating Autocomplete Dropdown
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            @SuppressLint("SetJavaScriptEnabled")
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                setBackgroundColor(AndroidColor.parseColor("#15161A"))
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.loadsImagesAutomatically = true
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                settings.cacheMode = WebSettings.LOAD_DEFAULT
                                webChromeClient = WebChromeClient()
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        // Never jump out to the external Google Maps app or browser
                                        return true
                                    }
                                }
                                addJavascriptInterface(
                                    object {
                                        @JavascriptInterface
                                        fun onLocationPicked(lat: Double, lng: Double) {
                                            mainHandler.post {
                                                pickedLat = lat
                                                pickedLng = lng
                                                hasUserPicked = true
                                                showDropdown = false
                                            }
                                        }

                                        @JavascriptInterface
                                        fun onPolygonChanged(jsonStr: String) {
                                            mainHandler.post {
                                                val parsed = runCatching {
                                                    val arr = JSONArray(jsonStr)
                                                    buildList {
                                                        for (i in 0 until arr.length()) {
                                                            val o = arr.getJSONObject(i)
                                                            add(GeoPoint(o.getDouble("lat"), o.getDouble("lng")))
                                                        }
                                                    }
                                                }.getOrDefault(emptyList())
                                                polygonPoints = parsed
                                                showDropdown = false
                                                searchStatus = if (parsed.size >= 3) {
                                                    "Outline ready (${parsed.size} corners). Tap more corners or press Confirm."
                                                } else {
                                                    "Tap ${3 - parsed.size} more corner${if (3 - parsed.size == 1) "" else "s"} around the building."
                                                }
                                            }
                                        }
                                    },
                                    "AndroidBridge"
                                )
                                loadDataWithBaseURL(
                                    "https://maps.google.com/",
                                    buildGoogleMapsPickerHtml(
                                        lat = pickedLat,
                                        lng = pickedLng,
                                        radiusMeters = radiusMeters,
                                        zoom = if (hasUserPicked || polygonPoints.isNotEmpty()) 19 else 14,
                                        showPin = hasUserPicked && !isOutlineMode,
                                        initialMode = if (isOutlineMode) "polygon" else "circle",
                                        initialLayer = if (isSatellite) "y" else "m",
                                        initialPolygon = polygonPoints
                                    ),
                                    "text/html",
                                    "UTF-8",
                                    null
                                )
                                webViewRef = this
                            }
                        }
                    )

                    // Google Maps-style Autocomplete Dropdown floating cleanly below search bar
                    if (showDropdown && suggestions.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, GeoColors.Coral.copy(alpha = 0.45f)),
                            shadowElevation = 10.dp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .heightIn(max = 270.dp)
                                .zIndex(10f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                suggestions.forEachIndexed { idx, place ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { selectSuggestion(place) }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Place,
                                            contentDescription = null,
                                            tint = GeoColors.Coral,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = place.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (place.subtitle.isNotBlank()) {
                                                Text(
                                                    text = place.subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    if (idx < suggestions.lastIndex) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Floating in-map controls: Map/Satellite toggle + My Location
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Surface(
                            onClick = {
                                isSatellite = !isSatellite
                                val layer = if (isSatellite) "y" else "m"
                                webViewRef?.evaluateJavascript("setLayer('$layer');", null)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = GeoColors.CharcoalSurface.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, GeoColors.GraphiteBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Layers,
                                    contentDescription = "Switch map view",
                                    tint = GeoColors.Coral,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isSatellite) "Map" else "Satellite",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Surface(
                            onClick = { jumpToMyLocation() },
                            shape = RoundedCornerShape(12.dp),
                            color = GeoColors.CharcoalSurface.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, GeoColors.GraphiteBorder)
                        ) {
                            Box(
                                modifier = Modifier.padding(10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MyLocation,
                                    contentDescription = "My Location",
                                    tint = GeoColors.Coral,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Outline mode controls: Undo last corner / Clear all corners
                    if (isOutlineMode && polygonPoints.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = {
                                    webViewRef?.evaluateJavascript("undoPolygonPoint();", null)
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = GeoColors.CharcoalSurface.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, GeoColors.GraphiteBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Undo,
                                        contentDescription = "Undo corner",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text("Undo", color = Color.White, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            Surface(
                                onClick = {
                                    webViewRef?.evaluateJavascript("clearPolygonPoints();", null)
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = GeoColors.CharcoalSurface.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, GeoColors.GraphiteBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Clear outline",
                                        tint = GeoColors.Coral,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text("Clear", color = Color.White, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }


            }
        }
    }
}

private suspend fun fetchPlaceSuggestions(
    context: Context,
    query: String,
    biasLat: Double,
    biasLng: Double
): List<PlaceSuggestion> = withContext(Dispatchers.IO) {
    val results = mutableListOf<PlaceSuggestion>()

    // 1. Fast typeahead place search via Photon (biased to current map area)
    runCatching {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = URL("https://photon.komoot.io/api/?q=$encoded&limit=6&lat=$biasLat&lon=$biasLng")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("User-Agent", "GeoRingAndroidApp")
            connectTimeout = 5_000
            readTimeout = 5_000
        }
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val features = JSONObject(body).optJSONArray("features") ?: JSONArray()
        for (i in 0 until features.length()) {
            val feat = features.getJSONObject(i)
            val coords = feat.getJSONObject("geometry").getJSONArray("coordinates")
            val lng = coords.getDouble(0)
            val lat = coords.getDouble(1)
            val props = feat.getJSONObject("properties")
            val name = props.optString("name").ifBlank { props.optString("street") }
            val parts = listOf(
                props.optString("district"),
                props.optString("locality"),
                props.optString("city"),
                props.optString("state"),
                props.optString("country")
            ).filter { it.isNotBlank() && it != name }.distinct()
            val title = name.ifBlank { parts.firstOrNull() ?: query }
            val subtitle = parts.joinToString(", ")
            results.add(PlaceSuggestion(title, subtitle, lat, lng))
        }
    }

    // 2. Also check Android's built-in Google Geocoder if fewer than 3 matches
    if (results.size < 3) {
        runCatching {
            if (Geocoder.isPresent()) {
                val geocoder = Geocoder(context, Locale.getDefault())
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocationName(query, 5).orEmpty()
                addresses.forEach { addr ->
                    val title = addr.featureName
                        ?.takeIf { it.isNotBlank() }
                        ?: addr.getAddressLine(0)
                        ?: query
                    val subtitle = addr.getAddressLine(0)
                        ?.takeIf { it != title }
                        ?: listOfNotNull(addr.subLocality, addr.locality, addr.adminArea)
                            .joinToString(", ")
                    results.add(PlaceSuggestion(title, subtitle, addr.latitude, addr.longitude))
                }
            }
        }
    }

    // 3. Fallback to Nominatim if still empty
    if (results.isEmpty()) {
        runCatching {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val url = URL("https://nominatim.openstreetmap.org/search?format=json&limit=5&q=$encoded")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("User-Agent", "GeoRingAndroidApp")
                connectTimeout = 6_000
                readTimeout = 6_000
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONArray(body)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val full = obj.optString("display_name", query)
                val split = full.split(",").map { it.trim() }
                val title = split.firstOrNull().orEmpty().ifBlank { query }
                val subtitle = split.drop(1).take(3).joinToString(", ")
                results.add(
                    PlaceSuggestion(
                        title = title,
                        subtitle = subtitle,
                        lat = obj.getDouble("lat"),
                        lng = obj.getDouble("lon")
                    )
                )
            }
        }
    }

    results
        .distinctBy { "${it.title.lowercase(Locale.ROOT)}_${"%.3f".format(it.lat)}_${"%.3f".format(it.lng)}" }
        .take(6)
}

private fun buildGoogleMapsPickerHtml(
    lat: Double,
    lng: Double,
    radiusMeters: Float,
    zoom: Int,
    showPin: Boolean,
    initialMode: String = "circle",
    initialLayer: String = "m",
    initialPolygon: List<GeoPoint> = emptyList(),
    accentHex: String = GeoColors.activeTheme.hex,
    accentRgba: String = GeoColors.activeTheme.rgba22
): String {
    val polyJson = JSONArray().apply {
        initialPolygon.forEach { pt ->
            put(JSONObject().apply {
                put("lat", pt.latitude)
                put("lng", pt.longitude)
            })
        }
    }.toString()
    return """
<!DOCTYPE html>
<html>
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
  <style>
    * { box-sizing: border-box; -webkit-user-select: none; user-select: none; }
    html, body {
      margin: 0; padding: 0; width: 100%; height: 100%;
      overflow: hidden; background: #15161A; touch-action: none;
      font-family: -apple-system, BlinkMacSystemFont, 'Roboto', sans-serif;
    }
    #viewport {
      position: relative; width: 100%; height: 100%; overflow: hidden;
    }
    #tiles {
      position: absolute; inset: 0; pointer-events: none;
    }
    .tile {
      position: absolute; pointer-events: none; will-change: transform;
    }
    #radiusCircle {
      position: absolute;
      border-radius: 50%;
      background: $accentRgba;
      border: 2px solid $accentHex;
      pointer-events: none;
      transform: translate(-50%, -50%);
      display: none;
    }
    #pin {
      position: absolute;
      width: 34px; height: 42px;
      pointer-events: none;
      transform: translate(-50%, -100%);
      display: none;
      filter: drop-shadow(0 3px 6px rgba(0,0,0,0.45));
    }
    .zoom-controls {
      position: absolute; right: 12px; bottom: 26px;
      display: flex; flex-direction: column; gap: 6px; z-index: 20;
    }
    .zoom-btn {
      width: 40px; height: 40px; border-radius: 12px;
      background: rgba(21, 22, 26, 0.92);
      border: 1px solid #2B2E36;
      color: #FFFFFF; font-size: 22px; font-weight: 600;
      display: flex; align-items: center; justify-content: center;
      cursor: pointer;
    }
    .zoom-btn:active { background: $accentHex; }
    #attribution {
      position: absolute; left: 10px; bottom: 22px; z-index: 15;
      background: rgba(21, 22, 26, 0.78); color: #D1D5DB;
      padding: 3px 8px; border-radius: 8px; font-size: 11px;
      pointer-events: none;
    }
  </style>
</head>
<body>
  <div id="viewport">
    <div id="tiles"></div>
    <svg id="polyOverlay" style="position:absolute;inset:0;width:100%;height:100%;pointer-events:none;z-index:8;"></svg>
    <div id="radiusCircle"></div>
    <svg id="pin" viewBox="0 0 34 42" xmlns="http://www.w3.org/2000/svg">
      <path d="M17 1C8.7 1 2 7.7 2 16c0 10.6 15 25 15 25s15-14.4 15-25C32 7.7 25.3 1 17 1z" fill="$accentHex" stroke="#FFFFFF" stroke-width="2.4"/>
      <circle cx="17" cy="16" r="5.5" fill="#FFFFFF"/>
    </svg>
    <div class="zoom-controls">
      <div class="zoom-btn" id="zoomIn">+</div>
      <div class="zoom-btn" id="zoomOut">−</div>
    </div>
    <div id="attribution">Google Maps</div>
  </div>

  <script>
    var centerLat = $lat;
    var centerLng = $lng;
    var zoom = $zoom;
    var radiusMeters = $radiusMeters;
    var layer = '$initialLayer';
    var mode = '$initialMode';
    var polyPoints = $polyJson;
    var hasPin = $showPin;
    var pinLat = $lat;
    var pinLng = $lng;

    var MIN_ZOOM = 3;
    var MAX_ZOOM = 20;
    var viewport = document.getElementById('viewport');
    var tilesEl = document.getElementById('tiles');
    var pinEl = document.getElementById('pin');
    var circleEl = document.getElementById('radiusCircle');
    var activeTiles = {};

    function clampLat(v) { return Math.max(-85.05112878, Math.min(85.05112878, v)); }
    function wrapLng(v) { return ((v + 180) % 360 + 360) % 360 - 180; }

    function latLngToWorld(la, ln, z) {
      var s = 256 * Math.pow(2, z);
      var x = ((ln + 180) / 360) * s;
      var sinLat = Math.sin(clampLat(la) * Math.PI / 180);
      var y = (0.5 - Math.log((1 + sinLat) / (1 - sinLat)) / (4 * Math.PI)) * s;
      return { x: x, y: y };
    }

    function worldToLatLng(x, y, z) {
      var s = 256 * Math.pow(2, z);
      var ln = wrapLng((x / s) * 360 - 180);
      var n = Math.PI - (2 * Math.PI * y) / s;
      var la = (180 / Math.PI) * Math.atan(0.5 * (Math.exp(n) - Math.exp(-n)));
      return { lat: clampLat(la), lng: ln };
    }

    function render() {
      var W = viewport.clientWidth || window.innerWidth;
      var H = viewport.clientHeight || window.innerHeight;
      if (W === 0 || H === 0) return;

      var tz = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, Math.round(zoom)));
      var scale = Math.pow(2, zoom - tz);
      var tileSize = 256 * scale;
      var numTiles = Math.pow(2, tz);

      var centerWorld = latLngToWorld(centerLat, centerLng, zoom);
      var originX = centerWorld.x - W / 2;
      var originY = centerWorld.y - H / 2;

      var minTx = Math.floor(originX / tileSize) - 1;
      var maxTx = Math.floor((originX + W) / tileSize) + 1;
      var minTy = Math.max(0, Math.floor(originY / tileSize) - 1);
      var maxTy = Math.min(numTiles - 1, Math.floor((originY + H) / tileSize) + 1);

      var needed = {};
      for (var tx = minTx; tx <= maxTx; tx++) {
        var wrappedTx = ((tx % numTiles) + numTiles) % numTiles;
        for (var ty = minTy; ty <= maxTy; ty++) {
          var key = layer + '_' + tz + '_' + tx + '_' + ty;
          needed[key] = true;
          var img = activeTiles[key];
          if (!img) {
            img = document.createElement('img');
            img.className = 'tile';
            img.draggable = false;
            var sub = (wrappedTx + ty) & 3;
            img.src = 'https://mt' + sub + '.google.com/vt/lyrs=' + layer + '&hl=en&x=' + wrappedTx + '&y=' + ty + '&z=' + tz;
            tilesEl.appendChild(img);
            activeTiles[key] = img;
          }
          var left = tx * tileSize - originX;
          var top = ty * tileSize - originY;
          img.style.left = left.toFixed(1) + 'px';
          img.style.top = top.toFixed(1) + 'px';
          img.style.width = (tileSize + 0.8).toFixed(1) + 'px';
          img.style.height = (tileSize + 0.8).toFixed(1) + 'px';
        }
      }

      for (var k in activeTiles) {
        if (!needed[k]) {
          tilesEl.removeChild(activeTiles[k]);
          delete activeTiles[k];
        }
      }

      var polySvg = document.getElementById('polyOverlay');
      if (mode === 'polygon') {
        pinEl.style.display = 'none';
        circleEl.style.display = 'none';
        var svgHtml = '';
        if (polyPoints.length > 0) {
          var ptsStr = [];
          for (var i = 0; i < polyPoints.length; i++) {
            var pw = latLngToWorld(polyPoints[i].lat, polyPoints[i].lng, zoom);
            var sx = (pw.x - originX).toFixed(1);
            var sy = (pw.y - originY).toFixed(1);
            ptsStr.push(sx + ',' + sy);
          }
          if (polyPoints.length >= 3) {
            svgHtml += '<polygon points="' + ptsStr.join(' ') + '" fill="$accentRgba" stroke="$accentHex" stroke-width="2.6" stroke-linejoin="round" />';
          } else if (polyPoints.length === 2) {
            svgHtml += '<polyline points="' + ptsStr.join(' ') + '" fill="none" stroke="$accentHex" stroke-width="2.6" stroke-dasharray="6,4" />';
          }
          for (var j = 0; j < polyPoints.length; j++) {
            var vw = latLngToWorld(polyPoints[j].lat, polyPoints[j].lng, zoom);
            var vx = (vw.x - originX).toFixed(1);
            var vy = (vw.y - originY).toFixed(1);
            svgHtml += '<circle cx="' + vx + '" cy="' + vy + '" r="10" fill="$accentHex" stroke="#FFFFFF" stroke-width="2" />';
            svgHtml += '<text x="' + vx + '" y="' + (parseFloat(vy) + 4).toFixed(1) + '" text-anchor="middle" fill="#FFFFFF" font-size="10" font-weight="700">' + (j + 1) + '</text>';
          }
        }
        polySvg.innerHTML = svgHtml;
      } else {
        polySvg.innerHTML = '';
        if (hasPin) {
          var pWorld = latLngToWorld(pinLat, pinLng, zoom);
          var px = pWorld.x - originX;
          var py = pWorld.y - originY;
          pinEl.style.display = 'block';
          pinEl.style.left = px.toFixed(1) + 'px';
          pinEl.style.top = py.toFixed(1) + 'px';

          if (radiusMeters > 0) {
            var metersPerPx = 156543.03392 * Math.cos(pinLat * Math.PI / 180) / Math.pow(2, zoom);
            var rPx = Math.max(8, radiusMeters / metersPerPx);
            circleEl.style.display = 'block';
            circleEl.style.left = px.toFixed(1) + 'px';
            circleEl.style.top = py.toFixed(1) + 'px';
            circleEl.style.width = (rPx * 2).toFixed(1) + 'px';
            circleEl.style.height = (rPx * 2).toFixed(1) + 'px';
          } else {
            circleEl.style.display = 'none';
          }
        } else {
          pinEl.style.display = 'none';
          circleEl.style.display = 'none';
        }
      }
    }

    function notifyPolygon() {
      if (window.AndroidBridge && window.AndroidBridge.onPolygonChanged) {
        window.AndroidBridge.onPolygonChanged(JSON.stringify(polyPoints));
      }
    }

    var lastTapMs = 0;
    function dropPinAtScreen(sx, sy) {
      var nowMs = Date.now();
      if (nowMs - lastTapMs < 250) return;
      lastTapMs = nowMs;
      var W = viewport.clientWidth || window.innerWidth;
      var H = viewport.clientHeight || window.innerHeight;
      var cWorld = latLngToWorld(centerLat, centerLng, zoom);
      var worldX = cWorld.x - W / 2 + sx;
      var worldY = cWorld.y - H / 2 + sy;
      var ll = worldToLatLng(worldX, worldY, zoom);
      if (mode === 'polygon') {
        polyPoints.push({ lat: ll.lat, lng: ll.lng });
        render();
        notifyPolygon();
      } else {
        pinLat = ll.lat;
        pinLng = ll.lng;
        hasPin = true;
        render();
        if (window.AndroidBridge) {
          window.AndroidBridge.onLocationPicked(pinLat, pinLng);
        }
      }
    }

    window.setMode = function(newMode) {
      mode = newMode;
      render();
    };

    window.undoPolygonPoint = function() {
      if (polyPoints.length > 0) {
        polyPoints.pop();
        render();
        notifyPolygon();
      }
    };

    window.clearPolygonPoints = function() {
      polyPoints = [];
      render();
      notifyPolygon();
    };

    window.centerMap = function(newLat, newLng, newZoom, placePin) {
      centerLat = clampLat(newLat);
      centerLng = wrapLng(newLng);
      if (newZoom) zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, newZoom));
      if (placePin) {
        pinLat = centerLat;
        pinLng = centerLng;
        hasPin = true;
      }
      render();
    };

    window.setLayer = function(newLayer) {
      if (layer === newLayer) return;
      layer = newLayer;
      for (var k in activeTiles) {
        tilesEl.removeChild(activeTiles[k]);
        delete activeTiles[k];
      }
      render();
    };

    document.getElementById('zoomIn').addEventListener('click', function(e) {
      e.stopPropagation();
      zoom = Math.min(MAX_ZOOM, Math.round(zoom) + 1);
      render();
    });
    document.getElementById('zoomOut').addEventListener('click', function(e) {
      e.stopPropagation();
      zoom = Math.max(MIN_ZOOM, Math.round(zoom) - 1);
      render();
    });

    var dragging = false;
    var movedDist = 0;
    var lastX = 0, lastY = 0;
    var startX = 0, startY = 0;
    var pinchStartDist = 0;
    var pinchStartZoom = zoom;
    var lastTouchTime = 0;

    function touchDist(t1, t2) {
      var dx = t1.clientX - t2.clientX;
      var dy = t1.clientY - t2.clientY;
      return Math.sqrt(dx * dx + dy * dy);
    }

    viewport.addEventListener('touchstart', function(e) {
      if (e.target.classList.contains('zoom-btn')) return;
      lastTouchTime = Date.now();
      if (e.touches.length === 1) {
        dragging = true;
        movedDist = 0;
        lastX = startX = e.touches[0].clientX;
        lastY = startY = e.touches[0].clientY;
      } else if (e.touches.length === 2) {
        dragging = false;
        movedDist = 999;
        pinchStartDist = touchDist(e.touches[0], e.touches[1]);
        pinchStartZoom = zoom;
      }
    }, { passive: false });

    viewport.addEventListener('touchmove', function(e) {
      if (e.target.classList.contains('zoom-btn')) return;
      lastTouchTime = Date.now();
      e.preventDefault();
      if (e.touches.length === 1 && dragging) {
        var nx = e.touches[0].clientX;
        var ny = e.touches[0].clientY;
        var dx = nx - lastX;
        var dy = ny - lastY;
        movedDist += Math.abs(dx) + Math.abs(dy);
        lastX = nx;
        lastY = ny;
        var cWorld = latLngToWorld(centerLat, centerLng, zoom);
        var nextLL = worldToLatLng(cWorld.x - dx, cWorld.y - dy, zoom);
        centerLat = nextLL.lat;
        centerLng = nextLL.lng;
        render();
      } else if (e.touches.length === 2 && pinchStartDist > 0) {
        var d = touchDist(e.touches[0], e.touches[1]);
        var deltaZ = Math.log(d / pinchStartDist) / Math.LN2;
        zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, pinchStartZoom + deltaZ));
        render();
      }
    }, { passive: false });

    viewport.addEventListener('touchend', function(e) {
      if (e.target.classList.contains('zoom-btn')) return;
      lastTouchTime = Date.now();
      if (dragging && movedDist < 12 && e.touches.length === 0) {
        e.preventDefault();
        var rect = viewport.getBoundingClientRect();
        dropPinAtScreen(startX - rect.left, startY - rect.top);
      }
      if (e.touches.length === 0) {
        dragging = false;
        pinchStartDist = 0;
        zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, Math.round(zoom * 2) / 2));
        render();
      }
    }, { passive: false });

    var mouseDown = false;
    viewport.addEventListener('mousedown', function(e) {
      if (Date.now() - lastTouchTime < 700) return;
      if (e.target.classList.contains('zoom-btn')) return;
      mouseDown = true;
      movedDist = 0;
      lastX = startX = e.clientX;
      lastY = startY = e.clientY;
    });
    window.addEventListener('mousemove', function(e) {
      if (Date.now() - lastTouchTime < 700 || !mouseDown) return;
      var dx = e.clientX - lastX;
      var dy = e.clientY - lastY;
      movedDist += Math.abs(dx) + Math.abs(dy);
      lastX = e.clientX;
      lastY = e.clientY;
      var cWorld = latLngToWorld(centerLat, centerLng, zoom);
      var nextLL = worldToLatLng(cWorld.x - dx, cWorld.y - dy, zoom);
      centerLat = nextLL.lat;
      centerLng = nextLL.lng;
      render();
    });
    window.addEventListener('mouseup', function(e) {
      if (Date.now() - lastTouchTime < 700 || !mouseDown) return;
      mouseDown = false;
      if (movedDist < 8) {
        var rect = viewport.getBoundingClientRect();
        dropPinAtScreen(e.clientX - rect.left, e.clientY - rect.top);
      }
    });

    window.addEventListener('resize', render);
    render();
    setTimeout(render, 150);
    setTimeout(render, 500);
  </script>
</body>
</html>
""".trimIndent()
}
