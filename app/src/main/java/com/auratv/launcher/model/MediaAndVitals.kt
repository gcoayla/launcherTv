package com.auratv.launcher.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap

@Immutable
data class NowPlayingState(
    val title: String,
    val artist: String,
    val album: String,
    val packageName: String,
    val isPlaying: Boolean,
    val artwork: ImageBitmap? = null,
)

@Immutable
data class DeviceVitals(
    val usedRamMb: Long = 0L,
    val totalRamMb: Long = 0L,
    val freeStorageGb: Float = 0f,
    val totalStorageGb: Float = 0f,
    val localIpAddress: String = "Unavailable",
    val volumePercent: Int = 50,
    val isMuted: Boolean = false,
) {
    val ramUsageFraction: Float
        get() = if (totalRamMb > 0L) (usedRamMb.toFloat() / totalRamMb.toFloat()).coerceIn(0f, 1f) else 0f

    val storageUsedFraction: Float
        get() = if (totalStorageGb > 0f) ((totalStorageGb - freeStorageGb) / totalStorageGb).coerceIn(0f, 1f) else 0f
}
