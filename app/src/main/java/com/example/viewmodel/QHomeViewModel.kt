package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.LeafHealthAiRepository
import com.example.ai.PlantHealthAiRepository
import com.example.ai.PlantHealthDiagnosis
import com.example.data.local.PreferencesRepository
import com.example.data.local.QHomeDatabase
import com.example.data.local.QHomeRepository
import com.example.data.local.StudioPreferences
import com.example.data.model.DEFAULT_FLOOR_PLAN_ID
import com.example.data.model.FloorPlanEntity
import com.example.data.model.FloorStyle
import com.example.data.model.PlantCatalog
import com.example.data.model.PotEntity
import com.example.data.model.PotLifecycleStage
import com.example.data.model.PotScheduleEntity
import com.example.data.model.PotShape
import com.example.data.model.QatarSoilType
import com.example.data.model.RoomZoneEntity
import com.example.data.model.TreatmentCategory
import com.example.data.model.TreatmentEntity
import com.example.data.model.TreatmentLogEntity
import com.example.BuildConfig
import com.example.data.local.DEFAULT_GITHUB_REPO
import com.example.data.model.WallSegmentEntity
import com.example.data.remote.ApkDownloadState
import com.example.data.remote.ApkUpdateDownloader
import com.example.data.remote.GitHubReleaseInfo
import com.example.data.remote.GitHubUpdateRepository
import com.example.data.remote.WeatherForecastSummary
import com.example.data.remote.WeatherRepository
import com.example.domain.PotStatusSummary
import com.example.domain.PotWaterStatus
import com.example.domain.ReportExporter
import com.example.domain.SolarPosition
import com.example.domain.StatusCalculator
import com.example.domain.SunCalculator
import com.example.domain.SunlightAnalysis
import com.example.domain.WateringCalculator
import com.example.notifications.AppUpdateWorker
import com.example.notifications.TreatmentReminderWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.UUID

enum class FloorPlanMode(val label: String) {
    SELECT_POTS("Pots"),
    DRAW_WALLS("Walls"),
    ADD_ROOM("Rooms"),
    FLOORING("Floor"),
    DRAW_WINDOWS("Windows"),
    BATCH_SELECT("Batch"),
    DELETE_ELEMENT("Erase")
}

sealed interface WeatherUiState {
    data object Loading : WeatherUiState
    data class Success(val forecast: WeatherForecastSummary) : WeatherUiState
    data class Error(val message: String) : WeatherUiState
}

sealed interface AiDiagnosticUiState {
    data object Idle : AiDiagnosticUiState
    data object Analyzing : AiDiagnosticUiState
    data class Success(val diagnosis: PlantHealthDiagnosis) : AiDiagnosticUiState
    data class Error(val message: String) : AiDiagnosticUiState
}

sealed interface AppUpdateUiState {
    data object Idle : AppUpdateUiState
    data object Checking : AppUpdateUiState
    data class UpToDate(val repoSlug: String, val checkedVersion: String) : AppUpdateUiState
    data class UpdateAvailable(val release: GitHubReleaseInfo) : AppUpdateUiState
    data class Error(val message: String) : AppUpdateUiState
}

data class SunTimeState(
    val useLiveClock: Boolean = true,
    val hourDecimal: Double = 11.5,
    val month: Int = Calendar.getInstance().get(Calendar.MONTH) + 1,
    val dayOfMonth: Int = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
)

private fun initialLiveSolarState(): Pair<SunTimeState, SolarPosition> {
    val live = SunCalculator.resolveLiveTimeForLocation(25.4197, 51.4547, "Umm Ebairiya, Qatar")
    val st = SunTimeState(
        useLiveClock = true,
        hourDecimal = live.hourDecimal,
        month = live.month,
        dayOfMonth = live.dayOfMonth
    )
    val solar = SunCalculator.computeSolarPosition(
        latitudeDeg = 25.4197,
        longitudeDeg = 51.4547,
        month = live.month,
        dayOfMonth = live.dayOfMonth,
        hourDecimal = live.hourDecimal,
        utcOffsetHours = live.utcOffsetHours
    )
    return st to solar
}

data class FloorPlanUiState(
    val floorPlans: List<FloorPlanEntity> = emptyList(),
    val activeFloorPlanId: String = DEFAULT_FLOOR_PLAN_ID,
    val activeTraceImageUri: String? = null,
    val rooms: List<RoomZoneEntity> = emptyList(),
    val walls: List<WallSegmentEntity> = emptyList(),
    val pots: List<PotEntity> = emptyList(),
    val allPots: List<PotEntity> = emptyList(),
    val potStatuses: Map<String, PotStatusSummary> = emptyMap(),
    val potWaterStatuses: Map<String, PotWaterStatus> = emptyMap(),
    val weatherForecast: WeatherForecastSummary? = null,
    val treatments: List<TreatmentEntity> = emptyList(),
    val schedules: List<PotScheduleEntity> = emptyList(),
    val logs: List<TreatmentLogEntity> = emptyList(),
    val preferences: StudioPreferences = StudioPreferences(),
    val mode: FloorPlanMode = FloorPlanMode.SELECT_POTS,
    val activeFloorStyle: FloorStyle = FloorStyle.TILE,
    val selectedPotId: String? = null,
    val selectedWallId: String? = null,
    val selectedRoomId: String? = null,
    val selectedBatchPotIds: Set<String> = emptySet(),
    val isLeftHistoryOpen: Boolean = false,
    val isLightMeterOpen: Boolean = false,
    val meterSpotX: Float = 360f,
    val meterSpotY: Float = 520f,
    val sunTime: SunTimeState = initialLiveSolarState().first,
    val solarPosition: SolarPosition = initialLiveSolarState().second,
    val sunlightAnalysis: SunlightAnalysis? = null,
    val sensorLux: Float? = null,
    val hasHardwareLightSensor: Boolean = false
) {
    val activeFloorPlan: FloorPlanEntity?
        get() = floorPlans.firstOrNull { it.id == activeFloorPlanId } ?: floorPlans.firstOrNull()
}

class QHomeViewModel(application: Application) : AndroidViewModel(application), SensorEventListener {
    private val db = QHomeDatabase.getInstance(application)
    private val repo = QHomeRepository(db.qHomeDao())
    private val prefsRepo = PreferencesRepository(application)
    private val weatherRepo = WeatherRepository()
    private val aiRepo: LeafHealthAiRepository = PlantHealthAiRepository(application)
    private val gitHubUpdateRepo = GitHubUpdateRepository()
    private val apkDownloader = ApkUpdateDownloader(application)
    val apkDownloadState: StateFlow<ApkDownloadState> = apkDownloader.state
    private val sessionAutoDownloadSkippedTags = mutableSetOf<String>()

    private val sensorManager = application.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val lightSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

