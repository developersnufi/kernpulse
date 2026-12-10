package com.telemetry.monitor.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.telemetry.monitor.data.AndroidTelemetryRepository
import com.telemetry.monitor.data.SystemTelemetry
import com.telemetry.monitor.data.TelemetryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn

/**
 * Internal accumulator tracking rolling history without allocating initial dummy instances.
 */
private data class HistoryAccumulator(
    val current: SystemTelemetry?,
    val historyMa: List<Int>,
    val ramRatios: List<Float>
)

/**
 * ViewModel orchestrating telemetry streaming, history ring buffers, freeze/pause toggles, and detail sheets.
 */
class TelemetryViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository: TelemetryRepository = AndroidTelemetryRepository(application)
    private val selectedTimeRangeFlow = MutableStateFlow(HistoryTimeRange.ONE_MIN)
    private val selectedDetailSheetFlow = MutableStateFlow<DetailSheetType?>(null)
    private val isPausedFlow = MutableStateFlow(false)

    companion object {
        private const val MAX_HISTORY_SIZE = 300
        private const val SUBSCRIPTION_STOP_TIMEOUT_MS = 5_000L
    }

    fun setTimeRange(timeRange: HistoryTimeRange) {
        selectedTimeRangeFlow.value = timeRange
    }

    fun togglePause() {
        isPausedFlow.value = !isPausedFlow.value
    }

    fun openDetailSheet(type: DetailSheetType) {
        selectedDetailSheetFlow.value = type
    }

    fun closeDetailSheet() {
        selectedDetailSheetFlow.value = null
    }

    val uiState: StateFlow<TelemetryUiState> = combine(
        repository.observeTelemetry(intervalMs = 1000L)
            .scan(HistoryAccumulator(null, emptyList(), emptyList())) { accum, telemetry ->
                val prevHistoryMa = accum.historyMa
                val updatedHistoryMa = if (prevHistoryMa.size >= MAX_HISTORY_SIZE) {
                    prevHistoryMa.drop(1) + telemetry.batteryCurrentMa
                } else {
                    prevHistoryMa + telemetry.batteryCurrentMa
                }

                val ramRatio = if (telemetry.memory.totalBytes > 0) {
                    (telemetry.memory.usedBytes.toFloat() / telemetry.memory.totalBytes.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }

                val prevRamRatios = accum.ramRatios
                val updatedRamRatios = if (prevRamRatios.size >= MAX_HISTORY_SIZE) {
                    prevRamRatios.drop(1) + ramRatio
                } else {
                    prevRamRatios + ramRatio
                }

                HistoryAccumulator(
                    current = telemetry,
                    historyMa = updatedHistoryMa,
                    ramRatios = updatedRamRatios
                )
            },
        selectedTimeRangeFlow,
        selectedDetailSheetFlow,
        isPausedFlow
    ) { accumulator, timeRange, detailSheet, isPaused ->
        val telemetry = accumulator.current
        if (telemetry == null) {
            TelemetryUiState.Loading
        } else {
            val limit = timeRange.seconds
            val filteredHistoryMa = accumulator.historyMa.takeLast(limit)
            val filteredRamRatios = accumulator.ramRatios.takeLast(limit)

            TelemetryUiState.Success(
                current = telemetry,
                currentHistoryMa = filteredHistoryMa,
                ramHistoryRatio = filteredRamRatios,
                privilegeMode = telemetry.privilegeMode,
                selectedTimeRange = timeRange,
                selectedDetailSheet = detailSheet,
                isPaused = isPaused
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_STOP_TIMEOUT_MS),
        initialValue = TelemetryUiState.Loading
    )
}
