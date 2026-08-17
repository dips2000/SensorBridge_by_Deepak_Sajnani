package com.example.sensorbridge.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sensorbridge.sensor.DeviceSensorManager
import com.example.sensorbridge.sensor.SensorData
import com.example.sensorbridge.sensor.SensorInfo
import com.example.sensorbridge.ui.theme.PrimaryAccent

@Composable
fun SensorsScreen(sensorManager: DeviceSensorManager) {
    val sensors = sensorManager.getAvailableSensors()
    val sensorDataMap by sensorManager.sensorDataFlow.collectAsState()
    val selectedSensors by sensorManager.selectedSensors.collectAsState()

    DisposableEffect(Unit) {
        sensorManager.startListening()
        onDispose {
            sensorManager.stopListening()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Available Sensors",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = PrimaryAccent
            )
            
            TextButton(onClick = { sensorManager.forceUpdateAll() }) {
                Text("UPDATE ALL", fontSize = 12.sp, color = PrimaryAccent)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(sensors) { sensor ->
                val isSelected = selectedSensors.contains(sensor.typeId)
                SensorCard(
                    sensor = sensor,
                    data = sensorDataMap[sensor.typeId],
                    isSelected = isSelected,
                    onRefresh = { sensorManager.forceUpdate(sensor.typeId) },
                    onToggleSelection = { sensorManager.toggleSensorSelection(sensor.typeId) }
                )
            }
        }
    }
}

@Composable
fun SensorCard(
    sensor: SensorInfo,
    data: SensorData?,
    isSelected: Boolean,
    onRefresh: () -> Unit,
    onToggleSelection: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                             else MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (sensor.isAvailable) {
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { onToggleSelection() },
                            colors = CheckboxDefaults.colors(checkedColor = PrimaryAccent)
                        )
                    }
                    Text(
                        text = sensor.name,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (sensor.isAvailable) {
                        TextButton(onClick = onRefresh, contentPadding = PaddingValues(0.dp)) {
                            Text("UPDATE", fontSize = 10.sp, color = PrimaryAccent)
                        }
                    }
                    val statusColor = if (sensor.isAvailable) PrimaryAccent else Color.Red
                    val statusText = if (sensor.isAvailable) "Available" else "Not Available"
                    
                    Text(
                        text = statusText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            if (sensor.isAvailable) {
                if (data != null) {
                    Text(
                        text = "Live Value: ${data.values.joinToString(", ") { "%.3f".format(it) }} ${sensor.unit}",
                        color = PrimaryAccent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                } else {
                    Text("Waiting for live data...", color = Color.Gray, fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
                }
                
                Text("Unit: ${sensor.unit}", color = Color.LightGray, fontSize = 14.sp)
                sensor.manufacturer?.let {
                    Text("Manufacturer: $it", color = Color.Gray, fontSize = 12.sp)
                }
                sensor.resolution?.let {
                    Text("Resolution: $it", color = Color.Gray, fontSize = 12.sp)
                }
                sensor.maximumRange?.let {
                    Text("Max Range: $it", color = Color.Gray, fontSize = 12.sp)
                }
            } else {
                Text("This sensor is not present on your device.", color = Color.Gray, fontSize = 12.sp)
            }
        }
    }
}
