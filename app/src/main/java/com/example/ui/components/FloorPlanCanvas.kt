package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.FloorStyle
import com.example.data.model.PlantCatalog
import com.example.data.model.PotAssetProvider
import com.example.data.model.PotEntity
import com.example.data.model.PotLifecycleStage
import com.example.data.model.PotVisualState
import com.example.data.model.RoomZoneEntity
import com.example.data.model.WallSegmentEntity
import com.example.domain.PotWaterStatus
import com.example.domain.SolarPosition
import com.example.ui.theme.BlueprintGridLine
import com.example.ui.theme.ForestPrimary
import com.example.ui.theme.ShadowSlate
import com.example.ui.theme.StatusDueRed
import com.example.ui.theme.StatusHealthyGreen
import com.example.ui.theme.StatusLockedSlate
import com.example.ui.theme.StatusWarningYellow
import com.example.ui.theme.SunBeamGold
import com.example.viewmodel.FloorPlanMode
import com.example.viewmodel.FloorPlanUiState
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private const val WORLD_WIDTH = 1000f
private const val WORLD_HEIGHT = 1100f

private enum class ActiveHandleKind {
    ROOM_NW, ROOM_NE, ROOM_SW, ROOM_SE,
    ROOM_N, ROOM_S, ROOM_W, ROOM_E,
    ROOM_MOVE,
    WALL_START, WALL_END, WALL_MOVE
}

