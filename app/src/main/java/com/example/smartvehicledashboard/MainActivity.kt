package com.example.smartvehicledashboard

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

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

// The Bluetooth permissions this Android version needs
private fun bluetoothPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)  // needed to scan before Android 12
    }

private fun nowIso(): String =
    SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("UTC") }
        .format(Date())

private fun clockTime(): String = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

// --------------------------------------------------
// MAIN VEHICLE DASHBOARD
// --------------------------------------------------
//
// Live from the health unit over Bluetooth when connected (and uploaded to
// the server every few seconds); otherwise the server's latest reading.

@Composable
fun VehicleDashboard() {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Bluetooth
    var hasPermission by remember {
        mutableStateOf(bluetoothPermissions().all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        })
    }
    var bleState by remember { mutableStateOf(BleState.Stopped) }
    var liveReading by remember { mutableStateOf<HealthReading?>(null) }
    var liveAtMs by remember { mutableLongStateOf(0L) }
    var liveAtIso by remember { mutableStateOf("") }

    // Server
    var serverData by remember { mutableStateOf<VehicleData?>(null) }
    var isOnline by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var serverMessage by remember { mutableStateOf("Connecting to server...") }
    var uploadStatus by remember { mutableStateOf("Not uploaded yet") }
    var lastUploadMs by remember { mutableLongStateOf(0L) }
    var nowMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasPermission = results.values.all { it }
        if (!hasPermission) bleState = BleState.NoPermission
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(bluetoothPermissions())
    }

    // Bluetooth link, running while the dashboard is on screen
    DisposableEffect(hasPermission) {
        val client = BleHealthClient(
            context,
            onState = { bleState = it },
            onReading = { reading ->
                liveReading = reading
                liveAtMs = SystemClock.elapsedRealtime()
                nowMs = liveAtMs
                liveAtIso = nowIso()

                // Pass it on to the server every few seconds
                if (liveAtMs - lastUploadMs >= AppConfig.UPLOAD_INTERVAL_MS) {
                    lastUploadMs = liveAtMs
                    scope.launch {
                        val error = ServerApi.uploadReading(reading)
                        uploadStatus = if (error == null) "Uploaded at ${clockTime()}" else "Upload failed: $error"
                        if (error == null) isOnline = true
                    }
                }
            }
        )
        if (hasPermission) client.start() else bleState = BleState.NoPermission
        onDispose { client.stop() }
    }

    suspend fun loadServerData() {
        isLoading = true
        try {
            serverData = ServerApi.fetchVehicleData()
            isOnline = true
            serverMessage = ""
        } catch (e: Exception) {
            // A 404 "No readings yet" still means the server is up
            isOnline = e.message?.startsWith("No readings") == true
            serverMessage = e.message ?: "Unable to connect to server"
        } finally {
            isLoading = false
        }
    }

    // Read the server every few seconds, and keep the clock ticking for "live"
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = SystemClock.elapsedRealtime()
            loadServerData()
            delay(AppConfig.SERVER_POLL_MS)
        }
    }

    val live = liveReading
    val isLiveBle = live != null && bleState == BleState.Connected &&
        nowMs - liveAtMs <= AppConfig.LIVE_TIMEOUT_MS
    val vehicle: VehicleData? =
        if (isLiveBle && live != null) live.toVehicleData(AppConfig.VEHICLE_ID, liveAtIso) else serverData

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

                Column(horizontalAlignment = Alignment.End) {
                    StatusLine(
                        text = if (bleState == BleState.Connected) "● BLE LIVE" else "● BLE: ${bleState.label}",
                        good = bleState == BleState.Connected
                    )
                    StatusLine(
                        text = if (isOnline) "● SERVER ONLINE" else "● SERVER OFFLINE",
                        good = isOnline
                    )
                }
            }

            // PERMISSION / CONNECTION MESSAGES

            if (bleState == BleState.NoPermission) {
                MessageCard("Allow Bluetooth (\"Nearby devices\") so the app can read the health unit.") {
                    Button(
                        onClick = { permissionLauncher.launch(bluetoothPermissions()) },
                        colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Background)
                    ) { Text("ALLOW BLUETOOTH", fontWeight = FontWeight.Bold) }
                }
            } else if (bleState == BleState.BluetoothOff) {
                MessageCard("Turn on Bluetooth to get live readings from the health unit.")
            }

            if (!isLiveBle && serverMessage.isNotEmpty()) {
                MessageCard(serverMessage)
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
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = data.batteryPercentage?.let { "$it%" } ?: "--",
                        color = if (data.batteryAlert == "Low Battery") Red else Cyan,
                        fontSize = 52.sp,
                        fontWeight = FontWeight.Bold
                    )
                    GaugeBar(value = data.batteryPercentage, color = Cyan)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "SOC: ${pct(data.soc)}", color = White, fontSize = 13.sp)
                        Text(text = "DOD: ${pct(data.dod)}", color = White, fontSize = 13.sp)
                        Text(text = "SOH: ${soh(data)}", color = White, fontSize = 13.sp)
                    }
                }

                // FUEL AND CURRENT CARDS

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DashboardCard(modifier = Modifier.weight(1f)) {
                        Text(text = "FUEL LEVEL", color = Grey, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = data.fuelPercentage?.let { "$it%" } ?: "--",
                            color = if (data.fuelAlert == "Low Fuel") Red else Green,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold
                        )
                        GaugeBar(value = data.fuelPercentage, color = Green)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = data.fuelLitres?.let { String.format(Locale.US, "%.2f L", it) } ?: " ",
                            color = Grey,
                            fontSize = 11.sp
                        )
                    }

                    DashboardCard(modifier = Modifier.weight(1f)) {
                        Text(text = "CURRENT", color = Grey, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = data.current?.let { String.format(Locale.US, "%.2f A", it) } ?: "--",
                            color = Orange,
                            fontSize = 29.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (data.isLive) "Live reading" else "Last known",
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
                    Spacer(modifier = Modifier.height(12.dp))
                    ParameterRow("State of Charge (SOC)", pct(data.soc))
                    ParameterRow("Depth of Discharge (DOD)", pct(data.dod))
                    ParameterRow("State of Health (SOH)", soh(data))
                    ParameterRow("Battery Voltage", data.voltage?.let { String.format(Locale.US, "%.2f V", it) } ?: "--")
                    ParameterRow("Time Left", data.minutesLeft?.let { "${it / 60} h ${it % 60} min" } ?: "--")
                    ParameterRow("Charging Status", data.chargingStatus)
                    ParameterRow("Battery Alert", data.batteryAlert)
                    ParameterRow("Fuel Alert", data.fuelAlert)
                }

                // VEHICLE INFORMATION

                DashboardCard {
                    Text(
                        text = "VEHICLE INFORMATION",
                        color = White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ParameterRow("Vehicle ID", data.vehicleId)
                    ParameterRow("Data Source", data.dataSource)
                    ParameterRow("Last Updated", data.lastUpdated.take(19).replace("T", " "))
                    ParameterRow("Server Upload", if (isLiveBle) uploadStatus else "Only while connected over Bluetooth")
                }
            }

            // INITIAL LOADING

            if (vehicle == null && isLoading) {
                CircularProgressIndicator(
                    color = Cyan,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }

            // MANUAL REFRESH BUTTON

            Button(
                onClick = { scope.launch { loadServerData() } },
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Cyan,
                    contentColor = Background
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = if (isLoading) "REFRESHING..." else "REFRESH FROM SERVER",
                    fontWeight = FontWeight.Bold
                )
            }

            // FOOTER

            Text(
                text = "DRIVE PULSE | SMART VEHICLE SYSTEM",
                color = Grey,
                fontSize = 10.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

private fun pct(v: Double?): String = v?.let { String.format(Locale.US, "%.0f%%", it) } ?: "--"

// "~" while the health unit has only assumed it, not measured it yet
private fun soh(d: VehicleData): String = d.soh?.let { (if (d.sohMeasured) "" else "~") + "$it%" } ?: "--"

// --------------------------------------------------
// SMALL PIECES
// --------------------------------------------------

@Composable
fun StatusLine(text: String, good: Boolean) {
    Text(
        text = text,
        color = if (good) Green else Red,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp
    )
}

@Composable
fun MessageCard(text: String, action: @Composable () -> Unit = {}) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF35232A)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = text, color = White, fontSize = 12.sp)
            action()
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
        colors = CardDefaults.cardColors(containerColor = CardColor)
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
    value: Int?,
    color: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(9.dp)
            .background(Color(0xFF344352), RoundedCornerShape(20.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth((value ?: 0).coerceIn(0, 100) / 100f)
                .fillMaxHeight()
                .background(color, RoundedCornerShape(20.dp))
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
    HorizontalDivider(color = Color(0xFF344352))
}
