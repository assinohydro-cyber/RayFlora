package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PlantCatalog
import com.example.data.model.PotAssetProvider
import com.example.data.model.PotEntity
import com.example.data.model.PotLifecycleStage
import com.example.data.model.PotVisualState
import com.example.data.model.QatarSoilType
import com.example.data.model.TreatmentEntity
import com.example.data.model.TreatmentLogEntity
import com.example.domain.PotStatusSummary
import com.example.domain.PotWaterStatus
import com.example.ui.theme.StatusDueRed
import com.example.ui.theme.StatusHealthyGreen
import com.example.ui.theme.StatusLockedSlate
import com.example.ui.theme.StatusWarningYellow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeftHistoryDrawer(
    visible: Boolean,
    pot: PotEntity?,
    statusSummary: PotStatusSummary?,
    waterStatus: PotWaterStatus?,
    treatments: List<TreatmentEntity>,
    logsForPot: List<TreatmentLogEntity>,
    onClose: () -> Unit,
    onTransformChange: (posX: Float, posY: Float, scale: Float, rotationDeg: Float) -> Unit,
    onLifecycleChange: (PotLifecycleStage, String?) -> Unit,
    onWaterPot: () -> Unit,
    onSoilTypeChange: (QatarSoilType) -> Unit,
    onLogTreatment: (TreatmentEntity, Long, String, String) -> Unit,
    onOpenLightMeter: () -> Unit,
    onOpenCareGuide: (String) -> Unit,
    onDeletePot: (String) -> Unit,
    onTogglePositionLock: (String) -> Unit = {},
    onResolveDueTreatment: (PotEntity, String?, TreatmentEntity, Long, String, String) -> Unit = { _, _, tr, ts, d, n ->
        onLogTreatment(tr, ts, d, n)
    },
    modifier: Modifier = Modifier
) {
    var showLogDialog by remember { mutableStateOf(false) }
    var showLifecycleDialog by remember { mutableStateOf(false) }

    AnimatedVisibility(
        visible = visible && pot != null,
        enter = slideInHorizontally(animationSpec = spring()) { -it },
        exit = slideOutHorizontally(animationSpec = spring()) { -it },
        modifier = modifier
    ) {
        if (pot == null) return@AnimatedVisibility
        val visualState = statusSummary?.visualState ?: PotVisualState.EMPTY
        val speciesGuide = pot.speciesId?.let { PlantCatalog.byId(it) }
        val dateFmt = remember { SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.getDefault()) }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 12.dp,
            shape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
            modifier = Modifier
                .fillMaxHeight()
                .width(324.dp)
                .testTag("left_history_drawer")
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Image(
                            painter = painterResource(PotAssetProvider.drawableFor(pot.shape, visualState)),
                            contentDescription = pot.label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pot.label,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1
                            )
                            Text(
                                text = speciesGuide?.commonName ?: pot.stage.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${pot.roomName} • ${if (pot.isOutdoor) "Outdoor" else "Indoor"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("close_left_drawer_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close history panel")
                        }
                    }
                }

                // Status badge
                item {
                    val statusColor = when (visualState) {
                        PotVisualState.PLANTED_RED_DUE -> StatusDueRed
                        PotVisualState.PLANTED_YELLOW_WARNING -> StatusWarningYellow
                        PotVisualState.PLANTED_NORMAL -> StatusHealthyGreen
                        else -> StatusLockedSlate
                    }
                    Surface(
                        color = statusColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = visualState.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = statusColor
                                )
                                val nextDue = statusSummary?.nextDueSchedule
                                if (nextDue != null) {
                                    val tName = treatments.firstOrNull { it.id == nextDue.treatmentId }?.name ?: "Treatment"
                                    val daysText = when (val d = statusSummary.daysUntilDue ?: 0) {
                                        0 -> "Due today"
                                        in Int.MIN_VALUE..-1 -> "${-d}d overdue"
                                        else -> "Due in $d day(s)"
                                    }
                                    Text(
                                        text = "Next: $tName ($daysText)",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }

                // Qatar Smart Watering Card & Soil Selector
                if (pot.stage == PotLifecycleStage.PLANTED && waterStatus != null) {
                    item {
                        val waterAccent = if (waterStatus.needsWater) Color(0xFF0288D1) else Color(0xFF00897B)
                        Surface(
                            color = waterAccent.copy(alpha = 0.11f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, waterAccent.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth().testTag("water_status_card")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(waterAccent)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.WaterDrop,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = if (waterStatus.needsWater) {
                                                    "Needs Water Now"
                                                } else {
                                                    val d = waterStatus.daysUntilWater.coerceAtLeast(1)
                                                    "Hydrated • Next in ${d}d"
                                                },
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = waterAccent
                                            )
                                            Text(
                                                text = waterStatus.explanation,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                if (waterStatus.lastWateredAtMillis != null) {
                                    Text(
                                        text = "Last watered: ${dateFmt.format(Date(waterStatus.lastWateredAtMillis))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Button(
                                    onClick = onWaterPot,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = waterAccent,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.fillMaxWidth().testTag("water_pot_btn")
                                ) {
                                    Icon(Icons.Default.WaterDrop, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (waterStatus.needsWater) {
                                            "Water Plant Now (Every ${waterStatus.recommendedIntervalDays}d)"
                                        } else {
                                            "Water Again (Reset ${waterStatus.recommendedIntervalDays}d Timer)"
                                        }
                                    )
                                }

                                Text(
                                    text = "Soil Mix",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    QatarSoilType.entries.forEach { soil ->
                                        val isChosen = pot.qatarSoilType == soil
                                        FilterChip(
                                            selected = isChosen,
                                            onClick = { onSoilTypeChange(soil) },
                                            label = { Text(soil.displayName, style = MaterialTheme.typography.labelSmall) },
                                            modifier = Modifier.testTag("drawer_soil_chip_${soil.name}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (pot.stage == PotLifecycleStage.SOIL_ONLY) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Text(
                                    text = "Prepared Soil Mix: ${pot.qatarSoilType.displayName}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    QatarSoilType.entries.forEach { soil ->
                                        FilterChip(
                                            selected = pot.qatarSoilType == soil,
                                            onClick = { onSoilTypeChange(soil) },
                                            label = { Text(soil.displayName, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Spatial Controls (Scale & Rotation)
                item {
                    var sliderScale by remember(pot.id, pot.scale) { mutableFloatStateOf(pot.scale) }
                    var sliderRot by remember(pot.id, pot.rotationDeg) { mutableFloatStateOf(pot.rotationDeg) }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "SPATIAL TRANSFORM",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Size (${String.format("%.2fx", sliderScale)})", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    text = if (pot.isPositionLocked) "Locked in place" else "Drag pot on map to move",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (pot.isPositionLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Slider(
                                value = sliderScale,
                                enabled = !pot.isPositionLocked,
                                onValueChange = {
                                    sliderScale = it
                                    onTransformChange(pot.posX, pot.posY, it, sliderRot)
                                },
                                valueRange = 0.55f..2.2f,
                                modifier = Modifier.testTag("pot_scale_slider")
                            )
                            Text("Rotation (${sliderRot.toInt()}°)", style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = sliderRot,
                                enabled = !pot.isPositionLocked,
                                onValueChange = {
                                    sliderRot = it
                                    onTransformCommitSafe(pot, sliderScale, it, onTransformChange)
                                },
                                valueRange = -180f..180f,
                                modifier = Modifier.testTag("pot_rotation_slider")
                            )
                        }
                    }
                }

                // Lifecycle stage & Conditional Locking
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = { showLifecycleDialog = true },
                            modifier = Modifier.weight(1f).testTag("change_pot_stage_btn")
                        ) {
                            Text(
                                text = when (pot.stage) {
                                    PotLifecycleStage.EMPTY -> "Add Soil / Plant"
                                    PotLifecycleStage.SOIL_ONLY -> "Plant Species"
                                    PotLifecycleStage.PLANTED -> "Change Plant"
                                }
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenLightMeter,
                            modifier = Modifier.weight(1f).testTag("open_pot_light_meter_btn")
                        ) {
                            Icon(Icons.Default.WbSunny, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Light Meter")
                        }
                    }
                }

                // Conditional lock vs. Active Planted actions
                if (pot.stage != PotLifecycleStage.PLANTED) {
                    item {
                        Surface(
                            color = StatusLockedSlate.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = StatusLockedSlate)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Treatments & fertilizer reminders are locked in ${pot.stage.label} state. Transition this pot to Planted to unlock schedules.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showLogDialog = true },
                                modifier = Modifier.fillMaxWidth().testTag("log_treatment_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Log Treatment (Date Picker)")
                            }
                            if (speciesGuide != null) {
                                OutlinedButton(
                                    onClick = { onOpenCareGuide(speciesGuide.id) },
                                    modifier = Modifier.fillMaxWidth().testTag("open_care_guide_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("${speciesGuide.commonName} Care Guide")
                                }
                            }
                        }
                    }
                }

                item {
                    HorizontalDivider()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Treatment History (${logsForPot.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }

                if (logsForPot.isEmpty()) {
                    item {
                        Text(
                            text = if (pot.stage == PotLifecycleStage.PLANTED) {
                                "No treatments logged yet. Tap \"Log Treatment\" to record fertilizers or sprays with exact date & time."
                            } else {
                                "No logs available for non-planted containers."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(logsForPot, key = { it.id }) { log ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = log.treatmentName,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = dateFmt.format(Date(log.appliedAtMillis)),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Dosage: ${log.dosageUsed}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (log.notes.isNotBlank()) {
                                    Text(
                                        text = log.notes,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilledTonalButton(
                            onClick = { onTogglePositionLock(pot.id) },
                            colors = if (pot.isPositionLocked) {
                                ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                ButtonDefaults.filledTonalButtonColors()
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("lock_pot_position_btn")
                        ) {
                            Icon(
                                imageVector = if (pot.isPositionLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = if (pot.isPositionLocked) "Unlock pot position" else "Lock pot position",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (pot.isPositionLocked) "Unlock" else "Lock Place",
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = { onDeletePot(pot.id) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusDueRed),
                            border = BorderStroke(1.dp, StatusDueRed.copy(alpha = 0.45f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("delete_pot_btn")
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Delete Pot", maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    if (showLogDialog && pot != null && treatments.isNotEmpty()) {
        val dueTreatmentId = statusSummary?.nextDueSchedule?.treatmentId
        LogTreatmentWithDateTimeDialog(
            potLabel = pot.label,
            treatments = treatments,
            initialTreatmentId = dueTreatmentId,
            onDismiss = { showLogDialog = false },
            onConfirm = { tr, appliedAt, dosage, notes ->
                onResolveDueTreatment(pot, dueTreatmentId, tr, appliedAt, dosage, notes)
                showLogDialog = false
            }
        )
    }

    if (showLifecycleDialog && pot != null) {
        LifecycleTransitionDialog(
            pot = pot,
            onDismiss = { showLifecycleDialog = false },
            onConfirm = { newStage, speciesId ->
                onLifecycleChange(newStage, speciesId)
                showLifecycleDialog = false
            }
        )
    }
}

private fun onTransformCommitSafe(
    pot: PotEntity,
    scale: Float,
    rot: Float,
    cb: (Float, Float, Float, Float) -> Unit
) {
    cb(pot.posX, pot.posY, scale, rot)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogTreatmentWithDateTimeDialog(
    potLabel: String,
    treatments: List<TreatmentEntity>,
    initialTreatmentId: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (TreatmentEntity, Long, String, String) -> Unit
) {
    val defaultTreatment = remember(treatments, initialTreatmentId) {
        treatments.firstOrNull { it.id == initialTreatmentId } ?: treatments.first()
    }
    var selectedTreatment by remember(defaultTreatment) { mutableStateOf(defaultTreatment) }
    var expanded by remember { mutableStateOf(false) }
    var dosage by remember(selectedTreatment) { mutableStateOf(selectedTreatment.dosageGuide) }
    var notes by remember { mutableStateOf("") }

    val initialCal = remember { Calendar.getInstance() }
    var chosenTimestamp by remember { mutableStateOf(initialCal.timeInMillis) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val fmt = remember { SimpleDateFormat("EEE, MMM dd, yyyy • HH:mm", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Treatment • $potLabel") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded }
                ) {
                    OutlinedTextField(
                        value = selectedTreatment.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Treatment / Fertilizer") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        treatments.forEach { tr ->
                            DropdownMenuItem(
                                text = { Text("${tr.name} (every ${tr.frequencyDays}d)") },
                                onClick = {
                                    selectedTreatment = tr
                                    dosage = tr.dosageGuide
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                // Exact Date & Time picker trigger
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDatePicker = true }
                        .testTag("pick_treatment_date_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Application Date & Time", style = MaterialTheme.typography.labelSmall)
                            Text(fmt.format(Date(chosenTimestamp)), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                OutlinedTextField(
                    value = dosage,
                    onValueChange = { dosage = it },
                    label = { Text("Dosage Used") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedTreatment, chosenTimestamp, dosage, notes) },
                modifier = Modifier.testTag("confirm_log_treatment_btn")
            ) {
                Text("Save Log")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = chosenTimestamp)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pickedUtc = dateState.selectedDateMillis ?: chosenTimestamp
                        val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                            timeInMillis = pickedUtc
                        }
                        val localCal = Calendar.getInstance().apply {
                            timeInMillis = chosenTimestamp
                            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                        }
                        chosenTimestamp = localCal.timeInMillis
                        showDatePicker = false
                        showTimePicker = true
                    }
                ) { Text("Next: Time") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showTimePicker) {
        val cal = remember(chosenTimestamp) { Calendar.getInstance().apply { timeInMillis = chosenTimestamp } }
        val timeState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE)
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select Time Applied") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        cal.set(Calendar.HOUR_OF_DAY, timeState.hour)
                        cal.set(Calendar.MINUTE, timeState.minute)
                        chosenTimestamp = cal.timeInMillis
                        showTimePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun LifecycleTransitionDialog(
    pot: PotEntity,
    onDismiss: () -> Unit,
    onConfirm: (PotLifecycleStage, String?) -> Unit
) {
    var selectedStage by remember { mutableStateOf(pot.stage) }
    var selectedCategory by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedSpecies by remember { mutableStateOf(PlantCatalog.byId(pot.speciesId)) }

    val filteredSpecies = remember(selectedCategory, searchQuery) {
        PlantCatalog.species.filter { sp ->
            val catMatch = selectedCategory == "All" || sp.category == selectedCategory
            val q = searchQuery.trim().lowercase()
            val textMatch = q.isEmpty() ||
                sp.commonName.lowercase().contains(q) ||
                sp.scientificName.lowercase().contains(q) ||
                sp.category.lowercase().contains(q)
            catMatch && textMatch
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pot Lifecycle • ${pot.label}") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                PotLifecycleStage.entries.forEach { stage ->
                    val selected = selectedStage == stage
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedStage = stage }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Image(
                                painter = painterResource(
                                    PotAssetProvider.drawableFor(
                                        pot.shape,
                                        when (stage) {
                                            PotLifecycleStage.EMPTY -> PotVisualState.EMPTY
                                            PotLifecycleStage.SOIL_ONLY -> PotVisualState.SOIL_ONLY
                                            PotLifecycleStage.PLANTED -> PotVisualState.PLANTED_NORMAL
                                        }
                                    )
                                ),
                                contentDescription = stage.label,
                                modifier = Modifier.size(36.dp).clip(CircleShape)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(stage.label, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = when (stage) {
                                        PotLifecycleStage.EMPTY -> "Container only • Treatments locked"
                                        PotLifecycleStage.SOIL_ONLY -> "Prepared soil • Treatments locked"
                                        PotLifecycleStage.PLANTED -> "Active plant • Schedules & alerts enabled"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (selectedStage == PotLifecycleStage.PLANTED) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        PlantCatalog.categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search plant...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().height(165.dp)
                    ) {
                        LazyColumn(
                            contentPadding = PaddingValues(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(filteredSpecies, key = { it.id }) { sp ->
                                val isPicked = selectedSpecies.id == sp.id
                                Surface(
                                    color = if (isPicked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { selectedSpecies = sp }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = sp.commonName,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (isPicked) FontWeight.Bold else FontWeight.Medium
                                                )
                                            )
                                            Text(
                                                text = "${sp.category} • ${sp.lightRequirement.label}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (isPicked) {
                                            Icon(Icons.Default.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onConfirm(
                    selectedStage,
                    if (selectedStage == PotLifecycleStage.PLANTED) selectedSpecies.id else null
                )
            }) {
                Text("Apply State")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
