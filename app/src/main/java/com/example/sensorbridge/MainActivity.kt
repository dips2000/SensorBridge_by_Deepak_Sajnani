package com.example.sensorbridge

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.sensorbridge.bluetooth.BleManager
import com.example.sensorbridge.sensor.DeviceSensorManager
import com.example.sensorbridge.ui.navigation.AppNavigation
import com.example.sensorbridge.ui.theme.SensorBridgeTheme

class MainActivity : ComponentActivity() {
    private lateinit var sensorManager: DeviceSensorManager
    private lateinit var bleManager: BleManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Retrieve the global managers from our custom Application class
        val app = application as SensorBridgeApplication
        sensorManager = app.sensorManager
        bleManager = app.bleManager

        setContent {
            SensorBridgeTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation(sensorManager, bleManager)
                }
            }
        }
    }
}
