#include <WiFi.h>
#include <AsyncTCP.h>
#include <ESPAsyncWebServer.h>
#include <BLEDevice.h>
#include <BLEServer.h>
#include <BLEUtils.h>
#include <BLE2902.h>

// ==========================================
// 1. BLE Configuration (Matches SensorBridge)
// ==========================================
#define SERVICE_UUID        "19b10000-e8f2-537e-4f6c-d104768a1214"
#define CHARACTERISTIC_UUID "19b10001-e8f2-537e-4f6c-d104768a1214"

BLEServer* pServer = NULL;
BLECharacteristic* pCharacteristic = NULL;
bool bleConnected = false;

// Global variables to hold the latest sensor data
float accelX = 0.0, accelY = 0.0, accelZ = 0.0;
float gyroX = 0.0,  gyroY = 0.0,  gyroZ = 0.0;

// Thread-safe raw data buffer
String rawBleData = "";
bool newDataAvailable = false;

// ==========================================
// 2. Wi-Fi AP & Web Server Configuration
// ==========================================
const char* ssid = "ESP32-Car-Game"; // The Wi-Fi network name
const char* password = "";           // Open network (no password)

AsyncWebServer server(80);
AsyncWebSocket ws("/ws");

// ==========================================
// 3. The HTML5 Game (Stored in Flash Memory)
// ==========================================
const char index_html[] PROGMEM = R"rawliteral(
<!DOCTYPE html>
<html>
<head>
  <title>SensorBridge Car Game</title>
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
  <style>
    body { margin: 0; padding: 0; overflow: hidden; background-color: #2c3e50; font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif; color: white; }
    canvas { display: block; margin: 0 auto; background-color: #34495e; box-shadow: 0 0 20px rgba(0,0,0,0.5); }
    #ui { position: absolute; top: 10px; left: 10px; z-index: 10; pointer-events: none; }
    h1 { margin: 0; font-size: 24px; color: #1abc9c; }
    p { margin: 5px 0; font-size: 14px; color: #bdc3c7; }
    #status { font-weight: bold; color: #e74c3c; }
  </style>
</head>
<body>
  <div id="ui">
    <h1>SensorBridge Game</h1>
    <p>Status: <span id="status">Disconnected</span></p>
    <p id="debugData">Tilt phone to play!</p>
  </div>
  <canvas id="gameCanvas"></canvas>

  <script>
    const canvas = document.getElementById('gameCanvas');
    const ctx = canvas.getContext('2d');
    
    // Make canvas full screen
    function resizeCanvas() {
      canvas.width = window.innerWidth;
      canvas.height = window.innerHeight;
    }
    window.addEventListener('resize', resizeCanvas);
    resizeCanvas();

    // Smooth targets for 1:1 responsive feel
    let targetSpeed = 5;
    let currentSpeed = 5;
    let targetCarX = canvas.width / 2;
    let carX = canvas.width / 2;
    let carY = canvas.height - 150;
    const carWidth = 60;
    const carHeight = 100;
    
    let roadLinesY = 0;
    
    // Sensor Data variables
    let ax = 0, ay = 0, az = 0;
    let gx = 0, gy = 0, gz = 0;

    // --- WEBSOCKET CONNECTION ---
    var gateway = `ws://${window.location.hostname}/ws`;
    var websocket;
    
    function initWebSocket() {
      console.log('Trying to open a WebSocket connection...');
      websocket = new WebSocket(gateway);
      websocket.onopen    = onOpen;
      websocket.onclose   = onClose;
      websocket.onmessage = onMessage;
    }
    
    function onOpen(event) {
      console.log('Connection opened');
      document.getElementById('status').innerText = "Connected!";
      document.getElementById('status').style.color = "#2ecc71";
    }
    
    function onClose(event) {
      console.log('Connection closed');
      document.getElementById('status').innerText = "Disconnected. Retrying...";
      document.getElementById('status').style.color = "#e74c3c";
      setTimeout(initWebSocket, 2000);
    }
    
    function onMessage(event) {
      // Parse the JSON data sent from ESP32
      const data = JSON.parse(event.data);
      ax = data.ax;
      ay = data.ay;
      gx = data.gx;
      
      document.getElementById('debugData').innerText = `Speed (ay): ${ay.toFixed(1)} | Steering (ax): ${ax.toFixed(1)}`;
      
      // --- REALTIME 1:1 CONTROLS ---
      // 1. Forward/Backward tilt maps directly to Target Speed
      targetSpeed = 6 + (ay * 3); 
      if (targetSpeed < 0) targetSpeed = 0;
      if (targetSpeed > 35) targetSpeed = 35;
      
      // 2. Left/Right tilt maps DIRECTLY to Car position on screen
      // Phone flat = Car in center of road
      // Phone tilt left = Car moves left
      const center = canvas.width / 2;
      targetCarX = center - (ax * 50); 
      
      // Keep target inside road boundaries
      if (targetCarX < 80) targetCarX = 80;
      if (targetCarX > canvas.width - 80) targetCarX = canvas.width - 80;
    }
    
    window.addEventListener('load', onLoad);
    function onLoad(event) {
      initWebSocket();
      requestAnimationFrame(gameLoop);
    }

    // --- GAME RENDERING LOOP ---
    function drawCar(x, y) {
      // Body
      ctx.fillStyle = '#e74c3c';
      ctx.beginPath();
      ctx.roundRect(x - carWidth/2, y, carWidth, carHeight, 10);
      ctx.fill();
      
      // Windshield
      ctx.fillStyle = '#95a5a6';
      ctx.beginPath();
      ctx.roundRect(x - carWidth/2 + 5, y + 20, carWidth - 10, 25, 5);
      ctx.fill();
      
      // Headlights
      ctx.fillStyle = '#f1c40f';
      ctx.beginPath();
      ctx.arc(x - carWidth/2 + 10, y + 5, 5, 0, Math.PI * 2);
      ctx.arc(x + carWidth/2 - 10, y + 5, 5, 0, Math.PI * 2);
      ctx.fill();
    }

    function gameLoop() {
      // Exponential Interpolation (LERP) for 60 FPS Butter-Smooth Motion
      carX += (targetCarX - carX) * 0.2;
      currentSpeed += (targetSpeed - currentSpeed) * 0.2;

      // 2. Draw Background (Scrolling Road)
      ctx.fillStyle = '#34495e';
      ctx.fillRect(0, 0, canvas.width, canvas.height);
      
      // Draw road lines scrolling at currentSpeed
      ctx.fillStyle = '#ecf0f1';
      roadLinesY += currentSpeed;
      if (roadLinesY > 100) roadLinesY = 0;
      
      for (let i = -100; i < canvas.height + 100; i += 100) {
        ctx.fillRect(canvas.width / 2 - 5, i + roadLinesY, 10, 50);
      }
      
      // Draw road edges
      ctx.fillStyle = '#2c3e50';
      ctx.fillRect(0, 0, 50, canvas.height); // Left grass
      ctx.fillRect(canvas.width - 50, 0, 50, canvas.height); // Right grass

      // 3. Draw Car
      drawCar(carX, carY);
      
      requestAnimationFrame(gameLoop);
    }
  </script>
</body>
</html>
)rawliteral";

// ==========================================
// 4. ESP32 Logic & Callbacks
// ==========================================

// Handle WebSocket events (New clients connecting)
void onEvent(AsyncWebSocket *server, AsyncWebSocketClient *client, AwsEventType type, void *arg, uint8_t *data, size_t len) {
  if (type == WS_EVT_CONNECT) {
    Serial.printf("WebSocket client #%u connected from %s\n", client->id(), client->remoteIP().toString().c_str());
  } else if (type == WS_EVT_DISCONNECT) {
    Serial.printf("WebSocket client #%u disconnected\n", client->id());
  }
}

// BLE Connection Callbacks
class MyServerCallbacks: public BLEServerCallbacks {
    void onConnect(BLEServer* pServer) {
      bleConnected = true;
      Serial.println("App Connected via BLE!");
    };
    void onDisconnect(BLEServer* pServer) {
      bleConnected = false;
      Serial.println("App Disconnected. Restarting BLE Advertising...");
      BLEDevice::startAdvertising();
    }
};

// BLE Data Receiver Callbacks
class MyCallbacks: public BLECharacteristicCallbacks {
    void onWrite(BLECharacteristic *pCharacteristic) {
      // KEEP THIS EXTREMELY SHORT! 
      // Do not do String parsing here or the ESP32 will stack-overflow and reset.
      rawBleData = String(pCharacteristic->getValue().c_str());
      newDataAvailable = true;
    }
};

void setup() {
  Serial.begin(115200);
  delay(2000); // Wait for Serial Monitor to catch up
  Serial.println("\n\n--- ESP32 Boot Sequence Started ---");
  
  // --- Start Wi-Fi Access Point ---
  Serial.println("1. Setting up Wi-Fi Access Point...");
  WiFi.softAP(ssid, password);
  Serial.print("   AP IP Address: ");
  Serial.println(WiFi.softAPIP());

  // --- Start Web Server ---
  Serial.println("2. Initializing Web Server...");
  ws.onEvent(onEvent);
  server.addHandler(&ws);
  
  server.on("/", HTTP_GET, [](AsyncWebServerRequest *request){
    request->send_P(200, "text/html", index_html);
  });
  
  server.begin();
  Serial.println("   Web Server Started on port 80");

  // --- Start BLE Server ---
  Serial.println("Setting up BLE Server...");
  BLEDevice::init("ESP32_Game_Bridge");
  pServer = BLEDevice::createServer();
  pServer->setCallbacks(new MyServerCallbacks());
  
  BLEService *pService = pServer->createService(SERVICE_UUID);
  pCharacteristic = pService->createCharacteristic(
                      CHARACTERISTIC_UUID,
                      BLECharacteristic::PROPERTY_WRITE | BLECharacteristic::PROPERTY_WRITE_NR
                    );
  pCharacteristic->setCallbacks(new MyCallbacks());
  pService->start();
  
  BLEAdvertising *pAdvertising = BLEDevice::getAdvertising();
  pAdvertising->addServiceUUID(SERVICE_UUID);
  pAdvertising->setScanResponse(true);
  pAdvertising->setMinPreferred(0x06);
  pAdvertising->setMinPreferred(0x12);
  BLEDevice::startAdvertising();
  Serial.println("BLE Advertising Started!");
}

void loop() {
  // Clean up WebSocket clients
  ws.cleanupClients();

  // Parse new BLE data safely in the main loop
  if (newDataAvailable) {
    String rxValue = rawBleData;
    newDataAvailable = false; // Reset flag
    
    if (rxValue.length() > 0) {
      int startIndex = 0;
      int pipeIndex = rxValue.indexOf('|');
      
      while(startIndex < rxValue.length()) {
         String chunk;
         if (pipeIndex == -1) {
            chunk = rxValue.substring(startIndex);
            startIndex = rxValue.length();
         } else {
            chunk = rxValue.substring(startIndex, pipeIndex);
            startIndex = pipeIndex + 1;
            pipeIndex = rxValue.indexOf('|', startIndex);
         }

         int colonIndex = chunk.indexOf(':');
         if (colonIndex != -1) {
            String prefix = chunk.substring(0, colonIndex);
            String values = chunk.substring(colonIndex + 1);
            
            if (prefix == "A") {
              sscanf(values.c_str(), "%f,%f,%f", &accelX, &accelY, &accelZ);
            } else if (prefix == "G") {
              sscanf(values.c_str(), "%f,%f,%f", &gyroX, &gyroY, &gyroZ);
            }
         }
      }

      // --- ZERO-LATENCY INSTANT BROADCAST ---
      // Push immediately to WebSockets the microsecond data arrives!
      if (ws.count() > 0) {
        char jsonBuffer[128];
        snprintf(jsonBuffer, sizeof(jsonBuffer), "{\"ax\":%.2f,\"ay\":%.2f,\"az\":%.2f,\"gx\":%.2f,\"gy\":%.2f,\"gz\":%.2f}", 
                 accelX, accelY, accelZ, gyroX, gyroY, gyroZ);
        ws.textAll(String(jsonBuffer));
      }
    }
  }
}