    private val _mode = MutableStateFlow(FloorPlanMode.SELECT_POTS)
    private val _activeFloorStyle = MutableStateFlow(FloorStyle.TILE)
    private val _selectedPotId = MutableStateFlow<String?>(null)
    private val _selectedWallId = MutableStateFlow<String?>(null)
    private val _selectedRoomId = MutableStateFlow<String?>(null)
    private val _selectedBatchIds = MutableStateFlow<Set<String>>(emptySet())
    private val _isLeftHistoryOpen = MutableStateFlow(false)
    private val _isLightMeterOpen = MutableStateFlow(false)
    private val _meterSpot = MutableStateFlow(360f to 520f)
    private val _sunTime = MutableStateFlow(SunTimeState())
    private val _liveClockTick = MutableStateFlow(System.currentTimeMillis())
    private val _sensorLux = MutableStateFlow<Float?>(null)
    private val _meterSpeciesId = MutableStateFlow<String?>(null)

    private val _weatherState = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
    val weatherState: StateFlow<WeatherUiState> = _weatherState.asStateFlow()

    private val _aiState = MutableStateFlow<AiDiagnosticUiState>(AiDiagnosticUiState.Idle)
    val aiState: StateFlow<AiDiagnosticUiState> = _aiState.asStateFlow()

    private val _appUpdateState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
    val appUpdateState: StateFlow<AppUpdateUiState> = _appUpdateState.asStateFlow()

    private val _showUpdateAvailableDialog = MutableStateFlow(false)
    val showUpdateAvailableDialog: StateFlow<Boolean> = _showUpdateAvailableDialog.asStateFlow()

    private val _selectedGuideSpeciesId = MutableStateFlow(PlantCatalog.species.first().id)
    val selectedGuideSpeciesId: StateFlow<String> = _selectedGuideSpeciesId.asStateFlow()

    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()

    private data class InteractionBundle(
        val mode: FloorPlanMode,
        val activeFloorStyle: FloorStyle,
        val selectedPotId: String?,
        val selectedWallId: String?,
        val selectedRoomId: String?,
        val batchIds: Set<String>,
        val isLeftOpen: Boolean,
        val isMeterOpen: Boolean,
        val meterSpot: Pair<Float, Float>,
        val sunTime: SunTimeState,
        val sensorLux: Float?,
        val meterSpeciesId: String?
    )

    private val interactionFlow = combine(
        _mode,
        _activeFloorStyle,
        _selectedPotId,
        _selectedWallId,
        _selectedRoomId,
        _selectedBatchIds,
        _isLeftHistoryOpen,
        _isLightMeterOpen,
        _meterSpot,
        _sunTime,
        _sensorLux,
        _meterSpeciesId
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        InteractionBundle(
            mode = values[0] as FloorPlanMode,
            activeFloorStyle = values[1] as FloorStyle,
            selectedPotId = values[2] as String?,
            selectedWallId = values[3] as String?,
            selectedRoomId = values[4] as String?,
            batchIds = values[5] as Set<String>,
            isLeftOpen = values[6] as Boolean,
            isMeterOpen = values[7] as Boolean,
            meterSpot = values[8] as Pair<Float, Float>,
            sunTime = values[9] as SunTimeState,
            sensorLux = values[10] as Float?,
            meterSpeciesId = values[11] as String?
        )
    }

    private data class DataBundle(
        val floorPlans: List<FloorPlanEntity>,
        val rooms: List<RoomZoneEntity>,
        val walls: List<WallSegmentEntity>,
        val pots: List<PotEntity>,
        val treatments: List<TreatmentEntity>,
        val schedules: List<PotScheduleEntity>,
        val logs: List<TreatmentLogEntity>,
        val prefs: StudioPreferences
    )

    private val dataFlow = combine(
        repo.floorPlans,
        repo.rooms,
        repo.walls,
        repo.pots,
        repo.treatments,
        repo.schedules,
        repo.logs,
        prefsRepo.preferences
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        DataBundle(
            floorPlans = values[0] as List<FloorPlanEntity>,
            rooms = values[1] as List<RoomZoneEntity>,
            walls = values[2] as List<WallSegmentEntity>,
            pots = values[3] as List<PotEntity>,
            treatments = values[4] as List<TreatmentEntity>,
            schedules = values[5] as List<PotScheduleEntity>,
            logs = values[6] as List<TreatmentLogEntity>,
            prefs = values[7] as StudioPreferences
        )
    }

