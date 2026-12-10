package com.example.ui.screens

import android.annotation.SuppressLint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Texture
import androidx.compose.material.icons.filled.ViewSidebar
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Window
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.FloorStyle
import com.example.data.model.PlantCatalog
import com.example.data.model.PotAssetProvider
import com.example.data.model.PotLifecycleStage
import com.example.data.model.PotShape
import com.example.data.model.PotVisualState
import com.example.data.model.QatarSoilType
import com.example.data.model.TreatmentEntity
import com.example.ui.components.FirstInstallOrPickerLocationDialog
import com.example.ui.components.FloorPlanCanvas
import com.example.ui.components.LeftHistoryDrawer
import com.example.ui.components.LightMeterPanel
import com.example.ui.components.LightMeterPlantPickerDialog
import com.example.ui.components.LogTreatmentWithDateTimeDialog
import com.example.ui.components.QHomeBrandHeaderLockup
import com.example.ui.components.drawFloorTexture
import com.example.ui.theme.StatusDueRed
import com.example.ui.theme.StatusHealthyGreen
import com.example.ui.theme.SunAmberTertiary
import com.example.viewmodel.FloorPlanMode
import com.example.viewmodel.FloorPlanUiState
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private data class DraftRoomRect(val x: Float, val y: Float, val w: Float, val h: Float)

