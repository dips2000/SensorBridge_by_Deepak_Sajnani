# SensorBridge 📡

**SensorBridge** is an open-source Android application designed to transform any smartphone into a powerful, multi-sensor telemetry remote control. It bridges the gap between your phone's internal hardware and external microcontrollers (like ESP32, Arduino, or Raspberry Pi) by streaming real-time sensor data over Bluetooth Low Energy (BLE).

Whether you are building a gesture-controlled drone, a robotic arm, or simply logging environmental data, SensorBridge makes it incredibly easy to pipe high-speed data directly to your MCU.

---

## ✨ Key Features
- **Universal Sensor Support**: Streams data from Accelerometers, Gyroscopes, Magnetometers, Temperature sensors, Light sensors, and more!
- **High-Speed BLE Engine**: Uses a compact, pipe-delimited data protocol (`A:1.0,2.0,3.0|G:0.1,0.2,0.3`) for lightning-fast transmission via BLE `Write Without Response`.
- **Live Oscilloscope Dashboard**: Real-time, hardware-accelerated graphs plot your sensor data (X, Y, Z axes) seamlessly on your phone.
- **Background Streaming**: Runs a persistent Foreground Service, allowing you to turn off your phone screen or put it in your pocket without dropping the Bluetooth connection.
- **Configurable Polling Rates**: Choose between 50ms (Motion tracking), 100ms (Balanced), or 500ms (Battery Saver) transmission intervals.

---

## 🛠️ How it Works

1. **Flash your MCU**: Program your ESP32 or Arduino to act as a BLE Server.
2. **Connect the App**: Open SensorBridge, scan for your MCU, and connect.
3. **Select Sensors**: Check the boxes for the sensors you want to track.
4. **Start Transmission**: The app will instantly begin writing string packets to your MCU. Parse the strings and use the data!

---

## 📡 BLE UUID Configuration
To receive data, your MCU must advertise the following exact UUIDs:

- **Service UUID**: `19b10000-e8f2-537e-4f6c-d104768a1214`
- **RX Characteristic UUID**: `19b10001-e8f2-537e-4f6c-d104768a1214`

> **Note:** The app writes data to the RX Characteristic. Make sure your MCU sets this characteristic property to `PROPERTY_WRITE` or `PROPERTY_WRITE_NR`.

---

## 💻 Sample Code (ESP32/Arduino)

A fully functional Arduino IDE sketch for the ESP32 is included in the project! 
You can find it at [`ESP32_Arduino_Sample.txt`](./ESP32_Arduino_Sample.txt), or you can download it directly from the **Settings** tab within the app.

---

## 📱 Screenshots & UI

*(Add screenshots of your application here! Great places to screenshot: The Home Dashboard with the live graphs, the Sensor Selection screen, and the Settings tab).*

---

## 🚀 Building from Source

1. Clone this repository: `git clone https://github.com/yourusername/SensorBridge.git`
2. Open the project in **Android Studio**.
3. Let Gradle sync and download dependencies (Jetpack Compose, Navigation, etc.).
4. Click **Run** to install it on your Android device (Android 8.0+ required, Android 12+ recommended for BLE features).

---

## 📝 License

This project is licensed under the MIT License - feel free to use it for your own personal and commercial robotics projects!