    val floorPlanState: StateFlow<FloorPlanUiState> = combine(
        dataFlow,
        interactionFlow,
        _weatherState,
        _liveClockTick
    ) { data, ui, weatherUi, liveTick ->
        val now = System.currentTimeMillis()
        val liveLocTime = if (ui.sunTime.useLiveClock) {
            SunCalculator.resolveLiveTimeForLocation(
                latitudeDeg = data.prefs.latitude,
                longitudeDeg = data.prefs.longitude,
                locationLabel = data.prefs.locationLabel,
                nowMillis = liveTick
            )
        } else null

        val effectiveTime = if (liveLocTime != null) {
            ui.sunTime.copy(
                hourDecimal = liveLocTime.hourDecimal,
                month = liveLocTime.month,
                dayOfMonth = liveLocTime.dayOfMonth
            )
        } else {
            ui.sunTime
        }

        val solar = SunCalculator.computeSolarPosition(
            latitudeDeg = data.prefs.latitude,
            longitudeDeg = data.prefs.longitude,
            month = effectiveTime.month,
            dayOfMonth = effectiveTime.dayOfMonth,
            hourDecimal = effectiveTime.hourDecimal,
            northOffsetDeg = data.prefs.houseNorthOffsetDeg.toDouble(),
            utcOffsetHours = liveLocTime?.utcOffsetHours
        )

        val activePlan = data.floorPlans.firstOrNull { it.id == data.prefs.activeFloorPlanId }
            ?: data.floorPlans.firstOrNull()
        val activePlanId = activePlan?.id ?: data.prefs.activeFloorPlanId
        val activeRooms = data.rooms.filter { it.floorPlanId == activePlanId }
        val activeWalls = data.walls.filter { it.floorPlanId == activePlanId }
        val activePots = data.pots.filter { it.floorPlanId == activePlanId }

        val forecast = (weatherUi as? WeatherUiState.Success)?.forecast

        val statusMap = data.pots.associate { pot ->
            pot.id to StatusCalculator.evaluatePot(
                pot = pot,
                schedulesForPot = data.schedules.filter { it.potId == pot.id },
                nowMillis = now
            )
        }

        val waterMap = buildMap<String, PotWaterStatus> {
            data.pots.forEach { pot ->
                WateringCalculator.evaluatePotWatering(
                    pot = pot,
                    weather = forecast,
                    month = effectiveTime.month,
                    nowMillis = now
                )?.let { put(pot.id, it) }
            }
        }

        val selectedPot = activePots.firstOrNull { it.id == ui.selectedPotId }
        val analysis = if (ui.isMeterOpen) {
            val targetX = selectedPot?.posX ?: ui.meterSpot.first
            val targetY = selectedPot?.posY ?: ui.meterSpot.second
            SunCalculator.analyzeSpot(
                x = targetX,
                y = targetY,
                selectedPot = selectedPot,
                rooms = activeRooms,
                walls = activeWalls,
                latitudeDeg = data.prefs.latitude,
                longitudeDeg = data.prefs.longitude,
                month = effectiveTime.month,
                dayOfMonth = effectiveTime.dayOfMonth,
                hourDecimal = effectiveTime.hourDecimal,
                sensorLux = ui.sensorLux,
                northOffsetDeg = data.prefs.houseNorthOffsetDeg.toDouble(),
                utcOffsetHours = liveLocTime?.utcOffsetHours,
                fallbackSpeciesId = ui.meterSpeciesId
            )
        } else null

        val resolvedTraceUri = activePlan?.traceImageUri ?: if (activePlanId == DEFAULT_FLOOR_PLAN_ID) {
            data.prefs.floorPlanImageUri
        } else null

        FloorPlanUiState(
            floorPlans = data.floorPlans,
            activeFloorPlanId = activePlanId,
            activeTraceImageUri = resolvedTraceUri,
            rooms = activeRooms,
            walls = activeWalls,
            pots = activePots,
            allPots = data.pots,
            potStatuses = statusMap,
            potWaterStatuses = waterMap,
            weatherForecast = forecast,
            treatments = data.treatments,
            schedules = data.schedules,
            logs = data.logs,
            preferences = data.prefs,
            mode = ui.mode,
            activeFloorStyle = ui.activeFloorStyle,
            selectedPotId = selectedPot?.id,
            selectedWallId = ui.selectedWallId,
            selectedRoomId = ui.selectedRoomId,
            selectedBatchPotIds = ui.batchIds,
            isLeftHistoryOpen = ui.isLeftOpen && selectedPot != null,
            isLightMeterOpen = ui.isMeterOpen,
            meterSpotX = selectedPot?.posX ?: ui.meterSpot.first,
            meterSpotY = selectedPot?.posY ?: ui.meterSpot.second,
            sunTime = effectiveTime,
            solarPosition = solar,
            sunlightAnalysis = analysis,
            sensorLux = ui.sensorLux,
            hasHardwareLightSensor = lightSensor != null
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = FloorPlanUiState(hasHardwareLightSensor = lightSensor != null)
    )

    init {
        viewModelScope.launch {
            repo.initializeIfNeeded()
            TreatmentReminderWorker.schedulePeriodicChecks(getApplication())
            val initialPrefs = prefsRepo.preferences.first()
            if (initialPrefs.autoUpdateEnabled) {
                AppUpdateWorker.schedulePeriodicChecks(getApplication())
            } else {
                AppUpdateWorker.cancelPeriodicChecks(getApplication())
            }
            refreshWeather(initialPrefs.latitude, initialPrefs.longitude)
            if (initialPrefs.autoUpdateEnabled && initialPrefs.githubRepo.isNotBlank()) {
                checkForGitHubUpdates(repoOverride = initialPrefs.githubRepo, silentOnError = true)
            }
        }
        viewModelScope.launch {
            while (isActive) {
                delay(30_000L)
                _liveClockTick.value = System.currentTimeMillis()
            }
        }
    }

    fun refreshLiveSunTime() {
        _liveClockTick.value = System.currentTimeMillis()
    }

    fun clearBannerMessage() {
        _statusBannerMessage.value = null
    }

    fun setBannerMessage(msg: String) {
        _statusBannerMessage.value = msg
    }

    fun setMode(mode: FloorPlanMode) {
        _mode.value = mode
        _selectedWallId.value = null
        _selectedRoomId.value = null
        if (mode != FloorPlanMode.BATCH_SELECT) {
            _selectedBatchIds.value = emptySet()
        }
        if (mode != FloorPlanMode.SELECT_POTS) {
            _isLeftHistoryOpen.value = false
        }
    }

    fun cancelActiveToolOrSelection() {
        _selectedWallId.value = null
        _selectedRoomId.value = null
        _selectedBatchIds.value = emptySet()
        if (_mode.value != FloorPlanMode.SELECT_POTS) {
            _mode.value = FloorPlanMode.SELECT_POTS
        }
    }

    fun selectPot(potId: String?, openHistoryIfPlantedOrAny: Boolean = true) {
        if (_mode.value == FloorPlanMode.BATCH_SELECT && potId != null) {
            toggleBatchPot(potId)
            return
        }
        _selectedWallId.value = null
        _selectedRoomId.value = null
        _selectedPotId.value = potId
        if (potId != null && openHistoryIfPlantedOrAny) {
            _isLeftHistoryOpen.value = true
            val pot = floorPlanState.value.pots.firstOrNull { it.id == potId }
            if (pot != null) {
                _meterSpot.value = pot.posX to pot.posY
            }
        } else if (potId == null) {
            _isLeftHistoryOpen.value = false
        }
    }

    fun selectOrDeleteWall(wallId: String?) {
        _selectedRoomId.value = null
        _selectedPotId.value = null
        _isLeftHistoryOpen.value = false
        if (wallId != null && _mode.value == FloorPlanMode.DELETE_ELEMENT) {
            deleteWall(wallId)
        } else {
            _selectedWallId.value = wallId
        }
    }

    fun setActiveFloorStyle(style: FloorStyle) {
        _activeFloorStyle.value = style
    }

    fun selectOrDeleteRoom(roomId: String?) {
        _selectedWallId.value = null
        _selectedPotId.value = null
        _isLeftHistoryOpen.value = false
        when {
            roomId != null && _mode.value == FloorPlanMode.DELETE_ELEMENT -> deleteRoom(roomId)
            roomId != null && _mode.value == FloorPlanMode.FLOORING -> {
                updateRoomFloorStyle(roomId, _activeFloorStyle.value)
                _selectedRoomId.value = roomId
            }
            else -> _selectedRoomId.value = roomId
        }
    }

    fun closeLeftHistory() {
        _isLeftHistoryOpen.value = false
    }

    fun toggleBatchPot(potId: String) {
        val current = _selectedBatchIds.value
        _selectedBatchIds.value = if (potId in current) current - potId else current + potId
    }

    fun clearBatchSelection() {
        _selectedBatchIds.value = emptySet()
    }

    fun openLightMeter(open: Boolean) {
        _isLightMeterOpen.value = open
        if (open) {
            _sensorLux.value = null
            if (lightSensor != null) {
                sensorManager?.unregisterListener(this)
                sensorManager?.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_UI)
            }
        } else {
            _meterSpeciesId.value = null
            sensorManager?.unregisterListener(this)
        }
    }

    fun startLightMeterForPot(potId: String?, speciesIdOverride: String? = null) {
        val pot = potId?.let { id -> floorPlanState.value.allPots.firstOrNull { it.id == id } }
        if (pot != null && pot.floorPlanId != floorPlanState.value.activeFloorPlanId) {
            viewModelScope.launch { prefsRepo.setActiveFloorPlanId(pot.floorPlanId) }
        }
        _mode.value = FloorPlanMode.SELECT_POTS
        _selectedWallId.value = null
        _selectedRoomId.value = null
        _isLeftHistoryOpen.value = false
        _selectedPotId.value = pot?.id
        if (pot != null) {
            _meterSpot.value = pot.posX to pot.posY
        }
        _meterSpeciesId.value = pot?.speciesId ?: speciesIdOverride
        openLightMeter(true)
    }

    fun setLightSensorActive(active: Boolean) {
        if (active && _isLightMeterOpen.value && lightSensor != null) {
            sensorManager?.unregisterListener(this)
            sensorManager?.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            sensorManager?.unregisterListener(this)
        }
    }

    fun setMeterSpot(x: Float, y: Float) {
        _meterSpot.value = x.coerceIn(20f, 980f) to y.coerceIn(20f, 1080f)
    }

