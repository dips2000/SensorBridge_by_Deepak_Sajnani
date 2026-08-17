package com.example.sensorbridge.utils

object SampleCode {
    const val ESP32_SKETCH = """/*
  SensorBridge ESP32/Arduino BLE Receiver Example
  
  This sketch turns your ESP32 into a BLE Server that connects to the 
  SensorBridge Android app. It receives the live sensor data strings,
  splits them up, and prints the raw values to the Serial Monitor.

  You can use these parsed values to control drones, robots, smart 
  lights, or anything else you can imagine!

  Hardware Required: ESP32 or compatible BLE board.
  Software Required: Arduino IDE with ESP32 board support installed.
*/

#include <BLEDevice.h>
#include <BLEServer.h>
#include <BLEUtils.h>
#include <BLE2902.h>

// These UUIDs MUST match exactly with the Android app
#define SERVICE_UUID        "19b10000-e8f2-537e-4f6c-d104768a1214"
#define CHARACTERISTIC_UUID "19b10001-e8f2-537e-4f6c-d104768a1214"

BLEServer* pServer = NULL;
BLECharacteristic* pCharacteristic = NULL;
bool deviceConnected = false;

// Callback class for connection events
class MyServerCallbacks: public BLEServerCallbacks {
    void onConnect(BLEServer* pServer) {
      deviceConnected = true;
      Serial.println("Android Phone Connected!");
    };

    void onDisconnect(BLEServer* pServer) {
      deviceConnected = false;
      Serial.println("Android Phone Disconnected.");
      // Restart advertising so the phone can reconnect
      BLEDevice::startAdvertising();
      Serial.println("Waiting for reconnect...");
    }
};

// Callback class for receiving data from the phone
class MyCallbacks: public BLECharacteristicCallbacks {
    void onWrite(BLECharacteristic *pCharacteristic) {
      String rxValue = pCharacteristic->getValue().c_str();

      if (rxValue.length() > 0) {
        Serial.println("--- New Data Packet ---");
        Serial.println("Raw Packet: " + rxValue);

        // The data comes in format: "A:1.0,2.0,3.0|G:0.1,0.2,0.3|T:25.5"
        // Let's parse it!
        
        int startIndex = 0;
        int pipeIndex = rxValue.indexOf('|');
        
        while(startIndex < rxValue.length()) {
           String chunk;
           if (pipeIndex == -1) {
              chunk = rxValue.substring(startIndex); // Last chunk
              startIndex = rxValue.length();
           } else {
              chunk = rxValue.substring(startIndex, pipeIndex);
              startIndex = pipeIndex + 1;
              pipeIndex = rxValue.indexOf('|', startIndex);
           }

           // Now process the individual sensor chunk (e.g., "A:1.0,2.0,3.0")
           int colonIndex = chunk.indexOf(':');
           if (colonIndex != -1) {
              String sensorPrefix = chunk.substring(0, colonIndex);
              String valuesStr = chunk.substring(colonIndex + 1);
              
              if (sensorPrefix == "A") {
                Serial.println("Accelerometer: " + valuesStr);
              } 
              else if (sensorPrefix == "G") {
                Serial.println("Gyroscope: " + valuesStr);
              }
              else if (sensorPrefix == "T") {
                Serial.println("Temperature: " + valuesStr);
              }
              else if (sensorPrefix == "L") {
                Serial.println("Light Level: " + valuesStr);
              }
           }
        }
        Serial.println("-----------------------");
      }
    }
};

void setup() {
  Serial.begin(115200);
  Serial.println("Starting SensorBridge BLE Server...");

  // 1. Initialize BLE Device
  BLEDevice::init("ESP32_SensorBridge");

  // 2. Create BLE Server
  pServer = BLEDevice::createServer();
  pServer->setCallbacks(new MyServerCallbacks());

  // 3. Create BLE Service
  BLEService *pService = pServer->createService(SERVICE_UUID);

  // 4. Create BLE Characteristic for Receiving Data
  pCharacteristic = pService->createCharacteristic(
                      CHARACTERISTIC_UUID,
                      BLECharacteristic::PROPERTY_WRITE |
                      BLECharacteristic::PROPERTY_WRITE_NR
                    );

  pCharacteristic->setCallbacks(new MyCallbacks());

  // 5. Start the service
  pService->start();

  // 6. Start advertising
  BLEAdvertising *pAdvertising = BLEDevice::getAdvertising();
  pAdvertising->addServiceUUID(SERVICE_UUID);
  pAdvertising->setScanResponse(true);
  pAdvertising->setMinPreferred(0x06);
  pAdvertising->setMinPreferred(0x12);
  BLEDevice::startAdvertising();
  
  Serial.println("BLE Advertising Started! Open the app and connect.");
}

void loop() {
  delay(1000); 
}
"""
}