@Composable
fun FloorPlanCanvas(
    state: FloorPlanUiState,
    layoutZoom: Float,
    layoutPan: Offset,
    layoutRotationDeg: Float,
    onViewportTransform: (zoomFactor: Float, rotationDeltaDeg: Float, panDelta: Offset, centroid: Offset, viewCenter: Offset) -> Unit,
    onSelectPot: (String?) -> Unit,
    onSelectWall: (String?) -> Unit,
    onSelectRoom: (String?) -> Unit,
    onMoveAndTransformPot: (potId: String, posX: Float, posY: Float, scale: Float, rotationDeg: Float) -> Unit,
    onAddWall: (startX: Float, startY: Float, endX: Float, endY: Float, isWindow: Boolean) -> Unit,
    onDraftRoomReady: (x: Float, y: Float, width: Float, height: Float) -> Unit,
    onSetMeterSpot: (x: Float, y: Float) -> Unit,
    onUpdateRoomBounds: (roomId: String, x: Float, y: Float, width: Float, height: Float) -> Unit = { _, _, _, _, _ -> },
    onUpdateWallEndpoints: (wallId: String, startX: Float, startY: Float, endX: Float, endY: Float) -> Unit = { _, _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    // Drafting preview state in world coordinates
    var wallDragStart by remember { mutableStateOf<Offset?>(null) }
    var wallDragEnd by remember { mutableStateOf<Offset?>(null) }
    var roomDragStart by remember { mutableStateOf<Offset?>(null) }
    var roomDragEnd by remember { mutableStateOf<Offset?>(null) }
    var liveRoomEdit by remember { mutableStateOf<RoomZoneEntity?>(null) }
    var liveWallEdit by remember { mutableStateOf<WallSegmentEntity?>(null) }

    val bgColor = MaterialTheme.colorScheme.background
    val inkColor = MaterialTheme.colorScheme.onBackground
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(bgColor)
            .testTag("floor_plan_canvas")
    ) {
        val pxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val pxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val baseScale = min(pxW / WORLD_WIDTH, pxH / WORLD_HEIGHT)
        val effectiveScale = baseScale * layoutZoom
        val viewCenter = Offset(pxW / 2f, pxH / 2f)
        val pivotCenter = Offset(pxW / 2f + layoutPan.x, pxH / 2f + layoutPan.y)
        val baseOffsetX = pivotCenter.x - (WORLD_WIDTH / 2f) * effectiveScale
        val baseOffsetY = pivotCenter.y - (WORLD_HEIGHT / 2f) * effectiveScale

        val rotRad = Math.toRadians(layoutRotationDeg.toDouble())
        val cosA = cos(rotRad).toFloat()
        val sinA = sin(rotRad).toFloat()

        fun toScreen(world: Offset): Offset {
            val wx = (world.x - WORLD_WIDTH / 2f) * effectiveScale
            val wy = (world.y - WORLD_HEIGHT / 2f) * effectiveScale
            return Offset(
                pivotCenter.x + wx * cosA - wy * sinA,
                pivotCenter.y + wx * sinA + wy * cosA
            )
        }

        fun toWorld(screen: Offset): Offset {
            val sx = screen.x - pivotCenter.x
            val sy = screen.y - pivotCenter.y
            val wx = sx * cosA + sy * sinA
            val wy = -sx * sinA + sy * cosA
            return Offset(
                (WORLD_WIDTH / 2f + wx / effectiveScale).coerceIn(0f, WORLD_WIDTH),
                (WORLD_HEIGHT / 2f + wy / effectiveScale).coerceIn(0f, WORLD_HEIGHT)
            )
        }

        val currentMode by rememberUpdatedState(state.mode)
        val isMeterOpen by rememberUpdatedState(state.isLightMeterOpen)
        val currentWalls by rememberUpdatedState(state.walls)
        val currentRooms by rememberUpdatedState(state.rooms)
        val currentSelectedPotId by rememberUpdatedState(state.selectedPotId)
        val currentLeftHistoryOpen by rememberUpdatedState(state.isLeftHistoryOpen)
        val currentSelectedRoomId by rememberUpdatedState(state.selectedRoomId)
        val currentSelectedWallId by rememberUpdatedState(state.selectedWallId)
        val currentSnapToGrid by rememberUpdatedState(state.preferences.snapToGrid)
        val currentEffectiveScale by rememberUpdatedState(effectiveScale)
        val currentToWorld by rememberUpdatedState(::toWorld)
        val currentViewportTransform by rememberUpdatedState(onViewportTransform)
        val currentOnUpdateRoomBounds by rememberUpdatedState(onUpdateRoomBounds)
        val currentOnUpdateWallEndpoints by rememberUpdatedState(onUpdateWallEndpoints)

        LaunchedEffect(state.mode, state.selectedRoomId, state.selectedWallId) {
            wallDragStart = null
            wallDragEnd = null
            roomDragStart = null
            roomDragEnd = null
            liveRoomEdit = null
            liveWallEdit = null
        }

        // Optional translucent user-uploaded floor plan reference underlay (follows layout zoom, pan & rotation)
        if (!state.activeTraceImageUri.isNullOrBlank()) {
            AsyncImage(
                model = state.activeTraceImageUri,
                contentDescription = "Imported floor plan reference",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = layoutPan.x
                        translationY = layoutPan.y
                        scaleX = layoutZoom
                        scaleY = layoutZoom
                        rotationZ = layoutRotationDeg
                    }
                    .alpha(0.32f)
            )
        }

        // Main architectural blueprint, dynamic shadows, rooms, walls, sun rays, and meter target
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(currentMode, isMeterOpen) {
                    val touchSlop = viewConfiguration.touchSlop
                    fun snap(v: Float): Float = if (currentSnapToGrid) (kotlin.math.round(v / 20f) * 20f) else v

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var totalPan = Offset.Zero
                        var pastSlop = false
                        var multiTouchActive = false
                        var drawingWall = false
                        var drawingRoom = false
                        var activeHandle: ActiveHandleKind? = null
                        var initialRoom: RoomZoneEntity? = null
                        var initialWall: WallSegmentEntity? = null
                        val downWorld = currentToWorld(down.position)

                        if (!isMeterOpen &&
                            currentMode != FloorPlanMode.DELETE_ELEMENT &&
                            currentMode != FloorPlanMode.BATCH_SELECT
                        ) {
                            val hitR = (28f * density.density / currentEffectiveScale).coerceAtLeast(30f)
                            val selWall = currentSelectedWallId?.let { wid ->
                                currentWalls.firstOrNull { it.id == wid }
                            }
                            if (selWall != null) {
                                val dStart = hypot(downWorld.x - selWall.startX, downWorld.y - selWall.startY)
                                val dEnd = hypot(downWorld.x - selWall.endX, downWorld.y - selWall.endY)
                                val dSeg = distancePointToSegment(
                                    downWorld.x, downWorld.y,
                                    selWall.startX, selWall.startY,
                                    selWall.endX, selWall.endY
                                )
                                when {
                                    dStart <= hitR -> {
                                        activeHandle = ActiveHandleKind.WALL_START
                                        initialWall = selWall
                                    }
                                    dEnd <= hitR -> {
                                        activeHandle = ActiveHandleKind.WALL_END
                                        initialWall = selWall
                                    }
                                    dSeg <= hitR * 0.72f -> {
                                        activeHandle = ActiveHandleKind.WALL_MOVE
                                        initialWall = selWall
                                    }
                                }
                            }

                            if (activeHandle == null) {
                                val selRoom = currentSelectedRoomId?.let { rid ->
                                    currentRooms.firstOrNull { it.id == rid }
                                }
                                if (selRoom != null) {
                                    val rLeft = selRoom.x
                                    val rTop = selRoom.y
                                    val rRight = selRoom.x + selRoom.width
                                    val rBottom = selRoom.y + selRoom.height
                                    val rMidX = (rLeft + rRight) * 0.5f
                                    val rMidY = (rTop + rBottom) * 0.5f
                                    val candidates = listOf(
                                        ActiveHandleKind.ROOM_NW to Offset(rLeft, rTop),
                                        ActiveHandleKind.ROOM_NE to Offset(rRight, rTop),
                                        ActiveHandleKind.ROOM_SW to Offset(rLeft, rBottom),
                                        ActiveHandleKind.ROOM_SE to Offset(rRight, rBottom),
                                        ActiveHandleKind.ROOM_N to Offset(rMidX, rTop),
                                        ActiveHandleKind.ROOM_S to Offset(rMidX, rBottom),
                                        ActiveHandleKind.ROOM_W to Offset(rLeft, rMidY),
                                        ActiveHandleKind.ROOM_E to Offset(rRight, rMidY),
                                        ActiveHandleKind.ROOM_MOVE to Offset(rMidX, rMidY)
                                    )
                                    val hit = candidates
                                        .map { (k, pt) -> k to hypot(downWorld.x - pt.x, downWorld.y - pt.y) }
                                        .filter { (_, d) -> d <= hitR }
                                        .minByOrNull { (_, d) -> d }
                                    if (hit != null) {
                                        activeHandle = hit.first
                                        initialRoom = selRoom
                                    }
                                }
                            }
                        }

                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) {
                                if (!pastSlop && !multiTouchActive) {
                                    val worldTap = downWorld
                                    if (isMeterOpen) {
                                        onSetMeterSpot(worldTap.x, worldTap.y)
                                    } else if (currentMode == FloorPlanMode.FLOORING) {
                                        val hitRoom = currentRooms.lastOrNull { r ->
                                            worldTap.x in r.x..(r.x + r.width) && worldTap.y in r.y..(r.y + r.height)
                                        }
                                        onSelectRoom(hitRoom?.id)
                                    } else {
                                        val hitWall = currentWalls.minByOrNull { w ->
                                            distancePointToSegment(
                                                px = worldTap.x,
                                                py = worldTap.y,
                                                ax = w.startX,
                                                ay = w.startY,
                                                bx = w.endX,
                                                by = w.endY
                                            )
                                        }?.takeIf { w ->
                                            distancePointToSegment(
                                                px = worldTap.x,
                                                py = worldTap.y,
                                                ax = w.startX,
                                                ay = w.startY,
                                                bx = w.endX,
                                                by = w.endY
                                            ) <= 28f
                                        }

                                        if (hitWall != null) {
                                            onSelectWall(hitWall.id)
                                        } else if (currentMode == FloorPlanMode.SELECT_POTS &&
                                            (currentSelectedPotId != null || currentLeftHistoryOpen)
                                        ) {
                                            onSelectPot(null)
                                        } else {
                                            val hitRoom = currentRooms.lastOrNull { r ->
                                                worldTap.x in r.x..(r.x + r.width) && worldTap.y in r.y..(r.y + r.height)
                                            }
                                            if (hitRoom != null) {
                                                if (currentMode != FloorPlanMode.DELETE_ELEMENT && currentSelectedRoomId == hitRoom.id) {
                                                    onSelectRoom(null)
                                                } else {
                                                    onSelectRoom(hitRoom.id)
                                                }
                                            } else {
                                                onSelectPot(null)
                                            }
                                        }
                                    }
                                } else if (activeHandle != null) {
                                    liveRoomEdit?.let { r ->
                                        currentOnUpdateRoomBounds(r.id, r.x, r.y, r.width, r.height)
                                    }
                                    liveWallEdit?.let { w ->
                                        currentOnUpdateWallEndpoints(w.id, w.startX, w.startY, w.endX, w.endY)
                                    }
                                } else if (drawingWall) {
                                    val s = wallDragStart
                                    val e = wallDragEnd
                                    if (s != null && e != null) {
                                        onAddWall(
                                            s.x, s.y, e.x, e.y,
                                            currentMode == FloorPlanMode.DRAW_WINDOWS
                                        )
                                    }
                                } else if (drawingRoom) {
                                    val s = roomDragStart
                                    val e = roomDragEnd
                                    if (s != null && e != null &&
                                        kotlin.math.abs(e.x - s.x) > 40f &&
                                        kotlin.math.abs(e.y - s.y) > 40f
                                    ) {
                                        onDraftRoomReady(s.x, s.y, e.x - s.x, e.y - s.y)
                                    }
                                }
                                wallDragStart = null
                                wallDragEnd = null
                                roomDragStart = null
                                roomDragEnd = null
                                liveRoomEdit = null
                                liveWallEdit = null
                                break
                            }

                            if (pressed.size >= 2) {
                                if (!multiTouchActive) {
                                    multiTouchActive = true
                                    pastSlop = true
                                    drawingWall = false
                                    drawingRoom = false
                                    activeHandle = null
                                    wallDragStart = null
                                    wallDragEnd = null
                                    roomDragStart = null
                                    roomDragEnd = null
                                    liveRoomEdit = null
                                    liveWallEdit = null
                                }
                                val zoomChange = event.calculateZoom()
                                val rotChange = event.calculateRotation()
                                val panChange = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = true)
                                if (zoomChange != 1f || rotChange != 0f || panChange != Offset.Zero) {
                                    currentViewportTransform(zoomChange, rotChange, panChange, centroid, viewCenter)
                                }
                                event.changes.forEach { it.consume() }
                            } else if (!multiTouchActive) {
                                val change = pressed.first()
                                val delta = change.positionChange()
                                totalPan += delta
                                if (!pastSlop && totalPan.getDistance() > touchSlop) {
                                    pastSlop = true
                                    if (activeHandle == null) {
                                        when (currentMode) {
                                            FloorPlanMode.DRAW_WALLS, FloorPlanMode.DRAW_WINDOWS -> {
                                                drawingWall = true
                                                wallDragStart = downWorld
                                                wallDragEnd = currentToWorld(change.position)
                                            }
                                            FloorPlanMode.ADD_ROOM, FloorPlanMode.FLOORING -> {
                                                drawingRoom = true
                                                roomDragStart = downWorld
                                                roomDragEnd = currentToWorld(change.position)
                                            }
                                            else -> Unit
                                        }
                                    }
                                }
                                if (pastSlop) {
                                    when {
                                        activeHandle != null -> {
                                            val curWorld = currentToWorld(change.position)
                                            val wdx = curWorld.x - downWorld.x
                                            val wdy = curWorld.y - downWorld.y
                                            val hKind = activeHandle!!
                                            val origW = initialWall
                                            val origR = initialRoom
                                            if (origW != null) {
                                                when (hKind) {
                                                    ActiveHandleKind.WALL_START -> {
                                                        val nx = snap(curWorld.x).coerceIn(20f, 980f)
                                                        val ny = snap(curWorld.y).coerceIn(20f, 1080f)
                                                        if (hypot(origW.endX - nx, origW.endY - ny) >= 25f) {
                                                            liveWallEdit = origW.copy(startX = nx, startY = ny)
                                                        }
                                                    }
                                                    ActiveHandleKind.WALL_END -> {
                                                        val nx = snap(curWorld.x).coerceIn(20f, 980f)
                                                        val ny = snap(curWorld.y).coerceIn(20f, 1080f)
                                                        if (hypot(nx - origW.startX, ny - origW.startY) >= 25f) {
                                                            liveWallEdit = origW.copy(endX = nx, endY = ny)
                                                        }
                                                    }
                                                    ActiveHandleKind.WALL_MOVE -> {
                                                        val sx = snap(origW.startX + wdx)
                                                        val sy = snap(origW.startY + wdy)
                                                        val shiftX = sx - origW.startX
                                                        val shiftY = sy - origW.startY
                                                        liveWallEdit = origW.copy(
                                                            startX = (origW.startX + shiftX).coerceIn(20f, 980f),
                                                            startY = (origW.startY + shiftY).coerceIn(20f, 1080f),
                                                            endX = (origW.endX + shiftX).coerceIn(20f, 980f),
                                                            endY = (origW.endY + shiftY).coerceIn(20f, 1080f)
                                                        )
                                                    }
                                                    else -> Unit
                                                }
                                            } else if (origR != null) {
                                                val oLeft = origR.x
                                                val oTop = origR.y
                                                val oRight = origR.x + origR.width
                                                val oBottom = origR.y + origR.height
                                                var nl = oLeft
                                                var nt = oTop
                                                var nr = oRight
                                                var nb = oBottom
                                                val minDim = 60f
                                                when (hKind) {
                                                    ActiveHandleKind.ROOM_NW -> {
                                                        nl = snap(curWorld.x).coerceIn(20f, oRight - minDim)
                                                        nt = snap(curWorld.y).coerceIn(20f, oBottom - minDim)
                                                    }
                                                    ActiveHandleKind.ROOM_NE -> {
                                                        nr = snap(curWorld.x).coerceIn(oLeft + minDim, 980f)
                                                        nt = snap(curWorld.y).coerceIn(20f, oBottom - minDim)
                                                    }
                                                    ActiveHandleKind.ROOM_SW -> {
                                                        nl = snap(curWorld.x).coerceIn(20f, oRight - minDim)
                                                        nb = snap(curWorld.y).coerceIn(oTop + minDim, 1080f)
                                                    }
                                                    ActiveHandleKind.ROOM_SE -> {
                                                        nr = snap(curWorld.x).coerceIn(oLeft + minDim, 980f)
                                                        nb = snap(curWorld.y).coerceIn(oTop + minDim, 1080f)
                                                    }
                                                    ActiveHandleKind.ROOM_N -> {
                                                        nt = snap(curWorld.y).coerceIn(20f, oBottom - minDim)
                                                    }
                                                    ActiveHandleKind.ROOM_S -> {
                                                        nb = snap(curWorld.y).coerceIn(oTop + minDim, 1080f)
                                                    }
                                                    ActiveHandleKind.ROOM_W -> {
                                                        nl = snap(curWorld.x).coerceIn(20f, oRight - minDim)
                                                    }
                                                    ActiveHandleKind.ROOM_E -> {
                                                        nr = snap(curWorld.x).coerceIn(oLeft + minDim, 980f)
                                                    }
                                                    ActiveHandleKind.ROOM_MOVE -> {
                                                        val newLeft = snap(oLeft + wdx).coerceIn(20f, 980f - origR.width)
                                                        val newTop = snap(oTop + wdy).coerceIn(20f, 1080f - origR.height)
                                                        nl = newLeft
                                                        nt = newTop
                                                        nr = newLeft + origR.width
                                                        nb = newTop + origR.height
                                                    }
                                                    else -> Unit
                                                }
                                                liveRoomEdit = origR.copy(
                                                    x = nl,
                                                    y = nt,
                                                    width = (nr - nl).coerceAtLeast(minDim),
                                                    height = (nb - nt).coerceAtLeast(minDim)
                                                )
                                            }
                                            change.consume()
                                        }
                                        drawingWall -> {
                                            wallDragEnd = currentToWorld(change.position)
                                            change.consume()
                                        }
                                        drawingRoom -> {
                                            roomDragEnd = currentToWorld(change.position)
                                            change.consume()
                                        }
                                        else -> {
                                            if (delta != Offset.Zero) {
                                                currentViewportTransform(1f, 0f, delta, change.position, viewCenter)
                                                change.consume()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
        ) {
            val effectiveRooms = state.rooms.map { r ->
                if (liveRoomEdit?.id == r.id) liveRoomEdit!! else r
            }
            val effectiveWalls = state.walls.map { w ->
                if (liveWallEdit?.id == w.id) liveWallEdit!! else w
            }

            withTransform({
                rotate(degrees = layoutRotationDeg, pivot = pivotCenter)
            }) {
                // 1. Clean architectural drafting grid
                drawBlueprintGrid(effectiveScale, baseOffsetX, baseOffsetY)

                // 2a. Subtle realistic architectural footprint drop shadow
                if (effectiveRooms.isNotEmpty()) {
                    drawBuildingGroundShadow(
                        rooms = effectiveRooms,
                        worldScale = effectiveScale,
                        offsetX = baseOffsetX,
                        offsetY = baseOffsetY
                    )
                }

                // 2b. Realistic architectural room & floor finishes
                effectiveRooms.forEach { room ->
                    drawRoomZone(
                        room = room,
                        isSelected = state.selectedRoomId == room.id,
                        worldScale = effectiveScale,
                        offsetX = baseOffsetX,
                        offsetY = baseOffsetY,
                        textMeasurer = textMeasurer,
                        inkColor = inkColor,
                        mutedColor = mutedColor
                    )
                }

                // 3 & 4. Dynamic Sun-Based Wall Shadows, Natural Sunlight Beams & Pot Shadows (daylight only)
                if (state.solarPosition.isDaylight) {
                    val solidWalls = effectiveWalls.filter { !it.isWindow }
                    val roomsClipPath = if (effectiveRooms.isNotEmpty()) {
                        Path().apply {
                            effectiveRooms.forEach { room ->
                                val l = baseOffsetX + room.x * effectiveScale
                                val t = baseOffsetY + room.y * effectiveScale
                                addRect(
                                    Rect(
                                        left = l,
                                        top = t,
                                        right = l + room.width * effectiveScale,
                                        bottom = t + room.height * effectiveScale
                                    )
                                )
                            }
                        }
                    } else null

                    val drawShadowsBlock: DrawScope.() -> Unit = {
                        drawSolarShadowsAndBeams(
                            walls = effectiveWalls,
                            solidWalls = solidWalls,
                            solar = state.solarPosition,
                            worldScale = effectiveScale,
                            offsetX = baseOffsetX,
                            offsetY = baseOffsetY
                        )

                        state.pots.forEach { pot ->
                            drawPotShadow(
                                pot = pot,
                                solidWalls = solidWalls,
                                solar = state.solarPosition,
                                worldScale = effectiveScale,
                                offsetX = baseOffsetX,
                                offsetY = baseOffsetY
                            )
                        }
                    }

                    if (roomsClipPath != null) {
                        clipPath(roomsClipPath) {
                            drawShadowsBlock()
                        }
                        val outsidePots = state.pots.filter { pot ->
                            effectiveRooms.none { r ->
                                pot.posX in r.x..(r.x + r.width) && pot.posY in r.y..(r.y + r.height)
                            }
                        }
                        outsidePots.forEach { pot ->
                            drawPotShadow(
                                pot = pot,
                                solidWalls = solidWalls,
                                solar = state.solarPosition,
                                worldScale = effectiveScale,
                                offsetX = baseOffsetX,
                                offsetY = baseOffsetY
                            )
                        }
                    } else {
                        drawShadowsBlock()
                    }
                }

                // 5. Crisp Realistic Architectural Cut-Walls & Double-Glazed Windows
                drawArchitecturalWallsRealistic(
                    walls = effectiveWalls,
                    selectedWallId = state.selectedWallId,
                    worldScale = effectiveScale,
                    offsetX = baseOffsetX,
                    offsetY = baseOffsetY,
                    textMeasurer = textMeasurer
                )

                // 6. Active Drafting Previews (Walls / Rooms)
                val ws = wallDragStart
                val we = wallDragEnd
                if (ws != null && we != null) {
                    val p1 = Offset(baseOffsetX + ws.x * effectiveScale, baseOffsetY + ws.y * effectiveScale)
                    val p2 = Offset(baseOffsetX + we.x * effectiveScale, baseOffsetY + we.y * effectiveScale)
                    drawLine(
                        color = if (currentMode == FloorPlanMode.DRAW_WINDOWS) Color(0xFF2B7A8C) else ForestPrimary,
                        start = p1,
                        end = p2,
                        strokeWidth = 14f * effectiveScale,
                        cap = StrokeCap.Square,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                    )
                }

                val rs = roomDragStart
                val re = roomDragEnd
                if (rs != null && re != null) {
                    val p1 = Offset(baseOffsetX + rs.x * effectiveScale, baseOffsetY + rs.y * effectiveScale)
                    val p2 = Offset(baseOffsetX + re.x * effectiveScale, baseOffsetY + re.y * effectiveScale)
                    val topLeft = Offset(min(p1.x, p2.x), min(p1.y, p2.y))
                    val sz = Size(kotlin.math.abs(p2.x - p1.x), kotlin.math.abs(p2.y - p1.y))
                    val previewFill = if (currentMode == FloorPlanMode.FLOORING) {
                        Color(state.activeFloorStyle.swatchArgb).copy(alpha = 0.55f)
                    } else {
                        ForestPrimary.copy(alpha = 0.14f)
                    }
                    drawRect(
                        color = previewFill,
                        topLeft = topLeft,
                        size = sz
                    )
                    drawRect(
                        color = ForestPrimary,
                        topLeft = topLeft,
                        size = sz,
                        style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
                    )
                }

                // 8. Live Sunlight Meter Crosshair if active
                if (state.isLightMeterOpen) {
                    val target = Offset(
                        baseOffsetX + state.meterSpotX * effectiveScale,
                        baseOffsetY + state.meterSpotY * effectiveScale
                    )
                    drawCircle(
                        color = SunBeamGold.copy(alpha = 0.28f),
                        radius = 34.dp.toPx(),
                        center = target
                    )
                    drawCircle(
                        color = Color(0xFFD6931B),
                        radius = 22.dp.toPx(),
                        center = target,
                        style = Stroke(width = 2.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
                    )
                    drawLine(
                        color = Color(0xFFD6931B),
                        start = Offset(target.x - 14.dp.toPx(), target.y),
                        end = Offset(target.x + 14.dp.toPx(), target.y),
                        strokeWidth = 2.dp.toPx()
                    )
                    drawLine(
                        color = Color(0xFFD6931B),
                        start = Offset(target.x, target.y - 14.dp.toPx()),
                        end = Offset(target.x, target.y + 14.dp.toPx()),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }

            // 7. Compass Rose & Sun Vector Indicator (screen-fixed top-right, clear of right-side toolbar)
            drawSunCompassOverlay(
                solar = state.solarPosition,
                northScreenDeg = state.preferences.houseNorthOffsetDeg + layoutRotationDeg,
                sunAzimuthScreenDeg = state.solarPosition.blueprintAzimuthDeg.toFloat() + layoutRotationDeg,
                center = Offset(size.width - 116.dp.toPx(), 48.dp.toPx()),
                radius = 25.dp.toPx(),
                textMeasurer = textMeasurer,
                inkColor = inkColor
            )
        }

        // 9. Interactive Top-Down Pot Sprites (track layout zoom, pan, rotation + individual spatial transform)
        state.pots.forEach { pot ->
            val statusSummary = state.potStatuses[pot.id]
            val waterStatus = state.potWaterStatuses[pot.id]
            val visualState = statusSummary?.visualState ?: PotVisualState.EMPTY
            val isSelected = state.selectedPotId == pot.id
            val isBatchSelected = pot.id in state.selectedBatchPotIds

            InteractiveTopDownPot(
                pot = pot,
                visualState = visualState,
                waterStatus = waterStatus,
                isSelected = isSelected,
                isBatchMode = state.mode == FloorPlanMode.BATCH_SELECT,
                isBatchSelected = isBatchSelected,
                effectiveScale = effectiveScale,
                layoutRotationDeg = layoutRotationDeg,
                toScreenCenter = ::toScreen,
                density = density.density,
                enabledForInteraction = state.mode == FloorPlanMode.SELECT_POTS || state.mode == FloorPlanMode.BATCH_SELECT,
                onTap = { onSelectPot(pot.id) },
                onTransformCommit = { newX, newY, newScale, newRot ->
                    onMoveAndTransformPot(pot.id, newX, newY, newScale, newRot)
                }
            )
        }
    }
}

@Composable
private fun InteractiveTopDownPot(
    pot: PotEntity,
    visualState: PotVisualState,
    waterStatus: PotWaterStatus?,
    isSelected: Boolean,
    isBatchMode: Boolean,
    isBatchSelected: Boolean,
    effectiveScale: Float,
    layoutRotationDeg: Float,
    toScreenCenter: (Offset) -> Offset,
    density: Float,
    enabledForInteraction: Boolean,
    onTap: () -> Unit,
    onTransformCommit: (Float, Float, Float, Float) -> Unit
) {
    // Base pot diameter = 78 world units (~0.78m visual scale on plan)
    val baseWorldSize = 78f
    var liveX by remember(pot.id, pot.posX) { mutableFloatStateOf(pot.posX) }
    var liveY by remember(pot.id, pot.posY) { mutableFloatStateOf(pot.posY) }
    var liveScale by remember(pot.id, pot.scale) { mutableFloatStateOf(pot.scale) }
    var liveRot by remember(pot.id, pot.rotationDeg) { mutableFloatStateOf(pot.rotationDeg) }

    val potDiameterPx = baseWorldSize * liveScale * effectiveScale
    val potDiameterDp = (potDiameterPx / density).dp
    val screenCenter = toScreenCenter(Offset(liveX, liveY))

    val currentEffectiveScale by rememberUpdatedState(effectiveScale)
    val currentLayoutRotDeg by rememberUpdatedState(layoutRotationDeg)

    fun screenDeltaToWorld(delta: Offset): Offset {
        val rad = Math.toRadians(currentLayoutRotDeg.toDouble())
        val cosR = cos(rad).toFloat()
        val sinR = sin(rad).toFloat()
        val wx = (delta.x * cosR + delta.y * sinR) / currentEffectiveScale
        val wy = (-delta.x * sinR + delta.y * cosR) / currentEffectiveScale
        return Offset(wx, wy)
    }

    val drawableRes = PotAssetProvider.drawableFor(pot.shape, visualState)
    val ringColor = when {
        isBatchSelected -> ForestPrimary
        isSelected -> ForestPrimary
        visualState == PotVisualState.PLANTED_RED_DUE -> StatusDueRed
        visualState == PotVisualState.PLANTED_YELLOW_WARNING -> StatusWarningYellow
        else -> Color.Transparent
    }

    val speciesShort = remember(pot.speciesId, pot.lifecycleStage) {
        when (pot.stage) {
            PotLifecycleStage.EMPTY -> "Empty"
            PotLifecycleStage.SOIL_ONLY -> "Soil"
            PotLifecycleStage.PLANTED -> PlantCatalog.byId(pot.speciesId).commonName.split(" ").firstOrNull() ?: "Planted"
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset {
                IntOffset(
                    (screenCenter.x - potDiameterPx / 2f).roundToInt(),
                    (screenCenter.y - potDiameterPx / 2f).roundToInt()
                )
            }
            .size(potDiameterDp.coerceAtLeast(48.dp))
            .testTag("pot_node_${pot.id}")
            .then(
                if (enabledForInteraction) {
                    Modifier
                        .pointerInput(pot.id) {
                            detectTapGestures(onTap = { onTap() })
                        }
                        .pointerInput(pot.id, isSelected) {
                            if (isSelected && !isBatchMode) {
                                detectTransformGestures { _, pan, zoom, rotation ->
                                    val wDelta = screenDeltaToWorld(pan)
                                    liveX = (liveX + wDelta.x).coerceIn(24f, WORLD_WIDTH - 24f)
                                    liveY = (liveY + wDelta.y).coerceIn(24f, WORLD_HEIGHT - 24f)
                                    liveScale = (liveScale * zoom).coerceIn(0.55f, 2.4f)
                                    liveRot = (liveRot + rotation) % 360f
                                    onTransformCommit(liveX, liveY, liveScale, liveRot)
                                }
                            } else if (!isBatchMode) {
                                detectDragGestures(
                                    onDragEnd = {
                                        onTransformCommit(liveX, liveY, liveScale, liveRot)
                                    }
                                ) { change, dragAmount ->
                                    change.consume()
                                    val wDelta = screenDeltaToWorld(dragAmount)
                                    liveX = (liveX + wDelta.x).coerceIn(24f, WORLD_WIDTH - 24f)
                                    liveY = (liveY + wDelta.y).coerceIn(24f, WORLD_HEIGHT - 24f)
                                }
                            }
                        }
                } else Modifier
            )
    ) {
        // Pot visual sprite (circular terracotta top-down asset)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
                .clip(CircleShape)
                .then(
                    if (ringColor != Color.Transparent) {
                        Modifier.border(
                            width = if (isSelected || isBatchSelected) 3.dp else 2.dp,
                            color = ringColor,
                            shape = CircleShape
                        )
                    } else Modifier
                )
        ) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = "${pot.label} (${visualState.label})",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = liveRot + layoutRotationDeg }
            )
        }

        // Batch check or lock/status badge at top-right corner
        if (isBatchSelected) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(ForestPrimary)
                    .border(1.5.dp, Color.White, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected in batch",
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
        } else if (pot.stage != PotLifecycleStage.PLANTED) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(StatusLockedSlate)
                    .border(1.dp, Color.White, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Treatments locked",
                    tint = Color.White,
                    modifier = Modifier.size(10.dp)
                )
            }
        } else if (visualState == PotVisualState.PLANTED_RED_DUE || visualState == PotVisualState.PLANTED_YELLOW_WARNING) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(if (visualState == PotVisualState.PLANTED_RED_DUE) StatusDueRed else StatusWarningYellow)
                    .border(1.5.dp, Color.White, CircleShape)
            )
        }

        // Automatic Qatar-Weather Water Drop indicator on top of pots that need watering
        if (pot.stage == PotLifecycleStage.PLANTED && waterStatus?.needsWater == true) {
            val pulseTransition = rememberInfiniteTransition(label = "water_drop_pulse_${pot.id}")
            val bobOffset by pulseTransition.animateFloat(
                initialValue = -5f,
                targetValue = -9f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 900),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "water_drop_bob_${pot.id}"
            )
            Surface(
                color = Color(0xFF0288D1),
                shape = CircleShape,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = bobOffset.dp)
                    .size(25.dp)
                    .border(2.dp, Color.White, CircleShape)
                    .testTag("water_drop_badge_${pot.id}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.WaterDrop,
                        contentDescription = "Needs watering",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        // Compact floating species/stage micro-tag underneath pot
        Surface(
            color = Color.White.copy(alpha = 0.94f),
            shape = RoundedCornerShape(10.dp),
            tonalElevation = 2.dp,
            shadowElevation = 2.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = 10.dp)
        ) {
            Text(
                text = speciesShort,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                color = when (visualState) {
                    PotVisualState.PLANTED_RED_DUE -> StatusDueRed
                    PotVisualState.PLANTED_YELLOW_WARNING -> StatusWarningYellow
                    PotVisualState.PLANTED_NORMAL -> StatusHealthyGreen
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
    }
}

private fun DrawScope.drawBlueprintGrid(worldScale: Float, offsetX: Float, offsetY: Float) {
    val minorStep = 25f
    val majorStep = 100f
    var x = 0f
    while (x <= WORLD_WIDTH) {
        val sx = offsetX + x * worldScale
        val isMajor = (x % majorStep == 0f)
        drawLine(
            color = BlueprintGridLine.copy(alpha = if (isMajor) 0.55f else 0.22f),
            start = Offset(sx, offsetY),
            end = Offset(sx, offsetY + WORLD_HEIGHT * worldScale),
            strokeWidth = if (isMajor) 1.2f else 0.6f
        )
        x += minorStep
    }
    var y = 0f
    while (y <= WORLD_HEIGHT) {
        val sy = offsetY + y * worldScale
        val isMajor = (y % majorStep == 0f)
        drawLine(
            color = BlueprintGridLine.copy(alpha = if (isMajor) 0.55f else 0.22f),
            start = Offset(offsetX, sy),
            end = Offset(offsetX + WORLD_WIDTH * worldScale, sy),
            strokeWidth = if (isMajor) 1.2f else 0.6f
        )
        y += minorStep
    }
}

private fun DrawScope.drawBuildingGroundShadow(
    rooms: List<RoomZoneEntity>,
    worldScale: Float,
    offsetX: Float,
    offsetY: Float
) {
    rooms.forEach { room ->
        val left = offsetX + room.x * worldScale
        val top = offsetY + room.y * worldScale
        val w = room.width * worldScale
        val h = room.height * worldScale
        // Soft wide ambient building footprint shadow
        drawRect(
            color = Color(0xFF1A241E).copy(alpha = 0.06f),
            topLeft = Offset(left + 7f * worldScale, top + 10f * worldScale),
            size = Size(w + 2f * worldScale, h + 2f * worldScale)
        )
        // Tight grounded architectural slab shadow
        drawRect(
            color = Color(0xFF1A241E).copy(alpha = 0.11f),
            topLeft = Offset(left + 2.5f * worldScale, top + 4f * worldScale),
            size = Size(w, h)
        )
    }
}

private fun DrawScope.drawRoomZone(
    room: RoomZoneEntity,
    isSelected: Boolean,
    worldScale: Float,
    offsetX: Float,
    offsetY: Float,
    textMeasurer: TextMeasurer,
    inkColor: Color,
    mutedColor: Color
) {
    val left = offsetX + room.x * worldScale
    val top = offsetY + room.y * worldScale
    val w = room.width * worldScale
    val h = room.height * worldScale
    val floorStyle = FloorStyle.fromName(room.floorStyle)
    val patternScale = worldScale * room.tileScale.coerceIn(0.45f, 2.4f)

    clipRect(left = left, top = top, right = left + w, bottom = top + h) {
        drawFloorTexture(
            style = floorStyle,
            left = left,
            top = top,
            w = w,
            h = h,
            worldScale = patternScale
        )

        // Subtle HD surface illumination & depth gradient across the room floor
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.06f), Color(0xFF18201B).copy(alpha = 0.05f)),
                center = Offset(left + w * 0.45f, top + h * 0.42f),
                radius = maxOf(w, h) * 0.85f
            ),
            topLeft = Offset(left, top),
            size = Size(w, h)
        )

        // Dual-stage architectural wall-floor ambient occlusion & baseboard crease
        val aoWide = 20f * worldScale
        val aoTight = 5f * worldScale
        val aoColor = Color(0xFF18201B)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(aoColor.copy(alpha = 0.16f), aoColor.copy(alpha = 0.05f), Color.Transparent),
                startY = top,
                endY = top + aoWide
            ),
            topLeft = Offset(left, top),
            size = Size(w, aoWide)
        )
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(aoColor.copy(alpha = 0.15f), aoColor.copy(alpha = 0.04f), Color.Transparent),
                startX = left,
                endX = left + aoWide
            ),
            topLeft = Offset(left, top),
            size = Size(aoWide, h)
        )
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, aoColor.copy(alpha = 0.04f), aoColor.copy(alpha = 0.13f)),
                startY = top + h - aoWide,
                endY = top + h
            ),
            topLeft = Offset(left, top + h - aoWide),
            size = Size(w, aoWide)
        )
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, aoColor.copy(alpha = 0.04f), aoColor.copy(alpha = 0.13f)),
                startX = left + w - aoWide,
                endX = left + w
            ),
            topLeft = Offset(left + w - aoWide, top),
            size = Size(aoWide, h)
        )
        // Crisp perimeter floor-trim bevel inside room edge
        drawRect(
            color = aoColor.copy(alpha = 0.14f),
            topLeft = Offset(left, top),
            size = Size(w, h),
            style = Stroke(width = aoTight.coerceAtLeast(1f))
        )
    }

    if (isSelected) {
        drawRect(
            color = StatusDueRed.copy(alpha = 0.10f),
            topLeft = Offset(left, top),
            size = Size(w, h)
        )
        drawRect(
            color = StatusDueRed,
            topLeft = Offset(left, top),
            size = Size(w, h),
            style = Stroke(
                width = 2.6.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f))
            )
        )

        val midX = left + w * 0.5f
        val midY = top + h * 0.5f
        val cornerR = 6.8.dp.toPx()
        val edgeR = 5.2.dp.toPx()

        // 4 edge midpoint resize handles
        listOf(
            Offset(midX, top),
            Offset(midX, top + h),
            Offset(left, midY),
            Offset(left + w, midY)
        ).forEach { pt ->
            drawCircle(color = StatusDueRed, radius = edgeR, center = pt)
            drawCircle(color = Color.White, radius = edgeR * 0.55f, center = pt)
        }

        // 4 corner resize handles
        listOf(
            Offset(left, top),
            Offset(left + w, top),
            Offset(left, top + h),
            Offset(left + w, top + h)
        ).forEach { pt ->
            drawCircle(color = Color.White, radius = cornerR * 1.18f, center = pt)
            drawCircle(color = StatusDueRed, radius = cornerR, center = pt)
            drawCircle(color = Color.White, radius = cornerR * 0.48f, center = pt)
        }

        // Center move grip handle
        val moveR = 8.5.dp.toPx()
        val centerPt = Offset(midX, midY)
        drawCircle(color = Color.White.copy(alpha = 0.94f), radius = moveR, center = centerPt)
        drawCircle(
            color = StatusDueRed,
            radius = moveR,
            center = centerPt,
            style = Stroke(width = 2.dp.toPx())
        )
        val crossLen = 4.dp.toPx()
        drawLine(
            color = StatusDueRed,
            start = Offset(centerPt.x - crossLen, centerPt.y),
            end = Offset(centerPt.x + crossLen, centerPt.y),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = StatusDueRed,
            start = Offset(centerPt.x, centerPt.y - crossLen),
            end = Offset(centerPt.x, centerPt.y + crossLen),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Live room / floor size pill
        val dimText = String.format(Locale.US, "%.1f × %.1f m", room.width / 100f, room.height / 100f)
        val dimLayout = textMeasurer.measure(
            text = dimText,
            style = TextStyle(
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        )
        val pillW = dimLayout.size.width + 12.dp.toPx()
        val pillH = dimLayout.size.height + 6.dp.toPx()
        val pillX = (midX - pillW * 0.5f).coerceIn(left + 4f, (left + w - pillW - 4f).coerceAtLeast(left + 4f))
        val pillY = (top + h - pillH - 8.dp.toPx()).coerceAtLeast(top + 24.dp.toPx())
        drawRoundRect(
            color = StatusDueRed.copy(alpha = 0.92f),
            topLeft = Offset(pillX, pillY),
            size = Size(pillW, pillH),
            cornerRadius = CornerRadius(pillH * 0.5f, pillH * 0.5f)
        )
        drawText(
            textLayoutResult = dimLayout,
            topLeft = Offset(pillX + 6.dp.toPx(), pillY + 3.dp.toPx())
        )
    }

    val labelText = if (room.isOutdoor) "${room.name.uppercase()} • OUTDOOR" else room.name.uppercase()
    val labelColor = when {
        isSelected -> StatusDueRed
        floorStyle.isDarkSurface -> Color(0xFFF6F5F0).copy(alpha = 0.92f)
        else -> Color(0xFF3E4A43).copy(alpha = 0.84f)
    }
    val measured = textMeasurer.measure(
        text = labelText,
        style = TextStyle(
            color = labelColor,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.9.sp
        )
    )
    if (w > measured.size.width + 20f * worldScale && h > measured.size.height + 20f * worldScale) {
        if (floorStyle.isDarkSurface && !isSelected) {
            drawRoundRect(
                color = Color(0xFF1D2420).copy(alpha = 0.42f),
                topLeft = Offset(left + 8f * worldScale, top + 7f * worldScale),
                size = Size(measured.size.width + 10f * worldScale, measured.size.height + 6f * worldScale),
                cornerRadius = CornerRadius(4f * worldScale, 4f * worldScale)
            )
        }
        drawText(
            textLayoutResult = measured,
            topLeft = Offset(left + 12f * worldScale, top + 10f * worldScale)
        )
    }
}

