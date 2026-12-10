package com.telemetry.monitor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.telemetry.monitor.ui.TelemetryScreen
import com.telemetry.monitor.ui.TelemetryTheme
import com.telemetry.monitor.ui.TelemetryViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: TelemetryViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TelemetryTheme {
                TelemetryScreen(viewModel = viewModel)
            }
        }
    }
}
