package com.georinger.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.georinger.app.BuildConfig
import com.georinger.app.R
import com.georinger.app.audio.RingerModeController
import com.georinger.app.data.GeoRingerStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.core.content.FileProvider
import com.georinger.app.location.GeofenceManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

private const val CREATOR_NAME = "Prajwal R Bhat"
private const val CREATOR_LOCATION = "Bengaluru, India"
private const val CREATOR_EMAIL = "prajwalrbhat13@gmail.com"
private const val CREATOR_GITHUB_LABEL = "github.com/aarbhata"
private const val CREATOR_GITHUB_URL = "https://github.com/aarbhata"
private const val CREATOR_LINKEDIN_LABEL = "linkedin.com/in/prajwalrbhat"
private const val CREATOR_LINKEDIN_URL = "https://www.linkedin.com/in/prajwalrbhat"
private val LINKEDIN_BLUE = Color(0xFF0A66C2)

// Paste your deployed Google Apps Script Web App URL from GeoRing_Feedback_AppsScript.gs here:
private const val FEEDBACK_SCRIPT_URL = "https://script.google.com/macros/s/AKfycbyfh6-0TcikHsq9NWrp3rx1HLGcSOJrhA2458Y85bbZsB6AamWkqhYv3ZQ7Ua2DvWCeJw/exec"
private const val MAX_FEEDBACK_WORDS = 300

private val FEEDBACK_TOPICS = listOf(
    "Bug Report",
    "Feature Idea",
    "UI / UX Suggestion",
    "General Feedback"
)

private fun countWords(text: String): Int {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return 0
    return trimmed.split(Regex("\\s+")).size
}

private fun openExternalUrl(context: Context, url: String, onError: () -> Unit = {}) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    }.onFailure { onError() }
}

private fun openDirectEmail(context: Context, onError: () -> Unit = {}) {
    val mailtoUri = Uri.parse("mailto:$CREATOR_EMAIL?subject=${Uri.encode("GeoRing")}")
    runCatching {
        context.startActivity(Intent(Intent.ACTION_SENDTO, mailtoUri))
    }.onFailure { onError() }
}

