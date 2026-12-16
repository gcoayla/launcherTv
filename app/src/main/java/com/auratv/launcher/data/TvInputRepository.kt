package com.auratv.launcher.data

import android.content.Context
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import com.auratv.launcher.model.TvInputItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TvInputRepository(private val context: Context) {

    suspend fun loadInputs(): List<TvInputItem> = withContext(Dispatchers.IO) {
        runCatching {
            val manager = context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
                ?: return@runCatching emptyList()
            manager.tvInputList
                .filter { !it.isHidden(context) }
                .map { info ->
                    val label = runCatching { info.loadCustomLabel(context)?.toString() }.getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: runCatching { info.loadLabel(context)?.toString() }.getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: info.id
                    TvInputItem(
                        id = info.id,
                        label = label,
                        typeLabel = typeLabel(info.type),
                        isPassthrough = info.isPassthroughInput,
                    )
                }
                .sortedWith(compareByDescending<TvInputItem> { it.isPassthrough }.thenBy { it.label.lowercase() })
        }.getOrDefault(emptyList())
    }

    private fun typeLabel(type: Int): String = when (type) {
        TvInputInfo.TYPE_HDMI -> "HDMI"
        TvInputInfo.TYPE_COMPOSITE -> "AV / Composite"
        TvInputInfo.TYPE_COMPONENT -> "Component"
        TvInputInfo.TYPE_VGA -> "VGA"
        TvInputInfo.TYPE_DISPLAY_PORT -> "DisplayPort"
        TvInputInfo.TYPE_TUNER -> "Live Tuner"
        else -> "TV Input"
    }
}
