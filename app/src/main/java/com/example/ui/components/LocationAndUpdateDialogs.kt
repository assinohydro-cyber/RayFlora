package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.remote.GitHubReleaseInfo
import com.example.ui.theme.StatusHealthyGreen
import com.example.viewmodel.AppUpdateUiState
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private data class CityPreset(
    val latitude: Double,
    val longitude: Double,
    val label: String
)

private val GLOBAL_CITY_PRESETS = listOf(
    CityPreset(25.4197, 51.4547, "Umm Ebairiya, Qatar"),
    CityPreset(25.2854, 51.5310, "Doha, Qatar"),
    CityPreset(25.6804, 51.4969, "Al Khor, Qatar"),
    CityPreset(25.1715, 51.6034, "Al Wakrah, Qatar"),
    CityPreset(25.4246, 51.4910, "Lusail, Qatar"),
    CityPreset(25.2919, 51.4244, "Al Rayyan, Qatar"),
    CityPreset(25.2048, 55.2708, "Dubai, UAE"),
    CityPreset(24.4539, 54.3773, "Abu Dhabi, UAE"),
    CityPreset(24.7136, 46.6753, "Riyadh, Saudi Arabia"),
    CityPreset(30.0444, 31.2357, "Cairo, Egypt"),
    CityPreset(51.5072, -0.1276, "London, UK"),
    CityPreset(48.8566, 2.3522, "Paris, France"),
    CityPreset(40.7128, -74.0060, "New York, US"),
    CityPreset(37.7749, -122.4194, "San Francisco, CA"),
    CityPreset(35.6762, 139.6503, "Tokyo, Japan"),
    CityPreset(-33.8688, 151.2093, "Sydney, Australia")
)

