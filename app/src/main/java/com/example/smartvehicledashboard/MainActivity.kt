
package com.example.smartvehicledashboard

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

// --------------------------------------------------
// DASHBOARD COLORS
// --------------------------------------------------

private val Background = Color(0xFF0B111A)
private val CardColor = Color(0xFF172330)
private val Cyan = Color(0xFF38D9FF)
private val Green = Color(0xFF35D6A0)
private val Orange = Color(0xFFFFB84D)
private val White = Color(0xFFFFFFFF)
private val Grey = Color(0xFFA5B4C3)
private val Red = Color(0xFFFF5B64)

// --------------------------------------------------
// VEHICLE DATA MODEL
// --------------------------------------------------

data class VehicleData(
    val vehicleId: String = "Vehicle_01",
    val batteryPercentage: Int = 0,
    val fuelPercentage: Int = 0,
    val current: Double = 0.0,
    val soc: Int = 0,
    val dod: Int = 0,
    val chargingStatus: String = "Unknown",
    val batteryAlert: String = "Unknown",
    val fuelAlert: String = "Unknown",
    val dataSource: String = "Unknown",
    val lastUpdated: String = ""
)

// --------------------------------------------------
// MAIN ACTIVITY
// --------------------------------------------------

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                VehicleDashboard()
            }
        }
    }
}

// --------------------------------------------------
// MAIN VEHICLE DASHBOARD
// --------------------------------------------------

@Composable
fun VehicleDashboard() {

    var vehicle by remember {
        mutableStateOf<VehicleData?>(null)
    }

    var isOnline by remember {
        mutableStateOf(false)
    }

    var isLoading by remember {
        mutableStateOf(false)
    }

    var errorMessage by remember {
        mutableStateOf("Connecting to server...")
    }

    val scope = rememberCoroutineScope()

    // Fetch data from Node.js server

    suspend fun loadVehicleData() {

        isLoading = true

        try {

            val result = fetchVehicleData()

            vehicle = result
            isOnline = true
            errorMessage = ""

        } catch (e: Exception) {

            isOnline = false

            errorMessage =
                e.message ?: "Unable to connect to server"

        } finally {

            isLoading = false
        }
    }

    // Automatic refresh every 3 seconds

    LaunchedEffect(Unit) {

        while (true) {

            loadVehicleData()

            delay(3000)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Background
    ) {

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),

            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            // HEADER

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {

                Column {

                    Text(
                        text = "DRIVE PULSE",
                        fontSize = 27.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = White
                    )

                    Text(
                        text = "SMART VEHICLE MONITORING",
                        fontSize = 10.sp,
                        color = Grey,
                        letterSpacing = 2.sp
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End
                ) {

                    Text(
                        text = if (isOnline) "● ONLINE" else "● OFFLINE",
                        color = if (isOnline) Green else Red,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )

                    Text(
                        text = "SERVER STATUS",
                        color = Grey,
                        fontSize = 9.sp
                    )
                }
            }

            // CONNECTION STATUS

            if (!isOnline) {

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF35232A)
                    )
                ) {

                    Text(
                        text = errorMessage,
                        color = White,
                        modifier = Modifier.padding(12.dp),
                        fontSize = 12.sp
                    )
                }
            }

            // DASHBOARD CONTENT

            vehicle?.let { data ->

                // BATTERY CARD

                DashboardCard {

                    Text(
                        text = "BATTERY STATE OF CHARGE",
                        color = Grey,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(
                        modifier = Modifier.height(12.dp)
                    )

                    Text(
                        text = "${data.batteryPercentage}%",
                        color = Cyan,
                        fontSize = 52.sp,
                        fontWeight = FontWeight.Bold
                    )

                    GaugeBar(
                        value = data.batteryPercentage,
                        color = Cyan
                    )

                    Spacer(
                        modifier = Modifier.height(10.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {

                        Text(
                            text = "SOC: ${data.soc}%",
                            color = White,
                            fontSize = 13.sp
                        )

                        Text(
                            text = "DOD: ${data.dod}%",
                            color = White,
                            fontSize = 13.sp
                        )
                    }
                }

                // FUEL AND CURRENT CARDS

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    DashboardCard(
                        modifier = Modifier.weight(1f)
                    ) {

                        Text(
                            text = "FUEL LEVEL",
                            color = Grey,
                            fontSize = 12.sp
                        )

                        Spacer(
                            modifier = Modifier.height(10.dp)
                        )

                        Text(
                            text = "${data.fuelPercentage}%",
                            color = Green,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold
                        )

                        GaugeBar(
                            value = data.fuelPercentage,
                            color = Green
                        )
                    }

                    DashboardCard(
                        modifier = Modifier.weight(1f)
                    ) {

                        Text(
                            text = "CURRENT",
                            color = Grey,
                            fontSize = 12.sp
                        )

                        Spacer(
                            modifier = Modifier.height(10.dp)
                        )

                        Text(
                            text = "${data.current} A",
                            color = Orange,
                            fontSize = 29.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Live reading",
                            color = Grey,
                            fontSize = 11.sp
                        )
                    }
                }

                // BATTERY PARAMETERS

                DashboardCard {

                    Text(
                        text = "BATTERY PARAMETERS",
                        color = White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(
                        modifier = Modifier.height(12.dp)
                    )

                    ParameterRow(
                        "State of Charge (SOC)",
                        "${data.soc}%"
                    )

                    ParameterRow(
                        "Depth of Discharge (DOD)",
                        "${data.dod}%"
                    )

                    ParameterRow(
                        "Charging Status",
                        data.chargingStatus
                    )

                    ParameterRow(
                        "Battery Alert",
                        data.batteryAlert
                    )

                    ParameterRow(
                        "Fuel Alert",
                        data.fuelAlert
                    )
                }

                // VEHICLE INFORMATION

                DashboardCard {

                    Text(
                        text = "VEHICLE INFORMATION",
                        color = White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(
                        modifier = Modifier.height(10.dp)
                    )

                    ParameterRow(
                        "Vehicle ID",
                        data.vehicleId
                    )

                    ParameterRow(
                        "Data Source",
                        data.dataSource
                    )

                    ParameterRow(
                        "Last Updated",
                        data.lastUpdated
                            .take(19)
                            .replace("T", " ")
                    )
                }
            }

            // INITIAL LOADING

            if (vehicle == null && isLoading) {

                CircularProgressIndicator(
                    color = Cyan,
                    modifier = Modifier.align(
                        Alignment.CenterHorizontally
                    )
                )
            }

            // MANUAL REFRESH BUTTON

            Button(
                onClick = {

                    scope.launch {
                        loadVehicleData()
                    }

                },

                enabled = !isLoading,

                modifier = Modifier.fillMaxWidth(),

                colors = ButtonDefaults.buttonColors(
                    containerColor = Cyan,
                    contentColor = Background
                ),

                shape = RoundedCornerShape(12.dp)

            ) {

                Text(
                    text = if (isLoading)
                        "REFRESHING..."
                    else
                        "REFRESH VEHICLE DATA",

                    fontWeight = FontWeight.Bold
                )
            }

            // FOOTER

            Text(
                text = "DRIVE PULSE | SMART VEHICLE SYSTEM",
                color = Grey,
                fontSize = 10.sp,
                modifier = Modifier.align(
                    Alignment.CenterHorizontally
                )
            )
        }
    }
}

// --------------------------------------------------
// REUSABLE DASHBOARD CARD
// --------------------------------------------------

@Composable
fun DashboardCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {

    Card(
        modifier = modifier.fillMaxWidth(),

        shape = RoundedCornerShape(18.dp),

        colors = CardDefaults.cardColors(
            containerColor = CardColor
        )

    ) {

        Column(
            modifier = Modifier.padding(18.dp),
            content = content
        )
    }
}

// --------------------------------------------------
// BATTERY AND FUEL GAUGE
// --------------------------------------------------

@Composable
fun GaugeBar(
    value: Int,
    color: Color
) {

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(9.dp)
            .background(
                Color(0xFF344352),
                RoundedCornerShape(20.dp)
            )
    ) {

        Box(
            modifier = Modifier
                .fillMaxWidth(
                    value.coerceIn(0, 100) / 100f
                )
                .fillMaxHeight()
                .background(
                    color,
                    RoundedCornerShape(20.dp)
                )
        )
    }
}

