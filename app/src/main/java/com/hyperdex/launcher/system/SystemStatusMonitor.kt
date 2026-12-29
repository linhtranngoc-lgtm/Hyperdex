package com.hyperdex.launcher.system

import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SystemStatus(
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val wifiConnected: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val mediaVolume: Int = 8,
    val mediaMaxVolume: Int = 15,
    val isMuted: Boolean = false,
    val timeText: String = "00:00",
    val dateText: String = "01/01"
)

class SystemStatusMonitor(private val context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    private val _status = MutableStateFlow(SystemStatus())
    val status: StateFlow<SystemStatus> = _status.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var clockJob: Job? = null
    private var started = false
    private var lastNonZeroVolume = 8

    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("dd/MM", Locale.getDefault())

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent == null) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            val statusCode = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = statusCode == BatteryManager.BATTERY_STATUS_CHARGING ||
                statusCode == BatteryManager.BATTERY_STATUS_FULL
            val pct = if (level >= 0) (level * 100) / scale else _status.value.batteryPercent
            _status.value = _status.value.copy(batteryPercent = pct, isCharging = charging)
        }
    }

    fun start() {
        if (started) {
            refreshNow()
            return
        }
        started = true
        runCatching {
            context.registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }
        refreshNow()
        clockJob?.cancel()
        clockJob = scope.launch {
            while (isActive) {
                refreshNow()
                delay(15_000L)
            }
        }
    }

    fun stop() {
        if (!started) return
        started = false
        clockJob?.cancel()
        clockJob = null
        runCatching { context.unregisterReceiver(batteryReceiver) }
    }

    fun refreshNow() {
        val now = Date()
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVol)
        if (curVol > 0) lastNonZeroVolume = curVol

        val wifi = runCatching {
            val active = connectivityManager.activeNetwork
            val caps = connectivityManager.getNetworkCapabilities(active)
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }.getOrDefault(false)

        val bt = runCatching {
            bluetoothManager?.adapter?.isEnabled == true
        }.getOrDefault(false)

        _status.value = _status.value.copy(
            wifiConnected = wifi,
            bluetoothEnabled = bt,
            mediaVolume = curVol,
            mediaMaxVolume = maxVol,
            isMuted = curVol == 0,
            timeText = timeFormat.format(now),
            dateText = dateFormat.format(now)
        )
    }

    fun setMediaVolume(value: Int) {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val clamped = value.coerceIn(0, maxVol)
        runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, 0)
        }
        if (clamped > 0) lastNonZeroVolume = clamped
        _status.value = _status.value.copy(
            mediaVolume = clamped,
            mediaMaxVolume = maxVol,
            isMuted = clamped == 0
        )
    }

    fun toggleMute() {
        val cur = _status.value.mediaVolume
        if (cur > 0) {
            lastNonZeroVolume = cur
            setMediaVolume(0)
        } else {
            setMediaVolume(lastNonZeroVolume.coerceAtLeast(1))
        }
    }
}
