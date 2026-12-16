
package com.example.signalapp.network

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.content.Context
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
        private val CLIENT_CONFIGURATION_UUID: UUID =
            UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }

    private var gatt: BluetoothGatt? = null
    private var messageCharacteristic: BluetoothGattCharacteristic? = null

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
        disconnect()

        try {
            gatt = device.connectGatt(
                context,
                false,
                callback,
                BluetoothDevice.TRANSPORT_LE
            )
        } catch (_: SecurityException) {
            onError("No se tienen permisos para conectar por Bluetooth.")
        } catch (e: Exception) {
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
            if (status != BluetoothGatt.GATT_SUCCESS) {
                isReady = false
                onError("Falló la conexión BLE. Código: $status")
                closeGatt()
                onDisconnected()
                return
            }

            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    try {
                        bluetoothGatt.requestMtu(
                            SignalBleProtocol.REQUESTED_MTU
                        )
                    } catch (_: SecurityException) {
                        bluetoothGatt.discoverServices()
                    }
                }

                BluetoothProfile.STATE_DISCONNECTED -> {
                    isReady = false
                    messageCharacteristic = null
                    writeQueue.clear()
                    isWriting = false
                    assembly = null
                    closeGatt()
                    onDisconnected()
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onMtuChanged(
            bluetoothGatt: BluetoothGatt,
            mtuValue: Int,
            status: Int
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                mtu = mtuValue
            } else {
                mtu = SignalBleProtocol.DEFAULT_MTU
            }

            bluetoothGatt.discoverServices()
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(
            bluetoothGatt: BluetoothGatt,
            status: Int
        ) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                onError("No se pudieron descubrir los servicios BLE.")
                disconnect()
                return
            }

            val service = bluetoothGatt.getService(
                SignalBleProtocol.SERVICE_UUID
            )

            if (service == null) {
                onError("El dispositivo no ofrece el servicio SIGNAL.")
                disconnect()
                return
            }

            val characteristic = service.getCharacteristic(
                SignalBleProtocol.MESSAGE_UUID
            )

            if (characteristic == null) {
                onError("No se encontró el canal de mensajes SIGNAL.")
                disconnect()
                return
            }

            messageCharacteristic = characteristic

            val descriptor = characteristic.getDescriptor(
                CLIENT_CONFIGURATION_UUID
            )

            if (descriptor == null) {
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
                    onError("No se pudieron activar las notificaciones.")
                    disconnect()
                    return
                }

                descriptor.value =
                    BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE

                val started = bluetoothGatt.writeDescriptor(descriptor)

                if (!started) {
                    onError("No se pudo solicitar la activación de notificaciones.")
                    disconnect()
                }

            } catch (_: SecurityException) {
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

            if (status == BluetoothGatt.GATT_SUCCESS) {
                isReady = true
                onConnected()
            } else {
                isReady = false
                onError("No se pudieron activar las notificaciones del dispositivo.")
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

    @SuppressLint("MissingPermission")
    fun disconnect() {
        isReady = false
        writeQueue.clear()
        isWriting = false
        assembly = null
        messageCharacteristic = null

        try {
            gatt?.disconnect()
        } catch (_: SecurityException) {
        }

        closeGatt()
    }

    private fun closeGatt() {
        try {
            gatt?.close()
        } catch (_: SecurityException) {
        }

        gatt = null
    }
}
