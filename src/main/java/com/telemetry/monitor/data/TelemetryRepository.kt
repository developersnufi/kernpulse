package com.telemetry.monitor.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

interface TelemetryRepository {
    fun observeTelemetry(intervalMs: Long = 1000L): Flow<SystemTelemetry>
    suspend fun getCurrentPrivilegeMode(): PrivilegeMode
}

class AndroidTelemetryRepository(
    private val context: Context
) : TelemetryRepository {

    private val standardSource = StandardTelemetrySource()
    private val rootSource = RootTelemetrySource()
    private val shizukuSource = ShizukuTelemetrySource()
    private var resolvedSource: TelemetrySource? = null

    private suspend fun getActiveSource(): TelemetrySource = withContext(Dispatchers.IO) {
        resolvedSource?.let { return@withContext it }
        val source = when {
            rootSource.verifyRoot() -> rootSource
            shizukuSource.isShizukuReady() -> shizukuSource
            else -> standardSource
        }
        resolvedSource = source
        source
    }

    override suspend fun getCurrentPrivilegeMode(): PrivilegeMode = withContext(Dispatchers.IO) {
        when (getActiveSource()) {
            is RootTelemetrySource -> PrivilegeMode.ROOT
            is ShizukuTelemetrySource -> PrivilegeMode.SHIZUKU
            else -> PrivilegeMode.STANDARD
        }
    }

    override fun observeTelemetry(intervalMs: Long): Flow<SystemTelemetry> = flow {
        val source = getActiveSource()
        while (true) {
            val telemetry = try {
                source.fetch(context)
            } catch (e: Exception) {
                standardSource.fetch(context)
            }
            emit(telemetry)
            delay(intervalMs)
        }
    }.flowOn(Dispatchers.IO)
}
