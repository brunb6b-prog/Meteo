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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Notifications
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.domain.model.ForecastUiState
import com.example.domain.model.WeatherCategory
import com.example.domain.model.WeatherCodeMapper
import com.example.ui.AtmosDestination
import com.example.ui.AtmosViewModel
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.AtmospherePalettes
import com.example.ui.components.AtmosphericBackground
import com.example.ui.components.AtmosphericPalette
import com.example.ui.components.LiquidGlassCard
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.CitiesScreen
import com.example.ui.screens.ForecastScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.AtmosAlertAmber
import com.example.ui.theme.AtmosTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AtmosTheme {
                AtmosApp()
            }
        }
    }
}

@Composable
private fun AtmosApp(viewModel: AtmosViewModel = viewModel()) {
    val forecastState by viewModel.forecastState.collectAsStateWithLifecycle()
    val officialAlertsState by viewModel.officialAlertsState.collectAsStateWithLifecycle()
    val preventiveAlerts by viewModel.preventiveAlerts.collectAsStateWithLifecycle()
    val activeAlertCount by viewModel.activeAlertCount.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val savedCities by viewModel.savedCities.collectAsStateWithLifecycle()
    val activeLocation by viewModel.activeLocation.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val isLocating by viewModel.isLocating.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()
    val showUpdateDialog by viewModel.showUpdateDialog.collectAsStateWithLifecycle()
    val updateBannerDismissed by viewModel.updateBannerDismissed.collectAsStateWithLifecycle()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current

    var currentTab by remember { mutableStateOf(AtmosDestination.TODAY) }
    var showSettings by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showLocationRationale by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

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

    if (!showSettings && !showAbout && currentTab != AtmosDestination.TODAY) {
        BackHandler { currentTab = AtmosDestination.TODAY }
    }

    val snapshot = (forecastState as? ForecastUiState.Success)?.snapshot
    val category = snapshot?.let { WeatherCodeMapper.toCategory(it.current.weatherCode) }
        ?: WeatherCategory.CLEAR
    val isDay = snapshot?.current?.isDay ?: true
    val tempC = snapshot?.current?.temperatureC ?: 22.0
    val windKmh = snapshot?.current?.windSpeedKmh ?: 10.0
    val palette = remember(category, isDay, tempC) {
        AtmospherePalettes.resolve(category = category, isDay = isDay, temperatureC = tempC)
    }

    if (showLocationRationale) {
        AlertDialog(
            onDismissRequest = { showLocationRationale = false },
            containerColor = Color(0xFF142235),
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
                        contentColor = Color(0xFF0A1420)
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

    Box(modifier = Modifier.fillMaxSize()) {
        // Dynamic 60fps atmospheric background behind all Liquid Glass surfaces
        AtmosphericBackground(
            category = category,
            isDay = isDay,
            windSpeedKmh = windKmh,
            palette = palette,
            userReducedMotion = preferences.reducedMotion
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
                            onSelectTab = { currentTab = it }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .statusBarsPadding(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val routeKey = when {
                            showAbout -> "about"
                            showSettings -> "settings"
                            else -> "tab_${currentTab.name}"
                        }
                        AnimatedContent(
                            targetState = routeKey,
                            transitionSpec = {
                                val enteringSub = targetState == "settings" || targetState == "about"
                                val leavingSub = initialState == "settings" || initialState == "about"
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
                            if (key == "about") {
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
                                    onClearCache = viewModel::clearLocalCache
                                )
                            } else {
                                val tab = AtmosDestination.entries.firstOrNull { "tab_${it.name}" == key }
                                    ?: currentTab
                                when (tab) {
                                    AtmosDestination.TODAY -> TodayScreen(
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
                                                    palette = palette
                                                )
                                                if (!ok) {
                                                    viewModel.showStatusMessage("Não foi possível compartilhar agora.")
                                                }
                                            }
                                        },
                                        availableUpdate = availableUpdate,
                                        showUpdateBanner = availableUpdate != null && !updateBannerDismissed,
                                        onOpenUpdateDialog = viewModel::openUpdateDialog,
                                        onDismissUpdateBanner = viewModel::dismissUpdateBanner
                                    )
                                    AtmosDestination.FORECAST -> ForecastScreen(
                                        uiState = forecastState,
                                        preferences = preferences,
                                        palette = palette
                                    )
                                    AtmosDestination.ALERTS -> AlertsScreen(
                                        locationTitle = activeLocation?.displayTitle ?: "Localização",
                                        officialState = officialAlertsState,
                                        preventiveAlerts = preventiveAlerts,
                                        notificationsEnabled = preferences.alertThresholds.notificationsEnabled,
                                        palette = palette,
                                        onConfigureAlerts = { showSettings = true }
                                    )
                                    AtmosDestination.CITIES -> CitiesScreen(
                                        searchState = searchState,
                                        savedCities = savedCities,
                                        activeLocationId = activeLocation?.id,
                                        tempUnit = preferences.temperatureUnit,
                                        isLocating = isLocating,
                                        palette = palette,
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
                                        }
                                    )
                                }
                            }
                        }

                        // Floating Liquid Glass bottom navigation pill for compact/medium screens
                        if (!isWideScreen && !showSettings && !showAbout) {
                            AtmosFloatingBottomBar(
                                currentTab = currentTab,
                                activeAlertCount = activeAlertCount,
                                reducedMotion = preferences.reducedMotion,
                                palette = palette,
                                onSelectTab = { currentTab = it },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(horizontal = 18.dp, vertical = 14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AtmosFloatingBottomBar(
    currentTab: AtmosDestination,
    activeAlertCount: Int,
    reducedMotion: Boolean,
    palette: AtmosphericPalette,
    onSelectTab: (AtmosDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        palette = palette,
        shape = RoundedCornerShape(34.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
        emphasis = 1.25f,
        reducedMotion = reducedMotion,
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 390.dp)
            .testTag("floating_bottom_nav")
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val count = AtmosDestination.entries.size
            val slotWidth = maxWidth / count
            val density = androidx.compose.ui.platform.LocalDensity.current
            val targetOffsetPx = with(density) { (slotWidth * currentTab.ordinal).toPx() }
            val indicatorOffsetPx by androidx.compose.animation.core.animateFloatAsState(
                targetValue = targetOffsetPx,
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = 0.82f,
                    stiffness = 400f
                ),
                label = "dockIndicatorOffset"
            )

            // Sleek active accent-tinted pill behind active tab (GPU translation)
            Box(
                modifier = Modifier
                    .width(slotWidth)
                    .height(50.dp)
                    .graphicsLayer { translationX = indicatorOffsetPx }
                    .clip(RoundedCornerShape(26.dp))
                    .background(palette.accent.copy(alpha = 0.18f))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AtmosDestination.entries.forEach { dest ->
                    val selected = dest == currentTab
                    val icon = when (dest) {
                        AtmosDestination.TODAY -> if (selected) Icons.Rounded.WbSunny else Icons.Outlined.WbSunny
                        AtmosDestination.FORECAST -> if (selected) Icons.Rounded.CalendarMonth else Icons.Outlined.CalendarMonth
                        AtmosDestination.ALERTS -> if (selected) Icons.Rounded.Notifications else Icons.Outlined.Notifications
                        AtmosDestination.CITIES -> if (selected) Icons.Rounded.LocationCity else Icons.Outlined.LocationCity
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .clickable(
                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                indication = null
                            ) { onSelectTab(dest) }
                            .testTag("nav_${dest.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = dest.label,
                                    tint = if (selected) palette.accent else palette.textMuted,
                                    modifier = Modifier.size(21.dp)
                                )
                                if (dest == AtmosDestination.ALERTS && activeAlertCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .align(Alignment.TopEnd)
                                            .clip(CircleShape)
                                            .background(AtmosAlertAmber)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = dest.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = if (selected) palette.accent else palette.textMuted
                            )
                        }
                    }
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
    onSelectTab: (AtmosDestination) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(92.dp)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(vertical = 20.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AtmosDestination.entries.forEach { dest ->
            val selected = dest == currentTab
            val icon = when (dest) {
                AtmosDestination.TODAY -> if (selected) Icons.Rounded.WbSunny else Icons.Outlined.WbSunny
                AtmosDestination.FORECAST -> if (selected) Icons.Rounded.CalendarMonth else Icons.Outlined.CalendarMonth
                AtmosDestination.ALERTS -> if (selected) Icons.Rounded.Notifications else Icons.Outlined.Notifications
                AtmosDestination.CITIES -> if (selected) Icons.Rounded.LocationCity else Icons.Outlined.LocationCity
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (selected) Color.White.copy(alpha = 0.18f) else Color.Transparent)
                    .clickable { onSelectTab(dest) }
                    .testTag("rail_${dest.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box {
                        Icon(
                            imageVector = icon,
                            contentDescription = dest.label,
                            tint = if (selected) palette.textPrimary else palette.textMuted,
                            modifier = Modifier.size(22.dp)
                        )
                        if (dest == AtmosDestination.ALERTS && activeAlertCount > 0) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .align(Alignment.TopEnd)
                                    .clip(CircleShape)
                                    .background(AtmosAlertAmber)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = dest.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) palette.textPrimary else palette.textMuted
                    )
                }
            }
        }
    }
}
