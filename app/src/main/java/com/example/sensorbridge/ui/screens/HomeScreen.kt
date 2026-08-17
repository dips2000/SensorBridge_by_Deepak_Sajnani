package com.example.sensorbridge.ui.screens

import android.hardware.Sensor
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.sensorbridge.bluetooth.BleManager
import com.example.sensorbridge.bluetooth.ConnectionState
import com.example.sensorbridge.sensor.DeviceSensorManager
import com.example.sensorbridge.sensor.SensorData
import com.example.sensorbridge.ui.theme.PrimaryAccent

@Composable
fun HomeScreen(sensorManager: DeviceSensorManager, bleManager: BleManager) {
    // Collect the live stream of sensor data
    val sensorDataMap by sensorManager.sensorDataFlow.collectAsState()
    val selectedSensors by sensorManager.selectedSensors.collectAsState()
    val connectionState by bleManager.connectionState.collectAsState()
    val connectedDeviceName by bleManager.connectedDeviceName.collectAsState()
    val isTransmitting by sensorManager.isTransmitting.collectAsState()
    
    val availableCount = sensorManager.getAvailableSensors().count { it.isAvailable }
    val selectedCount = selectedSensors.size

    // Start listening when screen opens, stop when it closes
    DisposableEffect(Unit) {
        sensorManager.startListening()
        onDispose {
            sensorManager.stopListening()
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
            text = "SensorBridge",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = PrimaryAccent,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        StatusCard(availableCount, selectedCount, connectionState, connectedDeviceName, isTransmitting)
        Spacer(modifier = Modifier.height(16.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("LIVE SENSOR DATA", fontWeight = FontWeight.Bold, color = PrimaryAccent)
            TextButton(onClick = { sensorManager.forceUpdateAll() }) {
                Text("UPDATE ALL", fontSize = 12.sp, color = PrimaryAccent)
            }
        }
        
        // Pass the live data to the UI
        LiveSensorData(sensorDataMap)
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // Only show start/stop buttons if we are connected and have sensors selected
        if (connectionState == ConnectionState.CONNECTED) {
            Spacer(modifier = Modifier.height(24.dp))
            
            if (!isTransmitting) {
                Button(
                    onClick = { sensorManager.startTransmission() },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryAccent),
                    enabled = selectedCount > 0
                ) {
                    Text(
                        if (selectedCount > 0) "START TRANSMISSION" else "SELECT A SENSOR FIRST", 
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Button(
                    onClick = { sensorManager.stopTransmission() },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("STOP TRANSMISSION", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun StatusCard(availableCount: Int, selectedCount: Int, connectionState: ConnectionState, deviceName: String?, isTransmitting: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            val isBluetoothOn = connectionState != ConnectionState.DISCONNECTED
            StatusRow(
                "Bluetooth:", 
                if (isBluetoothOn) "● Active" else "● Disconnected", 
                if (isBluetoothOn) PrimaryAccent else Color.Red
            )
            
            val espStatus = when (connectionState) {
                ConnectionState.CONNECTED -> "● Connected to ${deviceName ?: "ESP32"}"
                ConnectionState.CONNECTING -> "● Connecting..."
                ConnectionState.DISCONNECTED -> "● Not Connected"
            }
            val espColor = when (connectionState) {
                ConnectionState.CONNECTED -> PrimaryAccent
                ConnectionState.CONNECTING -> Color.Yellow
                ConnectionState.DISCONNECTED -> Color.Red
            }
            StatusRow("ESP32:", espStatus, espColor)
            
            StatusRow("Sensors:", "● $availableCount Available / $selectedCount Selected", PrimaryAccent)
            
            val transStatus = if (isTransmitting) "● ON (Broadcasting)" else "● OFF"
            val transColor = if (isTransmitting) Color(0xFF00E676) else Color.Gray
            StatusRow("Transmission:", transStatus, transColor)
        }
    }
}

@Composable
fun StatusRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, fontWeight = FontWeight.SemiBold)
        Text(text = value, color = valueColor, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun LiveSensorData(sensorDataMap: Map<Int, SensorData>) {
    val historySize = 50
    // Maintain a rolling history of sensor values for the graphs
    val historyMap = remember { mutableMapOf<Int, MutableList<FloatArray>>() }
    
    // Update history map with new data (driven by 10Hz recompositions from StateFlow)
    for ((type, data) in sensorDataMap) {
        val list = historyMap.getOrPut(type) { mutableListOf() }
        list.add(data.values.clone())
        if (list.size > historySize) {
            list.removeAt(0)
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            val accel = sensorDataMap[Sensor.TYPE_ACCELEROMETER]
            if (accel != null) {
                val accelStr = "X: %.2f | Y: %.2f | Z: %.2f".format(accel.values[0], accel.values[1], accel.values[2])
                SensorDataRow("Accelerometer (m/s²)", accelStr)
                SensorGraph(historyMap[Sensor.TYPE_ACCELEROMETER] ?: emptyList(), 20f, Modifier.fillMaxWidth().height(80.dp))
                Spacer(modifier = Modifier.height(16.dp))
            } else {
                SensorDataRow("Accelerometer", "Waiting for data...")
            }

            val gyro = sensorDataMap[Sensor.TYPE_GYROSCOPE]
            if (gyro != null) {
                val gyroStr = "X: %.2f | Y: %.2f | Z: %.2f".format(gyro.values[0], gyro.values[1], gyro.values[2])
                SensorDataRow("Gyroscope (rad/s)", gyroStr)
                SensorGraph(historyMap[Sensor.TYPE_GYROSCOPE] ?: emptyList(), 10f, Modifier.fillMaxWidth().height(80.dp))
                Spacer(modifier = Modifier.height(16.dp))
            } else {
                SensorDataRow("Gyroscope", "Waiting for data...")
            }

            val temp = sensorDataMap[Sensor.TYPE_AMBIENT_TEMPERATURE]
            val tempStr = if (temp != null) "%.1f °C".format(temp.values[0]) else "Waiting/Not Available"
            SensorDataRow("Temperature", tempStr)

            val light = sensorDataMap[Sensor.TYPE_LIGHT]
            val lightStr = if (light != null) "%.1f lux".format(light.values[0]) else "Waiting/Not Available"
            SensorDataRow("Light", lightStr)

            val pressure = sensorDataMap[Sensor.TYPE_PRESSURE]
            val pressureStr = if (pressure != null) "%.1f hPa".format(pressure.values[0]) else "Waiting/Not Available"
            SensorDataRow("Pressure", pressureStr)
        }
    }
}

@Composable
fun SensorGraph(history: List<FloatArray>, maxValue: Float, modifier: Modifier = Modifier) {
    if (history.isEmpty()) return
    val numValues = history.first().size
    // X axis (Red), Y axis (Green), Z axis (Blue)
    val colors = listOf(Color(0xFFFF5252), Color(0xFF69F0AE), Color(0xFF448AFF)) 

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val stepX = width / 50f
        val midY = height / 2f
        
        // Draw center zero line
        drawLine(
            color = Color.DarkGray,
            start = Offset(0f, midY),
            end = Offset(width, midY),
            strokeWidth = 1f
        )
        
        for (i in 0 until numValues) {
            val path = Path()
            history.forEachIndexed { index, values ->
                val x = index * stepX
                val rawVal = if (i < values.size) values[i] else 0f
                // Clamp and normalize to -1..1
                val clamped = rawVal.coerceIn(-maxValue, maxValue)
                val normalized = clamped / maxValue
                // Map to Canvas Y (inverted: negative values should go below midY)
                val y = midY - (normalized * midY)
                
                if (index == 0) {
                    path.moveTo(x, y)
                } else {
                    path.lineTo(x, y)
                }
            }
            drawPath(
                path = path,
                color = colors.getOrElse(i) { Color.White },
                style = Stroke(width = 3f)
            )
        }
    }
}

@Composable
fun SensorDataRow(sensorName: String, sensorValue: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(text = sensorName, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text(text = sensorValue, color = Color.LightGray, fontSize = 14.sp)
    }
}
