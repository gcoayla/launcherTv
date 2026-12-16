package com.auratv.launcher.ui

import android.app.Application
import android.content.Context
import android.os.Build
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.auratv.launcher.data.AppArtwork
import com.auratv.launcher.data.AppRepository
import com.auratv.launcher.data.ConfigRepository
import com.auratv.launcher.data.DeviceStatsRepository
import com.auratv.launcher.data.LauncherConfigCodec
import com.auratv.launcher.data.LauncherRowsBuilder
import com.auratv.launcher.data.PackageChangeReceiver
import com.auratv.launcher.data.TvInputRepository
import com.auratv.launcher.data.WatchNextRepository
import com.auratv.launcher.data.WeatherRepository
import com.auratv.launcher.media.NowPlayingBridge
import com.auratv.launcher.model.AppItem
import com.auratv.launcher.model.AppRowModel
import com.auratv.launcher.model.BuiltInCategories
import com.auratv.launcher.model.CardSize
import com.auratv.launcher.model.CardStyle
import com.auratv.launcher.model.CustomCategory
import com.auratv.launcher.model.DeviceVitals
import com.auratv.launcher.model.GeocodingCity
import com.auratv.launcher.model.LabelDisplayMode
import com.auratv.launcher.model.LauncherConfig
import com.auratv.launcher.model.LayoutMode
import com.auratv.launcher.model.NowPlayingState
import com.auratv.launcher.model.TvInputItem
import com.auratv.launcher.model.WatchNextFeed
import com.auratv.launcher.model.WatchNextItem
import com.auratv.launcher.model.WeatherSnapshot
import com.auratv.launcher.safety.CrashRecoveryStore
import com.auratv.launcher.safety.NetworkStatus
import com.auratv.launcher.safety.SafeIntents
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ActiveOverlay {
    NONE,
    CUSTOMIZE,
    QUICK_CONTROLS,
    SEARCH,
    ALL_APPS,
    INPUTS,
}

data class ReorderState(
    val rowId: String,
    val packageName: String,
)

