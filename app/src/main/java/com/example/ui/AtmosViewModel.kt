package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.security.WeatherSecurityValidator
import com.example.data.local.AtmosDatabase
import com.example.data.local.AtmosPreferencesStore
import com.example.data.repository.AppUpdateCheckResult
import com.example.data.repository.AppUpdateChecker
import com.example.data.repository.AppUpdateInfo
import com.example.data.repository.LocationProvider
import com.example.data.repository.NaturalEventItem
import com.example.data.repository.NaturalEventsRepository
import com.example.data.repository.RadarTileRepository
import com.example.data.repository.RadarTimeline
import com.example.data.repository.WeatherRepository
import com.example.domain.model.AlertSeverity
import com.example.domain.model.AlertThresholds
import com.example.domain.model.CitySummary
import com.example.domain.model.ForecastModel
import com.example.domain.model.ForecastUiState
import com.example.domain.model.OfficialAlert
import com.example.domain.model.OfficialFeedStatus
import com.example.domain.model.PreventiveAlert
import com.example.domain.model.PreventiveAlertEvaluator
import com.example.domain.model.RainSoonEvaluator
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.UserPreferences
import com.example.domain.model.WeatherLocation
import com.example.domain.model.WindUnit
import com.example.notifications.AtmosNotifier
import com.example.widget.AtmosWidgetUpdater
import com.example.workers.WeatherSyncScheduler
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AtmosDestination(val label: String) {
    TODAY("Hoje"),
    FORECAST("Previsão"),
    ALERTS("Avisos"),
    CITIES("Cidades")
}

data class SearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val results: List<WeatherLocation> = emptyList(),
    val errorMessage: String? = null
)

data class OfficialAlertsUiState(
    val isLoading: Boolean = false,
    val status: OfficialFeedStatus = OfficialFeedStatus.NONE_ACTIVE,
    val alerts: List<OfficialAlert> = emptyList(),
    val sourceLabel: String = "",
    val fetchedAtEpochMs: Long = 0L
)

