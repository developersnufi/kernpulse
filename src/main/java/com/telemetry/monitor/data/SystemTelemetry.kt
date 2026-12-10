package com.telemetry.monitor.data

data class ThermalSensor(
    val id: Int,
    val name: String,
    val tempCelsius: Float
)

data class CpuCoreInfo(
    val coreIndex: Int,
    val frequencyKhz: Long?,
    val policyId: Int
)

data class CpuCluster(
    val clusterId: Int,
    val name: String,
    val minFreqKhz: Long?,
    val maxFreqKhz: Long?,
    val activeCores: Int,
    val totalCores: Int,
    val avgFrequencyKhz: Long
)

data class MemoryBreakdown(
    val totalBytes: Long,
    val usedBytes: Long,
    val freeBytes: Long,
    val cachedBytes: Long,
    val buffersBytes: Long,
    val swapTotalBytes: Long,
    val swapFreeBytes: Long
)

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
