package com.example.sensorbridge

import android.app.Application
import com.example.sensorbridge.bluetooth.BleManager
import com.example.sensorbridge.sensor.DeviceSensorManager

class SensorBridgeApplication : Application() {
    lateinit var sensorManager: DeviceSensorManager
    lateinit var bleManager: BleManager

    override fun onCreate() {
        super.onCreate()
        
        // Initialize our core managers here so they survive the entire lifetime of the app,
        // even if the UI (MainActivity) is destroyed!
        sensorManager = DeviceSensorManager(this)
        bleManager = BleManager(this)
        
        // Link them together for Stage 10 data transmission
        sensorManager.bleManager = bleManager
    }
}