@OptIn(FlowPreview::class)
class AtmosViewModel(
    application: Application,
    private val repository: WeatherRepository,
    private val preferencesStore: AtmosPreferencesStore,
    private val locationProvider: LocationProvider,
    private val notifier: AtmosNotifier,
    private val updateChecker: AppUpdateChecker = AppUpdateChecker(),
    val radarTileRepository: RadarTileRepository = RadarTileRepository(),
    private val naturalEventsRepository: NaturalEventsRepository = NaturalEventsRepository()
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application = application,
        repository = WeatherRepository(AtmosDatabase.getInstance(application).atmosDao()),
        preferencesStore = AtmosPreferencesStore(application),
        locationProvider = LocationProvider(application),
        notifier = AtmosNotifier(application),
        updateChecker = AppUpdateChecker(),
        radarTileRepository = RadarTileRepository(),
        naturalEventsRepository = NaturalEventsRepository()
    )

    private val _forecastState = MutableStateFlow<ForecastUiState>(ForecastUiState.Loading)
    val forecastState: StateFlow<ForecastUiState> = _forecastState.asStateFlow()

    private val _officialAlertsState = MutableStateFlow(OfficialAlertsUiState())
    val officialAlertsState: StateFlow<OfficialAlertsUiState> = _officialAlertsState.asStateFlow()

    private val _activeLocation = MutableStateFlow<WeatherLocation?>(null)
    val activeLocation: StateFlow<WeatherLocation?> = _activeLocation.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isLocating = MutableStateFlow(false)
    val isLocating: StateFlow<Boolean> = _isLocating.asStateFlow()

    private val _availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdate: StateFlow<AppUpdateInfo?> = _availableUpdate.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private val _updateBannerDismissed = MutableStateFlow(false)
    val updateBannerDismissed: StateFlow<Boolean> = _updateBannerDismissed.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val _radarTimeline = MutableStateFlow<RadarTimeline?>(null)
    val radarTimeline: StateFlow<RadarTimeline?> = _radarTimeline.asStateFlow()

    private val _isLoadingRadar = MutableStateFlow(false)
    val isLoadingRadar: StateFlow<Boolean> = _isLoadingRadar.asStateFlow()

    private val _nearbyNaturalEvents = MutableStateFlow<List<NaturalEventItem>>(emptyList())
    val nearbyNaturalEvents: StateFlow<List<NaturalEventItem>> = _nearbyNaturalEvents.asStateFlow()

    private val _ambientAudioEnabled = MutableStateFlow(false)
    val ambientAudioEnabled: StateFlow<Boolean> = _ambientAudioEnabled.asStateFlow()

    private val _diaryEntries = MutableStateFlow<List<com.example.data.local.WeatherDiaryEntity>>(emptyList())
    val diaryEntries: StateFlow<List<com.example.data.local.WeatherDiaryEntity>> = _diaryEntries.asStateFlow()

    private val _skillSummaries = MutableStateFlow<List<com.example.domain.verification.ModelSkillSummary>>(emptyList())
    val skillSummaries: StateFlow<List<com.example.domain.verification.ModelSkillSummary>> = _skillSummaries.asStateFlow()

    private val _memoryDiagnostics = MutableStateFlow(com.example.data.repository.MemoryDiagnostics())
    val memoryDiagnostics: StateFlow<com.example.data.repository.MemoryDiagnostics> = _memoryDiagnostics.asStateFlow()

    private val searchQueryFlow = MutableStateFlow("")
    private var lastNotifiedAlertKey: String? = null
    private var lastUpdateCheckEpochMs: Long = 0L
    private var activeLoadJob: Job? = null

    val preferences: StateFlow<UserPreferences> = preferencesStore.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPreferences()
        )

    val savedCities: StateFlow<List<CitySummary>> = repository.savedCitySummaries
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val cachedSnapshots: StateFlow<Map<String, com.example.domain.model.WeatherSnapshot>> =
        repository.cachedSnapshotsByLocationId
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyMap()
            )

    val preventiveAlerts: StateFlow<List<PreventiveAlert>> = combine(
        _forecastState,
        preferences
    ) { state, prefs ->
        if (state is ForecastUiState.Success) {
            PreventiveAlertEvaluator.evaluate(state.snapshot, prefs.alertThresholds)
        } else {
            emptyList()
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val activeAlertCount: StateFlow<Int> = combine(
        _officialAlertsState,
        preventiveAlerts
    ) { official, preventive ->
        official.alerts.size + preventive.size
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    init {
        viewModelScope.launch {
            val initialPrefs = preferencesStore.preferencesFlow.first()
            WeatherSyncScheduler.syncSchedules(getApplication(), initialPrefs)
            val initialLocation = repository.ensureDefaultLocation()
            _activeLocation.value = initialLocation
            loadWeatherFor(
                location = initialLocation,
                showLoadingIfEmpty = true,
                modelOverride = initialPrefs.forecastModel
            )
            checkForAppUpdate(userInitiated = false)
        }

        viewModelScope.launch {
            searchQueryFlow
                .debounce(240L)
                .distinctUntilChanged()
                .collectLatest { query ->
                    executeCitySearch(query)
                }
        }

        viewModelScope.launch {
            _activeLocation.collectLatest { loc ->
                if (loc == null) {
                    _diaryEntries.value = emptyList()
                    _skillSummaries.value = emptyList()
                } else {
                    val key = WeatherSecurityValidator.locationKey(loc.latitude, loc.longitude)
                    _skillSummaries.value = runCatching { repository.memoryRepository.getSkillSummaries(key) }
                        .getOrDefault(emptyList())
                    _memoryDiagnostics.value = runCatching { repository.memoryRepository.getDiagnostics() }
                        .getOrDefault(com.example.data.repository.MemoryDiagnostics())
                    repository.memoryRepository.observeDiary(key).collectLatest { rows ->
                        _diaryEntries.value = rows
                    }
                }
            }
        }
    }

    fun checkForAppUpdateIfStale(maxAgeMs: Long = 15 * 60 * 1000L) {
        val now = System.currentTimeMillis()
        if (now - lastUpdateCheckEpochMs >= maxAgeMs) {
            checkForAppUpdate(userInitiated = false)
        }
    }

    fun checkForAppUpdate(userInitiated: Boolean = true) {
        if (_isCheckingUpdate.value) return
        viewModelScope.launch {
            _isCheckingUpdate.value = true
            lastUpdateCheckEpochMs = System.currentTimeMillis()
            try {
                when (val result = updateChecker.checkForUpdate()) {
                    is AppUpdateCheckResult.UpdateAvailable -> {
                        val isNewVersion = _availableUpdate.value?.latestVersion != result.info.latestVersion
                        _availableUpdate.value = result.info
                        if (isNewVersion) {
                            _updateBannerDismissed.value = false
                        }
                        if (userInitiated) {
                            _showUpdateDialog.value = true
                        }
                    }
                    is AppUpdateCheckResult.UpToDate -> {
                        _availableUpdate.value = null
                        _showUpdateDialog.value = false
                        if (userInitiated) {
                            _statusBanner.value = "Você já está na versão mais recente (${result.latestPublishedVersion})."
                        }
                    }
                    is AppUpdateCheckResult.NoPublicRelease -> {
                        _availableUpdate.value = null
                        _showUpdateDialog.value = false
                        if (userInitiated) {
                            _statusBanner.value = "Nenhuma versão pública encontrada. Confira se o repositório está público."
                        }
                    }
                    is AppUpdateCheckResult.Unavailable -> {
                        if (userInitiated) {
                            _statusBanner.value = "Não foi possível verificar atualizações agora."
                        }
                    }
                }
            } finally {
                _isCheckingUpdate.value = false
            }
        }
    }

    fun openUpdateDialog() {
        if (_availableUpdate.value != null) {
            _showUpdateDialog.value = true
        }
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
    }

    fun dismissUpdateBanner() {
        _updateBannerDismissed.value = true
    }

    fun toggleAmbientAudio() {
        _ambientAudioEnabled.value = !_ambientAudioEnabled.value
    }

    fun refreshRadar(forceRefresh: Boolean = true) {
        if (_isLoadingRadar.value) return
        viewModelScope.launch {
            _isLoadingRadar.value = true
            try {
                _radarTimeline.value = radarTileRepository.getRadarTimeline(forceRefresh = forceRefresh)
            } finally {
                _isLoadingRadar.value = false
            }
        }
    }

    fun refreshCurrent() {
        val current = _activeLocation.value ?: return
        repository.resetNetworkBreakers()
        loadWeatherFor(current, showLoadingIfEmpty = false, forceRefresh = true)
        refreshRadar(forceRefresh = true)
        checkForAppUpdateIfStale(maxAgeMs = 60_000L)
    }

    fun selectLocation(location: WeatherLocation, saveAsPrimary: Boolean = true) {
        viewModelScope.launch {
            repository.saveLocation(location, makePrimary = saveAsPrimary)
            preferencesStore.setSelectedLocationId(location.id)
            _activeLocation.value = location
            _searchState.value = SearchUiState()
            searchQueryFlow.value = ""
            loadWeatherFor(location, showLoadingIfEmpty = true)
        }
    }

    /**
     * Switches the active city without mutating Room ordering so HorizontalPager
     * stays completely stable during swipes and dot taps.
     */
    fun switchToSavedLocation(location: WeatherLocation) {
        if (_activeLocation.value?.id == location.id) return
        viewModelScope.launch {
            preferencesStore.setSelectedLocationId(location.id)
            _activeLocation.value = location
            _searchState.value = SearchUiState()
            searchQueryFlow.value = ""
            val cached = cachedSnapshots.value[location.id]
            if (cached != null) {
                _forecastState.value = ForecastUiState.Success(cached, isRefreshing = true)
                loadWeatherFor(location, showLoadingIfEmpty = false)
            } else {
                loadWeatherFor(location, showLoadingIfEmpty = true)
            }
        }
    }

    fun removeLocation(locationId: String) {
        viewModelScope.launch {
            val wasActive = _activeLocation.value?.id == locationId
            repository.deleteLocation(locationId)
            if (wasActive) {
                val next = repository.ensureDefaultLocation()
                _activeLocation.value = next
                loadWeatherFor(next, showLoadingIfEmpty = false)
            }
        }
    }

    fun onSearchQueryChanged(rawQuery: String) {
        val sanitized = rawQuery.take(80)
        val hasMinChars = sanitized.trim().length >= 2
        _searchState.value = _searchState.value.copy(
            query = sanitized,
            isSearching = hasMinChars,
            errorMessage = null
        )
        searchQueryFlow.value = sanitized
    }

    fun clearSearch() {
        _searchState.value = SearchUiState()
        searchQueryFlow.value = ""
    }

    private suspend fun executeCitySearch(rawQuery: String) {
        val clean = WeatherSecurityValidator.sanitizeSearchQuery(rawQuery)
        if (clean.length < 2) {
            _searchState.value = _searchState.value.copy(
                isSearching = false,
                results = emptyList(),
                errorMessage = null
            )
            return
        }
        _searchState.value = _searchState.value.copy(isSearching = true, errorMessage = null)
        repository.searchCities(clean)
            .onSuccess { results ->
                _searchState.value = _searchState.value.copy(
                    isSearching = false,
                    results = results,
                    errorMessage = if (results.isEmpty()) "Nenhuma cidade encontrada para \"$clean\"." else null
                )
            }
            .onFailure { error ->
                _searchState.value = _searchState.value.copy(
                    isSearching = false,
                    results = emptyList(),
                    errorMessage = WeatherSecurityValidator.toUserSafeErrorMessage(error)
                )
            }
    }

    fun fetchDeviceLocationWeather() {
        viewModelScope.launch {
            _isLocating.value = true
            try {
                when (val outcome = locationProvider.getCurrentLocationOutcome()) {
                    is com.example.data.repository.LocationFetchOutcome.Success -> {
                        selectLocation(outcome.location, saveAsPrimary = true)
                        _statusBanner.value = "Localização atualizada: ${outcome.location.name}."
                    }
                    is com.example.data.repository.LocationFetchOutcome.GpsDisabled -> {
                        _statusBanner.value = "Ative a localização (GPS) nas configurações do celular para usar este recurso."
                    }
                    is com.example.data.repository.LocationFetchOutcome.PermissionMissing -> {
                        _statusBanner.value = "Permita o acesso à localização para detectar seu bairro automaticamente."
                    }
                    is com.example.data.repository.LocationFetchOutcome.Unavailable -> {
                        _statusBanner.value = "Sinal de localização indisponível agora. Tente ao ar livre ou busque sua cidade."
                    }
                }
            } finally {
                _isLocating.value = false
            }
        }
    }

    fun hasLocationPermission(): Boolean = locationProvider.hasLocationPermission()

    fun hasNotificationPermission(): Boolean = notifier.hasNotificationPermission()

    fun consumeStatusBanner() {
        _statusBanner.value = null
    }

    fun setTemperatureUnit(unit: TemperatureUnit) {
        viewModelScope.launch {
            preferencesStore.setTemperatureUnit(unit)
            val snap = (_forecastState.value as? ForecastUiState.Success)?.snapshot
            if (snap != null) {
                runCatching {
                    AtmosWidgetUpdater.saveSnapshotAndRefreshAll(
                        getApplication(),
                        snap,
                        unit,
                        preferences.value.translucentWidgets
                    )
                }
            }
        }
    }

    fun setWindUnit(unit: WindUnit) {
        viewModelScope.launch { preferencesStore.setWindUnit(unit) }
    }

    fun setPressureUnit(unit: com.example.domain.model.PressureUnit) {
        viewModelScope.launch { preferencesStore.setPressureUnit(unit) }
    }

    fun setVisibilityUnit(unit: com.example.domain.model.VisibilityUnit) {
        viewModelScope.launch { preferencesStore.setVisibilityUnit(unit) }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setReducedMotion(enabled) }
    }

    fun setCompactTodayLayout(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setCompactTodayLayout(enabled) }
    }

    fun setBackgroundSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setBackgroundSyncEnabled(enabled)
            WeatherSyncScheduler.syncSchedules(
                getApplication(),
                preferences.value.copy(backgroundSyncEnabled = enabled)
            )
        }
    }

    fun setDataSaverEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setDataSaverEnabled(enabled)
        }
    }

    fun exportDiagnostics(format: String) {
        viewModelScope.launch {
            val diag = runCatching { repository.memoryRepository.getDiagnostics() }
                .getOrDefault(_memoryDiagnostics.value)
            _memoryDiagnostics.value = diag
            val snap = (_forecastState.value as? ForecastUiState.Success)?.snapshot
            val content = if (format.equals("csv", ignoreCase = true)) {
                com.example.core.diagnostics.WeatherDiagnosticsExporter.buildCsvReport(
                    diagnostics = diag,
                    skillSummaries = _skillSummaries.value
                )
            } else {
                com.example.core.diagnostics.WeatherDiagnosticsExporter.buildJsonReport(
                    diagnostics = diag,
                    skillSummaries = _skillSummaries.value,
                    snapshot = snap
                )
            }
            val ok = com.example.core.diagnostics.WeatherDiagnosticsExporter.shareReport(
                context = getApplication(),
                format = format,
                content = content
            )
            if (!ok) {
                _statusBanner.value = "Não foi possível exportar o relatório agora."
            }
        }
    }

    fun setTranslucentWidgets(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setTranslucentWidgets(enabled)
            runCatching { AtmosWidgetUpdater.setTranslucentAndRefresh(getApplication(), enabled) }
        }
    }

    fun setForecastModel(model: ForecastModel) {
        viewModelScope.launch {
            preferencesStore.setForecastModel(model)
            _activeLocation.value?.let { location ->
                repository.resetNetworkBreakers()
                loadWeatherFor(
                    location = location,
                    showLoadingIfEmpty = false,
                    modelOverride = model,
                    forceRefresh = true
                )
            }
        }
    }

    fun showStatusMessage(message: String) {
        _statusBanner.value = message
    }

    fun updateAlertThresholds(thresholds: AlertThresholds) {
        viewModelScope.launch {
            preferencesStore.updateAlertThresholds(thresholds)
            WeatherSyncScheduler.syncSchedules(
                getApplication(),
                preferences.value.copy(alertThresholds = thresholds)
            )
            val snap = (_forecastState.value as? ForecastUiState.Success)?.snapshot
            if (snap != null) {
                notifier.updateOngoingLiveNotification(
                    snapshot = snap,
                    tempUnit = preferences.value.temperatureUnit,
                    enabled = thresholds.ongoingLiveEnabled
                )
            }
        }
    }

    fun clearLocalCache() {
        viewModelScope.launch {
            repository.clearLocalCache()
            _statusBanner.value = "Dados salvos removidos."
            _activeLocation.value?.let { loadWeatherFor(it, showLoadingIfEmpty = false) }
        }
    }

    private fun loadWeatherFor(
        location: WeatherLocation,
        showLoadingIfEmpty: Boolean,
        modelOverride: ForecastModel? = null,
        forceRefresh: Boolean = false
    ) {
        activeLoadJob?.cancel()
        activeLoadJob = viewModelScope.launch {
            val currentPrefs = runCatching { preferencesStore.preferencesFlow.first() }
                .getOrDefault(UserPreferences())
            val activeModel = modelOverride ?: currentPrefs.forecastModel
            val dataSaver = currentPrefs.dataSaverEnabled

            val cached = repository.getCachedSnapshot(location)
            val isFreshCache = !forceRefresh && cached != null &&
                WeatherRepository.isSnapshotFresh(
                    fetchedAtEpochMs = cached.fetchedAtEpochMs,
                    cachedModelLabel = cached.modelLabel,
                    requestedModel = activeModel
                )
            if (cached != null) {
                _forecastState.value = ForecastUiState.Success(
                    snapshot = cached.copy(isFromCache = !isFreshCache),
                    isRefreshing = !isFreshCache,
                    offlineNotice = null
                )
            } else if (showLoadingIfEmpty || _forecastState.value !is ForecastUiState.Success) {
                _forecastState.value = ForecastUiState.Loading
            } else {
                val current = _forecastState.value as ForecastUiState.Success
                _forecastState.value = current.copy(isRefreshing = true)
            }

            launch {
                _officialAlertsState.value = _officialAlertsState.value.copy(isLoading = true)
                val officialResult = repository.fetchOfficialAlerts(location, forceRefresh = forceRefresh)
                _officialAlertsState.value = OfficialAlertsUiState(
                    isLoading = false,
                    status = officialResult.status,
                    alerts = officialResult.alerts,
                    sourceLabel = officialResult.sourceLabel,
                    fetchedAtEpochMs = officialResult.fetchedAtEpochMs
                )
            }

            launch {
                _nearbyNaturalEvents.value = naturalEventsRepository.getNearbyEvents(
                    latitude = location.latitude,
                    longitude = location.longitude
                )
            }

            launch {
                if (_radarTimeline.value == null || forceRefresh) {
                    _isLoadingRadar.value = true
                    try {
                        _radarTimeline.value = radarTileRepository.getRadarTimeline(forceRefresh = forceRefresh)
                    } finally {
                        _isLoadingRadar.value = false
                    }
                }
            }

            repository.fetchWeather(
                location = location,
                forecastModel = activeModel,
                forceRefresh = forceRefresh,
                dataSaver = dataSaver
            )
                .onSuccess { result ->
                    _forecastState.value = ForecastUiState.Success(
                        snapshot = result.snapshot,
                        isRefreshing = false,
                        offlineNotice = result.offlineNotice
                    )
                    launch {
                        _memoryDiagnostics.value = runCatching {
                            repository.memoryRepository.getDiagnostics()
                        }.getOrDefault(_memoryDiagnostics.value)
                    }
                    notifier.updateOngoingLiveNotification(
                        snapshot = result.snapshot,
                        tempUnit = preferences.value.temperatureUnit,
                        enabled = preferences.value.alertThresholds.ongoingLiveEnabled
                    )
                    runCatching {
                        AtmosWidgetUpdater.saveSnapshotAndRefreshAll(
                            getApplication(),
                            result.snapshot,
                            preferences.value.temperatureUnit,
                            preferences.value.translucentWidgets
                        )
                    }
                    maybeDispatchSmartNotifications(result.snapshot)
                }
                .onFailure { error ->
                    if (cached == null) {
                        _forecastState.value = ForecastUiState.Error(
                            userMessage = WeatherSecurityValidator.toUserSafeErrorMessage(error)
                        )
                    } else {
                        _forecastState.value = ForecastUiState.Success(
                            snapshot = cached,
                            isRefreshing = false,
                            offlineNotice = "Modo offline · ${WeatherSecurityValidator.toUserSafeErrorMessage(error)}"
                        )
                    }
                }
        }
    }

    private suspend fun maybeDispatchSmartNotifications(snapshot: com.example.domain.model.WeatherSnapshot) {
        val prefs = preferences.value
        if (!prefs.alertThresholds.notificationsEnabled || !notifier.hasNotificationPermission()) {
            return
        }
        val nowMs = System.currentTimeMillis()
        if (prefs.alertThresholds.rainSoonEnabled) {
            val lastRainSoonMs = preferencesStore.getLastRainSoonNotifiedMs()
            if (nowMs - lastRainSoonMs >= RainSoonEvaluator.COOLDOWN_MS) {
                val notice = RainSoonEvaluator.evaluate(snapshot)
                if (notice != null && notifier.notifyRainSoon(notice)) {
                    preferencesStore.markRainSoonNotified(nowMs)
                }
            }
        }

        val alerts = PreventiveAlertEvaluator.evaluate(snapshot, prefs.alertThresholds)
        val topAlert = alerts.firstOrNull {
            it.severity == AlertSeverity.HIGH || it.severity == AlertSeverity.EXTREME
        } ?: return

        val key = "${snapshot.locationKey}_${topAlert.type.name}_${topAlert.severity.name}"
        val (lastKey, lastMs) = preferencesStore.getLastPreventiveNotification()
        if (key == lastNotifiedAlertKey) return
        if (key != lastKey || nowMs - lastMs >= RainSoonEvaluator.COOLDOWN_MS) {
            if (notifier.notifyPreventiveAlert(snapshot.location.name, topAlert)) {
                lastNotifiedAlertKey = key
                preferencesStore.markPreventiveNotified(key, nowMs)
            }
        }
    }
}
