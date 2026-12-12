package com.example

import android.Manifest
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.notifications.AppUpdateWorker
import com.example.notifications.TreatmentReminderWorker
import com.example.ui.components.FirstInstallOrPickerLocationDialog
import com.example.ui.components.GitHubUpdatesDialog
import com.example.ui.components.NavTabIconType
import com.example.ui.components.NewUpdateAvailableDialog
import com.example.ui.components.ProfessionalNavTabIcon
import com.example.ui.components.QHomeLogoMark
import com.example.ui.screens.AiHealthAndReportsScreen
import com.example.ui.screens.FloorPlanScreen
import com.example.ui.screens.PlantGuideScreen
import com.example.ui.screens.TreatmentsScreen
import com.example.ui.theme.QHomePlantsTheme
import com.example.viewmodel.AppUpdateUiState
import com.example.viewmodel.QHomeViewModel

private sealed class AppDestination(
    val route: String,
    val labelRes: Int,
    val iconType: NavTabIconType,
    val testTag: String
) {
    data object FloorPlan : AppDestination(
        route = "floor_plan",
        labelRes = R.string.nav_floor_plan,
        iconType = NavTabIconType.FLOOR_PLAN,
        testTag = "nav_floor_plan"
    )
    data object Treatments : AppDestination(
        route = "treatments",
        labelRes = R.string.nav_treatments,
        iconType = NavTabIconType.TREATMENTS,
        testTag = "nav_treatments"
    )
    data object PlantGuide : AppDestination(
        route = "plant_guide",
        labelRes = R.string.nav_plant_guide,
        iconType = NavTabIconType.PLANT_GUIDE,
        testTag = "nav_plant_guide"
    )
    data object AiHealth : AppDestination(
        route = "ai_health",
        labelRes = R.string.nav_ai_health,
        iconType = NavTabIconType.AI_HEALTH,
        testTag = "nav_ai_health"
    )
}

class MainActivity : ComponentActivity() {
    private var updateDeepLinkSignal by mutableIntStateOf(0)
    private var updateAutoDownloadRequested by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory Step 1: Configure App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)
        consumeUpdateIntent(intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        setContent {
            QHomePlantsTheme(darkTheme = false) {
                QHomePlantsApp(
                    updateDeepLinkSignal = updateDeepLinkSignal,
                    updateAutoDownloadRequested = updateAutoDownloadRequested
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeUpdateIntent(intent)
    }

    private fun consumeUpdateIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(AppUpdateWorker.EXTRA_OPEN_UPDATES, false) == true) {
            updateAutoDownloadRequested = intent.getBooleanExtra(AppUpdateWorker.EXTRA_AUTO_DOWNLOAD_UPDATE, false)
            updateDeepLinkSignal++
            intent.removeExtra(AppUpdateWorker.EXTRA_OPEN_UPDATES)
            intent.removeExtra(AppUpdateWorker.EXTRA_AUTO_DOWNLOAD_UPDATE)
        }
    }
}