fun DrawScope.drawFloorTexture(
    style: FloorStyle,
    left: Float,
    top: Float,
    w: Float,
    h: Float,
    worldScale: Float
) {
    when (style) {
        FloorStyle.WOOD -> {
            drawWoodPlanks(
                left = left,
                top = top,
                w = w,
                h = h,
                worldScale = worldScale,
                baseColor = Color(0xFFDDC39F),
                tones = listOf(
                    Color(0xFFE2CAAA),
                    Color(0xFFD9BE99),
                    Color(0xFFE7D2B5),
                    Color(0xFFDEC4A1),
                    Color(0xFFD5B891)
                ),
                grainColor = Color(0xFFB39168),
                seamColor = Color(0xFF9F7E57)
            )
        }

        FloorStyle.DARK_WALNUT -> {
            drawWoodPlanks(
                left = left,
                top = top,
                w = w,
                h = h,
                worldScale = worldScale,
                baseColor = Color(0xFF7D5A3B),
                tones = listOf(
                    Color(0xFF835E3E),
                    Color(0xFF735034),
                    Color(0xFF8C6645),
                    Color(0xFF7A5638),
                    Color(0xFF6B4A2F)
                ),
                grainColor = Color(0xFF4D3420),
                seamColor = Color(0xFF3E2918)
            )
        }

        FloorStyle.WOOD_DECK -> {
            // Exterior slatted teak decking with dark drainage channels & fastener dots
            val slatH = 19f * worldScale
            val gap = (2.4f * worldScale).coerceAtLeast(1.2f)
            val boardLen = 136f * worldScale
            val teakTones = listOf(
                Color(0xFFAE8254),
                Color(0xFFA37649),
                Color(0xFFB68A5B),
                Color(0xFF9D7146)
            )
            drawRect(color = Color(0xFF3E2C1C), topLeft = Offset(left, top), size = Size(w, h))
            var row = 0
            var py = top
            while (py < top + h) {
                val stagger = ((row * 44) % 136).toFloat() * worldScale
                var col = 0
                var px = left - stagger
                while (px < left + w) {
                    val tone = teakTones[(row * 5 + col * 3) % teakTones.size]
                    val slatDrawH = (slatH - gap).coerceAtLeast(2f)
                    drawRect(
                        color = tone,
                        topLeft = Offset(px, py),
                        size = Size((boardLen - gap * 0.7f).coerceAtLeast(2f), slatDrawH)
                    )
                    drawLine(
                        color = Color(0xFFCEAA80).copy(alpha = 0.25f),
                        start = Offset(px + 2f * worldScale, py + slatDrawH * 0.28f),
                        end = Offset(px + boardLen - 4f * worldScale, py + slatDrawH * 0.28f),
                        strokeWidth = (0.8f * worldScale).coerceAtLeast(0.5f)
                    )
                    val screwR = (1.1f * worldScale).coerceAtLeast(0.6f)
                    val screwColor = Color(0xFF4B3725).copy(alpha = 0.55f)
                    drawCircle(screwColor, radius = screwR, center = Offset(px + 8f * worldScale, py + slatDrawH * 0.3f))
                    drawCircle(screwColor, radius = screwR, center = Offset(px + 8f * worldScale, py + slatDrawH * 0.7f))
                    px += boardLen
                    col++
                }
                py += slatH
                row++
            }
        }

        FloorStyle.TILE -> {
            val tileStep = 48f * worldScale
            val tileTones = listOf(Color(0xFFEEEBE3), Color(0xFFE9E5DC), Color(0xFFF2EFE8))
            drawRect(color = Color(0xFFB9B4A7), topLeft = Offset(left, top), size = Size(w, h))
            val grout = (1.6f * worldScale).coerceAtLeast(0.9f)
            val bevelW = (1.0f * worldScale).coerceAtLeast(0.6f)
            var row = 0
            var ty = top
            while (ty < top + h) {
                var col = 0
                var tx = left
                while (tx < left + w) {
                    val tone = tileTones[(row * 5 + col * 2) % tileTones.size]
                    val tlx = tx + grout * 0.5f
                    val tly = ty + grout * 0.5f
                    val tsz = (tileStep - grout).coerceAtLeast(2f)
                    drawRect(
                        color = tone,
                        topLeft = Offset(tlx, tly),
                        size = Size(tsz, tsz)
                    )
                    // HD chamfer highlight (top & left) and shadow lip (bottom & right)
                    drawLine(
                        color = Color.White.copy(alpha = 0.55f),
                        start = Offset(tlx, tly),
                        end = Offset(tlx + tsz, tly),
                        strokeWidth = bevelW
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.35f),
                        start = Offset(tlx, tly),
                        end = Offset(tlx, tly + tsz),
                        strokeWidth = bevelW
                    )
                    drawLine(
                        color = Color(0xFF8C877B).copy(alpha = 0.28f),
                        start = Offset(tlx, tly + tsz),
                        end = Offset(tlx + tsz, tly + tsz),
                        strokeWidth = bevelW
                    )
                    tx += tileStep
                    col++
                }
                ty += tileStep
                row++
            }
        }

        FloorStyle.MARBLE_TILE -> {
            // Large honed Carrara-style marble slabs with delicate natural mineral veins & specular bevels
            val slabStep = 74f * worldScale
            val marbleTones = listOf(Color(0xFFF6F5F1), Color(0xFFF1EFEA), Color(0xFFF9F8F5))
            drawRect(color = Color(0xFFCDC8BE), topLeft = Offset(left, top), size = Size(w, h))
            val grout = (1.3f * worldScale).coerceAtLeast(0.8f)
            val bevelW = (1.0f * worldScale).coerceAtLeast(0.6f)
            var row = 0
            var ty = top
            while (ty < top + h) {
                var col = 0
                var tx = left
                while (tx < left + w) {
                    val tone = marbleTones[(row * 3 + col * 5) % marbleTones.size]
                    val drawSize = (slabStep - grout).coerceAtLeast(2f)
                    val tlx = tx + grout * 0.5f
                    val tly = ty + grout * 0.5f
                    drawRect(
                        color = tone,
                        topLeft = Offset(tlx, tly),
                        size = Size(drawSize, drawSize)
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.72f),
                        start = Offset(tlx, tly),
                        end = Offset(tlx + drawSize, tly),
                        strokeWidth = bevelW
                    )
                    drawLine(
                        color = Color(0xFFA9A49A).copy(alpha = 0.25f),
                        start = Offset(tlx, tly + drawSize),
                        end = Offset(tlx + drawSize, tly + drawSize),
                        strokeWidth = bevelW
                    )
                    val flip = ((row + col) % 2 == 0)
                    val veinColor = Color(0xFFA7A39A).copy(alpha = 0.44f)
                    val veinColorSoft = Color(0xFFCBBBA4).copy(alpha = 0.34f)
                    if (flip) {
                        drawLine(
                            color = veinColor,
                            start = Offset(tx + slabStep * 0.14f, ty + slabStep * 0.82f),
                            end = Offset(tx + slabStep * 0.84f, ty + slabStep * 0.18f),
                            strokeWidth = (1.4f * worldScale).coerceAtLeast(0.7f)
                        )
                        drawLine(
                            color = veinColorSoft,
                            start = Offset(tx + slabStep * 0.32f, ty + slabStep * 0.65f),
                            end = Offset(tx + slabStep * 0.68f, ty + slabStep * 0.78f),
                            strokeWidth = (0.9f * worldScale).coerceAtLeast(0.5f)
                        )
                    } else {
                        drawLine(
                            color = veinColor,
                            start = Offset(tx + slabStep * 0.18f, ty + slabStep * 0.22f),
                            end = Offset(tx + slabStep * 0.86f, ty + slabStep * 0.74f),
                            strokeWidth = (1.3f * worldScale).coerceAtLeast(0.7f)
                        )
                    }
                    tx += slabStep
                    col++
                }
                ty += slabStep
                row++
            }
        }

        FloorStyle.VINTAGE_DOTTED_TILE -> {
            // Classic old-style vintage floor tiles flecked with crisp black & slate-gray dots
            val tileStep = 44f * worldScale
            val baseTones = listOf(Color(0xFFECE7DC), Color(0xFFE5E0D5), Color(0xFFF0ECE2))
            drawRect(color = Color(0xFFB5AFA3), topLeft = Offset(left, top), size = Size(w, h))
            val grout = (1.6f * worldScale).coerceAtLeast(0.9f)
            val dotPalette = listOf(
                Color(0xFF202326),
                Color(0xFF6B7076),
                Color(0xFF2B2F34),
                Color(0xFF93989E),
                Color(0xFF4E5358)
            )
            var row = 0
            var ty = top
            while (ty < top + h) {
                var col = 0
                var tx = left
                while (tx < left + w) {
                    val tone = baseTones[(row * 5 + col * 3) % baseTones.size]
                    val drawSz = (tileStep - grout).coerceAtLeast(2f)
                    val tileLeft = tx + grout * 0.5f
                    val tileTop = ty + grout * 0.5f
                    drawRect(
                        color = tone,
                        topLeft = Offset(tileLeft, tileTop),
                        size = Size(drawSz, drawSz)
                    )
                    // 7 scattered black & gray dots per tile with repeatable per-tile jitter
                    for (i in 0 until 7) {
                        val h1 = ((row * 37 + col * 53 + i * 29) and 0xFF)
                        val h2 = ((row * 19 + col * 41 + i * 67) and 0xFF)
                        val fx = 0.16f + (h1 % 68) / 100f
                        val fy = 0.16f + (h2 % 68) / 100f
                        val radius = (tileStep * (0.042f + (i % 3) * 0.016f)).coerceAtLeast(1.0f)
                        val dotColor = dotPalette[(i + row + col) % dotPalette.size]
                        drawCircle(
                            color = dotColor,
                            radius = radius,
                            center = Offset(tileLeft + drawSz * fx, tileTop + drawSz * fy)
                        )
                    }
                    tx += tileStep
                    col++
                }
                ty += tileStep
                row++
            }
        }

        FloorStyle.OCTAGON_DOT_TILE -> {
            // Traditional octagonal antique white tiles with classic black & gray diamond cabochon corner dots
            val tileStep = 44f * worldScale
            val tileTones = listOf(Color(0xFFF1EEE6), Color(0xFFEBE7DE), Color(0xFFF5F2EB))
            drawRect(color = Color(0xFFB7B2A6), topLeft = Offset(left, top), size = Size(w, h))
            val grout = (1.5f * worldScale).coerceAtLeast(0.8f)
            var row = 0
            var ty = top
            while (ty < top + h) {
                var col = 0
                var tx = left
                while (tx < left + w) {
                    val tl = tx + grout * 0.5f
                    val tt = ty + grout * 0.5f
                    val sz = (tileStep - grout).coerceAtLeast(3f)
                    val cham = sz * 0.22f
                    val oct = Path().apply {
                        moveTo(tl + cham, tt)
                        lineTo(tl + sz - cham, tt)
                        lineTo(tl + sz, tt + cham)
                        lineTo(tl + sz, tt + sz - cham)
                        lineTo(tl + sz - cham, tt + sz)
                        lineTo(tl + cham, tt + sz)
                        lineTo(tl, tt + sz - cham)
                        lineTo(tl, tt + cham)
                        close()
                    }
                    drawPath(
                        path = oct,
                        color = tileTones[(row * 3 + col * 5) % tileTones.size]
                    )
                    // Cabochon corner dot at intersection (top-left corner of cell)
                    val cx = tx
                    val cy = ty
                    val dr = (tileStep * 0.16f).coerceAtLeast(1.8f)
                    val cabochonColor = if ((row + col) % 2 == 0) Color(0xFF23262A) else Color(0xFF7D8288)
                    val diamond = Path().apply {
                        moveTo(cx, cy - dr)
                        lineTo(cx + dr, cy)
                        lineTo(cx, cy + dr)
                        lineTo(cx - dr, cy)
                        close()
                    }
                    drawPath(path = diamond, color = cabochonColor)
                    tx += tileStep
                    col++
                }
                ty += tileStep
                row++
            }
        }

        FloorStyle.TERRAZZO_TILE -> {
            // Smooth honed terrazzo slabs with black, gray & warm stone aggregate chips
            val slabStep = 60f * worldScale
            val slabTones = listOf(Color(0xFFE5E0D6), Color(0xFFDFD9CD), Color(0xFFEBE7DE))
            drawRect(color = Color(0xFFBCB6AA), topLeft = Offset(left, top), size = Size(w, h))
            val grout = (1.4f * worldScale).coerceAtLeast(0.8f)
            val chipColors = listOf(
                Color(0xFF232629),
                Color(0xFF64696F),
                Color(0xFF9EA2A7),
                Color(0xFFC8B89E),
                Color(0xFF3E4247)
            )
            var row = 0
            var ty = top
            while (ty < top + h) {
                var col = 0
                var tx = left
                while (tx < left + w) {
                    val tl = tx + grout * 0.5f
                    val tt = ty + grout * 0.5f
                    val sz = (slabStep - grout).coerceAtLeast(3f)
                    drawRect(
                        color = slabTones[(row * 5 + col * 7) % slabTones.size],
                        topLeft = Offset(tl, tt),
                        size = Size(sz, sz)
                    )
                    for (i in 0 until 10) {
                        val h1 = (row * 43 + col * 29 + i * 37) and 0xFF
                        val h2 = (row * 31 + col * 59 + i * 19) and 0xFF
                        val cx = tl + sz * (0.12f + (h1 % 76) / 100f)
                        val cy = tt + sz * (0.12f + (h2 % 76) / 100f)
                        val cr = (slabStep * (0.032f + (h1 % 4) * 0.012f)).coerceAtLeast(1.0f)
                        val chip = Path().apply {
                            moveTo(cx - cr, cy - cr * 0.4f)
                            lineTo(cx + cr * 0.7f, cy - cr * 0.9f)
                            lineTo(cx + cr, cy + cr * 0.6f)
                            lineTo(cx - cr * 0.4f, cy + cr * 0.9f)
                            close()
                        }
                        drawPath(path = chip, color = chipColors[(i + row + col) % chipColors.size])
                    }
                    tx += slabStep
                    col++
                }
                ty += slabStep
                row++
            }
        }

        FloorStyle.CHECKER_TILE -> {
            // Heritage charcoal-black & antique cream checkerboard porcelain tiles
            val tileStep = 40f * worldScale
            drawRect(color = Color(0xFFB4AEA1), topLeft = Offset(left, top), size = Size(w, h))
            val grout = (1.5f * worldScale).coerceAtLeast(0.8f)
            val blackTile = Color(0xFF2D3135)
            val creamTile = Color(0xFFF0ECE2)
            var row = 0
            var ty = top
            while (ty < top + h) {
                var col = 0
                var tx = left
                while (tx < left + w) {
                    val isDark = (row + col) % 2 == 0
                    val sz = (tileStep - grout).coerceAtLeast(2f)
                    drawRect(
                        color = if (isDark) blackTile else creamTile,
                        topLeft = Offset(tx + grout * 0.5f, ty + grout * 0.5f),
                        size = Size(sz, sz)
                    )
                    tx += tileStep
                    col++
                }
                ty += tileStep
                row++
            }
        }

        FloorStyle.HEXAGON_MOSAIC -> {
            // Classic honeycomb hexagonal mosaic tiles in pearl white, dove gray & charcoal black accents
            val hexR = (16f * worldScale).coerceAtLeast(3.5f)
            val dx = hexR * 1.732f
            val dy = hexR * 1.5f
            drawRect(color = Color(0xFFAFA99D), topLeft = Offset(left, top), size = Size(w, h))
            val drawR = (hexR - 1.0f * worldScale).coerceAtLeast(2f)
            var row = -1
            var py = top
            while (py < top + h + dy) {
                val xShift = if ((row and 1) != 0) dx * 0.5f else 0f
                var col = -1
                var px = left - xShift
                while (px < left + w + dx) {
                    val isBlackCenter = (row % 3 == 0 && col % 3 == 0)
                    val isGray = !isBlackCenter && ((row * 5 + col * 3) and 3) == 1
                    val fill = when {
                        isBlackCenter -> Color(0xFF2E3236)
                        isGray -> Color(0xFFD0CCC2)
                        else -> Color(0xFFF1EEE6)
                    }
                    val hexPath = Path().apply {
                        for (k in 0 until 6) {
                            val angle = Math.toRadians(60.0 * k - 30.0)
                            val vx = px + (drawR * cos(angle)).toFloat()
                            val vy = py + (drawR * sin(angle)).toFloat()
                            if (k == 0) moveTo(vx, vy) else lineTo(vx, vy)
                        }
                        close()
                    }
                    drawPath(path = hexPath, color = fill)
                    px += dx
                    col++
                }
                py += dy
                row++
            }
        }

        FloorStyle.HERRINGBONE_TILE -> {
            // Architectural basket-weave / herringbone masonry ceramic tile parquet
            val cell = (22f * worldScale).coerceAtLeast(4f)
            drawRect(color = Color(0xFFB3ADA0), topLeft = Offset(left, top), size = Size(w, h))
            val grout = (1.3f * worldScale).coerceAtLeast(0.7f)
            val tones = listOf(
                Color(0xFFEDE9DF),
                Color(0xFFE0DBD0),
                Color(0xFFCFCAC0),
                Color(0xFFE6E2D7)
            )
            var row = 0
            var py = top
            while (py < top + h) {
                var col = 0
                var px = left
                while (px < left + w) {
                    val block = cell * 2f
                    val horizontal = (row + col) % 2 == 0
                    val toneA = tones[(row * 3 + col) % tones.size]
                    val toneB = tones[(row * 3 + col + 1) % tones.size]
                    if (horizontal) {
                        val bw = (block - grout).coerceAtLeast(2f)
                        val bh = (cell - grout).coerceAtLeast(2f)
                        drawRect(color = toneA, topLeft = Offset(px + grout * 0.5f, py + grout * 0.5f), size = Size(bw, bh))
                        drawRect(color = toneB, topLeft = Offset(px + grout * 0.5f, py + cell + grout * 0.5f), size = Size(bw, bh))
                    } else {
                        val bw = (cell - grout).coerceAtLeast(2f)
                        val bh = (block - grout).coerceAtLeast(2f)
                        drawRect(color = toneA, topLeft = Offset(px + grout * 0.5f, py + grout * 0.5f), size = Size(bw, bh))
                        drawRect(color = toneB, topLeft = Offset(px + cell + grout * 0.5f, py + grout * 0.5f), size = Size(bw, bh))
                    }
                    px += block
                    col++
                }
                py += cell * 2f
                row++
            }
        }

        FloorStyle.MOROCCAN_TILE -> {
            // Geometric Arabesque courtyard ceramic tiles with cream field & sage/terracotta diamond motifs
            val tileStep = 44f * worldScale
            drawRect(color = Color(0xFFB4ADA0), topLeft = Offset(left, top), size = Size(w, h))
            val grout = (1.4f * worldScale).coerceAtLeast(0.8f)
            val sage = Color(0xFF5D897E)
            val ochre = Color(0xFFC5825E)
            val cream = Color(0xFFF3EEE3)
            val creamAlt = Color(0xFFECE5D6)
            var row = 0
            var ty = top
            while (ty < top + h) {
                var col = 0
                var tx = left
                while (tx < left + w) {
                    val field = if ((row + col) % 2 == 0) cream else creamAlt
                    val sz = (tileStep - grout).coerceAtLeast(2f)
                    drawRect(
                        color = field,
                        topLeft = Offset(tx + grout * 0.5f, ty + grout * 0.5f),
                        size = Size(sz, sz)
                    )
                    val cx = tx + tileStep * 0.5f
                    val cy = ty + tileStep * 0.5f
                    val r = tileStep * 0.24f
                    val diamond = Path().apply {
                        moveTo(cx, cy - r)
                        lineTo(cx + r, cy)
                        lineTo(cx, cy + r)
                        lineTo(cx - r, cy)
                        close()
                    }
                    drawPath(
                        path = diamond,
                        color = if ((row + col) % 2 == 0) sage.copy(alpha = 0.75f) else ochre.copy(alpha = 0.72f)
                    )
                    drawCircle(
                        color = Color(0xFFF8F5ED),
                        radius = (tileStep * 0.07f).coerceAtLeast(1f),
                        center = Offset(cx, cy)
                    )
                    // Corner quarter-motif dots
                    drawCircle(
                        color = sage.copy(alpha = 0.55f),
                        radius = (tileStep * 0.06f).coerceAtLeast(1f),
                        center = Offset(tx + grout + 2f * worldScale, ty + grout + 2f * worldScale)
                    )
                    tx += tileStep
                    col++
                }
                ty += tileStep
                row++
            }
        }

        FloorStyle.TERRACOTTA_TILE -> {
            // Sun-baked clay courtyard terracotta tiles in running bond with sandy mortar
            val tileW = 48f * worldScale
            val tileH = 42f * worldScale
            val clayTones = listOf(
                Color(0xFFC87854),
                Color(0xFFBC6D4A),
                Color(0xFFD0815C),
                Color(0xFFB46543),
                Color(0xFFC47350)
            )
            drawRect(color = Color(0xFFDAD0BE), topLeft = Offset(left, top), size = Size(w, h))
            val mortar = (2.2f * worldScale).coerceAtLeast(1.0f)
            var row = 0
            var py = top
            while (py < top + h) {
                val shift = if (row % 2 == 1) tileW * 0.5f else 0f
                var col = 0
                var px = left - shift
                while (px < left + w) {
                    val tone = clayTones[(row * 5 + col * 3) % clayTones.size]
                    val dw = (tileW - mortar).coerceAtLeast(2f)
                    val dh = (tileH - mortar).coerceAtLeast(2f)
                    drawRect(
                        color = tone,
                        topLeft = Offset(px + mortar * 0.5f, py + mortar * 0.5f),
                        size = Size(dw, dh)
                    )
                    drawLine(
                        color = Color(0xFFE5A482).copy(alpha = 0.34f),
                        start = Offset(px + mortar, py + mortar),
                        end = Offset(px + dw, py + mortar),
                        strokeWidth = (1.0f * worldScale).coerceAtLeast(0.6f)
                    )
                    px += tileW
                    col++
                }
                py += tileH
                row++
            }
        }

        FloorStyle.STONE -> {
            // Realistic honed beige travertine / Qatari limestone ashlar slabs
            val slabW = 72f * worldScale
            val slabH = 44f * worldScale
            val stoneTones = listOf(Color(0xFFE7DFCE), Color(0xFFDFD6C2), Color(0xFFEDE6D7), Color(0xFFE2DAC7))
            drawRect(color = Color(0xFFB9B09C), topLeft = Offset(left, top), size = Size(w, h))
            val mortar = (1.8f * worldScale).coerceAtLeast(1.0f)
            var row = 0
            var sy = top
            while (sy < top + h) {
                val shift = if (row % 2 == 1) slabW * 0.5f else 0f
                var col = 0
                var sx = left - shift
                while (sx < left + w) {
                    val tone = stoneTones[(row * 3 + col * 5) % stoneTones.size]
                    drawRect(
                        color = tone,
                        topLeft = Offset(sx + mortar * 0.5f, sy + mortar * 0.5f),
                        size = Size((slabW - mortar).coerceAtLeast(2f), (slabH - mortar).coerceAtLeast(2f))
                    )
                    drawLine(
                        color = Color(0xFFC5BAA3).copy(alpha = 0.30f),
                        start = Offset(sx + 8f * worldScale, sy + slabH * 0.42f),
                        end = Offset(sx + slabW - 10f * worldScale, sy + slabH * 0.56f),
                        strokeWidth = (1.1f * worldScale).coerceAtLeast(0.6f)
                    )
                    sx += slabW
                    col++
                }
                sy += slabH
                row++
            }
        }

        FloorStyle.FLAGSTONE -> {
            // Natural interlocking Qatari desert limestone flagstone paving with organic varied blocks
            val rowH = 38f * worldScale
            val mortar = (3.0f * worldScale).coerceAtLeast(1.3f)
            val stoneTones = listOf(
                Color(0xFFD8C9AE),
                Color(0xFFCCBA9B),
                Color(0xFFE2D5BE),
                Color(0xFFC4B08F),
                Color(0xFFD3C3A6)
            )
            val widths = listOf(46f, 68f, 54f, 78f, 42f, 62f)
            drawRect(color = Color(0xFFA7987E), topLeft = Offset(left, top), size = Size(w, h))
            var row = 0
            var sy = top
            while (sy < top + h) {
                var col = 0
                var sx = left - ((row * 29) % 48).toFloat() * worldScale
                while (sx < left + w) {
                    val blockW = widths[(row * 5 + col * 3) % widths.size] * worldScale
                    val tone = stoneTones[(row * 7 + col * 2) % stoneTones.size]
                    val cr = CornerRadius(4.5f * worldScale, 4.5f * worldScale)
                    val bw = (blockW - mortar).coerceAtLeast(4f)
                    val bh = (rowH - mortar).coerceAtLeast(4f)
                    drawRoundRect(
                        color = tone,
                        topLeft = Offset(sx + mortar * 0.5f, sy + mortar * 0.5f),
                        size = Size(bw, bh),
                        cornerRadius = cr
                    )
                    drawCircle(
                        color = Color(0xFF9F8E72).copy(alpha = 0.30f),
                        radius = (1.6f * worldScale).coerceAtLeast(0.8f),
                        center = Offset(sx + bw * 0.35f, sy + bh * 0.45f)
                    )
                    drawCircle(
                        color = Color(0xFFEDE4D2).copy(alpha = 0.45f),
                        radius = (1.2f * worldScale).coerceAtLeast(0.6f),
                        center = Offset(sx + bw * 0.72f, sy + bh * 0.62f)
                    )
                    sx += blockW
                    col++
                }
                sy += rowH
                row++
            }
        }

        FloorStyle.TERRACE -> {
            // Realistic outdoor sandstone patio / rooftop pavers
            val paverW = 60f * worldScale
            val paverH = 60f * worldScale
            val terraceTones = listOf(Color(0xFFDFD8C8), Color(0xFFD7D0BF), Color(0xFFE4DDD0), Color(0xFFDAD2C1))
            drawRect(color = Color(0xFFAFA796), topLeft = Offset(left, top), size = Size(w, h))
            val joint = (2.2f * worldScale).coerceAtLeast(1.1f)
            var row = 0
            var py = top
            while (py < top + h) {
                val shift = if (row % 2 == 1) paverW * 0.5f else 0f
                var col = 0
                var px = left - shift
                while (px < left + w) {
                    val tone = terraceTones[(row * 7 + col * 3) % terraceTones.size]
                    drawRect(
                        color = tone,
                        topLeft = Offset(px + joint * 0.5f, py + joint * 0.5f),
                        size = Size((paverW - joint).coerceAtLeast(2f), (paverH - joint).coerceAtLeast(2f))
                    )
                    px += paverW
                    col++
                }
                py += paverH
                row++
            }
        }

        FloorStyle.GRAVEL -> {
            // Crushed stone & smooth desert river pebbles
            drawRect(color = Color(0xFFC2BBB0), topLeft = Offset(left, top), size = Size(w, h))
            val pitch = 16f * worldScale
            val pebbleColors = listOf(
                Color(0xFFDAD3C5),
                Color(0xFFA9A193),
                Color(0xFF938B7D),
                Color(0xFFE5DFD2),
                Color(0xFFCBBBA2)
            )
            var row = 0
            var py = top + pitch * 0.4f
            while (py < top + h) {
                var col = 0
                var px = left + pitch * 0.4f
                while (px < left + w) {
                    val hash = (row * 31 + col * 17) and 0xFF
                    val jx = (((hash % 7) - 3) * 1.4f) * worldScale
                    val jy = ((((hash / 7) % 7) - 3) * 1.4f) * worldScale
                    val r = (2.3f + (hash % 3) * 0.9f) * worldScale
                    val c = pebbleColors[hash % pebbleColors.size]
                    drawCircle(
                        color = Color(0xFF6B655B).copy(alpha = 0.25f),
                        radius = r,
                        center = Offset(px + jx + 0.8f * worldScale, py + jy + 0.9f * worldScale)
                    )
                    drawCircle(
                        color = c,
                        radius = r,
                        center = Offset(px + jx, py + jy)
                    )
                    px += pitch
                    col++
                }
                py += pitch
                row++
            }
        }

        FloorStyle.GRASS -> {
            // Lush landscaped Qatar garden lawn with mowed turf stripes and fine grass blade tufts
            val stripeW = 48f * worldScale
            val stripeA = Color(0xFF649646)
            val stripeB = Color(0xFF70A251)
            drawRect(color = stripeA, topLeft = Offset(left, top), size = Size(w, h))
            var idx = 0
            var sx = left
            while (sx < left + w) {
                if (idx % 2 == 1) {
                    drawRect(
                        color = stripeB,
                        topLeft = Offset(sx, top),
                        size = Size(stripeW, h)
                    )
                }
                sx += stripeW
                idx++
            }
            val pitch = 22f * worldScale
            val darkBlade = Color(0xFF4C7634).copy(alpha = 0.45f)
            val lightBlade = Color(0xFF8CC069).copy(alpha = 0.42f)
            val strokeW = (1.1f * worldScale).coerceAtLeast(0.7f)
            var row = 0
            var py = top + 8f * worldScale
            while (py < top + h) {
                var col = 0
                var px = left + 8f * worldScale
                while (px < left + w) {
                    val hash = (row * 29 + col * 19) and 0xFF
                    val bx = px + ((hash % 9) - 4) * 1.2f * worldScale
                    val by = py + (((hash / 9) % 7) - 3) * 1.2f * worldScale
                    val bladeLen = 4.5f * worldScale
                    val color = if (hash % 2 == 0) darkBlade else lightBlade
                    drawLine(
                        color = color,
                        start = Offset(bx, by),
                        end = Offset(bx - 1.6f * worldScale, by - bladeLen),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = color,
                        start = Offset(bx, by),
                        end = Offset(bx + 1.8f * worldScale, by - bladeLen * 0.85f),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                    px += pitch
                    col++
                }
                py += pitch
                row++
            }
        }

        FloorStyle.DESERT_SAND -> {
            // Golden Qatari desert sand with soft wind-swept dune ripple bands & fine grain stipples
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFEAD4A4), Color(0xFFE0C58E), Color(0xFFECD9AD)),
                    start = Offset(left, top),
                    end = Offset(left + w, top + h)
                ),
                topLeft = Offset(left, top),
                size = Size(w, h)
            )
            val bandPitch = 28f * worldScale
            var ry = top + 12f * worldScale
            var bandIdx = 0
            while (ry < top + h + bandPitch) {
                val wavePath = Path().apply {
                    moveTo(left, ry)
                    var wx = left
                    val seg = 56f * worldScale
                    var segIdx = 0
                    while (wx < left + w + seg) {
                        val amp = (if ((segIdx + bandIdx) % 2 == 0) 4.5f else -4.5f) * worldScale
                        quadraticTo(
                            wx + seg * 0.5f,
                            ry + amp,
                            wx + seg,
                            ry
                        )
                        wx += seg
                        segIdx++
                    }
                }
                drawPath(
                    path = wavePath,
                    color = Color(0xFFCBAE75).copy(alpha = 0.42f),
                    style = Stroke(width = (3.2f * worldScale).coerceAtLeast(1.4f), cap = StrokeCap.Round)
                )
                drawPath(
                    path = wavePath,
                    color = Color(0xFFF7E9C9).copy(alpha = 0.42f),
                    style = Stroke(width = (1.2f * worldScale).coerceAtLeast(0.7f), cap = StrokeCap.Round)
                )
                ry += bandPitch
                bandIdx++
            }
            val grainPitch = 20f * worldScale
            var row = 0
            var gy = top + 6f * worldScale
            while (gy < top + h) {
                var col = 0
                var gx = left + 6f * worldScale
                while (gx < left + w) {
                    val hVal = (row * 23 + col * 41) and 0xFF
                    drawCircle(
                        color = if (hVal % 2 == 0) Color(0xFFB8965E).copy(alpha = 0.35f) else Color(0xFFFAF0D7).copy(alpha = 0.45f),
                        radius = (1.1f * worldScale).coerceAtLeast(0.6f),
                        center = Offset(
                            gx + ((hVal % 7) - 3) * worldScale,
                            gy + (((hVal / 7) % 7) - 3) * worldScale
                        )
                    )
                    gx += grainPitch
                    col++
                }
                gy += grainPitch
                row++
            }
        }
    }
}

