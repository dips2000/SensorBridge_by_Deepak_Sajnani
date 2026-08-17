package com.example.sensorbridge.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import com.example.sensorbridge.sensor.DeviceSensorManager
import com.example.sensorbridge.ui.theme.PrimaryAccent
import com.example.sensorbridge.utils.SampleCode

@Composable
fun SettingsScreen(sensorManager: DeviceSensorManager) {
    val currentInterval by sensorManager.updateIntervalMs.collectAsState()
    val context = LocalContext.current
    
    val createFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    outputStream.write(SampleCode.ESP32_SKETCH.toByteArray())
                }
                Toast.makeText(context, "Sample code saved!", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to save file: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Settings",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = PrimaryAccent,
            modifier = Modifier.padding(bottom = 24.dp)
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Transmission Interval", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = PrimaryAccent)
                Text("How frequently should the app send data to the ESP32?", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                
                Spacer(modifier = Modifier.height(16.dp))

                IntervalOption(
                    title = "Fastest (50ms)",
                    description = "20 Updates per second. Best for motion tracking.",
                    interval = 50L,
                    currentInterval = currentInterval,
                    onSelect = { sensorManager.setUpdateInterval(50L) }
                )
                
                IntervalOption(
                    title = "Normal (100ms)",
                    description = "10 Updates per second. Good balance.",
                    interval = 100L,
                    currentInterval = currentInterval,
                    onSelect = { sensorManager.setUpdateInterval(100L) }
                )
                
                IntervalOption(
                    title = "Battery Saver (500ms)",
                    description = "2 Updates per second. Best for environment sensors.",
                    interval = 500L,
                    currentInterval = currentInterval,
                    onSelect = { sensorManager.setUpdateInterval(500L) }
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Developer Guide
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Developer Guide (MCU Connection)", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = PrimaryAccent)
                Spacer(modifier = Modifier.height(8.dp))
                
                Text(
                    "SensorBridge is designed to stream data to ANY Bluetooth Low Energy (BLE) compatible microcontroller (ESP32, Arduino Nano 33 BLE, Raspberry Pi, etc.).\n\n" +
                    "To receive data, you must program your MCU to act as a BLE Server with the following exact UUIDs:",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, 
                    fontSize = 14.sp
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                Text("Service UUID:", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("19b10000-e8f2-537e-4f6c-d104768a1214", fontSize = 14.sp, color = PrimaryAccent)
                
                Spacer(modifier = Modifier.height(8.dp))
                Text("Characteristic UUID (RX):", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("19b10001-e8f2-537e-4f6c-d104768a1214", fontSize = 14.sp, color = PrimaryAccent)
                
                Spacer(modifier = Modifier.height(16.dp))
                Text("How it works:", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    "1. Your MCU starts advertising as a BLE Server.\n" +
                    "2. You connect to it using this app.\n" +
                    "3. The app writes string packets (e.g., 'A:1.0,2.0,3.0|G:0.1,0.2,0.3') directly to the Characteristic UUID using 'Write Without Response'.\n" +
                    "4. Your MCU parses the incoming string and uses the data to control motors, drones, or UI elements!",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, 
                    fontSize = 14.sp
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                Text("Need an example?", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { createFileLauncher.launch("ESP32_Arduino_Sample.ino") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryAccent)
                ) {
                    Text("SAVE SAMPLE CODE TO DEVICE", color = androidx.compose.ui.graphics.Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
        
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
fun IntervalOption(title: String, description: String, interval: Long, currentInterval: Long, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = currentInterval == interval,
            onClick = onSelect,
            colors = RadioButtonDefaults.colors(selectedColor = PrimaryAccent)
        )
        Column(modifier = Modifier.padding(start = 8.dp)) {
            Text(text = title, fontWeight = FontWeight.SemiBold)
            Text(text = description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