    fun updateSunTime(useLive: Boolean? = null, hourDecimal: Double? = null, month: Int? = null) {
        val current = _sunTime.value
        val nextUseLive = useLive ?: current.useLiveClock
        if (nextUseLive) {
            _liveClockTick.value = System.currentTimeMillis()
        }
        val nextHour = if (useLive == false && current.useLiveClock && hourDecimal == null) {
            floorPlanState.value.sunTime.hourDecimal
        } else {
            hourDecimal ?: current.hourDecimal
        }
        val nextMonth = if (useLive == false && current.useLiveClock && month == null) {
            floorPlanState.value.sunTime.month
        } else {
            month ?: current.month
        }
        _sunTime.value = current.copy(
            useLiveClock = nextUseLive,
            hourDecimal = nextHour,
            month = nextMonth
        )
    }

    fun moveAndTransformPot(potId: String, posX: Float, posY: Float, scale: Float, rotationDeg: Float) {
        val state = floorPlanState.value
        val pot = state.pots.firstOrNull { it.id == potId } ?: return
        if (pot.isPositionLocked) return
        val clampedX = posX.coerceIn(24f, 976f)
        val clampedY = posY.coerceIn(24f, 1076f)
        val room = state.rooms.firstOrNull { r ->
            clampedX >= r.x && clampedX <= r.x + r.width && clampedY >= r.y && clampedY <= r.y + r.height
        }
        viewModelScope.launch {
            repo.updatePotTransform(
                pot = pot,
                posX = clampedX,
                posY = clampedY,
                scale = scale,
                rotationDeg = rotationDeg,
                roomName = room?.name ?: "Outdoor Area",
                isOutdoor = room?.isOutdoor ?: true
            )
        }
    }

    fun togglePotPositionLock(potId: String) {
        val pot = floorPlanState.value.pots.firstOrNull { it.id == potId } ?: return
        val nextLocked = !pot.isPositionLocked
        viewModelScope.launch {
            repo.setPotPositionLocked(pot, nextLocked)
            _statusBannerMessage.value = if (nextLocked) {
                "${pot.label} locked in place — accidental movement disabled."
            } else {
                "${pot.label} unlocked — drag on map enabled."
            }
        }
    }

    fun addPot(
        label: String,
        shape: PotShape,
        stage: PotLifecycleStage,
        speciesId: String?,
        soilType: QatarSoilType? = null,
        posX: Float = 450f,
        posY: Float = 480f
    ) {
        val state = floorPlanState.value
        val room = state.rooms.firstOrNull { r ->
            posX >= r.x && posX <= r.x + r.width && posY >= r.y && posY <= r.y + r.height
        }
        val isOutdoor = room?.isOutdoor ?: (state.activeFloorPlan?.isOutdoorDefault ?: true)
        val cleanedSpecies = if (stage == PotLifecycleStage.PLANTED) (speciesId ?: "tomato") else null
        val chosenSoil = soilType ?: QatarSoilType.recommendedFor(cleanedSpecies, isOutdoor)
        val now = System.currentTimeMillis()
        val tempPot = PotEntity(
            id = UUID.randomUUID().toString(),
            label = label.ifBlank { "Terracotta Pot #${state.pots.size + 1}" },
            shapeName = shape.name,
            lifecycleStage = stage.name,
            speciesId = cleanedSpecies,
            posX = posX,
            posY = posY,
            scale = 1.0f,
            rotationDeg = 0f,
            roomName = room?.name ?: (if (isOutdoor) "Outdoor Area" else "Indoor Room"),
            isOutdoor = isOutdoor,
            createdAt = now,
            soilType = chosenSoil.name,
            floorPlanId = state.activeFloorPlanId
        )
        val initialNextWater = if (stage == PotLifecycleStage.PLANTED) {
            WateringCalculator.nextWaterTimestampAfterWatering(
                pot = tempPot,
                weather = state.weatherForecast,
                month = state.sunTime.month,
                wateredAtMillis = now
            ).first
        } else null
        val pot = tempPot.copy(
            lastWateredAtMillis = if (stage == PotLifecycleStage.PLANTED) now else null,
            nextWaterAtMillis = initialNextWater
        )
        viewModelScope.launch {
            repo.upsertPot(pot)
            if (stage == PotLifecycleStage.PLANTED && state.treatments.isNotEmpty()) {
                val defaultTreatment = state.treatments.first()
                val dueMillis = now + defaultTreatment.frequencyDays * 86_400_000L
                repo.assignSchedule(pot, defaultTreatment, dueMillis)
            }
            _selectedPotId.value = pot.id
            _isLeftHistoryOpen.value = true
            _statusBannerMessage.value = "Added ${pot.label}"
        }
    }

    fun transitionPotLifecycle(pot: PotEntity, newStage: PotLifecycleStage, speciesId: String?) {
        val state = floorPlanState.value
        val now = System.currentTimeMillis()
        val newSoil = if (newStage == PotLifecycleStage.PLANTED) {
            QatarSoilType.recommendedFor(speciesId ?: pot.speciesId, pot.isOutdoor)
        } else {
            pot.qatarSoilType
        }
        val nextWater = if (newStage == PotLifecycleStage.PLANTED) {
            val preview = pot.copy(
                lifecycleStage = newStage.name,
                speciesId = speciesId ?: pot.speciesId ?: "tomato",
                soilType = newSoil.name
            )
            WateringCalculator.nextWaterTimestampAfterWatering(
                pot = preview,
                weather = state.weatherForecast,
                month = state.sunTime.month,
                wateredAtMillis = now
            ).first
        } else null

        viewModelScope.launch {
            repo.transitionPotLifecycle(
                pot = pot,
                newStage = newStage,
                speciesId = speciesId,
                soilType = newSoil,
                initialNextWaterAtMillis = nextWater
            )
            val updated = floorPlanState.value.pots.firstOrNull { it.id == pot.id } ?: pot.copy(
                lifecycleStage = newStage.name,
                speciesId = speciesId
            )
            if (newStage == PotLifecycleStage.PLANTED) {
                val treatments = floorPlanState.value.treatments
                if (treatments.isNotEmpty() && floorPlanState.value.schedules.none { it.potId == pot.id }) {
                    val tr = treatments.first()
                    repo.assignSchedule(
                        updated,
                        tr,
                        now + tr.frequencyDays * 86_400_000L
                    )
                }
                _statusBannerMessage.value = "${pot.label} planted — Qatar watering & treatment schedules active."
            } else {
                _statusBannerMessage.value = "${pot.label} set to ${newStage.label} (schedules locked)."
            }
        }
    }

    fun waterPot(potId: String) {
        val state = floorPlanState.value
        val pot = state.pots.firstOrNull { it.id == potId } ?: return
        if (pot.stage != PotLifecycleStage.PLANTED) {
            _statusBannerMessage.value = "Locked: Plant a species in ${pot.label} before watering."
            return
        }
        val now = System.currentTimeMillis()
        val (nextWaterMillis, intervalDays) = WateringCalculator.nextWaterTimestampAfterWatering(
            pot = pot,
            weather = state.weatherForecast,
            month = state.sunTime.month,
            wateredAtMillis = now
        )
        viewModelScope.launch {
            repo.waterPot(pot, wateredAtMillis = now, nextWaterAtMillis = nextWaterMillis)
            _statusBannerMessage.value =
                "Watered ${pot.label} • Next water in $intervalDays day(s) (${pot.qatarSoilType.shortLabel})"
        }
    }

