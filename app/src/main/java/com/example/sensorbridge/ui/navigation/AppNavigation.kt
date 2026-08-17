package com.example.sensorbridge.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.sensorbridge.bluetooth.BleManager
import com.example.sensorbridge.sensor.DeviceSensorManager
import com.example.sensorbridge.ui.screens.BluetoothScreen
import com.example.sensorbridge.ui.screens.HomeScreen
import com.example.sensorbridge.ui.screens.SensorsScreen
import com.example.sensorbridge.ui.screens.SettingsScreen

@Composable
fun AppNavigation(sensorManager: DeviceSensorManager, bleManager: BleManager) {
    val navController = rememberNavController()

    Scaffold(
        bottomBar = { BottomNavBar(navController) }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("home") { 
                HomeScreen(sensorManager = sensorManager, bleManager = bleManager) 
            }
            composable("sensors") { 
                SensorsScreen(sensorManager = sensorManager) 
            }
            composable("bluetooth") { 
                BluetoothScreen(bleManager = bleManager) 
            }
            composable("settings") { 
                SettingsScreen(sensorManager = sensorManager) 
            }
        }
    }
}
