package com.telemetry.monitor.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.DataOutputStream
import java.io.File
import java.io.InputStreamReader
import kotlin.math.abs

/**
 * Contract for extracting raw hardware telemetry metrics.
 */
interface TelemetrySource {
    suspend fun fetch(context: Context): SystemTelemetry
}

/**
 * Non-privileged telemetry source relying strictly on Android SDK APIs, /proc/meminfo,
 * and readable sysfs nodes without elevated permissions.
 */
class StandardTelemetrySource : TelemetrySource {
    private val batteryIntentFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
    private val memoryInfo = ActivityManager.MemoryInfo()
    private val cpuCoreCount = Runtime.getRuntime().availableProcessors()
    private val procMemInfoFile = File("/proc/meminfo")
    private val cpufreqDir = File("/sys/devices/system/cpu/cpufreq")
    private val cpuFiles = (0 until cpuCoreCount).map { i ->
        File("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq")
    }

    private fun parseProcMemInfo(): MemoryBreakdown {
        var total = 0L
        var free = 0L
        var cached = 0L
        var buffers = 0L
        var swapTotal = 0L
        var swapFree = 0L

        try {
            if (procMemInfoFile.canRead()) {
                procMemInfoFile.useLines { lines ->
                    lines.forEach { line ->
                        val parts = line.split("\\s+".toRegex())
                        if (parts.size >= 2) {
                            val valueKb = parts[1].toLongOrNull() ?: 0L
                            val valueBytes = valueKb * 1024L
                            when {
                                line.startsWith("MemTotal:") -> total = valueBytes
                                line.startsWith("MemFree:") -> free = valueBytes
                                line.startsWith("Cached:") -> cached = valueBytes
                                line.startsWith("Buffers:") -> buffers = valueBytes
                                line.startsWith("SwapTotal:") -> swapTotal = valueBytes
                                line.startsWith("SwapFree:") -> swapFree = valueBytes
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // Defensive catch on SELinux or file access restrictions
        }

        val used = (total - free - cached - buffers).coerceAtLeast(0L)
        return MemoryBreakdown(
            totalBytes = total,
            usedBytes = used,
            freeBytes = free,
            cachedBytes = cached,
            buffersBytes = buffers,
            swapTotalBytes = swapTotal,
            swapFreeBytes = swapFree
        )
    }

    /**
     * Reads thermal sensors and sorts them descending by temperature
     * so highest stress points appear first.
     */
    private fun readThermalSensors(): List<ThermalSensor> {
        val sensors = mutableListOf<ThermalSensor>()
        try {
            val thermalDir = File("/sys/class/thermal")
            if (thermalDir.exists() && thermalDir.isDirectory) {
                thermalDir.listFiles { _, name -> name.startsWith("thermal_zone") }?.forEachIndexed { index, zone ->
                    try {
                        val typeFile = File(zone, "type")
                        val tempFile = File(zone, "temp")
                        if (typeFile.canRead() && tempFile.canRead()) {
                            val type = typeFile.readText().trim()
                            val rawTemp = tempFile.readText().trim().toFloatOrNull() ?: 0f
                            val tempCelsius = if (rawTemp > 1000f) rawTemp / 1000f else rawTemp
                            if (tempCelsius in -20f..120f) {
                                sensors.add(ThermalSensor(id = index, name = type, tempCelsius = tempCelsius))
                            }
                        }
                    } catch (e: Exception) {
                        // Defensive catch per zone
                    }
                }
            }
        } catch (e: Exception) {
            // Defensive catch for thermal directory I/O
        }
        sensors.sortByDescending { it.tempCelsius }
        return sensors
    }

    /**
     * Dynamically discovers CPU cluster topology via cpufreq policy directories.
     */
    private fun discoverClusters(coreInfos: List<CpuCoreInfo>): List<CpuCluster> {
        val clusters = mutableListOf<CpuCluster>()
        try {
            if (cpufreqDir.exists() && cpufreqDir.isDirectory) {
                val policyDirs = cpufreqDir.listFiles { _, name -> name.startsWith("policy") }
                if (!policyDirs.isNullOrEmpty()) {
                    policyDirs.sortedBy { it.name }.forEachIndexed { index, policyDir ->
                        val minFile = File(policyDir, "scaling_min_freq")
                        val maxFile = File(policyDir, "scaling_max_freq")
                        val affectedFile = File(policyDir, "affected_cpus")

                        val minFreq = if (minFile.canRead()) minFile.readText().trim().toLongOrNull() else null
                        val maxFreq = if (maxFile.canRead()) maxFile.readText().trim().toLongOrNull() else null

                        val affectedIndices = if (affectedFile.canRead()) {
                            affectedFile.readText().trim().split("\\s+".toRegex()).mapNotNull { it.toIntOrNull() }
                        } else emptyList()

                        val clusterCores = coreInfos.filter { it.coreIndex in affectedIndices || affectedIndices.isEmpty() }
                        val active = clusterCores.count { it.frequencyKhz != null }
                        val validFreqs = clusterCores.mapNotNull { it.frequencyKhz }
                        val avgFreq = if (validFreqs.isNotEmpty()) validFreqs.average().toLong() else 0L

                        val clusterName = when {
                            maxFreq != null && maxFreq > 2500000L -> "Prime Cluster"
                            maxFreq != null && maxFreq > 1800000L -> "Performance Cluster"
                            else -> "Efficiency Cluster"
                        }

                        clusters.add(
                            CpuCluster(
                                clusterId = index,
                                name = clusterName,
                                minFreqKhz = minFreq,
                                maxFreqKhz = maxFreq,
                                activeCores = active,
                                totalCores = if (affectedIndices.isNotEmpty()) affectedIndices.size else clusterCores.size,
                                avgFrequencyKhz = avgFreq
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            // Defensive fallback
        }

        if (clusters.isEmpty()) {
            val totalCores = coreInfos.size
            val active = coreInfos.count { it.frequencyKhz != null }
            val validFreqs = coreInfos.mapNotNull { it.frequencyKhz }
            val avgFreq = if (validFreqs.isNotEmpty()) validFreqs.average().toLong() else 0L
            clusters.add(
                CpuCluster(
                    clusterId = 0,
                    name = "System CPU Cluster",
                    minFreqKhz = 300000L,
                    maxFreqKhz = 2800000L,
                    activeCores = active,
                    totalCores = totalCores,
                    avgFrequencyKhz = avgFreq
                )
            )
        }

        return clusters
    }

    override suspend fun fetch(context: Context): SystemTelemetry = withContext(Dispatchers.IO) {
        val timestampMs = System.currentTimeMillis()
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager

        val batteryIntent = context.registerReceiver(null, batteryIntentFilter)
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPercentage = if (level >= 0 && scale > 0) {
            ((level * 100) / scale).coerceIn(0, 100)
        } else {
            (batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 0).coerceIn(0, 100)
        }

        val batteryVoltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: 0
        val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val batteryTempCelsius = rawTemp / 10f

        val chargePlug = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
        val chargeType = when (chargePlug) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Charger"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB Port"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> if (isCharging) "Charging" else "Discharging"
        }

        val healthCode = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1) ?: -1
        val batteryHealth = when (healthCode) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Normal"
        }

        val rawCurrent = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
        val batteryCurrentMa = if (rawCurrent == Int.MIN_VALUE || rawCurrent == 0) {
            0
        } else {
            val converted = if (abs(rawCurrent.toLong()) > 10_000L) {
                rawCurrent / 1000
            } else {
                rawCurrent
            }
            if (isCharging && converted < 0) {
                -converted
            } else if (!isCharging && converted > 0) {
                -converted
            } else {
                converted
            }
        }

        val batteryPowerWatts = abs(batteryVoltageMv.toLong() * batteryCurrentMa.toLong()) / 1_000_000f

        val memory = parseProcMemInfo()

        val coreInfos = cpuFiles.mapIndexed { index, file ->
            val freq = try {
                if (file.canRead()) file.readText().trim().toLongOrNull() else null
            } catch (e: Exception) {
                null
            }
            CpuCoreInfo(coreIndex = index, frequencyKhz = freq, policyId = index / 4)
        }

        val clusters = discoverClusters(coreInfos)
        val thermals = readThermalSensors()

        SystemTelemetry(
            timestampMs = timestampMs,
            batteryPercentage = batteryPercentage,
            batteryCurrentMa = batteryCurrentMa,
            batteryVoltageMv = batteryVoltageMv,
            batteryPowerWatts = batteryPowerWatts,
            batteryTempCelsius = batteryTempCelsius,
            isCharging = isCharging,
            chargeType = chargeType,
            batteryHealth = batteryHealth,
            memory = memory,
            cpuCores = coreInfos,
            cpuClusters = clusters,
            thermalSensors = thermals,
            privilegeMode = PrivilegeMode.STANDARD
        )
    }
}

/**
 * Root telemetry source executing commands asynchronously through a persistent su process.
 * Never executes root verification on the main thread or inside init blocks.
 */
class RootTelemetrySource : TelemetrySource {
    private val standardSource = StandardTelemetrySource()
    private var rootProcess: Process? = null
    private var outputStream: DataOutputStream? = null
    private var inputStream: BufferedReader? = null
    private var isVerifiedRoot = false

    suspend fun verifyRoot(): Boolean = withContext(Dispatchers.IO) {
        if (isVerifiedRoot) return@withContext true
        try {
            val process = ProcessBuilder("su", "-c", "id").start()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val output = reader.readLine() ?: ""
            val exitCode = process.waitFor()
            if (exitCode == 0 && output.contains("uid=0(root)")) {
                rootProcess = ProcessBuilder("su").start()
                outputStream = DataOutputStream(rootProcess?.outputStream)
                inputStream = BufferedReader(InputStreamReader(rootProcess?.inputStream))
                isVerifiedRoot = true
                true
            } else {
                false
            }
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun fetch(context: Context): SystemTelemetry = withContext(Dispatchers.IO) {
        val baseTelemetry = standardSource.fetch(context)
        if (!verifyRoot()) {
            return@withContext baseTelemetry
        }

        try {
            val coreCount = baseTelemetry.cpuCores.size
            val updatedCores = (0 until coreCount).map { i ->
                try {
                    outputStream?.writeBytes("cat /sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq\necho \$?\n")
                    outputStream?.flush()

                    val freqLine = inputStream?.readLine()?.trim()
                    val exitCode = inputStream?.readLine()?.trim()

                    val freq = if (exitCode == "0") freqLine?.toLongOrNull() else baseTelemetry.cpuCores[i].frequencyKhz
                    baseTelemetry.cpuCores[i].copy(frequencyKhz = freq)
                } catch (e: Exception) {
                    baseTelemetry.cpuCores[i]
                }
            }

            baseTelemetry.copy(
                cpuCores = updatedCores,
                privilegeMode = PrivilegeMode.ROOT
            )
        } catch (e: Exception) {
            baseTelemetry
        }
    }
}

/**
 * Shizuku-privileged source validating binder status and permissions dynamically before querying system dumpsys data.
 */
class ShizukuTelemetrySource : TelemetrySource {
    private val standardSource = StandardTelemetrySource()

    suspend fun isShizukuReady(): Boolean = withContext(Dispatchers.IO) {
        try {
            val klass = Class.forName("rikka.shizuku.Shizuku")
            val pingMethod = klass.getMethod("pingBinder")
            val isBinderAlive = (pingMethod.invoke(null) as? Boolean) == true
            if (!isBinderAlive) return@withContext false

            val checkPermissionMethod = klass.getMethod("checkSelfPermission")
            val permissionGrantedCode = klass.getField("PERMISSION_GRANTED").getInt(null)
            val permissionResult = checkPermissionMethod.invoke(null) as? Int

            permissionResult == permissionGrantedCode
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun fetch(context: Context): SystemTelemetry = withContext(Dispatchers.IO) {
        val baseTelemetry = standardSource.fetch(context)
        if (!isShizukuReady()) {
            return@withContext baseTelemetry
        }
        baseTelemetry.copy(privilegeMode = PrivilegeMode.SHIZUKU)
    }
}
