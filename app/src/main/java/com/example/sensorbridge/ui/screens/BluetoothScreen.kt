package com.example.sensorbridge.ui.screens

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sensorbridge.bluetooth.BleManager
import com.example.sensorbridge.bluetooth.BleDevice
import com.example.sensorbridge.bluetooth.ConnectionState
import com.example.sensorbridge.ui.theme.PrimaryAccent

@Composable
fun BluetoothScreen(bleManager: BleManager) {
    var hasPermissions by remember { mutableStateOf(false) }
    var isScanning by remember { mutableStateOf(false) }
    val discoveredDevices by bleManager.discoveredDevices.collectAsState()
    val connectionState by bleManager.connectionState.collectAsState()
    val connectedDeviceName by bleManager.connectedDeviceName.collectAsState()
    val context = LocalContext.current

    // Launchers for system settings intents
    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { _ -> 
        // We could check if they enabled it, but let's just let the user press scan again
    }

    val enableGpsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { _ -> 
        // User returns from GPS settings
    }

    // Helper to check if GPS is actually on
    fun isGpsEnabled(): Boolean {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) || 
               locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }

    // Define the permissions we need based on the Android version
    val permissionsToRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS
        )
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
    } else {
        arrayOf(
            Manifest.permission.BLUETOOTH,
            Manifest.permission.BLUETOOTH_ADMIN,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    }

    // This launcher handles showing the system permission dialog
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissionsMap ->
        // Check if all requested permissions were granted
        hasPermissions = permissionsMap.values.all { it }
    }

    // Automatically request permissions when the screen opens
    LaunchedEffect(Unit) {
        permissionLauncher.launch(permissionsToRequest)
    }
    
    // Stop scanning if we navigate away
    DisposableEffect(Unit) {
        onDispose {
            if (isScanning) {
                bleManager.stopScan()
                isScanning = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Bluetooth Connection",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = PrimaryAccent,
            modifier = Modifier.padding(bottom = 24.dp)
        )

        if (!hasPermissions) {
            // Show a message if the user denied permissions
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Permissions Required", 
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "SensorBridge needs Bluetooth and Location permissions to find your ESP32.",
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { permissionLauncher.launch(permissionsToRequest) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("GRANT PERMISSIONS")
                    }
                }
            }
        } else {
            // Show the actual Bluetooth UI
            if (isScanning) {
                Button(
                    onClick = { 
                        bleManager.stopScan()
                        isScanning = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop, 
                        contentDescription = null, 
                        tint = Color.White,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text("STOP SCANNING", color = Color.White, fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = { 
                        if (!bleManager.isBluetoothEnabled()) {
                            // Ask user to turn on Bluetooth using a system dialog!
                            enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                        } else if (!isGpsEnabled()) {
                            // Ask user to turn on GPS by jumping them straight to the settings page!
                            enableGpsLauncher.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                        } else {
                            // Everything is on, let's scan!
                            bleManager.startScan() 
                            isScanning = true
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryAccent)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bluetooth, 
                        contentDescription = null, 
                        tint = Color.Black,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text("SCAN FOR ESP32", color = Color.Black, fontWeight = FontWeight.Bold)
                }
                
                if (!bleManager.isBluetoothEnabled()) {
                    Text(
                        "Please turn ON Bluetooth in your phone settings first!",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Note: Android requires Location Services (GPS) to be turned ON to scan for Bluetooth Low Energy devices.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(12.dp)
                )
            }
            // --- CONNECTION STATUS UI ---
            if (connectionState != ConnectionState.DISCONNECTED) {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (connectionState == ConnectionState.CONNECTED) 
                                           Color(0xFF1B5E20) else MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (connectionState == ConnectionState.CONNECTING) "Connecting to..." else "Connected to",
                                color = if (connectionState == ConnectionState.CONNECTED) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                            Text(
                                text = connectedDeviceName ?: "Unknown Device",
                                color = if (connectionState == ConnectionState.CONNECTED) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                        }
                        
                        if (connectionState == ConnectionState.CONNECTING) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), color = PrimaryAccent)
                        } else if (connectionState == ConnectionState.CONNECTED) {
                            Button(
                                onClick = { bleManager.disconnect() },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            ) {
                                Text("DISCONNECT")
                            }
                        }
                    }
                    
                    if (connectionState == ConnectionState.CONNECTED) {
                        Divider(color = Color.DarkGray)
                        Button(
                            onClick = { 
                                // Test transmission with some dummy data
                                bleManager.sendData("TEST: Hello from Android!") 
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryAccent)
                        ) {
                            Text("TEST DATA TRANSMISSION", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            // ----------------------------
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Discovered Devices", 
                    fontWeight = FontWeight.SemiBold
                )
                if (isScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = PrimaryAccent,
                        strokeWidth = 2.dp
                    )
                }
            }
            
            Divider(modifier = Modifier.padding(vertical = 8.dp), color = Color.DarkGray)

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (discoveredDevices.isEmpty()) {
                    item {
                        Text(
                            text = if (isScanning) "Scanning the airwaves..." else "No devices found yet. Tap scan.",
                            color = Color.Gray,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    items(discoveredDevices) { device ->
                        BleDeviceCard(
                            device = device,
                            onClick = { bleManager.connectToDevice(context, device.address) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BleDeviceCard(device: BleDevice, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = device.name ?: "Unknown Device",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (device.name?.contains("ESP32", ignoreCase = true) == true) PrimaryAccent else Color.White
                )
                Text(
                    text = "${device.rssi} dBm",
                    fontSize = 14.sp,
                    color = if (device.rssi > -60) PrimaryAccent else Color.Gray
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = device.address,
                fontSize = 12.sp,
                color = Color.Gray
            )
        }
    }
}