@Composable
fun FloorPlanScreen(
    state: FloorPlanUiState,
    onSetMode: (FloorPlanMode) -> Unit,
    onSelectPot: (String?) -> Unit,
    onSelectWall: (String?) -> Unit,
    onSelectRoom: (String?) -> Unit,
    onDeleteWall: (String) -> Unit,
    onToggleWallWindow: (String) -> Unit,
    onDeleteRoom: (String) -> Unit,
    onCancelToolOrSelection: () -> Unit,
    onCloseLeftHistory: () -> Unit,
    onMoveAndTransformPot: (String, Float, Float, Float, Float) -> Unit,
    onAddPot: (String, PotShape, PotLifecycleStage, String?, QatarSoilType?) -> Unit,
    onLifecycleChange: (com.example.data.model.PotEntity, PotLifecycleStage, String?) -> Unit,
    onWaterPot: (String) -> Unit,
    onUpdatePotSoilType: (String, QatarSoilType) -> Unit,
    onLogTreatment: (com.example.data.model.PotEntity, TreatmentEntity, Long, String, String) -> Unit,
    onDeletePot: (String) -> Unit,
    onAddWall: (Float, Float, Float, Float, Boolean) -> Unit,
    onUndoWall: () -> Unit,
    onUndoRoom: () -> Unit,
    onAddRoom: (String, Float, Float, Float, Float, String, Boolean) -> Unit,
    onSetFloorPlanTraceUri: (String?) -> Unit,
    onToggleGridSnap: (Boolean) -> Unit,
    onOpenLightMeter: (Boolean) -> Unit,
    onSetMeterSpot: (Float, Float) -> Unit,
    onUpdateSunTime: (Boolean?, Double?, Int?) -> Unit,
    onApplyBatchTreatment: (TreatmentEntity, Long, String) -> Unit,
    onApplyBatchWater: () -> Unit,
    onDeleteBatchPots: () -> Unit,
    onClearBatch: () -> Unit,
    onSetLocation: (Double, Double, String) -> Unit,
    onSetHouseDirection: (Float) -> Unit,
    onOpenCareGuide: (String) -> Unit,
    onRefreshLiveSunTime: () -> Unit = {},
    onSelectFloorPlan: (String) -> Unit = {},
    onCreateFloorPlan: (String, Boolean) -> Unit = { _, _ -> },
    onRenameFloorPlan: (String, String) -> Unit = { _, _ -> },
    onDeleteFloorPlan: (String) -> Unit = {},
    onSetFloorStyle: (FloorStyle) -> Unit = {},
    onUpdateRoomFloorStyle: (String, FloorStyle) -> Unit = { _, _ -> },
    onAddQuickFloorZone: (Float, Float, Float, Float, FloorStyle) -> Unit = { _, _, _, _, _ -> },
    onUpdateRoomBounds: (String, Float, Float, Float, Float) -> Unit = { _, _, _, _, _ -> },
    onUpdateRoomTileScale: (String, Float) -> Unit = { _, _ -> },
    onUpdateWallEndpoints: (String, Float, Float, Float, Float) -> Unit = { _, _, _, _, _ -> },
    onResizeWallByStep: (String, Float) -> Unit = { _, _ -> },
    onStartLightMeterForPot: (String?, String?) -> Unit = { _, _ -> },
    onSetLightSensorActive: (Boolean) -> Unit = {},
    hasUpdateAvailable: Boolean = false,
    onOpenAppUpdates: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(Unit) {
        onRefreshLiveSunTime()
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshLiveSunTime()
                onSetLightSensorActive(true)
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                onSetLightSensorActive(false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            onSetLightSensorActive(false)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var showAddPotDialog by remember { mutableStateOf(false) }
    var draftRoomRect by remember { mutableStateOf<DraftRoomRect?>(null) }
    var showBatchTreatDialog by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var showOrientationDialog by remember { mutableStateOf(false) }
    var showFloorPlanManager by remember { mutableStateOf(false) }
    var showLightMeterPlantPicker by remember { mutableStateOf(false) }
    var floorPickerRoomId by remember { mutableStateOf<String?>(null) }

    var layoutZoom by remember { mutableFloatStateOf(1f) }
    var layoutPan by remember { mutableStateOf(Offset.Zero) }
    var layoutRotationDeg by remember { mutableFloatStateOf(0f) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onSetFloorPlanTraceUri(uri.toString())
        }
    }

    val selectedPot = remember(state.pots, state.selectedPotId) {
        state.pots.firstOrNull { it.id == state.selectedPotId }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Studio Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QHomeBrandHeaderLockup(
                        locationLabel = state.preferences.locationLabel,
                        onLocationClick = { showLocationDialog = true },
                        modifier = Modifier.weight(1f)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalButton(
                            onClick = {
                                if (state.isLightMeterOpen) {
                                    onOpenLightMeter(false)
                                } else {
                                    showLightMeterPlantPicker = true
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("toggle_light_meter_btn")
                        ) {
                            Icon(Icons.Default.WbSunny, contentDescription = null, modifier = Modifier.size(16.dp), tint = SunAmberTertiary)
                            Spacer(Modifier.width(4.dp))
                            Text("Light Meter", style = MaterialTheme.typography.labelLarge)
                        }

                        Box {
                            IconButton(
                                onClick = onOpenAppUpdates,
                                modifier = Modifier.testTag("open_updates_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SystemUpdate,
                                    contentDescription = if (hasUpdateAvailable) "New GitHub app update available" else "App version and GitHub updates",
                                    tint = if (hasUpdateAvailable) StatusHealthyGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (hasUpdateAvailable) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 8.dp, end = 8.dp)
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(StatusHealthyGreen)
                                        .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                if (state.activeTraceImageUri != null) {
                                    onSetFloorPlanTraceUri(null)
                                } else {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            },
                            modifier = Modifier.testTag("import_floorplan_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = if (state.activeTraceImageUri != null) "Clear floor plan underlay" else "Import floor plan photo to trace",
                                tint = if (state.activeTraceImageUri != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Multi-Layout Floor Plan Switcher (Main House, Rooftop, Outdoor Yard, etc.)
                FloorPlanSwitcherBar(
                    state = state,
                    onSelectPlan = { planId ->
                        layoutZoom = 1f
                        layoutPan = Offset.Zero
                        onSelectFloorPlan(planId)
                    },
                    onOpenManager = { showFloorPlanManager = true }
                )

                // Dynamic Sun Time & Month Scrubber
                SunScrubberBar(
                    state = state,
                    onUpdateSunTime = onUpdateSunTime
                )
            }
        }

        // Main Blueprint Canvas + Right-Side Tool Dock + Floating Drawers & Action Bars
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            FloorPlanCanvas(
                state = state,
                layoutZoom = layoutZoom,
                layoutPan = layoutPan,
                layoutRotationDeg = layoutRotationDeg,
                onViewportTransform = { zoomFactor, rotDelta, panDelta, centroid, viewCenter ->
                    val oldZoom = layoutZoom
                    val newZoom = (oldZoom * zoomFactor).coerceIn(0.55f, 3.5f)
                    val actualZoom = newZoom / oldZoom
                    val rel = centroid - (viewCenter + layoutPan)
                    val rad = Math.toRadians(rotDelta.toDouble())
                    val cosR = cos(rad).toFloat()
                    val sinR = sin(rad).toFloat()
                    val rotatedRel = Offset(
                        (rel.x * cosR - rel.y * sinR) * actualZoom,
                        (rel.x * sinR + rel.y * cosR) * actualZoom
                    )
                    layoutZoom = newZoom
                    layoutRotationDeg = (layoutRotationDeg + rotDelta) % 360f
                    layoutPan = centroid + panDelta - viewCenter - rotatedRel
                },
                onSelectPot = onSelectPot,
                onSelectWall = onSelectWall,
                onSelectRoom = onSelectRoom,
                onMoveAndTransformPot = onMoveAndTransformPot,
                onAddWall = onAddWall,
                onDraftRoomReady = { x, y, w, h ->
                    if (state.mode == FloorPlanMode.FLOORING) {
                        onAddQuickFloorZone(x, y, w, h, state.activeFloorStyle)
                    } else {
                        draftRoomRect = DraftRoomRect(x, y, w, h)
                    }
                },
                onSetMeterSpot = onSetMeterSpot,
                onUpdateRoomBounds = onUpdateRoomBounds,
                onUpdateWallEndpoints = onUpdateWallEndpoints,
                modifier = Modifier.fillMaxSize()
            )

            // Selected Wall / Selected Room Action Pill OR Mode Helper Pill
            val selectedWall = remember(state.walls, state.selectedWallId) {
                state.walls.firstOrNull { it.id == state.selectedWallId }
            }
            val selectedRoom = remember(state.rooms, state.selectedRoomId) {
                state.rooms.firstOrNull { it.id == state.selectedRoomId }
            }

            if (selectedWall != null) {
                val wallLenMeters = remember(selectedWall.startX, selectedWall.startY, selectedWall.endX, selectedWall.endY) {
                    kotlin.math.hypot(selectedWall.endX - selectedWall.startX, selectedWall.endY - selectedWall.startY) / 100f
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(22.dp),
                    tonalElevation = 6.dp,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, StatusDueRed.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp, start = 12.dp, end = 88.dp)
                        .testTag("selected_wall_bar")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            Column {
                                Text(
                                    text = if (selectedWall.isWindow) "Window" else "Wall",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = String.format(Locale.US, "%.2fm", wallLenMeters),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = { onResizeWallByStep(selectedWall.id, -20f) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 40.dp).testTag("shrink_wall_btn")
                            ) {
                                Text("−", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            }
                            FilledTonalButton(
                                onClick = { onResizeWallByStep(selectedWall.id, 20f) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 40.dp).testTag("grow_wall_btn")
                            ) {
                                Text("+", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            }
                            FilledTonalButton(
                                onClick = { onToggleWallWindow(selectedWall.id) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp).testTag("toggle_wall_window_btn")
                            ) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (selectedWall.isWindow) "Wall" else "Window", style = MaterialTheme.typography.labelMedium)
                            }
                            FilledTonalButton(
                                onClick = { onDeleteWall(selectedWall.id) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp).testTag("delete_wall_btn")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete wall", tint = StatusDueRed, modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = onCancelToolOrSelection,
                                modifier = Modifier.size(40.dp).testTag("cancel_wall_selection_btn")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Cancel wall selection")
                            }
                        }
                    }
                }
            } else if (selectedRoom != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(22.dp),
                    tonalElevation = 6.dp,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, StatusDueRed.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp, start = 12.dp, end = 88.dp)
                        .testTag("selected_room_bar")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = selectedRoom.name,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${FloorStyle.fromName(selectedRoom.floorStyle).displayName} • ${String.format(Locale.US, "%.1f×%.1fm", selectedRoom.width / 100f, selectedRoom.height / 100f)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            FilledTonalButton(
                                onClick = { floorPickerRoomId = selectedRoom.id },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp).testTag("change_room_floor_btn")
                            ) {
                                Icon(Icons.Default.Texture, contentDescription = "Change floor", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Floor", style = MaterialTheme.typography.labelMedium)
                            }
                            FilledTonalButton(
                                onClick = { onDeleteRoom(selectedRoom.id) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp).testTag("delete_room_btn")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete room", tint = StatusDueRed, modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = onCancelToolOrSelection,
                                modifier = Modifier.size(40.dp).testTag("cancel_room_selection_btn")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Cancel room selection")
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Tile Size",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Slider(
                                value = selectedRoom.tileScale.coerceIn(0.45f, 2.4f),
                                onValueChange = { newScale -> onUpdateRoomTileScale(selectedRoom.id, newScale) },
                                valueRange = 0.45f..2.4f,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(28.dp)
                                    .testTag("room_tile_scale_slider")
                            )
                            Text(
                                text = "${(selectedRoom.tileScale * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            } else if (state.mode != FloorPlanMode.SELECT_POTS) {
                Surface(
                    color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp, start = 12.dp, end = 88.dp)
                ) {
                    val hint = when (state.mode) {
                        FloorPlanMode.DRAW_WALLS -> "Drag to draw wall • Tap wall to resize or delete"
                        FloorPlanMode.DRAW_WINDOWS -> "Drag to place window • Tap to resize or delete"
                        FloorPlanMode.ADD_ROOM -> "Drag rectangle for room • Tap to resize or delete"
                        FloorPlanMode.FLOORING -> "Tap room to apply ${state.activeFloorStyle.displayName} • Drag corners to resize"
                        FloorPlanMode.BATCH_SELECT -> "Tap pots for bulk care"
                        FloorPlanMode.DELETE_ELEMENT -> "Tap any wall or room to delete"
                        FloorPlanMode.SELECT_POTS -> ""
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                    ) {
                        Text(
                            text = hint,
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        TextButton(
                            onClick = onCancelToolOrSelection,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("cancel_mode_pill_btn")
                        ) {
                            Text(
                                text = "Cancel",
                                color = MaterialTheme.colorScheme.primaryContainer,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }

            // Right-Side Floating Vertical Tool Dock
            RightFloorPlanToolbar(
                state = state,
                onSetMode = onSetMode,
                onUndoWall = onUndoWall,
                onUndoRoom = onUndoRoom,
                onToggleGridSnap = onToggleGridSnap,
                onCancel = onCancelToolOrSelection,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(
                        top = 10.dp,
                        end = 10.dp,
                        bottom = if (state.mode == FloorPlanMode.FLOORING && !state.isLightMeterOpen) 172.dp else 84.dp
                    )
            )

            // Layout View Controls (Zoom, Rotate Layout & House Compass Direction) at Bottom-Start
            if (!state.isLeftHistoryOpen && !state.isLightMeterOpen && state.mode != FloorPlanMode.BATCH_SELECT && state.mode != FloorPlanMode.FLOORING) {
                LayoutViewControlsPill(
                    zoom = layoutZoom,
                    rotationDeg = layoutRotationDeg,
                    houseNorthDeg = state.preferences.houseNorthOffsetDeg,
                    onZoomIn = { layoutZoom = (layoutZoom * 1.2f).coerceAtMost(3.5f) },
                    onZoomOut = { layoutZoom = (layoutZoom / 1.2f).coerceAtLeast(0.55f) },
                    onRotateStep = { layoutRotationDeg = (layoutRotationDeg + 45f) % 360f },
                    onResetView = {
                        layoutZoom = 1f
                        layoutPan = Offset.Zero
                        layoutRotationDeg = 0f
                    },
                    onOpenDirection = { showOrientationDialog = true },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 10.dp, bottom = 14.dp)
                )
            }

            // Add Pot FAB (Bottom End)
            if (!state.isLightMeterOpen && state.mode != FloorPlanMode.BATCH_SELECT && state.mode != FloorPlanMode.FLOORING) {
                FloatingActionButton(
                    onClick = { showAddPotDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                        .testTag("add_pot_fab")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add pot")
                        Spacer(Modifier.width(6.dp))
                        Text("Add Pot", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Flooring Finish Picker Palette (shown when Floor tool is selected)
            if (state.mode == FloorPlanMode.FLOORING && !state.isLightMeterOpen) {
                FlooringPalettePanel(
                    activeFloorStyle = state.activeFloorStyle,
                    onSelectStyle = onSetFloorStyle,
                    onClose = onCancelToolOrSelection,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                )
            }

            // Left-Side Treatment History, Qatar Watering & Spatial Control Panel
            LeftHistoryDrawer(
                visible = state.isLeftHistoryOpen && state.mode == FloorPlanMode.SELECT_POTS,
                pot = selectedPot,
                statusSummary = selectedPot?.let { state.potStatuses[it.id] },
                waterStatus = selectedPot?.let { state.potWaterStatuses[it.id] },
                treatments = state.treatments,
                logsForPot = selectedPot?.let { p -> state.logs.filter { it.potId == p.id } } ?: emptyList(),
                onClose = onCloseLeftHistory,
                onTransformChange = { px, py, sc, rot ->
                    selectedPot?.let { onMoveAndTransformPot(it.id, px, py, sc, rot) }
                },
                onLifecycleChange = { stage, speciesId ->
                    selectedPot?.let { onLifecycleChange(it, stage, speciesId) }
                },
                onWaterPot = {
                    selectedPot?.let { onWaterPot(it.id) }
                },
                onSoilTypeChange = { soil ->
                    selectedPot?.let { onUpdatePotSoilType(it.id, soil) }
                },
                onLogTreatment = { tr, ts, dosage, notes ->
                    selectedPot?.let { onLogTreatment(it, tr, ts, dosage, notes) }
                },
                onOpenLightMeter = {
                    onStartLightMeterForPot(selectedPot?.id, selectedPot?.speciesId)
                },
                onOpenCareGuide = onOpenCareGuide,
                onDeletePot = onDeletePot,
                modifier = Modifier.align(Alignment.CenterStart)
            )

            // Live Sunlight Suitability Meter Bottom Sheet
            val analysis = state.sunlightAnalysis
            if (state.isLightMeterOpen && analysis != null) {
                LightMeterPanel(
                    analysis = analysis,
                    potLabel = selectedPot?.label,
                    hasHardwareSensor = state.hasHardwareLightSensor,
                    onSwitchPlant = { showLightMeterPlantPicker = true },
                    onClose = { onOpenLightMeter(false) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }

            // Batch Operations Floating Bar
            if (state.mode == FloorPlanMode.BATCH_SELECT) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                    shadowElevation = 10.dp,
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .testTag("batch_action_bar")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${state.selectedBatchPotIds.size} Selected",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Water in bulk, log treatments, or remove",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onDeleteBatchPots,
                                enabled = state.selectedBatchPotIds.isNotEmpty(),
                                modifier = Modifier.testTag("batch_delete_btn")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete selected pots", tint = StatusDueRed)
                            }
                            IconButton(onClick = {
                                onClearBatch()
                                onSetMode(FloorPlanMode.SELECT_POTS)
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "Exit batch mode")
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = onApplyBatchWater,
                                enabled = state.selectedBatchPotIds.isNotEmpty(),
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0288D1),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("batch_water_btn")
                            ) {
                                Icon(Icons.Default.WaterDrop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Water All", maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = { showBatchTreatDialog = true },
                                enabled = state.selectedBatchPotIds.isNotEmpty(),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("batch_apply_treatment_btn")
                            ) {
                                Text("Bulk Log", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddPotDialog) {
        AddPotDialog(
            onDismiss = { showAddPotDialog = false },
            onAdd = { label, shape, stage, speciesId, soilType ->
                onAddPot(label, shape, stage, speciesId, soilType)
                showAddPotDialog = false
            }
        )
    }

    val roomDraft = draftRoomRect
    if (roomDraft != null) {
        AddRoomDialog(
            onDismiss = { draftRoomRect = null },
            onConfirm = { name, style, isOutdoor ->
                onAddRoom(name, roomDraft.x, roomDraft.y, roomDraft.w, roomDraft.h, style, isOutdoor)
                draftRoomRect = null
            }
        )
    }

    if (showBatchTreatDialog && state.treatments.isNotEmpty()) {
        LogTreatmentWithDateTimeDialog(
            potLabel = "${state.selectedBatchPotIds.size} Selected Pots",
            treatments = state.treatments,
            onDismiss = { showBatchTreatDialog = false },
            onConfirm = { tr, appliedAt, _, notes ->
                onApplyBatchTreatment(tr, appliedAt, notes)
                showBatchTreatDialog = false
            }
        )
    }

    if (showLocationDialog) {
        FirstInstallOrPickerLocationDialog(
            isFirstInstall = false,
            currentLatitude = state.preferences.latitude,
            currentLongitude = state.preferences.longitude,
            currentLabel = state.preferences.locationLabel,
            onConfirmLocation = { lat, lon, label ->
                onSetLocation(lat, lon, label)
                showLocationDialog = false
            },
            onDismiss = { showLocationDialog = false }
        )
    }

    if (showOrientationDialog) {
        OrientationAndDirectionDialog(
            layoutZoom = layoutZoom,
            layoutRotationDeg = layoutRotationDeg,
            houseNorthOffsetDeg = state.preferences.houseNorthOffsetDeg,
            onZoomChange = { layoutZoom = it.coerceIn(0.55f, 3.5f) },
            onLayoutRotationChange = { layoutRotationDeg = it },
            onHouseDirectionChange = onSetHouseDirection,
            onResetView = {
                layoutZoom = 1f
                layoutPan = Offset.Zero
                layoutRotationDeg = 0f
            },
            onDismiss = { showOrientationDialog = false }
        )
    }

    if (showFloorPlanManager) {
        FloorPlanManagerDialog(
            state = state,
            onSelectPlan = { planId ->
                layoutZoom = 1f
                layoutPan = Offset.Zero
                onSelectFloorPlan(planId)
                showFloorPlanManager = false
            },
            onCreatePlan = { name, isOutdoor ->
                layoutZoom = 1f
                layoutPan = Offset.Zero
                onCreateFloorPlan(name, isOutdoor)
                showFloorPlanManager = false
            },
            onRenamePlan = onRenameFloorPlan,
            onDeletePlan = onDeleteFloorPlan,
            onDismiss = { showFloorPlanManager = false }
        )
    }

    val targetRoomForFloor = floorPickerRoomId?.let { id -> state.rooms.firstOrNull { it.id == id } }
    if (targetRoomForFloor != null) {
        ChangeRoomFloorDialog(
            roomName = targetRoomForFloor.name,
            currentStyle = FloorStyle.fromName(targetRoomForFloor.floorStyle),
            onSelectStyle = { style ->
                onUpdateRoomFloorStyle(targetRoomForFloor.id, style)
                floorPickerRoomId = null
            },
            onDismiss = { floorPickerRoomId = null }
        )
    }

    if (showLightMeterPlantPicker) {
        LightMeterPlantPickerDialog(
            activeFloorPlanId = state.activeFloorPlanId,
            floorPlans = state.floorPlans,
            activeLayoutPots = state.pots,
            allPots = state.allPots,
            potStatuses = state.potStatuses,
            selectedPotId = state.selectedPotId,
            onSelectLayoutPot = { pot ->
                showLightMeterPlantPicker = false
                onStartLightMeterForPot(pot.id, pot.speciesId)
            },
            onSelectCatalogSpecies = { speciesId ->
                showLightMeterPlantPicker = false
                onStartLightMeterForPot(null, speciesId)
            },
            onSelectGeneralSpot = {
                showLightMeterPlantPicker = false
                onStartLightMeterForPot(null, null)
            },
            onDismiss = { showLightMeterPlantPicker = false }
        )
    }
}

@Composable
private fun RightFloorPlanToolbar(
    state: FloorPlanUiState,
    onSetMode: (FloorPlanMode) -> Unit,
    onUndoWall: () -> Unit,
    onUndoRoom: () -> Unit,
    onToggleGridSnap: (Boolean) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val showCancel = state.mode != FloorPlanMode.SELECT_POTS ||
        state.selectedWallId != null ||
        state.selectedRoomId != null

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier.testTag("right_side_toolbar")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .width(68.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 5.dp, vertical = 8.dp)
        ) {
            RightToolItem(
                selected = state.mode == FloorPlanMode.SELECT_POTS,
                label = "Pot",
                icon = Icons.Default.PanTool,
                onClick = { onSetMode(FloorPlanMode.SELECT_POTS) },
                testTag = "mode_pots"
            )
            RightToolItem(
                selected = state.mode == FloorPlanMode.DRAW_WALLS,
                label = "Wall",
                icon = Icons.Default.ViewSidebar,
                onClick = { onSetMode(FloorPlanMode.DRAW_WALLS) },
                testTag = "mode_walls"
            )
            RightToolItem(
                selected = state.mode == FloorPlanMode.ADD_ROOM,
                label = "Room",
                icon = Icons.Default.HomeWork,
                onClick = { onSetMode(FloorPlanMode.ADD_ROOM) },
                testTag = "mode_rooms"
            )
            RightToolItem(
                selected = state.mode == FloorPlanMode.FLOORING,
                label = "Floor",
                icon = Icons.Default.Texture,
                onClick = { onSetMode(FloorPlanMode.FLOORING) },
                testTag = "mode_flooring"
            )
            RightToolItem(
                selected = state.mode == FloorPlanMode.DRAW_WINDOWS,
                label = "Window",
                icon = Icons.Default.Window,
                onClick = { onSetMode(FloorPlanMode.DRAW_WINDOWS) },
                testTag = "mode_windows"
            )
            RightToolItem(
                selected = state.mode == FloorPlanMode.BATCH_SELECT,
                label = if (state.selectedBatchPotIds.isNotEmpty()) "Batch (${state.selectedBatchPotIds.size})" else "Batch",
                icon = Icons.Default.Checklist,
                onClick = { onSetMode(FloorPlanMode.BATCH_SELECT) },
                testTag = "mode_batch"
            )
            RightToolItem(
                selected = state.mode == FloorPlanMode.DELETE_ELEMENT,
                label = "Erase",
                icon = Icons.Default.Delete,
                activeContainer = StatusDueRed.copy(alpha = 0.14f),
                activeContent = StatusDueRed,
                onClick = { onSetMode(FloorPlanMode.DELETE_ELEMENT) },
                testTag = "mode_erase"
            )

            if (state.mode == FloorPlanMode.DRAW_WALLS || state.mode == FloorPlanMode.DRAW_WINDOWS || state.mode == FloorPlanMode.ADD_ROOM || state.mode == FloorPlanMode.FLOORING) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                RightToolItem(
                    selected = false,
                    label = "Undo",
                    icon = Icons.AutoMirrored.Filled.Undo,
                    onClick = {
                        if (state.mode == FloorPlanMode.ADD_ROOM || state.mode == FloorPlanMode.FLOORING) onUndoRoom() else onUndoWall()
                    },
                    testTag = if (state.mode == FloorPlanMode.ADD_ROOM || state.mode == FloorPlanMode.FLOORING) "undo_room_btn" else "undo_wall_btn"
                )
            }

            if (state.mode == FloorPlanMode.DRAW_WALLS || state.mode == FloorPlanMode.DRAW_WINDOWS || state.mode == FloorPlanMode.FLOORING) {
                RightToolItem(
                    selected = state.preferences.snapToGrid,
                    label = "Snap",
                    icon = Icons.Default.GridOn,
                    onClick = { onToggleGridSnap(!state.preferences.snapToGrid) },
                    testTag = "snap_grid_btn"
                )
            }

            if (showCancel) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                RightToolItem(
                    selected = true,
                    label = "Cancel",
                    icon = Icons.Default.Close,
                    activeContainer = StatusDueRed.copy(alpha = 0.12f),
                    activeContent = StatusDueRed,
                    onClick = onCancel,
                    testTag = "cancel_tool_btn"
                )
            }
        }
    }
}

@Composable
private fun RightToolItem(
    selected: Boolean,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    activeContainer: Color = MaterialTheme.colorScheme.primaryContainer,
    activeContent: Color = MaterialTheme.colorScheme.primary
) {
    Surface(
        color = if (selected) activeContainer else Color.Transparent,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) activeContent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) activeContent else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun SunScrubberBar(
    state: FloorPlanUiState,
    onUpdateSunTime: (Boolean?, Double?, Int?) -> Unit
) {
    val months = remember { listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec") }
    val hr = state.sunTime.hourDecimal.toInt().coerceIn(0, 23)
    val min = ((state.sunTime.hourDecimal - hr) * 60).toInt().coerceIn(0, 59)
    val timeStr = String.format(Locale.US, "%02d:%02d", hr, min)
    val isDaylight = state.solarPosition.isDaylight
    val monthLabel = months[(state.sunTime.month - 1).coerceIn(0, 11)]

    val statusText = if (isDaylight) {
        val prefix = if (state.sunTime.useLiveClock) "Live Sun" else "Preview"
        "$prefix • $monthLabel $timeStr • El ${state.solarPosition.elevationDeg.toInt()}°"
    } else {
        val prefix = if (state.sunTime.useLiveClock) "Night" else "Preview Night"
        "$prefix • $monthLabel $timeStr • No sun & shadows"
    }

    Surface(
        color = if (isDaylight) {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.48f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.60f)
        },
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isDaylight) Icons.Default.WbSunny else Icons.Default.NightsStay,
                        contentDescription = if (isDaylight) "Daytime sun active" else "Nighttime, no sun or shadows",
                        modifier = Modifier.size(16.dp),
                        tint = if (isDaylight) SunAmberTertiary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(6.dp))
                FilterChip(
                    selected = state.sunTime.useLiveClock,
                    onClick = { onUpdateSunTime(!state.sunTime.useLiveClock, null, null) },
                    label = { Text("Live", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.height(26.dp).testTag("sun_live_chip")
                )
            }

            if (!state.sunTime.useLiveClock) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Slider(
                        value = state.sunTime.hourDecimal.toFloat().coerceIn(0f, 23.75f),
                        onValueChange = { onUpdateSunTime(false, it.toDouble(), null) },
                        valueRange = 0f..23.75f,
                        modifier = Modifier.weight(1f).height(28.dp).testTag("sun_hour_slider")
                    )
                    TextButton(
                        onClick = {
                            val nextMonth = (state.sunTime.month % 12) + 1
                            onUpdateSunTime(false, null, nextMonth)
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text(monthLabel, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun LayoutViewControlsPill(
    zoom: Float,
    rotationDeg: Float,
    houseNorthDeg: Float,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onRotateStep: () -> Unit,
    onResetView: () -> Unit,
    onOpenDirection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isTransformed = kotlin.math.abs(zoom - 1f) > 0.04f || kotlin.math.abs(rotationDeg % 360f) > 1f
    val cardinal = cardinalLabel(houseNorthDeg)

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 4.dp,
        shadowElevation = 5.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier.testTag("layout_view_controls")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            IconButton(
                onClick = onZoomOut,
                modifier = Modifier.size(38.dp).testTag("zoom_out_btn")
            ) {
                Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out layout", modifier = Modifier.size(18.dp))
            }
            Text(
                text = String.format(Locale.US, "%.1fx", zoom),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onResetView)
                    .padding(horizontal = 4.dp, vertical = 6.dp)
            )
            IconButton(
                onClick = onZoomIn,
                modifier = Modifier.size(38.dp).testTag("zoom_in_btn")
            ) {
                Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in layout", modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = onRotateStep,
                modifier = Modifier.size(38.dp).testTag("rotate_layout_btn")
            ) {
                Icon(Icons.Default.RotateRight, contentDescription = "Rotate layout 45°", modifier = Modifier.size(18.dp))
            }
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenDirection)
                    .testTag("compass_direction_btn")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                ) {
                    Icon(
                        Icons.Default.Explore,
                        contentDescription = "Change house direction",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = cardinal,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (isTransformed) {
                IconButton(
                    onClick = onResetView,
                    modifier = Modifier.size(34.dp).testTag("reset_view_btn")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = "Reset layout view", modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

private fun cardinalLabel(deg: Float): String {
    val norm = ((deg % 360f) + 360f) % 360f
    return when (((norm + 22.5f) / 45f).toInt() % 8) {
        0 -> "N"
        1 -> "NE"
        2 -> "E"
        3 -> "SE"
        4 -> "S"
        5 -> "SW"
        6 -> "W"
        else -> "NW"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrientationAndDirectionDialog(
    layoutZoom: Float,
    layoutRotationDeg: Float,
    houseNorthOffsetDeg: Float,
    onZoomChange: (Float) -> Unit,
    onLayoutRotationChange: (Float) -> Unit,
    onHouseDirectionChange: (Float) -> Unit,
    onResetView: () -> Unit,
    onDismiss: () -> Unit
) {
    val directions = remember {
        listOf(
            0f to "N (Top)",
            45f to "NE",
            90f to "E (Right)",
            135f to "SE",
            180f to "S (Bottom)",
            225f to "SW",
            270f to "W (Left)",
            315f to "NW"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Layout View & House Direction") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Set House North Direction (${houseNorthOffsetDeg.toInt()}° • ${cardinalLabel(houseNorthOffsetDeg)})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Choose which direction on your floor plan faces true North so Qatar sunbeams & shadows match your real home.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    directions.forEach { (deg, label) ->
                        val selected = kotlin.math.abs(((houseNorthOffsetDeg - deg + 540f) % 360f) - 180f) < 12f
                        FilterChip(
                            selected = selected,
                            onClick = { onHouseDirectionChange(deg) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Slider(
                    value = houseNorthOffsetDeg,
                    onValueChange = onHouseDirectionChange,
                    valueRange = 0f..360f
                )

                HorizontalDivider()

                Text(
                    text = "Canvas Zoom (${String.format(Locale.US, "%.2fx", layoutZoom)})",
                    style = MaterialTheme.typography.titleSmall
                )
                Slider(
                    value = layoutZoom,
                    onValueChange = onZoomChange,
                    valueRange = 0.55f..3.5f
                )

                Text(
                    text = "Canvas Rotation (${layoutRotationDeg.toInt()}°)",
                    style = MaterialTheme.typography.titleSmall
                )
                Slider(
                    value = ((layoutRotationDeg + 180f) % 360f + 360f) % 360f - 180f,
                    onValueChange = onLayoutRotationChange,
                    valueRange = -180f..180f
                )

                OutlinedButton(
                    onClick = onResetView,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reset Zoom & View Rotation")
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun AddPotDialog(
    onDismiss: () -> Unit,
    onAdd: (String, PotShape, PotLifecycleStage, String?, QatarSoilType?) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var stage by remember { mutableStateOf(PotLifecycleStage.PLANTED) }
    var selectedCategory by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedSpecies by remember { mutableStateOf(PlantCatalog.species.first()) }
    var selectedSoil by remember {
        mutableStateOf(QatarSoilType.recommendedFor(PlantCatalog.species.first().id, isOutdoor = true))
    }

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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(26.dp),
            tonalElevation = 6.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .widthIn(max = 460.dp)
                .heightIn(max = 680.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text(
                            text = "Add Top-Down Pot",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Qatar & Indoor Botanical Planter",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close add pot dialog")
                    }
                }

                // Pot Label
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = {
                        Text(
                            if (stage == PotLifecycleStage.PLANTED) {
                                "Pot Label (e.g. Patio ${selectedSpecies.commonName})"
                            } else {
                                "Pot Label (e.g. Terrace Pot #1)"
                            }
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("new_pot_label_input")
                )

                // Pot Family (Clean equal-width row, never overflows)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Pot Shape",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PotShape.entries.forEach { shape ->
                            val isSelected = shape == PotShape.ROUND_TERRACOTTA
                            Surface(
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 44.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = shape.shortLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (shape.isCurrentlyAvailable) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }

                // Initial Lifecycle State (3 spacious equal-width tile cards — fixes vertical text wrapping!)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Initial Lifecycle State",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PotLifecycleStage.entries.forEach { s ->
                            val selected = stage == s
                            val subHint = when (s) {
                                PotLifecycleStage.EMPTY -> "No soil"
                                PotLifecycleStage.SOIL_ONLY -> "Ready"
                                PotLifecycleStage.PLANTED -> "Care active"
                            }
                            Surface(
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { stage = s }
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                                ) {
                                    Image(
                                        painter = painterResource(
                                            PotAssetProvider.drawableFor(
                                                PotShape.ROUND_TERRACOTTA,
                                                when (s) {
                                                    PotLifecycleStage.EMPTY -> PotVisualState.EMPTY
                                                    PotLifecycleStage.SOIL_ONLY -> PotVisualState.SOIL_ONLY
                                                    PotLifecycleStage.PLANTED -> PotVisualState.PLANTED_NORMAL
                                                }
                                            )
                                        ),
                                        contentDescription = s.label,
                                        modifier = Modifier.size(34.dp).clip(CircleShape)
                                    )
                                    Text(
                                        text = s.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                        ),
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = subHint,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }

                // Qatar & Home Plant Selector (Categorized + Searchable)
                if (stage == PotLifecycleStage.PLANTED) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Select Plant (Vegetables, Fruits, Flowers & Qatar Natives)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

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
                            placeholder = { Text("Search tomatoes, cucumber, jasmine, lime...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("search_plant_input")
                        )

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 140.dp, max = 200.dp)
                        ) {
                            if (filteredSpecies.isEmpty()) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(16.dp)) {
                                    Text(
                                        text = "No plants match \"$searchQuery\"",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    items(filteredSpecies, key = { it.id }) { sp ->
                                        val isPicked = selectedSpecies.id == sp.id
                                        Surface(
                                            color = if (isPicked) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable {
                                                    selectedSpecies = sp
                                                    selectedSoil = QatarSoilType.recommendedFor(sp.id, isOutdoor = true)
                                                }
                                                .testTag("pick_species_${sp.id}")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = sp.commonName,
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontWeight = if (isPicked) FontWeight.Bold else FontWeight.SemiBold
                                                        ),
                                                        color = if (isPicked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = "${sp.category} • ${sp.lightRequirement.label}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (isPicked) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = "Selected",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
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

                // Soil Type Selector (for Soil-Only or Planted pots)
                if (stage != PotLifecycleStage.EMPTY) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Soil Mix",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            QatarSoilType.entries.forEach { soil ->
                                FilterChip(
                                    selected = selectedSoil == soil,
                                    onClick = { selectedSoil = soil },
                                    label = { Text(soil.displayName, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }

                // Footer Actions
                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val finalLabel = if (label.isBlank() && stage == PotLifecycleStage.PLANTED) {
                                selectedSpecies.commonName
                            } else {
                                label
                            }
                            onAdd(
                                finalLabel,
                                PotShape.ROUND_TERRACOTTA,
                                stage,
                                if (stage == PotLifecycleStage.PLANTED) selectedSpecies.id else null,
                                if (stage == PotLifecycleStage.EMPTY) null else selectedSoil
                            )
                        },
                        modifier = Modifier.testTag("confirm_add_pot_btn")
                    ) {
                        Text("Place on Plan")
                    }
                }
            }
        }
    }
}

@Composable
private fun AddRoomDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableStateOf(FloorStyle.WOOD) }
    var isOutdoor by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Name New Room / Zone") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Room Name (e.g. West Balcony)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Floor Finish", style = MaterialTheme.typography.labelMedium)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(FloorStyle.entries, key = { it.name }) { style ->
                        FloorStyleSwatchCard(
                            style = style,
                            selected = selectedStyle == style,
                            onClick = {
                                selectedStyle = style
                                isOutdoor = style.isOutdoorDefault
                            }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Outdoor / Terrace Zone", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isOutdoor, onCheckedChange = { isOutdoor = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name, selectedStyle.name, isOutdoor) }) { Text("Create Room") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun FlooringPalettePanel(
    activeFloorStyle: FloorStyle,
    onSelectStyle: (FloorStyle) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf("All") }
    val filteredStyles = remember(selectedCategory) {
        if (selectedCategory == "All") {
            FloorStyle.entries.toList()
        } else {
            FloorStyle.entries.filter { it.category == selectedCategory }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
            .testTag("flooring_palette_panel")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Color(activeFloorStyle.swatchArgb))
                            .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Flooring • ${activeFloorStyle.displayName}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Tap a room to restyle, or drag on canvas for a new area",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(36.dp).testTag("close_flooring_palette_btn")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close flooring tool", modifier = Modifier.size(18.dp))
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                FloorStyle.categories.forEach { category ->
                    val isSelected = selectedCategory == category
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedCategory = category },
                        label = {
                            Text(
                                text = category,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                        },
                        modifier = Modifier
                            .height(30.dp)
                            .testTag("floor_category_${category.lowercase()}")
                    )
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(filteredStyles, key = { it.name }) { style ->
                    FloorStyleSwatchCard(
                        style = style,
                        selected = style == activeFloorStyle,
                        onClick = { onSelectStyle(style) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FloorStyleSwatchCard(
    style: FloorStyle,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f)
        },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        ),
        modifier = Modifier
            .width(78.dp)
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("floor_style_${style.name}")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .border(
                        width = 0.8.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(9.dp)
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawFloorTexture(
                        style = style,
                        left = 0f,
                        top = 0f,
                        w = size.width,
                        h = size.height,
                        worldScale = 0.42f
                    )
                }
                if (selected) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(3.dp)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected floor finish",
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }
            Text(
                text = style.displayName,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChangeRoomFloorDialog(
    roomName: String,
    currentStyle: FloorStyle,
    onSelectStyle: (FloorStyle) -> Unit,
    onDismiss: () -> Unit
) {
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
                .widthIn(max = 520.dp)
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Flooring for $roomName",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Choose indoor tiles, wood, stone, or outdoor Qatar terrain",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close floor picker")
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FloorStyle.entries.forEach { style ->
                        FloorStyleSwatchCard(
                            style = style,
                            selected = style == currentStyle,
                            onClick = { onSelectStyle(style) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloorPlanSwitcherBar(
    state: FloorPlanUiState,
    onSelectPlan: (String) -> Unit,
    onOpenManager: () -> Unit
) {
    val potCountsByPlan = remember(state.allPots) {
        state.allPots.groupingBy { it.floorPlanId }.eachCount()
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("floor_plan_switcher")
    ) {
        state.floorPlans.forEach { plan ->
            val selected = plan.id == state.activeFloorPlanId
            val count = potCountsByPlan[plan.id] ?: 0
            Surface(
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    width = if (selected) 1.2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 34.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectPlan(plan.id) }
                    .testTag("floor_plan_tab_${plan.id}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = if (plan.isOutdoorDefault) Icons.Default.Park else Icons.Default.Home,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = plan.name,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    if (count > 0) {
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .defaultMinSize(minHeight = 34.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenManager)
                .testTag("manage_floor_plans_btn")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add or manage floor plans",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Layouts",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FloorPlanManagerDialog(
    state: FloorPlanUiState,
    onSelectPlan: (String) -> Unit,
    onCreatePlan: (String, Boolean) -> Unit,
    onRenamePlan: (String, String) -> Unit,
    onDeletePlan: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var isOutdoor by remember { mutableStateOf(true) }
    var renamingPlanId by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }

    val potCounts = remember(state.allPots) {
        state.allPots.groupingBy { it.floorPlanId }.eachCount()
    }
    val quickNames = remember {
        listOf("Rooftop", "Outdoor Yard", "Balcony", "Backyard", "Upstairs")
    }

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
                .widthIn(max = 520.dp)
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Layers, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Floor Plans & Spaces",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close layouts dialog")
                    }
                }

                // Existing layouts list
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.floorPlans.forEach { plan ->
                        val isActive = plan.id == state.activeFloorPlanId
                        val count = potCounts[plan.id] ?: 0
                        Surface(
                            color = if (isActive) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (renamingPlanId == plan.id) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    OutlinedTextField(
                                        value = renameText,
                                        onValueChange = { renameText = it },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            onRenamePlan(plan.id, renameText)
                                            renamingPlanId = null
                                        }
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = "Save name", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { renamingPlanId = null }) {
                                        Icon(Icons.Default.Close, contentDescription = "Cancel rename")
                                    }
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectPlan(plan.id) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (plan.isOutdoorDefault) Icons.Default.Park else Icons.Default.Home,
                                        contentDescription = null,
                                        tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = plan.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${if (plan.isOutdoorDefault) "Outdoor Space" else "House Floor"} • $count pot(s)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            renamingPlanId = plan.id
                                            renameText = plan.name
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Rename ${plan.name}", modifier = Modifier.size(17.dp))
                                    }
                                    if (state.floorPlans.size > 1) {
                                        IconButton(
                                            onClick = { onDeletePlan(plan.id) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "Delete ${plan.name}",
                                                tint = StatusDueRed,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Create new floor plan
                Text(
                    text = "Add New Layout",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickNames.forEach { suggestion ->
                        FilterChip(
                            selected = newName == suggestion,
                            onClick = {
                                newName = suggestion
                                isOutdoor = suggestion != "Upstairs"
                            },
                            label = { Text(suggestion, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Layout Name (e.g. Top Roof, Front Garden)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("new_floor_plan_name_input")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Outdoor / Rooftop Zone", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                        Text(
                            text = "Adds an open terrace surface with full Qatar sun",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = isOutdoor, onCheckedChange = { isOutdoor = it })
                }

                Button(
                    onClick = { onCreatePlan(newName, isOutdoor) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("create_floor_plan_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Create & Open Layout")
                }
            }
        }
    }
}

