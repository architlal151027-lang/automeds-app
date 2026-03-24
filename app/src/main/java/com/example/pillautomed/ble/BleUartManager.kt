package com.example.pillautomed.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.util.Locale
import java.util.UUID

class BleUartManager(private val context: Context) {
    interface Listener {
        fun onConnectionStateChanged(connected: Boolean)
        fun onDeviceFound(deviceName: String, address: String)
        fun onPacketReceived(packet: String)
        fun onError(message: String)
    }

    private val appContext = context.applicationContext
    private val bluetoothManager =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager.adapter
    private val mainHandler = Handler(Looper.getMainLooper())

    private val serviceUuid = UUID.fromString(BleConstants.SERVICE_UUID)
    private val rxUuid = UUID.fromString(BleConstants.RX_CHAR_UUID)
    private val txUuid = UUID.fromString(BleConstants.TX_CHAR_UUID)
    private val cccdUuid = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    private var bluetoothGatt: BluetoothGatt? = null
    private var txCharacteristic: BluetoothGattCharacteristic? = null
    private var rxCharacteristic: BluetoothGattCharacteristic? = null
    private var listener: Listener? = null
    private val messageBuffer = StringBuilder()
    private var scanning = false
    private var connecting = false
    private var scanAttempts = 0
    private var servicesDiscoveryAttempts = 0

    private val scanner
        get() = bluetoothAdapter?.bluetoothLeScanner

    fun setListener(listener: Listener?) {
        this.listener = listener
    }

    fun isConnected(): Boolean = bluetoothGatt != null && txCharacteristic != null && rxCharacteristic != null

    @SuppressLint("MissingPermission")
    fun startScanAndConnect(resetAttempts: Boolean = true) {
        if (scanning) return
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            listener?.onError("Bluetooth is OFF on phone")
            return
        }
        val scanner = scanner ?: run {
            listener?.onError("BLE scanner unavailable")
            return
        }
        disconnect(notifyListener = false)
        connecting = false
        if (resetAttempts) scanAttempts = 1
        servicesDiscoveryAttempts = 0
        scanning = true
        // Do not force a service UUID filter. Some ESP32 stacks advertise name only,
        // so filtering by UUID can miss the device even when Bluetooth settings can see it.
        val filters = emptyList<ScanFilter>()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        scanner.startScan(filters, settings, scanCallback)
        mainHandler.postDelayed({
            if (scanning) {
                stopScan()
                if (!connecting && scanAttempts < 2) {
                    // Retry once; some phones miss first scan window.
                    scanAttempts += 1
                    startScanAndConnect(resetAttempts = false)
                } else {
                    listener?.onError("Device not found. Keep dispenser ON and nearby.")
                }
            }
        }, 15_000)
    }

    @SuppressLint("MissingPermission")
    fun disconnect(notifyListener: Boolean = true) {
        stopScan()
        txCharacteristic = null
        rxCharacteristic = null
        bluetoothGatt?.close()
        bluetoothGatt = null
        connecting = false
        if (notifyListener) listener?.onConnectionStateChanged(false)
    }

    @SuppressLint("MissingPermission")
    fun sendLine(message: String): Boolean {
        val gatt = bluetoothGatt ?: return false
        val target = rxCharacteristic ?: return false
        val packet = "$message\n".toByteArray(Charsets.UTF_8)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeCharacteristic(target, packet, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT) == BluetoothGatt.GATT_SUCCESS
        } else {
            @Suppress("DEPRECATION")
            target.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            @Suppress("DEPRECATION")
            target.value = packet
            @Suppress("DEPRECATION")
            gatt.writeCharacteristic(target)
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopScan() {
        if (!scanning) return
        scanning = false
        scanner?.stopScan(scanCallback)
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val advertisedUuids = result.scanRecord?.serviceUuids?.map { it.uuid } ?: emptyList()
            val advertisedName = result.scanRecord?.deviceName ?: ""
            val name = device.name ?: advertisedName
            val nameLower = name.lowercase(Locale.US)
            val exactNameMatch = name.equals(BleConstants.DEVICE_NAME, ignoreCase = true)
            val looseNameMatch = nameLower.contains(BleConstants.DEVICE_NAME_FALLBACK.lowercase(Locale.US))
            val isTarget =
                exactNameMatch ||
                    looseNameMatch ||
                    serviceUuid in advertisedUuids
            if (!isTarget) return
            stopScan()
            listener?.onDeviceFound(device.name ?: BleConstants.DEVICE_NAME, device.address)
            connecting = true
            bluetoothGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                device.connectGatt(appContext, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
            } else {
                device.connectGatt(appContext, false, gattCallback)
            }
        }

        override fun onScanFailed(errorCode: Int) {
            scanning = false
            listener?.onError("Scan failed: $errorCode")
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                listener?.onError("Connection error: $status")
                disconnect(notifyListener = false)
                listener?.onConnectionStateChanged(false)
                return
            }
            if (newState == android.bluetooth.BluetoothProfile.STATE_CONNECTED) {
                connecting = false
                listener?.onConnectionStateChanged(true)
                // Some ESP32 stacks need a short delay before service discovery.
                mainHandler.postDelayed({
                    gatt.discoverServices()
                }, 500)
            } else if (newState == android.bluetooth.BluetoothProfile.STATE_DISCONNECTED) {
                disconnect(notifyListener = false)
                listener?.onConnectionStateChanged(false)
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                listener?.onError("Service discovery failed: $status")
                disconnect(notifyListener = false)
                listener?.onConnectionStateChanged(false)
                return
            }
            val service: BluetoothGattService = gatt.getService(serviceUuid) ?: run {
                if (servicesDiscoveryAttempts < 1) {
                    servicesDiscoveryAttempts += 1
                    mainHandler.postDelayed({ gatt.discoverServices() }, 700)
                    return
                }
                listener?.onError("UART service missing on dispenser")
                disconnect(notifyListener = false)
                listener?.onConnectionStateChanged(false)
                return
            }
            rxCharacteristic = service.getCharacteristic(rxUuid)
            txCharacteristic = service.getCharacteristic(txUuid)
            if (rxCharacteristic == null || txCharacteristic == null) {
                listener?.onError("UART characteristics missing on dispenser")
                disconnect(notifyListener = false)
                listener?.onConnectionStateChanged(false)
                return
            }
            enableNotifications(gatt, txCharacteristic!!)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            handleCharacteristic(characteristic)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleBytes(value)
        }

        @Deprecated("Deprecated in Java")
        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                listener?.onError("Notify setup failed: $status")
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun enableNotifications(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic
    ) {
        gatt.setCharacteristicNotification(characteristic, true)
        val descriptor = characteristic.getDescriptor(cccdUuid) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
        } else {
            @Suppress("DEPRECATION")
            descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            @Suppress("DEPRECATION")
            gatt.writeDescriptor(descriptor)
        }
    }

    @Suppress("DEPRECATION")
    private fun handleCharacteristic(characteristic: BluetoothGattCharacteristic) {
        handleBytes(characteristic.value ?: return)
    }

    private fun handleBytes(bytes: ByteArray) {
        val text = bytes.toString(Charsets.UTF_8)
        messageBuffer.append(text)
        var newLinePos = messageBuffer.indexOf("\n")
        while (newLinePos >= 0) {
            val packet = messageBuffer.substring(0, newLinePos).trim()
            if (packet.isNotEmpty()) listener?.onPacketReceived(packet)
            messageBuffer.delete(0, newLinePos + 1)
            newLinePos = messageBuffer.indexOf("\n")
        }
    }
}
