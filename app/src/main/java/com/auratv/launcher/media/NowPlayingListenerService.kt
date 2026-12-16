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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object NowPlayingBridge {
    private val _state = MutableStateFlow<NowPlayingState?>(null)
    val state: StateFlow<NowPlayingState?> = _state.asStateFlow()

    @Volatile
    private var activeController: MediaController? = null

    fun refreshFromContext(context: Context) {
        runCatching {
            val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
                ?: return
            val component = ComponentName(context, NowPlayingListenerService::class.java)
            val controllers = manager.getActiveSessions(component)
            updateControllers(controllers)
        }
    }

    internal fun updateControllers(controllers: List<MediaController>?) {
        val list = controllers.orEmpty()
        val chosen = list.firstOrNull { ctrl ->
            ctrl.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: list.firstOrNull { ctrl ->
            val st = ctrl.playbackState?.state
            st == PlaybackState.STATE_PAUSED || st == PlaybackState.STATE_BUFFERING
        }

        activeController = chosen
        if (chosen == null) {
            _state.value = null
            return
        }

        val meta = chosen.metadata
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
        val rawArt = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val scaledArt = rawArt?.let { scaleSmall(it, 112) }?.asImageBitmap()
        val playing = chosen.playbackState?.state == PlaybackState.STATE_PLAYING

        _state.value = NowPlayingState(
            title = title,
            artist = artist,
            album = album,
            packageName = chosen.packageName.orEmpty(),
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
        if (ctrl.playbackState?.state != PlaybackState.STATE_PLAYING) return false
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

    private fun scaleSmall(src: Bitmap, maxDim: Int): Bitmap {
        if (src.isRecycled) return src
        if (src.width <= maxDim && src.height <= maxDim) return src
        val ratio = minOf(maxDim.toFloat() / src.width, maxDim.toFloat() / src.height)
        return Bitmap.createScaledBitmap(
            src,
            (src.width * ratio).toInt().coerceAtLeast(1),
            (src.height * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }
}

/**
 * Optional NotificationListenerService that reads active MediaSession metadata (Spotify, YouTube Music,
 * Tidal, Plexamp, Jellyfin, etc.) for the Now Playing pill. Disabled by default until enabled by the user.
 */
class NowPlayingListenerService : NotificationListenerService() {

    private var sessionManager: MediaSessionManager? = null
    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        NowPlayingBridge.updateControllers(controllers)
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
            mgr.addOnActiveSessionsChangedListener(sessionsListener, cn)
            val current = mgr.getActiveSessions(cn)
            NowPlayingBridge.updateControllers(current)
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
        controllers.take(4).forEach { ctrl ->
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
        NowPlayingBridge.updateControllers(emptyList())
    }
}
