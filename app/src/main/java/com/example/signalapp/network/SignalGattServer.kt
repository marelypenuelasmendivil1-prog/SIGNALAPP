
package com.example.signalapp.network

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.util.Log
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.ArrayDeque
import java.util.UUID

class SignalGattServer(
    private val context: Context,
    private val onMessageReceived: (String) -> Unit,
    private val onDeviceSubscribed: () -> Unit = {},
    private val onServiceReady: (Boolean) -> Unit = {}
) {

    companion object {
        private const val TAG = "SignalGattServer"

        private val CLIENT_CONFIGURATION_UUID: UUID =
            UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }

    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager

    private var server: BluetoothGattServer? = null

    @Volatile
    var isReady: Boolean = false
        private set

    private data class MessageAssembly(
        val totalChunks: Int,
        var nextChunk: Int = 0,
        val output: ByteArrayOutputStream = ByteArrayOutputStream()
    )

    private val assemblies = mutableMapOf<BluetoothDevice, MessageAssembly>()
    private val connectedDevices = mutableSetOf<BluetoothDevice>()
    private val subscribedDevices = mutableSetOf<BluetoothDevice>()
    private val mtuByDevice = mutableMapOf<BluetoothDevice, Int>()
    private val notificationQueues =
        mutableMapOf<BluetoothDevice, ArrayDeque<ByteArray>>()
    private val notifyingDevices = mutableSetOf<BluetoothDevice>()

    private val messageCharacteristic = BluetoothGattCharacteristic(
        SignalBleProtocol.MESSAGE_UUID,
        BluetoothGattCharacteristic.PROPERTY_WRITE or
                BluetoothGattCharacteristic.PROPERTY_NOTIFY,
        BluetoothGattCharacteristic.PERMISSION_WRITE
    )

    private val configurationDescriptor = BluetoothGattDescriptor(
        CLIENT_CONFIGURATION_UUID,
        BluetoothGattDescriptor.PERMISSION_READ or
                BluetoothGattDescriptor.PERMISSION_WRITE
    )

    @SuppressLint("MissingPermission")
    fun start() {
        val adapter = bluetoothManager.adapter

        if (adapter == null || !adapter.isEnabled || server != null) {
            Log.e(TAG, "No se puede iniciar el servidor Bluetooth")
            onServiceReady(false)
            return
        }

        try {
            val service = BluetoothGattService(
                SignalBleProtocol.SERVICE_UUID,
                BluetoothGattService.SERVICE_TYPE_PRIMARY
            )

            messageCharacteristic.addDescriptor(configurationDescriptor)
            service.addCharacteristic(messageCharacteristic)

            server = bluetoothManager.openGattServer(context, callback)

            if (server == null) {
                Log.e(TAG, "openGattServer devolvió null")
                onServiceReady(false)
                return
            }

            val added = server?.addService(service) ?: false

            if (!added) {
                Log.e(TAG, "No se pudo agregar el servicio SIGNAL")
                server?.close()
                server = null
                onServiceReady(false)
            } else {
                Log.d(TAG, "Solicitud para agregar servicio SIGNAL enviada")
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error iniciando servidor GATT", e)
            server?.close()
            server = null
            isReady = false
            onServiceReady(false)
        }
    }

    private val callback = object : BluetoothGattServerCallback() {

        override fun onServiceAdded(
            status: Int,
            service: BluetoothGattService
        ) {
            if (service.uuid != SignalBleProtocol.SERVICE_UUID) return

            isReady = status == BluetoothGatt.GATT_SUCCESS

            Log.d(TAG, "Servicio agregado: status=$status, ready=$isReady")

            onServiceReady(isReady)

            if (!isReady) {
                server?.close()
                server = null
            }
        }

        override fun onConnectionStateChange(
            device: BluetoothDevice,
            status: Int,
            newState: Int
        ) {
            Log.d(
                TAG,
                "Conexión entrante: dispositivo=${device.address}, status=$status, estado=$newState"
            )

            if (status != BluetoothGatt.GATT_SUCCESS) {
                Log.e(TAG, "Error en conexión entrante GATT: $status")

                connectedDevices.remove(device)
                subscribedDevices.remove(device)
                assemblies.remove(device)
                mtuByDevice.remove(device)
                notificationQueues.remove(device)
                notifyingDevices.remove(device)
                return
            }

            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    Log.d(TAG, "Cliente conectado al servidor SIGNAL")

                    connectedDevices.add(device)
                    mtuByDevice[device] = SignalBleProtocol.DEFAULT_MTU
                }

                BluetoothProfile.STATE_DISCONNECTED -> {
                    Log.w(TAG, "Cliente desconectado del servidor SIGNAL")

                    connectedDevices.remove(device)
                    subscribedDevices.remove(device)
                    assemblies.remove(device)
                    mtuByDevice.remove(device)
                    notificationQueues.remove(device)
                    notifyingDevices.remove(device)
                }

                else -> {
                    Log.d(TAG, "Estado entrante no reconocido: $newState")
                }
            }
        }

        override fun onMtuChanged(device: BluetoothDevice, mtu: Int) {
            Log.d(TAG, "MTU del cliente ${device.address}: $mtu")
            mtuByDevice[device] = mtu
        }

        override fun onDescriptorWriteRequest(
            device: BluetoothDevice,
            requestId: Int,
            descriptor: BluetoothGattDescriptor,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray
        ) {
            var result = BluetoothGatt.GATT_SUCCESS
            var notifyManager = false

            if (descriptor.uuid != CLIENT_CONFIGURATION_UUID ||
                preparedWrite || offset != 0
            ) {
                result = BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED
            } else {
                when {
                    value.contentEquals(
                        BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    ) -> {
                        subscribedDevices.add(device)
                        notifyManager = true
                        Log.d(TAG, "Cliente suscrito a notificaciones")
                    }

                    value.contentEquals(
                        BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE
                    ) -> {
                        subscribedDevices.remove(device)
                        Log.d(TAG, "Cliente canceló notificaciones")
                    }

                    else -> {
                        result = BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED
                    }
                }
            }

            if (responseNeeded) {
                try {
                    server?.sendResponse(
                        device,
                        requestId,
                        result,
                        offset,
                        null
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Error respondiendo descriptor", e)
                }
            }

            if (notifyManager && result == BluetoothGatt.GATT_SUCCESS) {
                onDeviceSubscribed()
            }
        }

        override fun onCharacteristicWriteRequest(
            device: BluetoothDevice,
            requestId: Int,
            characteristic: BluetoothGattCharacteristic,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray
        ) {
            var result = BluetoothGatt.GATT_SUCCESS

            try {
                if (characteristic.uuid != SignalBleProtocol.MESSAGE_UUID ||
                    preparedWrite || offset != 0 ||
                    value.size <= SignalBleProtocol.HEADER_SIZE
                ) {
                    result = BluetoothGatt.GATT_INVALID_ATTRIBUTE_LENGTH
                } else {
                    val buffer = ByteBuffer.wrap(value)
                        .order(ByteOrder.BIG_ENDIAN)

                    val index = buffer.short.toInt() and 0xFFFF
                    val total = buffer.short.toInt() and 0xFFFF
                    val chunk = ByteArray(buffer.remaining())
                    buffer.get(chunk)

                    if (total !in 1..SignalBleProtocol.MAX_FRAGMENTS ||
                        index !in 0 until total || chunk.isEmpty()
                    ) {
                        result = BluetoothGatt.GATT_INVALID_ATTRIBUTE_LENGTH
                    } else {
                        if (index == 0) {
                            assemblies[device] = MessageAssembly(total)
                        }

                        val assembly = assemblies[device]

                        if (assembly == null ||
                            assembly.totalChunks != total ||
                            assembly.nextChunk != index
                        ) {
                            assemblies.remove(device)
                            result = BluetoothGatt.GATT_INVALID_OFFSET
                        } else {
                            assembly.output.write(chunk)
                            assembly.nextChunk++

                            if (assembly.output.size() >
                                SignalBleProtocol.MAX_MESSAGE_LENGTH
                            ) {
                                assemblies.remove(device)
                                result = BluetoothGatt.GATT_INVALID_ATTRIBUTE_LENGTH
                            } else if (assembly.nextChunk == assembly.totalChunks) {
                                val completeData = assembly.output.toByteArray()
                                assemblies.remove(device)

                                val message = String(
                                    completeData,
                                    Charsets.UTF_8
                                )

                                if (message.isNotBlank()) {
                                    onMessageReceived(message)
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error recibiendo fragmento", e)
                assemblies.remove(device)
                result = BluetoothGatt.GATT_FAILURE
            }

            if (responseNeeded) {
                try {
                    server?.sendResponse(
                        device,
                        requestId,
                        result,
                        offset,
                        null
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Error enviando respuesta de escritura", e)
                }
            }
        }

        override fun onNotificationSent(device: BluetoothDevice, status: Int) {
            notifyingDevices.remove(device)

            if (status != BluetoothGatt.GATT_SUCCESS) {
                Log.e(TAG, "Error enviando notificación: $status")
                notificationQueues[device]?.clear()
                return
            }

            sendNextNotification(device)
        }
    }

    @SuppressLint("MissingPermission")
    fun sendMessageToConnectedDevices(message: String): Boolean {
        if (!isReady) return false

        val data = message.toByteArray(Charsets.UTF_8)

        if (data.isEmpty() ||
            data.size > SignalBleProtocol.MAX_MESSAGE_LENGTH
        ) {
            return false
        }

        val targets = subscribedDevices.filter {
            connectedDevices.contains(it)
        }

        if (targets.isEmpty()) return false

        var queued = false

        for (device in targets) {
            val mtu = mtuByDevice[device] ?: SignalBleProtocol.DEFAULT_MTU
            val maxChunkSize = mtu - 7

            if (maxChunkSize <= 0) continue

            val totalChunks =
                (data.size + maxChunkSize - 1) / maxChunkSize

            if (totalChunks > SignalBleProtocol.MAX_FRAGMENTS) continue

            val queue = notificationQueues.getOrPut(device) {
                ArrayDeque()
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

                queue.addLast(fragment)
            }

            queued = true
            sendNextNotification(device)
        }

        return queued
    }

    @SuppressLint("MissingPermission")
    private fun sendNextNotification(device: BluetoothDevice) {
        if (device in notifyingDevices) return

        val queue = notificationQueues[device] ?: return
        val fragment = queue.peekFirst() ?: return

        if (device !in subscribedDevices ||
            device !in connectedDevices
        ) {
            queue.clear()
            return
        }

        try {
            messageCharacteristic.value = fragment

            val started = server?.notifyCharacteristicChanged(
                device,
                messageCharacteristic,
                false
            ) ?: false

            if (started) {
                queue.removeFirst()
                notifyingDevices.add(device)
            } else {
                Log.e(TAG, "No se pudo iniciar notificación")
                queue.clear()
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error notificando al cliente", e)
            queue.clear()
        }
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        try {
            server?.close()
        } catch (e: Exception) {
            Log.e(TAG, "Error cerrando servidor", e)
        }

        assemblies.clear()
        connectedDevices.clear()
        subscribedDevices.clear()
        mtuByDevice.clear()
        notificationQueues.clear()
        notifyingDevices.clear()

        server = null
        isReady = false

        Log.d(TAG, "Servidor SIGNAL detenido")
    }
}