private fun DrawScope.drawWoodPlanks(
    left: Float,
    top: Float,
    w: Float,
    h: Float,
    worldScale: Float,
    baseColor: Color,
    tones: List<Color>,
    grainColor: Color,
    seamColor: Color
) {
    val plankH = 22f * worldScale
    val plankLen = 148f * worldScale
    drawRect(color = baseColor, topLeft = Offset(left, top), size = Size(w, h))

    var row = 0
    var py = top
    while (py < top + h) {
        val stagger = ((row * 53) % 148).toFloat() * worldScale
        var col = 0
        var px = left - stagger
        while (px < left + w) {
            val tone = tones[(row * 7 + col * 3) % tones.size]
            drawRect(
                color = tone,
                topLeft = Offset(px, py),
                size = Size(plankLen, plankH)
            )
            val grainY1 = py + plankH * 0.32f
            val grainY2 = py + plankH * 0.68f
            drawLine(
                color = grainColor.copy(alpha = 0.24f),
                start = Offset(px + 6f * worldScale, grainY1),
                end = Offset(px + plankLen - 12f * worldScale, grainY1),
                strokeWidth = (0.9f * worldScale).coerceAtLeast(0.6f)
            )
            drawLine(
                color = grainColor.copy(alpha = 0.17f),
                start = Offset(px + 18f * worldScale, grainY2),
                end = Offset(px + plankLen - 6f * worldScale, grainY2),
                strokeWidth = (0.8f * worldScale).coerceAtLeast(0.5f)
            )
            drawLine(
                color = seamColor.copy(alpha = 0.45f),
                start = Offset(px, py),
                end = Offset(px, py + plankH),
                strokeWidth = (1.0f * worldScale).coerceAtLeast(0.7f)
            )
            px += plankLen
            col++
        }
        drawLine(
            color = seamColor.copy(alpha = 0.42f),
            start = Offset(left, py),
            end = Offset(left + w, py),
            strokeWidth = (1.0f * worldScale).coerceAtLeast(0.7f)
        )
        py += plankH
        row++
    }
}

