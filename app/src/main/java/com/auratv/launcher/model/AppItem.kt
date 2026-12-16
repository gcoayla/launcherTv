package com.auratv.launcher.model

import androidx.compose.runtime.Immutable

@Immutable
data class AppItem(
    val packageName: String,
    val label: String,
    val activityName: String,
    val isTvApp: Boolean,
    val isGame: Boolean,
    val isSystemApp: Boolean,
    val defaultCategoryId: String,
    val accentColorArgb: Int,
    val hasBanner: Boolean,
)

@Immutable
data class AppRowModel(
    val id: String,
    val title: String,
    val isSpecialRow: Boolean = false,
    val apps: List<AppItem>,
)
