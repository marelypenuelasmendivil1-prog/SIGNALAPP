package com.example.signalapp

import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothDevice
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context

data class DiscoveredDevice(
    val name: String,
    val address: String,
    val device: BluetoothDevice
)

class BluetoothController(context: Context) {

    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager

    private val bluetoothAdapter = bluetoothManager.adapter

    private val scanner = bluetoothAdapter?.bluetoothLeScanner

    private val devices = mutableMapOf<String, DiscoveredDevice>()

    private var callback: ScanCallback? = null

    fun startScan(
        onDeviceFound: (DiscoveredDevice) -> Unit,
        onError: (String) -> Unit
    ) {
        if (bluetoothAdapter == null) {
            onError("Este dispositivo no tiene Bluetooth.")
            return
        }

        if (!bluetoothAdapter.isEnabled) {
            onError("Activa el Bluetooth para buscar dispositivos.")
            return
        }

        if (scanner == null) {
            onError("No se puede iniciar la búsqueda Bluetooth.")
            return
        }

        devices.clear()

        callback = object : ScanCallback() {

            override fun onScanResult(
                callbackType: Int,
                result: ScanResult
            ) {
                val device = result.device

                val discovered = DiscoveredDevice(
                    name = device.name ?: "Dispositivo sin nombre",
                    address = device.address,
                    device = device
                )

                if (!devices.containsKey(device.address)) {
                    devices[device.address] = discovered
                    onDeviceFound(discovered)
                }
            }

            override fun onScanFailed(errorCode: Int) {
                onError("La búsqueda Bluetooth no pudo iniciarse. Código: $errorCode")
            }
        }

        try {
            scanner.startScan(callback)
        } catch (e: SecurityException) {
            onError("Falta permiso para buscar dispositivos.")
        }
    }

    fun stopScan() {
        try {
            callback?.let {
                scanner?.stopScan(it)
            }
        } catch (_: SecurityException) {
        }

        callback = null
    }
}
