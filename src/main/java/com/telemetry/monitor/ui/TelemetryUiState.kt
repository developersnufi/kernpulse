package com.telemetry.monitor.ui

import com.telemetry.monitor.data.PrivilegeMode
import com.telemetry.monitor.data.SystemTelemetry

enum class HistoryTimeRange(val seconds: Int, val label: String) {
    THIRTY_SEC(30, "30s"),
    ONE_MIN(60, "1m"),
    FIVE_MIN(300, "5m")
}

enum class DetailSheetType {
    BATTERY,
    MEMORY,
    THERMAL,
    CPU_CLUSTERS
}

sealed interface TelemetryUiState {
    data object Loading : TelemetryUiState

    data class Success(
        val current: SystemTelemetry,
        val currentHistoryMa: List<Int>,
        val ramHistoryRatio: List<Float>,
        val privilegeMode: PrivilegeMode,
        val selectedTimeRange: HistoryTimeRange = HistoryTimeRange.ONE_MIN,
        val selectedDetailSheet: DetailSheetType? = null,
        val isPaused: Boolean = false
    ) : TelemetryUiState
}