    fun updatePotSoilType(potId: String, soilType: QatarSoilType) {
        val state = floorPlanState.value
        val pot = state.pots.firstOrNull { it.id == potId } ?: return
        val updated = pot.copy(soilType = soilType.name)
        val newNext = if (pot.stage == PotLifecycleStage.PLANTED) {
            val baseTime = pot.lastWateredAtMillis ?: System.currentTimeMillis()
            WateringCalculator.nextWaterTimestampAfterWatering(
                pot = updated,
                weather = state.weatherForecast,
                month = state.sunTime.month,
                wateredAtMillis = baseTime
            ).first
        } else null
        viewModelScope.launch {
            repo.updatePotSoilType(pot, soilType, newNext)
            val waterInfo = WateringCalculator.evaluatePotWatering(
                pot = updated.copy(nextWaterAtMillis = newNext),
                weather = state.weatherForecast,
                month = state.sunTime.month
            )
            _statusBannerMessage.value = if (waterInfo != null) {
                "Soil updated to ${soilType.shortLabel} • Water every ${waterInfo.recommendedIntervalDays}d"
            } else {
                "Soil updated to ${soilType.shortLabel}"
            }
        }
    }

    fun addWall(startX: Float, startY: Float, endX: Float, endY: Float, isWindow: Boolean) {
        val snap = floorPlanState.value.preferences.snapToGrid
        val sx = if (snap) snapTo20(startX) else startX
        val sy = if (snap) snapTo20(startY) else startY
        val ex = if (snap) snapTo20(endX) else endX
        val ey = if (snap) snapTo20(endY) else endY
        val dx = ex - sx
        val dy = ey - sy
        if (dx * dx + dy * dy < 400f) return // ignore tiny taps
        val planId = floorPlanState.value.activeFloorPlanId
        viewModelScope.launch {
            repo.upsertWall(
                WallSegmentEntity(
                    startX = sx.coerceIn(20f, 980f),
                    startY = sy.coerceIn(20f, 1080f),
                    endX = ex.coerceIn(20f, 980f),
                    endY = ey.coerceIn(20f, 1080f),
                    isWindow = isWindow,
                    floorPlanId = planId
                )
            )
        }
    }

    fun undoLastWall() {
        val last = floorPlanState.value.walls.lastOrNull() ?: return
        viewModelScope.launch {
            repo.deleteWall(last.id)
            if (_selectedWallId.value == last.id) _selectedWallId.value = null
            _statusBannerMessage.value = "Removed last wall."
        }
    }

    fun deleteWall(wallId: String) {
        viewModelScope.launch {
            repo.deleteWall(wallId)
            if (_selectedWallId.value == wallId) _selectedWallId.value = null
            _statusBannerMessage.value = "Wall deleted."
        }
    }

    fun toggleWallWindow(wallId: String) {
        val wall = floorPlanState.value.walls.firstOrNull { it.id == wallId } ?: return
        viewModelScope.launch {
            repo.upsertWall(wall.copy(isWindow = !wall.isWindow))
            _statusBannerMessage.value = if (!wall.isWindow) "Converted to Window." else "Converted to Solid Wall."
        }
    }

    fun updateWallEndpoints(wallId: String, startX: Float, startY: Float, endX: Float, endY: Float) {
        val wall = floorPlanState.value.walls.firstOrNull { it.id == wallId } ?: return
        val sx = startX.coerceIn(20f, 980f)
        val sy = startY.coerceIn(20f, 1080f)
        val ex = endX.coerceIn(20f, 980f)
        val ey = endY.coerceIn(20f, 1080f)
        val dx = ex - sx
        val dy = ey - sy
        if (dx * dx + dy * dy < 400f) return // enforce minimum 20-unit segment
        viewModelScope.launch {
            repo.upsertWall(wall.copy(startX = sx, startY = sy, endX = ex, endY = ey))
        }
    }

    fun resizeWallByStep(wallId: String, deltaWorldUnits: Float) {
        val wall = floorPlanState.value.walls.firstOrNull { it.id == wallId } ?: return
        val dx = wall.endX - wall.startX
        val dy = wall.endY - wall.startY
        val len = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
        val newLen = (len + deltaWorldUnits).coerceIn(30f, 920f)
        val ux = dx / len
        val uy = dy / len
        val midX = (wall.startX + wall.endX) * 0.5f
        val midY = (wall.startY + wall.endY) * 0.5f
        val half = newLen * 0.5f
        updateWallEndpoints(
            wallId = wallId,
            startX = midX - ux * half,
            startY = midY - uy * half,
            endX = midX + ux * half,
            endY = midY + uy * half
        )
    }

    fun clearWalls() {
        viewModelScope.launch {
            repo.clearAllWalls()
            _selectedWallId.value = null
            _statusBannerMessage.value = "Cleared all walls from floor plan."
        }
    }

    fun addRoom(name: String, x: Float, y: Float, width: Float, height: Float, floorStyle: String, isOutdoor: Boolean) {
        val left = minOf(x, x + width).coerceIn(20f, 940f)
        val top = minOf(y, y + height).coerceIn(20f, 1040f)
        val w = kotlin.math.abs(width).coerceAtLeast(60f).coerceAtMost(980f - left)
        val h = kotlin.math.abs(height).coerceAtLeast(60f).coerceAtMost(1080f - top)
        val roomName = name.ifBlank { "Room ${floorPlanState.value.rooms.size + 1}" }
        val planId = floorPlanState.value.activeFloorPlanId
        val newRoom = RoomZoneEntity(
            name = roomName,
            x = left,
            y = top,
            width = w,
            height = h,
            floorStyle = floorStyle,
            isOutdoor = isOutdoor,
            floorPlanId = planId
        )
        viewModelScope.launch {
            repo.upsertRoom(newRoom)
            _selectedRoomId.value = newRoom.id
            _statusBannerMessage.value = "Added room: $roomName"
        }
    }

    fun updateRoomBounds(roomId: String, x: Float, y: Float, width: Float, height: Float) {
        val room = floorPlanState.value.rooms.firstOrNull { it.id == roomId } ?: return
        val clampedX = x.coerceIn(20f, 940f)
        val clampedY = y.coerceIn(20f, 1040f)
        val clampedW = width.coerceIn(60f, 980f - clampedX)
        val clampedH = height.coerceIn(60f, 1080f - clampedY)
        viewModelScope.launch {
            repo.upsertRoom(
                room.copy(
                    x = clampedX,
                    y = clampedY,
                    width = clampedW,
                    height = clampedH
                )
            )
        }
    }

    fun updateRoomTileScale(roomId: String, tileScale: Float) {
        val room = floorPlanState.value.rooms.firstOrNull { it.id == roomId } ?: return
        val nextScale = tileScale.coerceIn(0.45f, 2.4f)
        viewModelScope.launch {
            repo.upsertRoom(room.copy(tileScale = nextScale))
        }
    }

