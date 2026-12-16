package com.auratv.launcher.data

import android.app.ActivityManager
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.view.KeyEvent
import com.auratv.launcher.model.DeviceVitals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.NetworkInterface

class DeviceStatsRepository(private val context: Context) {

    private val audioManager: AudioManager?
        get() = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    suspend fun loadVitals(): DeviceVitals = withContext(Dispatchers.IO) {
        val (usedRamMb, totalRamMb) = readMemoryMb()
        val (freeStorageGb, totalStorageGb) = readStorageGb()
        val ip = readLocalIpv4()
        val (volPct, muted) = readVolumeState()
        DeviceVitals(
            usedRamMb = usedRamMb,
            totalRamMb = totalRamMb,
            freeStorageGb = freeStorageGb,
            totalStorageGb = totalStorageGb,
            localIpAddress = ip,
            volumePercent = volPct,
            isMuted = muted,
        )
    }

    fun adjustVolume(direction: Int): Pair<Int, Boolean> {
        val am = audioManager ?: return 50 to false
        runCatching {
            val adj = if (direction >= 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, adj, AudioManager.FLAG_SHOW_UI)
        }
        return readVolumeState()
    }

    fun toggleMute(): Pair<Int, Boolean> {
        val am = audioManager ?: return 50 to false
        runCatching {
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI)
        }
        return readVolumeState()
    }

    fun dispatchMediaKey(keyCode: Int) {
        val am = audioManager ?: return
        runCatching {
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
    }

    fun isAudioActive(): Boolean = runCatching { audioManager?.isMusicActive == true }.getOrDefault(false)

    private fun readVolumeState(): Pair<Int, Boolean> {
        val am = audioManager ?: return 50 to false
        return runCatching {
            val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val muted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.isStreamMute(AudioManager.STREAM_MUSIC) || current == 0
            } else {
                current == 0
            }
            ((current * 100) / max).coerceIn(0, 100) to muted
        }.getOrDefault(50 to false)
    }

    private fun readMemoryMb(): Pair<Long, Long> = runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return@runCatching 0L to 0L
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        val totalMb = info.totalMem / (1024L * 1024L)
        val availMb = info.availMem / (1024L * 1024L)
        (totalMb - availMb).coerceAtLeast(0L) to totalMb
    }.getOrDefault(0L to 0L)

    private fun readStorageGb(): Pair<Float, Float> = runCatching {
        val stat = StatFs(Environment.getDataDirectory().path)
        val bytesPerGb = 1024f * 1024f * 1024f
        val freeGb = stat.availableBytes / bytesPerGb
        val totalGb = stat.totalBytes / bytesPerGb
        freeGb to totalGb
    }.getOrDefault(0f to 0f)

    private fun readLocalIpv4(): String = runCatching {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching "Offline"
        while (interfaces.hasMoreElements()) {
            val ni = interfaces.nextElement()
            if (!ni.isUp || ni.isLoopback) continue
            val addrs = ni.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress) {
                    val host = addr.hostAddress
                    if (!host.isNullOrBlank() && !host.startsWith("169.254.")) {
                        return@runCatching host
                    }
                }
            }
        }
        "Offline"
    }.getOrDefault("Offline")
}