@SuppressLint("MissingPermission")
@Suppress("DEPRECATION")
@Composable
fun FirstInstallOrPickerLocationDialog(
    isFirstInstall: Boolean,
    currentLatitude: Double,
    currentLongitude: Double,
    currentLabel: String,
    onConfirmLocation: (Double, Double, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedLat by remember(currentLatitude) { mutableDoubleStateOf(currentLatitude) }
    var selectedLon by remember(currentLongitude) { mutableDoubleStateOf(currentLongitude) }
    var selectedLabel by remember(currentLabel) { mutableStateOf(currentLabel) }
    var searchQuery by remember { mutableStateOf("") }
    var isLocating by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val filteredPresets = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) GLOBAL_CITY_PRESETS
        else GLOBAL_CITY_PRESETS.filter { it.label.lowercase().contains(q) }
    }

    suspend fun resolveLabelFromCoords(lat: Double, lon: Double): String = withContext(Dispatchers.IO) {
        runCatching {
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            val addr = addresses?.firstOrNull()
            val city = addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea
            val country = addr?.countryName
            when {
                !city.isNullOrBlank() && !country.isNullOrBlank() -> "$city, $country"
                !city.isNullOrBlank() -> city
                !country.isNullOrBlank() -> country
                else -> String.format(Locale.US, "GPS (%.2f°, %.2f°)", lat, lon)
            }
        }.getOrElse {
            String.format(Locale.US, "GPS (%.2f°, %.2f°)", lat, lon)
        }
    }

    fun fetchDeviceGpsLocation() {
        isLocating = true
        statusMessage = null
        val client = LocationServices.getFusedLocationProviderClient(context)
        fun handleCoords(lat: Double, lon: Double) {
            scope.launch {
                val label = resolveLabelFromCoords(lat, lon)
                selectedLat = lat
                selectedLon = lon
                selectedLabel = label
                isLocating = false
                if (isFirstInstall) {
                    onConfirmLocation(lat, lon, label)
                } else {
                    statusMessage = "Detected: $label"
                }
            }
        }
        client.lastLocation
            .addOnSuccessListener { lastLoc ->
                if (lastLoc != null) {
                    handleCoords(lastLoc.latitude, lastLoc.longitude)
                } else {
                    client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                        .addOnSuccessListener { freshLoc ->
                            if (freshLoc != null) {
                                handleCoords(freshLoc.latitude, freshLoc.longitude)
                            } else {
                                isLocating = false
                                statusMessage = "GPS unavailable right now—pick a city below or search."
                            }
                        }
                        .addOnFailureListener {
                            isLocating = false
                            statusMessage = "Could not detect GPS. Pick a city below."
                        }
                }
            }
            .addOnFailureListener {
                isLocating = false
                statusMessage = "Could not detect GPS. Pick a city below."
            }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            fetchDeviceGpsLocation()
        } else {
            statusMessage = "Location permission declined. Choose your city below."
        }
    }

    Dialog(
        onDismissRequest = {
            if (!isFirstInstall) onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isFirstInstall,
            dismissOnClickOutside = !isFirstInstall
        )
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 500.dp)
                .testTag(if (isFirstInstall) "first_install_location_dialog" else "location_picker_dialog")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.tertiary
                                        )
                                    )
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = if (isFirstInstall) "Set Your Location" else "Solar & Weather Location",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (isFirstInstall) {
                                    "Required for live sun path, room shadows & local weather"
                                } else {
                                    "Current: $selectedLabel"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!isFirstInstall) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close location dialog")
                        }
                    }
                }

                // GPS auto-detect CTA
                Button(
                    onClick = {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) {
                            fetchDeviceGpsLocation()
                        } else {
                            permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        }
                    },
                    enabled = !isLocating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("use_gps_location_btn")
                ) {
                    if (isLocating) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Detecting Location...")
                    } else {
                        Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Use My Current Location (GPS)")
                    }
                }

                // Search any city globally
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search city or country") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("location_search_input")
                    )
                    FilledTonalButton(
                        onClick = {
                            val query = searchQuery.trim()
                            if (query.isNotEmpty()) {
                                isLocating = true
                                statusMessage = null
                                scope.launch {
                                    val found = withContext(Dispatchers.IO) {
                                        runCatching {
                                            Geocoder(context, Locale.getDefault()).getFromLocationName(query, 1)?.firstOrNull()
                                        }.getOrNull()
                                    }
                                    isLocating = false
                                    if (found != null) {
                                        val city = found.locality ?: found.adminArea ?: query
                                        val country = found.countryName
                                        val cleanLabel = if (!country.isNullOrBlank() && !city.equals(country, ignoreCase = true)) {
                                            "$city, $country"
                                        } else city
                                        selectedLat = found.latitude
                                        selectedLon = found.longitude
                                        selectedLabel = cleanLabel
                                        statusMessage = "Found $cleanLabel"
                                    } else {
                                        statusMessage = "No exact match for \"$query\". Select a city below."
                                    }
                                }
                            }
                        },
                        enabled = searchQuery.isNotBlank() && !isLocating,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("find_city_btn")
                    ) {
                        Text("Find")
                    }
                }

                if (statusMessage != null) {
                    Text(
                        text = statusMessage!!,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 230.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    filteredPresets.forEach { preset ->
                        val isSelected = selectedLabel == preset.label
                        Surface(
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = if (isSelected) BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedLat = preset.latitude
                                    selectedLon = preset.longitude
                                    selectedLabel = preset.label
                                    statusMessage = null
                                }
                                .testTag("city_preset_${preset.label}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected location",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (!isFirstInstall) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Cancel")
                        }
                    }
                    Button(
                        onClick = { onConfirmLocation(selectedLat, selectedLon, selectedLabel) },
                        modifier = Modifier
                            .weight(1.4f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("confirm_location_btn")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isFirstInstall) "Set Location" else "Save Location",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GitHubUpdatesDialog(
    savedGithubRepo: String,
    updateState: AppUpdateUiState,
    onSaveAndCheckRepo: (String) -> Unit,
    onCheckNow: () -> Unit,
    onClearRepo: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var repoInput by remember(savedGithubRepo) { mutableStateOf(savedGithubRepo) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 500.dp)
                .testTag("github_updates_dialog")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column {
                            Text(
                                text = "GitHub Updates & Version",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close updates dialog")
                    }
                }

                OutlinedTextField(
                    value = repoInput,
                    onValueChange = { repoInput = it },
                    label = { Text("GitHub Repository (owner/repo or URL)") },
                    placeholder = { Text("username/rayflora") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("github_repo_input")
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { onSaveAndCheckRepo(repoInput) },
                        enabled = repoInput.isNotBlank() && updateState !is AppUpdateUiState.Checking,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("save_check_github_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save & Check")
                    }
                    if (savedGithubRepo.isNotBlank()) {
                        OutlinedButton(
                            onClick = onCheckNow,
                            enabled = updateState !is AppUpdateUiState.Checking,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("check_github_now_btn")
                        ) {
                            Text("Recheck")
                        }
                    }
                }

                // Status Feedback Area
                when (updateState) {
                    AppUpdateUiState.Idle -> {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Link your GitHub repository above and publish versioned GitHub Releases (e.g. v1.2.0) with an APK asset to receive update alerts automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    AppUpdateUiState.Checking -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                            Text("Checking GitHub releases...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    is AppUpdateUiState.UpToDate -> {
                        Surface(
                            color = StatusHealthyGreen.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, StatusHealthyGreen.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusHealthyGreen)
                                Column {
                                    Text(
                                        text = "Up to date (v${updateState.checkedVersion})",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = StatusHealthyGreen
                                    )
                                    Text(
                                        text = "Tracked repo: github.com/${updateState.repoSlug}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    is AppUpdateUiState.UpdateAvailable -> {
                        val rel = updateState.release
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.CloudDownload,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "New Version Available: ${rel.latestVersionTag}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = rel.releaseNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Button(
                                    onClick = {
                                        val targetUrl = rel.apkDownloadUrl ?: rel.releasePageUrl
                                        openExternalUrl(context, targetUrl)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("download_github_update_btn")
                                ) {
                                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (rel.apkDownloadUrl != null) "Download New APK on GitHub" else "Open GitHub Release")
                                }
                            }
                        }
                    }
                    is AppUpdateUiState.Error -> {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text(
                                    text = updateState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }

                if (savedGithubRepo.isNotBlank()) {
                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TextButton(onClick = onClearRepo) {
                            Text("Unlink Repository")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NewUpdateAvailableDialog(
    release: GitHubReleaseInfo,
    onDismissLater: () -> Unit,
    onSkipVersion: () -> Unit
) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismissLater) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("new_update_available_dialog")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column {
                        Text(
                            text = "App Update Available",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} → ${release.latestVersionTag}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Text(
                    text = release.releaseTitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )

                Text(
                    text = release.releaseNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis
                )

                Button(
                    onClick = {
                        val url = release.apkDownloadUrl ?: release.releasePageUrl
                        openExternalUrl(context, url)
                        onDismissLater()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("update_prompt_download_btn")
                ) {
                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Get Update from GitHub")
                }

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(onClick = onSkipVersion) {
                        Text("Skip Version")
                    }
                    TextButton(onClick = onDismissLater) {
                        Text("Later")
                    }
                }
            }
        }
    }
}

private fun openExternalUrl(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