data class LauncherUiState(
    val isLoading: Boolean = true,
    val config: LauncherConfig = LauncherConfig(),
    val allApps: List<AppItem> = emptyList(),
    val visibleApps: List<AppItem> = emptyList(),
    val rows: List<AppRowModel> = emptyList(),
    val watchNextFeed: WatchNextFeed = WatchNextFeed(),
    val nowPlaying: NowPlayingState? = null,
    val isAudioActive: Boolean = false,
    val deviceVitals: DeviceVitals = DeviceVitals(),
    val focusedApp: AppItem? = null,
    val focusedRowId: String? = null,
    val actionDialogApp: AppItem? = null,
    val actionDialogRowId: String? = null,
    val appearanceDialogApp: AppItem? = null,
    val reorderState: ReorderState? = null,
    val activeOverlay: ActiveOverlay = ActiveOverlay.NONE,
    val weather: WeatherSnapshot? = null,
    val citySearchResults: List<GeocodingCity> = emptyList(),
    val isSearchingCities: Boolean = false,
    val tvInputs: List<TvInputItem> = emptyList(),
    val networkStatus: NetworkStatus = NetworkStatus(true, "Online"),
    val isDefaultHome: Boolean = false,
    val isAccessibilityEnabled: Boolean = false,
    val isNotificationAccessEnabled: Boolean = false,
    val safeRecoveryMode: Boolean = false,
    val safeRecoveryError: String? = null,
    val toastMessage: String? = null,
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext: Context = application.applicationContext
    private val appRepository = AppRepository(appContext)
    private val configRepository = ConfigRepository(appContext)
    private val weatherRepository = WeatherRepository()
    private val tvInputRepository = TvInputRepository(appContext)
    private val watchNextRepository = WatchNextRepository(appContext)
    private val deviceStatsRepository = DeviceStatsRepository(appContext)

    private val _allApps = MutableStateFlow<List<AppItem>>(emptyList())
    private val _isLoading = MutableStateFlow(true)
    private val _focusedTarget = MutableStateFlow<FocusedTarget?>(null)
    private val _actionDialog = MutableStateFlow<Pair<AppItem, String?>?>(null)
    private val _appearanceDialogApp = MutableStateFlow<AppItem?>(null)
    private val _reorderState = MutableStateFlow<ReorderState?>(null)
    private val _activeOverlay = MutableStateFlow(ActiveOverlay.NONE)
    private val _weather = MutableStateFlow<WeatherSnapshot?>(null)
    private val _citySearchResults = MutableStateFlow<List<GeocodingCity>>(emptyList())
    private val _isSearchingCities = MutableStateFlow(false)
    private val _tvInputs = MutableStateFlow<List<TvInputItem>>(emptyList())
    private val _watchNextFeed = MutableStateFlow(WatchNextFeed())
    private val _deviceVitals = MutableStateFlow(DeviceVitals())
    private val _isAudioActive = MutableStateFlow(false)
    private val _networkStatus = MutableStateFlow(SafeIntents.getNetworkStatus(appContext))
    private val _systemFlags = MutableStateFlow(readSystemFlags())
    private val _toastMessage = MutableStateFlow<String?>(null)

    private val packageReceiver = PackageChangeReceiver {
        refreshApps()
    }
    private var receiverRegistered = false

    val quickPresetCities: List<GeocodingCity> = weatherRepository.quickPresetCities

    private val configFlow = configRepository.configFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = LauncherConfig(),
    )

    val uiState: StateFlow<LauncherUiState> = combine(
        combine(
            _isLoading,
            configFlow,
            _allApps,
            _focusedTarget,
        ) { loading, config, apps, focusedTarget ->
            BaseSlice(loading, config, apps, focusedTarget?.app, focusedTarget?.rowId)
        },
        combine(
            _actionDialog,
            _appearanceDialogApp,
            _reorderState,
            _activeOverlay,
            _weather,
        ) { dialog, appearance, reorder, overlay, weather ->
            OverlaySlice(dialog, appearance, reorder, overlay, weather)
        },
        combine(
            _citySearchResults,
            _isSearchingCities,
            _tvInputs,
            _watchNextFeed,
            NowPlayingBridge.state,
        ) { cities, searching, inputs, watchNext, nowPlaying ->
            MediaSlice(cities, searching, inputs, watchNext, nowPlaying)
        },
        combine(
            _deviceVitals,
            _isAudioActive,
            _networkStatus,
            _systemFlags,
            _toastMessage,
        ) { vitals, audioActive, net, flags, toast ->
            SystemSlice(vitals, audioActive, net, flags, toast)
        },
    ) { base, overlay, media, sys ->
        val visible = LauncherRowsBuilder.visibleApps(base.apps, base.config, appContext.packageName)
        val rows = LauncherRowsBuilder.buildRows(base.apps, base.config, appContext.packageName)
        val currentFocused = base.focused?.takeIf { f -> visible.any { it.packageName == f.packageName } }
            ?: rows.firstOrNull()?.apps?.firstOrNull()
            ?: visible.firstOrNull()

        LauncherUiState(
            isLoading = base.loading,
            config = base.config,
            allApps = base.apps,
            visibleApps = visible,
            rows = rows,
            watchNextFeed = media.watchNext,
            nowPlaying = media.nowPlaying,
            isAudioActive = sys.audioActive,
            deviceVitals = sys.vitals,
            focusedApp = currentFocused,
            focusedRowId = base.rowId ?: rows.firstOrNull()?.id,
            actionDialogApp = overlay.dialog?.first,
            actionDialogRowId = overlay.dialog?.second,
            appearanceDialogApp = overlay.appearance,
            reorderState = overlay.reorder,
            activeOverlay = overlay.overlay,
            weather = overlay.weather,
            citySearchResults = media.cities,
            isSearchingCities = media.searching,
            tvInputs = media.inputs,
            networkStatus = sys.net,
            isDefaultHome = sys.flags.isDefaultHome,
            isAccessibilityEnabled = sys.flags.isAccessibilityEnabled,
            isNotificationAccessEnabled = sys.flags.isNotificationAccessEnabled,
            safeRecoveryMode = sys.flags.safeRecoveryMode,
            safeRecoveryError = CrashRecoveryStore.lastErrorSummary(appContext),
            toastMessage = sys.toast,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = LauncherUiState(),
    )

    init {
        registerPackageReceiver()
        refreshApps()
        refreshTvInputs()
        refreshVitals()
        observeWeatherConfig()
        startStatusPolling()
        scheduleHealthyMarker()
    }

    fun getArtwork(packageName: String): AppArtwork? = appRepository.getArtwork(packageName)

    fun refreshApps() {
        viewModelScope.launch {
            val loaded = appRepository.loadInstalledApps()
            _allApps.value = loaded
            _isLoading.value = false
            refreshWatchNext(loaded)
        }
    }

    fun refreshWatchNext(appsOverride: List<AppItem>? = null) {
        viewModelScope.launch {
            val apps = appsOverride ?: _allApps.value
            val labels = apps.associate { it.packageName to configFlow.value.effectiveLabel(it) }
            _watchNextFeed.value = watchNextRepository.loadWatchNext(labels)
        }
    }

    fun refreshVitals() {
        viewModelScope.launch {
            _deviceVitals.value = deviceStatsRepository.loadVitals()
            _isAudioActive.value = deviceStatsRepository.isAudioActive()
        }
    }

    fun refreshSystemStatus() {
        _networkStatus.value = SafeIntents.getNetworkStatus(appContext)
        _systemFlags.value = readSystemFlags()
        NowPlayingBridge.refreshFromContext(appContext)
        refreshTvInputs()
        refreshVitals()
        refreshWatchNext()
    }

    fun refreshTvInputs() {
        viewModelScope.launch {
            _tvInputs.value = tvInputRepository.loadInputs()
        }
    }

    fun onAppFocused(app: AppItem, rowId: String?) {
        val current = _focusedTarget.value
        val nextRowId = rowId ?: current?.rowId
        if (current?.app?.packageName == app.packageName && current.rowId == nextRowId) return
        _focusedTarget.value = FocusedTarget(app = app, rowId = nextRowId)
    }

    fun launchApp(app: AppItem) {
        val result = SafeIntents.launchApp(appContext, app)
        if (result.isSuccess) {
            viewModelScope.launch {
                configRepository.update { current ->
                    val updatedRecent = (listOf(app.packageName) + current.recentLaunches.filterNot { it == app.packageName })
                        .take(12)
                    val updatedCounts = current.launchCounts.toMutableMap().apply {
                        put(app.packageName, (get(app.packageName) ?: 0) + 1)
                    }
                    current.copy(
                        recentLaunches = updatedRecent,
                        launchCounts = updatedCounts,
                    )
                }
            }
        } else {
            showToast(result.exceptionOrNull()?.message ?: "Unable to open ${app.label}")
        }
    }

    fun launchWatchNext(item: WatchNextItem) {
        val res = SafeIntents.launchWatchNextItem(appContext, item)
        if (res.isFailure) {
            showToast(res.exceptionOrNull()?.message ?: "Unable to resume ${item.title}")
        }
    }

    // Living Room Media & Quick Controls
    fun mediaPlayPause() {
        if (!NowPlayingBridge.playPause()) {
            deviceStatsRepository.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }
        viewModelScope.launch {
            delay(250L)
            NowPlayingBridge.refreshFromContext(appContext)
            _isAudioActive.value = deviceStatsRepository.isAudioActive()
        }
    }

    fun mediaNext() {
        if (!NowPlayingBridge.skipNext()) {
            deviceStatsRepository.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        }
        viewModelScope.launch {
            delay(300L)
            NowPlayingBridge.refreshFromContext(appContext)
        }
    }

    fun mediaPrevious() {
        if (!NowPlayingBridge.skipPrevious()) {
            deviceStatsRepository.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
        viewModelScope.launch {
            delay(300L)
            NowPlayingBridge.refreshFromContext(appContext)
        }
    }

    fun openNowPlayingApp() {
        val pkg = uiState.value.nowPlaying?.packageName.orEmpty()
        if (pkg.isBlank()) {
            showToast("No active media app reported")
            return
        }
        val res = SafeIntents.launchPackage(appContext, pkg)
        if (res.isFailure) showToast("Could not open media app")
    }

    fun adjustVolume(direction: Int) {
        val (pct, muted) = deviceStatsRepository.adjustVolume(direction)
        _deviceVitals.value = _deviceVitals.value.copy(volumePercent = pct, isMuted = muted)
    }

    fun toggleMute() {
        val (pct, muted) = deviceStatsRepository.toggleMute()
        _deviceVitals.value = _deviceVitals.value.copy(volumePercent = pct, isMuted = muted)
        showToast(if (muted) "TV Audio Muted" else "Volume: $pct%")
    }

    fun startAmbientScreensaver() {
        val res = SafeIntents.startAmbientScreensaver(appContext)
        if (res.isFailure) showToast(res.exceptionOrNull()?.message ?: "Unable to start Ambient Mode")
    }

    fun openScreensaverSettings() {
        val res = SafeIntents.openScreensaverSettings(appContext)
        if (res.isFailure) showToast(res.exceptionOrNull()?.message ?: "Unable to open Screensaver Settings")
    }

    fun openBluetoothSettings() {
        val res = SafeIntents.openBluetoothSettings(appContext)
        if (res.isFailure) showToast(res.exceptionOrNull()?.message ?: "Unable to open Bluetooth Settings")
    }

    fun openDisplaySettings() {
        val res = SafeIntents.openDisplaySettings(appContext)
        if (res.isFailure) showToast(res.exceptionOrNull()?.message ?: "Unable to open Display Settings")
    }

    fun openNotificationListenerSettings() {
        val res = SafeIntents.openNotificationListenerSettings(appContext)
        if (res.isFailure) showToast(res.exceptionOrNull()?.message ?: "Unable to open Notification Access")
    }

    fun openSystemSettings() {
        val res = SafeIntents.openSystemSettings(appContext)
        if (res.isFailure) showToast(res.exceptionOrNull()?.message ?: "Unable to open Settings")
    }

    fun openNetworkSettings() {
        val res = SafeIntents.openNetworkSettings(appContext)
        if (res.isFailure) showToast(res.exceptionOrNull()?.message ?: "Unable to open Network Settings")
    }

    fun openHomeSettings() {
        val res = SafeIntents.openHomeSettings(appContext)
        if (res.isFailure) showToast(res.exceptionOrNull()?.message ?: "Unable to open Default Home Settings")
    }

    fun openAccessibilitySettings() {
        val res = SafeIntents.openAccessibilitySettings(appContext)
        if (res.isFailure) showToast(res.exceptionOrNull()?.message ?: "Unable to open Accessibility Settings")
    }

    fun openAppInfo(packageName: String) {
        val res = SafeIntents.openAppInfo(appContext, packageName)
        if (res.isFailure) showToast(res.exceptionOrNull()?.message ?: "Unable to open App Info")
    }

    fun requestUninstall(packageName: String) {
        val res = SafeIntents.requestUninstall(appContext, packageName)
        if (res.isFailure) showToast(res.exceptionOrNull()?.message ?: "Unable to open Uninstall dialog")
    }

    fun openTvInput(input: TvInputItem) {
        val res = SafeIntents.openTvInput(appContext, input.id)
        if (res.isFailure) {
            showToast(res.exceptionOrNull()?.message ?: "Input switching unavailable on this device")
        } else {
            setOverlay(ActiveOverlay.NONE)
        }
    }

    fun setOverlay(overlay: ActiveOverlay) {
        _reorderState.value = null
        _actionDialog.value = null
        _appearanceDialogApp.value = null
        _activeOverlay.value = overlay
        when (overlay) {
            ActiveOverlay.INPUTS -> refreshTvInputs()
            ActiveOverlay.CUSTOMIZE -> refreshSystemStatus()
            ActiveOverlay.QUICK_CONTROLS -> {
                refreshSystemStatus()
                refreshVitals()
            }
            else -> Unit
        }
    }

    fun openAppActions(app: AppItem, rowId: String?) {
        _reorderState.value = null
        _appearanceDialogApp.value = null
        _actionDialog.value = app to rowId
    }

    fun dismissAppActions() {
        _actionDialog.value = null
    }

    fun openAppAppearanceEditor(app: AppItem) {
        _actionDialog.value = null
        _appearanceDialogApp.value = app
    }

    fun dismissAppAppearanceEditor() {
        _appearanceDialogApp.value = null
    }

    // Custom App Icons, Banners, Names & Accent Overrides
    fun setCustomAppName(packageName: String, customName: String?) {
        updateConfig { current ->
            val map = current.customAppNames.toMutableMap()
            val clean = customName?.trim().orEmpty()
            if (clean.isEmpty()) map.remove(packageName) else map[packageName] = clean
            current.copy(customAppNames = map)
        }
    }

    fun setCustomAppBanner(packageName: String, bannerValue: String?) {
        updateConfig { current ->
            val map = current.customAppBanners.toMutableMap()
            val clean = bannerValue?.trim().orEmpty()
            if (clean.isEmpty()) map.remove(packageName) else map[packageName] = clean
            current.copy(customAppBanners = map)
        }
    }

    fun setCustomAppIcon(packageName: String, iconValue: String?) {
        updateConfig { current ->
            val map = current.customAppIcons.toMutableMap()
            val clean = iconValue?.trim().orEmpty()
            if (clean.isEmpty()) map.remove(packageName) else map[packageName] = clean
            current.copy(customAppIcons = map)
        }
    }

    fun setCustomAppAccent(packageName: String, argb: Int?) {
        updateConfig { current ->
            val map = current.customAppAccentColors.toMutableMap()
            if (argb == null) map.remove(packageName) else map[packageName] = argb
            current.copy(customAppAccentColors = map)
        }
    }

    fun resetCustomAppAppearance(packageName: String) {
        viewModelScope.launch {
            configRepository.update { current ->
                current.copy(
                    customAppNames = current.customAppNames - packageName,
                    customAppBanners = current.customAppBanners - packageName,
                    customAppIcons = current.customAppIcons - packageName,
                    customAppAccentColors = current.customAppAccentColors - packageName,
                )
            }
            showToast("Restored original icon, banner & name")
        }
    }

    fun startReorderMode(rowId: String, packageName: String) {
        _actionDialog.value = null
        _reorderState.value = ReorderState(rowId = rowId, packageName = packageName)
        showToast("Use Left / Right to reorder • Press OK or Back when done")
    }

    fun finishReorderMode() {
        _reorderState.value = null
    }

    fun moveReorderingApp(delta: Int) {
        val active = _reorderState.value ?: return
        val state = uiState.value
        val row = state.rows.firstOrNull { it.id == active.rowId } ?: return
        val currentOrder = row.apps.map { it.packageName }
        val updatedOrder = LauncherRowsBuilder.movePackageInOrder(currentOrder, active.packageName, delta)
        if (updatedOrder == currentOrder) return

        viewModelScope.launch {
            configRepository.update { current ->
                if (active.rowId == BuiltInCategories.FAVORITES) {
                    current.copy(pinnedPackages = updatedOrder)
                } else {
                    val map = current.perCategoryAppOrder.toMutableMap()
                    map[active.rowId] = updatedOrder
                    current.copy(perCategoryAppOrder = map)
                }
            }
        }
    }

    fun togglePin(packageName: String) {
        viewModelScope.launch {
            var nowPinned = false
            configRepository.update { current ->
                if (packageName in current.pinnedPackages) {
                    nowPinned = false
                    current.copy(pinnedPackages = current.pinnedPackages.filterNot { it == packageName })
                } else {
                    nowPinned = true
                    current.copy(pinnedPackages = current.pinnedPackages + packageName)
                }
            }
            showToast(if (nowPinned) "Pinned to Favorites" else "Removed from Favorites")
        }
    }

    fun setAppHidden(packageName: String, hidden: Boolean) {
        viewModelScope.launch {
            configRepository.update { current ->
                val updated = if (hidden) current.hiddenPackages + packageName else current.hiddenPackages - packageName
                current.copy(hiddenPackages = updated)
            }
            showToast(if (hidden) "App hidden (restore in Customize > Rows)" else "App restored")
        }
    }

    fun assignAppCategory(packageName: String, categoryId: String) {
        viewModelScope.launch {
            configRepository.update { current ->
                val overrides = current.appCategoryOverrides.toMutableMap()
                overrides[packageName] = categoryId
                current.copy(appCategoryOverrides = overrides)
            }
            val title = uiState.value.config.allCategories().firstOrNull { it.id == categoryId }?.title ?: categoryId
            showToast("Moved to $title")
        }
    }

    fun setLayoutMode(mode: LayoutMode) = updateConfig { it.copy(layoutMode = mode) }
    fun setTheme(themeId: String) = updateConfig { it.copy(themeId = themeId, customWallpaperUrl = "") }
    fun setCustomWallpaperUrl(url: String) = updateConfig { it.copy(customWallpaperUrl = url.trim()) }
    fun adjustDimAlpha(delta: Float) = updateConfig { it.copy(wallpaperDimAlpha = (it.wallpaperDimAlpha + delta).coerceIn(0.05f, 0.85f)) }
    fun setAdaptiveFocusGlow(enabled: Boolean) = updateConfig { it.copy(adaptiveFocusGlow = enabled) }
    fun setCardStyle(style: CardStyle) = updateConfig { it.copy(cardStyle = style) }
    fun setCardSize(size: CardSize) = updateConfig { it.copy(cardSize = size) }
    fun setCardCornerRadius(dp: Int) = updateConfig { it.copy(cardCornerRadiusDp = dp) }
    fun setLabelDisplayMode(mode: LabelDisplayMode) = updateConfig { it.copy(labelDisplayMode = mode) }
    fun setUse24HourClock(enabled: Boolean) = updateConfig { it.copy(use24HourClock = enabled) }
    fun setShowDate(enabled: Boolean) = updateConfig { it.copy(showDate = enabled) }
    fun setShowWeather(enabled: Boolean) = updateConfig { it.copy(showWeather = enabled) }
    fun setWeatherUseFahrenheit(enabled: Boolean) = updateConfig { it.copy(weatherUseFahrenheit = enabled) }
    fun setGreetingText(text: String) = updateConfig { it.copy(greetingText = text) }
    fun setShowSideloadedApps(enabled: Boolean) = updateConfig { it.copy(showSideloadedApps = enabled) }
    fun setShowHeroSpotlight(enabled: Boolean) = updateConfig { it.copy(showHeroSpotlight = enabled) }
    fun setShowRecentRow(enabled: Boolean) = updateConfig { it.copy(showRecentRow = enabled) }
    fun setShowWatchNextRow(enabled: Boolean) = updateConfig { it.copy(showWatchNextRow = enabled) }
    fun setShowNowPlayingPill(enabled: Boolean) = updateConfig { it.copy(showNowPlayingPill = enabled) }
    fun setFocusSoundEffects(enabled: Boolean) = updateConfig { it.copy(focusSoundEffects = enabled) }
    fun setOledCalmMode(enabled: Boolean) = updateConfig { it.copy(oledCalmMode = enabled) }

    fun selectWeatherCity(city: GeocodingCity) {
        viewModelScope.launch {
            configRepository.update {
                it.copy(
                    showWeather = true,
                    weatherCity = city.name,
                    weatherLatitude = city.latitude,
                    weatherLongitude = city.longitude,
                )
            }
            _citySearchResults.value = emptyList()
            showToast("Weather set to ${city.name}")
        }
    }

    fun clearWeatherCity() {
        _weather.value = null
        updateConfig { it.copy(weatherCity = "", weatherLatitude = null, weatherLongitude = null) }
    }

    fun searchCities(query: String) {
        viewModelScope.launch {
            _isSearchingCities.value = true
            _citySearchResults.value = weatherRepository.searchCities(query)
            _isSearchingCities.value = false
        }
    }

    fun toggleCategoryHidden(categoryId: String) {
        updateConfig { current ->
            val updated = if (categoryId in current.hiddenCategories) {
                current.hiddenCategories - categoryId
            } else {
                current.hiddenCategories + categoryId
            }
            current.copy(hiddenCategories = updated)
        }
    }

    fun moveCategoryOrder(categoryId: String, delta: Int) {
        updateConfig { current ->
            val currentIds = current.allCategories().map { it.id }
            val reordered = LauncherRowsBuilder.movePackageInOrder(currentIds, categoryId, delta)
            current.copy(categoryOrder = reordered)
        }
    }

    fun addCustomCategory(title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val id = "custom_${clean.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"
        viewModelScope.launch {
            var added = false
            configRepository.update { current ->
                if (current.allCategories().any { it.id == id }) {
                    current
                } else {
                    added = true
                    current.copy(
                        customCategories = current.customCategories + CustomCategory(id, clean),
                        categoryOrder = current.allCategories().map { it.id } + id,
                    )
                }
            }
            showToast(if (added) "Created category \"$clean\"" else "Category \"$clean\" already exists")
        }
    }

    fun deleteCustomCategory(categoryId: String) {
        viewModelScope.launch {
            configRepository.update { current ->
                current.copy(
                    customCategories = current.customCategories.filterNot { it.id == categoryId },
                    categoryOrder = current.categoryOrder.filterNot { it == categoryId },
                    hiddenCategories = current.hiddenCategories - categoryId,
                    appCategoryOverrides = current.appCategoryOverrides.filterValues { it != categoryId },
                )
            }
            showToast("Category removed")
        }
    }

    fun exportBackupToAppFiles() {
        viewModelScope.launch {
            val res = runCatching {
                val jsonText = LauncherConfigCodec.encode(uiState.value.config)
                val outFile = java.io.File(appContext.filesDir, "aura_tv_backup.json")
                outFile.writeText(jsonText)
                outFile.absolutePath
            }
            if (res.isSuccess) {
                showToast("Backup saved cleanly to app storage")
            } else {
                showToast("Backup failed: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun restoreBackupFromAppFiles() {
        viewModelScope.launch {
            val file = java.io.File(appContext.filesDir, "aura_tv_backup.json")
            if (!file.exists()) {
                showToast("No saved backup found yet")
                return@launch
            }
            val parsed = runCatching { file.readText() }.getOrNull()?.let { LauncherConfigCodec.decodeOrNull(it) }
            if (parsed != null) {
                configRepository.replace(parsed)
                showToast("Backup restored")
            } else {
                showToast("Backup file could not be parsed")
            }
        }
    }

    fun resetPreferencesToSafeDefaults() {
        viewModelScope.launch {
            configRepository.resetToDefaults()
            CrashRecoveryStore.markHealthySession(appContext)
            refreshSystemStatus()
            showToast("Launcher preferences reset to safe defaults")
        }
    }

    fun dismissSafeRecoveryBanner() {
        CrashRecoveryStore.markHealthySession(appContext)
        refreshSystemStatus()
    }

    fun handleBackPress(): Boolean {
        if (_reorderState.value != null) {
            _reorderState.value = null
            return true
        }
        if (_appearanceDialogApp.value != null) {
            _appearanceDialogApp.value = null
            return true
        }
        if (_actionDialog.value != null) {
            _actionDialog.value = null
            return true
        }
        if (_activeOverlay.value != ActiveOverlay.NONE) {
            _activeOverlay.value = ActiveOverlay.NONE
            return true
        }
        return true
    }

    fun showToast(message: String) {
        viewModelScope.launch {
            _toastMessage.value = message
            delay(3200)
            if (_toastMessage.value == message) {
                _toastMessage.value = null
            }
        }
    }

    private fun updateConfig(transform: (LauncherConfig) -> LauncherConfig) {
        viewModelScope.launch {
            configRepository.update(transform)
        }
    }

    private fun readSystemFlags(): SystemFlags = SystemFlags(
        isDefaultHome = SafeIntents.isDefaultHomeLauncher(appContext),
        isAccessibilityEnabled = SafeIntents.isAccessibilityHomeHandlerEnabled(appContext),
        isNotificationAccessEnabled = SafeIntents.isNotificationListenerEnabled(appContext),
        safeRecoveryMode = CrashRecoveryStore.isSafeRecoveryTriggered(appContext),
    )

    private fun observeWeatherConfig() {
        viewModelScope.launch {
            var lastKey: String? = null
            configFlow.collect { cfg ->
                val lat = cfg.weatherLatitude
                val lon = cfg.weatherLongitude
                if (!cfg.showWeather || lat == null || lon == null || cfg.weatherCity.isBlank()) {
                    _weather.value = null
                    lastKey = null
                } else {
                    val key = "${cfg.weatherCity}:$lat:$lon"
                    val stale = _weather.value?.let { System.currentTimeMillis() - it.fetchedAtMs > 20 * 60_000L } ?: true
                    if (key != lastKey || stale) {
                        lastKey = key
                        val snapshot = weatherRepository.fetchWeather(cfg.weatherCity, lat, lon)
                        if (snapshot != null) {
                            _weather.value = snapshot
                        }
                    }
                }
            }
        }
    }

    private fun startStatusPolling() {
        viewModelScope.launch {
            while (true) {
                delay(20_000L)
                _networkStatus.value = SafeIntents.getNetworkStatus(appContext)
                _isAudioActive.value = deviceStatsRepository.isAudioActive()
                NowPlayingBridge.refreshFromContext(appContext)
                val cfg = configFlow.value
                val lat = cfg.weatherLatitude
                val lon = cfg.weatherLongitude
                val stale = _weather.value?.let { System.currentTimeMillis() - it.fetchedAtMs > 25 * 60_000L } ?: true
                if (cfg.showWeather && lat != null && lon != null && cfg.weatherCity.isNotBlank() && stale) {
                    weatherRepository.fetchWeather(cfg.weatherCity, lat, lon)?.let {
                        _weather.value = it
                    }
                }
            }
        }
    }

    private fun scheduleHealthyMarker() {
        viewModelScope.launch {
            delay(6_500L)
            if (!CrashRecoveryStore.isSafeRecoveryTriggered(appContext)) {
                CrashRecoveryStore.markHealthySession(appContext)
            }
        }
    }

    private fun registerPackageReceiver() {
        if (receiverRegistered) return
        runCatching {
            val filter = PackageChangeReceiver.createIntentFilter()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(packageReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                appContext.registerReceiver(packageReceiver, filter)
            }
            receiverRegistered = true
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (receiverRegistered) {
            runCatching { appContext.unregisterReceiver(packageReceiver) }
            receiverRegistered = false
        }
    }

    private data class FocusedTarget(
        val app: AppItem,
        val rowId: String?,
    )

    private data class SystemFlags(
        val isDefaultHome: Boolean,
        val isAccessibilityEnabled: Boolean,
        val isNotificationAccessEnabled: Boolean,
        val safeRecoveryMode: Boolean,
    )

    private data class BaseSlice(
        val loading: Boolean,
        val config: LauncherConfig,
        val apps: List<AppItem>,
        val focused: AppItem?,
        val rowId: String?,
    )

    private data class OverlaySlice(
        val dialog: Pair<AppItem, String?>?,
        val appearance: AppItem?,
        val reorder: ReorderState?,
        val overlay: ActiveOverlay,
        val weather: WeatherSnapshot?,
    )

    private data class MediaSlice(
        val cities: List<GeocodingCity>,
        val searching: Boolean,
        val inputs: List<TvInputItem>,
        val watchNext: WatchNextFeed,
        val nowPlaying: NowPlayingState?,
    )

    private data class SystemSlice(
        val vitals: DeviceVitals,
        val audioActive: Boolean,
        val net: NetworkStatus,
        val flags: SystemFlags,
        val toast: String?,
    )
}
