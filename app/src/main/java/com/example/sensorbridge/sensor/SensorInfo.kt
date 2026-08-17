package com.example.sensorbridge.sensor

data class SensorInfo(
    val typeId: Int,
    val name: String,
    val unit: String,
    val isAvailable: Boolean = false,
    val systemName: String? = null,
    val manufacturer: String? = null,
    val resolution: Float? = null,
    val maximumRange: Float? = null
)
