package com.sovetchik.platform

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import java.util.UUID

data class ScannedWatch(val name: String, val address: String, val rssi: Int)

object WearableState {
    @Volatile var connectedName: String? = null
    @Volatile var lastBpm: Int = 0
    @Volatile var lastPulseAt: Long = 0L
    @Volatile var statusText: String = "Часы не подключены"
    @Volatile var lastRmssdMs: Double? = null
    @Volatile var lastStressLevel: String = "Неизвестно"


    // --- HRV / RR-интервалы (вариабельность ритма и индекс стресса) ---
    private val rrHistoryMs = ArrayDeque<Double>()

    fun parseAndRecordRrIntervals(value: ByteArray, flags: Int, startOffset: Int) {
        val hasRr = (flags and 0x10) != 0
        if (!hasRr) return

        var offset = startOffset
        synchronized(rrHistoryMs) {
            while (offset + 1 < value.size) {
                val rawRr = (value[offset].toInt() and 0xFF) or ((value[offset + 1].toInt() and 0xFF) shl 8)
                val rrMs = (rawRr * 1000.0) / 1024.0
                if (rrMs in 250.0..2500.0) { // Фильтр артефактов (24–240 уд/мин)
                    rrHistoryMs.addLast(rrMs)
                    if (rrHistoryMs.size > 30) rrHistoryMs.removeFirst()
                }
                offset += 2
            }
            if (rrHistoryMs.size >= 5) {
                val list = rrHistoryMs.toList()
                var sumSqDiff = 0.0
                for (i in 1 until list.size) {
                    val diff = list[i] - list[i - 1]
                    sumSqDiff += diff * diff
                }
                val rmssd = kotlin.math.sqrt(sumSqDiff / (list.size - 1))
                lastRmssdMs = rmssd
                lastStressLevel = when {
                    rmssd < 15.0 -> "Высокий стресс / утомление"
                    rmssd < 30.0 -> "Повышенная нагрузка"
                    else -> "Норма (спокойствие)"
                }
            }
        }
    }
}

class WearableBridge(
    private val context: Context,
    private val onCriticalPulse: (reason: String) -> Unit = {}
) {
    companion object {
        val HR_SERVICE_UUID: UUID = UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb")
        val HR_MEASUREMENT_UUID: UUID = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
        private const val PREFS = "sovetchik_wearable"

        fun getSavedAddress(ctx: Context): String =
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("mac", "").orEmpty()

        fun getSavedName(ctx: Context): String =
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("name", "").orEmpty()

        fun saveWatch(ctx: Context, name: String, address: String) {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("name", name)
                .putString("mac", address)
                .apply()
        }

        fun clearWatch(ctx: Context) {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
            WearableState.connectedName = null
            WearableState.lastBpm = 0
            WearableState.statusText = "Часы отключены"
        }
    }

    private val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? = btManager?.adapter
    private var gatt: BluetoothGatt? = null
    private var scanCb: ScanCallback? = null
    private var abnormalPulseSince = 0L

    fun hasBlePermissions(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val c = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
            val s = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
            return c && s
        }
        return true
    }

    @SuppressLint("MissingPermission")
    fun startScan(onFound: (ScannedWatch) -> Unit) {
        if (!hasBlePermissions()) {
            WearableState.statusText = "Нет разрешения Bluetooth"
            return
        }
        val scanner = adapter?.bluetoothLeScanner ?: run {
            WearableState.statusText = "Включите Bluetooth на телефоне"
            return
        }
        stopScan()
        val seen = mutableSetOf<String>()
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val dev = result.device ?: return
                val addr = dev.address ?: return
                if (!seen.add(addr)) return
                val devName = try { dev.name } catch (_: Throwable) { null }
                val label = if (!devName.isNullOrBlank()) devName else "BLE-устройство ($addr)"
                onFound(ScannedWatch(label, addr, result.rssi))
            }
        }
        scanCb = cb
        try { scanner.startScan(cb) } catch (_: Throwable) {}
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        val cb = scanCb ?: return
        scanCb = null
        try { adapter?.bluetoothLeScanner?.stopScan(cb) } catch (_: Throwable) {}
    }

    @SuppressLint("MissingPermission")
    fun connectSavedIfAny() {
        val mac = getSavedAddress(context)
        val name = getSavedName(context).ifBlank { mac }
        if (mac.isBlank() || !hasBlePermissions()) return
        val dev = try { adapter?.getRemoteDevice(mac) } catch (_: Throwable) { null } ?: return
        disconnect()
        WearableState.statusText = "Подключение к $name..."
        gatt = try {
            dev.connectGatt(context, true, object : BluetoothGattCallback() {
                override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                    if (newState == BluetoothProfile.STATE_CONNECTED) {
                        WearableState.connectedName = name
                        WearableState.statusText = "Подключено: $name"
                        try { g.discoverServices() } catch (_: Throwable) {}
                    } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                        WearableState.connectedName = null
                        WearableState.statusText = "Ожидание сигнала от $name..."
                    }
                }

                override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                    val hrChar = g.getService(HR_SERVICE_UUID)?.getCharacteristic(HR_MEASUREMENT_UUID)
                    if (hrChar != null) {
                        try {
                            g.setCharacteristicNotification(hrChar, true)
                            val desc = hrChar.getDescriptor(CCCD_UUID)
                            if (desc != null) {
                                @Suppress("DEPRECATION")
                                desc.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                                @Suppress("DEPRECATION")
                                g.writeDescriptor(desc)
                            }
                            WearableState.statusText = "Пульсометр активен ($name)"
                        } catch (_: Throwable) {}
                    } else {
                        WearableState.statusText = "Подключено ($name), ждём трансляцию пульса"
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                    if (characteristic.uuid == HR_MEASUREMENT_UUID) {
                        @Suppress("DEPRECATION")
                        val data = characteristic.value ?: return
                        if (data.size >= 2) {
                            val flags = data[0].toInt()
                            val _rrFlags = data[0].toInt() and 0xFF
                            var _rrOffset = if ((_rrFlags and 0x01) != 0) 3 else 2
                            if ((_rrFlags and 0x08) != 0) _rrOffset += 2
                            WearableState.parseAndRecordRrIntervals(data, _rrFlags, _rrOffset)
                            val bpm = if ((flags and 0x01) != 0 && data.size >= 3) {
                                (data[1].toInt() and 0xFF) or ((data[2].toInt() and 0xFF) shl 8)
                            } else {
                                data[1].toInt() and 0xFF
                            }
                            if (bpm in 25..240) {
                                handleHeartRate(bpm, name)
                            }
                        }
                    }
                }
            })
        } catch (_: Throwable) { null }
    }

    private fun handleHeartRate(bpm: Int, watchName: String) {
        val now = System.currentTimeMillis()
        WearableState.lastBpm = bpm
        WearableState.lastPulseAt = now
        WearableState.statusText = "Пульс: $bpm уд/мин ($watchName)"

        if (bpm < 42 || bpm > 135) {
            if (abnormalPulseSince == 0L) abnormalPulseSince = now
            else if (now - abnormalPulseSince >= 15_000L) {
                abnormalPulseSince = 0L
                onCriticalPulse("Критический пульс на часах: $bpm уд/мин")
            }
        } else {
            abnormalPulseSince = 0L
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        try { gatt?.close() } catch (_: Throwable) {}
        gatt = null
    }
}
