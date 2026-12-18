
package com.example.signalapp.network

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.util.Log
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.ArrayDeque
import java.util.UUID

class SignalGattClient(
    private val context: Context,
    private val onConnected: () -> Unit,
    private val onDisconnected: () -> Unit,
    private val onError: (String) -> Unit,
    private val onMessageReceived: (String) -> Unit = {}
) {

    companion object {
        private const val TAG = "SignalGattClient"

        private val CLIENT_CONFIGURATION_UUID: UUID =
            UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }

    private var gatt: BluetoothGatt? = null
    private var messageCharacteristic: BluetoothGattCharacteristic? = null
    private var servicesDiscoveryStarted = false

    @Volatile
    var isReady: Boolean = false
        private set

    private var mtu = SignalBleProtocol.DEFAULT_MTU
    private var isWriting = false

    private val writeQueue = ArrayDeque<ByteArray>()

    private var assembly: MessageAssembly? = null

    private data class MessageAssembly(
        val totalChunks: Int,
        var nextChunk: Int = 0,
        val output: ByteArrayOutputStream = ByteArrayOutputStream()
    )

    @SuppressLint("MissingPermission")
    fun connect(device: BluetoothDevice) {
        Log.d(TAG, "Iniciando conexión con ${device.address}")

        disconnect()

        try {
            val newGatt = device.connectGatt(
                context,
                false,
                callback,
                BluetoothDevice.TRANSPORT_LE
            )

            if (newGatt == null) {
                Log.e(TAG, "connectGatt devolvió null")
                onError("Android no pudo iniciar la conexión BLE.")
                return
            }

            gatt = newGatt

            Log.d(TAG, "Solicitud de conexión enviada correctamente")

        } catch (_: SecurityException) {
            Log.e(TAG, "Faltan permisos Bluetooth")
            onError("No se tienen permisos para conectar por Bluetooth.")
        } catch (e: Exception) {
            Log.e(TAG, "Error iniciando conexión", e)
            onError(e.message ?: "No se pudo iniciar la conexión BLE.")
        }
    }

    private val callback = object : BluetoothGattCallback() {

        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(
            bluetoothGatt: BluetoothGatt,
            status: Int,
            newState: Int
        ) {
            Log.d(
                TAG,
                "Cambio de conexión: status=$status, newState=$newState"
            )

            if (status != BluetoothGatt.GATT_SUCCESS) {
                Log.e(
                    TAG,
                    "Error GATT: código=$status, estado=$newState"
                )

                resetConnection()
                closeGatt(bluetoothGatt)

                onError(
                    "Falló la conexión BLE. Código: $status. Estado: $newState"
                )
                return
            }

            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    Log.d(TAG, "Conexión BLE establecida")

                    mtu = SignalBleProtocol.DEFAULT_MTU
                    servicesDiscoveryStarted = false

                    discoverServices(bluetoothGatt)
                }

                BluetoothProfile.STATE_DISCONNECTED -> {
                    Log.w(TAG, "Dispositivo desconectado")

                    resetConnection()
                    closeGatt(bluetoothGatt)

                    onDisconnected()
                }

                else -> {
                    Log.d(TAG, "Estado BLE no reconocido: $newState")
                }
            }
        }

        @SuppressLint("MissingPermission")
        private fun discoverServices(bluetoothGatt: BluetoothGatt) {
            if (servicesDiscoveryStarted) return

            try {
                servicesDiscoveryStarted = true

                Log.d(TAG, "Buscando servicios BLE...")

                val started = bluetoothGatt.discoverServices()

                if (!started) {
                    servicesDiscoveryStarted = false
                    Log.e(TAG, "discoverServices devolvió false")
                    onError("No se pudo iniciar la búsqueda de servicios BLE.")
                }

            } catch (_: SecurityException) {
                servicesDiscoveryStarted = false
                Log.e(TAG, "Sin permisos para descubrir servicios")
                onError("No hay permisos para buscar servicios BLE.")

            } catch (e: Exception) {
                servicesDiscoveryStarted = false
                Log.e(TAG, "Excepción buscando servicios", e)
                onError(e.message ?: "Error al buscar servicios BLE.")
            }
        }

        override fun onMtuChanged(
            bluetoothGatt: BluetoothGatt,
            mtuValue: Int,
            status: Int
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                mtu = mtuValue
                Log.d(TAG, "MTU negociado: $mtuValue")
            } else {
                mtu = SignalBleProtocol.DEFAULT_MTU
                Log.w(TAG, "No se pudo negociar MTU: $status")
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(
            bluetoothGatt: BluetoothGatt,
            status: Int
        ) {
            Log.d(TAG, "Servicios descubiertos: status=$status")

            if (status != BluetoothGatt.GATT_SUCCESS) {
                Log.e(TAG, "Falló el descubrimiento de servicios")
                onError("No se pudieron descubrir los servicios BLE. Código: $status")
                disconnect()
                return
            }

            val service = bluetoothGatt.getService(
                SignalBleProtocol.SERVICE_UUID
            )

            if (service == null) {
                Log.e(TAG, "No se encontró el servicio SIGNAL")
                onError("El dispositivo no ofrece el servicio SIGNAL.")
                disconnect()
                return
            }

            Log.d(TAG, "Servicio SIGNAL encontrado")

            val characteristic = service.getCharacteristic(
                SignalBleProtocol.MESSAGE_UUID
            )

            if (characteristic == null) {
                Log.e(TAG, "No se encontró MESSAGE_UUID")
                onError("No se encontró el canal de mensajes SIGNAL.")
                disconnect()
                return
            }

            messageCharacteristic = characteristic

            val descriptor = characteristic.getDescriptor(
                CLIENT_CONFIGURATION_UUID
            )

            if (descriptor == null) {
                Log.e(TAG, "No se encontró el descriptor CCCD")
                onError("No se encontró el descriptor de notificaciones.")
                disconnect()
                return
            }

            try {
                val notificationEnabled =
                    bluetoothGatt.setCharacteristicNotification(
                        characteristic,
                        true
                    )

                if (!notificationEnabled) {
                    Log.e(TAG, "No se pudieron activar las notificaciones")
                    onError("No se pudieron activar las notificaciones.")
                    disconnect()
                    return
                }

                descriptor.value =
                    BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE

                val started = bluetoothGatt.writeDescriptor(descriptor)

                if (!started) {
                    Log.e(TAG, "No se pudo escribir el descriptor CCCD")
                    onError("No se pudo solicitar la activación de notificaciones.")
                    disconnect()
                } else {
                    Log.d(TAG, "Activación de notificaciones solicitada")
                }

            } catch (_: SecurityException) {
                Log.e(TAG, "Sin permisos para configurar notificaciones")
                onError("No hay permisos para configurar las notificaciones BLE.")
                disconnect()
            }
        }

        override fun onDescriptorWrite(
            bluetoothGatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            if (descriptor.uuid != CLIENT_CONFIGURATION_UUID) return

            Log.d(TAG, "Escritura CCCD: status=$status")

            if (status == BluetoothGatt.GATT_SUCCESS) {
                isReady = true
                Log.d(TAG, "¡Conexión SIGNAL lista!")
                onConnected()
            } else {
                isReady = false
                Log.e(TAG, "Falló la activación de notificaciones: $status")
                onError(
                    "No se pudieron activar las notificaciones. Código: $status"
                )
                disconnect()
            }
        }

        @SuppressLint("MissingPermission")
        override fun onCharacteristicWrite(
            bluetoothGatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (characteristic.uuid != SignalBleProtocol.MESSAGE_UUID) return

            if (status != BluetoothGatt.GATT_SUCCESS) {
                writeQueue.clear()
                isWriting = false
                Log.e(TAG, "Error enviando fragmento: $status")
                onError("No se pudo enviar un fragmento del mensaje.")
                return
            }

            isWriting = false
            startNextWrite()
        }

        override fun onCharacteristicChanged(
            bluetoothGatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            if (characteristic.uuid != SignalBleProtocol.MESSAGE_UUID) return

            characteristic.value?.let { receiveFragment(it) }
        }

        override fun onCharacteristicChanged(
            bluetoothGatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            if (characteristic.uuid != SignalBleProtocol.MESSAGE_UUID) return

            receiveFragment(value)
        }
    }

    @SuppressLint("MissingPermission")
    fun sendMessage(message: String): Boolean {
        if (!isReady) return false

        val characteristic = messageCharacteristic ?: return false
        val data = message.toByteArray(Charsets.UTF_8)

        if (data.isEmpty() ||
            data.size > SignalBleProtocol.MAX_MESSAGE_LENGTH
        ) {
            return false
        }

        val maxChunkSize = mtu - 3 - SignalBleProtocol.HEADER_SIZE

        if (maxChunkSize <= 0) return false

        val totalChunks =
            (data.size + maxChunkSize - 1) / maxChunkSize

        if (totalChunks > SignalBleProtocol.MAX_FRAGMENTS) {
            return false
        }

        for (index in 0 until totalChunks) {
            val start = index * maxChunkSize
            val end = minOf(start + maxChunkSize, data.size)
            val chunk = data.copyOfRange(start, end)

            val fragment = ByteBuffer.allocate(
                SignalBleProtocol.HEADER_SIZE + chunk.size
            )
                .order(ByteOrder.BIG_ENDIAN)
                .putShort(index.toShort())
                .putShort(totalChunks.toShort())
                .put(chunk)
                .array()

            writeQueue.addLast(fragment)
        }

        if (!isWriting) {
            return startNextWrite()
        }

        return true
    }

    @SuppressLint("MissingPermission")
    private fun startNextWrite(): Boolean {
        if (isWriting) return true

        val fragment = writeQueue.peekFirst() ?: return true
        val characteristic = messageCharacteristic ?: return false
        val bluetoothGatt = gatt ?: return false

        return try {
            characteristic.writeType =
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT

            characteristic.value = fragment

            val started = bluetoothGatt.writeCharacteristic(characteristic)

            if (started) {
                writeQueue.removeFirst()
                isWriting = true
            } else {
                writeQueue.clear()
                isWriting = false
            }

            started
        } catch (_: SecurityException) {
            writeQueue.clear()
            isWriting = false
            false
        }
    }

    private fun receiveFragment(value: ByteArray) {
        if (value.size <= SignalBleProtocol.HEADER_SIZE) return

        try {
            val buffer = ByteBuffer.wrap(value)
                .order(ByteOrder.BIG_ENDIAN)

            val index = buffer.short.toInt() and 0xFFFF
            val total = buffer.short.toInt() and 0xFFFF

            val chunk = ByteArray(buffer.remaining())
            buffer.get(chunk)

            if (total !in 1..SignalBleProtocol.MAX_FRAGMENTS ||
                index !in 0 until total ||
                chunk.isEmpty()
            ) {
                assembly = null
                return
            }

            if (index == 0) {
                assembly = MessageAssembly(total)
            }

            val current = assembly

            if (current == null ||
                current.totalChunks != total ||
                current.nextChunk != index
            ) {
                assembly = null
                return
            }

            current.output.write(chunk)
            current.nextChunk++

            if (current.output.size() >
                SignalBleProtocol.MAX_MESSAGE_LENGTH
            ) {
                assembly = null
                return
            }

            if (current.nextChunk == current.totalChunks) {
                val completeData = current.output.toByteArray()
                assembly = null

                val message = String(
                    completeData,
                    Charsets.UTF_8
                )

                if (message.isNotBlank()) {
                    onMessageReceived(message)
                }
            }

        } catch (_: Exception) {
            assembly = null
        }
    }

    private fun resetConnection() {
        isReady = false
        messageCharacteristic = null
        writeQueue.clear()
        isWriting = false
        assembly = null
        servicesDiscoveryStarted = false
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        resetConnection()

        val oldGatt = gatt
        gatt = null

        try {
            oldGatt?.disconnect()
        } catch (_: SecurityException) {
        }

        closeGatt(oldGatt)
    }

    private fun closeGatt(target: BluetoothGatt?) {
        if (target == null) return

        try {
            target.close()
        } catch (_: SecurityException) {
        }

        if (gatt === target) {
            gatt = null
        }
    }
}
