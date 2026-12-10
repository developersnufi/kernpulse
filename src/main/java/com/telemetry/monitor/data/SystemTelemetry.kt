package com.telemetry.monitor.data

/**
 * Immutable domain model representing a single thermal zone sensor output.
 */
data class ThermalSensor(
    val id: Int,
    val name: String,
    val tempCelsius: Float
)

/**
 * Domain model representing individual CPU core clock state.
 */
data class CpuCoreInfo(
    val coreIndex: Int,
    val frequencyKhz: Long?,
    val policyId: Int
)

/**
 * Domain model representing dynamically discovered CPU frequency cluster topology.
 */
data class CpuCluster(
    val clusterId: Int,
    val name: String,
    val minFreqKhz: Long?,
    val maxFreqKhz: Long?,
    val activeCores: Int,
    val totalCores: Int,
    val avgFrequencyKhz: Long
)

/**
 * Detailed memory breakdown parsed from /proc/meminfo and ActivityManager.
 */
data class MemoryBreakdown(
    val totalBytes: Long,
    val usedBytes: Long,
    val freeBytes: Long,
    val cachedBytes: Long,
    val buffersBytes: Long,
    val swapTotalBytes: Long,
    val swapFreeBytes: Long
)

/**
 * Complete, immutable snapshot of system hardware metrics.
 */
data class SystemTelemetry(
    val timestampMs: Long,
    val batteryPercentage: Int,
    val batteryCurrentMa: Int,
    val batteryVoltageMv: Int,
    val batteryPowerWatts: Float,
    val batteryTempCelsius: Float,
    val isCharging: Boolean,
    val chargeType: String,
    val batteryHealth: String,
    val memory: MemoryBreakdown,
    val cpuCores: List<CpuCoreInfo>,
    val cpuClusters: List<CpuCluster>,
    val thermalSensors: List<ThermalSensor>,
    val privilegeMode: PrivilegeMode
)
