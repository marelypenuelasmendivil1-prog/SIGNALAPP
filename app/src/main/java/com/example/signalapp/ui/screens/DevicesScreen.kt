
package com.example.signalapp.ui.screens

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.signalapp.SignalApplication
import com.example.signalapp.network.SignalBleProtocol

private data class NearbyDevice(
    val name: String,
    val address: String,
    val signal: Int
)

@Composable
fun DevicesScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val application = context.applicationContext as SignalApplication
    val bleManager = application.bleManager

    val bluetoothManager = remember {
        context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    }

    val bluetoothAdapter: BluetoothAdapter? = remember {
        bluetoothManager.adapter
    }

    val devices = remember {
        mutableStateListOf<NearbyDevice>()
    }

    var scanning by remember { mutableStateOf(false) }
    var advertising by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Presiona buscar para encontrar dispositivos.") }
    var connecting by remember { mutableStateOf(false) }

    val requiredPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }
    }

    fun hasBluetoothPermissions(): Boolean {
        return requiredPermissions.all { permission ->
            ContextCompat.checkSelfPermission(
                context,
                permission
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    val scanCallback = remember {
        object : ScanCallback() {
            override fun onScanResult(
                callbackType: Int,
                result: ScanResult
            ) {
                val device = result.device
                val address = device.address ?: return

                val deviceName = try {
                    device.name ?: result.scanRecord?.deviceName ?: "Dispositivo SIGNAL"
                } catch (_: SecurityException) {
                    "Dispositivo SIGNAL"
                }

                val nearbyDevice = NearbyDevice(
                    name = deviceName,
                    address = address,
                    signal = result.rssi
                )

                val existingIndex = devices.indexOfFirst {
                    it.address == address
                }

                if (existingIndex >= 0) {
                    devices[existingIndex] = nearbyDevice
                } else {
                    devices.add(nearbyDevice)
                }
            }

            override fun onScanFailed(errorCode: Int) {
                scanning = false
                message = "Error al buscar dispositivos: $errorCode"
            }
        }
    }

    val advertiseCallback = remember {
        object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
                advertising = true
            }

            override fun onStartFailure(errorCode: Int) {
                advertising = false
                message = "No se pudo iniciar la señal Bluetooth: $errorCode"
            }
        }
    }

    fun stopBleSearch() {
        try {
            bluetoothAdapter?.bluetoothLeScanner?.stopScan(scanCallback)
        } catch (_: SecurityException) {
        }

        try {
            bluetoothAdapter?.bluetoothLeAdvertiser?.stopAdvertising(advertiseCallback)
        } catch (_: SecurityException) {
        }

        scanning = false
        advertising = false
    }

    fun startBleSearch() {
        if (!hasBluetoothPermissions()) {
            message = "Se necesitan permisos de Bluetooth."
            return
        }

        val adapter = bluetoothAdapter

        if (adapter == null || !adapter.isEnabled) {
            message = "Activa el Bluetooth de tu teléfono."
            return
        }

        val scanner = adapter.bluetoothLeScanner
        val advertiser = adapter.bluetoothLeAdvertiser

        if (scanner == null || advertiser == null) {
            message = "Este teléfono no admite búsqueda BLE."
            return
        }

        devices.clear()

        try {
            val advertiseSettings = AdvertiseSettings.Builder()
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
                .setConnectable(true)
                .setTimeout(0)
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
                .build()

            val advertiseData = AdvertiseData.Builder()
                .setIncludeDeviceName(true)
                .addServiceUuid(
                    ParcelUuid(SignalBleProtocol.SERVICE_UUID)
                )
                .build()

            advertiser.startAdvertising(
                advertiseSettings,
                advertiseData,
                advertiseCallback
            )

            val scanFilter = ScanFilter.Builder()
                .setServiceUuid(
                    ParcelUuid(SignalBleProtocol.SERVICE_UUID)
                )
                .build()

            val scanSettings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()

            scanner.startScan(
                listOf(scanFilter),
                scanSettings,
                scanCallback
            )

            scanning = true
            message = "Buscando dispositivos SIGNAL cercanos..."

        } catch (exception: SecurityException) {
            scanning = false
            message = "No hay permisos suficientes para usar Bluetooth."
        } catch (exception: Exception) {
            scanning = false
            message = "No se pudo iniciar la búsqueda: ${exception.message}"
        }
    }

    fun startSearch() {
        if (!hasBluetoothPermissions()) {
            message = "Acepta los permisos de Bluetooth para continuar."
            return
        }

        if (bluetoothAdapter?.isEnabled != true) {
            message = "Activa el Bluetooth de tu teléfono."
            return
        }

        message = "Preparando conexión Bluetooth..."

        bleManager.startServer { ready ->
            if (ready) {
                startBleSearch()
            } else {
                message = "No se pudo preparar el servidor Bluetooth."
            }
        }
    }

    fun connectToDevice(device: NearbyDevice) {
        if (!hasBluetoothPermissions()) {
            message = "Se necesitan permisos de Bluetooth para conectar."
            return
        }

        stopBleSearch()
        connecting = true
        message = "Conectando con ${device.name}..."

        try {
            bleManager.connect(device.address)
        } catch (exception: SecurityException) {
            connecting = false
            message = "No se pudo conectar: faltan permisos."
        } catch (exception: Exception) {
            connecting = false
            message = "Error de conexión: ${exception.message}"
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions.values.all { it }

        if (granted) {
            startSearch()
        } else {
            message = "Debes aceptar los permisos para buscar dispositivos."
        }
    }

    LaunchedEffect(Unit) {
        bleManager.onConnectionStatusChanged = { status ->
            message = status
            connecting = status.contains("conect", ignoreCase = true) &&
                    !status.contains("desconect", ignoreCase = true)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopBleSearch()
            bleManager.onConnectionStatusChanged = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D0B14))
            .padding(20.dp)
    ) {
        Text(
            text = "Dispositivos cercanos",
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Spacer(modifier = Modifier.size(8.dp))

        Text(
            text = "Conéctate con otros teléfonos mediante Bluetooth.",
            fontSize = 14.sp,
            color = Color(0xFFB9AEC9)
        )

        Spacer(modifier = Modifier.size(22.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF1B1726)
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "Estado de conexión",
                    color = Color(0xFFFF72C6),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )

                Spacer(modifier = Modifier.size(8.dp))

                Text(
                    text = message,
                    color = Color.White,
                    fontSize = 14.sp
                )

                if (connecting) {
                    Spacer(modifier = Modifier.size(12.dp))

                    CircularProgressIndicator(
                        modifier = Modifier.size(25.dp),
                        color = Color(0xFFFF72C6),
                        strokeWidth = 3.dp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.size(20.dp))

        Button(
            onClick = {
                if (hasBluetoothPermissions()) {
                    startSearch()
                } else {
                    permissionLauncher.launch(requiredPermissions)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFD946A6)
            ),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(
                text = if (scanning) "Buscar nuevamente" else "Buscar dispositivos",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.size(10.dp))

        Button(
            onClick = {
                stopBleSearch()
                message = "Búsqueda detenida."
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF33283F)
            ),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(
                text = "Detener búsqueda",
                color = Color.White
            )
        }

        Spacer(modifier = Modifier.size(22.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Dispositivos encontrados",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = devices.size.toString(),
                color = Color(0xFFFF72C6),
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.size(12.dp))

        if (devices.isEmpty()) {
            Text(
                text = "Todavía no se encontraron dispositivos. Asegúrate de que el otro teléfono también esté buscando.",
                color = Color(0xFFB9AEC9),
                fontSize = 14.sp
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = devices,
                    key = { it.address }
                ) { device ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                connectToDevice(device)
                            },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF211B2D)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = device.name,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )

                            Spacer(modifier = Modifier.size(5.dp))

                            Text(
                                text = device.address,
                                color = Color(0xFFB9AEC9),
                                fontSize = 12.sp
                            )

                            Spacer(modifier = Modifier.size(5.dp))

                            Text(
                                text = "Señal: ${device.signal} dBm",
                                color = Color(0xFFFF72C6),
                                fontSize = 12.sp
                            )

                            Spacer(modifier = Modifier.size(8.dp))

                            Text(
                                text = "Toca para conectar",
                                color = Color(0xFFFF72C6),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.size(12.dp))

        Button(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF33283F)
            ),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(
                text = "Volver",
                color = Color.White
            )
        }
    }
}
