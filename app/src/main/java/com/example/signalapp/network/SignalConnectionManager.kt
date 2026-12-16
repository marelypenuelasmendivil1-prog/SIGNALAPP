
package com.example.signalapp.network

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context

class SignalConnectionManager(
    context: Context,
    private val onMessageReceived: (String) -> Unit,
    private val onConnected: () -> Unit,
    private val onDisconnected: () -> Unit,
    private val onError: (String) -> Unit
) {

    private val appContext = context.applicationContext

    private var server: SignalGattServer? = null
    private var client: SignalGattClient? = null

    fun startServer() {
        if (server != null) return

        server = SignalGattServer(
            appContext,
            onMessageReceived
        )

        server?.start()
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(address: String) {
        try {
            client?.disconnect()
            client = null

            val bluetoothManager =
                appContext.getSystemService(Context.BLUETOOTH_SERVICE)
                        as? BluetoothManager

            val adapter = bluetoothManager?.adapter

            if (adapter == null) {
                onError("Bluetooth no está disponible en este teléfono.")
                return
            }

            val device = adapter.getRemoteDevice(address)

            client = SignalGattClient(
                appContext,
                onConnected,
                onDisconnected,
                onError,
                onMessageReceived
            )

            client?.connect(device)

        } catch (e: IllegalArgumentException) {
            onError("La dirección del dispositivo Bluetooth no es válida.")
        } catch (e: SecurityException) {
            onError("No hay permisos suficientes para conectar por Bluetooth.")
        } catch (e: Exception) {
            onError(e.message ?: "No se pudo conectar con el dispositivo.")
        }
    }

    fun sendMessage(message: String): Boolean {
        return client?.sendMessage(message) ?: false
    }

    fun stop() {
        client?.disconnect()
        client = null

        server?.stop()
        server = null
    }
}
