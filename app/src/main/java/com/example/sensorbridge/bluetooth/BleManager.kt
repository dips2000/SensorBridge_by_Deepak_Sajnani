package com.example.sensorbridge.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

// We suppress the MissingPermission warning because we are verifying permissions in the UI
// before calling these methods.
@SuppressLint("MissingPermission")
class BleManager(context: Context) {

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val bluetoothAdapter = bluetoothManager.adapter
    private val scanner = bluetoothAdapter?.bluetoothLeScanner

    // Thread-safe map to store discovered devices, keyed by their MAC address
    private val discoveredDevicesMap = ConcurrentHashMap<String, BleDevice>()

    // The StateFlow that the UI will observe to see the list of devices
    private val _discoveredDevices = MutableStateFlow<List<BleDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<BleDevice>> = _discoveredDevices.asStateFlow()

    private var isScanning = false

    // This callback receives the results from the Bluetooth scanner
    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult?) {
            result?.let {
                val device = it.device
                val rssi = it.rssi
                val name = device.name ?: "Unknown Device"
                val address = device.address

                // Update or add the device in our map
                discoveredDevicesMap[address] = BleDevice(device, name, address, rssi)

                // Update the StateFlow for the UI
                // We sort alphabetically by name so the list is perfectly stable and doesn't jump around!
                _discoveredDevices.value = discoveredDevicesMap.values.sortedBy { dev -> 
                    if (dev.name != "Unknown Device") dev.name else dev.address 
                }
            }
        }
    }

    fun startScan() {
        if (scanner == null || isScanning) return
        
        if (!bluetoothAdapter.isEnabled) {
            // Cannot scan if bluetooth is off
            return
        }
        
        // Clear previous results
        discoveredDevicesMap.clear()
        _discoveredDevices.value = emptyList()

        // Configure scanner for high speed discovery
        val settings = android.bluetooth.le.ScanSettings.Builder()
            .setScanMode(android.bluetooth.le.ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        // Start scanning
        isScanning = true
        scanner.startScan(null, settings, scanCallback)
    }

    fun stopScan() {
        if (scanner == null || !isScanning) return
        
        if (bluetoothAdapter.isEnabled) {
            scanner.stopScan(scanCallback)
        }
        isScanning = false
    }
    
    fun isBluetoothEnabled(): Boolean {
        return bluetoothAdapter?.isEnabled == true
    }

    // --- CONNECTION LOGIC (Stage 8) ---
    
    // Default UUIDs for the ESP32 Service and Characteristic
    private val SERVICE_UUID = UUID.fromString("19b10000-e8f2-537e-4f6c-d104768a1214")
    private val CHARACTERISTIC_UUID = UUID.fromString("19b10001-e8f2-537e-4f6c-d104768a1214")

    private var bluetoothGatt: android.bluetooth.BluetoothGatt? = null
    private var targetCharacteristic: android.bluetooth.BluetoothGattCharacteristic? = null
    
    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _connectedDeviceName = MutableStateFlow<String?>(null)
    val connectedDeviceName: StateFlow<String?> = _connectedDeviceName.asStateFlow()

    private val gattCallback = object : android.bluetooth.BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: android.bluetooth.BluetoothGatt, status: Int, newState: Int) {
            if (status == android.bluetooth.BluetoothGatt.GATT_SUCCESS) {
                if (newState == android.bluetooth.BluetoothProfile.STATE_CONNECTED) {
                    _connectionState.value = ConnectionState.CONNECTED
                    // Discover services after successful connection
                    gatt.discoverServices()
                } else if (newState == android.bluetooth.BluetoothProfile.STATE_DISCONNECTED) {
                    _connectionState.value = ConnectionState.DISCONNECTED
                    _connectedDeviceName.value = null
                    targetCharacteristic = null
                    gatt.close()
                }
            } else {
                // If there is an error, disconnect
                _connectionState.value = ConnectionState.DISCONNECTED
                _connectedDeviceName.value = null
                targetCharacteristic = null
                gatt.close()
            }
        }

        override fun onServicesDiscovered(gatt: android.bluetooth.BluetoothGatt, status: Int) {
            if (status == android.bluetooth.BluetoothGatt.GATT_SUCCESS) {
                // Find our specific service
                val service = gatt.getService(SERVICE_UUID)
                if (service != null) {
                    // Find our specific characteristic inside that service
                    targetCharacteristic = service.getCharacteristic(CHARACTERISTIC_UUID)
                    if (targetCharacteristic != null) {
                        Log.d("BleManager", "Successfully found ESP32 characteristic!")
                    } else {
                        Log.e("BleManager", "Found service, but characteristic is missing!")
                    }
                } else {
                    Log.e("BleManager", "ESP32 Service not found!")
                }
            }
        }
    }

    fun sendData(payload: String) {
        val gatt = bluetoothGatt ?: return
        val characteristic = targetCharacteristic ?: return

        val bytes = payload.toByteArray(Charsets.UTF_8)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Android 13+ way
            gatt.writeCharacteristic(
                characteristic, 
                bytes, 
                android.bluetooth.BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            )
        } else {
            // Older Android way
            characteristic.value = bytes
            characteristic.writeType = android.bluetooth.BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            gatt.writeCharacteristic(characteristic)
        }
    }

    fun connectToDevice(context: Context, address: String) {
        val device = bluetoothAdapter?.getRemoteDevice(address) ?: return
        
        // Stop scanning before connecting to save power and improve connection reliability
        stopScan()
        
        _connectionState.value = ConnectionState.CONNECTING
        _connectedDeviceName.value = discoveredDevicesMap[address]?.name ?: "Unknown ESP32"
        
        // Connect to the GATT server on the device
        bluetoothGatt = device.connectGatt(context, false, gattCallback)
    }

    fun disconnect() {
        bluetoothGatt?.disconnect()
        _connectionState.value = ConnectionState.DISCONNECTED
        _connectedDeviceName.value = null
        targetCharacteristic = null
    }
}

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED
}
