package com.auratv.launcher.model

import androidx.compose.runtime.Immutable

@Immutable
data class TvInputItem(
    val id: String,
    val label: String,
    val typeLabel: String,
    val isPassthrough: Boolean,
)
