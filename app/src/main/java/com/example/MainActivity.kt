package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.domain.model.ForecastUiState
import com.example.domain.model.SolarLightCycle
import com.example.domain.model.WeatherCategory
import com.example.domain.model.WeatherCodeMapper
import com.example.ui.AtmosDestination
import com.example.ui.AtmosViewModel
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.AtmospherePalettes
import com.example.ui.components.AtmosphericBackground
import com.example.ui.components.AtmosphericPalette
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LocalWeatherAtmosphere
import com.example.ui.components.WeatherAtmosphereState
import com.example.ui.components.rememberDeviceTilt
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.CitiesScreen
import com.example.ui.screens.ForecastScreen
import com.example.ui.screens.RadarScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.audio.RememberAmbientWeatherAudio
import com.example.ui.theme.AtmosAlertAmber
import com.example.ui.theme.AtmosTheme
import com.example.ui.theme.EditorialFont

class MainActivity : ComponentActivity() {
    private val deepLinkTabSignal = androidx.compose.runtime.mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.getStringExtra(com.example.widget.AtmosWidgetUpdater.EXTRA_TARGET_TAB) ==
            com.example.widget.AtmosWidgetUpdater.TARGET_TAB_TODAY
        ) {
            deepLinkTabSignal.intValue++
        }
        setContent {
            AtmosTheme {
                AtmosApp(deepLinkHomeTick = deepLinkTabSignal.intValue)
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getStringExtra(com.example.widget.AtmosWidgetUpdater.EXTRA_TARGET_TAB) ==
            com.example.widget.AtmosWidgetUpdater.TARGET_TAB_TODAY
        ) {
            deepLinkTabSignal.intValue++
        }
    }
}