    fun updateRoomFloorStyle(roomId: String, style: FloorStyle) {
        val room = floorPlanState.value.rooms.firstOrNull { it.id == roomId } ?: return
        viewModelScope.launch {
            repo.upsertRoom(room.copy(floorStyle = style.name))
            _statusBannerMessage.value = "Applied ${style.displayName} floor to ${room.name}"
        }
    }

    fun addQuickFloorZone(x: Float, y: Float, width: Float, height: Float, style: FloorStyle) {
        val snap = floorPlanState.value.preferences.snapToGrid
        val rawLeft = minOf(x, x + width)
        val rawTop = minOf(y, y + height)
        val left = (if (snap) snapTo20(rawLeft) else rawLeft).coerceIn(20f, 940f)
        val top = (if (snap) snapTo20(rawTop) else rawTop).coerceIn(20f, 1040f)
        val rawW = kotlin.math.abs(width)
        val rawH = kotlin.math.abs(height)
        val w = (if (snap) snapTo20(rawW) else rawW).coerceIn(60f, 980f - left)
        val h = (if (snap) snapTo20(rawH) else rawH).coerceIn(60f, 1080f - top)
        val planId = floorPlanState.value.activeFloorPlanId
        val zoneName = style.displayName
        val newRoom = RoomZoneEntity(
            name = zoneName,
            x = left,
            y = top,
            width = w,
            height = h,
            floorStyle = style.name,
            isOutdoor = style.isOutdoorDefault,
            floorPlanId = planId
        )
        viewModelScope.launch {
            repo.upsertRoom(newRoom)
            _selectedRoomId.value = newRoom.id
            _statusBannerMessage.value = "Added $zoneName floor area — drag handles to resize"
        }
    }

    fun deleteRoom(roomId: String) {
        val roomName = floorPlanState.value.rooms.firstOrNull { it.id == roomId }?.name ?: "Room"
        viewModelScope.launch {
            repo.deleteRoom(roomId)
            if (_selectedRoomId.value == roomId) _selectedRoomId.value = null
            _statusBannerMessage.value = "Deleted room: $roomName"
        }
    }

    fun undoLastRoom() {
        val last = floorPlanState.value.rooms.lastOrNull() ?: return
        deleteRoom(last.id)
    }

    fun selectFloorPlan(planId: String) {
        _selectedPotId.value = null
        _selectedWallId.value = null
        _selectedRoomId.value = null
        _selectedBatchIds.value = emptySet()
        _isLeftHistoryOpen.value = false
        _mode.value = FloorPlanMode.SELECT_POTS
        viewModelScope.launch {
            prefsRepo.setActiveFloorPlanId(planId)
        }
    }

    fun createFloorPlan(name: String, isOutdoor: Boolean) {
        val cleanName = name.trim().ifBlank {
            if (isOutdoor) "Outdoor Garden" else "Floor ${floorPlanState.value.floorPlans.size + 1}"
        }
        val newPlanId = "plan_${UUID.randomUUID().toString().take(8)}"
        val plan = FloorPlanEntity(
            id = newPlanId,
            name = cleanName,
            isOutdoorDefault = isOutdoor
        )
        viewModelScope.launch {
            repo.upsertFloorPlan(plan)
            if (isOutdoor) {
                repo.upsertRoom(
                    RoomZoneEntity(
                        name = cleanName,
                        x = 120f,
                        y = 160f,
                        width = 760f,
                        height = 740f,
                        floorStyle = "TERRACE",
                        isOutdoor = true,
                        floorPlanId = newPlanId
                    )
                )
            }
            prefsRepo.setActiveFloorPlanId(newPlanId)
            _selectedPotId.value = null
            _selectedWallId.value = null
            _selectedRoomId.value = null
            _selectedBatchIds.value = emptySet()
            _isLeftHistoryOpen.value = false
            _mode.value = FloorPlanMode.SELECT_POTS
            _statusBannerMessage.value = "Created & switched to \"$cleanName\""
        }
    }

    fun renameFloorPlan(planId: String, newName: String) {
        val cleanName = newName.trim()
        if (cleanName.isBlank()) return
        val existing = floorPlanState.value.floorPlans.firstOrNull { it.id == planId } ?: return
        viewModelScope.launch {
            repo.updateFloorPlan(existing.copy(name = cleanName))
            _statusBannerMessage.value = "Renamed layout to \"$cleanName\""
        }
    }

    fun deleteFloorPlan(planId: String) {
        val plans = floorPlanState.value.floorPlans
        if (plans.size <= 1) {
            _statusBannerMessage.value = "Keep at least one floor plan layout."
            return
        }
        val target = plans.firstOrNull { it.id == planId } ?: return
        val fallback = plans.first { it.id != planId }
        viewModelScope.launch {
            repo.deleteFloorPlanWithContents(planId)
            if (floorPlanState.value.activeFloorPlanId == planId) {
                prefsRepo.setActiveFloorPlanId(fallback.id)
                _selectedPotId.value = null
                _selectedWallId.value = null
                _selectedRoomId.value = null
                _selectedBatchIds.value = emptySet()
                _isLeftHistoryOpen.value = false
            }
            _statusBannerMessage.value = "Deleted layout \"${target.name}\""
        }
    }

    fun setFloorPlanTraceUri(uri: String?) {
        val activePlan = floorPlanState.value.activeFloorPlan
        viewModelScope.launch {
            if (activePlan != null) {
                repo.updateFloorPlan(activePlan.copy(traceImageUri = uri))
            }
            prefsRepo.setFloorPlanImageUri(uri)
            _statusBannerMessage.value = if (uri != null) {
                "Floor plan reference loaded! Switch to Walls mode to trace your rooms."
            } else {
                "Floor plan reference cleared."
            }
        }
    }