private fun DrawScope.drawSolarShadowsAndBeams(
    walls: List<WallSegmentEntity>,
    solidWalls: List<WallSegmentEntity>,
    solar: SolarPosition,
    worldScale: Float,
    offsetX: Float,
    offsetY: Float
) {
    if (!solar.isDaylight) return

    val maxWallShadowWorld = 96f * solar.shadowLengthScale
    val maxBeamWorld = 240f * solar.shadowLengthScale.coerceIn(0.65f, 2.25f)
    val sdx = solar.shadowDx
    val sdy = solar.shadowDy
    val wallSteps = 16

    // 1. Multi-layered HD architectural wall cast shadows (soft penumbra + body + base contact umbra)
    walls.filter { !it.isWindow }.forEach { wall ->
        val startOrigins = ArrayList<Offset>(wallSteps + 1)
        val endPoints = ArrayList<Offset>(wallSteps + 1)
        val midPoints = ArrayList<Offset>(wallSteps + 1)
        val umbraPoints = ArrayList<Offset>(wallSteps + 1)

        for (i in 0..wallSteps) {
            val t = i.toFloat() / wallSteps
            val wx = wall.startX + (wall.endX - wall.startX) * t
            val wy = wall.startY + (wall.endY - wall.startY) * t
            val rayOriginX = wx + sdx * 3f
            val rayOriginY = wy + sdy * 3f
            val clampedDist = clampRayDistanceToWalls(
                ox = rayOriginX,
                oy = rayOriginY,
                dx = sdx,
                dy = sdy,
                maxDist = maxWallShadowWorld,
                ignoreWallId = wall.id,
                solidWalls = solidWalls
            )
            val ex = wx + sdx * clampedDist
            val ey = wy + sdy * clampedDist
            val mx = wx + sdx * (clampedDist * 0.52f)
            val my = wy + sdy * (clampedDist * 0.52f)
            val ux = wx + sdx * (clampedDist * 0.20f)
            val uy = wy + sdy * (clampedDist * 0.20f)

            startOrigins.add(Offset(offsetX + wx * worldScale, offsetY + wy * worldScale))
            umbraPoints.add(Offset(offsetX + ux * worldScale, offsetY + uy * worldScale))
            midPoints.add(Offset(offsetX + mx * worldScale, offsetY + my * worldScale))
            endPoints.add(Offset(offsetX + ex * worldScale, offsetY + ey * worldScale))
        }

        drawPath(path = buildRayPolygonPath(startOrigins, endPoints), color = ShadowSlate.copy(alpha = 0.055f))
        drawPath(path = buildRayPolygonPath(startOrigins, midPoints), color = ShadowSlate.copy(alpha = 0.095f))
        drawPath(path = buildRayPolygonPath(startOrigins, umbraPoints), color = ShadowSlate.copy(alpha = 0.145f))
    }

    // 2. Realistic 2x2 wooden casement window sunlight panes & cross-frame shadows on the floor
    val sashColumns = listOf(
        0.065f to 0.455f, // Left wooden sash glass opening
        0.545f to 0.935f  // Right wooden sash glass opening
    )
    val nearRowRange = 0.0f to 0.43f
    val crossbarShadowRange = 0.43f to 0.52f
    val farRowRange = 0.52f to 1.0f

    walls.filter { it.isWindow }.forEach { wall ->
        val wdx = wall.endX - wall.startX
        val wdy = wall.endY - wall.startY
        val wallLen = hypot(wdx, wdy).coerceAtLeast(1f)
        // Incidence factor reflects how directly sunlight hits the glass plane
        val incidence = kotlin.math.abs((wdx * sdy - wdy * sdx) / wallLen).coerceIn(0.28f, 1.0f)

        // Full-beam gradient axis anchored along the window centerline for consistent intensity falloff
        val midWx = wall.startX + wdx * 0.5f
        val midWy = wall.startY + wdy * 0.5f
        val beamGradStart = Offset(offsetX + midWx * worldScale, offsetY + midWy * worldScale)
        val beamGradEnd = Offset(
            offsetX + (midWx + sdx * maxBeamWorld) * worldScale,
            offsetY + (midWy + sdy * maxBeamWorld) * worldScale
        )
        val hasValidBeamAxis = hypot(
            beamGradEnd.x - beamGradStart.x,
            beamGradEnd.y - beamGradStart.y
        ) >= 1.5f

        // Traces a 2D window sub-rectangle [tA..tB] x [fracStart..fracEnd] clamped by solid house walls
        fun tracePaneBand(
            tA: Float,
            tB: Float,
            fracStart: Float,
            fracEnd: Float,
            spanSteps: Int
        ): Path? {
            val dStart = maxBeamWorld * fracStart
            val dEnd = maxBeamWorld * fracEnd
            val starts = ArrayList<Offset>(spanSteps + 1)
            val ends = ArrayList<Offset>(spanSteps + 1)
            var maxReach = 0f

            for (i in 0..spanSteps) {
                val t = tA + (tB - tA) * (i.toFloat() / spanSteps)
                val wx = wall.startX + wdx * t
                val wy = wall.startY + wdy * t
                val rayOriginX = wx + sdx * 3f
                val rayOriginY = wy + sdy * 3f
                val clampedEnd = clampRayDistanceToWalls(
                    ox = rayOriginX,
                    oy = rayOriginY,
                    dx = sdx,
                    dy = sdy,
                    maxDist = dEnd,
                    ignoreWallId = wall.id,
                    solidWalls = solidWalls
                )
                val clampedStart = minOf(dStart, clampedEnd)
                if (clampedEnd > maxReach) maxReach = clampedEnd

                starts.add(
                    Offset(
                        offsetX + (wx + sdx * clampedStart) * worldScale,
                        offsetY + (wy + sdy * clampedStart) * worldScale
                    )
                )
                ends.add(
                    Offset(
                        offsetX + (wx + sdx * clampedEnd) * worldScale,
                        offsetY + (wy + sdy * clampedEnd) * worldScale
                    )
                )
            }
            if (maxReach <= dStart + 1.5f) return null
            return buildRayPolygonPath(starts, ends)
        }

        if (hasValidBeamAxis) {
            // Soft warm ambient daylight scatter bloom near the wooden window sill
            tracePaneBand(0.03f, 0.97f, 0.0f, 0.78f, 8)?.let { scatterPath ->
                drawPath(
                    path = scatterPath,
                    brush = Brush.linearGradient(
                        0.0f to Color(0xFFFFF8DC).copy(alpha = 0.13f * incidence),
                        0.45f to Color(0xFFFFE58F).copy(alpha = 0.05f * incidence),
                        1.0f to Color.Transparent,
                        start = beamGradStart,
                        end = beamGradEnd
                    )
                )
            }

            // Cast the 2x2 grid of 4 sunlit glass pane projections (2 columns x 2 rows)
            val rows = listOf(nearRowRange, farRowRange)
            sashColumns.forEach { (colA, colB) ->
                rows.forEach { (rowStart, rowEnd) ->
                    tracePaneBand(colA, colB, rowStart, rowEnd, 4)?.let { panePath ->
                        drawPath(
                            path = panePath,
                            brush = Brush.linearGradient(
                                0.0f to Color(0xFFFFFDF2).copy(alpha = 0.60f * incidence),
                                0.34f to Color(0xFFFFEEAA).copy(alpha = 0.44f * incidence),
                                0.72f to Color(0xFFFFDF78).copy(alpha = 0.24f * incidence),
                                1.0f to Color(0xFFFFD864).copy(alpha = 0.03f * incidence),
                                start = beamGradStart,
                                end = beamGradEnd
                            )
                        )
                        // Subtle crisp sunlit edge highlight around each of the 4 window panes
                        drawPath(
                            path = panePath,
                            brush = Brush.linearGradient(
                                0.0f to Color(0xFFFFFEF7).copy(alpha = 0.28f * incidence),
                                0.55f to Color(0xFFFFEEAA).copy(alpha = 0.12f * incidence),
                                1.0f to Color.Transparent,
                                start = beamGradStart,
                                end = beamGradEnd
                            ),
                            style = Stroke(width = (1.0f * worldScale).coerceAtLeast(0.6f))
                        )
                    }
                }
            }

            // Cast the vertical center wooden meeting-stile shadow & narrow outer stile shadows
            val verticalShadowSpans = listOf(
                0.015f to 0.065f,
                0.455f to 0.545f,
                0.935f to 0.985f
            )
            verticalShadowSpans.forEachIndexed { idx, (sA, sB) ->
                val isCenterStile = idx == 1
                val shadowAlpha = (if (isCenterStile) 0.17f else 0.09f) * incidence
                tracePaneBand(sA, sB, 0.0f, 0.95f, 2)?.let { stileShadowPath ->
                    drawPath(
                        path = stileShadowPath,
                        brush = Brush.linearGradient(
                            0.0f to ShadowSlate.copy(alpha = shadowAlpha),
                            0.65f to ShadowSlate.copy(alpha = shadowAlpha * 0.52f),
                            1.0f to Color.Transparent,
                            start = beamGradStart,
                            end = beamGradEnd
                        )
                    )
                }
            }

            // Cast the horizontal wooden crossbar muntin shadow splitting the near & far pane rows
            tracePaneBand(0.055f, 0.945f, crossbarShadowRange.first, crossbarShadowRange.second, 6)?.let { crossbarPath ->
                drawPath(
                    path = crossbarPath,
                    brush = Brush.linearGradient(
                        0.0f to ShadowSlate.copy(alpha = 0.16f * incidence),
                        0.55f to ShadowSlate.copy(alpha = 0.14f * incidence),
                        1.0f to ShadowSlate.copy(alpha = 0.06f * incidence),
                        start = beamGradStart,
                        end = beamGradEnd
                    )
                )
            }
        }
    }
}