@Composable
fun QHomePlantsApp(
    viewModel: QHomeViewModel = viewModel(),
    updateDeepLinkSignal: Int = 0,
    updateAutoDownloadRequested: Boolean = false
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppDestination.FloorPlan.route

    val floorPlanState by viewModel.floorPlanState.collectAsStateWithLifecycle()
    val weatherState by viewModel.weatherState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val appUpdateState by viewModel.appUpdateState.collectAsStateWithLifecycle()
    val apkDownloadState by viewModel.apkDownloadState.collectAsStateWithLifecycle()
    val pendingInstallIntent by viewModel.pendingInstallIntent.collectAsStateWithLifecycle()
    val selectedSpeciesId by viewModel.selectedGuideSpeciesId.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.statusBannerMessage.collectAsStateWithLifecycle()

    var showUpdatesDialog by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.markNotificationPermissionPrompted()
    }

    LaunchedEffect(
        floorPlanState.preferences.isLoaded,
        floorPlanState.preferences.hasConfiguredLocation,
        floorPlanState.preferences.hasPromptedNotificationPermission
    ) {
        val prefs = floorPlanState.preferences
        if (prefs.isLoaded &&
            prefs.hasConfiguredLocation &&
            !prefs.hasPromptedNotificationPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            if (!TreatmentReminderWorker.hasNotificationPermission(context)) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.markNotificationPermissionPrompted()
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppForegrounded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(updateDeepLinkSignal) {
        if (updateDeepLinkSignal > 0) {
            showUpdatesDialog = true
            viewModel.handleUpdateNotificationIntent(autoDownload = updateAutoDownloadRequested)
        }
    }

    LaunchedEffect(pendingInstallIntent) {
        val confirmIntent = pendingInstallIntent ?: return@LaunchedEffect
        viewModel.consumePendingInstallIntent()
        runCatching {
            context.startActivity(confirmIntent)
        }.onFailure { err ->
            viewModel.setBannerMessage("Could not open Android installer: ${err.localizedMessage ?: "unknown error"}")
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBannerMessage()
        }
    }

    val destinations = remember {
        listOf(
            AppDestination.FloorPlan,
            AppDestination.Treatments,
            AppDestination.PlantGuide,
            AppDestination.AiHealth
        )
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    Column {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            destinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                val label = stringResource(dest.labelRes)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = {
                                        ProfessionalNavTabIcon(
                                            type = dest.iconType,
                                            contentDescriptionText = label,
                                            selected = selected
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = label,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.82f)
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        header = {
                            QHomeLogoMark(
                                size = 40.dp,
                                cornerRadius = 11.dp,
                                modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
                            )
                        },
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    ProfessionalNavTabIcon(
                                        type = dest.iconType,
                                        contentDescriptionText = label,
                                        selected = selected
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.82f)
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                    VerticalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    )
                }

                NavHost(
                    navController = navController,
                    startDestination = AppDestination.FloorPlan.route,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                ) {
                    composable(AppDestination.FloorPlan.route) {
                        FloorPlanScreen(
                            state = floorPlanState,
                            onSetMode = viewModel::setMode,
                            onSelectPot = viewModel::selectPot,
                            onSelectWall = viewModel::selectOrDeleteWall,
                            onSelectRoom = viewModel::selectOrDeleteRoom,
                            onDeleteWall = viewModel::deleteWall,
                            onToggleWallWindow = viewModel::toggleWallWindow,
                            onDeleteRoom = viewModel::deleteRoom,
                            onCancelToolOrSelection = viewModel::cancelActiveToolOrSelection,
                            onCloseLeftHistory = viewModel::closeLeftHistory,
                            onMoveAndTransformPot = viewModel::moveAndTransformPot,
                            onAddPot = { label, shape, stage, speciesId, soilType ->
                                viewModel.addPot(label, shape, stage, speciesId, soilType)
                            },
                            onLifecycleChange = viewModel::transitionPotLifecycle,
                            onWaterPot = viewModel::waterPot,
                            onUpdatePotSoilType = viewModel::updatePotSoilType,
                            onLogTreatment = viewModel::logTreatmentForPot,
                            onDeletePot = viewModel::deletePot,
                            onAddWall = viewModel::addWall,
                            onUndoWall = viewModel::undoLastWall,
                            onUndoRoom = viewModel::undoLastRoom,
                            onAddRoom = viewModel::addRoom,
                            onSetFloorPlanTraceUri = viewModel::setFloorPlanTraceUri,
                            onToggleGridSnap = viewModel::setSnapToGrid,
                            onOpenLightMeter = viewModel::openLightMeter,
                            onSetMeterSpot = viewModel::setMeterSpot,
                            onUpdateSunTime = viewModel::updateSunTime,
                            onApplyBatchTreatment = viewModel::applyBatchTreatment,
                            onApplyBatchWater = viewModel::applyBatchWater,
                            onDeleteBatchPots = viewModel::deleteBatchSelectedPots,
                            onClearBatch = viewModel::clearBatchSelection,
                            onSetLocation = viewModel::setLocation,
                            onSetHouseDirection = viewModel::setHouseDirection,
                            onOpenCareGuide = { speciesId ->
                                viewModel.selectGuideSpecies(speciesId)
                                navigateTo(AppDestination.PlantGuide.route)
                            },
                            onRefreshLiveSunTime = viewModel::refreshLiveSunTime,
                            onSelectFloorPlan = viewModel::selectFloorPlan,
                            onCreateFloorPlan = viewModel::createFloorPlan,
                            onRenameFloorPlan = viewModel::renameFloorPlan,
                            onDeleteFloorPlan = viewModel::deleteFloorPlan,
                            onSetFloorStyle = viewModel::setActiveFloorStyle,
                            onUpdateRoomFloorStyle = viewModel::updateRoomFloorStyle,
                            onAddQuickFloorZone = viewModel::addQuickFloorZone,
                            onUpdateRoomBounds = viewModel::updateRoomBounds,
                            onUpdateRoomTileScale = viewModel::updateRoomTileScale,
                            onUpdateWallEndpoints = viewModel::updateWallEndpoints,
                            onResizeWallByStep = viewModel::resizeWallByStep,
                            onStartLightMeterForPot = viewModel::startLightMeterForPot,
                            onSetLightSensorActive = viewModel::setLightSensorActive,
                            hasUpdateAvailable = appUpdateState is AppUpdateUiState.UpdateAvailable,
                            onOpenAppUpdates = { showUpdatesDialog = true },
                            onTogglePotPositionLock = viewModel::togglePotPositionLock,
                            onResolveDueTreatment = viewModel::resolveDueTreatmentForPot
                        )
                    }

                    composable(AppDestination.Treatments.route) {
                        TreatmentsScreen(
                            state = floorPlanState,
                            weatherState = weatherState,
                            onRefreshWeather = { viewModel.refreshWeather() },
                            onPostponeWeatherSensitive = { viewModel.postponeOutdoorTreatmentsForWeather(2) },
                            onAddCustomTreatment = viewModel::addCustomTreatment,
                            onDeleteTreatment = viewModel::deleteTreatment,
                            onLogTreatmentForPot = viewModel::logTreatmentForPot,
                            onTriggerNotificationCheck = viewModel::triggerImmediateNotificationCheck,
                            onResolveDueTreatmentForPot = viewModel::resolveDueTreatmentForPot
                        )
                    }

                    composable(AppDestination.PlantGuide.route) {
                        PlantGuideScreen(
                            selectedSpeciesId = selectedSpeciesId,
                            pots = floorPlanState.allPots,
                            waterStatuses = floorPlanState.potWaterStatuses,
                            weatherState = weatherState,
                            locationLabel = floorPlanState.preferences.locationLabel,
                            currentMonth = floorPlanState.sunTime.month,
                            onSelectSpecies = viewModel::selectGuideSpecies
                        )
                    }

                    composable(AppDestination.AiHealth.route) {
                        AiHealthAndReportsScreen(
                            floorPlanState = floorPlanState,
                            aiState = aiState,
                            onAnalyzeLeaf = viewModel::analyzeLeafPhoto,
                            onResetAi = viewModel::resetAiDiagnostic,
                            onApplyRecommendedTreatment = viewModel::logTreatmentForPot,
                            onExportPdf = viewModel::generatePdfReport,
                            onExportCsv = viewModel::generateCsvReport,
                            onShowMessage = viewModel::setBannerMessage,
                            hasUpdateAvailable = appUpdateState is AppUpdateUiState.UpdateAvailable,
                            onOpenAppUpdates = { showUpdatesDialog = true }
                        )
                    }
                }
            }
        }
    }

    // First-install mandatory location setup prompt (runs once until location is chosen/confirmed)
    if (floorPlanState.preferences.isLoaded && !floorPlanState.preferences.hasConfiguredLocation) {
        FirstInstallOrPickerLocationDialog(
            isFirstInstall = true,
            currentLatitude = floorPlanState.preferences.latitude,
            currentLongitude = floorPlanState.preferences.longitude,
            currentLabel = floorPlanState.preferences.locationLabel,
            onConfirmLocation = { lat, lon, label ->
                viewModel.setLocation(lat, lon, label)
            },
            onDismiss = {}
        )
    } else if (showUpdatesDialog) {
        GitHubUpdatesDialog(
            savedGithubRepo = floorPlanState.preferences.githubRepo,
            autoUpdateEnabled = floorPlanState.preferences.autoUpdateEnabled,
            updateState = appUpdateState,
            apkDownloadState = apkDownloadState,
            onToggleAutoUpdate = viewModel::setAutoUpdateEnabled,
            onSaveAndCheckRepo = viewModel::saveGithubRepoAndCheck,
            onCheckNow = { viewModel.checkForGitHubUpdates(silentOnError = false) },
            onDownloadUpdate = viewModel::downloadAndInstallUpdate,
            onInstallDownloadedApk = viewModel::installDownloadedApk,
            onClearRepo = viewModel::clearGithubRepo,
            onDismiss = { showUpdatesDialog = false }
        )
    } else if (appUpdateState is AppUpdateUiState.UpdateAvailable) {
        val release = (appUpdateState as AppUpdateUiState.UpdateAvailable).release
        NewUpdateAvailableDialog(
            release = release,
            apkDownloadState = apkDownloadState,
            onDownloadUpdate = { viewModel.downloadAndInstallUpdate(release) },
            onInstallDownloadedApk = viewModel::installDownloadedApk,
            onRecheckUpdates = { viewModel.checkForGitHubUpdates(silentOnError = false) }
        )
    }
}