    fun setSnapToGrid(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setSnapToGrid(enabled) }
    }

    fun setLocation(latitude: Double, longitude: Double, label: String) {
        viewModelScope.launch {
            prefsRepo.setLocation(latitude, longitude, label)
            refreshWeather(latitude, longitude)
            _statusBannerMessage.value = "Location set to $label"
        }
    }

    fun saveGithubRepoAndCheck(rawInput: String) {
        val parsed = GitHubUpdateRepository.parseOwnerRepo(rawInput)
        if (parsed == null) {
            _appUpdateState.value = AppUpdateUiState.Error(
                "Enter a valid GitHub repository like owner/repo or https://github.com/owner/repo"
            )
            return
        }
        val slug = "${parsed.first}/${parsed.second}"
        viewModelScope.launch {
            prefsRepo.setGithubRepo(slug)
            prefsRepo.setDismissedUpdateTag("")
            checkForGitHubUpdates(repoOverride = slug, silentOnError = false)
        }
    }

    fun clearGithubRepo() {
        viewModelScope.launch {
            prefsRepo.setGithubRepo(DEFAULT_GITHUB_REPO)
            prefsRepo.setDismissedUpdateTag("")
            apkDownloader.reset()
            checkForGitHubUpdates(repoOverride = DEFAULT_GITHUB_REPO, silentOnError = false)
        }
    }

    fun downloadAndInstallUpdate(release: GitHubReleaseInfo) {
        val url = release.apkDownloadUrl ?: return
        apkDownloader.startDownload(
            scope = viewModelScope,
            apkUrl = url,
            versionTag = release.latestVersionTag,
            assetName = release.apkAssetName
        )
    }

    fun installDownloadedApk() {
        val note = apkDownloader.installDownloadedApk()
        if (note != null) {
            _statusBannerMessage.value = note
        }
    }

    fun setAutoUpdateEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAutoUpdateEnabled(enabled)
            if (enabled) {
                AppUpdateWorker.schedulePeriodicChecks(getApplication())
                checkForGitHubUpdates(silentOnError = true)
            } else {
                AppUpdateWorker.cancelPeriodicChecks(getApplication())
            }
        }
    }

    fun setAutoDownloadUpdates(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAutoDownloadUpdates(enabled)
            if (enabled) {
                val available = (_appUpdateState.value as? AppUpdateUiState.UpdateAvailable)?.release
                if (available != null &&
                    !available.apkDownloadUrl.isNullOrBlank() &&
                    available.latestVersionTag !in sessionAutoDownloadSkippedTags
                ) {
                    downloadAndInstallUpdate(available)
                }
            }
        }
    }

    fun markNotificationPermissionPrompted() {
        viewModelScope.launch { prefsRepo.markNotificationPermissionPrompted() }
    }

    fun onAppForegrounded() {
        viewModelScope.launch {
            val prefs = prefsRepo.preferences.first()
            if (!prefs.autoUpdateEnabled || prefs.githubRepo.isBlank()) return@launch
            val currentState = _appUpdateState.value
            if (currentState is AppUpdateUiState.Checking) return@launch
            val elapsedMs = System.currentTimeMillis() - prefs.lastUpdateCheckAtMillis
            if (elapsedMs >= FOREGROUND_UPDATE_RECHECK_MS ||
                currentState is AppUpdateUiState.Idle ||
                currentState is AppUpdateUiState.Error
            ) {
                checkForGitHubUpdates(repoOverride = prefs.githubRepo, silentOnError = true)
            }
        }
    }

    fun handleUpdateNotificationIntent(autoDownload: Boolean) {
        checkForGitHubUpdates(silentOnError = false, forceAutoDownload = autoDownload)
    }

    fun checkForGitHubUpdates(
        repoOverride: String? = null,
        silentOnError: Boolean = false,
        forceAutoDownload: Boolean = false
    ) {
        val repoInput = repoOverride?.trim()?.takeIf { it.isNotEmpty() }
            ?: floorPlanState.value.preferences.githubRepo.ifBlank { DEFAULT_GITHUB_REPO }
        viewModelScope.launch {
            _appUpdateState.value = AppUpdateUiState.Checking
            val result = gitHubUpdateRepo.checkLatestUpdate(
                rawRepoInput = repoInput,
                currentVersionName = BuildConfig.VERSION_NAME
            )
            prefsRepo.setLastUpdateCheckAtMillis(System.currentTimeMillis())
            result.fold(
                onSuccess = { release ->
                    if (release.isNewerThanCurrent) {
                        _appUpdateState.value = AppUpdateUiState.UpdateAvailable(release)
                        val prefs = prefsRepo.preferences.first()
                        if (!silentOnError || prefs.dismissedUpdateTag != release.latestVersionTag) {
                            _showUpdateAvailableDialog.value = true
                        }
                        val shouldAutoPush = forceAutoDownload ||
                            GitHubUpdateRepository.shouldAutoPushUpdate(
                                release = release,
                                dismissedTag = prefs.dismissedUpdateTag,
                                autoDownloadEnabled = prefs.autoDownloadUpdates,
                                sessionSkippedTags = sessionAutoDownloadSkippedTags
                            )
                        if (shouldAutoPush && !release.apkDownloadUrl.isNullOrBlank()) {
                            prefsRepo.setLastNotifiedUpdateTag(release.latestVersionTag)
                            downloadAndInstallUpdate(release)
                        }
                    } else {
                        _appUpdateState.value = AppUpdateUiState.UpToDate(
                            repoSlug = release.repoSlug,
                            checkedVersion = BuildConfig.VERSION_NAME
                        )
                    }
                },
                onFailure = { err ->
                    if (silentOnError) {
                        _appUpdateState.value = AppUpdateUiState.Idle
                    } else {
                        _appUpdateState.value = AppUpdateUiState.Error(
                            err.message ?: "Failed to check GitHub updates."
                        )
                    }
                }
            )
        }
    }

    fun dismissUpdateAvailableDialog(skipThisTag: Boolean = false) {
        _showUpdateAvailableDialog.value = false
        val tag = (_appUpdateState.value as? AppUpdateUiState.UpdateAvailable)?.release?.latestVersionTag
        if (!tag.isNullOrBlank()) {
            sessionAutoDownloadSkippedTags.add(tag)
            if (skipThisTag) {
                viewModelScope.launch { prefsRepo.setDismissedUpdateTag(tag) }
            }
        }
    }

    companion object {
        private const val FOREGROUND_UPDATE_RECHECK_MS = 15 * 60_000L
    }

    fun setHouseDirection(northOffsetDeg: Float) {
        viewModelScope.launch {
            prefsRepo.setHouseNorthOffsetDeg(northOffsetDeg)
        }
    }

    fun addCustomTreatment(
        name: String,
        category: TreatmentCategory,
        frequencyDays: Int,
        dosageGuide: String,
        isOutdoorWeatherSensitive: Boolean,
        notes: String
    ) {
        viewModelScope.launch {
            repo.addTreatment(
                TreatmentEntity(
                    name = name.trim(),
                    category = category.name,
                    frequencyDays = frequencyDays.coerceIn(1, 180),
                    dosageGuide = dosageGuide.ifBlank { "Standard label dilution" },
                    isOutdoorWeatherSensitive = isOutdoorWeatherSensitive,
                    notes = notes,
                    isCustom = true
                )
            )
            _statusBannerMessage.value = "Added \"$name\" to Global Treatment Library"
        }
    }

    fun deleteTreatment(id: String) {
        viewModelScope.launch { repo.deleteTreatment(id) }
    }

    fun logTreatmentForPot(
        pot: PotEntity,
        treatment: TreatmentEntity,
        appliedAtMillis: Long,
        dosageUsed: String,
        notes: String
    ) {
        resolveDueTreatmentForPot(
            pot = pot,
            dueTreatmentId = null,
            treatment = treatment,
            appliedAtMillis = appliedAtMillis,
            dosageUsed = dosageUsed,
            notes = notes
        )
    }

    fun resolveDueTreatmentForPot(
        pot: PotEntity,
        dueTreatmentId: String?,
        treatment: TreatmentEntity,
        appliedAtMillis: Long,
        dosageUsed: String,
        notes: String
    ) {
        if (pot.stage != PotLifecycleStage.PLANTED) {
            _statusBannerMessage.value = "Locked: Plant a species in ${pot.label} before logging treatments."
            return
        }
        viewModelScope.launch {
            repo.logTreatmentApplied(
                pot = pot,
                treatment = treatment,
                appliedAtMillis = appliedAtMillis,
                dosageUsed = dosageUsed,
                notes = notes,
                replacingDueTreatmentId = dueTreatmentId
            )
            _statusBannerMessage.value = "Logged ${treatment.name} for ${pot.label}"
        }
    }

    fun assignTreatmentSchedule(pot: PotEntity, treatment: TreatmentEntity, dueAtMillis: Long) {
        if (pot.stage != PotLifecycleStage.PLANTED) {
            _statusBannerMessage.value = "Locked: Empty and Soil-Only pots cannot schedule treatments."
            return
        }
        viewModelScope.launch {
            repo.assignSchedule(pot, treatment, dueAtMillis)
            _statusBannerMessage.value = "Scheduled ${treatment.name} for ${pot.label}"
        }
    }

    fun applyBatchTreatment(treatment: TreatmentEntity, appliedAtMillis: Long, notes: String) {
        val state = floorPlanState.value
        val selectedPots = state.pots.filter { it.id in state.selectedBatchPotIds }
        val plantedPots = selectedPots.filter { it.stage == PotLifecycleStage.PLANTED }
        val skipped = selectedPots.size - plantedPots.size
        if (plantedPots.isEmpty()) {
            _statusBannerMessage.value = "No planted pots selected. Empty & Soil-Only pots are locked."
            return
        }
        viewModelScope.launch {
            plantedPots.forEach { pot ->
                repo.logTreatmentApplied(
                    pot = pot,
                    treatment = treatment,
                    appliedAtMillis = appliedAtMillis,
                    dosageUsed = treatment.dosageGuide,
                    notes = notes.ifBlank { "Bulk batch application" }
                )
            }
            _selectedBatchIds.value = emptySet()
            _mode.value = FloorPlanMode.SELECT_POTS
            _statusBannerMessage.value = buildString {
                append("Applied ${treatment.name} to ${plantedPots.size} planted pot(s)")
                if (skipped > 0) append(" ($skipped empty/soil pot skipped)")
            }
        }
    }

    fun applyBatchWater() {
        val state = floorPlanState.value
        val selectedPots = state.pots.filter { it.id in state.selectedBatchPotIds }
        val plantedPots = selectedPots.filter { it.stage == PotLifecycleStage.PLANTED }
        val skipped = selectedPots.size - plantedPots.size
        if (plantedPots.isEmpty()) {
            _statusBannerMessage.value = "No planted pots selected. Empty & Soil-Only pots are locked."
            return
        }
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            plantedPots.forEach { pot ->
                val (nextWaterMillis, _) = WateringCalculator.nextWaterTimestampAfterWatering(
                    pot = pot,
                    weather = state.weatherForecast,
                    month = state.sunTime.month,
                    wateredAtMillis = now
                )
                repo.waterPot(pot, wateredAtMillis = now, nextWaterAtMillis = nextWaterMillis)
            }
            _selectedBatchIds.value = emptySet()
            _mode.value = FloorPlanMode.SELECT_POTS
            _statusBannerMessage.value = buildString {
                append("Watered ${plantedPots.size} planted pot(s) using Qatar weather & soil")
                if (skipped > 0) append(" ($skipped empty/soil pot skipped)")
            }
        }
    }

    fun deleteBatchSelectedPots() {
        val ids = _selectedBatchIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repo.deletePots(ids)
            _selectedBatchIds.value = emptySet()
            _selectedPotId.value = null
            _isLeftHistoryOpen.value = false
            _mode.value = FloorPlanMode.SELECT_POTS
            _statusBannerMessage.value = "Deleted ${ids.size} pot(s)."
        }
    }

    fun deletePot(potId: String) {
        viewModelScope.launch {
            repo.deletePots(listOf(potId))
            if (_selectedPotId.value == potId) {
                _selectedPotId.value = null
                _isLeftHistoryOpen.value = false
            }
        }
    }

    fun refreshWeather(
        lat: Double = floorPlanState.value.preferences.latitude,
        lon: Double = floorPlanState.value.preferences.longitude
    ) {
        viewModelScope.launch {
            _weatherState.value = WeatherUiState.Loading
            val result = weatherRepo.fetchForecast(lat, lon)
            _weatherState.value = result.fold(
                onSuccess = { WeatherUiState.Success(it) },
                onFailure = { WeatherUiState.Error(it.localizedMessage ?: "Unable to fetch local forecast.") }
            )
        }
    }

    fun postponeOutdoorTreatmentsForWeather(delayDays: Int = 2) {
        val state = floorPlanState.value
        val reason = (weatherState.value as? WeatherUiState.Success)?.forecast?.advisoryTitle
            ?: "Weather Smart Delay"
        viewModelScope.launch {
            val shifted = repo.postponeWeatherSensitiveSchedules(
                pots = state.allPots,
                treatments = state.treatments,
                schedules = state.schedules,
                delayDays = delayDays,
                reason = reason
            )
            _statusBannerMessage.value = if (shifted > 0) {
                "Weather Smart Delay: Postponed $shifted outdoor/foliar schedule(s) by $delayDays days."
            } else {
                "No weather-sensitive schedules due in the next 3 days."
            }
        }
    }

    fun triggerImmediateNotificationCheck() {
        TreatmentReminderWorker.runImmediateCheck(getApplication())
        _statusBannerMessage.value = "Checking all planted pots for 2-day warnings & due alerts..."
    }

    fun selectGuideSpecies(speciesId: String) {
        _selectedGuideSpeciesId.value = speciesId
    }

    fun analyzeLeafPhoto(bitmap: Bitmap, plantSpeciesName: String?) {
        val treatments = floorPlanState.value.treatments
        viewModelScope.launch {
            _aiState.value = AiDiagnosticUiState.Analyzing
            try {
                val diagnosis = aiRepo.diagnoseLeaf(bitmap, plantSpeciesName, treatments)
                _aiState.value = AiDiagnosticUiState.Success(diagnosis)
            } catch (e: TimeoutCancellationException) {
                Log.e("QHomeViewModel", "Leaf diagnostic timed out", e)
                _aiState.value = AiDiagnosticUiState.Error(
                    "Plant diagnostic timed out while analyzing the photo. Please tap Retry."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("QHomeViewModel", "Leaf diagnostic failed", e)
                _aiState.value = AiDiagnosticUiState.Error(
                    e.localizedMessage ?: "Plant diagnostic failed. Check connectivity and try again."
                )
            }
        }
    }

    fun resetAiDiagnostic() {
        _aiState.value = AiDiagnosticUiState.Idle
    }

    suspend fun generatePdfReport(): Uri = withContext(Dispatchers.IO) {
        val s = floorPlanState.value
        ReportExporter.exportPdf(
            context = getApplication(),
            pots = s.allPots,
            treatments = s.treatments,
            schedules = s.schedules,
            logs = s.logs,
            locationLabel = s.preferences.locationLabel
        )
    }

    suspend fun generateCsvReport(): Uri = withContext(Dispatchers.IO) {
        val s = floorPlanState.value
        ReportExporter.exportCsv(
            context = getApplication(),
            pots = s.allPots,
            treatments = s.treatments,
            schedules = s.schedules,
            logs = s.logs
        )
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_LIGHT) {
            _sensorLux.value = event.values.firstOrNull()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onCleared() {
        super.onCleared()
        sensorManager?.unregisterListener(this)
    }

    private fun snapTo20(v: Float): Float = (kotlin.math.round(v / 20f) * 20f)
}
