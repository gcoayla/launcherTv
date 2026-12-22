package com.auratv.launcher.ui

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.auratv.launcher.data.AppArtwork
import com.auratv.launcher.data.AppRepository
import com.auratv.launcher.data.BackupStorageHelper
import com.auratv.launcher.data.ConfigRepository
import com.auratv.launcher.data.DeviceStatsRepository
import com.auratv.launcher.data.LauncherConfigCodec
import com.auratv.launcher.data.LauncherRowsBuilder
import com.auratv.launcher.data.PackageChangeReceiver
import com.auratv.launcher.data.TvInputRepository
import com.auratv.launcher.data.WallpaperStorageHelper
import com.auratv.launcher.data.WatchNextRepository
import com.auratv.launcher.data.WeatherRepository
import com.auratv.launcher.media.NowPlayingBridge
import com.auratv.launcher.model.AppItem
import com.auratv.launcher.model.AppRowModel
import com.auratv.launcher.model.BuiltInCategories
import com.auratv.launcher.model.CardSize
import com.auratv.launcher.model.CardStyle
import com.auratv.launcher.model.CustomCategory
import com.auratv.launcher.model.DayPeriod
import com.auratv.launcher.model.DeviceVitals
import com.auratv.launcher.model.GeocodingCity
import com.auratv.launcher.model.LabelDisplayMode
import com.auratv.launcher.model.LauncherConfig
import com.auratv.launcher.model.LayoutMode
import com.auratv.launcher.model.LocalWallpaperItem
import com.auratv.launcher.model.NowPlayingState
import com.auratv.launcher.model.RemoteShortcutButton
import com.auratv.launcher.model.RemoteShortcutTokens
import com.auratv.launcher.model.SleepTimerAction
import com.auratv.launcher.model.SleepTimerState
import com.auratv.launcher.model.TimeOfDayThemeResolver
import com.auratv.launcher.model.TvInputItem
import com.auratv.launcher.model.WallpaperThemes
import com.auratv.launcher.model.WatchNextFeed
import com.auratv.launcher.model.WatchNextItem
import com.auratv.launcher.model.WeatherSnapshot
import com.auratv.launcher.safety.CrashRecoveryStore
import com.auratv.launcher.safety.NetworkStatus
import com.auratv.launcher.safety.SafeIntents
import com.auratv.launcher.safety.SleepPowerResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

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
    val activeThemeId: String = WallpaperThemes.MIDNIGHT_AURORA.id,
    val activeDayPeriod: DayPeriod = DayPeriod.DAY,
    val localWallpapers: List<LocalWallpaperItem> = emptyList(),
    val activeWallpaperPath: String = "",
    val wallpapersFolderHint: String = "",
    val backupFilePath: String = "",
    val allApps: List<AppItem> = emptyList(),
    val visibleApps: List<AppItem> = emptyList(),
    val rows: List<AppRowModel> = emptyList(),
    val artworkRevision: Int = 0,
    val watchNextFeed: WatchNextFeed = WatchNextFeed(),
    val nowPlaying: NowPlayingState? = null,
    val isAudioActive: Boolean = false,
    val deviceVitals: DeviceVitals = DeviceVitals(),
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val focusedApp: AppItem? = null,
    val focusedRowId: String? = null,
    val returnHomeFocusToken: Int = 0,
    val actionDialogApp: AppItem? = null,
    val actionDialogRowId: String? = null,
    val appearanceDialogApp: AppItem? = null,
    val reorderState: ReorderState? = null,
    val activeOverlay: ActiveOverlay = ActiveOverlay.NONE,
    val weather: WeatherSnapshot? = null,
    val citySearchResults: List<GeocodingCity> = emptyList(),
    val isSearchingCities: Boolean = false,
    val hasSearchedCities: Boolean = false,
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

    private val initialConfig: LauncherConfig = configRepository.readFastSnapshotOrDefault()
    private val initialCachedEntries = appRepository.readFastCachedEntries()
    private val initialApps: List<AppItem> = initialCachedEntries.map { it.toAppItem() }

    private val _allApps = MutableStateFlow(initialApps)
    private val _isLoading = MutableStateFlow(initialApps.isEmpty())
    private val _artworkRevision = MutableStateFlow(0)
    private val _focusedTarget = MutableStateFlow<FocusedTarget?>(null)
    private val _returnHomeFocusToken = MutableStateFlow(0)
    private val _actionDialog = MutableStateFlow<Pair<AppItem, String?>?>(null)
    private val _appearanceDialogApp = MutableStateFlow<AppItem?>(null)
    private val _reorderState = MutableStateFlow<ReorderState?>(null)
    private val _activeOverlay = MutableStateFlow(ActiveOverlay.NONE)
    private var previousOverlay: ActiveOverlay = ActiveOverlay.NONE
    private val _weather = MutableStateFlow<WeatherSnapshot?>(null)
    private val _citySearch = MutableStateFlow(CitySearchState())
    private val _tvInputs = MutableStateFlow<List<TvInputItem>>(emptyList())
    private val _watchNextFeed = MutableStateFlow(WatchNextFeed())
    private val _deviceVitals = MutableStateFlow(DeviceVitals())
    private val _isAudioActive = MutableStateFlow(false)
    private val _networkStatus = MutableStateFlow(SafeIntents.getNetworkStatus(appContext))
    private val _systemFlags = MutableStateFlow(readSystemFlags())
    private val _toastMessage = MutableStateFlow<String?>(null)
    private val _currentHour = MutableStateFlow(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
    private val _localWallpapers = MutableStateFlow<List<LocalWallpaperItem>>(emptyList())
    private val _wallpaperRotationIndex = MutableStateFlow(0)
    private val _sleepTimer = MutableStateFlow(SleepTimerState())

    private var foregroundPollingJob: Job? = null
    private var wallpaperRotationJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var refreshAppsJob: Job? = null
    private var searchCitiesJob: Job? = null
    private var toastJob: Job? = null
    private var weatherFetchJob: Job? = null
    private var cachedAutoCity: GeocodingCity? = null
    private var cachedAutoCityFetchedAtMs: Long = 0L
    private var lastAutoDetectFailAtMs: Long = 0L
    private var isForegroundActive = false
    private var needsArtworkReloadOnForeground = false
    private var lastExitBackElapsedMs = 0L

    private val wallpapersFolderHint: String = WallpaperStorageHelper.wallpapersHintPath(appContext)
    private val backupFilePath: String = BackupStorageHelper.backupDisplayPath(appContext)

    private val packageReceiver = PackageChangeReceiver {
        refreshApps(debounceMs = 220L)
    }
    private var receiverRegistered = false

    val quickPresetCities: List<GeocodingCity> = weatherRepository.quickPresetCities

    private val configFlow = configRepository.configFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = initialConfig,
    )

    private val initialUiState: LauncherUiState = run {
        val visible = LauncherRowsBuilder.visibleApps(initialApps, initialConfig, appContext.packageName)
        val rows = LauncherRowsBuilder.buildRows(initialApps, initialConfig, appContext.packageName)
        val (focusedApp, focusedRowId) = resolveFocusedTarget(rows, visible, null, null)
        val hour = _currentHour.value
        val flags = _systemFlags.value
        LauncherUiState(
            isLoading = initialApps.isEmpty(),
            config = initialConfig,
            activeThemeId = TimeOfDayThemeResolver.resolveThemeId(initialConfig, hour),
            activeDayPeriod = TimeOfDayThemeResolver.periodForHour(hour),
            activeWallpaperPath = if (initialConfig.rotateLocalWallpapers) "" else initialConfig.customWallpaperUrl,
            wallpapersFolderHint = wallpapersFolderHint,
            backupFilePath = backupFilePath,
            allApps = initialApps,
            visibleApps = visible,
            rows = rows,
            focusedApp = focusedApp,
            focusedRowId = focusedRowId,
            networkStatus = _networkStatus.value,
            isDefaultHome = flags.isDefaultHome,
            isAccessibilityEnabled = flags.isAccessibilityEnabled,
            isNotificationAccessEnabled = flags.isNotificationAccessEnabled,
            safeRecoveryMode = flags.safeRecoveryMode,
            safeRecoveryError = flags.safeRecoveryError,
        )
    }

    val uiState: StateFlow<LauncherUiState> = combine(
        combine(
            _isLoading,
            configFlow,
            _allApps,
            _focusedTarget,
            _returnHomeFocusToken,
        ) { loading, config, apps, focusedTarget, returnToken ->
            BaseSlice(loading, config, apps, focusedTarget?.app, focusedTarget?.rowId, returnToken)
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
            _citySearch,
            _tvInputs,
            _watchNextFeed,
            NowPlayingBridge.state,
        ) { citySearch, inputs, watchNext, nowPlaying ->
            MediaSlice(citySearch, inputs, watchNext, nowPlaying)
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
        combine(
            _currentHour,
            _localWallpapers,
            _wallpaperRotationIndex,
            _sleepTimer,
            _artworkRevision,
        ) { hour, wallpapers, rotIdx, timer, artRev ->
            AmbientSlice(hour, wallpapers, rotIdx, timer, artRev)
        },
    ) { base, overlay, media, sys, ambient ->
        val visible = LauncherRowsBuilder.visibleApps(base.apps, base.config, appContext.packageName)
        val rows = LauncherRowsBuilder.buildRows(base.apps, base.config, appContext.packageName)
        val (currentFocused, currentFocusedRowId) = resolveFocusedTarget(
            rows = rows,
            visibleApps = visible,
            savedApp = base.focused,
            savedRowId = base.rowId,
        )

        val activePeriod = TimeOfDayThemeResolver.periodForHour(ambient.hour)
        val resolvedThemeId = TimeOfDayThemeResolver.resolveThemeId(base.config, ambient.hour)
        val resolvedWallpaper = when {
            base.config.rotateLocalWallpapers && ambient.wallpapers.isNotEmpty() -> {
                ambient.wallpapers[ambient.rotationIndex % ambient.wallpapers.size].path
            }
            else -> base.config.customWallpaperUrl
        }

        LauncherUiState(
            isLoading = base.loading,
            config = base.config,
            activeThemeId = resolvedThemeId,
            activeDayPeriod = activePeriod,
            localWallpapers = ambient.wallpapers,
            activeWallpaperPath = resolvedWallpaper,
            wallpapersFolderHint = wallpapersFolderHint,
            backupFilePath = backupFilePath,
            allApps = base.apps,
            visibleApps = visible,
            rows = rows,
            artworkRevision = ambient.artworkRevision,
            watchNextFeed = media.watchNext,
            nowPlaying = media.nowPlaying,
            isAudioActive = sys.audioActive,
            deviceVitals = sys.vitals,
            sleepTimer = ambient.sleepTimer,
            focusedApp = currentFocused,
            focusedRowId = currentFocusedRowId,
            returnHomeFocusToken = base.returnHomeFocusToken,
            actionDialogApp = overlay.dialog?.first,
            actionDialogRowId = overlay.dialog?.second,
            appearanceDialogApp = overlay.appearance,
            reorderState = overlay.reorder,
            activeOverlay = overlay.overlay,
            weather = overlay.weather,
            citySearchResults = media.citySearch.results,
            isSearchingCities = media.citySearch.isSearching,
            hasSearchedCities = media.citySearch.hasSearched,
            tvInputs = media.inputs,
            networkStatus = sys.net,
            isDefaultHome = sys.flags.isDefaultHome,
            isAccessibilityEnabled = sys.flags.isAccessibilityEnabled,
            isNotificationAccessEnabled = sys.flags.isNotificationAccessEnabled,
            safeRecoveryMode = sys.flags.safeRecoveryMode,
            safeRecoveryError = sys.flags.safeRecoveryError,
            toastMessage = sys.toast,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = initialUiState,
    )

    init {
        registerPackageReceiver()
        startInitialAppLoad()
        refreshTvInputs()
        refreshVitals()
        refreshLocalWallpapers()
        observeWeatherConfig()
        scheduleHealthyMarker()
    }

    private fun startInitialAppLoad() {
        if (initialCachedEntries.isNotEmpty()) {
            refreshAppsJob?.cancel()
            refreshAppsJob = viewModelScope.launch {
                val priority = priorityPackagesFor(initialApps, configFlow.value)
                // Phase 1 (~20-40ms): Hydrate visible banners/icons from cacheDir micro-WebPs first
                appRepository.hydrateArtworkFromDiskCache(
                    entries = initialCachedEntries,
                    priorityPackages = priority,
                    onBatchHydrated = { _artworkRevision.value += 1 },
                )
                // Phase 2: Silently reconcile with PackageManager in background (zero spinner)
                val loaded = appRepository.loadInstalledApps(
                    priorityPackages = priority,
                    onPriorityBatchLoaded = { _artworkRevision.value += 1 },
                )
                applyLoadedApps(loaded)
            }
        } else {
            refreshApps()
        }
    }

    /**
     * Gate background polling & wallpaper rotation strictly to foreground visibility
     * to minimize idle CPU/RAM while streaming in Netflix, YouTube, etc.
     * Note: Sleep Timer intentionally continues running across apps so it can power off / sleep the TV on time.
     */
    fun setForegroundActive(active: Boolean) {
        if (isForegroundActive == active) return
        isForegroundActive = active
        if (active) {
            _currentHour.value = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            refreshSystemStatus(includeHeavyQueries = false)
            if (_allApps.value.isEmpty() || needsArtworkReloadOnForeground) {
                needsArtworkReloadOnForeground = false
                rehydrateArtworkThenRefresh()
            }
            startForegroundPolling()
            startWallpaperRotationLoop()
        } else {
            foregroundPollingJob?.cancel()
            foregroundPollingJob = null
            wallpaperRotationJob?.cancel()
            wallpaperRotationJob = null
        }
    }

    private fun rehydrateArtworkThenRefresh() {
        refreshAppsJob?.cancel()
        refreshAppsJob = viewModelScope.launch {
            val cachedEntries = appRepository.readFastCachedEntries()
            val priority = priorityPackagesFor(_allApps.value, configFlow.value)
            if (cachedEntries.isNotEmpty()) {
                appRepository.hydrateArtworkFromDiskCache(
                    entries = cachedEntries,
                    priorityPackages = priority,
                    onBatchHydrated = { _artworkRevision.value += 1 },
                )
            }
            val loaded = appRepository.loadInstalledApps(
                priorityPackages = priority,
                onPriorityBatchLoaded = { _artworkRevision.value += 1 },
            )
            applyLoadedApps(loaded)
        }
    }

    fun onTrimMemory(level: Int) {
        if (!isForegroundActive && level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            appRepository.clearArtworkCache()
            needsArtworkReloadOnForeground = true
        }
    }

    fun getArtwork(packageName: String): AppArtwork? = appRepository.getArtwork(packageName)

    fun refreshApps(debounceMs: Long = 0L) {
        refreshAppsJob?.cancel()
        refreshAppsJob = viewModelScope.launch {
            if (debounceMs > 0L) {
                delay(debounceMs)
            }
            val priority = priorityPackagesFor(_allApps.value, configFlow.value)
            val loaded = appRepository.loadInstalledApps(
                priorityPackages = priority,
                onPriorityBatchLoaded = { _artworkRevision.value += 1 },
            )
            applyLoadedApps(loaded)
        }
    }

    private fun applyLoadedApps(loaded: List<AppItem>) {
        if (_allApps.value != loaded) {
            _allApps.value = loaded
        }
        _isLoading.value = false
        _artworkRevision.value += 1

        // Reconcile any open app-scoped modal/reorder state if the app was uninstalled
        val installedPkgs = loaded.mapTo(HashSet(loaded.size)) { it.packageName }
        _actionDialog.value?.let { (app, _) ->
            if (app.packageName !in installedPkgs) _actionDialog.value = null
        }
        _appearanceDialogApp.value?.let { app ->
            if (app.packageName !in installedPkgs) _appearanceDialogApp.value = null
        }
        _reorderState.value?.let { reorder ->
            if (reorder.packageName !in installedPkgs) _reorderState.value = null
        }

        refreshWatchNext(loaded)
    }

    private fun priorityPackagesFor(apps: List<AppItem>, config: LauncherConfig): Set<String> {
        val result = LinkedHashSet<String>(14)
        config.pinnedPackages.take(8).forEach { result.add(it) }
        if (apps.isNotEmpty()) {
            val rows = LauncherRowsBuilder.buildRows(apps, config, appContext.packageName)
            for (row in rows.take(2)) {
                for (app in row.apps.take(6)) {
                    result.add(app.packageName)
                    if (result.size >= 14) return result
                }
            }
        }
        return result
    }

    fun refreshLocalWallpapers() {
        viewModelScope.launch {
            val scanned = WallpaperStorageHelper.scanLocalWallpapers(appContext)
            _localWallpapers.value = scanned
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

    fun refreshSystemStatus(includeHeavyQueries: Boolean = true) {
        _currentHour.value = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        _networkStatus.value = SafeIntents.getNetworkStatus(appContext)
        _systemFlags.value = readSystemFlags()
        NowPlayingBridge.refreshFromContext(appContext)
        _isAudioActive.value = deviceStatsRepository.isAudioActive()
        if (includeHeavyQueries) {
            refreshTvInputs()
            refreshVitals()
            refreshWatchNext()
        }
    }

    fun refreshTvInputs() {
        viewModelScope.launch {
            _tvInputs.value = tvInputRepository.loadInputs()
        }
    }

    fun onAppFocused(app: AppItem, rowId: String?) {
        val current = _focusedTarget.value
        val nextRowId = if (configFlow.value.layoutMode == LayoutMode.CINEMATIC) {
            rowId ?: current?.rowId
        } else {
            null
        }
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
        if (!NowPlayingBridge.hasActiveController()) {
            NowPlayingBridge.refreshFromContext(appContext)
        }
        if (!NowPlayingBridge.playPause()) {
            deviceStatsRepository.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }
        viewModelScope.launch {
            delay(200L)
            NowPlayingBridge.refreshFromContext(appContext)
            _isAudioActive.value = deviceStatsRepository.isAudioActive()
            delay(500L)
            NowPlayingBridge.refreshFromContext(appContext)
            _isAudioActive.value = deviceStatsRepository.isAudioActive()
        }
    }

    fun mediaNext() {
        if (!NowPlayingBridge.hasActiveController()) {
            NowPlayingBridge.refreshFromContext(appContext)
        }
        if (!NowPlayingBridge.skipNext()) {
            deviceStatsRepository.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        }
        viewModelScope.launch {
            delay(250L)
            NowPlayingBridge.refreshFromContext(appContext)
            delay(650L)
            NowPlayingBridge.refreshFromContext(appContext)
        }
    }

    fun mediaPrevious() {
        if (!NowPlayingBridge.hasActiveController()) {
            NowPlayingBridge.refreshFromContext(appContext)
        }
        if (!NowPlayingBridge.skipPrevious()) {
            deviceStatsRepository.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
        viewModelScope.launch {
            delay(250L)
            NowPlayingBridge.refreshFromContext(appContext)
            delay(650L)
            NowPlayingBridge.refreshFromContext(appContext)
        }
    }

    fun openNowPlayingApp() {
        val pkg = uiState.value.nowPlaying?.packageName.orEmpty()
        if (pkg.isBlank()) {
            if (uiState.value.isAudioActive) {
                mediaPlayPause()
            } else {
                showToast("No active media app reported")
            }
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

    // Sleep Timer
    fun setSleepTimerAction(action: SleepTimerAction) {
        updateConfig { it.copy(sleepTimerAction = action) }
        val active = _sleepTimer.value
        if (active.isActive) {
            _sleepTimer.value = active.copy(action = action)
        }
        showToast("Sleep timer action: ${action.displayName}")
    }

    fun startSleepTimer(minutes: Int) {
        if (minutes <= 0) {
            cancelSleepTimer()
            return
        }
        startSleepTimerSeconds(minutes * 60, minutes)
        val actionLabel = configFlow.value.sleepTimerAction.displayName
        showToast("Sleep timer set: ${minutes}m → $actionLabel")
    }

    fun extendSleepTimer(addMinutes: Int) {
        val current = _sleepTimer.value
        if (!current.isActive || current.remainingSeconds <= 0) {
            startSleepTimer(addMinutes)
            return
        }
        val nextSec = (current.remainingSeconds + addMinutes * 60).coerceAtMost(240 * 60)
        val nextMins = (nextSec + 59) / 60
        startSleepTimerSeconds(nextSec, nextMins)
        showToast("Sleep timer extended to ${nextMins}m")
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        if (_sleepTimer.value.isActive) {
            _sleepTimer.value = SleepTimerState(action = configFlow.value.sleepTimerAction)
            showToast("Sleep timer cancelled")
        }
    }

    private fun startSleepTimerSeconds(totalSeconds: Int, totalMinutes: Int) {
        sleepTimerJob?.cancel()
        val action = configFlow.value.sleepTimerAction
        val deadlineElapsedMs = SystemClock.elapsedRealtime() + totalSeconds * 1_000L
        _sleepTimer.value = SleepTimerState(
            isActive = true,
            remainingSeconds = totalSeconds,
            totalMinutes = totalMinutes,
            action = action,
        )
        sleepTimerJob = viewModelScope.launch {
            var remaining = totalSeconds
            var warnedOneMinute = totalSeconds <= 60
            while (remaining > 0) {
                val stepSeconds = if (remaining <= 65) 1 else minOf(15, remaining - 60)
                delay(stepSeconds * 1_000L)
                val millisLeft = (deadlineElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                remaining = ((millisLeft + 999L) / 1_000L).toInt()
                val latestAction = configFlow.value.sleepTimerAction
                if (!warnedOneMinute && remaining in 1..60) {
                    warnedOneMinute = true
                    showToast("Sleep timer: 1 min left (${latestAction.displayName})")
                }
                _sleepTimer.value = SleepTimerState(
                    isActive = remaining > 0,
                    remainingSeconds = remaining,
                    totalMinutes = totalMinutes,
                    action = latestAction,
                )
            }
            executeSleepTimerAction()
        }
    }

    private fun executeSleepTimerAction() {
        sleepTimerJob = null
        val action = configFlow.value.sleepTimerAction
        _sleepTimer.value = SleepTimerState(action = action)

        // Safely pause media without risking unpausing already-paused playback
        val pausedViaSession = NowPlayingBridge.pauseIfPlaying()
        if (!pausedViaSession && deviceStatsRepository.isAudioActive()) {
            deviceStatsRepository.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
        }

        when (action) {
            SleepTimerAction.AMBIENT_MODE -> {
                val res = SafeIntents.startAmbientScreensaver(appContext)
                if (res.isFailure) {
                    showToast("Sleep timer: could not launch Ambient Mode")
                }
            }
            SleepTimerAction.POWER_OFF -> {
                when (SafeIntents.powerOffOrSleepTv(appContext)) {
                    SleepPowerResult.POWERED_OFF_VIA_ACCESSIBILITY -> Unit
                    SleepPowerResult.FALLBACK_AMBIENT_MODE -> {
                        showToast("Entered Ambient Mode — enable Accessibility Handler in Safety for full Power Off")
                    }
                    SleepPowerResult.FAILED -> {
                        showToast("Enable Accessibility Handler in Safety for Power Off")
                    }
                }
            }
        }
    }

    // Custom Remote Shortcuts
    fun setRemoteShortcut(buttonId: String, actionToken: String) {
        updateConfig { current ->
            val updated = current.remoteShortcuts.toMutableMap()
            if (actionToken == RemoteShortcutTokens.NONE) {
                updated[buttonId] = RemoteShortcutTokens.NONE
            } else {
                updated[buttonId] = actionToken
            }
            current.copy(remoteShortcuts = updated)
        }
    }

    fun resetRemoteShortcuts() {
        updateConfig { it.copy(remoteShortcuts = RemoteShortcutTokens.defaultBindings) }
        showToast("Remote shortcuts reset to defaults")
    }

    fun handleRemoteShortcutKey(keyCode: Int): Boolean {
        val button = RemoteShortcutButton.fromKeyCode(keyCode) ?: return false
        val state = uiState.value

        // Never hijack Menu when inside an overlay, app dialog, or reorder mode
        if (button == RemoteShortcutButton.MENU &&
            (state.activeOverlay != ActiveOverlay.NONE ||
                state.actionDialogApp != null ||
                state.appearanceDialogApp != null ||
                state.reorderState != null)
        ) {
            return false
        }

        // Never hijack shortcut buttons while inside Customize (which may have sub-dialogs open),
        // Search, App Actions, App Appearance editor, or Reorder Mode
        if (state.activeOverlay == ActiveOverlay.SEARCH ||
            state.activeOverlay == ActiveOverlay.CUSTOMIZE ||
            state.actionDialogApp != null ||
            state.appearanceDialogApp != null ||
            state.reorderState != null
        ) {
            return false
        }

        val token = state.config.remoteShortcuts[button.id] ?: return false
        if (token == RemoteShortcutTokens.NONE || token.isBlank()) return false

        RemoteShortcutTokens.extractAppPackage(token)?.let { pkg ->
            val app = state.allApps.firstOrNull { it.packageName == pkg }
            if (app != null) {
                setOverlay(ActiveOverlay.NONE)
                launchApp(app)
            } else {
                val res = SafeIntents.launchPackage(appContext, pkg)
                if (res.isFailure) showToast("Shortcut app not found")
            }
            return true
        }

        return when (token) {
            RemoteShortcutTokens.APP_OPTIONS -> {
                val target = state.focusedApp
                if (target != null && state.activeOverlay == ActiveOverlay.NONE) {
                    val effectiveRowId = if (state.config.layoutMode == LayoutMode.CINEMATIC) state.focusedRowId else null
                    openAppActions(target, effectiveRowId)
                } else {
                    setOverlay(ActiveOverlay.CUSTOMIZE)
                }
                true
            }
            RemoteShortcutTokens.QUICK_CONTROLS -> {
                setOverlay(
                    if (state.activeOverlay == ActiveOverlay.QUICK_CONTROLS) ActiveOverlay.NONE
                    else ActiveOverlay.QUICK_CONTROLS
                )
                true
            }
            RemoteShortcutTokens.CUSTOMIZE -> {
                setOverlay(
                    if (state.activeOverlay == ActiveOverlay.CUSTOMIZE) ActiveOverlay.NONE
                    else ActiveOverlay.CUSTOMIZE
                )
                true
            }
            RemoteShortcutTokens.SEARCH -> {
                setOverlay(ActiveOverlay.SEARCH)
                true
            }
            RemoteShortcutTokens.ALL_APPS -> {
                setOverlay(ActiveOverlay.ALL_APPS)
                true
            }
            RemoteShortcutTokens.INPUTS -> {
                setOverlay(ActiveOverlay.INPUTS)
                true
            }
            RemoteShortcutTokens.AMBIENT_MODE -> {
                setOverlay(ActiveOverlay.NONE)
                startAmbientScreensaver()
                true
            }
            RemoteShortcutTokens.SLEEP_TIMER_30M -> {
                extendSleepTimer(30)
                true
            }
            RemoteShortcutTokens.TOGGLE_OLED_CALM -> {
                val next = !state.config.oledCalmMode
                setOledCalmMode(next)
                showToast(if (next) "OLED Calm Mode: ON" else "OLED Calm Mode: OFF")
                true
            }
            RemoteShortcutTokens.SYSTEM_SETTINGS -> {
                openSystemSettings()
                true
            }
            else -> false
        }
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

    fun setOverlay(overlay: ActiveOverlay, rememberParent: Boolean = false) {
        previousOverlay = if (rememberParent && overlay != ActiveOverlay.NONE && _activeOverlay.value != overlay) {
            _activeOverlay.value
        } else {
            ActiveOverlay.NONE
        }
        _reorderState.value = null
        _actionDialog.value = null
        _appearanceDialogApp.value = null
        _activeOverlay.value = overlay
        when (overlay) {
            ActiveOverlay.INPUTS -> refreshTvInputs()
            ActiveOverlay.CUSTOMIZE -> {
                refreshSystemStatus(includeHeavyQueries = true)
                refreshLocalWallpapers()
            }
            ActiveOverlay.QUICK_CONTROLS -> {
                refreshSystemStatus(includeHeavyQueries = true)
            }
            else -> Unit
        }
    }

    fun closeCurrentOverlay() {
        val backTarget = previousOverlay
        previousOverlay = ActiveOverlay.NONE
        _reorderState.value = null
        _actionDialog.value = null
        _appearanceDialogApp.value = null
        _activeOverlay.value = backTarget
    }

    fun openAppActions(app: AppItem, rowId: String?) {
        _reorderState.value = null
        _appearanceDialogApp.value = null
        val effectiveRowId = if (configFlow.value.layoutMode == LayoutMode.CINEMATIC) rowId else null
        _actionDialog.value = app to effectiveRowId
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
        if (configFlow.value.layoutMode != LayoutMode.CINEMATIC) return
        _actionDialog.value = null
        _reorderState.value = ReorderState(rowId = rowId, packageName = packageName)
        showToast("Use Left / Right to reorder • Press OK or Back when done")
    }

    fun finishReorderMode() {
        _reorderState.value = null
    }

    fun moveReorderingApp(delta: Int) {
        val active = _reorderState.value ?: return
        if (delta == 0) return

        viewModelScope.launch {
            configRepository.update { current ->
                val currentRows = LauncherRowsBuilder.buildRows(_allApps.value, current, appContext.packageName)
                val row = currentRows.firstOrNull { it.id == active.rowId } ?: return@update current
                val visibleOrder = row.apps.map { it.packageName }
                if (active.rowId == BuiltInCategories.FAVORITES) {
                    val merged = LauncherRowsBuilder.reorderVisibleWithinFull(
                        fullOrder = current.pinnedPackages,
                        visibleOrder = visibleOrder,
                        packageName = active.packageName,
                        delta = delta,
                    )
                    current.copy(pinnedPackages = merged)
                } else {
                    val existing = current.perCategoryAppOrder[active.rowId].orEmpty()
                    val fullBase = (existing + visibleOrder).distinct()
                    val merged = LauncherRowsBuilder.reorderVisibleWithinFull(
                        fullOrder = fullBase,
                        visibleOrder = visibleOrder,
                        packageName = active.packageName,
                        delta = delta,
                    )
                    val map = current.perCategoryAppOrder.toMutableMap()
                    map[active.rowId] = merged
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

    fun setAutoThemeByTimeOfDay(enabled: Boolean) {
        _currentHour.value = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        updateConfig { it.copy(autoThemeByTimeOfDay = enabled) }
        showToast(if (enabled) "Auto Time-of-Day themes enabled" else "Manual theme mode enabled")
    }

    fun setDayPeriodTheme(period: DayPeriod, themeId: String) {
        updateConfig { current ->
            when (period) {
                DayPeriod.DAY -> current.copy(dayThemeId = themeId, autoThemeByTimeOfDay = true)
                DayPeriod.EVENING -> current.copy(eveningThemeId = themeId, autoThemeByTimeOfDay = true)
                DayPeriod.NIGHT -> current.copy(nightThemeId = themeId, autoThemeByTimeOfDay = true)
            }
        }
    }

    fun setTheme(themeId: String) {
        val wasAuto = configFlow.value.autoThemeByTimeOfDay
        updateConfig {
            it.copy(
                themeId = themeId,
                autoThemeByTimeOfDay = false,
                customWallpaperUrl = "",
                rotateLocalWallpapers = false,
            )
        }
        if (wasAuto) {
            showToast("Manual theme selected (Auto Time-of-Day paused)")
        }
    }

    fun setCustomWallpaperUrl(url: String) {
        updateConfig {
            it.copy(
                customWallpaperUrl = url.trim(),
                rotateLocalWallpapers = false,
            )
        }
    }

    fun setRotateLocalWallpapers(enabled: Boolean) {
        updateConfig {
            it.copy(
                rotateLocalWallpapers = enabled,
                customWallpaperUrl = if (enabled) "" else it.customWallpaperUrl,
            )
        }
        if (enabled) {
            showToast("Local wallpaper slideshow enabled")
        }
    }

    fun clearCustomWallpaper() {
        updateConfig { it.copy(customWallpaperUrl = "", rotateLocalWallpapers = false) }
        showToast("Restored ambient gradient theme")
    }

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
    fun setGreetingText(text: String) = updateConfig { it.copy(greetingText = text.trim().ifBlank { "Aura TV" }) }
    fun setShowSideloadedApps(enabled: Boolean) = updateConfig { it.copy(showSideloadedApps = enabled) }
    fun setShowHeroSpotlight(enabled: Boolean) = updateConfig { it.copy(showHeroSpotlight = enabled) }
    fun setShowRecentRow(enabled: Boolean) = updateConfig { it.copy(showRecentRow = enabled) }
    fun setShowWatchNextRow(enabled: Boolean) = updateConfig { it.copy(showWatchNextRow = enabled) }
    fun setShowNowPlayingPill(enabled: Boolean) = updateConfig { it.copy(showNowPlayingPill = enabled) }
    fun setFocusSoundEffects(enabled: Boolean) = updateConfig { it.copy(focusSoundEffects = enabled) }
    fun setOledCalmMode(enabled: Boolean) = updateConfig { it.copy(oledCalmMode = enabled) }

    fun selectWeatherCity(city: GeocodingCity) {
        searchCitiesJob?.cancel()
        viewModelScope.launch {
            configRepository.update {
                it.copy(
                    showWeather = true,
                    weatherCity = city.name,
                    weatherLatitude = city.latitude,
                    weatherLongitude = city.longitude,
                )
            }
            _citySearch.value = CitySearchState()
            showToast("Weather set to ${city.name}")
        }
    }

    fun clearWeatherCity() {
        useAutoWeatherLocation()
    }

    fun useAutoWeatherLocation() {
        searchCitiesJob?.cancel()
        weatherFetchJob?.cancel()
        _weather.value = null
        _citySearch.value = CitySearchState()
        cachedAutoCity = null
        cachedAutoCityFetchedAtMs = 0L
        lastAutoDetectFailAtMs = 0L

        val alreadyAuto = configFlow.value.showWeather &&
            configFlow.value.weatherCity.isBlank() &&
            configFlow.value.weatherLatitude == null &&
            configFlow.value.weatherLongitude == null

        if (alreadyAuto) {
            weatherFetchJob = viewModelScope.launch {
                resolveAndFetchWeather(configFlow.value, forceGeoRefresh = true)
            }
        } else {
            updateConfig {
                it.copy(
                    showWeather = true,
                    weatherCity = "",
                    weatherLatitude = null,
                    weatherLongitude = null,
                )
            }
        }
        showToast("Weather set to Auto (IP location)")
    }

    fun searchCities(query: String) {
        val clean = query.trim()
        searchCitiesJob?.cancel()
        if (clean.length < 2) {
            _citySearch.value = CitySearchState()
            return
        }
        searchCitiesJob = viewModelScope.launch {
            _citySearch.value = CitySearchState(results = emptyList(), isSearching = true, hasSearched = false)
            val results = weatherRepository.searchCities(clean)
            _citySearch.value = CitySearchState(results = results, isSearching = false, hasSearched = true)
        }
    }

    fun clearCitySearchResults() {
        searchCitiesJob?.cancel()
        _citySearch.value = CitySearchState()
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
        val clean = title.trim().take(36)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            var added = false
            configRepository.update { current ->
                val existingCats = current.allCategories()
                if (existingCats.any { it.title.equals(clean, ignoreCase = true) }) {
                    current
                } else {
                    val id = LauncherRowsBuilder.uniqueCustomCategoryId(
                        title = clean,
                        existingIds = existingCats.mapTo(HashSet()) { it.id },
                    )
                    added = true
                    current.copy(
                        customCategories = current.customCategories + CustomCategory(id, clean),
                        categoryOrder = existingCats.map { it.id } + id,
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
            val snapshot = uiState.value.config
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val jsonText = LauncherConfigCodec.encode(snapshot)
                    BackupStorageHelper.writeBackup(appContext, jsonText)
                }
            }
            if (res.isSuccess) {
                val file = res.getOrNull()
                showToast("Backup saved: ${file?.parentFile?.name}/${file?.name}")
            } else {
                showToast("Backup failed: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun restoreBackupFromAppFiles() {
        viewModelScope.launch {
            val raw = withContext(Dispatchers.IO) {
                BackupStorageHelper.readBackupOrNull(appContext)
            }
            if (raw == null) {
                showToast("No saved backup found yet")
                return@launch
            }
            val parsed = LauncherConfigCodec.decodeOrNull(raw)
            if (parsed != null) {
                val saved = configRepository.replace(parsed)
                showToast(if (saved) "Backup restored" else "Could not save restored backup")
            } else {
                showToast("Backup file could not be parsed")
            }
        }
    }

    fun resetPreferencesToSafeDefaults() {
        viewModelScope.launch {
            val resetOk = configRepository.resetToDefaults()
            CrashRecoveryStore.markHealthySession(appContext)
            refreshSystemStatus(includeHeavyQueries = true)
            showToast(
                if (resetOk) "Launcher preferences reset to safe defaults"
                else "Storage unavailable — cleared recovery state"
            )
        }
    }

    fun dismissSafeRecoveryBanner() {
        CrashRecoveryStore.markHealthySession(appContext)
        refreshSystemStatus(includeHeavyQueries = false)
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
            closeCurrentOverlay()
            return true
        }

        // Back-to-top on Home screen: cleanly jump focus & scroll back to first tile of top row
        // (Always bump returnHomeFocusToken so pressing Back from the header or after an external
        // app returns focus cleanly back to Row 0, Tile 0.)
        val state = uiState.value
        val firstRow = state.rows.firstOrNull()
        val firstApp = firstRow?.apps?.firstOrNull() ?: state.visibleApps.firstOrNull()
        val alreadyAtTop = firstApp == null ||
            (state.focusedApp?.packageName == firstApp.packageName && state.focusedRowId == firstRow?.id)

        if (!state.isDefaultHome && !state.isAccessibilityEnabled && alreadyAtTop) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastExitBackElapsedMs <= 2_500L) {
                lastExitBackElapsedMs = 0L
                return false
            }
            lastExitBackElapsedMs = now
            if (firstApp != null) {
                _focusedTarget.value = FocusedTarget(app = firstApp, rowId = firstRow?.id)
            }
            _returnHomeFocusToken.value += 1
            showToast("Press Back again to exit Aura TV")
            return true
        }

        lastExitBackElapsedMs = 0L
        if (firstApp != null) {
            _focusedTarget.value = FocusedTarget(app = firstApp, rowId = firstRow?.id)
        }
        _returnHomeFocusToken.value += 1
        return true
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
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
        safeRecoveryError = CrashRecoveryStore.lastErrorSummary(appContext),
    )

    private fun observeWeatherConfig() {
        viewModelScope.launch {
            configFlow
                .map { cfg ->
                    WeatherConfigKey(
                        showWeather = cfg.showWeather,
                        city = cfg.weatherCity,
                        lat = cfg.weatherLatitude,
                        lon = cfg.weatherLongitude,
                    )
                }
                .distinctUntilChanged()
                .collect { key ->
                    weatherFetchJob?.cancel()
                    if (!key.showWeather) {
                        _weather.value = null
                    } else {
                        val cfgSnapshot = configFlow.value.copy(
                            showWeather = key.showWeather,
                            weatherCity = key.city,
                            weatherLatitude = key.lat,
                            weatherLongitude = key.lon,
                        )
                        weatherFetchJob = viewModelScope.launch {
                            resolveAndFetchWeather(cfgSnapshot, forceGeoRefresh = false)
                        }
                    }
                }
        }
    }

    private suspend fun resolveAndFetchWeather(
        cfg: LauncherConfig,
        forceGeoRefresh: Boolean,
    ) {
        if (!cfg.showWeather) {
            _weather.value = null
            return
        }
        val manualLat = cfg.weatherLatitude
        val manualLon = cfg.weatherLongitude
        val isManual = cfg.weatherCity.isNotBlank() && manualLat != null && manualLon != null

        if (isManual) {
            if (_weather.value?.cityName != cfg.weatherCity) {
                _weather.value = null
            }
            val snapshot = weatherRepository.fetchWeather(cfg.weatherCity, manualLat!!, manualLon!!)
            val latest = configFlow.value
            val stillMatches = latest.showWeather &&
                latest.weatherCity == cfg.weatherCity &&
                latest.weatherLatitude == manualLat &&
                latest.weatherLongitude == manualLon
            if (snapshot != null && stillMatches) {
                _weather.value = snapshot
            }
            return
        }

        // Automatic IP geolocation fallback when no manual city is set
        if (!SafeIntents.getNetworkStatus(appContext).isConnected) return
        val now = System.currentTimeMillis()
        val autoCity = if (!forceGeoRefresh && cachedAutoCity != null && (now - cachedAutoCityFetchedAtMs) < AUTO_GEO_CACHE_MS) {
            cachedAutoCity
        } else {
            if (!forceGeoRefresh && (now - lastAutoDetectFailAtMs) < AUTO_GEO_RETRY_BACKOFF_MS) {
                return
            }
            val detected = weatherRepository.detectCityByIp()
            if (detected != null) {
                cachedAutoCity = detected
                cachedAutoCityFetchedAtMs = now
                lastAutoDetectFailAtMs = 0L
                detected
            } else {
                lastAutoDetectFailAtMs = now
                null
            }
        } ?: return

        val snapshot = weatherRepository.fetchWeather(autoCity.name, autoCity.latitude, autoCity.longitude)
        val latest = configFlow.value
        val stillAuto = latest.showWeather &&
            (latest.weatherCity.isBlank() || latest.weatherLatitude == null || latest.weatherLongitude == null)
        if (snapshot != null && stillAuto) {
            _weather.value = snapshot
        }
    }

    private fun startForegroundPolling() {
        foregroundPollingJob?.cancel()
        foregroundPollingJob = viewModelScope.launch {
            while (true) {
                delay(30_000L)
                _currentHour.value = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                val net = SafeIntents.getNetworkStatus(appContext)
                _networkStatus.value = net
                _isAudioActive.value = deviceStatsRepository.isAudioActive()
                NowPlayingBridge.refreshFromContext(appContext)
                val cfg = configFlow.value
                val stale = _weather.value?.let { System.currentTimeMillis() - it.fetchedAtMs > 25 * 60_000L } ?: true
                if (net.isConnected && cfg.showWeather && stale) {
                    resolveAndFetchWeather(cfg, forceGeoRefresh = false)
                }
            }
        }
    }

    private fun startWallpaperRotationLoop() {
        wallpaperRotationJob?.cancel()
        wallpaperRotationJob = viewModelScope.launch {
            while (true) {
                delay(5 * 60_000L)
                if (configFlow.value.rotateLocalWallpapers && _localWallpapers.value.size > 1) {
                    _wallpaperRotationIndex.value += 1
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
        foregroundPollingJob?.cancel()
        wallpaperRotationJob?.cancel()
        sleepTimerJob?.cancel()
        refreshAppsJob?.cancel()
        searchCitiesJob?.cancel()
        toastJob?.cancel()
        weatherFetchJob?.cancel()
        if (receiverRegistered) {
            runCatching { appContext.unregisterReceiver(packageReceiver) }
            receiverRegistered = false
        }
    }

    private data class FocusedTarget(
        val app: AppItem,
        val rowId: String?,
    )

    private data class CitySearchState(
        val results: List<GeocodingCity> = emptyList(),
        val isSearching: Boolean = false,
        val hasSearched: Boolean = false,
    )

    private data class WeatherConfigKey(
        val showWeather: Boolean,
        val city: String,
        val lat: Double?,
        val lon: Double?,
    )

    private data class SystemFlags(
        val isDefaultHome: Boolean,
        val isAccessibilityEnabled: Boolean,
        val isNotificationAccessEnabled: Boolean,
        val safeRecoveryMode: Boolean,
        val safeRecoveryError: String?,
    )

    private data class BaseSlice(
        val loading: Boolean,
        val config: LauncherConfig,
        val apps: List<AppItem>,
        val focused: AppItem?,
        val rowId: String?,
        val returnHomeFocusToken: Int,
    )

    private data class OverlaySlice(
        val dialog: Pair<AppItem, String?>?,
        val appearance: AppItem?,
        val reorder: ReorderState?,
        val overlay: ActiveOverlay,
        val weather: WeatherSnapshot?,
    )

    private data class MediaSlice(
        val citySearch: CitySearchState,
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

    private data class AmbientSlice(
        val hour: Int,
        val wallpapers: List<LocalWallpaperItem>,
        val rotationIndex: Int,
        val sleepTimer: SleepTimerState,
        val artworkRevision: Int,
    )

    companion object {
        private const val AUTO_GEO_CACHE_MS = 6L * 60L * 60_000L
        private const val AUTO_GEO_RETRY_BACKOFF_MS = 5L * 60_000L

        /**
         * Resolves a guaranteed-valid (focusedApp, focusedRowId) pair against the current shelves so
         * programmatic focus restoration never targets a hidden/removed row or app.
         */
        internal fun resolveFocusedTarget(
            rows: List<AppRowModel>,
            visibleApps: List<AppItem>,
            savedApp: AppItem?,
            savedRowId: String?,
        ): Pair<AppItem?, String?> {
            val inSavedRow = savedRowId?.let { id ->
                val row = rows.firstOrNull { it.id == id }
                val app = savedApp?.let { target -> row?.apps?.firstOrNull { it.packageName == target.packageName } }
                if (row != null && app != null) app to row.id else null
            }
            if (inSavedRow != null) return inSavedRow

            val inAnyRow = savedApp?.let { target ->
                rows.firstNotNullOfOrNull { row ->
                    row.apps.firstOrNull { it.packageName == target.packageName }?.let { it to row.id }
                }
            }
            if (inAnyRow != null) return inAnyRow

            val firstInRows = rows.firstOrNull { it.apps.isNotEmpty() }?.let { row ->
                row.apps.first() to row.id
            }
            if (firstInRows != null) return firstInRows

            val fallbackApp = savedApp?.takeIf { target -> visibleApps.any { it.packageName == target.packageName } }
                ?: visibleApps.firstOrNull()
            return fallbackApp to rows.firstOrNull()?.id
        }
    }
}