private suspend fun submitFeedbackToAppsScript(
    topic: String,
    name: String,
    email: String,
    message: String
): Result<Unit> = withContext(Dispatchers.IO) {
    if (FEEDBACK_SCRIPT_URL.startsWith("PASTE_") || !FEEDBACK_SCRIPT_URL.startsWith("https://")) {
        return@withContext Result.failure(
            IllegalStateException("Add your deployed Google Apps Script URL in AboutScreen.kt first.")
        )
    }

    runCatching {
        val payload = JSONObject().apply {
            put("app", "GeoRing")
            put("appVersion", "v${BuildConfig.VERSION_NAME}")
            put("topic", topic)
            put("name", name.trim())
            put("email", email.trim())
            put("message", message.trim())
            put("website", "") // honeypot field
        }.toString()

        val conn = (URL(FEEDBACK_SCRIPT_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            instanceFollowRedirects = true
            connectTimeout = 12_000
            readTimeout = 12_000
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "application/json")
        }

        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
            writer.write(payload)
            writer.flush()
        }

        val code = conn.responseCode
        val body = runCatching {
            val stream = if (code in 200..399) conn.inputStream else conn.errorStream
            stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        }.getOrDefault("")
        conn.disconnect()

        if (code !in 200..399) {
            throw IllegalStateException("Could not send feedback (HTTP $code). Please try again.")
        }

        if (body.trim().startsWith("{")) {
            val json = runCatching { JSONObject(body) }.getOrNull()
            if (json != null && json.has("ok") && !json.getBoolean("ok")) {
                throw IllegalStateException(json.optString("error", "Could not send feedback."))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutScreenContent(
    modifier: Modifier,
    allPermissionsGranted: Boolean,
    onSelectHome: () -> Unit,
    onSelectActivity: () -> Unit,
    onSelectPermissions: () -> Unit,
    onSelectAbout: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTopic by rememberSaveable { mutableStateOf(FEEDBACK_TOPICS.first()) }
    var senderName by rememberSaveable { mutableStateOf("") }
    var replyEmail by rememberSaveable { mutableStateOf("") }
    var feedbackMessage by rememberSaveable { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var feedbackSuccess by remember { mutableStateOf<String?>(null) }
    var feedbackError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(feedbackSuccess) {
        if (feedbackSuccess != null) {
            delay(10_000L)
            feedbackSuccess = null
        }
    }

    val wordsUsed = countWords(feedbackMessage)
    val wordsRemaining = MAX_FEEDBACK_WORDS - wordsUsed
    val isOverWordLimit = wordsRemaining < 0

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
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. HEADER CARD — Liquid Glass + Nothing Dot-Matrix
                LiquidGlassSurface(
                    shape = RoundedCornerShape(28.dp),
                    highlighted = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        NothingDotGridBackdrop(
                            modifier = Modifier.matchParentSize(),
                            dotColor = Color.White.copy(alpha = 0.055f),
                            spacing = 14.dp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Image(
                                painter = painterResource(id = GeoColors.LogoRes),
                                contentDescription = "GeoRing Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NothingSectionTag(
                                    label = "OFFICIAL OVERVIEW",
                                    dotColor = GeoColors.NothingRed
                                )
                                Text(
                                    text = "About GeoRing",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.4).sp,
                                    color = Color.White
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = GeoColors.NothingRed.copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, GeoColors.NothingRed.copy(alpha = 0.55f))
                                ) {
                                    Text(
                                        text = "Version ${BuildConfig.VERSION_NAME}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = "Smart Location-Based Ringer Automation • Maintained by $CREATOR_NAME in $CREATOR_LOCATION",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFC4C7D0),
                                    lineHeight = 17.sp
                                )
                            }
                        }
                    }
                }

                // 2. ABOUT THE APP + HOW IT WAS BUILT + PRIVACY NOTE
                LiquidGlassSurface(
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SectionHeadingWithDot(
                            title = "About the App",
                            dotColor = GeoColors.Coral
                        )

                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                    append("GeoRing")
                                }
                                append(
                                    " is a location-aware Android utility that automatically switches your phone's ringer profile—"
                                )
                                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                                    append("Silent")
                                }
                                append(", ")
                                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                                    append("Vibrate")
                                }
                                append(", or ")
                                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                                    append("Ring")
                                }
                                append(
                                    "—based on where you are, so you never have to worry about your phone ringing during classes, exams, meetings, or other quiet environments."
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                            lineHeight = 21.sp
                        )

                        Text(
                            text = "Configure as many custom locations as you need using the built-in interactive map picker, live GPS coordinates, or a Google Maps link—choosing either a circular trigger radius or a custom Building Outline traced corner by corner. GeoRing switches your ringer strictly on real boundary crossings and leaves your manual volume choices alone when you are outside saved zones.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 21.sp
                        )

                        Spacer(Modifier.height(2.dp))

                        Text(
                            text = "How It Was Built",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Text(
                            text = buildAnnotatedString {
                                append(
                                    "GeoRing is an original concept conceived independently from the ground up. Every feature, workflow, and interface decision was "
                                )
                                withStyle(
                                    SpanStyle(
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                ) {
                                    append("vibe-coded using Gemini")
                                }
                                append(
                                    " through an iterative cycle of structured discussions, design refinements, verification checks, and real-device adjustments until every detail worked cleanly."
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 21.sp
                        )

                        Spacer(Modifier.height(2.dp))

                        Text(
                            text = "Testing & Real-World Reliability",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Text(
                            text = "GeoRing is actively undergoing real-world testing across daily commutes, indoor buildings, GPS boundary transitions, and device restarts. Because Android phones and OEM battery managers vary across brands, your real-world feedback is invaluable—if you spot an edge case or have a suggestion, share it anytime using the feedback form below.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 21.sp
                        )

                        Spacer(Modifier.height(2.dp))

                        Text(
                            text = "Version Naming",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Text(
                            text = buildAnnotatedString {
                                append("GeoRing follows ")
                                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = Color.White)) {
                                    append("MAJOR.MINOR.PATCH")
                                }
                                append(" versioning (for example, v1.0.0):\n• ")
                                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = Color.White)) {
                                    append("Major (1.x.x): ")
                                }
                                append("Big redesigns or major architectural changes.\n• ")
                                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = Color.White)) {
                                    append("Minor (x.1.x): ")
                                }
                                append("New features or major Android OS support.\n• ")
                                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = Color.White)) {
                                    append("Patch (x.x.1): ")
                                }
                                append("Bug fixes, phone-specific tweaks, and routine maintenance.\n• ")
                                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = Color.White)) {
                                    append("Suffixes (-beta, -rc): ")
                                }
                                append("Early test builds before a stable public release.")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 21.sp
                        )

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                            modifier = Modifier.padding(vertical = 4.dp)
                        )

                        Text(
                            text = buildAnnotatedString {
                                withStyle(
                                    SpanStyle(
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                ) {
                                    append("Privacy Note: ")
                                }
                                append(
                                    "GeoRing runs 100% locally on your device. Your saved locations, Building Outlines, Wi-Fi fingerprints, backup files, and ringer preferences never leave your phone or get uploaded to any server. Internet access is used only when loading map tiles/search or when you choose to send feedback."
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                    }
                }

                // 2B. KEY FEATURES CARD
                LiquidGlassSurface(
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SectionHeadingWithDot(
                            title = "Features",
                            dotColor = GeoColors.activeTheme.accentColor
                        )

                        Spacer(Modifier.height(2.dp))

                        val featureItems = listOf(
                            "Circle & Building Outline Zones" to "Set a stepped 0–250 m circular radius or trace exact building corners on satellite view for wall-accurate ringer switching.",
                            "Adaptive Anti-Jitter & Fast Exit" to "Combines GPS smoothing, motion-sensor stationary lock, and adaptive exit hysteresis so indoor GPS drift never causes false flips.",
                            "Passive Wi-Fi Boost" to "Increases indoor accuracy by recognizing nearby Wi-Fi routers passively. Keep phone Wi-Fi switched ON (no connection or login needed); GeoRing notifies you if Wi-Fi is off.",
                            "Jammer-Safe Hold" to "Keeps your Silent or Vibrate profile locked if GPS signals drop inside shielded halls, basements, or exam rooms.",
                            "Quick Pause & Stepped Snooze" to "Temporarily pause automation from 15 minutes up to 24 hours on the Home screen or notification bar with automatic resume.",
                            "Home Screen Widget & Quick Settings Tile" to "View your live zone, reference distance, and ringer mode at a glance, with one-tap Pause/Resume, Mode Switch Vibration, and Reset.",
                            "Mode Switch Vibration & Activity Log" to "Optional 3-pulse haptic confirmation strictly on real mode changes, plus a timestamped Activity history with elapsed intervals.",
                            "Dynamic 5-Colour Themes & Icons" to "Switch between Red, Purple, Yellow, Green, and Dark Blue—automatically matching the app, widget, notifications, and launcher icon.",
                            "Offline Backup & Restore" to "Export, share, or import all saved locations, Building Outlines, and preferences as a local .json file when moving to a new phone.",
                            "Smart Permissions & Location Alerts" to "Guides setup cleanly and alerts you immediately if device Location is accidentally turned off."
                        )

                        featureItems.forEach { (title, desc) ->
                            AboutFeatureRow(title = title, description = desc)
                        }
                    }
                }

                // 3. CREATOR & CONTACT DETAILS CARD
                LiquidGlassSurface(
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SectionHeadingWithDot(
                            title = "Creator & Contact Details",
                            dotColor = GeoColors.Mint
                        )

                        Spacer(Modifier.height(2.dp))

                        CreatorDetailRow(
                            label = "CREATOR & MAINTAINER",
                            value = CREATOR_NAME,
                            vectorIcon = Icons.Rounded.Person,
                            iconTint = GeoColors.Coral
                        )

                        CreatorDetailRow(
                            label = "LOCATION",
                            value = CREATOR_LOCATION,
                            vectorIcon = Icons.Rounded.LocationOn,
                            iconTint = GeoColors.Mint
                        )

                        CreatorDetailRow(
                            label = "EMAIL",
                            value = CREATOR_EMAIL,
                            vectorIcon = Icons.Rounded.Email,
                            iconTint = GeoColors.Coral,
                            onClick = {
                                openDirectEmail(context) {
                                    onShowMessage("No email app found on this device.")
                                }
                            }
                        )

                        CreatorDetailRow(
                            label = "GITHUB",
                            value = CREATOR_GITHUB_LABEL,
                            drawableIcon = R.drawable.ic_github,
                            iconTint = MaterialTheme.colorScheme.onSurface,
                            onClick = {
                                openExternalUrl(context, CREATOR_GITHUB_URL) {
                                    onShowMessage("Could not open GitHub link.")
                                }
                            }
                        )

                        CreatorDetailRow(
                            label = "LINKEDIN",
                            value = CREATOR_LINKEDIN_LABEL,
                            drawableIcon = R.drawable.ic_linkedin,
                            iconTint = LINKEDIN_BLUE,
                            onClick = {
                                openExternalUrl(context, CREATOR_LINKEDIN_URL) {
                                    onShowMessage("Could not open LinkedIn link.")
                                }
                            }
                        )

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "© 2026 $CREATOR_NAME",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Built using Gemini",
                                style = MaterialTheme.typography.labelSmall,
                                color = GeoColors.Coral,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // 4. DIRECT IN-APP FEEDBACK FORM (GOOGLE APPS SCRIPT — SAME AS RESOHM)
                LiquidGlassSurface(
                    shape = RoundedCornerShape(28.dp),
                    accentTint = GeoColors.NothingRed,
                    highlighted = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GeoColors.Coral.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Feedback,
                                    contentDescription = null,
                                    tint = GeoColors.Coral,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Room for Improvement & Suggestions Welcome",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Send feedback directly inside GeoRing—no email app needed.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Topic selector
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Topic",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FEEDBACK_TOPICS.forEach { topic ->
                                    val isSelected = selectedTopic == topic
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isSelected) {
                                            GeoColors.Coral.copy(alpha = 0.18f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) GeoColors.Coral else MaterialTheme.colorScheme.outline
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { selectedTopic = topic }
                                    ) {
                                        Text(
                                            text = topic,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) GeoColors.Coral else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = senderName,
                            onValueChange = { senderName = it },
                            label = { Text("Your Name (optional)") },
                            placeholder = { Text("Enter your name") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = GeoColors.Coral,
                                unfocusedBorderColor = Color(0xFF3E424D),
                                focusedLabelColor = GeoColors.Coral,
                                unfocusedLabelColor = Color(0xFFC4C7D0),
                                focusedPlaceholderColor = Color(0xFFA6AAB6),
                                unfocusedPlaceholderColor = Color(0xFFA6AAB6),
                                cursorColor = GeoColors.Coral
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = replyEmail,
                            onValueChange = { replyEmail = it },
                            label = { Text("Your Email (optional, if you'd like a reply)") },
                            placeholder = { Text("you@example.com") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = GeoColors.Coral,
                                unfocusedBorderColor = Color(0xFF3E424D),
                                focusedLabelColor = GeoColors.Coral,
                                unfocusedLabelColor = Color(0xFFC4C7D0),
                                focusedPlaceholderColor = Color(0xFFA6AAB6),
                                unfocusedPlaceholderColor = Color(0xFFA6AAB6),
                                cursorColor = GeoColors.Coral
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedTextField(
                                value = feedbackMessage,
                                onValueChange = {
                                    feedbackMessage = it
                                    feedbackSuccess = null
                                    feedbackError = null
                                },
                                label = { Text("Feedback / Suggestion") },
                                placeholder = {
                                    Text(
                                        "Share a bug, feature idea, or UI refinement...",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                },
                                isError = isOverWordLimit,
                                minLines = 3,
                                maxLines = 6,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = GeoColors.Coral,
                                    unfocusedBorderColor = Color(0xFF3E424D),
                                    focusedLabelColor = GeoColors.Coral,
                                    unfocusedLabelColor = Color(0xFFC4C7D0),
                                    focusedPlaceholderColor = Color(0xFFA6AAB6),
                                    unfocusedPlaceholderColor = Color(0xFFA6AAB6),
                                    cursorColor = GeoColors.Coral
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Text(
                                    text = if (isOverWordLimit) {
                                        "${-wordsRemaining} words over the $MAX_FEEDBACK_WORDS-word limit"
                                    } else {
                                        "$wordsRemaining words remaining"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        isOverWordLimit -> GeoColors.Danger
                                        wordsRemaining <= 30 -> GeoColors.Amber
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }

                        feedbackSuccess?.let { msg ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = GeoColors.Mint.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, GeoColors.Mint.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = GeoColors.Mint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        feedbackError?.let { err ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = GeoColors.Danger.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, GeoColors.Danger.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Warning,
                                        contentDescription = null,
                                        tint = GeoColors.Danger,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                if (feedbackMessage.trim().isEmpty()) {
                                    feedbackError = "Please enter your feedback message before sending."
                                    return@Button
                                }
                                if (isOverWordLimit) {
                                    feedbackError = "Please keep your message within $MAX_FEEDBACK_WORDS words."
                                    return@Button
                                }
                                isSending = true
                                feedbackError = null
                                feedbackSuccess = null
                                scope.launch {
                                    val result = submitFeedbackToAppsScript(
                                        topic = selectedTopic,
                                        name = senderName,
                                        email = replyEmail,
                                        message = feedbackMessage
                                    )
                                    isSending = false
                                    result.onSuccess {
                                        feedbackSuccess = "Feedback sent! Thank you for helping improve GeoRing."
                                        feedbackMessage = ""
                                        senderName = ""
                                        replyEmail = ""
                                    }.onFailure { ex ->
                                        feedbackError = ex.message ?: "Could not send feedback. Check your internet connection."
                                    }
                                }
                            },
                            enabled = !isSending && !isOverWordLimit,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GeoColors.Coral,
                                contentColor = GeoColors.OnAccent
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            if (isSending) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = GeoColors.OnAccent
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Sending...", fontWeight = FontWeight.SemiBold)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Send Feedback",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // 5. OFFICIAL FULL-WIDTH FOOTER AT BOTTOM OF ABOUT
            Column(modifier = Modifier.fillMaxWidth()) {
                GeoRingerFooter(onShowMessage = onShowMessage)
            }
        }
    }
}

@Composable
private fun AboutFeatureRow(
    title: String,
    description: String
) {
    val activeTheme = GeoColors.activeTheme
    val brightAccent = when (activeTheme) {
        AppAccentTheme.RED -> Color(0xFFFF8A90)
        AppAccentTheme.PURPLE -> Color(0xFFD8B4FE)
        AppAccentTheme.YELLOW -> Color(0xFFFDE047)
        AppAccentTheme.GREEN -> Color(0xFF4ADE80)
        AppAccentTheme.DARK_BLUE -> Color(0xFF93C5FD)
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF151820),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(brightAccent)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFC4C9D6),
                    lineHeight = 17.5.sp
                )
            }
        }
    }
}

@Composable
private fun SectionHeadingWithDot(
    title: String,
    dotColor: Color
) {
    NothingSectionTag(label = title, dotColor = dotColor)
}

@Composable
private fun CreatorDetailRow(
    label: String,
    value: String,
    vectorIcon: ImageVector? = null,
    @DrawableRes drawableIcon: Int? = null,
    iconTint: Color,
    onClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                if (drawableIcon != null) {
                    Icon(
                        painter = painterResource(id = drawableIcon),
                        contentDescription = label,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                } else if (vectorIcon != null) {
                    Icon(
                        imageVector = vectorIcon,
                        contentDescription = label,
                        tint = iconTint,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 0.6.sp
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onClick != null) {
                Icon(
                    imageVector = Icons.Rounded.NorthEast,
                    contentDescription = "Open",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun GeoRingerBottomBar(
    selectedTab: String,
    allPermissionsGranted: Boolean,
    onSelectHome: () -> Unit,
    onSelectActivity: () -> Unit,
    onSelectPermissions: () -> Unit,
    onSelectAbout: () -> Unit
) {
    val context = LocalContext.current
    val store = remember { GeoRingerStore.getInstance(context) }
    val storeConfig by store.config.collectAsState()
    val hasVibrationMotor = remember { RingerModeController(context).hasVibrationMotor() }
    val vibrateOnModeSwitch = storeConfig.vibrateOnModeSwitch && hasVibrationMotor
    val onToggleVibrateOnSwitch: (Boolean) -> Unit = { enabled ->
        store.update { it.copy(vibrateOnModeSwitch = enabled) }
        if (enabled) {
            RingerModeController(context).playSwitchConfirmationHaptic()
        }
    }
    var menuExpanded by remember { mutableStateOf(false) }
    var showBackupGuide by remember { mutableStateOf(false) }
    val barScope = rememberCoroutineScope()
    val geofenceManager = remember { GeofenceManager(context) }
    val isMenuSectionSelected = selectedTab == "PERMISSIONS" || selectedTab == "ABOUT"

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = store.exportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: throw IllegalStateException("Could not open destination file.")
            }.onSuccess {
                Toast.makeText(
                    context,
                    "Backup saved (${store.config.value.zones.size} locations)",
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    "Export failed: ${err.message ?: "Unknown error"}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: throw IllegalStateException("Could not read selected file.")
                store.importBackupJson(raw).getOrThrow()
            }.onSuccess { count ->
                val updatedCfg = store.config.value
                if (updatedCfg.monitoringEnabled) {
                    barScope.launch { geofenceManager.registerZones(updatedCfg.zones) }
                }
                Toast.makeText(
                    context,
                    "Restored $count location${if (count == 1) "" else "s"} from backup",
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    err.message ?: "Invalid GeoRing backup file",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    fun buildBackupFilename(): String {
        val dateStr = SimpleDateFormat("ddMMyyyy", Locale.getDefault()).format(Date())
        return "GeoRing_Backup_${dateStr}.json"
    }

    fun shareBackupFile() {
        runCatching {
            val dir = File(context.cacheDir, "backups").apply { mkdirs() }
            val file = File(dir, buildBackupFilename())
            file.writeText(store.exportBackupJson(), Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "GeoRing Locations Backup")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share GeoRing Backup"))
        }.onFailure { err ->
            Toast.makeText(
                context,
                "Could not share backup: ${err.message ?: "Unknown error"}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    LiquidGlassSurface(
        shape = RoundedCornerShape(50),
        highlighted = true,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomBarTabButton(
                label = "Home",
                icon = Icons.Rounded.Home,
                selected = selectedTab == "HOME" && !menuExpanded,
                onClick = {
                    menuExpanded = false
                    onSelectHome()
                },
                modifier = Modifier.weight(0.95f)
            )
            BottomBarTabButton(
                label = "Activity",
                icon = Icons.Rounded.History,
                selected = selectedTab == "ACTIVITY" && !menuExpanded,
                onClick = {
                    menuExpanded = false
                    onSelectActivity()
                },
                modifier = Modifier.weight(1.25f)
            )
            BottomBarTabButton(
                label = "Menu",
                icon = Icons.Rounded.Menu,
                selected = isMenuSectionSelected || menuExpanded,
                onClick = { menuExpanded = !menuExpanded },
                modifier = Modifier.weight(0.95f)
            )
        }
    }

    if (menuExpanded) {
        val activeTheme = GeoColors.activeTheme
        val brightAccentText = activeTheme.onDarkContainerColor

        Dialog(
            onDismissRequest = { menuExpanded = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = true
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.74f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { menuExpanded = false },
                contentAlignment = Alignment.BottomCenter
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color(0xFA111318),
                    shadowElevation = 16.dp,
                    border = BorderStroke(
                        width = 1.25.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.32f),
                                activeTheme.accentColor.copy(alpha = 0.45f),
                                Color.White.copy(alpha = 0.14f)
                            )
                        )
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 92.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { /* consume clicks inside sheet */ }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(40.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.28f))
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NothingSectionTag(
                                label = "MENU",
                                dotColor = activeTheme.accentColor
                            )
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1F222A))
                                    .border(
                                        1.dp,
                                        Color.White.copy(alpha = 0.22f),
                                        CircleShape
                                    )
                                    .clickable { menuExpanded = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close Menu",
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                        LiquidGlassMenuRow(
                            title = "Permissions",
                            subtitle = if (allPermissionsGranted) {
                                "All required access granted"
                            } else {
                                "Location, Do Not Disturb & background"
                            },
                            icon = if (allPermissionsGranted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                            iconBg = if (allPermissionsGranted) {
                                GeoColors.Mint.copy(alpha = 0.20f)
                            } else {
                                activeTheme.accentColor.copy(alpha = 0.24f)
                            },
                            iconTint = if (allPermissionsGranted) GeoColors.Mint else brightAccentText,
                            selected = selectedTab == "PERMISSIONS",
                            badgeText = if (allPermissionsGranted) "ALL SET" else "SETUP",
                            badgeBg = if (allPermissionsGranted) {
                                GeoColors.Mint.copy(alpha = 0.20f)
                            } else {
                                activeTheme.accentColor.copy(alpha = 0.26f)
                            },
                            badgeBorder = if (allPermissionsGranted) {
                                GeoColors.Mint.copy(alpha = 0.65f)
                            } else {
                                brightAccentText.copy(alpha = 0.55f)
                            },
                            badgeTextColor = if (allPermissionsGranted) Color(0xFF86EFAC) else brightAccentText,
                            onClick = {
                                menuExpanded = false
                                onSelectPermissions()
                            }
                        )

                        LiquidGlassMenuRow(
                            title = "About",
                            subtitle = "About GeoRing, creator & feedback",
                            icon = Icons.Rounded.Info,
                            iconBg = if (selectedTab == "ABOUT") activeTheme.accentColor else Color(0xFF232732),
                            iconTint = if (selectedTab == "ABOUT") activeTheme.onAccentColor else Color.White,
                            selected = selectedTab == "ABOUT",
                            badgeText = null,
                            badgeBg = activeTheme.accentColor.copy(alpha = 0.26f),
                            badgeBorder = brightAccentText.copy(alpha = 0.55f),
                            badgeTextColor = brightAccentText,
                            onClick = {
                                menuExpanded = false
                                onSelectAbout()
                            }
                        )

                        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF181B22),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable(enabled = hasVibrationMotor) { onToggleVibrateOnSwitch(!vibrateOnModeSwitch) }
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
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(
                                            if (vibrateOnModeSwitch) activeTheme.accentColor.copy(alpha = 0.22f)
                                            else Color(0xFF232732)
                                        )
                                        .border(
                                            1.dp,
                                            Color.White.copy(alpha = 0.16f),
                                            RoundedCornerShape(13.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Vibration,
                                        contentDescription = "Switch Vibration",
                                        tint = if (vibrateOnModeSwitch) brightAccentText else Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Switch Vibration",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = if (hasVibrationMotor) "Triple-buzz when mode changes" else "Unavailable — no vibration motor",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFD0D4DE),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Switch(
                                    checked = vibrateOnModeSwitch,
                                    enabled = hasVibrationMotor,
                                    onCheckedChange = onToggleVibrateOnSwitch,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = activeTheme.onAccentColor,
                                        checkedTrackColor = activeTheme.accentColor,
                                        uncheckedThumbColor = Color(0xFFD0D4DE),
                                        uncheckedTrackColor = Color(0xFF2A2E38),
                                        uncheckedBorderColor = Color.White.copy(alpha = 0.2f)
                                    )
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF181B22),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(13.dp))
                                            .background(activeTheme.accentColor.copy(alpha = 0.22f))
                                            .border(
                                                1.dp,
                                                Color.White.copy(alpha = 0.16f),
                                                RoundedCornerShape(13.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SaveAlt,
                                            contentDescription = "Backup & Restore",
                                            tint = brightAccentText,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "Backup & Restore",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "${storeConfig.zones.size} saved location${if (storeConfig.zones.size == 1) "" else "s"} • Offline file",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFD0D4DE),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFF232732),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .clickable { showBackupGuide = true }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Info,
                                                contentDescription = "How Backup & Restore works",
                                                tint = brightAccentText,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = activeTheme.accentColor.copy(alpha = 0.20f),
                                        border = BorderStroke(1.dp, brightAccentText.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                if (storeConfig.zones.isEmpty()) {
                                                    Toast.makeText(context, "Add at least one location to export.", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    menuExpanded = false
                                                    exportBackupLauncher.launch(buildBackupFilename())
                                                }
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.FileUpload,
                                                contentDescription = "Export",
                                                tint = brightAccentText,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = "Export",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF232732),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                if (storeConfig.zones.isEmpty()) {
                                                    Toast.makeText(context, "Add at least one location to share.", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    menuExpanded = false
                                                    shareBackupFile()
                                                }
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Share,
                                                contentDescription = "Share",
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = "Share",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF232732),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                menuExpanded = false
                                                importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.FileDownload,
                                                contentDescription = "Import",
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = "Import",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBackupGuide) {
        val activeTheme = GeoColors.activeTheme
        val brightAccent = when (activeTheme) {
            AppAccentTheme.RED -> Color(0xFFFF8A90)
            AppAccentTheme.PURPLE -> Color(0xFFD8B4FE)
            AppAccentTheme.YELLOW -> Color(0xFFFDE047)
            AppAccentTheme.GREEN -> Color(0xFF4ADE80)
            AppAccentTheme.DARK_BLUE -> Color(0xFF93C5FD)
        }
        Dialog(
            onDismissRequest = { showBackupGuide = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = true
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showBackupGuide = false }
                    )
                    .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 84.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xFA111318),
                    border = BorderStroke(
                        1.25.dp,
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.30f),
                                activeTheme.accentColor.copy(alpha = 0.38f),
                                Color.White.copy(alpha = 0.14f)
                            )
                        )
                    ),
                    shadowElevation = 24.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = brightAccent,
                                    modifier = Modifier.size(19.dp)
                                )
                                Text(
                                    text = "Backup & Transfer Guide",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF232732),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable { showBackupGuide = false }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Close guide",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                        BackupGuideStepCard(
                            step = "STEP 1 • OLD PHONE",
                            title = "Back Up Your Locations",
                            body = "• Tap Export to save GeoRing_Backup_DDMMYYYY.json directly to Downloads, Documents, or your Google Drive folder.\n• Or tap Share to send the file straight to your new phone using Quick Share, WhatsApp (Message Yourself), Telegram, or Email.",
                            accentColor = brightAccent
                        )

                        BackupGuideStepCard(
                            step = "STEP 2 • TRANSFER TO NEW PHONE",
                            title = "Move the Backup File",
                            body = "• If you saved to Google Drive, simply sign in to the same Google account on your new phone.\n• If you used Quick Share, WhatsApp, or Email, download or save the .json file onto your new phone.",
                            accentColor = brightAccent
                        )

                        BackupGuideStepCard(
                            step = "STEP 3 • NEW PHONE SETUP",
                            title = "Restore & Start Monitoring",
                            body = "1. Install GeoRing on your new phone and grant the required permissions in Menu → Permissions.\n2. Open Menu → Backup & Restore → Import.\n3. Select your GeoRing_Backup_*.json file from Google Drive or Downloads.\n4. All saved locations, Building Outlines, radii, modes, and vibration settings restore instantly without duplicates.",
                            accentColor = brightAccent
                        )

                        Text(
                            text = "100% private & offline: GeoRing never uploads your locations anywhere. Your data stays strictly inside the file you save or share.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFA0A6B4),
                            lineHeight = 16.5.sp
                        )

                        Button(
                            onClick = { showBackupGuide = false },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = activeTheme.accentColor,
                                contentColor = activeTheme.onAccentColor
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(vertical = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .padding(bottom = 2.dp)
                        ) {
                            Text("Got It", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupGuideStepCard(
    step: String,
    title: String,
    body: String,
    accentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF181B22),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = step,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
                color = accentColor
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD5D9E2),
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun LiquidGlassMenuRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    selected: Boolean,
    badgeText: String?,
    badgeBg: Color,
    badgeBorder: Color,
    badgeTextColor: Color,
    onClick: () -> Unit
) {
    val activeTheme = GeoColors.activeTheme
    val rowBg = if (selected) Color(0xFF1B2030) else Color(0xFF181B22)
    val rowBorder = if (selected) {
        activeTheme.accentColor.copy(alpha = 0.85f)
    } else {
        Color.White.copy(alpha = 0.14f)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = rowBg,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, rowBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(iconBg)
                    .border(
                        1.dp,
                        Color.White.copy(alpha = 0.16f),
                        RoundedCornerShape(13.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(21.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD0D4DE),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (badgeText != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeBg,
                    border = BorderStroke(1.dp, badgeBorder)
                ) {
                    Text(
                        text = badgeText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = badgeTextColor,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = Color(0xFFD0D4DE),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun BottomBarTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.secondary else Color.Transparent,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable { onClick() }
    ) {
        var tabFontSize by remember(label) { mutableStateOf(11.sp) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 11.dp, horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label.uppercase(),
                fontFamily = FontFamily.Monospace,
                fontSize = tabFontSize,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                letterSpacing = 0.45.sp,
                color = if (selected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                onTextLayout = { result ->
                    if (result.hasVisualOverflow && tabFontSize.value > 8.5f) {
                        tabFontSize = (tabFontSize.value - 0.5f).sp
                    }
                }
            )
        }
    }
}

@Composable
fun GeoRingerFooter(
    onShowMessage: (String) -> Unit,
    bottomPadding: Dp = 12.dp
) {
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        )
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 18.dp,
                        end = 18.dp,
                        top = 14.dp,
                        bottom = bottomPadding
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            ) {
                                append("GeoRing")
                            }
                            append("  •  © 2026 ")
                            withStyle(
                                SpanStyle(
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            ) {
                                append(CREATOR_NAME)
                            }
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$CREATOR_LOCATION  •  Made using Gemini",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.width(12.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FooterIconButton(
                        contentDescription = "Email",
                        vectorIcon = Icons.Rounded.Email,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = {
                            openDirectEmail(context) {
                                onShowMessage("No email app found on this device.")
                            }
                        }
                    )
                    FooterIconButton(
                        contentDescription = "GitHub",
                        drawableIcon = R.drawable.ic_github,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = {
                            openExternalUrl(context, CREATOR_GITHUB_URL) {
                                onShowMessage("Could not open GitHub link.")
                            }
                        }
                    )
                    FooterIconButton(
                        contentDescription = "LinkedIn",
                        drawableIcon = R.drawable.ic_linkedin,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = {
                            openExternalUrl(context, CREATOR_LINKEDIN_URL) {
                                onShowMessage("Could not open LinkedIn link.")
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FooterIconButton(
    contentDescription: String,
    vectorIcon: ImageVector? = null,
    @DrawableRes drawableIcon: Int? = null,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (drawableIcon != null) {
            Icon(
                painter = painterResource(id = drawableIcon),
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        } else if (vectorIcon != null) {
            Icon(
                imageVector = vectorIcon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
