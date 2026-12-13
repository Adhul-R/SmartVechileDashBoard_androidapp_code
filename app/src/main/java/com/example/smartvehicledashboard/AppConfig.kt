package com.example.smartvehicledashboard

import java.util.UUID

// Everything you might need to change in the app is here.
object AppConfig {

    // The server. On your laptop: http://<laptop's Wi-Fi address>:3000
    // Once deployed: https://<your-name>.onrender.com  (no slash at the end)
    const val SERVER_URL = "https://smartvechiledashboard-server-code.onrender.com"

    // Only if the server has an API_KEY set; otherwise leave it empty
    const val API_KEY = ""

    // Which vehicle this phone uploads and shows
    const val VEHICLE_ID = "Vehicle_01"

    // The health unit over Bluetooth. These must match health-unit/src/ble_link.cpp
    const val DEVICE_NAME = "NarrowRoad-Health"
    val VEHICLE_SERVICE_UUID: UUID = UUID.fromString("08f821dd-4b05-433a-b4ec-f73fd42c7b6b")
    val STATUS_CHARACTERISTIC_UUID: UUID = UUID.fromString("93a58b6e-b555-4e1f-a6b6-35ab39fa532e")
    val CLIENT_CONFIG_DESCRIPTOR_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    // The health unit sends every second; this is how often the app uploads
    const val UPLOAD_INTERVAL_MS = 5_000L

    // How often the app reads the server
    const val SERVER_POLL_MS = 3_000L

    // A Bluetooth reading older than this no longer counts as live
    const val LIVE_TIMEOUT_MS = 5_000L

    // Below this, fuel and battery are LOW (the health unit sends its own flags too)
    const val LOW_PERCENT = 20
}