private fun buildRayPolygonPath(starts: List<Offset>, ends: List<Offset>): Path = Path().apply {
    moveTo(starts[0].x, starts[0].y)
    for (i in 1 until starts.size) {
        lineTo(starts[i].x, starts[i].y)
    }
    for (i in ends.indices.reversed()) {
        lineTo(ends[i].x, ends[i].y)
    }
    close()
}

private fun DrawScope.drawPotShadow(
    pot: PotEntity,
    solidWalls: List<WallSegmentEntity>,
    solar: SolarPosition,
    worldScale: Float,
    offsetX: Float,
    offsetY: Float
) {
    if (!solar.isDaylight) return

    val worldPotRadius = 36f * pot.scale
    val desiredShiftWorld = 22f * pot.scale * solar.shadowLengthScale.coerceIn(0.25f, 1.8f)

    // Clamp pot shadow along the shadow ray so it never crosses a solid house wall
    val hitDistWorld = clampRayDistanceToWalls(
        ox = pot.posX,
        oy = pot.posY,
        dx = solar.shadowDx,
        dy = solar.shadowDy,
        maxDist = desiredShiftWorld + worldPotRadius * 1.15f,
        ignoreWallId = null,
        solidWalls = solidWalls
    )

    val maxShiftBeforeWall = (hitDistWorld - worldPotRadius * 0.75f).coerceAtLeast(0f)
    val clampedShiftWorld = min(desiredShiftWorld, maxShiftBeforeWall)
    val effectiveRadiusWorld = min(
        worldPotRadius,
        (hitDistWorld - clampedShiftWorld * 0.4f).coerceAtLeast(worldPotRadius * 0.55f)
    )

    val cx = offsetX + pot.posX * worldScale
    val cy = offsetY + pot.posY * worldScale
    val shiftPx = clampedShiftWorld * worldScale
    val radiusPx = effectiveRadiusWorld * worldScale

    if (clampedShiftWorld >= 2f) {
        drawCircle(
            color = ShadowSlate.copy(alpha = 0.08f),
            radius = radiusPx * 1.08f,
            center = Offset(cx + solar.shadowDx * shiftPx, cy + solar.shadowDy * shiftPx)
        )
    }
    drawCircle(
        color = ShadowSlate.copy(alpha = 0.13f),
        radius = radiusPx * 0.94f,
        center = Offset(cx + solar.shadowDx * (shiftPx * 0.56f), cy + solar.shadowDy * (shiftPx * 0.56f))
    )
    // Crisp ambient occlusion contact shadow beneath the pot base
    drawCircle(
        color = Color(0xFF1A221E).copy(alpha = 0.20f),
        radius = radiusPx * 0.84f,
        center = Offset(cx + solar.shadowDx * (shiftPx * 0.15f), cy + solar.shadowDy * (shiftPx * 0.15f))
    )
}

