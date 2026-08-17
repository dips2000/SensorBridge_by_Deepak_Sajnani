package com.example.sensorbridge.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.TriggerEvent
import android.hardware.TriggerEventListener
import android.util.Log
import com.example.sensorbridge.bluetooth.BleManager
import com.example.sensorbridge.bluetooth.ConnectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import android.content.Intent
import android.os.Build

class DeviceSensorManager(private val context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    // We define the standard sensors we care about.
    private val standardSensors = listOf(
        Pair(Sensor.TYPE_ACCELEROMETER, "Accelerometer" to "m/s²"),
        Pair(Sensor.TYPE_GYROSCOPE, "Gyroscope" to "rad/s"),
        Pair(Sensor.TYPE_MAGNETIC_FIELD, "Magnetometer" to "μT"),
        Pair(Sensor.TYPE_GRAVITY, "Gravity Sensor" to "m/s²"),
        Pair(Sensor.TYPE_LINEAR_ACCELERATION, "Linear Acceleration" to "m/s²"),
        Pair(Sensor.TYPE_ROTATION_VECTOR, "Rotation Vector" to "unitless"),
        Pair(Sensor.TYPE_STEP_COUNTER, "Step Counter" to "steps"),
        Pair(Sensor.TYPE_STEP_DETECTOR, "Step Detector" to "events"),
        Pair(Sensor.TYPE_PROXIMITY, "Proximity Sensor" to "cm"),
        Pair(Sensor.TYPE_LIGHT, "Light Sensor" to "lux"),
        Pair(Sensor.TYPE_PRESSURE, "Pressure / Barometer" to "hPa"),
        Pair(Sensor.TYPE_RELATIVE_HUMIDITY, "Relative Humidity" to "%"),
        Pair(Sensor.TYPE_AMBIENT_TEMPERATURE, "Ambient Temperature" to "°C"),
        Pair(Sensor.TYPE_SIGNIFICANT_MOTION, "Significant Motion" to "events"),
        Pair(Sensor.TYPE_GAME_ROTATION_VECTOR, "Game Rotation Vector" to "unitless"),
        Pair(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR, "Geomagnetic Rotation" to "unitless"),
        Pair(Sensor.TYPE_HEART_RATE, "Heart Rate" to "bpm")
    )

    // Store the latest data efficiently without triggering UI redraws on every single event
    private val rawSensorData = ConcurrentHashMap<Int, SensorData>()

    // BleManager reference for transmitting data
    var bleManager: BleManager? = null
    
    // Transmission state
    private val _isTransmitting = MutableStateFlow(false)
    val isTransmitting: StateFlow<Boolean> = _isTransmitting.asStateFlow()

    // Flow exposed to the UI for live updatesa for the UI
    private val _sensorDataFlow = MutableStateFlow<Map<Int, SensorData>>(emptyMap())
    val sensorDataFlow: StateFlow<Map<Int, SensorData>> = _sensorDataFlow.asStateFlow()
    
    // Update interval (delay between transmissions/UI updates)
    private val _updateIntervalMs = MutableStateFlow(100L)
    val updateIntervalMs: StateFlow<Long> = _updateIntervalMs.asStateFlow()
    
    // StateFlow to hold which sensors the user has selected
    private val _selectedSensors = MutableStateFlow<Set<Int>>(emptySet())
    val selectedSensors: StateFlow<Set<Int>> = _selectedSensors.asStateFlow()

    private var uiUpdateJob: Job? = null
    private val coroutineScope = CoroutineScope(Dispatchers.Default)

    fun toggleSensorSelection(typeId: Int) {
        val currentSelection = _selectedSensors.value.toMutableSet()
        if (currentSelection.contains(typeId)) {
            currentSelection.remove(typeId)
        } else {
            currentSelection.add(typeId)
        }
        _selectedSensors.value = currentSelection
    }

    // Android handles "Trigger Sensors" differently than continuous sensors
    private val triggerEventListener = object : TriggerEventListener() {
        override fun onTrigger(event: TriggerEvent?) {
            if (event == null) return
            val type = event.sensor.type
            // For significant motion, the value is always 1.0 when it triggers
            rawSensorData[type] = SensorData(type, event.values.clone(), event.timestamp)
            
            // Trigger sensors disable themselves after firing once, so we must re-register
            sensorManager.requestTriggerSensor(this, event.sensor)
        }
    }

    fun getAvailableSensors(): List<SensorInfo> {
        val detectedSensors = mutableListOf<SensorInfo>()
        for ((type, metadata) in standardSensors) {
            val (name, unit) = metadata
            val systemSensor = sensorManager.getDefaultSensor(type)
            
            if (systemSensor != null) {
                detectedSensors.add(
                    SensorInfo(
                        typeId = type,
                        name = name,
                        unit = unit,
                        isAvailable = true,
                        systemName = systemSensor.name,
                        manufacturer = systemSensor.vendor,
                        resolution = systemSensor.resolution,
                        maximumRange = systemSensor.maximumRange
                    )
                )
            } else {
                detectedSensors.add(
                    SensorInfo(
                        typeId = type,
                        name = name,
                        unit = unit,
                        isAvailable = false
                    )
                )
            }
        }
        return detectedSensors
    }

    // Rate options: SensorManager.SENSOR_DELAY_NORMAL, SENSOR_DELAY_UI, SENSOR_DELAY_GAME, SENSOR_DELAY_FASTEST
    fun startListening(rate: Int = SensorManager.SENSOR_DELAY_UI) {
        val availableSensors = getAvailableSensors().filter { it.isAvailable }
        for (sensorInfo in availableSensors) {
            val sensor = sensorManager.getDefaultSensor(sensorInfo.typeId)
            sensor?.let {
                if (it.type == Sensor.TYPE_SIGNIFICANT_MOTION) {
                    sensorManager.requestTriggerSensor(triggerEventListener, it)
                } else {
                    sensorManager.registerListener(this, it, rate)
                }
            }
        }

        if (uiUpdateJob == null) {
            uiUpdateJob = coroutineScope.launch {
                while (isActive) {
                    // We create a snapshot of the current data map to emit to the UI
                    val currentData = HashMap(rawSensorData)
                    _sensorDataFlow.value = currentData

                    // --- STAGE 10: TRANSMISSION LOGIC ---
                    if (_isTransmitting.value && bleManager?.connectionState?.value == ConnectionState.CONNECTED) {
                        val payload = formatSensorData(currentData)
                        if (payload.isNotEmpty()) {
                            bleManager?.sendData(payload)
                        }
                    }
                    
                    // Delay for configured interval (default 100ms = 10 updates per second)
                    delay(_updateIntervalMs.value)
                }
            }
        }
    }
    
    fun setUpdateInterval(intervalMs: Long) {
        _updateIntervalMs.value = intervalMs
    }

    fun stopListening() {
        sensorManager.unregisterListener(this)
        
        val sigMotionSensor = sensorManager.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION)
        if (sigMotionSensor != null) {
            sensorManager.cancelTriggerSensor(triggerEventListener, sigMotionSensor)
        }
        
        uiUpdateJob?.cancel()
        uiUpdateJob = null
    }

    // Force an update by unregistering and re-registering the listener.
    // This often forces the Android hardware driver to emit its current state instantly.
    fun forceUpdate(typeId: Int) {
        val sensor = sensorManager.getDefaultSensor(typeId) ?: return
        
        if (sensor.type == Sensor.TYPE_SIGNIFICANT_MOTION) {
            sensorManager.cancelTriggerSensor(triggerEventListener, sensor)
            sensorManager.requestTriggerSensor(triggerEventListener, sensor)
        } else {
            sensorManager.unregisterListener(this, sensor)
            sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
        }
    }

    // Force update all sensors
    fun forceUpdateAll() {
        stopListening()
        startListening()
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        
        val type = event.sensor.type
        // Just store the data in memory. Do NOT trigger a StateFlow update here because
        // sensors fire hundreds of times per second and will crash/freeze the UI!
        rawSensorData[type] = SensorData(type, event.values.clone(), event.timestamp)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // We can ignore this for now
    }

    // --- STAGE 10 & 11: TRANSMISSION CONTROL & FORMATTING ---
    
    fun startTransmission() {
        if (bleManager?.connectionState?.value == ConnectionState.CONNECTED && _selectedSensors.value.isNotEmpty()) {
            _isTransmitting.value = true
            
            // Stage 11: Start Foreground Service to keep app alive
            val serviceIntent = Intent(context, com.example.sensorbridge.service.SensorBridgeService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        }
    }
    
    fun stopTransmission() {
        _isTransmitting.value = false
        
        // Stage 11: Stop Foreground Service
        val serviceIntent = Intent(context, com.example.sensorbridge.service.SensorBridgeService::class.java)
        context.stopService(serviceIntent)
    }

    private fun formatSensorData(dataMap: Map<Int, SensorData>): String {
        val selected = _selectedSensors.value
        val parts = mutableListOf<String>()
        
        // Very compact formatting to fit within BLE MTU sizes
        if (selected.contains(Sensor.TYPE_ACCELEROMETER)) {
            dataMap[Sensor.TYPE_ACCELEROMETER]?.let {
                parts.add("A:%.2f,%.2f,%.2f".format(it.values[0], it.values[1], it.values[2]))
            }
        }
        if (selected.contains(Sensor.TYPE_GYROSCOPE)) {
            dataMap[Sensor.TYPE_GYROSCOPE]?.let {
                parts.add("G:%.2f,%.2f,%.2f".format(it.values[0], it.values[1], it.values[2]))
            }
        }
        if (selected.contains(Sensor.TYPE_AMBIENT_TEMPERATURE)) {
            dataMap[Sensor.TYPE_AMBIENT_TEMPERATURE]?.let {
                parts.add("T:%.1f".format(it.values[0]))
            }
        }
        if (selected.contains(Sensor.TYPE_LIGHT)) {
            dataMap[Sensor.TYPE_LIGHT]?.let {
                parts.add("L:%.0f".format(it.values[0]))
            }
        }
        if (selected.contains(Sensor.TYPE_PRESSURE)) {
            dataMap[Sensor.TYPE_PRESSURE]?.let {
                parts.add("P:%.1f".format(it.values[0]))
            }
        }
        if (selected.contains(Sensor.TYPE_SIGNIFICANT_MOTION)) {
            dataMap[Sensor.TYPE_SIGNIFICANT_MOTION]?.let {
                parts.add("M:1")
            }
        }
        if (selected.contains(Sensor.TYPE_PROXIMITY)) {
            dataMap[Sensor.TYPE_PROXIMITY]?.let {
                parts.add("PR:%.0f".format(it.values[0]))
            }
        }

        // Join the parts with a pipe character (e.g. A:1,2,3|G:1,2,3)
        return parts.joinToString("|")
    }
}
