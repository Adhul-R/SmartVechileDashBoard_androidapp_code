# Drive Pulse: health unit over Bluetooth

The app now gets fuel and battery **live from the health unit over Bluetooth** and uploads them to the server. When the phone isn't near the car, it shows the server's latest reading instead.

```
Health unit ──Bluetooth──▶ this app ──upload every 5 s──▶ server
                              ▲                              │
                              └──── reads every 3 s ─────────┘
```

## Settings: `app/src/main/java/com/example/smartvehicledashboard/AppConfig.kt`

| Setting | What to put |
|---|---|
| `SERVER_URL` | Laptop: `http://<laptop Wi-Fi IP>:3000` (phone on the same Wi-Fi). Deployed: `https://<name>.onrender.com`. No `/` at the end |
| `API_KEY` | Same as the server's `API_KEY`, or empty if the server has none |
| `VEHICLE_ID` | Any name, e.g. `Vehicle_01` |
| `DEVICE_NAME`, UUIDs | Leave as they are: they match the health unit's firmware |

## Running it

1. Android Studio → open this folder → let Gradle sync.
2. Change `SERVER_URL` (above).
3. Run on a **real phone** (the emulator has no Bluetooth). Turn on Bluetooth.
4. Allow **Nearby devices** when asked (on Android 11 and older it's **Location**, which Android needs for Bluetooth scanning).
5. Power the health unit. Within a few seconds the top right shows **● BLE LIVE**, and the Vehicle Information card shows *Data Source: Live via Bluetooth* and *Server Upload: Uploaded at …*.
6. Turn the phone's Bluetooth off: after about 5 seconds it switches to the server's reading (*Data Source: Health unit via Bluetooth*, the source the server stored).

## The files

| File | Does |
|---|---|
| `AppConfig.kt` | The settings above |
| `HealthReading.kt` | Decodes the health unit's 16-byte packet (tested in `app/src/test/.../HealthPacketTest.kt`) |
| `BleHealthClient.kt` | Finds the unit, connects, switches on notifications, reconnects by itself |
| `ServerApi.kt` | Upload (POST) and read (GET) `/api/vehicle-data` |
| `VehicleData.kt` | What the screen shows; empty values show as `--` |
| `MainActivity.kt` | The dashboard: permissions, live vs server, upload status |

The packet layout and UUIDs are in the hardware repo: `docs/BLUETOOTH.md`.

## If something's wrong

| You see | Try |
|---|---|
| BLE: Searching for the health unit, forever | Is the unit powered and its serial line saying `waiting for the phone`? Is another phone (or nRF Connect) already connected to it? Only one at a time |
| BLE: No Bluetooth permission | Tap **ALLOW BLUETOOTH**, or Settings → Apps → this app → Permissions → Nearby devices |
| Upload failed: … timeout / failed to connect | `SERVER_URL` wrong, laptop firewall blocking port 3000, or phone on another network. A sleeping free Render server takes up to a minute to wake on the first request |
| Upload failed: Wrong or missing x-api-key | `API_KEY` here doesn't match the server's |
| No readings yet: connect the app to the health unit | The server is up but nothing has been uploaded for this `VEHICLE_ID` yet |
