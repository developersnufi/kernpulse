package com.telemetry.monitor.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.telemetry.monitor.data.PrivilegeMode
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TelemetryScreen(
    viewModel: TelemetryViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        "System Telemetry",
                        style = MaterialTheme.typography.headlineLarge
                    )
                },
                actions = {
                    when (val state = uiState) {
                        is TelemetryUiState.Loading -> {
                            Badge(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest) {
                                Text("CONNECTING", modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                        is TelemetryUiState.Success -> {
                            val modeText = when (state.privilegeMode) {
                                PrivilegeMode.ROOT -> "ROOT"
                                PrivilegeMode.SHIZUKU -> "SHIZUKU"
                                PrivilegeMode.STANDARD -> "STANDARD"
                            }
                            val modeContainerColor = when (state.privilegeMode) {
                                PrivilegeMode.ROOT -> MaterialTheme.colorScheme.errorContainer
                                PrivilegeMode.SHIZUKU -> MaterialTheme.colorScheme.tertiaryContainer
                                PrivilegeMode.STANDARD -> MaterialTheme.colorScheme.secondaryContainer
                            }
                            val modeContentColor = when (state.privilegeMode) {
                                PrivilegeMode.ROOT -> MaterialTheme.colorScheme.onErrorContainer
                                PrivilegeMode.SHIZUKU -> MaterialTheme.colorScheme.onTertiaryContainer
                                PrivilegeMode.STANDARD -> MaterialTheme.colorScheme.onSecondaryContainer
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(end = 16.dp)
                            ) {
                                FilterChip(
                                    selected = state.isPaused,
                                    onClick = { viewModel.togglePause() },
                                    label = { Text(if (state.isPaused) "PAUSED" else "LIVE") }
                                )

                                Badge(containerColor = modeContainerColor) {
                                    Text(
                                        text = modeText,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = modeContentColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                val isCharging = state.current.isCharging
                                Badge(
                                    containerColor = if (isCharging) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer
                                ) {
                                    Text(
                                        text = if (isCharging) "CHARGING" else "DISCHARGING",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isCharging) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.surface
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = uiState is TelemetryUiState.Loading,
                enter = fadeIn(spring(stiffness = Spring.StiffnessLow)),
                exit = fadeOut(spring(stiffness = Spring.StiffnessLow))
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }

            AnimatedVisibility(
                visible = uiState is TelemetryUiState.Success,
                enter = fadeIn(spring(stiffness = Spring.StiffnessLow)),
                exit = fadeOut(spring(stiffness = Spring.StiffnessLow))
            ) {
                val state = uiState as? TelemetryUiState.Success
                if (state != null) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HistoryTimeRange.entries.forEach { timeRange ->
                                FilterChip(
                                    selected = state.selectedTimeRange == timeRange,
                                    onClick = { viewModel.setTimeRange(timeRange) },
                                    label = { Text(timeRange.label, style = MaterialTheme.typography.labelLarge) }
                                )
                            }
                        }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .animateContentSize(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            item {
                                HeroBatteryCard(state, onTap = { viewModel.openDetailSheet(DetailSheetType.BATTERY) })
                            }
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Max),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        RamUsageCard(state, onTap = { viewModel.openDetailSheet(DetailSheetType.MEMORY) })
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        ThermalCard(state, onTap = { viewModel.openDetailSheet(DetailSheetType.THERMAL) })
                                    }
                                }
                            }
                            item {
                                CpuCoresCard(state, onTap = { viewModel.openDetailSheet(DetailSheetType.CPU_CLUSTERS) })
                            }
                        }
                    }

                    state.selectedDetailSheet?.let { detailType ->
                        TelemetryDetailBottomSheet(
                            type = detailType,
                            state = state,
                            onDismiss = { viewModel.closeDetailSheet() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HeroBatteryCard(
    state: TelemetryUiState.Success,
    onTap: () -> Unit
) {
    val telemetry = state.current
    val isCharging = telemetry.isCharging
    val primaryColor = if (isCharging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    val gradientBrush = Brush.verticalGradient(
        colors = listOf(
            primaryColor.copy(alpha = 0.35f),
            primaryColor.copy(alpha = 0.0f)
        )
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onTap() },
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "BATTERY STATUS",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
                Text(
                    text = "DETAILS ➔",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "${telemetry.batteryPercentage}%",
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Column(horizontalAlignment = Alignment.End) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (telemetry.batteryCurrentMa >= 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.errorContainer,
                        contentColor = if (telemetry.batteryCurrentMa >= 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer
                    ) {
                        Text(
                            text = "${telemetry.batteryCurrentMa} mA • %.2f W".format(Locale.US, telemetry.batteryPowerWatts),
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${telemetry.batteryVoltageMv} mV • ${telemetry.chargeType}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "CURRENT FLOW (${state.selectedTimeRange.label.uppercase()})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            ExpressiveSparkline(
                dataPoints = state.currentHistoryMa.map { it.toFloat() },
                modifier = Modifier.fillMaxWidth(),
                lineColor = primaryColor,
                gradientBrush = gradientBrush,
                showZeroLine = true,
                zeroLineColor = MaterialTheme.colorScheme.onPrimaryContainer,
                showEndpointDot = true
            )
        }
    }
}

@Composable
fun RamUsageCard(
    state: TelemetryUiState.Success,
    onTap: () -> Unit
) {
    val telemetry = state.current
    val usedGb = telemetry.memory.usedBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
    val totalGb = telemetry.memory.totalBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
    val currentRatio = state.ramHistoryRatio.lastOrNull() ?: if (totalGb > 0.0) (usedGb / totalGb).toFloat() else 0f
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val gradientBrush = Brush.verticalGradient(
        colors = listOf(
            tertiaryColor.copy(alpha = 0.35f),
            tertiaryColor.copy(alpha = 0.0f)
        )
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .clickable { onTap() },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "MEMORY",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "%.1f GB".format(Locale.US, usedGb),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { currentRatio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = MaterialTheme.colorScheme.tertiary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            ExpressiveSparkline(
                dataPoints = state.ramHistoryRatio,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                lineColor = MaterialTheme.colorScheme.onTertiaryContainer,
                gradientBrush = gradientBrush,
                showZeroLine = false,
                showEndpointDot = false
            )
        }
    }
}

@Composable
fun ThermalCard(
    state: TelemetryUiState.Success,
    onTap: () -> Unit
) {
    val telemetry = state.current
    val hottestSensor = telemetry.thermalSensors.firstOrNull()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .clickable { onTap() },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "THERMAL (PEAK)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "%.1f °C".format(Locale.US, hottestSensor?.tempCelsius ?: telemetry.batteryTempCelsius),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = hottestSensor?.name ?: "Battery Sensor",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CpuCoresCard(
    state: TelemetryUiState.Success,
    onTap: () -> Unit
) {
    val telemetry = state.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onTap() },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CPU CORES (${telemetry.cpuCores.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${telemetry.cpuClusters.size} CLUSTERS ➔",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                telemetry.cpuCores.forEachIndexed { index, core ->
                    val freqKhz = core.frequencyKhz
                    val freqMhz = freqKhz?.let { it / 1000 } ?: 0L
                    val isOnline = freqKhz != null
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (isOnline) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.errorContainer,
                        contentColor = if (isOnline) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onErrorContainer
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "C$index",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isOnline) "$freqMhz" else "OFF",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (isOnline) "MHz" else "SEC",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelemetryDetailBottomSheet(
    type: DetailSheetType,
    state: TelemetryUiState.Success,
    onDismiss: () -> Unit
) {
    val telemetry = state.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            when (type) {
                DetailSheetType.BATTERY -> {
                    Text("Battery System Analysis", style = MaterialTheme.typography.headlineMedium)
                    Spacer(modifier = Modifier.height(16.dp))
                    DetailRow("Battery Level", "${telemetry.batteryPercentage}%")
                    DetailRow("Current Flow", "${telemetry.batteryCurrentMa} mA")
                    DetailRow("Power Draw / Charge", "%.2f Watts".format(Locale.US, telemetry.batteryPowerWatts))
                    DetailRow("Voltage", "${telemetry.batteryVoltageMv} mV")
                    DetailRow("Temperature", "%.1f °C".format(Locale.US, telemetry.batteryTempCelsius))
                    DetailRow("Charging Source", telemetry.chargeType)
                    DetailRow("Health Status", telemetry.batteryHealth)
                }
                DetailSheetType.MEMORY -> {
                    Text("Memory Breakdown (/proc/meminfo)", style = MaterialTheme.typography.headlineMedium)
                    Spacer(modifier = Modifier.height(16.dp))
                    val totalGb = telemetry.memory.totalBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
                    val usedGb = telemetry.memory.usedBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
                    val freeGb = telemetry.memory.freeBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
                    val cachedGb = telemetry.memory.cachedBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
                    val swapTotalGb = telemetry.memory.swapTotalBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
                    val swapFreeGb = telemetry.memory.swapFreeBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
                    DetailRow("Total Physical RAM", "%.2f GB".format(Locale.US, totalGb))
                    DetailRow("Used RAM", "%.2f GB".format(Locale.US, usedGb))
                    DetailRow("Free RAM", "%.2f GB".format(Locale.US, freeGb))
                    DetailRow("Page Cache", "%.2f GB".format(Locale.US, cachedGb))
                    DetailRow("ZRAM / Swap Total", "%.2f GB".format(Locale.US, swapTotalGb))
                    DetailRow("ZRAM / Swap Free", "%.2f GB".format(Locale.US, swapFreeGb))
                }
                DetailSheetType.THERMAL -> {
                    Text("Thermal Zones Analysis (Sorted Peak)", style = MaterialTheme.typography.headlineMedium)
                    Spacer(modifier = Modifier.height(16.dp))
                    if (telemetry.thermalSensors.isEmpty()) {
                        Text("No readable thermal zone nodes found.", style = MaterialTheme.typography.bodyLarge)
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.heightIn(max = 350.dp)
                        ) {
                            items(telemetry.thermalSensors) { sensor ->
                                DetailRow(sensor.name, "%.1f °C".format(Locale.US, sensor.tempCelsius))
                            }
                        }
                    }
                }
                DetailSheetType.CPU_CLUSTERS -> {
                    Text("CPU Topology & Clusters", style = MaterialTheme.typography.headlineMedium)
                    Spacer(modifier = Modifier.height(16.dp))
                    telemetry.cpuClusters.forEach { cluster ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(cluster.name, style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Active Cores: ${cluster.activeCores} / ${cluster.totalCores}", style = MaterialTheme.typography.bodyMedium)
                                val avgMhz = cluster.avgFrequencyKhz / 1000
                                Text("Average Clock: $avgMhz MHz", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Close")
            }
        }
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
