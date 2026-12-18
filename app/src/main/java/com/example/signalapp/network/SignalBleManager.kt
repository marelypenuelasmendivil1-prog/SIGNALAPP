
package com.example.signalapp.network

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import com.example.signalapp.data.ContactRepository
import com.example.signalapp.data.IdentityRepository
import com.example.signalapp.data.MessageRepository
import com.example.signalapp.data.local.ContactEntity
import com.example.signalapp.data.local.MessageEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

class SignalBleManager(
    private val context: Context,
    private val messageRepository: MessageRepository,
    private val contactRepository: ContactRepository,
    private val identityRepository: IdentityRepository
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var connectionStatus: String = "Desconectado"
        private set

    var onConnectionStatusChanged: ((String) -> Unit)? = null

    @Volatile
    private var connectedPeerId: String? = null

    @Volatile
    private var connectedPeerName: String? = null

    @Volatile
    private var clientTransportActive = false

    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager

    private var gattClient: SignalGattClient? = null
    private var gattServer: SignalGattServer? = null

    private var pendingServerCallback: ((Boolean) -> Unit)? = null

    private fun updateStatus(status: String) {
        connectionStatus = status
        onConnectionStatusChanged?.invoke(status)
    }

    fun startServer(onReady: ((Boolean) -> Unit)? = null) {
        val existingServer = gattServer

        if (existingServer != null) {
            if (existingServer.isReady) {
                onReady?.invoke(true)
            } else {
                pendingServerCallback = onReady
            }
            return
        }

        pendingServerCallback = onReady

        gattServer = SignalGattServer(
            context = context,
            onMessageReceived = { message ->
                receiveMessage(message)
            },
            onDeviceSubscribed = {
                sendServerIdentity()
            },
            onServiceReady = { ready ->
                pendingServerCallback?.invoke(ready)
                pendingServerCallback = null

                if (!ready) {
                    updateStatus("No se pudo iniciar el servidor BLE")
                }
            }
        )

        gattServer?.start()
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String) {
        try {
            val device = bluetoothManager.adapter?.getRemoteDevice(address)

            if (device == null) {
                updateStatus("Dispositivo no disponible")
                return
            }

            gattClient?.disconnect()

            connectedPeerId = null
            connectedPeerName = null
            clientTransportActive = true
            updateStatus("Conectando...")

            gattClient = SignalGattClient(
                context = context,
                onConnected = {
                    updateStatus("Conectado. Identificando dispositivo...")
                    sendClientIdentity()
                },
                onDisconnected = {
                    clientTransportActive = false
                    connectedPeerId = null
                    connectedPeerName = null
                    updateStatus("Desconectado")
                },
                onError = { error ->
                    clientTransportActive = false
                    connectedPeerId = null
                    connectedPeerName = null
                    updateStatus(error)
                },
                onMessageReceived = { message ->
                    receiveMessage(message)
                }
            )

            gattClient?.connect(device)

        } catch (_: SecurityException) {
            updateStatus("Permiso Bluetooth no disponible")
        } catch (e: Exception) {
            updateStatus(e.message ?: "No se pudo conectar al dispositivo")
        }
    }

    private fun sendClientIdentity() {
        scope.launch {
            try {
                val identity = identityRepository.getIdentity()

                if (identity == null) {
                    updateStatus("Configura tu nombre de usuario")
                    return@launch
                }

                val payload = JSONObject()
                    .put("type", "identity")
                    .put("deviceId", identity.deviceId)
                    .put("username", identity.username)
                    .toString()

                val sent = gattClient?.sendMessage(payload) ?: false

                if (!sent) {
                    updateStatus("Conectado, pero no se pudo enviar la identidad")
                }
            } catch (e: Exception) {
                updateStatus(e.message ?: "Error al enviar la identidad")
            }
        }
    }

    private fun sendServerIdentity() {
        scope.launch {
            try {
                val identity = identityRepository.getIdentity()

                if (identity == null) {
                    updateStatus("Configura tu nombre de usuario")
                    return@launch
                }

                val payload = JSONObject()
                    .put("type", "identity")
                    .put("deviceId", identity.deviceId)
                    .put("username", identity.username)
                    .toString()

                val sent = gattServer?.sendMessageToConnectedDevices(payload) ?: false

                if (!sent) {
                    updateStatus("Esperando confirmación del dispositivo")
                }
            } catch (e: Exception) {
                updateStatus(e.message ?: "Error al enviar la identidad")
            }
        }
    }

    fun sendMessage(message: MessageEntity): Boolean {
        val remoteId = connectedPeerId ?: return false

        if (message.receiverId != null && message.receiverId != remoteId) {
            return false
        }

        val payload = try {
            JSONObject()
                .put("type", "message")
                .put("messageId", message.messageId)
                .put("senderId", message.senderId)
                .put("senderName", message.senderName)
                .put("receiverId", remoteId)
                .put("content", message.content)
                .put("timestamp", message.timestamp)
                .toString()
        } catch (_: Exception) {
            return false
        }

        return if (clientTransportActive) {
            if (gattClient?.isReady == true) {
                gattClient?.sendMessage(payload) ?: false
            } else {
                false
            }
        } else {
            gattServer?.sendMessageToConnectedDevices(payload) ?: false
        }
    }

    private fun receiveMessage(rawMessage: String) {
        scope.launch {
            try {
                val json = JSONObject(rawMessage)
                val type = json.optString("type", "message")

                when (type) {
                    "identity" -> {
                        val deviceId = json.optString("deviceId").trim()
                        val username = json.optString("username").trim()

                        if (deviceId.isBlank() || username.isBlank()) {
                            return@launch
                        }

                        if (deviceId == identityRepository.getIdentity()?.deviceId) {
                            return@launch
                        }

                        connectedPeerId = deviceId
                        connectedPeerName = username
                        updateStatus("Conectado a $username")

                        contactRepository.saveContact(
                            ContactEntity(
                                contactId = "contact_$deviceId",
                                name = username,
                                createdAt = System.currentTimeMillis()
                            )
                        )
                    }

                    "message" -> {
                        val messageId = json.optString("messageId").ifBlank {
                            UUID.randomUUID().toString()
                        }

                        val senderId = json.optString("senderId").trim()
                        val senderName = json.optString("senderName")
                            .ifBlank { "Contacto SIGNAL" }
                        val content = json.optString("content")
                        val timestamp = json.optLong(
                            "timestamp",
                            System.currentTimeMillis()
                        )

                        if (senderId.isBlank() || content.isBlank()) {
                            return@launch
                        }

                        if (senderId == identityRepository.getIdentity()?.deviceId) {
                            return@launch
                        }

                        connectedPeerId = senderId
                        connectedPeerName = senderName

                        contactRepository.saveContact(
                            ContactEntity(
                                contactId = "contact_$senderId",
                                name = senderName,
                                createdAt = System.currentTimeMillis()
                            )
                        )

                        if (messageRepository.getMessage(messageId) != null) {
                            return@launch
                        }

                        messageRepository.saveMessage(
                            MessageEntity(
                                messageId = messageId,
                                conversationId = "contact_$senderId",
                                senderId = senderId,
                                senderName = senderName,
                                receiverId = null,
                                content = content,
                                timestamp = timestamp,
                                status = "Recibido",
                                isOutgoing = false
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                // Se descarta el paquete que no tenga un formato válido.
            }
        }
    }

    fun disconnect() {
        gattClient?.disconnect()
        gattClient = null

        clientTransportActive = false
        connectedPeerId = null
        connectedPeerName = null
        updateStatus("Desconectado")
    }

    fun stopServer() {
        gattServer?.stop()
        gattServer = null
        pendingServerCallback = null
    }

    fun stop() {
        disconnect()
        stopServer()
        scope.cancel()
    }
}