// --------------------------------------------------
// PARAMETER ROW
// --------------------------------------------------

@Composable
fun ParameterRow(
    label: String,
    value: String
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),

        horizontalArrangement = Arrangement.SpaceBetween,

        verticalAlignment = Alignment.CenterVertically

    ) {

        Text(
            text = label,
            color = Grey,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )

        Text(
            text = value,
            color = White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }

    HorizontalDivider(
        color = Color(0xFF344352)
    )
}

// --------------------------------------------------
// NODE.JS SERVER API CONNECTION
// --------------------------------------------------

suspend fun fetchVehicleData(): VehicleData {

    return withContext(Dispatchers.IO) {

        val url = URL(
            "http://192.168.1.8:3000/api/vehicle-data"
        )

        val connection =
            url.openConnection() as HttpURLConnection

        try {

            connection.requestMethod = "GET"

            connection.connectTimeout = 5000

            connection.readTimeout = 5000

            val responseCode = connection.responseCode

            if (responseCode != 200) {

                throw Exception(
                    "Server error: $responseCode"
                )
            }

            val response = connection.inputStream
                .bufferedReader()
                .use { it.readText() }

            val json = JSONObject(response)

            if (!json.getBoolean("success")) {

                throw Exception(
                    "API returned unsuccessful response"
                )
            }

            val data = json.getJSONObject("data")

            VehicleData(

                vehicleId = data.optString(
                    "vehicleId",
                    "Vehicle_01"
                ),

                batteryPercentage = data.getInt(
                    "batteryPercentage"
                ),

                fuelPercentage = data.getInt(
                    "fuelPercentage"
                ),

                current = data.getDouble(
                    "current"
                ),

                soc = data.getInt("soc"),

                dod = data.getInt("dod"),

                chargingStatus = data.getString(
                    "chargingStatus"
                ),

                batteryAlert = data.getString(
                    "batteryAlert"
                ),

                fuelAlert = data.getString(
                    "fuelAlert"
                ),

                dataSource = data.optString(
                    "dataSource",
                    "Unknown"
                ),

                lastUpdated = data.optString(
                    "lastUpdated",
                    ""
                )
            )

        } finally {

            connection.disconnect()
        }
    }
}