private fun clampRayDistanceToWalls(
    ox: Float,
    oy: Float,
    dx: Float,
    dy: Float,
    maxDist: Float,
    ignoreWallId: String?,
    solidWalls: List<WallSegmentEntity>
): Float {
    var best = maxDist
    for (w in solidWalls) {
        if (w.id == ignoreWallId) continue
        val sx = w.endX - w.startX
        val sy = w.endY - w.startY
        val denom = dx * sy - dy * sx
        if (kotlin.math.abs(denom) < 1e-5f) continue
        val qpx = w.startX - ox
        val qpy = w.startY - oy
        val t = (qpx * sy - qpy * sx) / denom
        val u = (qpx * dy - qpy * dx) / denom
        if (t >= 0f && u in 0f..1f && t < best) {
            best = t
        }
    }
    return best
}

private fun DrawScope.drawArchitecturalWallsRealistic(
    walls: List<WallSegmentEntity>,
    selectedWallId: String?,
    worldScale: Float,
    offsetX: Float,
    offsetY: Float,
    textMeasurer: TextMeasurer
) {
    val solidWalls = walls.filter { !it.isWindow }
    val windowWalls = walls.filter { it.isWindow }

    fun WallSegmentEntity.screenEndpoints(): Pair<Offset, Offset> =
        Offset(offsetX + startX * worldScale, offsetY + startY * worldScale) to
            Offset(offsetX + endX * worldScale, offsetY + endY * worldScale)

    fun WallSegmentEntity.wallPxWidth(): Float =
        (thickness.coerceAtLeast(12f) * 1.25f * worldScale).coerceAtLeast(6f)

    fun drawSelectedWallHandlesAndLength(wall: WallSegmentEntity, p1: Offset, p2: Offset) {
        val mid = Offset((p1.x + p2.x) * 0.5f, (p1.y + p2.y) * 0.5f)
        val handleR = 7.5.dp.toPx()
        // Endpoints (resize/rotate handles)
        listOf(p1, p2).forEach { pt ->
            drawCircle(color = Color.White, radius = handleR * 1.15f, center = pt)
            drawCircle(color = StatusDueRed, radius = handleR, center = pt)
            drawCircle(color = Color.White, radius = handleR * 0.45f, center = pt)
        }
        // Center move grip
        val midR = 6.5.dp.toPx()
        drawCircle(color = Color.White, radius = midR, center = mid)
        drawCircle(
            color = StatusDueRed,
            radius = midR,
            center = mid,
            style = Stroke(width = 2.dp.toPx())
        )
        // Length badge
        val lenMeters = hypot(wall.endX - wall.startX, wall.endY - wall.startY) / 100f
        val dimText = String.format(Locale.US, "%.2f m", lenMeters)
        val dimLayout = textMeasurer.measure(
            text = dimText,
            style = TextStyle(
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        )
        val pillW = dimLayout.size.width + 12.dp.toPx()
        val pillH = dimLayout.size.height + 6.dp.toPx()
        val dx = p2.x - p1.x
        val dy = p2.y - p1.y
        val len = hypot(dx, dy).coerceAtLeast(1f)
        val nx = -dy / len
        val ny = dx / len
        val pillCenter = Offset(mid.x + nx * 22.dp.toPx(), mid.y + ny * 22.dp.toPx())
        val pillTopLeft = Offset(pillCenter.x - pillW * 0.5f, pillCenter.y - pillH * 0.5f)
        drawRoundRect(
            color = StatusDueRed.copy(alpha = 0.94f),
            topLeft = pillTopLeft,
            size = Size(pillW, pillH),
            cornerRadius = CornerRadius(pillH * 0.5f, pillH * 0.5f)
        )
        drawText(
            textLayoutResult = dimLayout,
            topLeft = Offset(pillTopLeft.x + 6.dp.toPx(), pillTopLeft.y + 3.dp.toPx())
        )
    }

    // Layered passes across all solid walls so wall corners & T-junctions join seamlessly
    // Pass 1a: Wide soft ambient wall height shadow
    solidWalls.forEach { wall ->
        val (p1, p2) = wall.screenEndpoints()
        val w = wall.wallPxWidth()
        val shift = Offset(3.8f * worldScale, 5.2f * worldScale)
        drawLine(
            color = Color(0xFF1A221E).copy(alpha = 0.09f),
            start = p1 + shift,
            end = p2 + shift,
            strokeWidth = w + 4.5f * worldScale,
            cap = StrokeCap.Square
        )
    }

    // Pass 1b: Crisp wall floor-contact shadow
    solidWalls.forEach { wall ->
        val (p1, p2) = wall.screenEndpoints()
        val w = wall.wallPxWidth()
        val shift = Offset(1.8f * worldScale, 2.6f * worldScale)
        drawLine(
            color = Color(0xFF1A221E).copy(alpha = 0.22f),
            start = p1 + shift,
            end = p2 + shift,
            strokeWidth = w + 1.4f * worldScale,
            cap = StrokeCap.Square
        )
    }

    // Pass 2: Deep architectural masonry / exterior casing edge
    solidWalls.forEach { wall ->
        val (p1, p2) = wall.screenEndpoints()
        val w = wall.wallPxWidth()
        val isSel = wall.id == selectedWallId
        drawLine(
            color = if (isSel) StatusDueRed else Color(0xFF2B3630),
            start = p1,
            end = p2,
            strokeWidth = w,
            cap = StrokeCap.Square
        )
    }

    // Pass 3: Architectural recessed inner plaster/mortar channel
    solidWalls.forEach { wall ->
        val (p1, p2) = wall.screenEndpoints()
        val w = wall.wallPxWidth()
        val isSel = wall.id == selectedWallId
        drawLine(
            color = if (isSel) Color(0xFFFFD8D6) else Color(0xFFD5D2C7),
            start = p1,
            end = p2,
            strokeWidth = (w * 0.66f).coerceAtLeast(3.0f),
            cap = StrokeCap.Square
        )
        drawLine(
            color = if (isSel) Color(0xFFFFECEA) else Color(0xFFEBE8E0),
            start = p1,
            end = p2,
            strokeWidth = (w * 0.50f).coerceAtLeast(2.2f),
            cap = StrokeCap.Square
        )
    }

    // Pass 4: Crisp top architectural plaster specular highlight ridge
    solidWalls.forEach { wall ->
        val (p1, p2) = wall.screenEndpoints()
        val w = wall.wallPxWidth()
        val isSel = wall.id == selectedWallId
        if (!isSel) {
            val shift = Offset(-0.6f * worldScale, -0.6f * worldScale)
            drawLine(
                color = Color(0xFFFAF9F5),
                start = p1 + shift,
                end = p2 + shift,
                strokeWidth = (w * 0.16f).coerceAtLeast(1f),
                cap = StrokeCap.Square
            )
        }
    }

    // Pass 5: Selection halo & handles on selected solid wall
    solidWalls.firstOrNull { it.id == selectedWallId }?.let { wall ->
        val (p1, p2) = wall.screenEndpoints()
        val w = wall.wallPxWidth()
        drawLine(
            color = StatusDueRed.copy(alpha = 0.30f),
            start = p1,
            end = p2,
            strokeWidth = w + 10f * worldScale,
            cap = StrokeCap.Round
        )
        drawSelectedWallHandlesAndLength(wall, p1, p2)
    }

    // Pass 6: High-Definition Warm Wooden 2x2 Double-Sash Casement Windows
    windowWalls.forEach { wall ->
        val (p1, p2) = wall.screenEndpoints()
        val isSel = wall.id == selectedWallId
        val dx = p2.x - p1.x
        val dy = p2.y - p1.y
        val lengthPx = hypot(dx, dy).coerceAtLeast(18f * worldScale)
        val mid = Offset((p1.x + p2.x) * 0.5f, (p1.y + p2.y) * 0.5f)
        val angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()

        val outerLen = lengthPx
        val outerThick = (wall.wallPxWidth() * 1.22f).coerceAtLeast(9.5f)
        val frameCorner = CornerRadius(1.8f * worldScale, 1.8f * worldScale)

        val sillInset = (2.6f * worldScale).coerceAtLeast(1.5f)
        val innerLen = (outerLen - sillInset * 2f).coerceAtLeast(8f)
        val innerLeft = -innerLen * 0.5f
        val glassH = (outerThick * 0.46f).coerceAtLeast(3.4f)

        val woodDark = if (isSel) StatusDueRed else Color(0xFF7D451B)
        val woodMid = if (isSel) Color(0xFFFFB2AE) else Color(0xFFB56E33)
        val woodLight = if (isSel) Color(0xFFFFD8D6) else Color(0xFFD99453)
        val woodHighlight = if (isSel) Color(0xFFFFECEA) else Color(0xFFEBB276)

        withTransform({
            translate(left = mid.x, top = mid.y)
            rotate(degrees = angleDeg, pivot = Offset.Zero)
        }) {
            val left = -outerLen * 0.5f
            val top = -outerThick * 0.5f

            if (isSel) {
                drawRoundRect(
                    color = StatusDueRed.copy(alpha = 0.32f),
                    topLeft = Offset(left - 4f * worldScale, top - 4f * worldScale),
                    size = Size(outerLen + 8f * worldScale, outerThick + 8f * worldScale),
                    cornerRadius = frameCorner
                )
            }

            // Deep HD timber frame & sill drop shadows
            drawRoundRect(
                color = Color(0xFF1A221E).copy(alpha = 0.11f),
                topLeft = Offset(left + 2.5f * worldScale, top + 4.0f * worldScale),
                size = Size(outerLen + 1f * worldScale, outerThick + 1f * worldScale),
                cornerRadius = frameCorner
            )
            drawRoundRect(
                color = Color(0xFF1A221E).copy(alpha = 0.22f),
                topLeft = Offset(left + 1.2f * worldScale, top + 2.0f * worldScale),
                size = Size(outerLen, outerThick),
                cornerRadius = frameCorner
            )

            // Outer solid honey-teak timber casing
            drawRoundRect(
                color = woodDark,
                topLeft = Offset(left, top),
                size = Size(outerLen, outerThick),
                cornerRadius = frameCorner
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(woodLight, woodMid, woodDark),
                    startY = top + 0.8f * worldScale,
                    endY = top + outerThick - 0.8f * worldScale
                ),
                topLeft = Offset(left + 0.8f * worldScale, top + 0.8f * worldScale),
                size = Size((outerLen - 1.6f * worldScale).coerceAtLeast(4f), (outerThick - 1.6f * worldScale).coerceAtLeast(3f)),
                cornerRadius = frameCorner
            )

            // Beveled inner wooden sill plate & warm grain highlight
            val sillTop = top + sillInset * 0.68f
            val sillH = (outerThick - sillInset * 1.36f).coerceAtLeast(3.2f)
            drawRect(
                color = woodLight,
                topLeft = Offset(innerLeft, sillTop),
                size = Size(innerLen, sillH)
            )
            drawLine(
                color = woodHighlight.copy(alpha = 0.80f),
                start = Offset(innerLeft, sillTop),
                end = Offset(innerLeft + innerLen, sillTop),
                strokeWidth = (0.9f * worldScale).coerceAtLeast(0.5f)
            )

            // Left & Right double-sash glazing openings (mirroring the 2x2 wooden casement window)
            val centerStileW = (4.6f * worldScale).coerceAtLeast(2.6f)
            val outerStileW = (2.8f * worldScale).coerceAtLeast(1.5f)
            val halfInner = innerLen * 0.5f
            val sashGlassW = (halfInner - outerStileW - centerStileW * 0.5f).coerceAtLeast(2f)
            val sashBoxes = listOf(
                innerLeft + outerStileW to sashGlassW,
                centerStileW * 0.5f to sashGlassW
            )

            sashBoxes.forEach { (sx, sw) ->
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF83B8C7),
                            Color(0xFFE2F5FA),
                            Color(0xFFBCE5EF),
                            Color(0xFF7BB0BE)
                        ),
                        startY = -glassH * 0.5f,
                        endY = glassH * 0.5f
                    ),
                    topLeft = Offset(sx, -glassH * 0.5f),
                    size = Size(sw, glassH)
                )
                // Dark wood sash rabbet border around each sash glass
                drawRect(
                    color = woodDark.copy(alpha = 0.78f),
                    topLeft = Offset(sx, -glassH * 0.5f),
                    size = Size(sw, glassH),
                    style = Stroke(width = (0.95f * worldScale).coerceAtLeast(0.5f))
                )
                // Horizontal wooden muntin crossbar dividing upper & lower glass rows inside each sash
                drawLine(
                    color = woodMid,
                    start = Offset(sx, 0f),
                    end = Offset(sx + sw, 0f),
                    strokeWidth = (1.5f * worldScale).coerceAtLeast(0.8f)
                )
                drawLine(
                    color = woodHighlight.copy(alpha = 0.75f),
                    start = Offset(sx, -0.45f * worldScale),
                    end = Offset(sx + sw, -0.45f * worldScale),
                    strokeWidth = (0.6f * worldScale).coerceAtLeast(0.4f)
                )
                // Subtle diagonal sky reflection in upper and lower pane halves
                drawLine(
                    color = Color.White.copy(alpha = 0.72f),
                    start = Offset(sx + sw * 0.16f, -glassH * 0.36f),
                    end = Offset(sx + sw * 0.48f, -glassH * 0.12f),
                    strokeWidth = (0.95f * worldScale).coerceAtLeast(0.55f),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.45f),
                    start = Offset(sx + sw * 0.52f, glassH * 0.12f),
                    end = Offset(sx + sw * 0.84f, glassH * 0.36f),
                    strokeWidth = (0.8f * worldScale).coerceAtLeast(0.5f),
                    cap = StrokeCap.Round
                )
            }

            // Central wooden double meeting stile (split seam showing left & right casements)
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(woodMid, woodLight, woodMid),
                    startX = -centerStileW * 0.5f,
                    endX = centerStileW * 0.5f
                ),
                topLeft = Offset(-centerStileW * 0.5f, top + 0.7f * worldScale),
                size = Size(centerStileW, outerThick - 1.4f * worldScale)
            )
            // Fine vertical center join line between left & right wooden sashes
            drawLine(
                color = woodDark.copy(alpha = 0.85f),
                start = Offset(0f, top + 0.9f * worldScale),
                end = Offset(0f, top + outerThick - 0.9f * worldScale),
                strokeWidth = (0.85f * worldScale).coerceAtLeast(0.5f)
            )
        }

        if (isSel) {
            drawSelectedWallHandlesAndLength(wall, p1, p2)
        }
    }
}

