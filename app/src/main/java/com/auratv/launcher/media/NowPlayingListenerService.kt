package com.auratv.launcher.media

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import androidx.compose.ui.graphics.asImageBitmap
import com.auratv.launcher.model.NowPlayingState
import com.auratv.launcher.safety.SafeIntents
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors

object NowPlayingBridge {
    private val _state = MutableStateFlow<NowPlayingState?>(null)
    val state: StateFlow<NowPlayingState?> = _state.asStateFlow()

    private val workerExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "AuraNowPlayingWorker").apply { isDaemon = true }
    }

    @Volatile
    private var activeController: MediaController? = null

    @Volatile
    private var lastFingerprint: TrackFingerprint? = null

    private data class TrackFingerprint(
        val packageName: String,
        val title: String,
        val artist: String,
        val album: String,
        val isPlaying: Boolean,
        val hasArtwork: Boolean,
        val artWidth: Int,
        val artHeight: Int,
        val artGenerationId: Int,
    )

    fun refreshFromContext(context: Context) {
        val appContext = context.applicationContext
        workerExecutor.execute {
            if (!SafeIntents.isNotificationListenerEnabled(appContext)) {
                updateControllersSync(emptyList())
                return@execute
            }
            runCatching {
                val manager = appContext.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
                    ?: return@execute
                val component = ComponentName(appContext, NowPlayingListenerService::class.java)
                val controllers = manager.getActiveSessions(component)
                updateControllersSync(controllers)
            }
        }
    }

    internal fun updateControllersAsync(controllers: List<MediaController>?) {
        val snapshot = controllers.orEmpty().toList()
        workerExecutor.execute {
            updateControllersSync(snapshot)
        }
    }

    internal fun updateControllersSync(controllers: List<MediaController>?) {
        val list = controllers.orEmpty()
        val chosen = list.firstOrNull { ctrl ->
            runCatching { ctrl.playbackState?.state == PlaybackState.STATE_PLAYING }.getOrDefault(false)
        } ?: list.firstOrNull { ctrl ->
            val st = runCatching { ctrl.playbackState?.state }.getOrNull()
            st == PlaybackState.STATE_PAUSED || st == PlaybackState.STATE_BUFFERING
        }

        activeController = chosen
        if (chosen == null) {
            lastFingerprint = null
            if (_state.value != null) {
                _state.value = null
            }
            return
        }

        val meta = runCatching { chosen.metadata }.getOrNull()
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: "Now Playing"
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            .orEmpty()
        val album = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty()
        val pkg = runCatching { chosen.packageName.orEmpty() }.getOrDefault("")
        val playing = runCatching { chosen.playbackState?.state == PlaybackState.STATE_PLAYING }.getOrDefault(false)

        val rawArt = runCatching {
            meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        }.getOrNull()?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }

        val fingerprint = TrackFingerprint(
            packageName = pkg,
            title = title,
            artist = artist,
            album = album,
            isPlaying = playing,
            hasArtwork = rawArt != null,
            artWidth = rawArt?.width ?: 0,
            artHeight = rawArt?.height ?: 0,
            artGenerationId = rawArt?.generationId ?: 0,
        )

        if (fingerprint == lastFingerprint && _state.value != null) {
            return
        }

        val scaledArt = rawArt?.let { scaleSmall(it, 112) }?.asImageBitmap()
        lastFingerprint = fingerprint
        _state.value = NowPlayingState(
            title = title,
            artist = artist,
            album = album,
            packageName = pkg,
            isPlaying = playing,
            artwork = scaledArt,
        )
    }

    fun hasActiveController(): Boolean = activeController != null

    fun playPause(): Boolean {
        val ctrl = activeController ?: return false
        return runCatching {
            val controls = ctrl.transportControls
            val st = ctrl.playbackState?.state
            if (st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_BUFFERING) {
                controls.pause()
            } else {
                controls.play()
            }
            true
        }.getOrDefault(false)
    }

    fun pauseIfPlaying(): Boolean {
        val ctrl = activeController ?: return false
        if (runCatching { ctrl.playbackState?.state }.getOrNull() != PlaybackState.STATE_PLAYING) return false
        return runCatching {
            ctrl.transportControls.pause()
            true
        }.getOrDefault(false)
    }

    fun skipNext(): Boolean {
        val ctrl = activeController ?: return false
        return runCatching {
            ctrl.transportControls.skipToNext()
            true
        }.getOrDefault(false)
    }

    fun skipPrevious(): Boolean {
        val ctrl = activeController ?: return false
        return runCatching {
            ctrl.transportControls.skipToPrevious()
            true
        }.getOrDefault(false)
    }

    private fun scaleSmall(src: Bitmap, maxDim: Int): Bitmap? {
        if (src.isRecycled || src.width <= 0 || src.height <= 0) return null
        return runCatching {
            if (src.width <= maxDim && src.height <= maxDim) {
                src.copy(src.config ?: Bitmap.Config.ARGB_8888, false)
            } else {
                val ratio = minOf(maxDim.toFloat() / src.width, maxDim.toFloat() / src.height)
                Bitmap.createScaledBitmap(
                    src,
                    (src.width * ratio).toInt().coerceAtLeast(1),
                    (src.height * ratio).toInt().coerceAtLeast(1),
                    true,
                )
            }
        }.getOrNull()
    }
}

/**
 * Optional NotificationListenerService that reads active MediaSession metadata (Spotify, YouTube Music,
 * Tidal, Plexamp, Jellyfin, etc.) for the Now Playing pill. Disabled by default until enabled by the user.
 */
class NowPlayingListenerService : NotificationListenerService() {

    private var sessionManager: MediaSessionManager? = null
    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        NowPlayingBridge.updateControllersAsync(controllers)
        rebindControllerCallbacks(controllers.orEmpty())
    }

    private val boundControllers = mutableListOf<MediaController>()
    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            NowPlayingBridge.refreshFromContext(applicationContext)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            NowPlayingBridge.refreshFromContext(applicationContext)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        runCatching {
            val mgr = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
            sessionManager = mgr
            val cn = ComponentName(this, NowPlayingListenerService::class.java)
            runCatching { mgr.removeOnActiveSessionsChangedListener(sessionsListener) }
            mgr.addOnActiveSessionsChangedListener(sessionsListener, cn)
            val current = mgr.getActiveSessions(cn)
            NowPlayingBridge.updateControllersAsync(current)
            rebindControllerCallbacks(current)
        }
    }

    override fun onListenerDisconnected() {
        cleanup()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    private fun rebindControllerCallbacks(controllers: List<MediaController>) {
        boundControllers.forEach { runCatching { it.unregisterCallback(controllerCallback) } }
        boundControllers.clear()
        val prioritized = controllers.sortedBy { ctrl ->
            when (runCatching { ctrl.playbackState?.state }.getOrNull()) {
                PlaybackState.STATE_PLAYING -> 0
                PlaybackState.STATE_BUFFERING -> 1
                PlaybackState.STATE_PAUSED -> 2
                else -> 3
            }
        }
        prioritized.take(12).forEach { ctrl ->
            runCatching {
                ctrl.registerCallback(controllerCallback)
                boundControllers.add(ctrl)
            }
        }
    }

    private fun cleanup() {
        boundControllers.forEach { runCatching { it.unregisterCallback(controllerCallback) } }
        boundControllers.clear()
        runCatching { sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        NowPlayingBridge.updateControllersAsync(emptyList())
    }
}