@Composable
private fun AtmosApp(
    deepLinkHomeTick: Int = 0,
    viewModel: AtmosViewModel = viewModel()
) {
    val forecastState by viewModel.forecastState.collectAsStateWithLifecycle()
    val officialAlertsState by viewModel.officialAlertsState.collectAsStateWithLifecycle()
    val preventiveAlerts by viewModel.preventiveAlerts.collectAsStateWithLifecycle()
    val activeAlertCount by viewModel.activeAlertCount.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val savedCities by viewModel.savedCities.collectAsStateWithLifecycle()
    val cachedSnapshots by viewModel.cachedSnapshots.collectAsStateWithLifecycle()
    val activeLocation by viewModel.activeLocation.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val isLocating by viewModel.isLocating.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()
    val showUpdateDialog by viewModel.showUpdateDialog.collectAsStateWithLifecycle()
    val updateBannerDismissed by viewModel.updateBannerDismissed.collectAsStateWithLifecycle()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
    val radarTimeline by viewModel.radarTimeline.collectAsStateWithLifecycle()
    val isLoadingRadar by viewModel.isLoadingRadar.collectAsStateWithLifecycle()
    val nearbyNaturalEvents by viewModel.nearbyNaturalEvents.collectAsStateWithLifecycle()
    val ambientAudioEnabled by viewModel.ambientAudioEnabled.collectAsStateWithLifecycle()
    val diaryEntries by viewModel.diaryEntries.collectAsStateWithLifecycle()
    val skillSummaries by viewModel.skillSummaries.collectAsStateWithLifecycle()
    val memoryDiagnostics by viewModel.memoryDiagnostics.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current

    var currentTab by remember { mutableStateOf(AtmosDestination.TODAY) }
    var showSettings by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showRadar by remember { mutableStateOf(false) }
    var showLocationRationale by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(deepLinkHomeTick) {
        if (deepLinkHomeTick > 0) {
            showSettings = false
            showAbout = false
            showRadar = false
            currentTab = AtmosDestination.TODAY
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grantedMap ->
        val anyGranted = grantedMap.values.any { it }
        if (anyGranted) {
            viewModel.fetchDeviceLocationWeather()
            currentTab = AtmosDestination.TODAY
        } else {
            // Manual search works smoothly without GPS permission
            viewModel.onSearchQueryChanged("")
        }
    }

    val scope = rememberCoroutineScope()
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.updateAlertThresholds(
                preferences.alertThresholds.copy(notificationsEnabled = true)
            )
            viewModel.showStatusMessage("Notificações ativadas.")
        } else {
            viewModel.updateAlertThresholds(
                preferences.alertThresholds.copy(notificationsEnabled = false)
            )
        }
    }

    LaunchedEffect(statusBanner) {
        val message = statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeStatusBanner()
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.checkForAppUpdateIfStale()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (!showSettings && !showAbout && !showRadar && currentTab != AtmosDestination.TODAY) {
        BackHandler { currentTab = AtmosDestination.TODAY }
    }

    val snapshot = (forecastState as? ForecastUiState.Success)?.snapshot
    val category = snapshot?.let { WeatherCodeMapper.toCategory(it.current.weatherCode) }
        ?: WeatherCategory.CLEAR
    val isDay = snapshot?.current?.isDay ?: true
    val tempC = snapshot?.current?.temperatureC ?: 22.0
    val windKmh = snapshot?.current?.windSpeedKmh ?: 10.0
    val activeToday = snapshot?.daily?.firstOrNull()
    val solarMoment = remember(
        snapshot?.location?.id,
        activeToday?.sunriseIso,
        activeToday?.sunsetIso,
        snapshot?.location?.timezone,
        isDay,
        category,
        snapshot?.fetchedAtEpochMs
    ) {
        SolarLightCycle.compute(
            sunriseIso = activeToday?.sunriseIso,
            sunsetIso = activeToday?.sunsetIso,
            sunriseLabel = activeToday?.sunriseLabel,
            sunsetLabel = activeToday?.sunsetLabel,
            timezone = snapshot?.location?.timezone ?: "",
            isDayFallback = isDay,
            category = category
        )
    }
    val palette = remember(category, isDay, tempC, solarMoment.phase) {
        AtmospherePalettes.resolve(
            category = category,
            isDay = isDay,
            temperatureC = tempC,
            lightPhase = solarMoment.phase
        )
    }

    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.SideEffect {
        val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
        val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = palette.isLightSurface
        controller.isAppearanceLightNavigationBars = palette.isLightSurface
    }

    if (showLocationRationale) {
        AlertDialog(
            onDismissRequest = { showLocationRationale = false },
            containerColor = palette.skyTop.copy(alpha = 0.98f),
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("Detectar sua localização") },
            text = {
                Text(
                    "O ATMOS consulta sua localização apenas quando você toca em \"Atualizar\", " +
                        "para mostrar o bairro ou cidade exatos. Nada é monitorado em segundo plano, " +
                        "e você pode escolher qualquer cidade manualmente quando preferir."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLocationRationale = false
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier.testTag("confirm_location_rationale_button")
                ) {
                    Text("Permitir")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLocationRationale = false }) {
                    Text("Usar busca manual", color = palette.textSecondary)
                }
            }
        )
    }

    val dialogUpdate = availableUpdate
    if (showUpdateDialog && dialogUpdate != null) {
        AppUpdateDialog(
            info = dialogUpdate,
            palette = palette,
            onDownloadClick = { url ->
                val safeUrl = com.example.core.security.WeatherSecurityValidator.validateExternalHttpsUrl(url)
                if (safeUrl != null) {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse(safeUrl)
                            ).apply {
                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        )
                    }
                }
                viewModel.dismissUpdateDialog()
            },
            onDismiss = viewModel::dismissUpdateDialog
        )
    }

    val tiltState = rememberDeviceTilt(enabled = !preferences.reducedMotion)
    val scrollDimFraction = remember { mutableFloatStateOf(0f) }
    val haptic = LocalHapticFeedback.current
    val motionAllowed = remember(preferences.reducedMotion, context) {
        !preferences.reducedMotion && !com.example.ui.components.isMotionConstrained(context)
    }
    val sharedClock = if (motionAllowed) {
        val inf = rememberInfiniteTransition(label = "atmosSharedClock")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = 120f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 120_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "atmosTime"
        )
    } else null
    val atmosphereState = remember(category, isDay, preferences.reducedMotion, sharedClock) {
        WeatherAtmosphereState(
            category = category,
            isDay = isDay,
            reducedMotion = preferences.reducedMotion,
            sharedClock = sharedClock,
            enableRimFx = true
        )
    }
    val inactiveAtmosphereState = remember(atmosphereState) {
        atmosphereState.copy(enableRimFx = false)
    }

    RememberAmbientWeatherAudio(
        enabled = ambientAudioEnabled,
        category = category
    )

    val skyGlassTheme = remember(category, isDay) {
        com.example.ui.components.SkyGlassThemes.resolve(category, isDay)
    }
    val useSkyDock = currentTab == AtmosDestination.TODAY && !showSettings && !showAbout && !showRadar

    androidx.compose.runtime.SideEffect {
        val window = (context as? android.app.Activity)?.window
        if (window != null) {
            androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                .isAppearanceLightStatusBars = false
        }
    }

    LaunchedEffect(currentTab, showSettings, showAbout, showRadar) {
        if (currentTab != AtmosDestination.TODAY || showSettings || showAbout || showRadar) {
            scrollDimFraction.floatValue = 0f
        }
    }

    CompositionLocalProvider(LocalWeatherAtmosphere provides atmosphereState) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Surreal living atmospheric sky behind all frosted modules
        AtmosphericBackground(
            category = category,
            isDay = isDay,
            windSpeedKmh = windKmh,
            palette = palette,
            userReducedMotion = preferences.reducedMotion,
            tiltState = tiltState,
            scrollDimFraction = scrollDimFraction,
            sharedClock = sharedClock,
            lightPhase = solarMoment.phase,
            sunProgress = if (snapshot != null && solarMoment.isDaytime) solarMoment.progress else null
        )

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = if (showSettings || showAbout) 16.dp else 88.dp)
                )
            }
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val isWideScreen = maxWidth >= 840.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (isWideScreen && !showSettings && !showAbout) {
                        AtmosSideRail(
                            currentTab = currentTab,
                            activeAlertCount = activeAlertCount,
                            palette = palette,
                            skyTheme = if (useSkyDock) skyGlassTheme else null,
                            onSelectTab = { currentTab = it }
                        )
                    }

                    val applyRootStatusPadding = !(currentTab == AtmosDestination.TODAY && !showSettings && !showAbout && !showRadar)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .then(if (applyRootStatusPadding) Modifier.statusBarsPadding() else Modifier),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val routeKey = when {
                            showAbout -> "about"
                            showSettings -> "settings"
                            showRadar -> "radar"
                            else -> "tab_${currentTab.name}"
                        }
                        AnimatedContent(
                            targetState = routeKey,
                            transitionSpec = {
                                val enteringSub = targetState == "settings" || targetState == "about" || targetState == "radar"
                                val leavingSub = initialState == "settings" || initialState == "about" || initialState == "radar"
                                if (enteringSub && !leavingSub) {
                                    (androidx.compose.animation.slideInVertically(
                                        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 320f)
                                    ) { it / 14 } + fadeIn(androidx.compose.animation.core.tween(220))) togetherWith
                                        fadeOut(androidx.compose.animation.core.tween(160))
                                } else if (!enteringSub && leavingSub) {
                                    fadeIn(androidx.compose.animation.core.tween(200)) togetherWith
                                        (androidx.compose.animation.slideOutVertically(
                                            animationSpec = androidx.compose.animation.core.tween(180)
                                        ) { it / 16 } + fadeOut(androidx.compose.animation.core.tween(150)))
                                } else {
                                    fadeIn(androidx.compose.animation.core.tween(200)) togetherWith
                                        fadeOut(androidx.compose.animation.core.tween(150))
                                }
                            },
                            label = "atmosScreen"
                        ) { key ->
                            if (key == "radar") {
                                val loc = activeLocation
                                RadarScreen(
                                    cityName = loc?.name ?: "Radar",
                                    latitude = loc?.latitude ?: -15.79,
                                    longitude = loc?.longitude ?: -47.88,
                                    timeline = radarTimeline,
                                    isLoading = isLoadingRadar,
                                    repository = viewModel.radarTileRepository,
                                    onRefreshRadar = { viewModel.refreshRadar(forceRefresh = true) },
                                    onBack = { showRadar = false }
                                )
                            } else if (key == "about") {
                                AboutScreen(
                                    palette = palette,
                                    reducedMotion = preferences.reducedMotion,
                                    isCheckingUpdate = isCheckingUpdate,
                                    availableUpdateVersion = availableUpdate?.latestVersion,
                                    onCheckForUpdate = { viewModel.checkForAppUpdate(userInitiated = true) },
                                    onOpenUpdateDialog = viewModel::openUpdateDialog,
                                    onBack = { showAbout = false },
                                    onClearCache = viewModel::clearLocalCache
                                )
                            } else if (key == "settings") {
                                SettingsScreen(
                                    preferences = preferences,
                                    palette = palette,
                                    onBack = { showSettings = false },
                                    onTemperatureUnitChange = viewModel::setTemperatureUnit,
                                    onWindUnitChange = viewModel::setWindUnit,
                                    onPressureUnitChange = viewModel::setPressureUnit,
                                    onVisibilityUnitChange = viewModel::setVisibilityUnit,
                                    onReducedMotionChange = viewModel::setReducedMotion,
                                    onCompactTodayLayoutChange = viewModel::setCompactTodayLayout,
                                    onBackgroundSyncChange = viewModel::setBackgroundSyncEnabled,
                                    onDataSaverChange = viewModel::setDataSaverEnabled,
                                    onTranslucentWidgetsChange = viewModel::setTranslucentWidgets,
                                    onForecastModelChange = viewModel::setForecastModel,
                                    onAlertThresholdsChange = viewModel::updateAlertThresholds,
                                    onRequestNotificationPermission = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            !viewModel.hasNotificationPermission()
                                        ) {
                                            notificationPermissionLauncher.launch(
                                                Manifest.permission.POST_NOTIFICATIONS
                                            )
                                        } else {
                                            viewModel.updateAlertThresholds(
                                                preferences.alertThresholds.copy(notificationsEnabled = true)
                                            )
                                            viewModel.showStatusMessage("Notificações ativadas.")
                                        }
                                    },
                                    onOpenAbout = { showAbout = true },
                                    onClearCache = viewModel::clearLocalCache,
                                    memoryDiagnostics = memoryDiagnostics,
                                    onExportJson = { viewModel.exportDiagnostics("json") },
                                    onExportCsv = { viewModel.exportDiagnostics("csv") }
                                )
                            } else {
                                val tab = AtmosDestination.entries.firstOrNull { "tab_${it.name}" == key }
                                    ?: currentTab
                                when (tab) {
                                    AtmosDestination.TODAY -> {
                                        if (savedCities.size > 1) {
                                            val activeIdx = remember(savedCities, activeLocation?.id) {
                                                savedCities.indexOfFirst { it.location.id == activeLocation?.id }
                                                    .coerceAtLeast(0)
                                            }
                                            val pagerState = rememberPagerState(
                                                initialPage = activeIdx,
                                                pageCount = { savedCities.size }
                                            )
                                            LaunchedEffect(activeIdx) {
                                                if (!pagerState.isScrollInProgress &&
                                                    pagerState.currentPage != activeIdx &&
                                                    activeIdx < savedCities.size
                                                ) {
                                                    pagerState.animateScrollToPage(activeIdx)
                                                }
                                            }
                                            LaunchedEffect(pagerState) {
                                                snapshotFlow { pagerState.settledPage }.collect { page ->
                                                    val targetCity = savedCities.getOrNull(page)?.location
                                                    if (targetCity != null && targetCity.id != activeLocation?.id) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        viewModel.switchToSavedLocation(targetCity)
                                                    }
                                                }
                                            }
                                            HorizontalPager(
                                                state = pagerState,
                                                key = { page -> savedCities.getOrNull(page)?.location?.id ?: "page_$page" },
                                                beyondViewportPageCount = 1,
                                                modifier = Modifier.fillMaxSize()
                                            ) { page ->
                                                val pageSummary = savedCities.getOrNull(page)
                                                val isActivePage = pageSummary != null &&
                                                    pageSummary.location.id == activeLocation?.id
                                                val pageUiState = when {
                                                    isActivePage -> forecastState
                                                    pageSummary != null -> {
                                                        val snap = cachedSnapshots[pageSummary.location.id]
                                                        if (snap != null) {
                                                            ForecastUiState.Success(snap)
                                                        } else {
                                                            null
                                                        }
                                                    }
                                                    else -> null
                                                }
                                                if (pageSummary != null && pageUiState != null) {
                                                    val pagePalette = if (pageUiState is ForecastUiState.Success) {
                                                        val pSnap = pageUiState.snapshot
                                                        val pCat = WeatherCodeMapper.toCategory(pSnap.current.weatherCode)
                                                        val pToday = pSnap.daily.firstOrNull()
                                                        remember(
                                                            pCat,
                                                            pSnap.current.isDay,
                                                            pSnap.current.temperatureC,
                                                            pToday?.sunriseIso,
                                                            pToday?.sunsetIso,
                                                            pSnap.location.timezone
                                                        ) {
                                                            val pSolar = SolarLightCycle.compute(
                                                                sunriseIso = pToday?.sunriseIso,
                                                                sunsetIso = pToday?.sunsetIso,
                                                                sunriseLabel = pToday?.sunriseLabel,
                                                                sunsetLabel = pToday?.sunsetLabel,
                                                                timezone = pSnap.location.timezone,
                                                                isDayFallback = pSnap.current.isDay,
                                                                category = pCat
                                                            )
                                                            AtmospherePalettes.resolve(
                                                                category = pCat,
                                                                isDay = pSnap.current.isDay,
                                                                temperatureC = pSnap.current.temperatureC,
                                                                lightPhase = pSolar.phase
                                                            )
                                                        }
                                                    } else palette
                                                    val pageAtmosphere = if (isActivePage) atmosphereState else inactiveAtmosphereState
                                                    CompositionLocalProvider(LocalWeatherAtmosphere provides pageAtmosphere) {
                                                        TodayScreen(
                                                            uiState = pageUiState,
                                                            officialAlerts = if (isActivePage) officialAlertsState.alerts else emptyList(),
                                                            preventiveAlerts = if (isActivePage) preventiveAlerts else emptyList(),
                                                            preferences = preferences,
                                                            palette = pagePalette,
                                                            onRefresh = viewModel::refreshCurrent,
                                                            onOpenCities = { currentTab = AtmosDestination.CITIES },
                                                            onOpenAlerts = { currentTab = AtmosDestination.ALERTS },
                                                            onOpenForecast = { currentTab = AtmosDestination.FORECAST },
                                                            onOpenSettings = { showSettings = true },
                                                            savedCities = savedCities,
                                                            onSelectLocation = { loc -> viewModel.switchToSavedLocation(loc) },
                                                            onShareWeather = { snap ->
                                                                scope.launch {
                                                                    val ok = com.example.ui.share.WeatherShareCardGenerator.shareWeatherCard(
                                                                        context = context,
                                                                        snapshot = snap,
                                                                        tempUnit = preferences.temperatureUnit,
                                                                        palette = pagePalette,
                                                                        windUnit = preferences.windUnit
                                                                    )
                                                                    if (!ok) {
                                                                        viewModel.showStatusMessage("Não foi possível compartilhar agora.")
                                                                    }
                                                                }
                                                            },
                                                            availableUpdate = if (isActivePage) availableUpdate else null,
                                                            showUpdateBanner = isActivePage && availableUpdate != null && !updateBannerDismissed,
                                                            onOpenUpdateDialog = viewModel::openUpdateDialog,
                                                            onDismissUpdateBanner = viewModel::dismissUpdateBanner,
                                                            onScrollProgressChanged = {
                                                                if (isActivePage) scrollDimFraction.floatValue = it
                                                            },
                                                            radarTimeline = radarTimeline,
                                                            radarRepository = viewModel.radarTileRepository,
                                                            onOpenRadar = { showRadar = true },
                                                            ambientAudioEnabled = ambientAudioEnabled,
                                                            onToggleAmbientAudio = viewModel::toggleAmbientAudio,
                                                            diaryEntries = if (isActivePage) diaryEntries else emptyList(),
                                                            skillSummaries = if (isActivePage) skillSummaries else emptyList()
                                                        )
                                                    }
                                                } else if (pageSummary != null) {
                                                    SwipeCityPreviewPage(
                                                        summary = pageSummary,
                                                        tempUnit = preferences.temperatureUnit
                                                    )
                                                }
                                            }
                                        } else {
                                            TodayScreen(
                                                uiState = forecastState,
                                                officialAlerts = officialAlertsState.alerts,
                                                preventiveAlerts = preventiveAlerts,
                                                preferences = preferences,
                                                palette = palette,
                                                onRefresh = viewModel::refreshCurrent,
                                                onOpenCities = { currentTab = AtmosDestination.CITIES },
                                                onOpenAlerts = { currentTab = AtmosDestination.ALERTS },
                                                onOpenForecast = { currentTab = AtmosDestination.FORECAST },
                                                onOpenSettings = { showSettings = true },
                                                savedCities = savedCities,
                                                onSelectLocation = { loc -> viewModel.selectLocation(loc) },
                                                onShareWeather = { snap ->
                                                    scope.launch {
                                                        val ok = com.example.ui.share.WeatherShareCardGenerator.shareWeatherCard(
                                                            context = context,
                                                            snapshot = snap,
                                                            tempUnit = preferences.temperatureUnit,
                                                            palette = palette,
                                                            windUnit = preferences.windUnit
                                                        )
                                                        if (!ok) {
                                                            viewModel.showStatusMessage("Não foi possível compartilhar agora.")
                                                        }
                                                    }
                                                },
                                                availableUpdate = availableUpdate,
                                                showUpdateBanner = availableUpdate != null && !updateBannerDismissed,
                                                onOpenUpdateDialog = viewModel::openUpdateDialog,
                                                onDismissUpdateBanner = viewModel::dismissUpdateBanner,
                                                onScrollProgressChanged = { scrollDimFraction.floatValue = it },
                                                radarTimeline = radarTimeline,
                                                radarRepository = viewModel.radarTileRepository,
                                                onOpenRadar = { showRadar = true },
                                                ambientAudioEnabled = ambientAudioEnabled,
                                                onToggleAmbientAudio = viewModel::toggleAmbientAudio,
                                                diaryEntries = diaryEntries,
                                                skillSummaries = skillSummaries
                                            )
                                        }
                                    }
                                    AtmosDestination.FORECAST -> Column(modifier = Modifier.fillMaxSize()) {
                                        SecondarySkyBackRow(
                                            label = "Voltar ao Tempo",
                                            onBack = { currentTab = AtmosDestination.TODAY }
                                        )
                                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                            ForecastScreen(
                                                uiState = forecastState,
                                                preferences = preferences,
                                                palette = palette,
                                                onOpenRadar = { showRadar = true },
                                                cachedSnapshots = cachedSnapshots
                                            )
                                        }
                                    }
                                    AtmosDestination.ALERTS -> Column(modifier = Modifier.fillMaxSize()) {
                                        SecondarySkyBackRow(
                                            label = "Voltar ao Tempo",
                                            onBack = { currentTab = AtmosDestination.TODAY }
                                        )
                                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                            AlertsScreen(
                                                locationTitle = activeLocation?.displayTitle ?: "Localização",
                                                officialState = officialAlertsState,
                                                preventiveAlerts = preventiveAlerts,
                                                notificationsEnabled = preferences.alertThresholds.notificationsEnabled,
                                                palette = palette,
                                                onConfigureAlerts = { showSettings = true },
                                                naturalEvents = nearbyNaturalEvents
                                            )
                                        }
                                    }
                                    AtmosDestination.CITIES -> CitiesScreen(
                                        searchState = searchState,
                                        savedCities = savedCities,
                                        activeLocationId = activeLocation?.id,
                                        tempUnit = preferences.temperatureUnit,
                                        isLocating = isLocating,
                                        palette = palette,
                                        cachedSnapshots = cachedSnapshots,
                                        onSearchQueryChange = viewModel::onSearchQueryChanged,
                                        onClearSearch = viewModel::clearSearch,
                                        onSelectLocation = { loc ->
                                            viewModel.selectLocation(loc)
                                            currentTab = AtmosDestination.TODAY
                                        },
                                        onRemoveLocation = viewModel::removeLocation,
                                        onUseDeviceLocation = {
                                            if (viewModel.hasLocationPermission()) {
                                                viewModel.fetchDeviceLocationWeather()
                                                currentTab = AtmosDestination.TODAY
                                            } else {
                                                showLocationRationale = true
                                            }
                                        },
                                        onOpenSettings = { showSettings = true },
                                        onBack = { currentTab = AtmosDestination.TODAY }
                                    )
                                }
                            }
                        }

                        // ATMOS sculpted floating pill dock (Agora | Previsão | Alertas | Lugares)
                        if (!isWideScreen && !showSettings && !showAbout && !showRadar && currentTab != AtmosDestination.CITIES) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(
                                        androidx.compose.ui.graphics.Brush.verticalGradient(
                                            0.0f to Color.Transparent,
                                            0.48f to palette.skyTop.copy(alpha = 0.62f),
                                            1.0f to palette.skyTop.copy(alpha = 0.90f)
                                        )
                                    )
                                    .navigationBarsPadding()
                                    .padding(horizontal = 20.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                AtmosFloatingDock(
                                    currentTab = currentTab,
                                    activeAlertCount = activeAlertCount,
                                    palette = palette,
                                    skyTheme = if (useSkyDock) skyGlassTheme else null,
                                    onSelectTab = { dest ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        currentTab = dest
                                    }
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

@Composable
private fun SwipeCityPreviewPage(
    summary: com.example.domain.model.CitySummary,
    tempUnit: com.example.domain.model.TemperatureUnit
) {
    val cat = summary.weatherCode?.let { WeatherCodeMapper.toCategory(it) } ?: WeatherCategory.CLEAR
    val pageTheme = remember(cat, summary.isDay) {
        com.example.ui.components.SkyGlassThemes.resolve(cat, summary.isDay)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (summary.location.isFromGps) {
                Icon(
                    imageVector = Icons.Rounded.NearMe,
                    contentDescription = null,
                    tint = pageTheme.accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = summary.location.name,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 20.sp
                ),
                color = pageTheme.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = summary.temperatureC?.let {
                        com.example.domain.model.HumanSummaryGenerator.formatTemperature(it, tempUnit)
                    } ?: "--",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 92.sp,
                        lineHeight = 88.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-4.2).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = pageTheme.inkPrimary
                )
                Text(
                    text = summary.weatherCode?.let {
                        WeatherCodeMapper.toLabel(it, summary.isDay)
                    } ?: "Carregando…",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp
                    ),
                    color = pageTheme.inkSecondary
                )
            }
            summary.weatherCode?.let { code ->
                com.example.ui.components.SkyGlassIcon(
                    weatherCode = code,
                    isDay = summary.isDay,
                    size = 92.dp
                )
            }
        }
    }
}