private fun distancePointToSegment(
    px: Float,
    py: Float,
    ax: Float,
    ay: Float,
    bx: Float,
    by: Float
): Float {
    val dx = bx - ax
    val dy = by - ay
    val lenSq = dx * dx + dy * dy
    if (lenSq <= 0.0001f) return hypot(px - ax, py - ay)
    val t = (((px - ax) * dx + (py - ay) * dy) / lenSq).coerceIn(0f, 1f)
    val projX = ax + t * dx
    val projY = ay + t * dy
    return hypot(px - projX, py - projY)
}

private fun DrawScope.drawSunCompassOverlay(
    solar: SolarPosition,
    northScreenDeg: Float,
    sunAzimuthScreenDeg: Float,
    center: Offset,
    radius: Float,
    textMeasurer: TextMeasurer,
    inkColor: Color
) {
    drawCircle(
        color = Color.White.copy(alpha = 0.88f),
        radius = radius,
        center = center
    )
    drawCircle(
        color = inkColor.copy(alpha = 0.25f),
        radius = radius,
        center = center,
        style = Stroke(width = 1.5.dp.toPx())
    )

    // North marker rotated by house direction + layout rotation
    val nRad = Math.toRadians(northScreenDeg.toDouble())
    val nDist = radius * 0.66f
    val nCenter = Offset(
        center.x + (sin(nRad) * nDist).toFloat(),
        center.y - (cos(nRad) * nDist).toFloat()
    )
    val nText = textMeasurer.measure(
        "N",
        style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = ForestPrimary)
    )
    drawText(
        nText,
        topLeft = Offset(nCenter.x - nText.size.width / 2f, nCenter.y - nText.size.height / 2f)
    )

    // Sun dot on compass rim (only during daylight)
    if (solar.isDaylight) {
        val azRad = Math.toRadians(sunAzimuthScreenDeg.toDouble())
        val sunX = center.x + (sin(azRad) * (radius * 0.72)).toFloat()
        val sunY = center.y - (cos(azRad) * (radius * 0.72)).toFloat()
        drawLine(
            color = Color(0xFFE5A93B),
            start = center,
            end = Offset(sunX, sunY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = Color(0xFFE5A93B),
            radius = 5.dp.toPx(),
            center = Offset(sunX, sunY)
        )
    }
}
