package com.example.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.data.VpnConfiguration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object VpnConnectionManager {

    enum class VpnStatus {
        DISCONNECTED,
        CONNECTING,
        CONNECTED
    }

    private val _status = MutableStateFlow(VpnStatus.DISCONNECTED)
    val status: StateFlow<VpnStatus> = _status.asStateFlow()

    private val _connectedServer = MutableStateFlow<VpnConfiguration?>(null)
    val connectedServer: StateFlow<VpnConfiguration?> = _connectedServer.asStateFlow()

    private val _connectionTimeSecs = MutableStateFlow(0L)
    val connectionTimeSecs: StateFlow<Long> = _connectionTimeSecs.asStateFlow()

    private val _uploadSpeed = MutableStateFlow(0L) // bytes/sec
    val uploadSpeed: StateFlow<Long> = _uploadSpeed.asStateFlow()

    private val _downloadSpeed = MutableStateFlow(0L) // bytes/sec
    val downloadSpeed: StateFlow<Long> = _downloadSpeed.asStateFlow()

    private val _sessionUploadBytes = MutableStateFlow(0L)
    val sessionUploadBytes: StateFlow<Long> = _sessionUploadBytes.asStateFlow()

    private val _sessionDownloadBytes = MutableStateFlow(0L)
    val sessionDownloadBytes: StateFlow<Long> = _sessionDownloadBytes.asStateFlow()

    fun updateStatus(newStatus: VpnStatus) {
        _status.value = newStatus
        if (newStatus == VpnStatus.DISCONNECTED) {
            _connectedServer.value = null
            _connectionTimeSecs.value = 0L
            _uploadSpeed.value = 0L
            _downloadSpeed.value = 0L
            _sessionUploadBytes.value = 0L
            _sessionDownloadBytes.value = 0L
        }
    }

    fun setConnectedServer(config: VpnConfiguration?) {
        _connectedServer.value = config
    }

    fun updateMetrics(duration: Long, upSpeed: Long, downSpeed: Long, totalUp: Long, totalDown: Long) {
        _connectionTimeSecs.value = duration
        _uploadSpeed.value = upSpeed
        _downloadSpeed.value = downSpeed
        _sessionUploadBytes.value = totalUp
        _sessionDownloadBytes.value = totalDown
    }

    fun startVpn(context: Context, config: VpnConfiguration) {
        _status.value = VpnStatus.CONNECTING
        _connectedServer.value = config
        
        val intent = Intent(context, SleepyVpnService::class.java).apply {
            action = SleepyVpnService.ACTION_CONNECT
            putExtra("config_id", config.id)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun stopVpn(context: Context) {
        val intent = Intent(context, SleepyVpnService::class.java).apply {
            action = SleepyVpnService.ACTION_DISCONNECT
        }
        context.startService(intent)
    }
}