@Composable
private fun SecondarySkyBackRow(
    label: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.material3.TextButton(
            onClick = onBack,
            modifier = Modifier.testTag("secondary_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = label,
                tint = Color(0xFFFAF7F2),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = Color(0xFFFAF7F2)
            )
        }
    }
}

@Composable
private fun AtmosFloatingDock(
    currentTab: AtmosDestination,
    activeAlertCount: Int,
    palette: AtmosphericPalette,
    skyTheme: com.example.ui.components.SkyGlassTheme? = null,
    onSelectTab: (AtmosDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val destinations = remember {
        listOf(
            Triple(AtmosDestination.TODAY, "Agora", "nav_today"),
            Triple(AtmosDestination.FORECAST, "Previsão", "nav_forecast"),
            Triple(AtmosDestination.ALERTS, "Alertas", "nav_alerts"),
            Triple(AtmosDestination.CITIES, "Lugares", "nav_cities")
        )
    }
    val dockBg = skyTheme?.dockFill ?: palette.skyTop.copy(alpha = 0.92f)
    val dockBorder = skyTheme?.cardBorder ?: palette.textPrimary.copy(alpha = 0.22f)
    val activeBg = skyTheme?.dockActiveBg ?: palette.textPrimary
    val activeInk = skyTheme?.dockActiveInk ?: palette.skyTop
    val inactiveInk = skyTheme?.inkMuted ?: palette.textSecondary.copy(alpha = 0.86f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .clip(CircleShape)
            .background(dockBg)
            .border(0.6.dp, dockBorder, CircleShape)
            .padding(horizontal = 5.dp, vertical = 5.dp)
            .testTag("floating_bottom_nav"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        destinations.forEach { (dest, label, tag) ->
            val selected = dest == currentTab
            val icon = when (dest) {
                AtmosDestination.TODAY -> if (selected) Icons.Rounded.WbSunny else Icons.Outlined.WbSunny
                AtmosDestination.FORECAST -> if (selected) Icons.Rounded.Schedule else Icons.Outlined.Schedule
                AtmosDestination.ALERTS -> if (selected) Icons.Rounded.Notifications else Icons.Outlined.Notifications
                AtmosDestination.CITIES -> if (selected) Icons.Rounded.Place else Icons.Outlined.Place
            }
            val bg = if (selected) activeBg else Color.Transparent
            val fg = if (selected) activeInk else inactiveInk

            Row(
                modifier = Modifier
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(bg)
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = androidx.compose.material3.ripple(
                            color = activeInk.copy(alpha = 0.14f)
                        ),
                        onClick = { onSelectTab(dest) }
                    )
                    .padding(horizontal = if (selected) 16.dp else 15.dp)
                    .testTag(tag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = fg,
                        modifier = Modifier.size(19.dp)
                    )
                    if (dest == AtmosDestination.ALERTS && activeAlertCount > 0 && !selected) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .align(Alignment.TopEnd)
                                .clip(CircleShape)
                                .background(AtmosAlertAmber)
                        )
                    }
                }
                if (selected) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = com.example.ui.theme.InterFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        ),
                        color = fg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun AtmosSideRail(
    currentTab: AtmosDestination,
    activeAlertCount: Int,
    palette: AtmosphericPalette,
    skyTheme: com.example.ui.components.SkyGlassTheme? = null,
    onSelectTab: (AtmosDestination) -> Unit
) {
    val destinations = remember {
        listOf(
            AtmosDestination.TODAY to "Agora",
            AtmosDestination.FORECAST to "Previsão",
            AtmosDestination.ALERTS to "Alertas",
            AtmosDestination.CITIES to "Lugares"
        )
    }
    val railBg = skyTheme?.dockFill ?: Color.Transparent
    val activeBg = skyTheme?.dockActiveBg ?: palette.textPrimary
    val activeInk = skyTheme?.dockActiveInk ?: palette.skyTop
    val inactiveInk = skyTheme?.inkMuted ?: palette.textMuted

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(92.dp)
            .background(railBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(vertical = 20.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        destinations.forEach { (dest, label) ->
            val selected = dest == currentTab
            val icon = when (dest) {
                AtmosDestination.TODAY -> if (selected) Icons.Rounded.WbSunny else Icons.Outlined.WbSunny
                AtmosDestination.FORECAST -> if (selected) Icons.Rounded.Schedule else Icons.Outlined.Schedule
                AtmosDestination.ALERTS -> if (selected) Icons.Rounded.Notifications else Icons.Outlined.Notifications
                AtmosDestination.CITIES -> if (selected) Icons.Rounded.Place else Icons.Outlined.Place
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (selected) activeBg else Color.Transparent)
                    .clickable { onSelectTab(dest) }
                    .testTag("rail_${dest.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) activeInk else inactiveInk,
                            modifier = Modifier.size(21.dp)
                        )
                        if (dest == AtmosDestination.ALERTS && activeAlertCount > 0 && !selected) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .align(Alignment.TopEnd)
                                    .clip(CircleShape)
                                    .background(AtmosAlertAmber)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = com.example.ui.theme.InterFont,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (selected) activeInk else inactiveInk
                    )
                }
            }
        }
    }
}
