package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PotAssetProvider
import com.example.data.model.PotEntity
import com.example.data.model.PotLifecycleStage
import com.example.data.model.PotVisualState
import com.example.data.model.TreatmentCategory
import com.example.data.model.TreatmentEntity
import com.example.notifications.TreatmentReminderWorker
import com.example.ui.components.LogTreatmentWithDateTimeDialog
import com.example.ui.theme.StatusDueRed
import com.example.ui.theme.StatusHealthyGreen
import com.example.ui.theme.StatusWarningYellow
import com.example.ui.theme.SunAmberTertiary
import com.example.viewmodel.FloorPlanUiState
import com.example.viewmodel.WeatherUiState

private enum class TreatmentTab(val label: String) {
    QUEUE("Due Queue"),
    LIBRARY("Library")
}

@Composable
fun TreatmentsScreen(
    state: FloorPlanUiState,
    weatherState: WeatherUiState,
    onRefreshWeather: () -> Unit,
    onPostponeWeatherSensitive: () -> Unit,
    onAddCustomTreatment: (String, TreatmentCategory, Int, String, Boolean, String) -> Unit,
    onDeleteTreatment: (String) -> Unit,
    onLogTreatmentForPot: (PotEntity, TreatmentEntity, Long, String, String) -> Unit,
    onTriggerNotificationCheck: () -> Unit,
    onResolveDueTreatmentForPot: (PotEntity, String?, TreatmentEntity, Long, String, String) -> Unit = { p, _, tr, ts, d, n ->
        onLogTreatmentForPot(p, tr, ts, d, n)
    },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeTabIndex by remember { mutableIntStateOf(0) }
    var expandedTreatmentId by remember { mutableStateOf<String?>(null) }
    var showAddTreatmentDialog by remember { mutableStateOf(false) }
    var logDialogPot by remember { mutableStateOf<PotEntity?>(null) }
    var logDialogDueTreatmentId by remember { mutableStateOf<String?>(null) }
    var notifPermissionGranted by remember {
        mutableStateOf(TreatmentReminderWorker.hasNotificationPermission(context))
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifPermissionGranted = granted
        if (granted) onTriggerNotificationCheck()
    }

    val dueAndWarningPots = remember(state.allPots, state.potStatuses) {
        state.allPots.filter { pot ->
            val vs = state.potStatuses[pot.id]?.visualState
            pot.stage == PotLifecycleStage.PLANTED &&
                (vs == PotVisualState.PLANTED_RED_DUE || vs == PotVisualState.PLANTED_YELLOW_WARNING)
        }.sortedBy { state.potStatuses[it.id]?.daysUntilDue ?: 99 }
    }

    val treatmentMap = remember(state.treatments) { state.treatments.associateBy { it.id } }
    val activeTab = TreatmentTab.entries[activeTabIndex]

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddTreatmentDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_custom_treatment_fab")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add treatment")
                    Spacer(Modifier.width(6.dp))
                    Text("New", style = MaterialTheme.typography.labelLarge)
                }
            }
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 14.dp,
                bottom = innerPadding.calculateBottomPadding() + 88.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Minimal Header
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Treatments", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "${dueAndWarningPots.size} due • ${state.treatments.size} formulas",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            if (!notifPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onTriggerNotificationCheck()
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("check_alerts_now_btn")
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (notifPermissionGranted) "Alerts" else "Enable")
                    }
                }
            }

            // Compact Weather Strip (only expands warning if needed)
            item {
                CompactWeatherStrip(
                    locationLabel = state.preferences.locationLabel,
                    weatherState = weatherState,
                    onRefresh = onRefreshWeather,
                    onPostpone = onPostponeWeatherSensitive
                )
            }

            // Clean 2-Segment Switcher: Due Queue vs Library
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(4.dp)
                    ) {
                        TreatmentTab.entries.forEachIndexed { idx, tab ->
                            val selected = activeTabIndex == idx
                            val count = if (tab == TreatmentTab.QUEUE) dueAndWarningPots.size else state.treatments.size
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                shadowElevation = if (selected) 2.dp else 0.dp,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { activeTabIndex = idx }
                                    .testTag("treatments_tab_${tab.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                    Text(
                                        text = "${tab.label} ($count)",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (activeTab == TreatmentTab.QUEUE) {
                if (dueAndWarningPots.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = StatusHealthyGreen.copy(alpha = 0.10f)),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth().padding(24.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusHealthyGreen, modifier = Modifier.size(36.dp))
                                Text("All caught up", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Every planted pot is on schedule.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(dueAndWarningPots, key = { it.id }) { pot ->
                        val status = state.potStatuses[pot.id]!!
                        val isRed = status.visualState == PotVisualState.PLANTED_RED_DUE
                        val accent = if (isRed) StatusDueRed else StatusWarningYellow
                        val tr = status.nextDueSchedule?.let { treatmentMap[it.treatmentId] }
                        val dueBadge = if (isRed) {
                            if ((status.daysUntilDue ?: 0) < 0) "${-(status.daysUntilDue ?: 0)}d overdue" else "Due today"
                        } else {
                            "In ${status.daysUntilDue}d"
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Image(
                                    painter = painterResource(PotAssetProvider.drawableFor(pot.shape, status.visualState)),
                                    contentDescription = pot.label,
                                    modifier = Modifier.size(48.dp).clip(CircleShape)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = pot.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = tr?.name ?: "Treatment",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        color = accent.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "$dueBadge • ${pot.roomName}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        logDialogPot = pot
                                        logDialogDueTreatmentId = status.nextDueSchedule?.treatmentId
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Log")
                                }
                            }
                        }
                    }
                }
            } else {
                items(state.treatments, key = { it.id }) { treatment ->
                    val expanded = expandedTreatmentId == treatment.id
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                expandedTreatmentId = if (expanded) null else treatment.id
                            }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                ) {
                                    Icon(Icons.Default.Science, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = treatment.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${treatment.treatmentCategory.label} • Every ${treatment.frequencyDays}d",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (expanded) "Collapse details" else "Show details",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            AnimatedVisibility(visible = expanded) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(top = 10.dp)
                                ) {
                                    Text(
                                        text = "Dosage: ${treatment.dosageGuide}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (treatment.notes.isNotBlank()) {
                                        Text(
                                            text = treatment.notes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (treatment.isOutdoorWeatherSensitive) {
                                            Surface(color = SunAmberTertiary.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                                                Text(
                                                    text = "Weather-Sensitive",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SunAmberTertiary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        } else {
                                            Spacer(Modifier.width(1.dp))
                                        }
                                        if (treatment.isCustom) {
                                            TextButton(
                                                onClick = { onDeleteTreatment(treatment.id) },
                                                colors = ButtonDefaults.textButtonColors(contentColor = StatusDueRed)
                                            ) {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Remove")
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
    }

    if (showAddTreatmentDialog) {
        AddCustomTreatmentDialog(
            onDismiss = { showAddTreatmentDialog = false },
            onConfirm = { name, cat, freq, dosage, sensitive, notes ->
                onAddCustomTreatment(name, cat, freq, dosage, sensitive, notes)
                showAddTreatmentDialog = false
            }
        )
    }

    val potForLog = logDialogPot
    if (potForLog != null && state.treatments.isNotEmpty()) {
        val activeDueId = logDialogDueTreatmentId ?: state.potStatuses[potForLog.id]?.nextDueSchedule?.treatmentId
        LogTreatmentWithDateTimeDialog(
            potLabel = potForLog.label,
            treatments = state.treatments,
            initialTreatmentId = activeDueId,
            onDismiss = {
                logDialogPot = null
                logDialogDueTreatmentId = null
            },
            onConfirm = { tr, ts, dosage, notes ->
                onResolveDueTreatmentForPot(potForLog, activeDueId, tr, ts, dosage, notes)
                logDialogPot = null
                logDialogDueTreatmentId = null
            }
        )
    }
}

@Composable
private fun CompactWeatherStrip(
    locationLabel: String,
    weatherState: WeatherUiState,
    onRefresh: () -> Unit,
    onPostpone: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth().testTag("weather_smart_delay_card")
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    when (weatherState) {
                        is WeatherUiState.Loading -> {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Updating forecast...", style = MaterialTheme.typography.bodyMedium)
                        }
                        is WeatherUiState.Error -> {
                            Column {
                                Text(locationLabel, style = MaterialTheme.typography.labelLarge)
                                Text("Offline forecast", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        is WeatherUiState.Success -> {
                            val f = weatherState.forecast
                            Column {
                                Text(
                                    text = "$locationLabel • ${f.currentTempC.toInt()}°C",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${f.conditionLabel} • High ${f.maxTempNext3DaysC.toInt()}°C • Rain ${f.maxRainProbPercent}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (weatherState is WeatherUiState.Error) {
                    TextButton(onClick = onPostpone) { Text("Shift +2d") }
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh weather forecast")
                }
            }

            if (weatherState is WeatherUiState.Success && weatherState.forecast.shouldPostponeOutdoorSprays) {
                val f = weatherState.forecast
                Surface(
                    color = StatusWarningYellow.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = StatusWarningYellow, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = f.advisoryTitle ?: "Delay outdoor sprays",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = StatusWarningYellow,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(
                            onClick = onPostpone,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 40.dp).testTag("postpone_weather_btn")
                        ) {
                            Text("Delay +2d", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddCustomTreatmentDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, TreatmentCategory, Int, String, Boolean, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(TreatmentCategory.FOLIAR_SPRAY) }
    var freqStr by remember { mutableStateOf("14") }
    var dosage by remember { mutableStateOf("4 mL per 1 L water") }
    var weatherSensitive by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Treatment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Treatment Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_treatment_name_input")
                )
                Text("Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TreatmentCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label.split(" ").first(), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = freqStr,
                    onValueChange = { freqStr = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Frequency (Days)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dosage,
                    onValueChange = { dosage = it },
                    label = { Text("Dosage Guide") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Rain / Heatwave Sensitive", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = weatherSensitive, onCheckedChange = { weatherSensitive = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    onConfirm(
                        name,
                        category,
                        freqStr.toIntOrNull() ?: 14,
                        dosage,
                        weatherSensitive,
                        notes
                    )
                },
                modifier = Modifier.testTag("confirm_add_treatment_btn")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
