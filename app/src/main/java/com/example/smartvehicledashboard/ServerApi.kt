package com.example.smartvehicledashboard

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

// Talks to the Node.js server: uploads readings, and reads the latest one.
object ServerApi {

    private const val TIMEOUT_MS = 15_000  // a sleeping free server can take a while to wake

    // GET /api/vehicle-data. Throws with a readable message if it fails.
    suspend fun fetchVehicleData(vehicleId: String = AppConfig.VEHICLE_ID): VehicleData =
        withContext(Dispatchers.IO) {
            val url = URL("${AppConfig.SERVER_URL}/api/vehicle-data?vehicleId=$vehicleId")
            val connection = url.openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "GET"
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS

                val code = connection.responseCode
                val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() } ?: ""
                val json = if (body.isNotBlank()) JSONObject(body) else JSONObject()

                if (code !in 200..299 || !json.optBoolean("success", false)) {
                    throw Exception(json.optString("message").ifBlank { "Server error: $code" })
                }
                parseVehicleData(json.getJSONObject("data"))
            } finally {
                connection.disconnect()
            }
        }

    // POST /api/vehicle-data. Returns null when it worked, otherwise why not.
    suspend fun uploadReading(reading: HealthReading, vehicleId: String = AppConfig.VEHICLE_ID): String? =
        withContext(Dispatchers.IO) {
            val connection = URL("${AppConfig.SERVER_URL}/api/vehicle-data").openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                if (AppConfig.API_KEY.isNotEmpty()) connection.setRequestProperty("x-api-key", AppConfig.API_KEY)

                connection.outputStream.use { it.write(uploadJson(reading, vehicleId).toString().toByteArray()) }

                val code = connection.responseCode
                if (code in 200..299) {
                    null
                } else {
                    val body = connection.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                    runCatching { JSONObject(body).optString("message") }.getOrNull()
                        ?.ifBlank { null } ?: "Server error: $code"
                }
            } catch (e: Exception) {
                e.message ?: "Upload failed"
            } finally {
                connection.disconnect()
            }
        }

    private fun uploadJson(r: HealthReading, vehicleId: String) = JSONObject().apply {
        put("vehicleId", vehicleId)
        put("fuelPercentage", r.fuelPercent ?: JSONObject.NULL)
        put("fuelLitres", r.fuelLitres ?: JSONObject.NULL)
        put("soc", if (r.batteryConnected) r.soc ?: JSONObject.NULL else JSONObject.NULL)
        put("soh", if (r.batteryConnected) r.soh ?: JSONObject.NULL else JSONObject.NULL)
        put("sohMeasured", r.sohMeasured)
        put("voltage", if (r.batteryConnected) r.batteryVolts else JSONObject.NULL)
        put("current", if (r.currentSensorOk) r.currentAmps else JSONObject.NULL)
        put("minutesLeft", r.minutesLeft ?: JSONObject.NULL)
        put("cells", r.cells)
        put("fuelSensorOk", r.fuelSensorOk)
        put("tankCalibrated", r.tankCalibrated)
        put("batteryConnected", r.batteryConnected)
        put("currentSensorOk", r.currentSensorOk)
        put("fuelLow", r.fuelLow)
        put("batteryLow", r.batteryLow)
        put("source", "Health unit via Bluetooth")
    }

    private fun JSONObject.doubleOrNull(name: String): Double? =
        if (!has(name) || isNull(name)) null else optDouble(name).takeIf { !it.isNaN() }

    private fun JSONObject.intOrNull(name: String): Int? = doubleOrNull(name)?.let { Math.round(it).toInt() }

    private fun parseVehicleData(d: JSONObject) = VehicleData(
        vehicleId = d.optString("vehicleId", AppConfig.VEHICLE_ID),
        batteryPercentage = d.intOrNull("batteryPercentage"),
        fuelPercentage = d.intOrNull("fuelPercentage"),
        current = d.doubleOrNull("current"),
        soc = d.doubleOrNull("soc"),
        dod = d.doubleOrNull("dod"),
        soh = d.intOrNull("soh"),
        sohMeasured = d.optBoolean("sohMeasured", false),
        voltage = d.doubleOrNull("voltage"),
        fuelLitres = d.doubleOrNull("fuelLitres"),
        minutesLeft = d.intOrNull("minutesLeft"),
        chargingStatus = d.optString("chargingStatus", "Unknown"),
        batteryAlert = d.optString("batteryAlert", "Unknown"),
        fuelAlert = d.optString("fuelAlert", "Unknown"),
        dataSource = d.optString("dataSource", "Server"),
        lastUpdated = d.optString("lastUpdated", ""),
        isLive = d.optBoolean("isLive", false)
    )
}
