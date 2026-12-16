package com.auratv.launcher.model

import androidx.compose.runtime.Immutable

@Immutable
data class WatchNextItem(
    val id: Long,
    val packageName: String,
    val title: String,
    val subtitle: String,
    val posterUri: String?,
    val intentUri: String?,
    val progressFraction: Float?,
    val lastEngagedMs: Long,
)

enum class WatchNextStatus {
    AVAILABLE,
    EMPTY,
    PERMISSION_REQUIRED,
    UNAVAILABLE,
}

@Immutable
data class WatchNextFeed(
    val status: WatchNextStatus = WatchNextStatus.EMPTY,
    val items: List<WatchNextItem> = emptyList(),
)
